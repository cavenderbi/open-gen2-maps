package org.opensyncmaps.compiler.osm;

import crosby.binary.Fileformat;
import crosby.binary.Osmformat;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * Multi-threaded OSM PBF reader built directly on {@code osmpbf} protobufs.
 *
 * <p>Pass 1 decodes nodes and relations in parallel while recording the file offsets of
 * blocks that contain ways. Pass 2 seeks directly to those way blocks and decodes ways
 * in parallel, skipping all node-only blocks (typically 80%+ of a PBF file).
 */
final class FastPbfReader {
    private FastPbfReader() {}

    record WayBlockRef(long offset, int size) {}

    interface Pass1Sink {
        void onNode(long id, int latE5, int lonE5, Map<String, String> tags);

        void onRelation(long id, List<OsmInputReader.RelMember> members, Map<String, String> tags);
    }

    interface WaySink {
        void onWay(long id, long[] nodeIds, Map<String, String> tags);
    }

    private static final class DecodedPass1Block {
        final boolean hasWays;
        long[] nodeIds;
        int[] nodeLatE5;
        int[] nodeLonE5;
        Map<String, String>[] nodeTags;
        int nodeCount;
        List<OsmInputReader.RelMember>[] relMembers;
        long[] relIds;
        Map<String, String>[] relTags;
        int relCount;

        DecodedPass1Block(boolean hasWays) {
            this.hasWays = hasWays;
        }
    }

    private static final class DecodedWayBlock {
        long[] wayIds;
        long[][] wayNodeIds;
        Map<String, String>[] wayTags;
        int wayCount;
    }

    static List<WayBlockRef> readNodesAndRelations(Path path, Pass1Sink sink) throws IOException {
        int threads = Math.max(2, Runtime.getRuntime().availableProcessors());
        int maxInFlight = threads * 2;
        ExecutorService pool = Executors.newFixedThreadPool(threads, r -> {
            Thread t = new Thread(r, "pbf-pass1-worker");
            t.setDaemon(true);
            return t;
        });
        List<WayBlockRef> wayBlocks = new ArrayList<>();
        Queue<PendingBlock<DecodedPass1Block>> queue = new ArrayDeque<>(maxInFlight + 1);

        try (FileChannel ch = FileChannel.open(path, StandardOpenOption.READ)) {
            long fileSize = ch.size();
            long pos = 0;
            ByteBuffer lenBuf = ByteBuffer.allocate(4);

            while (pos < fileSize) {
                lenBuf.clear();
                if (!readFully(ch, lenBuf, pos)) {
                    break;
                }
                lenBuf.flip();
                int headerLen = lenBuf.getInt();
                pos += 4;
                if (headerLen <= 0 || headerLen > 64 * 1024) {
                    throw new IOException("Invalid PBF BlobHeader length: " + headerLen);
                }

                byte[] headerBytes = new byte[headerLen];
                readFullyBytes(ch, headerBytes, pos);
                pos += headerLen;

                Fileformat.BlobHeader header = Fileformat.BlobHeader.parseFrom(headerBytes);
                int blobSize = header.getDatasize();
                long blobOffset = pos;
                byte[] blobBytes = new byte[blobSize];
                readFullyBytes(ch, blobBytes, pos);
                pos += blobSize;

                if (!"OSMData".equals(header.getType())) {
                    continue;
                }

                Future<DecodedPass1Block> fut = pool.submit(() -> decodePass1Block(blobBytes));
                queue.add(new PendingBlock<>(blobOffset, blobSize, fut));

                if (queue.size() >= maxInFlight) {
                    drainPass1One(queue.poll(), sink, wayBlocks);
                }
            }

            while (!queue.isEmpty()) {
                drainPass1One(queue.poll(), sink, wayBlocks);
            }
            return wayBlocks;
        } finally {
            pool.shutdownNow();
        }
    }

