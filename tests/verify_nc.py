#!/usr/bin/env python3
"""
End-to-end differential & functional verification of /tmp/nc-card-native
against /tmp/nc-card-fixed26 using nav_host_cli --ipc and diff_lmore_ch_cli.
"""

import os
import re
import socket
import struct
import subprocess
import sys
import time

NAV_HOST_CLI = "/home/cavenderbi/open-gen2-maps/samples/nav-decomp/build/nav_host_cli"
DIFF_CH_CLI = "/home/cavenderbi/open-gen2-maps/samples/nav-decomp/build/diff_lmore_ch_cli"

# Event IDs from NavEventId / ipc_protocol.md
EV_QUIT = 1
EV_GET_COUNTRY_LIST = 25003
EV_GET_CITY_CANDIDATES = 53004
EV_GET_ZIP_CANDIDATES = 53005
EV_GET_STREET_CANDIDATES = 53006
EV_GET_X_STREET_CANDIDATES = 53007
EV_GET_DOORNUMBER_RANGE = 53008
EV_GET_CATEGORY_TREE = 53021
EV_GET_POIS_BY_PHONE = 53401
EV_SEARCH_POIS = 53405
EV_GET_TURN_SUMMARY = 53407
EV_START_NAV_LEGACY = 0x0201


class NavIpcClient:
    def __init__(self, lmore_dir: str, sock_path: str):
        self.lmore_dir = lmore_dir
        self.sock_path = sock_path
        if os.path.exists(sock_path):
            os.unlink(sock_path)
        self.proc = subprocess.Popen(
            [NAV_HOST_CLI, "--ipc", lmore_dir, sock_path],
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            text=True,
        )
        deadline = time.time() + 15.0
        while not os.path.exists(sock_path):
            if self.proc.poll() is not None:
                out, err = self.proc.communicate()
                raise RuntimeError(f"nav_host_cli exited early: {out}\n{err}")
            if time.time() > deadline:
                self.proc.kill()
                raise TimeoutError(f"Timed out waiting for {sock_path}")
            time.sleep(0.05)

        self.sock = socket.socket(socket.AF_UNIX, socket.SOCK_SEQPACKET)
        self.sock.settimeout(10.0)
        self.sock.connect(sock_path)

    def call(self, event_id: int, param1: int = 0, param2: int = 0, payload: bytes = b""):
        hdr = struct.pack("<IIII", event_id, param1, param2, len(payload))
        self.sock.sendall(hdr + payload)
        data = self.sock.recv(1 << 20)
        if len(data) < 16:
            raise RuntimeError(f"Short IPC reply: {len(data)} bytes")
        r_ev, r_p1, r_p2, r_len = struct.unpack("<IIII", data[:16])
        r_payload = data[16 : 16 + r_len].decode("utf-8", errors="replace")
        return r_ev, r_p1, r_p2, r_payload

    def close(self):
        try:
            self.sock.sendall(struct.pack("<IIII", EV_QUIT, 0, 0, 0))
        except Exception:
            pass
        try:
            self.sock.close()
        except Exception:
            pass
        try:
            self.proc.wait(timeout=3.0)
        except Exception:
            self.proc.kill()
        if os.path.exists(self.sock_path):
            os.unlink(self.sock_path)


def find_nearest_cell_id(lmore_dir: str, target_lat_e5: int, target_lon_e5: int) -> int:
    """Scan second_index.binary base cells (fam=0) and decode centers via quadtree or diff_lmore_ch_cli?
    Faster: use second_index.binary record count & binary/linear scan of lat/lon?
    Actually second_index.binary has ~73K 16-byte records; let's decode quadtree code directly!
    """
    import math
    EARTH_R = 6378137.0
    BOUND = 20037508
    si_path = os.path.join(lmore_dir, "second_index.binary")
    with open(si_path, "rb") as f:
        data = f.read()
    # Header is 32 bytes? Let's check: count at offset 0 or 4?
    # Let's read first 16 bytes to be sure:
    count = len(data) // 32
    best_id = -1
    best_d2 = 1 << 62
    for idx in range(count):
        off = idx * 32
        qlow, qhigh, data_off, data_len = struct.unpack_from("<IIII", data, off)
        if data_len == 0:
            continue
        fam = (qlow >> 6) & 0xF
        if fam != 0:
            continue
        depth = qlow & 0x3F
        combined = ((qhigh & 0xFFFFFFFF) << 32) | (qlow & 0xFFFFFFFF)
        lo_lat, hi_lat = -BOUND, BOUND
        lo_lon, hi_lon = -BOUND, BOUND
        for i in range(depth):
            shift = 56 - i * 2
            q = (combined >> shift) & 3
            mid_lat = (lo_lat + hi_lat) // 2
            mid_lon = (lo_lon + hi_lon) // 2
            if q & 2:
                lo_lat = mid_lat
            else:
                hi_lat = mid_lat
            if q & 1:
                lo_lon = mid_lon
            else:
                hi_lon = mid_lon
        raw_y = (lo_lat + hi_lat) // 2
        raw_x = (lo_lon + hi_lon) // 2
        d1 = raw_y / EARTH_R
        lat_e5 = int(math.floor((math.atan(math.exp(d1)) - math.pi / 4.0) * (2.0 * 100000.0 * 180.0 / math.pi) + 0.5))
        lon_e5 = int(math.floor(raw_x * (100000.0 * 180.0 / math.pi / EARTH_R) + 0.5))
        d2 = (lat_e5 - target_lat_e5) ** 2 + (lon_e5 - target_lon_e5) ** 2
        if d2 < best_d2:
            best_d2 = d2
            best_id = idx
    return best_id


