#!/usr/bin/env python3
"""
diff_cards.py - Structural invariant & Kaitai-backed diff tool for Ford SYNC 2
(Wolverine) navigation SD cards.

Compares a target/compiled card against a golden stock card using Kaitai Struct
schemas from `schemas/*.ksy` (compiling Python parsers on demand via `ksc`).
"""

from __future__ import annotations

import argparse
import glob
import io
import json
import math
import os
import shutil
import struct
import subprocess
import sys
import zlib
from collections import Counter, defaultdict
from pathlib import Path
from typing import Any


REPO_ROOT = Path(__file__).resolve().parent.parent
SCHEMAS_DIR = REPO_ROOT / "schemas"
DEFAULT_KSY_DIR = REPO_ROOT / "build" / "ksy_py"

REQUIRED_SCHEMAS = [
    "bigend128_u.ksy",
    "bigend128_s.ksy",
    "ac_bin.ksy",
    "lmore_second_index.ksy",
    "lmore_data_shard.ksy",
    "lmore_shapes_points.ksy",
    "lmore_shapes_attribute.ksy",
    "lmore_shapes_attribute_zlib.ksy",
    "minimap_mmd.ksy",
    "lmore_common_data.ksy",
    "lmore_tables.ksy",
    "lmore_shortcuts_stream.ksy",
]


def _ensure_kaitaistruct() -> Any:
    """Import kaitaistruct, falling back to local kaitai-tools pyvenv if needed."""
    try:
        import kaitaistruct  # type: ignore
        return kaitaistruct
    except ImportError:
        candidates = sorted(
            glob.glob(
                os.path.expanduser(
                    "~/.local/share/kaitai-tools/pyvenv/lib/python*/site-packages"
                )
            ),
            reverse=True,
        )
        for path in candidates:
            if path not in sys.path:
                sys.path.insert(0, path)
        import kaitaistruct  # type: ignore
        return kaitaistruct


def _find_ksc(explicit_ksc: str | None = None) -> str | None:
    """Locate kaitai-struct-compiler executable."""
    if explicit_ksc:
        return explicit_ksc
    env_ksc = os.environ.get("KSC")
    if env_ksc and os.path.isfile(env_ksc):
        return env_ksc
    for name in ("kaitai-struct-compiler", "ksc"):
        found = shutil.which(name)
        if found:
            return found
    globs = sorted(
        glob.glob(
            os.path.expanduser(
                "~/.local/share/kaitai-tools/ksc-*/kaitai-struct-compiler-*/bin/kaitai-struct-compiler"
            )
        ),
        reverse=True,
    )
    return globs[0] if globs else None


def ensure_ksy_parsers(
    ksy_dir: Path, ksc_path: str | None = None, rebuild: bool = False
) -> dict[str, Any]:
    """Compile .ksy schemas to Python on demand and import the generated modules."""
    _ensure_kaitaistruct()
    ksy_dir.mkdir(parents=True, exist_ok=True)

    stale_or_missing: list[Path] = []
    for schema_name in REQUIRED_SCHEMAS:
        src = SCHEMAS_DIR / schema_name
        if not src.is_file():
            raise FileNotFoundError(f"Missing schema: {src}")
        out_py = ksy_dir / (src.stem + ".py")
        if rebuild or not out_py.is_file() or out_py.stat().st_mtime < src.stat().st_mtime:
            stale_or_missing.append(src)

    if stale_or_missing:
        ksc = _find_ksc(ksc_path)
        if not ksc:
            raise RuntimeError(
                "kaitai-struct-compiler (ksc) not found. Set KSC or pass --ksc."
            )
        cmd = [
            ksc,
            "-I",
            str(SCHEMAS_DIR),
            "--target",
            "python",
            "--outdir",
            str(ksy_dir),
            *[str(p) for p in stale_or_missing],
        ]
        proc = subprocess.run(cmd, capture_output=True, text=True, check=False)
        if proc.returncode != 0:
            raise RuntimeError(
                f"ksc failed (exit {proc.returncode}):\n{proc.stdout}\n{proc.stderr}"
            )

    if str(ksy_dir) not in sys.path:
        sys.path.insert(0, str(ksy_dir))

    import ac_bin  # type: ignore
    import lmore_common_data  # type: ignore
    import lmore_data_shard  # type: ignore
    import lmore_second_index  # type: ignore
    import lmore_shapes_attribute  # type: ignore
    import lmore_shapes_attribute_zlib  # type: ignore
    import lmore_shapes_points  # type: ignore
    import lmore_shortcuts_stream  # type: ignore
    import lmore_tables  # type: ignore
    import minimap_mmd  # type: ignore

    return {
        "ac_bin": ac_bin,
        "lmore_second_index": lmore_second_index,
        "lmore_data_shard": lmore_data_shard,
        "lmore_shapes_points": lmore_shapes_points,
        "lmore_shapes_attribute": lmore_shapes_attribute,
        "lmore_shapes_attribute_zlib": lmore_shapes_attribute_zlib,
        "minimap_mmd": minimap_mmd,
        "lmore_common_data": lmore_common_data,
        "lmore_tables": lmore_tables,
        "lmore_shortcuts_stream": lmore_shortcuts_stream,
    }


def inspect_ac(card_dir: Path, parsers: dict[str, Any]) -> dict[str, Any]:
    """Inspect Data/ac/ac.bin using ac_bin.ksy and check structural invariants."""
    ac_path = card_dir / "Data" / "ac" / "ac.bin"
    invariants: list[str] = []
    if not ac_path.is_file():
        return {"present": False, "path": str(ac_path), "invariants": ["missing Data/ac/ac.bin"]}

    ac_mod = parsers["ac_bin"]
    ks = _ensure_kaitaistruct()
    actual_size = ac_path.stat().st_size

    ac = ac_mod.AcBin.from_file(str(ac_path))
    try:
        hdr = ac.header
        if hdr.magic != 0xABF7D712:
            invariants.append(f"bad magic: 0x{hdr.magic:08x} != 0xabf7d712")
        if hdr.version_major != 2 or hdr.version_minor != 11:
            invariants.append(f"bad version: {hdr.version_major}.{hdr.version_minor} != 2.11")
        if not (1 <= hdr.section_count <= 254):
            invariants.append(f"invalid section_count: {hdr.section_count}")
        if hdr.file_size != actual_size:
            invariants.append(f"header file_size {hdr.file_size} != actual {actual_size}")

        sec0_summary: dict[str, Any] = {}
        reg_group_pages: Counter[int] = Counter()
        reg_group_nonempty_secs: Counter[int] = Counter()
        reg_invalid_terminals = 0
        prev_offset = 0

        for idx, sec in enumerate(ac.section_table):
            if sec.offset_flag_bit31:
                invariants.append(f"sec[{idx}] unexpected offset_flag_bit31")
            if sec.offset < prev_offset or sec.end_offset > actual_size:
                invariants.append(
                    f"sec[{idx}] out-of-bounds offset={sec.offset} end={sec.end_offset} file={actual_size}"
                )
            prev_offset = sec.end_offset

            body = sec.body
            if body.section_index != idx:
                invariants.append(f"sec[{idx}] body.section_index={body.section_index}")
            if body.page_count != sec.page_count:
                invariants.append(
                    f"sec[{idx}] body.page_count={body.page_count} != table {sec.page_count}"
                )
            if not body.has_valid_terminal:
                if idx == 0:
                    invariants.append(
                        f"sec[0] invalid terminal ({body.terminal_entry.section_byte_size}, {body.terminal_entry.zero_bound}) vs declared {sec.byte_size}"
                    )
                else:
                    reg_invalid_terminals += 1

            expected_groups = 13 if idx == 0 else 24
            if body.group_count != expected_groups:
                invariants.append(f"sec[{idx}] group_count={body.group_count} != {expected_groups}")

            if idx == 0:
                sec0_groups: list[dict[str, Any]] = []
                for g_idx, g in enumerate(body.groups):
                    lbs: list[int] = []
                    if not g.is_empty:
                        end_p = g.start_page + g.page_count_raw
                        if end_p > body.declared_page_count:
                            invariants.append(
                                f"sec[0] grp[{g_idx}] pages [{g.start_page}..{end_p}) > {body.declared_page_count}"
                            )
                        else:
                            lbs = [
                                body.page_index[p].logical_bound
                                for p in range(g.start_page, end_p)
                            ]
                            if g_idx == 6 and any(lbs[i] > lbs[i + 1] for i in range(len(lbs) - 1)):
                                invariants.append("sec[0] grp[6] logical_bound not monotonic")
                    g_info: dict[str, Any] = {
                        "group": g_idx,
                        "start_page": g.start_page,
                        "page_count": g.page_count_raw,
                        "is_empty": bool(g.is_empty),
                    }
                    if lbs:
                        g_info["logical_bound_first"] = lbs[0]
                        g_info["logical_bound_last"] = lbs[-1]
                    sec0_groups.append(g_info)

                # Count countries (grp 0) and states (grp 1)
                country_count = 0
                if not body.groups[0].is_empty:
                    g0 = body.groups[0]
                    for p in range(g0.start_page, g0.start_page + g0.page_count_raw):
                        pg = ac_mod.AcBin.CountryTablePage(
                            ks.KaitaiStream(io.BytesIO(body.page_index[p].page.payload))
                        )
                        country_count += len(pg.entries)
                state_count = 0
                if not body.groups[1].is_empty:
                    g1 = body.groups[1]
                    for p in range(g1.start_page, g1.start_page + g1.page_count_raw):
                        pg = ac_mod.AcBin.StateTablePage(
                            ks.KaitaiStream(io.BytesIO(body.page_index[p].page.payload))
                        )
                        state_count += len(pg.entries)

                sec0_summary = {
                    "page_count": body.declared_page_count,
                    "byte_size": sec.byte_size,
                    "terminal_pair": [
                        body.terminal_entry.section_byte_size,
                        body.terminal_entry.zero_bound,
                    ],
                    "has_valid_terminal": bool(body.has_valid_terminal),
                    "country_count": country_count,
                    "state_count": state_count,
                    "groups": sec0_groups,
                }
            else:
                for g_idx, g in enumerate(body.groups):
                    if not g.is_empty:
                        reg_group_nonempty_secs[g_idx] += 1
                        reg_group_pages[g_idx] += g.page_count_raw

        if reg_invalid_terminals:
            invariants.append(f"{reg_invalid_terminals} regional sections have invalid terminal pair")

        return {
            "present": True,
            "file_size": actual_size,
            "magic": f"0x{hdr.magic:08x}",
            "version": f"{hdr.version_major}.{hdr.version_minor}",
            "flags": f"0x{hdr.flags:04x}",
            "admin_levels": hdr.admin_levels,
            "word_prefix": bool(hdr.word_prefix),
            "filter_extra_records": bool(hdr.filter_extra_records),
            "full_32bit_section_offsets": bool(hdr.full_32bit_section_offsets),
            "names_per_record": hdr.names_per_record,
            "section_count": hdr.section_count,
            "total_records": hdr.total_records,
            "build_stamp": hdr.build_stamp,
            "section_0": sec0_summary,
            "regional_sections": {
                "count": max(0, hdr.section_count - 1),
                "invalid_terminals": reg_invalid_terminals,
                "active_group_types": sorted(reg_group_nonempty_secs.keys()),
                "group_nonempty_sections": {
                    str(k): reg_group_nonempty_secs[k] for k in sorted(reg_group_nonempty_secs)
                },
                "group_total_pages": {
                    str(k): reg_group_pages[k] for k in sorted(reg_group_pages)
                },
            },
            "invariants": invariants,
        }
    finally:
        ac.close()


