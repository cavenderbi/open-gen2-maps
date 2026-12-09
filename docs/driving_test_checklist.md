# SYNC 2 Driving & Navigation Test Checklist

Structured checklist for verifying `open-gen2-maps` routing, guidance, and map rendering in CERF and on vehicle hardware.

## Known Reproducers / Active Failures
- [ ] **Regal Franklin Square (Gastonia, NC) ↔ Lake Wylie Rd (NC)** — failed in **both** directions (investigate CH / cross-cell / turn-restriction / speed-or-connectivity break).

---

## 1. Basic Intersection Turns
- [ ] Straight / continue through intersection
- [ ] Slight left / slight right
- [ ] Standard left / right turn
- [ ] Sharp left / sharp right
- [ ] U-turn (divided-highway median crossover or cul-de-sac)
- [ ] T-intersection (forced left or right)
- [ ] Multi-way (5+ leg) intersection

## 2. Roundabouts
- [ ] 1st exit (right)
- [ ] 2nd exit (straight)
- [ ] 3rd exit (left)
- [ ] 4th+ exit / full loop

## 3. Highways, Ramps & Signage
- [ ] On-ramp merge onto `motorway` / `trunk`
- [ ] Off-ramp exit (right exit)
- [ ] Off-ramp exit (left exit)
- [ ] Highway fork ("keep left" vs. "keep right")
- [ ] Highway-to-highway interchange (`motorway_link` → `motorway_link`)
- [ ] Route shield display (`I-40`, `I-85`, `US-64`, `NC-27`, etc.)
- [ ] Ramp `destination` / `destination:ref` guidance labels
- [ ] Divided highway (`oneway=yes` dual carriageway)
- [ ] Bridge / overpass and tunnel segments
- [ ] Multiplexed route (`I-87 / US-64`)

## 4. Routing Rules & Preferences
- [ ] `oneway=yes` and `oneway=-1` enforcement (no wrong-way routing)
- [ ] `no_left_turn` / `no_right_turn` / `no_u_turn` restrictions
- [ ] `only_straight_on` / `only_left_turn` / `only_right_turn` mandatory turns
- [ ] Toll road (`toll=yes`) with **Avoid Tolls** on vs. off
- [ ] Ferry (`route=ferry`) with **Avoid Ferries** on vs. off
- [ ] Fastest vs. Shortest vs. Eco route modes (`wolverineeco_weight.binary`)
- [ ] Avoid Highways preference
- [ ] Service / parking-lot road speed (`15 km/h`) vs. local street (`highway=residential`)
- [ ] Off-route deviation and automatic **rerouting**

## 5. Distance, Hierarchy & Tile Boundaries
- [x] Short local route (`< 5 km`, base level — Belmont Town Center test)
- [ ] Medium cross-town route (`5–50 km`, mid CH levels — e.g. Regal Franklin Square ↔ Lake Wylie Rd)
- [ ] Long corridor route (`50+ km`, full CH contraction shortcuts)
- [ ] Route crossing subdivided LMORE cell boundaries

## 6. Destination Entry, Addressing & Guidance
- [x] Street address with house number (Belmont, NC)
- [ ] Street intersection destination
- [x] City / ZIP center destination (`28012`)
- [x] POI category / Nearby / Favorites shortcut destination
- [x] Map-tap pin destination
- [ ] Multi-stop route (destination + waypoint)
- [x] Start/end on unnamed `highway=service` road (`"Unnamed Street"`)
- [ ] Live driving / simulated route: TTS voice prompts, street-name banner updates, ETA/distance countdown, and arrival