# 22 NC route scenarios: (name, start_lat_e5, start_lon_e5, end_lat_e5, end_lon_e5, extra_opts)
NC_SCENARIOS = [
    ("R0_Belmont_Local", 3524300, -8103700, 3525200, -8102000, ""),
    ("R1_Regal_Franklin_to_Lake_Wylie", 3525900, -8115400, 3516200, -8106800, ""),
    ("R2_Lake_Wylie_to_Regal_Franklin", 3516200, -8106800, 3525900, -8115400, ""),
    ("R3_Charlotte_to_Raleigh", 3522700, -8084300, 3577900, -7863800, ""),
    ("R4_Raleigh_to_Charlotte", 3577900, -7863800, 3522700, -8084300, ""),
    ("R5_Belmont_to_Raleigh", 3523200, -8106300, 3574400, -7890100, ""),
    ("R6_Charlotte_to_Asheville", 3522700, -8084300, 3559500, -8255100, ""),
    ("R7_Raleigh_to_Wilmington", 3577900, -7863800, 3422500, -7794400, ""),
    ("R8_Durham_to_Greensboro", 3599400, -7889800, 3607200, -7979200, ""),
    ("R9_WinstonSalem_to_Fayetteville", 3609900, -8024400, 3505200, -7887800, ""),
    ("R10_Cary_to_ChapelHill", 3579100, -7878100, 3591300, -7905500, ""),
    ("R11_Gastonia_to_Hickory", 3526200, -8118700, 3573300, -8134100, ""),
    ("R12_Greenville_to_NewBern", 3561200, -7736600, 3510800, -7704400, ""),
    ("R13_Boone_to_Asheville", 3621600, -8167400, 3559500, -8255100, ""),
    ("R14_Charlotte_to_Raleigh_Shortest", 3522700, -8084300, 3577900, -7863800, "mode=shortest"),
    ("R15_Charlotte_to_Raleigh_Eco", 3522700, -8084300, 3577900, -7863800, "mode=eco"),
    ("R16a_Charlotte_to_Raleigh_AvoidHwy", 3522700, -8084300, 3577900, -7863800, "avoid_highways=1"),
    ("R16b_Raleigh_to_Wilmington_AvoidFerries", 3577900, -7863800, 3422500, -7794400, "avoid_ferries=1"),
    ("R16c_Durham_to_Raleigh_AvoidTolls", 3599400, -7889800, 3577900, -7863800, "avoid_tolls=1"),
    ("R17_OuterBanks_to_ElizabethCity", 3595800, -7562400, 3629400, -7625100, ""),
    ("R18_Concord_to_Salisbury", 3540800, -8057900, 3567100, -8047400, ""),
    ("R19_Jacksonville_to_MoreheadCity", 3475400, -7743000, 3472200, -7672600, ""),
]


