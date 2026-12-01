#!/usr/bin/env python3
"""Move GeckoLib 3 assets to GeckoLib 5 layout and repair exporter leftovers.
Port of the conversion rules in wiarty/jenny-mod-26.3 (MIT) gradle/original-assets.gradle.
usage: convert_assets.py <assets/sexmod dir>   (idempotent: skips if sources are gone)"""
import json, os, re, sys, shutil
from decimal import Decimal
root = sys.argv[1]
SKIP = re.compile(r"mang|goblin|kobold", re.I)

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
        if "rape" in name.lower(): continue
        c = dict(clip)
        if c.get("bones"): c["bones"] = fix(c["bones"])
        se = c.get("sound_effects")
        if isinstance(se, dict):
            c["sound_effects"] = {k: se[k] for k in sorted(se, key=lambda k: Decimal(k))}
        kept[name] = c
    d["animations"] = kept
    return d

def convert_geo(d):
    geos = d.get("minecraft:geometry")
    if geos:
        bones = geos[0]["bones"]
        names = {b["name"] for b in bones}
        if "Head2" in names and "boyCam" not in names:
            bones.append({"name": "boyCam", "parent": "Head2", "pivot": [0, 26.25, -19.5]})
    return d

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
