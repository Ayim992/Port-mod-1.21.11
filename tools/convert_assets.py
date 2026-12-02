#!/usr/bin/env python3
"""Move GeckoLib 3 assets to GeckoLib 5 layout and repair exporter leftovers.
Port of the conversion rules in wiarty/jenny-mod-26.3 (MIT) gradle/original-assets.gradle.
usage: convert_assets.py <assets/sexmod dir>   (idempotent: skips if sources are gone)"""
import json, os, re, sys, shutil
from decimal import Decimal
root = sys.argv[1]
# Every character is converted. SEXMOD_SKIP="regex" (environment) leaves matching files out, for partial conversions.
SKIP = re.compile(os.environ.get("SEXMOD_SKIP") or r"^(?!)", re.I)

def is_timeline(o):
    return isinstance(o, dict) and o and all(re.fullmatch(r"-?\d+(\.\d+)?", k) for k in o)

def fix_value(s):
    if re.fullmatch(r"\s*[A-Za-z_]+\s*", s): return 0
    s = re.sub(r"(?i)\s*[+\-]\s*ease[a-z]+\b", "", s)
    s = re.sub(r"(?i)\bease[a-z]+\s*[+\-]\s*", "", s)
    s = re.sub(r"\s*[-+*/]\s*\.?\s*$", "", s)
    s = re.sub(r"\bNaN\b", "0", s)
    s = re.sub(r"\s*[+\-]\s*(pitch|yaw)\b", "", s)
    try: return float(Decimal(s)) if "." in s else int(Decimal(s))
    except Exception: return s

def fix(o):
    if isinstance(o, dict):
        keys = sorted(o, key=lambda k: Decimal(k)) if is_timeline(o) else list(o)
        out = {k: (o[k] if k == "easing" else fix(o[k])) for k in keys}
        if is_timeline(o) and Decimal(keys[0]) > 0:
            first = out[keys[0]]
            vec = first
            if isinstance(first, dict):
                vec = first.get("pre") or first.get("vector") or first.get("post")
            if isinstance(vec, dict): vec = vec.get("vector")
            out = {"0.0": {"vector": vec}, **out}
        return out
    if isinstance(o, list): return [fix(x) for x in o]
    if isinstance(o, str): return fix_value(o)
    return o

def convert_anim(d):
    kept = {}
    for name, clip in d["animations"].items():
        # Galath's act clips keep their original names (the wild pounce uses them) and get neutral aliases for the
        # owner-chosen "cowgirl" scene: cowgirl_intro, cowgirl0..2, cowgirl_cum, cowgirl_cum_idle.
        low = name.lower()
        alias = None
        if "rape" in low and "rape_prepare" not in low and "rape_charge" not in low:
            alias = name.replace("rape_cum_idle", "cowgirl_cum_idle").replace("rape_cum", "cowgirl_cum").replace("rape_intro", "cowgirl_intro")
            alias = re.sub(r"rape(\d)", r"cowgirl\1", alias)
            if "rape" in alias.lower(): alias = None
        if alias is not None:
            ac = dict(clip)
            if ac.get("bones"): ac["bones"] = fix(ac["bones"])
            se = ac.get("sound_effects")
            if isinstance(se, dict):
                ac["sound_effects"] = {k: se[k] for k in sorted(se, key=lambda k: Decimal(k))}
            kept[alias] = ac
        c = dict(clip)
        if c.get("bones"): c["bones"] = fix(c["bones"])
        se = c.get("sound_effects")
        if isinstance(se, dict):
            c["sound_effects"] = {k: se[k] for k in sorted(se, key=lambda k: Decimal(k))}
        kept[name] = c
    d["animations"] = kept
    return d

