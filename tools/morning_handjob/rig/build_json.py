import sys, json, pickle, copy, re
import numpy as np
SP = sys.argv[1]; OUT = sys.argv[2]
sys.argv = [sys.argv[0], SP]
exec(open(SP + "/rig/gen.py").read())
from rig import _num

frames = pickle.load(open(SP + "/rig/frames.pkl", "rb"))
ts = np.array([f[0] for f in frames])

def fmt_t(t):
    s = ("%.4f" % t).rstrip("0")
    return s + "0" if s.endswith(".") else s
def r4(v): return [round(float(x), 4) for x in v]

def rdp(t, v, eps):
    """Ramer-Douglas-Peucker on (t, v[N,3]) using linear-interpolation error in every component."""
    keep = np.zeros(len(t), bool); keep[0] = keep[-1] = True
    stack = [(0, len(t) - 1)]
    while stack:
        a, b = stack.pop()
        if b <= a + 1: continue
        f = (t[a + 1:b] - t[a]) / (t[b] - t[a])
        interp = v[a] + (v[b] - v[a]) * f[:, None]
        err = np.abs(v[a + 1:b] - interp).max(axis=1)
        i = int(err.argmax())
        if err[i] > eps:
            keep[a + 1 + i] = True; stack += [(a, a + 1 + i), (a + 1 + i, b)]
    return keep

def unwrap_rot(arr):
    out = np.degrees(np.unwrap(np.radians(arr), axis=0))
    shift = np.round(np.median(out, axis=0) / 360.0) * 360.0
    return out - shift

EPS = {"rotation": 0.03, "position": 0.004, "scale": 0.004}

def bake_channel(bone, ch):
    key = {"rotation": "rot", "position": "pos", "scale": "scale"}[ch]
    vals = []
    for t, pose in frames:
        pz = pose.get(bone, {})
        vals.append(pz.get(key))
    if any(v is None for v in vals): return None
    arr = np.array(vals, float)
    if ch == "rotation": arr = unwrap_rot(arr)
    keep = rdp(ts, arr, EPS[ch])
    return {fmt_t(ts[i]): r4(arr[i]) for i in range(len(ts)) if keep[i]}

def has_molang(data):
    return "query." in json.dumps(data)

# ---------- step-scale mouth state bones (e-conditional visibility toggles)
def state_at(expr_vec, t):
    env = {"_s": 0.0, "_e": E_of(t)}
    return [float(x) if isinstance(x, (int, float)) else float(_num(x.replace("&&", " and ").replace("||", " or "), env)) for x in expr_vec]

def _num2(x, env):
    return _num(x.replace("&&", " and ").replace("||", " or "), env)

def bake_step_scale(chdata):
    items = sorted(chdata.items(), key=lambda kv: float(kv[0]))
    env_keys = [(float(k), v) for k, v in items if isinstance(v, dict) and "post" in v and has_molang(v)]
    if not env_keys: return None
    t0 = min(k for k, v in env_keys if has_molang(v.get("post", [])) or True)
    posts = [v["post"] for k, v in env_keys if has_molang(v["post"])]
    expr = posts[0]
    t_first = min(k for k, v in env_keys if has_molang(v["post"]))
    t_last = max(k for k, v in env_keys if has_molang(v["pre"]))
    def st(t):
        env = {"_s": 0.0, "_e": E_of(t)}
        return [float(_num2(x, env)) if isinstance(x, str) else float(x) for x in expr]
    out = {}
    for k, v in items:
        tk = float(k)
        if tk < t_first - 1e-9 or tk > t_last + 1e-9:
            out[fmt_t(tk)] = copy.deepcopy(v)
    # window keys
    prev = st(t_first)
    first_pre = [v for kk, v in items if abs(float(kk) - t_first) < 1e-9][0]
    out[fmt_t(t_first)] = {"pre": first_pre["pre"] if "pre" in first_pre else prev, "post": prev}
    for t in np.arange(t_first, t_last, 1 / 240.0):
        cur = st(float(t))
        if cur != prev:
            out[fmt_t(round(float(t), 3))] = {"pre": prev, "post": cur}; prev = cur
    last_v = [v for kk, v in items if abs(float(kk) - t_last) < 1e-9][0]
    out[fmt_t(t_last)] = {"pre": prev, "post": last_v["post"] if "post" in last_v else prev}
    return dict(sorted(out.items(), key=lambda kv: float(kv[0])))

# ---------- assemble cw
BAKE_ALWAYS = {"armL", "lowerArmL", "armR", "lowerArmR", "torso", "cock"}
cw = copy.deepcopy(CW)
new_bones = {}
for bone, chans in CW["bones"].items():
    nb = {}
    for ch, data in chans.items():
        molang = has_molang(data)
        if ch == "scale" and molang:
            baked = bake_step_scale(data)
            if baked is None:   # smooth e-dependent scale
                baked = bake_channel(bone, ch)
            nb[ch] = baked
        elif molang or (bone in BAKE_ALWAYS and ch in ("rotation", "position")):
            nb[ch] = bake_channel(bone, ch)
        else:
            nb[ch] = copy.deepcopy(data)
    new_bones[bone] = nb
cw["bones"] = new_bones
assert not has_molang(cw), "molang left in cw"

# ---------- mirror (ccw)
def mirror_vec(ch, v):
    if ch == "rotation": return [v[0], -v[1], -v[2]]
    if ch == "position": return [-v[0], v[1], v[2]]
    return list(v)
def mirror_val(ch, val):
    if isinstance(val, dict):
        return {k: (mirror_val(ch, x) if k in ("vector", "pre", "post") else x) for k, x in val.items()}
    return mirror_vec(ch, val) if isinstance(val, list) and len(val) == 3 else val
def mirror_anim(a):
    m = copy.deepcopy(a); m["bones"] = {}
    for bone, chans in a["bones"].items():
        nb = {}
        for ch, data in chans.items():
            if isinstance(data, dict) and not ({"vector", "pre", "post"} & set(data)):
                nb[ch] = {k: mirror_val(ch, v) for k, v in data.items()}
            else:
                nb[ch] = mirror_val(ch, data)
        m["bones"][mirror_name(bone)] = nb
    return m
ccw = mirror_anim(cw)

out = {"format_version": "1.8.0", "animations": {
    "animation.jenny.shared_sleep_cw": SOL["animation.jenny.shared_sleep_cw"],
    "animation.jenny.shared_sleep_ccw": SOL["animation.jenny.shared_sleep_ccw"],
    "animation.jenny.morning_handjob_cw": cw,
    "animation.jenny.morning_handjob_ccw": ccw}}
json.dump(out, open(OUT, "w"), indent=None, separators=(",", ":"))
nk = sum(len(c) for a in (cw,) for b in a["bones"].values() for c in b.values() if isinstance(c, dict))
print("wrote", OUT, "bytes", len(json.dumps(out)), "cw keys ~", nk)