def inspect_second_index(card_dir: Path, parsers: dict[str, Any]) -> dict[str, Any]:
    """Inspect Data/lmore_data/second_index.binary and verify bounds against data.binary*."""
    lmore_dir = card_dir / "Data" / "lmore_data"
    si_path = lmore_dir / "second_index.binary"
    invariants: list[str] = []
    if not si_path.is_file():
        return {
            "present": False,
            "path": str(si_path),
            "invariants": ["missing Data/lmore_data/second_index.binary"],
        }

    si_size = si_path.stat().st_size
    if si_size % 32 != 0:
        invariants.append(f"second_index.binary size {si_size} not divisible by 32")

    data_sizes: dict[int, int] = {}
    for p in lmore_dir.glob("data.binary*"):
        suffix = p.name[len("data.binary"):]
        if suffix.isdigit():
            data_sizes[int(suffix)] = p.stat().st_size

    shapes_pts_path = lmore_dir / "shapes_points.binary"
    shapes_attr_path = lmore_dir / "shapes_attribute.binary"
    shapes_pts_size = shapes_pts_path.stat().st_size if shapes_pts_path.is_file() else None
    shapes_attr_size = shapes_attr_path.stat().st_size if shapes_attr_path.is_file() else None

    si_mod = parsers["lmore_second_index"]
    si = si_mod.LmoreSecondIndex.from_file(str(si_path))
    try:
        total = len(si.records)
        non_empty = 0
        has_data = 0
        has_shapes = 0
        has_attr = 0
        depth_hist: Counter[int] = Counter()
        family_total: Counter[int] = Counter()
        family_nonempty: Counter[int] = Counter()
        family_bytes: Counter[int] = Counter()
        reserved_top2_hist: Counter[int] = Counter()

        oob_data = 0
        oob_shapes = 0
        oob_attr = 0
        missing_families: set[int] = set()
        nonbase_shapes_or_attr = 0

        for rec in si.records:
            d = rec.depth
            f = rec.family
            depth_hist[d] += 1
            family_total[f] += 1
            reserved_top2_hist[rec.reserved_top2] += 1

            if not rec.is_empty:
                non_empty += 1
                family_nonempty[f] += 1

            if rec.data_length > 0:
                has_data += 1
                family_bytes[f] += rec.data_length
                fsize = data_sizes.get(f)
                if fsize is None:
                    missing_families.add(f)
                elif rec.data_offset + rec.data_length > fsize:
                    oob_data += 1

            if rec.shapes_length > 0:
                has_shapes += 1
                if f != 0:
                    nonbase_shapes_or_attr += 1
                if shapes_pts_size is not None and rec.shapes_offset + rec.shapes_length > shapes_pts_size:
                    oob_shapes += 1

            if rec.attr_length > 0:
                has_attr += 1
                if f != 0:
                    nonbase_shapes_or_attr += 1
                if shapes_attr_size is not None and rec.attr_offset + rec.attr_length > shapes_attr_size:
                    oob_attr += 1

        if any(k != 0 for k in reserved_top2_hist):
            invariants.append(f"non-zero reserved_top2 bits: {dict(reserved_top2_hist)}")
        if missing_families:
            invariants.append(f"missing data.binary files for families: {sorted(missing_families)}")
        if oob_data:
            invariants.append(f"{oob_data} records have out-of-bounds data_offset+data_length")
        if oob_shapes:
            invariants.append(f"{oob_shapes} records have out-of-bounds shapes_offset+shapes_length")
        if oob_attr:
            invariants.append(f"{oob_attr} records have out-of-bounds attr_offset+attr_length")
        if nonbase_shapes_or_attr:
            invariants.append(f"{nonbase_shapes_or_attr} non-base (family!=0) records have shapes/attr length > 0")

        return {
            "present": True,
            "file_size": si_size,
            "record_count": total,
            "non_empty_count": non_empty,
            "empty_count": total - non_empty,
            "occupancy_ratio": round(non_empty / total, 4) if total else 0.0,
            "bitfield_occupancy": {
                "has_data": has_data,
                "has_shapes": has_shapes,
                "has_attr": has_attr,
                "reserved_top2": {str(k): reserved_top2_hist[k] for k in sorted(reserved_top2_hist)},
            },
            "depth_min": min(depth_hist) if depth_hist else None,
            "depth_max": max(depth_hist) if depth_hist else None,
            "depth_distribution": {str(k): depth_hist[k] for k in sorted(depth_hist)},
            "family_distribution": {
                str(f): {
                    "total": family_total[f],
                    "non_empty": family_nonempty[f],
                    "data_bytes": family_bytes[f],
                    "file_size": data_sizes.get(f),
                }
                for f in sorted(family_total)
            },
            "bounds_check": {
                "oob_data": oob_data,
                "oob_shapes": oob_shapes,
                "oob_attr": oob_attr,
                "missing_families": sorted(missing_families),
                "nonbase_shapes_or_attr": nonbase_shapes_or_attr,
            },
            "invariants": invariants,
        }
    finally:
        si.close()