    static void readWayBlocks(Path path, List<WayBlockRef> wayBlocks, WaySink sink) throws IOException {
        if (wayBlocks.isEmpty()) {
            return;
        }
        int threads = Math.max(2, Runtime.getRuntime().availableProcessors());
        int maxInFlight = threads * 2;
        ExecutorService pool = Executors.newFixedThreadPool(threads, r -> {
            Thread t = new Thread(r, "pbf-pass2-worker");
            t.setDaemon(true);
            return t;
        });
        Queue<Future<DecodedWayBlock>> queue = new ArrayDeque<>(maxInFlight + 1);

        try (FileChannel ch = FileChannel.open(path, StandardOpenOption.READ)) {
            for (WayBlockRef ref : wayBlocks) {
                byte[] blobBytes = new byte[ref.size()];
                readFullyBytes(ch, blobBytes, ref.offset());
                queue.add(pool.submit(() -> decodeWayBlock(blobBytes)));
                if (queue.size() >= maxInFlight) {
                    drainWayOne(queue.poll(), sink);
                }
            }
            while (!queue.isEmpty()) {
                drainWayOne(queue.poll(), sink);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private record PendingBlock<T>(long offset, int size, Future<T> future) {}

    private static void drainPass1One(
            PendingBlock<DecodedPass1Block> pending,
            Pass1Sink sink,
            List<WayBlockRef> wayBlocks) throws IOException {
        DecodedPass1Block blk = await(pending.future());
        if (blk.hasWays) {
            wayBlocks.add(new WayBlockRef(pending.offset(), pending.size()));
        }
        for (int i = 0; i < blk.nodeCount; i++) {
            Map<String, String> tags = blk.nodeTags != null && blk.nodeTags[i] != null
                    ? blk.nodeTags[i]
                    : Collections.emptyMap();
            sink.onNode(blk.nodeIds[i], blk.nodeLatE5[i], blk.nodeLonE5[i], tags);
        }
        for (int i = 0; i < blk.relCount; i++) {
            sink.onRelation(blk.relIds[i], blk.relMembers[i], blk.relTags[i]);
        }
    }

    private static void drainWayOne(Future<DecodedWayBlock> fut, WaySink sink) throws IOException {
        DecodedWayBlock blk = await(fut);
        for (int i = 0; i < blk.wayCount; i++) {
            sink.onWay(blk.wayIds[i], blk.wayNodeIds[i], blk.wayTags[i]);
        }
    }

    private static <T> T await(Future<T> fut) throws IOException {
        try {
            return fut.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while decoding PBF block", e);
        } catch (ExecutionException e) {
            Throwable c = e.getCause();
            if (c instanceof IOException ioe) {
                throw ioe;
            }
            throw new IOException("Failed decoding PBF block", c);
        }
    }

    @SuppressWarnings("unchecked")
    private static DecodedPass1Block decodePass1Block(byte[] blobBytes) throws IOException {
        Osmformat.PrimitiveBlock pb = Osmformat.PrimitiveBlock.parseFrom(decompressBlob(blobBytes));
        List<Osmformat.PrimitiveGroup> groups = pb.getPrimitivegroupList();

        boolean hasWays = false;
        int totalNodes = 0;
        int totalRels = 0;
        for (Osmformat.PrimitiveGroup g : groups) {
            if (g.getWaysCount() > 0) {
                hasWays = true;
            }
            if (g.hasDense()) {
                totalNodes += g.getDense().getIdCount();
            }
            totalNodes += g.getNodesCount();
            totalRels += g.getRelationsCount();
        }

        DecodedPass1Block out = new DecodedPass1Block(hasWays);
        if (totalNodes == 0 && totalRels == 0) {
            return out;
        }

        String[] strings = decodeStringTable(pb.getStringtable());
        int granularity = pb.hasGranularity() ? pb.getGranularity() : 100;
        long latOffset = pb.hasLatOffset() ? pb.getLatOffset() : 0L;
        long lonOffset = pb.hasLonOffset() ? pb.getLonOffset() : 0L;

        if (totalNodes > 0) {
            out.nodeIds = new long[totalNodes];
            out.nodeLatE5 = new int[totalNodes];
            out.nodeLonE5 = new int[totalNodes];
        }
        if (totalRels > 0) {
            out.relIds = new long[totalRels];
            out.relMembers = new List[totalRels];
            out.relTags = new Map[totalRels];
        }

        int nIdx = 0;
        int rIdx = 0;
        for (Osmformat.PrimitiveGroup g : groups) {
            if (g.hasDense()) {
                Osmformat.DenseNodes dn = g.getDense();
                int count = dn.getIdCount();
                int kvCount = dn.getKeysValsCount();
                int kvPos = 0;
                long id = 0;
                long rawLat = 0;
                long rawLon = 0;
                for (int i = 0; i < count; i++) {
                    id += dn.getId(i);
                    rawLat += dn.getLat(i);
                    rawLon += dn.getLon(i);
                    out.nodeIds[nIdx] = id;
                    out.nodeLatE5[nIdx] = toE5(latOffset, granularity, rawLat);
                    out.nodeLonE5[nIdx] = toE5(lonOffset, granularity, rawLon);

                    if (kvPos < kvCount) {
                        int k = dn.getKeysVals(kvPos++);
                        if (k != 0) {
                            Map<String, String> tags = new HashMap<>(4);
                            while (k != 0) {
                                int v = dn.getKeysVals(kvPos++);
                                tags.put(strings[k], strings[v]);
                                k = kvPos < kvCount ? dn.getKeysVals(kvPos++) : 0;
                            }
                            if (out.nodeTags == null) {
                                out.nodeTags = new Map[totalNodes];
                            }
                            out.nodeTags[nIdx] = tags;
                        }
                    }
                    nIdx++;
                }
            }
            for (int i = 0; i < g.getNodesCount(); i++) {
                Osmformat.Node n = g.getNodes(i);
                out.nodeIds[nIdx] = n.getId();
                out.nodeLatE5[nIdx] = toE5(latOffset, granularity, n.getLat());
                out.nodeLonE5[nIdx] = toE5(lonOffset, granularity, n.getLon());
                int tc = n.getKeysCount();
                if (tc > 0) {
                    Map<String, String> tags = new HashMap<>(tc * 2);
                    for (int t = 0; t < tc; t++) {
                        tags.put(strings[n.getKeys(t)], strings[n.getVals(t)]);
                    }
                    if (out.nodeTags == null) {
                        out.nodeTags = new Map[totalNodes];
                    }
                    out.nodeTags[nIdx] = tags;
                }
                nIdx++;
            }
            for (int i = 0; i < g.getRelationsCount(); i++) {
                Osmformat.Relation r = g.getRelations(i);
                out.relIds[rIdx] = r.getId();
                int mc = r.getMemidsCount();
                List<OsmInputReader.RelMember> members = new ArrayList<>(mc);
                long memId = 0;
                for (int m = 0; m < mc; m++) {
                    memId += r.getMemids(m);
                    char mt = switch (r.getTypes(m)) {
                        case NODE -> 'n';
                        case WAY -> 'w';
                        case RELATION -> 'r';
                    };
                    String role = strings[r.getRolesSid(m)];
                    members.add(new OsmInputReader.RelMember(mt, memId, role));
                }
                out.relMembers[rIdx] = members;
                int tc = r.getKeysCount();
                if (tc == 0) {
                    out.relTags[rIdx] = Collections.emptyMap();
                } else {
                    Map<String, String> tags = new HashMap<>(tc * 2);
                    for (int t = 0; t < tc; t++) {
                        tags.put(strings[r.getKeys(t)], strings[r.getVals(t)]);
                    }
                    out.relTags[rIdx] = tags;
                }
                rIdx++;
            }
        }
        out.nodeCount = nIdx;
        out.relCount = rIdx;
        return out;
    }

    @SuppressWarnings("unchecked")
    private static DecodedWayBlock decodeWayBlock(byte[] blobBytes) throws IOException {
        Osmformat.PrimitiveBlock pb = Osmformat.PrimitiveBlock.parseFrom(decompressBlob(blobBytes));
        List<Osmformat.PrimitiveGroup> groups = pb.getPrimitivegroupList();
        int totalWays = 0;
        for (Osmformat.PrimitiveGroup g : groups) {
            totalWays += g.getWaysCount();
        }
        DecodedWayBlock out = new DecodedWayBlock();
        if (totalWays == 0) {
            return out;
        }

        String[] strings = decodeStringTable(pb.getStringtable());
        out.wayIds = new long[totalWays];
        out.wayNodeIds = new long[totalWays][];
        out.wayTags = new Map[totalWays];

        int wIdx = 0;
        for (Osmformat.PrimitiveGroup g : groups) {
            int wc = g.getWaysCount();
            for (int i = 0; i < wc; i++) {
                Osmformat.Way w = g.getWays(i);
                out.wayIds[wIdx] = w.getId();
                int rc = w.getRefsCount();
                long[] refs = new long[rc];
                long nid = 0;
                for (int r = 0; r < rc; r++) {
                    nid += w.getRefs(r);
                    refs[r] = nid;
                }
                out.wayNodeIds[wIdx] = refs;
                int tc = w.getKeysCount();
                if (tc == 0) {
                    out.wayTags[wIdx] = Collections.emptyMap();
                } else {
                    Map<String, String> tags = new HashMap<>(tc * 2);
                    for (int t = 0; t < tc; t++) {
                        tags.put(strings[w.getKeys(t)], strings[w.getVals(t)]);
                    }
                    out.wayTags[wIdx] = tags;
                }
                wIdx++;
            }
        }
        out.wayCount = wIdx;
        return out;
    }

    private static int toE5(long offset, int granularity, long rawCoord) {
        double deg = 1e-9 * (offset + (long) granularity * rawCoord);
        return (int) Math.round(deg * 100_000.0);
    }

    private static String[] decodeStringTable(Osmformat.StringTable st) {
        int n = st.getSCount();
        String[] out = new String[n];
        for (int i = 0; i < n; i++) {
            out[i] = st.getS(i).toStringUtf8();
        }
        return out;
    }

    private static byte[] decompressBlob(byte[] blobBytes) throws IOException {
        Fileformat.Blob blob = Fileformat.Blob.parseFrom(blobBytes);
        if (blob.hasRaw()) {
            return blob.getRaw().toByteArray();
        }
        if (blob.hasZlibData()) {
            byte[] compressed = blob.getZlibData().toByteArray();
            int rawSize = blob.getRawSize();
            byte[] out = new byte[rawSize];
            Inflater inf = new Inflater();
            inf.setInput(compressed);
            try {
                int pos = 0;
                while (pos < rawSize && !inf.finished()) {
                    int n = inf.inflate(out, pos, rawSize - pos);
                    if (n == 0) {
                        break;
                    }
                    pos += n;
                }
                if (pos != rawSize) {
                    throw new IOException("Truncated zlib PBF blob: got " + pos + " expected " + rawSize);
                }
                return out;
            } catch (DataFormatException e) {
                throw new IOException("Corrupt zlib PBF blob", e);
            } finally {
                inf.end();
            }
        }
        throw new IOException("Unsupported PBF Blob compression");
    }

    private static boolean readFully(FileChannel ch, ByteBuffer buf, long pos) throws IOException {
        long cur = pos;
        while (buf.hasRemaining()) {
            int n = ch.read(buf, cur);
            if (n < 0) {
                if (buf.position() == 0) {
                    return false;
                }
                throw new EOFException("Unexpected EOF reading PBF header");
            }
            cur += n;
        }
        return true;
    }

    private static void readFullyBytes(FileChannel ch, byte[] dst, long pos) throws IOException {
        ByteBuffer buf = ByteBuffer.wrap(dst);
        long cur = pos;
        while (buf.hasRemaining()) {
            int n = ch.read(buf, cur);
            if (n < 0) {
                throw new EOFException("Unexpected EOF reading PBF blob");
            }
            cur += n;
        }
    }
}