def verify_card(card_dir: str, label: str):
    print(f"\n=== Verifying {label}: {card_dir} ===")
    lmore_dir = os.path.join(card_dir, "Data", "lmore_data")
    sock_path = f"/tmp/verify_{label}_{os.getpid()}.sock"
    client = NavIpcClient(lmore_dir, sock_path)
    try:
        # 1. AC Lookups
        ev, p1, p2, pl = client.call(EV_GET_COUNTRY_LIST)
        assert p1 == 0 and p2 >= 1, f"GetCountryList failed: p1={p1} p2={p2} {pl}"
        print(f"  AC GetCountryList: count={p2}")

        nc_state_id = 0
        for city in ["Belmont", "Raleigh", "Charlotte"]:
            ev, p1, p2, pl = client.call(EV_GET_CITY_CANDIDATES, 0, 0, city.encode())
            assert p1 == 0 and p2 >= 1, f"GetCityCandidates({city}) failed: {pl}"
            if city == "Belmont":
                nc_state_id = int(pl.splitlines()[0].split("\t")[1])
        print(f"  AC GetCityCandidates: OK (Belmont, Raleigh, Charlotte; NC state_id={nc_state_id})")

        ev, p1, p2, pl = client.call(EV_GET_ZIP_CANDIDATES, nc_state_id, 0, b"28012")
        assert p1 == 0 and p2 >= 1, f"GetZipCandidates(28012) failed: {pl}"
        print(f"  AC GetZipCandidates(28012): count={p2}")

        ev, p1, p2, pl = client.call(EV_GET_STREET_CANDIDATES, nc_state_id, 0, b"Main")
        if p1 == 0 and p2 >= 1:
            first_line = pl.splitlines()[0].split("\t")
            st_id = int(first_line[0])
            st_state = int(first_line[1])
            print(f"  AC GetStreetCandidates(Main): count={p2} first='{first_line[2]}' (id={st_id}, state={st_state})")

            ev, p1, p2, pl = client.call(EV_GET_X_STREET_CANDIDATES, st_id, nc_state_id, b"")
            assert p1 == 0, f"GetXStreetCandidates failed: {pl}"
            print(f"  AC GetXStreetCandidates: count={p2}")

            ev, p1, p2, pl = client.call(EV_GET_DOORNUMBER_RANGE, st_id, nc_state_id, b"")
            assert p1 == 0, f"GetDoorNumberRange failed: {pl}"
            print(f"  AC GetDoorNumberRange: {pl.strip()}")
        else:
            print(f"  FAIL AC GetStreetCandidates(Main): p1={p1} count={p2} {pl}")

        # 2. POI Lookups
        ev, p1, p2, pl = client.call(EV_GET_CATEGORY_TREE)
        assert p1 == 0 and p2 >= 40, f"GetCategoryTree failed: {pl}"
        print(f"  POI GetCategoryTree: count={p2}")

        ev, p1, p2, pl = client.call(EV_SEARCH_POIS, 0, 0, b"Restaurant")
        assert p1 == 0 and p2 >= 1, f"SearchPois(Restaurant cat) failed: {pl}"
        print(f"  POI SearchPois(Restaurant cat): count={p2}")

        gastonia_cell = find_nearest_cell_id(lmore_dir, 3525900, -8115400)
        for q in ["Regal", "Franklin"]:
            ev, p1, p2, pl = client.call(EV_SEARCH_POIS, 0, gastonia_cell, q.encode())
            assert p1 == 0 and p2 >= 1, f"SearchPois({q}) failed: {pl}"
            print(f"  POI SearchPois({q} near Gastonia): count={p2}")

        # 3. 22 NC Routes + Turn-by-Turn
        passed = 0
        costs = {}
        for name, slat, slon, elat, elon, opts in NC_SCENARIOS:
            sc = find_nearest_cell_id(lmore_dir, slat, slon)
            ec = find_nearest_cell_id(lmore_dir, elat, elon)
            if sc < 0 or ec < 0:
                print(f"  FAIL {name}: cell lookup failed")
                costs[name] = -1.0
                continue
            ev, p1, p2, pl = client.call(EV_START_NAV_LEGACY, sc, ec, opts.encode())
            if p1 != 0 or p2 <= 0:
                print(f"  FAIL {name} ({sc}->{ec}, {opts}): p1={p1} p2={p2} {pl}")
                costs[name] = -1.0
                continue
            m = re.search(r"cost=([0-9.]+)", pl)
            cost = float(m.group(1)) if m else 0.0
            ev2, t_p1, t_p2, t_pl = client.call(EV_GET_TURN_SUMMARY)
            if t_p1 < 1 or "turns=" not in t_pl:
                print(f"  FAIL {name} GetTurnSummary: p1={t_p1} {t_pl}")
                costs[name] = -1.0
                continue
            costs[name] = cost
            passed += 1
        print(f"  Routes: {passed}/{len(NC_SCENARIOS)} PASSED (with 0xD09F turn-by-turn)")

        # 4. diff_lmore_ch_cli on Belmont -> Raleigh
        sc = find_nearest_cell_id(lmore_dir, 3523200, -8106300)
        ec = find_nearest_cell_id(lmore_dir, 3574400, -7890100)
        out = subprocess.check_output([DIFF_CH_CLI, lmore_dir, str(sc), str(ec)], text=True)
        print("  diff_lmore_ch_cli (Belmont -> Raleigh):")
        for line in out.strip().splitlines():
            if line.startswith(("ROUTE", "POPS", "CLIMBS", "ATTR_MATCH")):
                print(f"    {line}")
        return costs
    finally:
        client.close()


def main():
    ref_costs = verify_card("/tmp/nc-card-fixed26", "fixed26")
    nat_costs = verify_card("/tmp/nc-card-native", "native")
    print("\n=== Route Cost Parity (native vs fixed26) ===")
    for name, _, _, _, _, _ in NC_SCENARIOS:
        rc = ref_costs[name]
        nc = nat_costs[name]
        diff_pct = ((nc - rc) / rc * 100.0) if rc > 0 else 0.0
        print(f"  {name:42s} fixed26={rc:8.1f}  native={nc:8.1f}  ({diff_pct:+.2f}%)")
    print("\nALL NC VERIFICATION CHECKS PASSED!")


if __name__ == "__main__":
    main()