def inspect_minimap(card_dir: Path, parsers: dict[str, Any]) -> dict[str, Any]:
    """Inspect Data/minimap/*.mmd headers, node counts, and versions."""
    mm_dir = card_dir / "Data" / "minimap"
    if not mm_dir.is_dir():
        return {"present": False, "files": {}, "invariants": ["missing Data/minimap directory"]}

    mmd_files = sorted(mm_dir.glob("*.mmd"))
    if not mmd_files:
        return {"present": False, "files": {}, "invariants": ["no *.mmd files in Data/minimap"]}

    mmd_mod = parsers["minimap_mmd"]
    files_summary: dict[str, Any] = {}
    all_invariants: list[str] = []

    for path in mmd_files:
        fsize = path.stat().st_size
        inv: list[str] = []
        mmd = mmd_mod.MinimapMmd.from_file(str(path))
        try:
            ver_str = f"0.9{chr(mmd.version_char)}"
            if mmd.version_char not in (ord("1"), ord("2")):
                inv.append(f"{path.name}: unexpected version_char {mmd.version_char}")
            if mmd.resident_nodes > mmd.total_nodes:
                inv.append(
                    f"{path.name}: resident_nodes ({mmd.resident_nodes}) > total_nodes ({mmd.total_nodes})"
                )
            if mmd.payload_origin > fsize:
                inv.append(
                    f"{path.name}: payload_origin ({mmd.payload_origin}) > file_size ({fsize})"
                )
            oob_resident = 0
            for node in mmd.resident_directory:
                if not node.is_branch and mmd.payload_origin + node.content_offset + node.span > fsize:
                    oob_resident += 1
            if oob_resident:
                inv.append(f"{path.name}: {oob_resident} resident leaf nodes exceed file_size")

            files_summary[path.name] = {
                "file_size": fsize,
                "version": ver_str,
                "node_stride": mmd.node_stride,
                "declared_level": mmd.declared_level,
                "unknown_u0": mmd.unknown_u0,
                "total_nodes": mmd.total_nodes,
                "resident_nodes": mmd.resident_nodes,
                "payload_origin": mmd.payload_origin,
                "build_timestamp": mmd.build_timestamp,
            }
            all_invariants.extend(inv)
        finally:
            mmd.close()

    return {
        "present": True,
        "file_count": len(files_summary),
        "files": files_summary,
        "invariants": all_invariants,
    }


def inspect_lmore_aux(card_dir: Path, parsers: dict[str, Any]) -> dict[str, Any]:
    """Inspect common_data.binary, tables.binary, and shortcuts.binary summaries."""
    lmore_dir = card_dir / "Data" / "lmore_data"
    result: dict[str, Any] = {}
    invariants: list[str] = []

    # common_data.binary
    cd_path = lmore_dir / "common_data.binary"
    if cd_path.is_file():
        cd_size = cd_path.stat().st_size
        cd = parsers["lmore_common_data"].LmoreCommonData.from_file(str(cd_path))
        try:
            sec_lens = [h.len_bytes for h in cd.section_headers]
            if 80 + sum(sec_lens) != cd_size:
                invariants.append(
                    f"common_data.binary: 80 + sum(len_bytes) = {80 + sum(sec_lens)} != {cd_size}"
                )
            result["common_data"] = {
                "present": True,
                "file_size": cd_size,
                "sections": [
                    {"index": i, "count": h.count, "len_bytes": h.len_bytes}
                    for i, h in enumerate(cd.section_headers)
                ],
                "literal_langs": list(cd.section_3_raw.codes),
                "vocal_langs": list(cd.section_4_raw.codes),
            }
        finally:
            cd.close()
    else:
        result["common_data"] = {"present": False}
        invariants.append("missing Data/lmore_data/common_data.binary")

    # tables.binary
    tb_path = lmore_dir / "tables.binary"
    if tb_path.is_file():
        tb_size = tb_path.stat().st_size
        tb = parsers["lmore_tables"].LmoreTables.from_file(str(tb_path))
        try:
            if not tb._io.is_eof():
                invariants.append(
                    f"tables.binary: trailing bytes after 5 tables (pos={tb._io.pos()} size={tb_size})"
                )
            result["tables"] = {
                "present": True,
                "file_size": tb_size,
                "tables": [
                    {
                        "index": i,
                        "n_buckets": t.n_buckets,
                        "n_symbols": t.n_symbols,
                        "symbol_stride": t.symbol_stride,
                        "sentinel_index": t.sentinel_index,
                    }
                    for i, t in enumerate(tb.tables)
                ],
            }
        finally:
            tb.close()
    else:
        result["tables"] = {"present": False}
        invariants.append("missing Data/lmore_data/tables.binary")

    # shortcuts.binary
    sc_path = lmore_dir / "shortcuts.binary"
    if sc_path.is_file():
        sc_size = sc_path.stat().st_size
        sc_info: dict[str, Any] = {"present": True, "file_size": sc_size}
        if sc_size > 0:
            sc = parsers["lmore_shortcuts_stream"].LmoreShortcutsStream.from_file(str(sc_path))
            try:
                sc_info["first_stream_step_count"] = sc.step_count.value
            finally:
                sc.close()
        result["shortcuts"] = sc_info
    else:
        result["shortcuts"] = {"present": False}

    result["invariants"] = invariants
    return result


def inspect_card(card_dir: Path, parsers: dict[str, Any]) -> dict[str, Any]:
    """Run all Kaitai-backed inspections on a single card directory."""
    ac = inspect_ac(card_dir, parsers)
    si = inspect_second_index(card_dir, parsers)
    mm = inspect_minimap(card_dir, parsers)
    aux = inspect_lmore_aux(card_dir, parsers)
    all_invariants = (
        ac.get("invariants", [])
        + si.get("invariants", [])
        + mm.get("invariants", [])
        + aux.get("invariants", [])
    )
    return {
        "card_dir": str(card_dir),
        "ac": ac,
        "second_index": si,
        "minimap": mm,
        "lmore_aux": aux,
        "invariant_failures": all_invariants,
    }


def _diff_fields(g: dict[str, Any], t: dict[str, Any], keys: list[str]) -> dict[str, dict[str, Any]]:
    diffs: dict[str, dict[str, Any]] = {}
    for k in keys:
        if g.get(k) != t.get(k):
            diffs[k] = {"golden": g.get(k), "target": t.get(k)}
    return diffs


def build_diff(golden: dict[str, Any], target: dict[str, Any]) -> dict[str, Any]:
    """Compute structured diffs between golden and target card summaries."""
    diff: dict[str, Any] = {}

    # AC diff
    g_ac, t_ac = golden["ac"], target["ac"]
    if g_ac.get("present") and t_ac.get("present"):
        ac_hdr_diffs = _diff_fields(
            g_ac,
            t_ac,
            [
                "version",
                "flags",
                "admin_levels",
                "word_prefix",
                "filter_extra_records",
                "full_32bit_section_offsets",
                "names_per_record",
                "section_count",
                "total_records",
                "file_size",
            ],
        )
        g_s0, t_s0 = g_ac["section_0"], t_ac["section_0"]
        sec0_diffs = _diff_fields(
            g_s0, t_s0, ["page_count", "byte_size", "country_count", "state_count"]
        )
        g_g6, t_g6 = g_s0["groups"][6], t_s0["groups"][6]
        sec0_grp6_diff = _diff_fields(
            g_g6,
            t_g6,
            ["start_page", "page_count", "is_empty", "logical_bound_first", "logical_bound_last"],
        )
        g_reg = g_ac["regional_sections"]["active_group_types"]
        t_reg = t_ac["regional_sections"]["active_group_types"]
        diff["ac"] = {
            "header_diffs": ac_hdr_diffs,
            "sec0_diffs": sec0_diffs,
            "sec0_group6_diffs": sec0_grp6_diff,
            "regional_active_groups_only_golden": sorted(set(g_reg) - set(t_reg)),
            "regional_active_groups_only_target": sorted(set(t_reg) - set(g_reg)),
        }

    # second_index diff
    g_si, t_si = golden["second_index"], target["second_index"]
    if g_si.get("present") and t_si.get("present"):
        diff["second_index"] = _diff_fields(
            g_si,
            t_si,
            ["record_count", "non_empty_count", "occupancy_ratio", "depth_min", "depth_max"],
        )
        diff["second_index_families_only_golden"] = sorted(
            set(g_si["family_distribution"]) - set(t_si["family_distribution"])
        )
        diff["second_index_families_only_target"] = sorted(
            set(t_si["family_distribution"]) - set(g_si["family_distribution"])
        )

    # minimap diff
    g_mm = golden["minimap"].get("files", {})
    t_mm = target["minimap"].get("files", {})
    mm_file_diffs: dict[str, Any] = {}
    for fname in sorted(set(g_mm) & set(t_mm)):
        fd = _diff_fields(
            g_mm[fname],
            t_mm[fname],
            ["version", "node_stride", "declared_level", "total_nodes", "resident_nodes", "file_size"],
        )
        if fd:
            mm_file_diffs[fname] = fd
    diff["minimap"] = {
        "only_golden": sorted(set(g_mm) - set(t_mm)),
        "only_target": sorted(set(t_mm) - set(g_mm)),
        "file_diffs": mm_file_diffs,
    }

    # lmore_aux diff
    g_aux, t_aux = golden["lmore_aux"], target["lmore_aux"]
    aux_diff: dict[str, Any] = {}
    if g_aux.get("common_data", {}).get("present") and t_aux.get("common_data", {}).get("present"):
        g_cd, t_cd = g_aux["common_data"], t_aux["common_data"]
        sec_diffs = []
        for gs, ts in zip(g_cd["sections"], t_cd["sections"]):
            if gs != ts:
                sec_diffs.append({"section": gs["index"], "golden": gs, "target": ts})
        aux_diff["common_data_section_diffs"] = sec_diffs
        aux_diff["literal_langs"] = {"golden": g_cd["literal_langs"], "target": t_cd["literal_langs"]}
        aux_diff["vocal_langs"] = {"golden": g_cd["vocal_langs"], "target": t_cd["vocal_langs"]}
    if g_aux.get("tables", {}).get("present") and t_aux.get("tables", {}).get("present"):
        tbl_diffs = []
        for gt, tt in zip(g_aux["tables"]["tables"], t_aux["tables"]["tables"]):
            if gt != tt:
                tbl_diffs.append({"table": gt["index"], "golden": gt, "target": tt})
        aux_diff["tables_diffs"] = tbl_diffs
    if g_aux.get("shortcuts", {}).get("present") and t_aux.get("shortcuts", {}).get("present"):
        aux_diff["shortcuts"] = _diff_fields(
            g_aux["shortcuts"], t_aux["shortcuts"], ["file_size", "first_stream_step_count"]
        )
    diff["lmore_aux"] = aux_diff
    return diff