# Galath's wing membrane. The original draws it as a mesh through the empty "wingRV0..13" vertex bones; GeckoLib has no
# such pass, so the same sprite (the bat wing in galath.png, u 16..32, v 8..16 of the 64x64 uv space) goes onto thin
# panels, one per wing segment so the membrane follows the segments when the wing flexes.
WING_SPRITE = (16.0, 8.0, 32.0, 16.0)
WING_SEGMENTS = (("", 22.70058, 29.70058), ("2", 29.70058, 36.70058), ("3", 36.70058, 43.70058))

def add_wing_membrane(bones):
    names = {b["name"] for b in bones}
    if "wingRV0" not in names or "wingRmembrane0" in names: return
    u0, v0, u1, v1 = WING_SPRITE
    z = 2.26963
    for side, spine, outer, rotation in (("R", -2.61898, -10.69398, -90), ("L", 2.61898, 10.69398, 90)):
        for index, (suffix, y0, y1) in enumerate(WING_SEGMENTS):
            f0, f1 = (y0 - WING_SEGMENTS[0][1]) / 21.0, (y1 - WING_SEGMENTS[0][1]) / 21.0
            width, height = abs(outer - spine), y1 - y0
            cx, cy = (spine + outer) / 2.0, (y0 + y1) / 2.0
            # u runs from the shoulder (u1) to the tip (u0) as y rises
            near, far = u1 - (u1 - u0) * f0, u1 - (u1 - u0) * f1
            lo, hi = (far, near) if rotation < 0 else (near, far)   # u grows along the cube's local x
            south = {"uv": [lo, v0], "uv_size": [hi - lo, v1 - v0]}
            north = {"uv": [hi, v0], "uv_size": [lo - hi, v1 - v0]}
            edge = {"uv": [u1, v0], "uv_size": [0.01, 0.01]}
            bones.append({"name": f"wing{side}membrane{index}", "parent": f"wing{side}{suffix}", "pivot": [cx, cy, z],
                          "cubes": [{"origin": [cx - height / 2.0, cy - width / 2.0, z - 0.01], "size": [height, width, 0.02],
                                     "pivot": [cx, cy, z], "rotation": [0, 0, rotation],
                                     "uv": {"north": north, "south": south, "east": edge, "west": edge, "up": edge, "down": edge}}]})

def convert_geo(d):
    geos = d.get("minecraft:geometry")
    if geos:
        bones = geos[0]["bones"]
        names = {b["name"] for b in bones}
        if "Head2" in names and "boyCam" not in names:
            bones.append({"name": "boyCam", "parent": "Head2", "pivot": [0, 26.25, -19.5]})
        add_wing_membrane(bones)
    return d

if len(sys.argv) == 3 and sys.argv[1] == "--patch-geo":
    # re-apply the geo repairs to an already converted file (the original sources are gone after the first run)
    d = json.load(open(sys.argv[2], encoding="utf-8"))
    json.dump(convert_geo(d), open(sys.argv[2], "w", encoding="utf-8"), separators=(",", ":"))
    print("patched", sys.argv[2])
    sys.exit(0)

n = 0
for src, dst, fn in (("animations", "geckolib/animations", convert_anim), ("geo", "geckolib/models", convert_geo)):
    base = os.path.join(root, src)
    if not os.path.isdir(base): continue
    for dp, _, files in os.walk(base):
        for f in files:
            p = os.path.join(dp, f)
            rel = os.path.relpath(p, base)
            if SKIP.search(rel) or not f.endswith(".json"): continue
            d = json.load(open(p, encoding="utf-8"))
            out = os.path.join(root, dst, rel)
            os.makedirs(os.path.dirname(out), exist_ok=True)
            json.dump(fn(d), open(out, "w", encoding="utf-8"), separators=(",", ":"))
            n += 1
    shutil.rmtree(base)
# drop textures of excluded characters
for dp, dn, files in os.walk(os.path.join(root, "textures")):
    for name in list(dn) + files:
        if SKIP.search(name):
            p = os.path.join(dp, name); shutil.rmtree(p, ignore_errors=True) if os.path.isdir(p) else os.remove(p)
print("converted", n, "files")
