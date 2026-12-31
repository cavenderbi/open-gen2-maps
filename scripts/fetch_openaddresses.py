#!/usr/bin/env python3
"""Fetch and incrementally cache OpenAddresses GeoJSON layers for a map region in parallel."""

import argparse
from concurrent.futures import ThreadPoolExecutor, as_completed
import gzip
import json
import os
from pathlib import Path
import shutil
import sys
import urllib.request

REGION_COUNTRIES = {
    "us-east": {"us"},
    "us-west": {"us"},
    "canada": {"ca", "pm", "gl"},
    "mexico": {"mx"},
    "central-america": {"bz", "cr", "sv", "gt", "hn", "ni", "pa", "cu", "do", "ht", "jm", "pr", "tt", "bs", "bb", "ky"},
    "south-america": {"ar", "bo", "br", "cl", "co", "ec", "fk", "gf", "gy", "py", "pe", "sr", "uy", "ve"},
    "dach": {"de", "at", "ch", "li"},
    "france": {"fr", "mc"},
    "benelux": {"nl", "be", "lu"},
    "britain-and-ireland": {"gb", "ie", "im", "gg", "je"},
    "italy-iberia": {"it", "es", "pt", "ad", "gi", "sm", "va"},
    "eastern-europe": {
        "al", "ba", "bg", "by", "cy", "cz", "gr", "hr", "hu", "md", "me", "mk", "pl", "ro", "rs",
        "si", "sk", "ua", "xk",
    },
    "nordic-europe": {
        "ax", "dk", "ee", "fi", "fo", "is", "lt", "lv", "no", "se",
    },
    "east-asia": {"cn", "hk", "jp", "kp", "kr", "mn", "mo", "tw"},
    "southeast-asia": {"bn", "id", "kh", "la", "mm", "my", "ph", "sg", "th", "tl", "vn"},
    "south-west-asia": {
        "ae", "af", "bd", "bh", "bt", "il", "in", "iq", "ir", "jo", "kw", "lb", "lk", "mv", "np",
        "om", "pk", "ps", "qa", "sa", "sy", "ye",
    },
    "africa": {
        "ao", "bf", "bi", "bj", "bw", "cd", "cf", "cg", "ci", "cm", "cv", "dj", "dz", "eg", "eh",
        "er", "et", "ga", "gh", "gm", "gn", "gq", "gw", "ke", "km", "lr", "ls", "ly", "ma", "mg",
        "ml", "mr", "mu", "mw", "mz", "na", "ne", "ng", "re", "rw", "sc", "sd", "sl", "sn", "so",
        "ss", "st", "sz", "td", "tg", "tn", "tz", "ug", "yt", "za", "zm", "zw",
    },
    "australia-oceania": {"au", "fj", "fm", "gu", "ki", "mh", "mp", "nc", "nf", "nr", "nu", "nz", "pf", "pg", "pw", "sb", "tk", "to", "tv", "vu", "wf", "ws"},
}

API_DATA_URL = "https://batch.openaddresses.io/api/data"
JOB_OUTPUT_URL = "https://v2.openaddresses.io/batch-prod/job/{job}/source.geojson.gz"


def fetch_one(entry: dict, out_dir: Path, prev: dict | None) -> tuple[str, int, str, str]:
    source = entry["source"]
    job = entry["job"]
    updated = entry.get("updated", "")
    slug = source.replace("/", "__")
    out_file = out_dir / f"{slug}.geojson"

    if prev and prev.get("job") == job and out_file.exists() and out_file.stat().st_size > 0:
        return source, job, updated, "cached"

    url = JOB_OUTPUT_URL.format(job=job)
    tmp_gz = out_dir / f"{slug}.geojson.gz.part"
    tmp_out = out_dir / f"{slug}.geojson.part"
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "open-gen2-maps/1.0"})
        with urllib.request.urlopen(req, timeout=120) as resp, open(tmp_gz, "wb") as f:
            shutil.copyfileobj(resp, f, length=1024 * 1024)
        with gzip.open(tmp_gz, "rb") as gz_in, open(tmp_out, "wb") as f_out:
            shutil.copyfileobj(gz_in, f_out, length=1024 * 1024)
        tmp_gz.unlink(missing_ok=True)
        os.replace(tmp_out, out_file)
        return source, job, updated, "downloaded"
    except Exception as exc:
        tmp_gz.unlink(missing_ok=True)
        tmp_out.unlink(missing_ok=True)
        return source, job, updated, f"warn:{exc}"


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--region", required=True, choices=sorted(REGION_COUNTRIES.keys()))
    ap.add_argument("--out", required=True)
    ap.add_argument("--workers", type=int, default=8)
    args = ap.parse_args()

    out_dir = Path(args.out)
    out_dir.mkdir(parents=True, exist_ok=True)
    meta_path = out_dir / ".oa_meta.json"
    meta = {}
    if meta_path.exists():
        try:
            meta = json.loads(meta_path.read_text(encoding="utf-8"))
        except Exception:
            meta = {}

    req = urllib.request.Request(API_DATA_URL, headers={"User-Agent": "open-gen2-maps/1.0"})
    with urllib.request.urlopen(req, timeout=30) as resp:
        catalog = json.loads(resp.read().decode("utf-8"))

    countries = REGION_COUNTRIES[args.region]
    targets = [
        r for r in catalog
        if r.get("layer") == "addresses"
        and r.get("job")
        and r.get("source", "").split("/")[0].lower() in countries
        and (r.get("size") or 0) > 0
    ]

    print(f"[openaddresses] region={args.region} sources={len(targets)} workers={args.workers}", flush=True)
    downloaded = 0
    cached = 0
    failed = 0
    with ThreadPoolExecutor(max_workers=max(1, args.workers)) as pool:
        futs = [pool.submit(fetch_one, entry, out_dir, meta.get(entry["source"])) for entry in targets]
        for fut in as_completed(futs):
            src, job, updated, status = fut.result()
            if status == "downloaded":
                meta[src] = {"job": job, "updated": updated}
                downloaded += 1
            elif status == "cached":
                cached += 1
            else:
                failed += 1

    meta_path.write_text(json.dumps(meta, indent=2), encoding="utf-8")
    print(
        f"[openaddresses] done: downloaded={downloaded} cached={cached} skipped_err={failed}",
        flush=True,
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