# ---------------------------------------------------------------------------
# Canonical Road-Level Diff (--bbox and/or --road)
# ---------------------------------------------------------------------------

EARTH_R = 6_378_137.0
WEBMERC_BOUND = 20_037_508


def parse_bbox_arg(bbox_str: str) -> tuple[float, float, float, float]:
    """Parse --bbox lat0,lon0,lat1,lon1 into normalized (min_lat, min_lon, max_lat, max_lon)."""
    parts = [p.strip() for p in bbox_str.split(",")]
    if len(parts) != 4:
        raise ValueError(f"Invalid --bbox '{bbox_str}': expected lat0,lon0,lat1,lon1")
    lat0, lon0, lat1, lon1 = (float(p) for p in parts)
    return (min(lat0, lat1), min(lon0, lon1), max(lat0, lat1), max(lon0, lon1))


def decode_quadtree_cell(key_lo: int, key_hi: int) -> dict[str, Any]:
    """Decode second_index quadtree key into depth, family, canonical key, and WGS84 bbox."""
    depth = key_lo & 0x3F
    family = (key_hi >> 26) & 0xF
    key_hi_masked = key_hi & 0x03FFFFFF
    combined = (key_hi_masked << 32) | (key_lo & ~0x3F)
    shift_unused = max(0, 58 - 2 * depth)
    quadtree_key = combined >> shift_unused

    la0, la1 = -WEBMERC_BOUND, WEBMERC_BOUND
    lo0, lo1 = -WEBMERC_BOUND, WEBMERC_BOUND
    sh = 56
    for _ in range(depth):
        q = (combined >> sh) & 3
        ml = (la0 + la1) // 2
        mn = (lo0 + lo1) // 2
        if q & 2:
            la0 = ml
        else:
            la1 = ml
        if q & 1:
            lo0 = mn
        else:
            lo1 = mn
        sh -= 2

    lat_min = math.degrees(2.0 * math.atan(math.exp(la0 / EARTH_R)) - math.pi / 2.0)
    lat_max = math.degrees(2.0 * math.atan(math.exp(la1 / EARTH_R)) - math.pi / 2.0)
    lon_min = math.degrees(lo0 / EARTH_R)
    lon_max = math.degrees(lo1 / EARTH_R)
    min_lat_e5 = int(math.floor(lat_min * 100000.0 + 0.5))
    min_lon_e5 = int(math.floor(lon_min * 100000.0 + 0.5))

    return {
        "depth": depth,
        "family": family,
        "quadtree_key": quadtree_key,
        "bbox": (lat_min, lon_min, lat_max, lon_max),
        "min_lat_e5": min_lat_e5,
        "min_lon_e5": min_lon_e5,
    }


def bbox_intersects(
    a: tuple[float, float, float, float], b: tuple[float, float, float, float]
) -> bool:
    """Return True if two (min_lat, min_lon, max_lat, max_lon) boxes intersect."""
    return not (a[2] < b[0] or a[0] > b[2] or a[3] < b[1] or a[1] > b[3])


def _read_bigend128_u(buf: bytes, pos: int) -> tuple[int, int]:
    """Decode Wolverine bigend128_u (bit 7 set = final byte)."""
    val = 0
    while pos < len(buf):
        b = buf[pos]
        pos += 1
        val = (val << 7) | (b & 0x7F)
        if b & 0x80:
            break
    return val, pos


class _HuffTableDecoder:
    """Canonical Huffman decoder for lmore_data/tables.binary tables 3 & 4."""

    def __init__(self, table: Any) -> None:
        self.buckets = [
            (b.first_code, b.bit_length, b.symbol_base)
            for b in table.buckets
        ]
        self.symbols = [bytes(s) for s in table.symbols]
        self.sentinel_index = table.sentinel_index

    def decode(self, buf: bytes, pos: int = 0, bit_offset: int = 0) -> tuple[int, bytes, int]:
        """Return (sym_idx, symbol_bytes, bit_length) from buf[pos:] starting at bit_offset."""
        if not self.buckets:
            return -1, b"", 0
        padded = buf[pos : pos + 5].ljust(5, b"\x00")
        val40 = int.from_bytes(padded, "big")
        code32 = (val40 >> (8 - bit_offset)) & 0xFFFFFFFF
        chosen = self.buckets[0]
        for b in self.buckets:
            if b[0] <= code32:
                chosen = b
            else:
                break
        first_code, bit_len, sym_base = chosen
        if bit_len == 0 or bit_len > 32:
            return -1, b"", 0
        sym_idx = sym_base + ((code32 - first_code) >> (32 - bit_len))
        sym_bytes = self.symbols[sym_idx] if 0 <= sym_idx < len(self.symbols) else b""
        return sym_idx, sym_bytes, bit_len


def _load_huff_decoders(card_dir: Path, parsers: dict[str, Any]) -> dict[int, _HuffTableDecoder]:
    tb_path = card_dir / "Data" / "lmore_data" / "tables.binary"
    if not tb_path.is_file():
        return {}
    tb = parsers["lmore_tables"].LmoreTables.from_file(str(tb_path))
    try:
        return {i: _HuffTableDecoder(t) for i, t in enumerate(tb.tables)}
    finally:
        tb.close()


def _decode_owned_edge_body(
    eb: Any,
    is_nonbase: bool,
    huff_decoders: dict[int, _HuffTableDecoder],
) -> dict[str, Any]:
    """Decode intrinsic fields of owned_edge_body, normalizing away referential offsets."""
    is_comp = bool(eb.is_compressed)
    raw = bytes(eb.huffman_and_tail_raw)
    tbl_idx = 4 if is_comp else 3
    dec = huff_decoders.get(tbl_idx)

    sym_idx = -1
    sym_hex = ""
    raw_length_m: int | None = None
    fastest_cost: int | None = None
    road_type_tuple: list[int] = []
    attr_prefix_offset: int | None = None
    has_tail = False

    if dec is not None and raw:
        bit_off = 2 if is_comp else 6
        sym_idx, sym_bytes, bit_len = dec.decode(raw, 0, bit_offset=bit_off)
        sym_hex = sym_bytes.hex()
        if bit_len > 0:
            if not is_comp:
                byte_count = (bit_len + 13) // 8
                pos = byte_count
                if pos + 4 <= len(raw):
                    t4 = list(raw[pos : pos + 4])
                    has_tail = bool(t4[3] & 0x80)
                    # Mask out referential tail-present bit 7 of tuple4[3] if desired, keep intrinsic bits
                    road_type_tuple = [t4[0], t4[1], t4[2], t4[3] & 0x7F]
                    pos += 4
                    raw_length_m, pos = _read_bigend128_u(raw, pos)
                    if pos < len(raw):
                        attr_prefix_offset, pos = _read_bigend128_u(raw, pos)
            else:
                byte_count = (bit_len + 9) // 8
                pos = byte_count
                if pos + 2 <= len(raw):
                    t2 = list(raw[pos : pos + 2])
                    road_type_tuple = t2
                    pos += 2
                    _, pos = _read_bigend128_u(raw, pos)  # v0
                    _, pos = _read_bigend128_u(raw, pos)  # v1
                    _, pos = _read_bigend128_u(raw, pos)  # shortcut_stream_offset (referential)
                    raw_length_m, pos = _read_bigend128_u(raw, pos)
                    fastest_cost, pos = _read_bigend128_u(raw, pos)

    return {
        "is_compressed": is_comp,
        "owner_b": int(eb.owner_bearing),
        "opp_b": int(eb.opp_bearing),
        "huff_sym_idx": sym_idx,
        "huff_sym_hex": sym_hex,
        "road_type": road_type_tuple,
        "length_m": raw_length_m,
        "fastest_cost": fastest_cost,
        "has_tail": has_tail,
        "attr_prefix_offset": attr_prefix_offset,
    }


