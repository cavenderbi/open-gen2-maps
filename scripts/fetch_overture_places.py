#!/usr/bin/env python3
"""Fetch and incrementally cache Overture Maps Places GeoJSONL shards for a map region in parallel."""

import argparse
from concurrent.futures import ThreadPoolExecutor, as_completed
import json
import os
from pathlib import Path
import sys
import urllib.request

STAC_ROOT_URL = "https://stac.overturemaps.org/catalog.json"

# (xmin, ymin, xmax, ymax) matching Geofabrik continental regions
REGION_BBOXES = {
    "us-east": (-98.0, 24.0, -65.0, 48.0),
    "us-west": (-179.9, 17.5, -82.0, 71.5),
    "canada": (-141.0, 41.5, -52.0, 83.6),
    "mexico": (-118.5, 14.0, -86.5, 32.8),
    "central-america": (-93.0, 7.0, -59.0, 24.0),
    "south-america": (-82.0, -56.5, -34.0, 13.5),
    "dach": (5.5, 45.7, 17.3, 55.2),
    "france": (-5.5, 41.3, 9.7, 51.2),
    "benelux": (2.5, 49.4, 7.3, 53.7),
    "britain-and-ireland": (-11.0, 49.8, 2.0, 61.0),
    "italy-iberia": (-9.6, 35.5, 18.8, 47.2),
    "eastern-europe": (11.5, 34.5, 45.0, 56.5),
    "nordic-europe": (-25.0, 54.0, 32.5, 72.0),
    "east-asia": (73.0, 18.0, 154.0, 54.0),
    "southeast-asia": (92.0, -11.0, 141.5, 29.0),
    "south-west-asia": (34.0, 5.5, 98.0, 38.0),
    "africa": (-26.0, -35.5, 58.0, 38.0),
    "australia-oceania": (110.0, -53.0, 180.0, 20.0),
}