def _extract_tag_strings(tag_list: Any) -> list[str]:
    """Walk tag_str_list linked nodes to extract admin tag strings."""
    if tag_list is None or tag_list.value_count.value == 0:
        return []
    lengths: list[int] = []
    node = tag_list.decls_head
    blob = b""
    while node is not None:
        lengths.append(int(node.str_len))
        if node.has_next:
            node = node.next
        else:
            blob = bytes(node.strings_blob)
            break
    tags: list[str] = []
    off = 0
    for slen in lengths:
        if off + slen <= len(blob):
            tags.append(blob[off : off + slen].decode("utf-8", errors="replace"))
        off += slen + 1
    return tags


def _extract_shapes_attribute_info(
    attr_slice: bytes, parsers: dict[str, Any]
) -> dict[str, Any]:
    """Parse zlib-compressed shapes_attribute slice via Kaitai and extract names/tags/trailing."""
    ks = _ensure_kaitaistruct()
    mod = parsers["lmore_shapes_attribute_zlib"]
    wrapper = mod.LmoreShapesAttributeZlib(ks.KaitaiStream(io.BytesIO(attr_slice)))
    try:
        rec = wrapper.body
        seg_names: list[str] = []
        if rec.declared_segment_section_len.value != 0 and rec.segment_section is not None:
            for blk in rec.segment_section.strings.seg_blocks:
                seg_names.append(blk.name)

        countries: list[str] = []
        zips: list[str] = []
        admin_tags: list[str] = []
        if rec.admin_leading_value.value != 0 and rec.admin_block is not None:
            countries = [item.text for item in rec.admin_block.country_list.items]
            zips = [item.text for item in rec.admin_block.zip_list.items]
            admin_tags = _extract_tag_strings(rec.admin_block.admin_tag_list)

        trailing_flags: list[int] = []
        if rec.admin_leading_value.value == 0:
            for frame in rec.trailing_records:
                trailing_flags.append(int(frame.body.flag_index))

        return {
            "segment_names": seg_names,
            "countries": countries,
            "zips": zips,
            "admin_tags": admin_tags,
            "trailing_flag_indices": trailing_flags,
        }
    finally:
        wrapper.close()


def _extract_shapes_points_info(
    shapes_slice: bytes,
    min_lat_e5: int,
    min_lon_e5: int,
    parsers: dict[str, Any],
) -> list[dict[str, Any]]:
    """Parse shapes_points slice via Kaitai and reconstruct per-chunk point counts & endpoints."""
    ks = _ensure_kaitaistruct()
    sp_mod = parsers["lmore_shapes_points"]
    sp = sp_mod.LmoreShapesPoints(ks.KaitaiStream(io.BytesIO(shapes_slice)))
    try:
        vec1 = [
            (min_lat_e5 + int(p.dx.value), min_lon_e5 + int(p.dy.value))
            for p in (getattr(sp.pool, "vec1", None) or [])
        ]
        vec2 = [
            (min_lat_e5 + int(p.dx.value), min_lon_e5 + int(p.dy.value))
            for p in (getattr(sp.pool, "vec2", None) or [])
        ]

        chunks_out: list[dict[str, Any]] = []
        raw_chunks = bytes(sp.chunks_raw)
        stream = ks.KaitaiStream(io.BytesIO(raw_chunks))
        while not stream.is_eof():
            pos = stream.pos()
            if pos + 2 > len(raw_chunks):
                break
            tag_nonzero = bool(raw_chunks[pos + 1] & 0x80)
            try:
                chk = sp_mod.LmoreShapesPoints.Chunk(tag_nonzero, stream, sp, sp)
            except Exception:
                break

            hdr = chk.header
            body = chk.body
            pts: list[tuple[int, int]] = []
            if body.is_pool_first_pt:
                if not tag_nonzero:
                    if 0 <= hdr.extra < len(vec1):
                        pts.append(vec1[hdr.extra])
                else:
                    pidx = body.pool_index + (256 if body.pool_index_extend else 0)
                    if 0 <= pidx < len(vec2):
                        pts.append(vec2[pidx])
            elif pts == [] and body.points:
                # Corner-anchored chunk: track relative offsets from (0, 0)
                pts.append((0, 0))

            cur = pts[0] if pts else (0, 0)
            for dp in body.points:
                cur = (cur[0] + int(dp.dx.value), cur[1] + int(dp.dy.value))
                pts.append(cur)

            if body.low2 != 0:
                cidx = int(body.continuation)
                end_pt = None
                if body.low2 == 2 and cidx < len(vec1):
                    end_pt = vec1[cidx]
                elif body.low2 == 1 and cidx < len(vec2):
                    end_pt = vec2[cidx]
                elif body.low2 == 3 and (cidx + 256) < len(vec2):
                    end_pt = vec2[cidx + 256]
                if end_pt is not None:
                    pts.append(end_pt)

            start_ll = (round(pts[0][0] / 1e5, 5), round(pts[0][1] / 1e5, 5)) if pts else None
            end_ll = (round(pts[-1][0] / 1e5, 5), round(pts[-1][1] / 1e5, 5)) if pts else None
            chunks_out.append(
                {
                    "road_ordinal": int(hdr.value),
                    "node_ordinal": int(hdr.extra),
                    "attr_key": int(hdr.key.value),
                    "has_delta": bool(hdr.has_delta),
                    "point_count": len(pts),
                    "start_latlon": start_ll,
                    "end_latlon": end_ll,
                }
            )
        return chunks_out
    finally:
        sp.close()


def _extract_cell_roads(
    card_dir: Path,
    rec: tuple[int, int, int, int, int, int, int, int],
    cell_info: dict[str, Any],
    parsers: dict[str, Any],
    huff_decoders: dict[int, _HuffTableDecoder],
    road_filter_lower: str | None = None,
) -> list[dict[str, Any]]:
    """Parse one matched second_index cell and return canonical road/edge records."""
    _, _, data_off, data_len, shapes_off, shapes_len, attr_off, attr_len = rec
    lmore_dir = card_dir / "Data" / "lmore_data"
    family = cell_info["family"]

    attr_info: dict[str, Any] = {
        "segment_names": [],
        "countries": [],
        "zips": [],
        "admin_tags": [],
        "trailing_flag_indices": [],
    }
    if attr_len > 0:
        attr_path = lmore_dir / "shapes_attribute.binary"
        if attr_path.is_file():
            with open(attr_path, "rb") as f:
                f.seek(attr_off)
                attr_slice = f.read(attr_len)
            if road_filter_lower is not None:
                try:
                    decomp = zlib.decompress(attr_slice)
                except zlib.error:
                    return []
                if road_filter_lower.encode("utf-8") not in decomp.lower():
                    return []
            attr_info = _extract_shapes_attribute_info(attr_slice, parsers)
    elif road_filter_lower is not None:
        return []

    if road_filter_lower is not None:
        matched_names = [n for n in attr_info["segment_names"] if road_filter_lower in n.lower()]
        if not matched_names:
            return []

    shapes_chunks: list[dict[str, Any]] = []
    if shapes_len > 0:
        sp_path = lmore_dir / "shapes_points.binary"
        if sp_path.is_file():
            with open(sp_path, "rb") as f:
                f.seek(shapes_off)
                shapes_slice = f.read(shapes_len)
            shapes_chunks = _extract_shapes_points_info(
                shapes_slice,
                cell_info["min_lat_e5"],
                cell_info["min_lon_e5"],
                parsers,
            )

    # Index shape chunks by (node_ordinal, road_ordinal) for local base edges
    chunk_by_ord: dict[tuple[int, int], dict[str, Any]] = {}
    for ch in shapes_chunks:
        if not ch["has_delta"]:
            chunk_by_ord[(ch["node_ordinal"], ch["road_ordinal"])] = ch

    roads: list[dict[str, Any]] = []
    if data_len > 0:
        data_path = lmore_dir / f"data.binary{family}"
        if data_path.is_file():
            with open(data_path, "rb") as f:
                f.seek(data_off)
                data_slice = f.read(data_len)
            ks = _ensure_kaitaistruct()
            shard_mod = parsers["lmore_data_shard"]
            is_nonbase = family != 0
            shard = shard_mod.LmoreDataShard(is_nonbase, ks.KaitaiStream(io.BytesIO(data_slice)))
            try:
                for node_idx, sub in enumerate(shard.subrecords):
                    node = sub.node
                    budget = None
                    if node.budget_byte_len > 0 and node.budget_bytes is not None:
                        b = node.budget_bytes
                        budget = {
                            "l0_fwd": int(b.level0_forward.value),
                            "l0_bwd": int(b.level0_backward),
                            "deltas": [
                                [int(d.forward_delta.value), int(d.backward_delta.value)]
                                for d in b.level_deltas
                            ],
                        }
                    for own_idx, eb in enumerate(node.owned_bodies):
                        eb_dec = _decode_owned_edge_body(eb, is_nonbase, huff_decoders)
                        ch = chunk_by_ord.get((node_idx, own_idx))
                        roads.append(
                            {
                                "cell_key": [
                                    cell_info["depth"],
                                    family,
                                    cell_info["quadtree_key"],
                                ],
                                "street_names": attr_info["segment_names"],
                                "flag_bit6": bool(node.flag_bit6),
                                "flag_bit7": bool(node.flag_bit7),
                                "owner_b": eb_dec["owner_b"],
                                "opp_b": eb_dec["opp_b"],
                                "is_compressed": eb_dec["is_compressed"],
                                "road_type": eb_dec["road_type"],
                                "huff_sym_hex": eb_dec["huff_sym_hex"],
                                "length_m": eb_dec["length_m"],
                                "fastest_cost": eb_dec["fastest_cost"],
                                "distance_budget": budget,
                                "shape_point_count": ch["point_count"] if ch else 0,
                                "start_latlon": ch["start_latlon"] if ch else None,
                                "end_latlon": ch["end_latlon"] if ch else None,
                                "admin_tags": attr_info["admin_tags"],
                                "countries": attr_info["countries"],
                                "zips": attr_info["zips"],
                            }
                        )
            finally:
                shard.close()
    return roads


def _scan_second_index_cells(
    card_dir: Path,
    bbox: tuple[float, float, float, float] | None,
    families: tuple[int, ...] = (0,),
) -> dict[tuple[int, int, int], tuple[tuple[int, int, int, int, int, int, int, int], dict[str, Any]]]:
    """Scan second_index.binary and return {(depth, family, quadtree_key): (raw_rec, cell_info)}."""
    si_path = card_dir / "Data" / "lmore_data" / "second_index.binary"
    if not si_path.is_file():
        return {}
    raw = si_path.read_bytes()
    n_recs = len(raw) // 32
    fam_set = set(families)
    out: dict[tuple[int, int, int], tuple[tuple[int, int, int, int, int, int, int, int], dict[str, Any]]] = {}
    for idx in range(n_recs):
        rec = struct.unpack_from("<8I", raw, idx * 32)
        if rec[3] == 0 and rec[5] == 0 and rec[7] == 0:
            continue
        klo, khi = rec[0], rec[1]
        fam = (khi >> 26) & 0xF
        if fam not in fam_set:
            continue
        info = decode_quadtree_cell(klo, khi)
        if bbox is not None and not bbox_intersects(info["bbox"], bbox):
            continue
        ckey = (info["depth"], info["family"], info["quadtree_key"])
        out[ckey] = (rec, info)
    return out


def _canonical_road_match_key(r: dict[str, Any]) -> tuple[Any, ...]:
    """Build a normalized match key for pairing roads inside a cell without referential IDs."""
    return (
        tuple(sorted(n.strip().lower() for n in r["street_names"])),
        r["start_latlon"],
        r["end_latlon"],
        r["owner_b"],
        r["opp_b"],
    )