def fetch_json(url: str, timeout: int = 30) -> dict:
    req = urllib.request.Request(url, headers={"User-Agent": "open-gen2-maps/1.0"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def bbox_intersects(a: list[float], b: tuple[float, float, float, float]) -> bool:
    return not (a[2] < b[0] or a[0] > b[2] or a[3] < b[1] or a[1] > b[3])


def get_latest_release() -> str:
    root = fetch_json(STAC_ROOT_URL)
    for link in root.get("links", []):
        if link.get("rel") == "child" and link.get("latest"):
            href = link["href"]
            return href.rstrip("/").split("/")[-2]
    children = [l for l in root.get("links", []) if l.get("rel") == "child"]
    if not children:
        raise RuntimeError("No release children found in Overture STAC catalog")
    return children[-1]["href"].rstrip("/").split("/")[-2]


def process_shard(
    idx: int,
    item_url: str,
    release: str,
    region_bbox: tuple[float, float, float, float],
    out_dir: Path,
    prev_entry: dict | None,
) -> tuple[str, str, str]:
    shard_name = f"part-{idx:05d}.geojsonl"
    out_file = out_dir / shard_name

    if (
        prev_entry
        and prev_entry.get("release") == release
        and (prev_entry.get("skipped") or (out_file.exists() and out_file.stat().st_size > 0))
    ):
        return shard_name, "skipped" if prev_entry.get("skipped") else "cached", ""

    try:
        import duckdb
    except ImportError as exc:
        return shard_name, f"warn:duckdb missing ({exc})", ""

    try:
        item = fetch_json(item_url)
        item_bbox = item.get("bbox")
        if item_bbox and not bbox_intersects(item_bbox, region_bbox):
            out_file.unlink(missing_ok=True)
            return shard_name, "skipped", ""

        aws_asset = item.get("assets", {}).get("aws", {})
        parquet_url = aws_asset.get("href")
        if not parquet_url:
            return shard_name, "warn:missing aws href", ""

        xmin, ymin, xmax, ymax = region_bbox
        tmp_out = out_dir / f"{shard_name}.part"
        con = duckdb.connect(":memory:")
        try:
            con.execute("INSTALL spatial; LOAD spatial;")
            con.execute("INSTALL httpfs; LOAD httpfs;")
            con.execute("SET threads=2;")
            query = f"""
                COPY (
                    SELECT to_json({{
                        'type': 'Feature',
                        'geometry': {{'type': 'Point', 'coordinates': [ST_X(geometry), ST_Y(geometry)]}},
                        'properties': {{
                            'names': names,
                            'categories': {{'primary': COALESCE(taxonomy.primary, basic_category)}},
                            'confidence': confidence,
                            'operating_status': operating_status,
                            'phones': phones,
                            'websites': websites,
                            'brand': brand,
                            'addresses': addresses
                        }}
                    }}) AS feature
                    FROM read_parquet('{parquet_url}')
                    WHERE bbox.xmin <= {xmax} AND bbox.xmax >= {xmin}
                      AND bbox.ymin <= {ymax} AND bbox.ymax >= {ymin}
                      AND (confidence IS NULL OR confidence >= 0.5)
                      AND (operating_status IS NULL OR lower(operating_status) NOT IN ('closed', 'permanently_closed'))
                ) TO '{tmp_out}' (FORMAT CSV, HEADER false, QUOTE '');
            """
            con.execute(query)
        finally:
            con.close()

        if tmp_out.exists() and tmp_out.stat().st_size > 0:
            os.replace(tmp_out, out_file)
            return shard_name, "downloaded", parquet_url
        tmp_out.unlink(missing_ok=True)
        out_file.unlink(missing_ok=True)
        return shard_name, "skipped", parquet_url
    except Exception as exc:
        (out_dir / f"{shard_name}.part").unlink(missing_ok=True)
        return shard_name, f"warn:{exc}", ""


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--region", choices=sorted(REGION_BBOXES.keys()))
    ap.add_argument("--bbox", help="Custom bbox override: xmin,ymin,xmax,ymax")
    ap.add_argument("--out", required=True)
    ap.add_argument("--workers", type=int, default=4)
    args = ap.parse_args()

    if not args.region and not args.bbox:
        ap.error("one of --region or --bbox is required")

    if args.bbox:
        parts = [float(x) for x in args.bbox.split(",")]
        if len(parts) != 4:
            ap.error("--bbox must be xmin,ymin,xmax,ymax")
        region_bbox = (parts[0], parts[1], parts[2], parts[3])
        label = f"bbox({args.bbox})"
    else:
        region_bbox = REGION_BBOXES[args.region]
        label = args.region

    out_dir = Path(args.out)
    out_dir.mkdir(parents=True, exist_ok=True)
    meta_path = out_dir / ".overture_meta.json"
    meta = {}
    if meta_path.exists():
        try:
            meta = json.loads(meta_path.read_text(encoding="utf-8"))
        except Exception:
            meta = {}

    release = get_latest_release()
    coll_url = f"https://stac.overturemaps.org/{release}/places/place/collection.json"
    coll = fetch_json(coll_url)
    item_links = [l["href"] for l in coll.get("links", []) if l.get("rel") == "item"]

    print(
        f"[overture] target={label} release={release} shards={len(item_links)} workers={args.workers}",
        flush=True,
    )
    downloaded = 0
    cached = 0
    skipped = 0
    failed = 0

    with ThreadPoolExecutor(max_workers=max(1, args.workers)) as pool:
        futs = [
            pool.submit(
                process_shard,
                idx,
                href,
                release,
                region_bbox,
                out_dir,
                meta.get(f"part-{idx:05d}.geojsonl"),
            )
            for idx, href in enumerate(item_links)
        ]
        for fut in as_completed(futs):
            shard_name, status, _ = fut.result()
            if status == "downloaded":
                meta[shard_name] = {"release": release, "skipped": False}
                downloaded += 1
            elif status == "cached":
                cached += 1
            elif status == "skipped":
                meta[shard_name] = {"release": release, "skipped": True}
                skipped += 1
            else:
                print(f"[overture] {shard_name}: {status}", flush=True)
                failed += 1

    meta_path.write_text(json.dumps(meta, indent=2), encoding="utf-8")
    print(
        f"[overture] done: downloaded={downloaded} cached={cached} out_of_bbox={skipped} skipped_err={failed}",
        flush=True,
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