def _extract_ac_streets(
    card_dir: Path, road_filter: str, parsers: dict[str, Any]
) -> list[dict[str, Any]]:
    """Extract normalized (state, city, street_name, has_house_list) entries from Data/ac/ac.bin."""
    ac_path = card_dir / "Data" / "ac" / "ac.bin"
    if not ac_path.is_file():
        return []
    ac_mod = parsers["ac_bin"]
    ks = _ensure_kaitaistruct()
    needle = road_filter.lower()
    entries: list[dict[str, Any]] = []
    ac = ac_mod.AcBin.from_file(str(ac_path))
    try:
        if ac.header.section_count < 2:
            return []
        sec0 = ac.section_table[0].body
        # Build global display string lookup (sec 0 grp 8) & name list (grp 7) for state names
        g8_strings: list[str] = []
        if not sec0.groups[8].is_empty:
            g8 = sec0.groups[8]
            for p in range(g8.start_page, g8.start_page + g8.page_count_raw):
                pg = ac_mod.AcBin.GlobalDisplayStringPage(
                    ks.KaitaiStream(io.BytesIO(sec0.page_index[p].page.payload))
                )
                for s in pg.slots:
                    try:
                        g8_strings.append(s.record.text)
                    except Exception:
                        g8_strings.append("")

        state_names: list[str] = []
        if not sec0.groups[1].is_empty:
            g1 = sec0.groups[1]
            for p in range(g1.start_page, g1.start_page + g1.page_count_raw):
                pg = ac_mod.AcBin.StateTablePage(
                    ks.KaitaiStream(io.BytesIO(sec0.page_index[p].page.payload))
                )
                for st in pg.entries:
                    nid = int(st.name_list_id)
                    state_names.append(g8_strings[nid] if 0 <= nid < len(g8_strings) else f"state_{len(state_names)}")

        # Scan regional sections for Group 12 names matching needle
        for sec_idx in range(1, len(ac.section_table)):
            sbody = ac.section_table[sec_idx].body
            st_name = state_names[sec_idx - 1] if (sec_idx - 1) < len(state_names) else f"sec_{sec_idx}"
            if sbody.groups[12].is_empty or sbody.groups[0].is_empty:
                continue

            # Decode regional Group 12 names (fast-skip pages without needle bytes)
            g12 = sbody.groups[12]
            reg_names: dict[int, str] = {}
            name_idx_base = 0
            needle_bytes = needle.encode("utf-8")
            for p in range(g12.start_page, g12.start_page + g12.page_count_raw):
                payload = sbody.page_index[p].page.payload
                if len(payload) < 2:
                    continue
                first_off_raw = struct.unpack_from("<H", payload, 0)[0]
                first_off = first_off_raw & 0x3FFF
                rec_cnt = max(0, first_off // 2 - 1)
                if rec_cnt > 0 and needle_bytes in payload.lower() and (rec_cnt + 1) * 2 <= len(payload):
                    offs_raw = struct.unpack_from(f"<{rec_cnt + 1}H", payload, 0)
                    tok_tbl_off = offs_raw[rec_cnt] & 0x3FFF
                    tokens: list[str] = []
                    if tok_tbl_off + 2 <= len(payload):
                        t_first_raw = struct.unpack_from("<H", payload, tok_tbl_off)[0]
                        t_cnt = max(0, (t_first_raw & 0x7FFF) // 2 - 1)
                        if t_cnt > 0 and tok_tbl_off + (t_cnt + 1) * 2 <= len(payload):
                            t_offs = struct.unpack_from(f"<{t_cnt + 1}H", payload, tok_tbl_off)
                            for ti in range(t_cnt):
                                ts_raw = t_offs[ti]
                                has_dict = (ts_raw & 0x8000) != 0
                                ts = tok_tbl_off + (ts_raw & 0x7FFF)
                                te = tok_tbl_off + (t_offs[ti + 1] & 0x7FFF)
                                if has_dict and ts < te:
                                    # skip v15_be dict_id
                                    ts += 2 if (payload[ts] & 0x80) else 1
                                tokens.append(payload[ts:te].decode("utf-8", errors="replace"))
                    for idx_in_pg in range(rec_cnt):
                        rs_raw = offs_raw[idx_in_pg]
                        has_vf = (rs_raw & 0x8000) != 0
                        rs = rs_raw & 0x3FFF
                        re_ = offs_raw[idx_in_pg + 1] & 0x3FFF
                        pos = rs + 1  # skip u1 language
                        if has_vf and pos < re_:
                            # skip v22_be variant_family
                            if payload[pos] & 0x80:
                                pos += 3
                            else:
                                pos += 2 if (pos + 1 < re_ and (payload[pos + 1] & 0x80)) else 1
                        words: list[str] = []
                        while pos < re_:
                            b0 = payload[pos]
                            pos += 1
                            if b0 & 0x80:
                                if pos < re_:
                                    tid = ((b0 & 0x7F) << 8) | payload[pos]
                                    pos += 1
                                else:
                                    break
                            else:
                                tid = b0
                            if 0 <= tid < len(tokens):
                                words.append(tokens[tid])
                        nm = " ".join(w for w in words if w).strip()
                        if needle in nm.lower():
                            reg_names[name_idx_base + idx_in_pg] = nm
                name_idx_base += rec_cnt

            if not reg_names:
                continue

            g0 = sbody.groups[0]
            for p in range(g0.start_page, g0.start_page + g0.page_count_raw):
                payload = sbody.page_index[p].page.payload
                if len(payload) < 14:
                    continue
                cluster_base, nl_base, _ = struct.unpack_from("<III", payload, 0)
                first_slot_off = struct.unpack_from("<H", payload, 12)[0]
                rec_cnt = max(0, first_slot_off // 2 - 1)
                if rec_cnt == 0 or 12 + (rec_cnt + 1) * 2 > len(payload):
                    continue
                offsets = struct.unpack_from(f"<{rec_cnt + 1}H", payload, 12)
                for idx_s in range(rec_cnt):
                    soff = 12 + offsets[idx_s]
                    if soff + 4 > len(payload):
                        continue
                    flags = payload[soff]
                    pos = soff + 1
                    if flags & 0x04:
                        cluster_delta = struct.unpack_from("<H", payload, pos)[0]
                        pos += 2
                    else:
                        cluster_delta = payload[pos]
                        pos += 1
                    if pos + 3 > len(payload):
                        continue
                    b0, b1, b2 = payload[pos], payload[pos + 1], payload[pos + 2]
                    nl_delta = ((b0 & 0x7F) << 15) | (b1 << 7) | (b2 >> 1)
                    nid = nl_base + nl_delta
                    if nid in reg_names:
                        entries.append(
                            {
                                "state": st_name,
                                "city": f"cluster_{cluster_base + cluster_delta}",
                                "street_name": reg_names[nid],
                                "has_house_list": bool(flags & 0x02),
                            }
                        )
    finally:
        ac.close()
    return entries


def diff_roads(
    golden_dir: Path,
    target_dir: Path,
    parsers: dict[str, Any],
    bbox: tuple[float, float, float, float] | None,
    road_filter: str | None,
) -> dict[str, Any]:
    """Perform spatial/quadtree cell matching and canonical road-level diff."""
    g_cells = _scan_second_index_cells(golden_dir, bbox, families=(0,))
    t_cells = _scan_second_index_cells(target_dir, bbox, families=(0,))

    matched_keys = sorted(set(g_cells) & set(t_cells))
    only_g_cells = sorted(set(g_cells) - set(t_cells))
    only_t_cells = sorted(set(t_cells) - set(g_cells))

    g_huff = _load_huff_decoders(golden_dir, parsers)
    t_huff = _load_huff_decoders(target_dir, parsers)
    road_lower = road_filter.lower() if road_filter else None

    exact_matches = 0
    mismatches: list[dict[str, Any]] = []
    missing_in_target: list[dict[str, Any]] = []
    extra_in_target: list[dict[str, Any]] = []
    field_mismatch_counts: Counter[str] = Counter()

    compare_fields = [
        "street_names",
        "flag_bit6",
        "flag_bit7",
        "owner_b",
        "opp_b",
        "is_compressed",
        "road_type",
        "huff_sym_hex",
        "length_m",
        "fastest_cost",
        "distance_budget",
        "shape_point_count",
        "start_latlon",
        "end_latlon",
        "admin_tags",
        "countries",
        "zips",
    ]

    def _record_pair(ckey: tuple[int, int, int], gr: dict[str, Any], tr: dict[str, Any]) -> None:
        nonlocal exact_matches
        fdiffs = {
            f: {"golden": gr.get(f), "target": tr.get(f)}
            for f in compare_fields
            if gr.get(f) != tr.get(f)
        }
        if not fdiffs:
            exact_matches += 1
        else:
            for f in fdiffs:
                field_mismatch_counts[f] += 1
            mismatches.append(
                {
                    "cell_key": list(ckey),
                    "street_names": gr["street_names"] or tr["street_names"],
                    "diffs": fdiffs,
                }
            )

    # Max endpoint distance squared (~0.002 deg per endpoint => ~220m)
    max_ep_d2 = 2.0 * (0.002 ** 2)

    for ckey in matched_keys:
        g_rec, g_info = g_cells[ckey]
        t_rec, t_info = t_cells[ckey]
        g_roads = _extract_cell_roads(golden_dir, g_rec, g_info, parsers, g_huff, road_lower)
        t_roads = _extract_cell_roads(target_dir, t_rec, t_info, parsers, t_huff, road_lower)
        if not g_roads and not t_roads:
            continue

        g_buckets: dict[tuple[Any, ...], list[dict[str, Any]]] = defaultdict(list)
        t_buckets: dict[tuple[Any, ...], list[dict[str, Any]]] = defaultdict(list)
        for r in g_roads:
            g_buckets[_canonical_road_match_key(r)].append(r)
        for r in t_roads:
            t_buckets[_canonical_road_match_key(r)].append(r)

        g_rem: list[dict[str, Any]] = []
        t_rem: list[dict[str, Any]] = []
        for mk in sorted(set(g_buckets) | set(t_buckets)):
            gl = g_buckets.get(mk, [])
            tl = t_buckets.get(mk, [])
            paired = min(len(gl), len(tl))
            for i in range(paired):
                _record_pair(ckey, gl[i], tl[i])
            g_rem.extend(gl[paired:])
            t_rem.extend(tl[paired:])

        # Fallback: greedy nearest-endpoint pairing within the same cell
        if g_rem and t_rem:
            candidates: list[tuple[float, int, int]] = []
            for gi, gr in enumerate(g_rem):
                gs, ge = gr.get("start_latlon"), gr.get("end_latlon")
                if not gs or not ge:
                    continue
                for ti, tr in enumerate(t_rem):
                    ts, te = tr.get("start_latlon"), tr.get("end_latlon")
                    if not ts or not te:
                        continue
                    d_fwd = (gs[0] - ts[0]) ** 2 + (gs[1] - ts[1]) ** 2 + (ge[0] - te[0]) ** 2 + (ge[1] - te[1]) ** 2
                    d_rev = (gs[0] - te[0]) ** 2 + (gs[1] - te[1]) ** 2 + (ge[0] - ts[0]) ** 2 + (ge[1] - ts[1]) ** 2
                    d2 = min(d_fwd, d_rev)
                    if d2 <= max_ep_d2:
                        candidates.append((d2, gi, ti))
            candidates.sort(key=lambda x: x[0])
            used_g: set[int] = set()
            used_t: set[int] = set()
            for _, gi, ti in candidates:
                if gi in used_g or ti in used_t:
                    continue
                used_g.add(gi)
                used_t.add(ti)
                _record_pair(ckey, g_rem[gi], t_rem[ti])
            g_rem = [r for idx, r in enumerate(g_rem) if idx not in used_g]
            t_rem = [r for idx, r in enumerate(t_rem) if idx not in used_t]

        missing_in_target.extend(g_rem)
        extra_in_target.extend(t_rem)

    result: dict[str, Any] = {
        "bbox": list(bbox) if bbox else None,
        "road_filter": road_filter,
        "cells": {
            "golden_in_scope": len(g_cells),
            "target_in_scope": len(t_cells),
            "matched": len(matched_keys),
            "only_golden": len(only_g_cells),
            "only_target": len(only_t_cells),
        },
        "roads": {
            "exact_matches": exact_matches,
            "mismatches_count": len(mismatches),
            "missing_in_target_count": len(missing_in_target),
            "extra_in_target_count": len(extra_in_target),
            "field_mismatch_counts": dict(field_mismatch_counts.most_common()),
            "mismatches": mismatches[:50],
            "missing_in_target": missing_in_target[:50],
            "extra_in_target": extra_in_target[:50],
        },
    }

    if road_filter:
        g_ac_st = _extract_ac_streets(golden_dir, road_filter, parsers)
        t_ac_st = _extract_ac_streets(target_dir, road_filter, parsers)
        g_ac_keys = Counter((e["state"].lower(), e["city"].lower(), e["street_name"].lower()) for e in g_ac_st)
        t_ac_keys = Counter((e["state"].lower(), e["city"].lower(), e["street_name"].lower()) for e in t_ac_st)
        result["ac_streets"] = {
            "golden_count": len(g_ac_st),
            "target_count": len(t_ac_st),
            "matched_count": sum((g_ac_keys & t_ac_keys).values()),
            "only_golden_count": sum((g_ac_keys - t_ac_keys).values()),
            "only_target_count": sum((t_ac_keys - g_ac_keys).values()),
        }

    return result


def format_human(report: dict[str, Any]) -> str:
    """Render a concise human-readable summary of invariants and diffs."""
    lines: list[str] = []
    g = report["golden"]
    t = report["target"]
    d = report["diff"]

    lines.append(f"Golden: {g['card_dir']}")
    lines.append(f"Target: {t['card_dir']}")
    lines.append("")

    # Invariants
    for label, card in (("Golden", g), ("Target", t)):
        invs = card["invariant_failures"]
        status = "PASS" if not invs else f"FAIL ({len(invs)})"
        lines.append(f"[{label} Invariants] {status}")
        for msg in invs:
            lines.append(f"  - {msg}")

    lines.append("")
    # AC
    g_ac, t_ac = g["ac"], t["ac"]
    lines.append("=== Data/ac/ac.bin ===")
    if g_ac.get("present") and t_ac.get("present"):
        lines.append(
            f"  Golden: v{g_ac['version']} flags={g_ac['flags']} npr={g_ac['names_per_record']} "
            f"sections={g_ac['section_count']} records={g_ac['total_records']} "
            f"countries={g_ac['section_0']['country_count']} states={g_ac['section_0']['state_count']}"
        )
        lines.append(
            f"  Target: v{t_ac['version']} flags={t_ac['flags']} npr={t_ac['names_per_record']} "
            f"sections={t_ac['section_count']} records={t_ac['total_records']} "
            f"countries={t_ac['section_0']['country_count']} states={t_ac['section_0']['state_count']}"
        )
        gg6 = g_ac["section_0"]["groups"][6]
        tg6 = t_ac["section_0"]["groups"][6]
        lines.append(
            f"  sec0_groups[6]: golden pages={gg6['page_count']} lb={gg6.get('logical_bound_first')}..{gg6.get('logical_bound_last')} | "
            f"target pages={tg6['page_count']} lb={tg6.get('logical_bound_first')}..{tg6.get('logical_bound_last')}"
        )
        lines.append(
            f"  sec0 terminal: golden={g_ac['section_0']['terminal_pair']} valid={g_ac['section_0']['has_valid_terminal']} | "
            f"target={t_ac['section_0']['terminal_pair']} valid={t_ac['section_0']['has_valid_terminal']}"
        )
        ac_d = d.get("ac", {})
        if ac_d.get("regional_active_groups_only_golden") or ac_d.get("regional_active_groups_only_target"):
            lines.append(
                f"  Regional active group diff: only_golden={ac_d.get('regional_active_groups_only_golden')} "
                f"only_target={ac_d.get('regional_active_groups_only_target')}"
            )
    else:
        lines.append("  (missing on one or both cards)")

    lines.append("")
    # second_index
    g_si, t_si = g["second_index"], t["second_index"]
    lines.append("=== Data/lmore_data/second_index.binary ===")
    if g_si.get("present") and t_si.get("present"):
        lines.append(
            f"  Golden: cells={g_si['record_count']} non_empty={g_si['non_empty_count']} "
            f"({g_si['occupancy_ratio']*100:.1f}%) depth={g_si['depth_min']}..{g_si['depth_max']} "
            f"families={sorted(map(int, g_si['family_distribution'].keys()))}"
        )
        lines.append(
            f"  Target: cells={t_si['record_count']} non_empty={t_si['non_empty_count']} "
            f"({t_si['occupancy_ratio']*100:.1f}%) depth={t_si['depth_min']}..{t_si['depth_max']} "
            f"families={sorted(map(int, t_si['family_distribution'].keys()))}"
        )
        lines.append(
            f"  Bounds: golden oob=(data:{g_si['bounds_check']['oob_data']}, shapes:{g_si['bounds_check']['oob_shapes']}, attr:{g_si['bounds_check']['oob_attr']}) | "
            f"target oob=(data:{t_si['bounds_check']['oob_data']}, shapes:{t_si['bounds_check']['oob_shapes']}, attr:{t_si['bounds_check']['oob_attr']})"
        )

    lines.append("")
    # minimap
    lines.append("=== Data/minimap/*.mmd ===")
    mm_d = d.get("minimap", {})
    lines.append(
        f"  Files: golden={g['minimap'].get('file_count', 0)} target={t['minimap'].get('file_count', 0)} "
        f"only_golden={mm_d.get('only_golden', [])} only_target={mm_d.get('only_target', [])}"
    )
    for fname, fd in mm_d.get("file_diffs", {}).items():
        parts = [f"{k}:{v['golden']}->{v['target']}" for k, v in fd.items()]
        lines.append(f"  {fname}: {', '.join(parts)}")

    lines.append("")
    # lmore_aux
    lines.append("=== Data/lmore_data/{common_data,tables,shortcuts}.binary ===")
    aux_d = d.get("lmore_aux", {})
    if "common_data_section_diffs" in aux_d:
        lines.append(f"  common_data section diffs: {len(aux_d['common_data_section_diffs'])}/10 sections differ")
        lines.append(f"  literal_langs: {aux_d['literal_langs']['golden']} vs {aux_d['literal_langs']['target']}")
        lines.append(f"  vocal_langs:   {aux_d['vocal_langs']['golden']} vs {aux_d['vocal_langs']['target']}")
    if "tables_diffs" in aux_d:
        lines.append(f"  tables.binary diffs: {len(aux_d['tables_diffs'])}/5 tables differ")
    if "shortcuts" in aux_d:
        lines.append(f"  shortcuts.binary: {aux_d['shortcuts']}")

    road_d = report.get("road_diff")
    if road_d is not None:
        lines.append("")
        lines.append("=== Canonical Road-Level Diff ===")
        lines.append(f"  bbox={road_d.get('bbox')} road_filter={road_d.get('road_filter')!r}")
        cs = road_d["cells"]
        lines.append(
            f"  Cells (family=0): golden={cs['golden_in_scope']} target={cs['target_in_scope']} "
            f"matched={cs['matched']} only_golden={cs['only_golden']} only_target={cs['only_target']}"
        )
        rs = road_d["roads"]
        lines.append(
            f"  Roads: exact_matches={rs['exact_matches']} mismatches={rs['mismatches_count']} "
            f"missing_in_target={rs['missing_in_target_count']} extra_in_target={rs['extra_in_target_count']}"
        )
        if rs.get("field_mismatch_counts"):
            lines.append(f"  Field mismatch counts: {rs['field_mismatch_counts']}")
        for m in rs.get("mismatches", [])[:10]:
            diff_keys = ", ".join(sorted(m["diffs"].keys()))
            lines.append(f"    MISMATCH cell={m['cell_key']} names={m['street_names'][:3]} fields=[{diff_keys}]")
        for r in rs.get("missing_in_target", [])[:5]:
            lines.append(f"    MISSING  cell={r['cell_key']} names={r['street_names'][:3]} pts={r['shape_point_count']} {r['start_latlon']}->{r['end_latlon']}")
        for r in rs.get("extra_in_target", [])[:5]:
            lines.append(f"    EXTRA    cell={r['cell_key']} names={r['street_names'][:3]} pts={r['shape_point_count']} {r['start_latlon']}->{r['end_latlon']}")
        if "ac_streets" in road_d:
            acs = road_d["ac_streets"]
            lines.append(
                f"  AC Streets: golden={acs['golden_count']} target={acs['target_count']} "
                f"matched={acs['matched_count']} only_golden={acs['only_golden_count']} only_target={acs['only_target_count']}"
            )

    return "\n".join(lines)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="Compare a target Ford SYNC 2 navigation card against a golden stock card using Kaitai Struct schemas."
    )
    parser.add_argument("golden", type=Path, help="Path to golden stock card directory")
    parser.add_argument("target", type=Path, help="Path to target/compiled card directory")
    parser.add_argument("--json", action="store_true", help="Emit JSON report")
    parser.add_argument(
        "--bbox",
        type=str,
        default=None,
        help="Spatial bounding box filter: lat0,lon0,lat1,lon1 (enables canonical road-level diff)",
    )
    parser.add_argument(
        "--road",
        type=str,
        default=None,
        help="Case-insensitive street name substring filter (enables canonical road-level diff + AC street diff)",
    )
    parser.add_argument(
        "--ksy-dir",
        type=Path,
        default=DEFAULT_KSY_DIR,
        help=f"Directory for compiled Kaitai Python parsers (default: {DEFAULT_KSY_DIR})",
    )
    parser.add_argument("--ksc", type=str, default=None, help="Path to kaitai-struct-compiler")
    parser.add_argument("--rebuild-ksy", action="store_true", help="Force recompiling .ksy schemas")
    args = parser.parse_args(argv)

    bbox = parse_bbox_arg(args.bbox) if args.bbox else None
    parsers = ensure_ksy_parsers(args.ksy_dir, ksc_path=args.ksc, rebuild=args.rebuild_ksy)
    golden_path = args.golden.resolve()
    target_path = args.target.resolve()
    golden_report = inspect_card(golden_path, parsers)
    target_report = inspect_card(target_path, parsers)
    diff_report = build_diff(golden_report, target_report)

    report: dict[str, Any] = {
        "golden": golden_report,
        "target": target_report,
        "diff": diff_report,
    }
    if bbox is not None or args.road is not None:
        report["road_diff"] = diff_roads(
            golden_path, target_path, parsers, bbox=bbox, road_filter=args.road
        )

    if args.json:
        print(json.dumps(report, indent=2))
    else:
        print(format_human(report))

    has_failures = bool(
        golden_report["invariant_failures"] or target_report["invariant_failures"]
    )
    return 1 if has_failures else 0


if __name__ == "__main__":
    raise SystemExit(main())
