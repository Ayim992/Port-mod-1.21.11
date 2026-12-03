import json, math, re
import numpy as np

def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1,0,0],[0,c,-s],[0,s,c]], float)
def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c,0,s],[0,1,0],[-s,0,c]], float)
def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c,-s,0],[s,c,0],[0,0,1]], float)

def euler_file(r):
    """file-degree [x,y,z] -> 3x3 rotation in S space (x right, y up, z back). Blockbench convention."""
    ax, ay, az = [math.radians(v) for v in r]
    return rz(az) @ ry(-ay) @ rx(-ax)

def T(v):
    m = np.eye(4); m[:3,3] = v; return m
def R4(r3):
    m = np.eye(4); m[:3,:3] = r3; return m
def S(p):  # file point -> S space
    return np.array([-p[0], p[1], p[2]], float)

class Rig:
    def __init__(self, path):
        g = json.load(open(path))["minecraft:geometry"][0]
        self.bones = {b["name"]: b for b in g["bones"]}
        self.order = [b["name"] for b in g["bones"]]
        self.kids = {}
        for n, b in self.bones.items():
            self.kids.setdefault(b.get("parent"), []).append(n)
    def chain(self, n):
        out = []
        while n is not None:
            out.append(n); n = self.bones[n].get("parent")
        return out[::-1]
    def world(self, pose):
        """pose: {bone: dict(rot=[..],pos=[..])}. returns {bone: 4x4 world matrix (S space)}"""
        W = {}
        for n in self.order:
            b = self.bones[n]
            p = S(b.get("pivot") or [0,0,0])
            br = b.get("rotation") or [0,0,0]
            pz = pose.get(n, {})
            ar = pz.get("rot") or [0,0,0]
            ap = pz.get("pos") or [0,0,0]
            rot = [br[i] + ar[i] for i in range(3)]
            m = T(p + np.array([-ap[0], ap[1], ap[2]])) @ R4(euler_file(rot)) @ T(-p)
            par = b.get("parent")
            W[n] = (W[par] if par else np.eye(4)) @ m
        return W
    def cube_corners(self, bone, cube, W):
        o = cube["origin"]; s = cube["size"]; inf = cube.get("inflate") or 0
        lo = np.array(o) - inf; hi = np.array(o) + np.array(s) + inf
        pts = []
        for ix in (0,1):
            for iy in (0,1):
                for iz in (0,1):
                    pts.append([ (hi if ix else lo)[0], (hi if iy else lo)[1], (hi if iz else lo)[2] ])
        pts = np.array(pts)
        m = np.eye(4)
        if cube.get("rotation") and cube.get("pivot"):
            p = S(cube["pivot"])
            m = T(p) @ R4(euler_file(cube["rotation"])) @ T(-p)
        out = []
        for q in pts:
            v = np.append(S(q), 1.0)
            out.append((W[bone] @ m @ v)[:3])
        return np.array(out)
    def pt(self, bone, p, W):
        return (W[bone] @ np.append(S(p), 1.0))[:3]
    def descendants(self, n):
        out = [n]
        for k in self.kids.get(n, []): out += self.descendants(k)
        return out

# ---------------- clip sampling ----------------
def _num(x, env):
    if isinstance(x, (int, float)): return float(x)
    e = x.replace("math.max", "max").replace("math.min", "min").replace("math.sin", "_sin").replace("math.cos", "_cos").replace("math.abs","abs")
    e = e.replace("query.sexmod.morningstroke", "_s").replace("query.sexmod.morningexcited", "_e")
    return float(eval(e, {"max": max, "min": min, "abs": abs, "_sin": math.sin, "_cos": math.cos}, env))

def _vec(v, env):
    if isinstance(v, dict):
        if "vector" in v: v = v["vector"]
        elif "post" in v: v = v["post"]
        elif "pre" in v: v = v["pre"]
    if isinstance(v, (int, float)) or isinstance(v, str): v = [v, v, v]
    return [_num(x, env) for x in v]

def sample_channel(ch, t, env):
    if isinstance(ch, list) or isinstance(ch, (int, float)) or (isinstance(ch, dict) and ("vector" in ch)):
        return _vec(ch, env)
    ks = sorted(ch.items(), key=lambda kv: float(kv[0]))
    if t <= float(ks[0][0]): return _vec(ks[0][1], env)
    if t >= float(ks[-1][0]): return _vec(ks[-1][1], env)
    for (t0, v0), (t1, v1) in zip(ks, ks[1:]):
        t0 = float(t0); t1 = float(t1)
        if t0 <= t <= t1:
            a = _vec(v0, env); b = _vec(v1, env)
            if isinstance(v0, dict) and "pre" in v0 and "post" in v0: a = _vec({"post": v0["post"]}, env)
            if isinstance(v1, dict) and "pre" in v1: b = _vec({"pre": v1["pre"]}, env)
            f = (t - t0) / (t1 - t0) if t1 > t0 else 1
            return [x + (y - x) * f for x, y in zip(a, b)]

def sample_clip(anim, t, s=0.0, e=0.0):
    env = {"_s": s, "_e": e}
    pose = {}
    for b, chs in anim["bones"].items():
        pz = {}
        if "rotation" in chs: pz["rot"] = sample_channel(chs["rotation"], t, env)
        if "position" in chs: pz["pos"] = sample_channel(chs["position"], t, env)
        if "scale" in chs:
            try: pz["scale"] = sample_channel(chs["scale"], t, env)
            except Exception: pass
        pose[b] = pz
    return pose

# ---- mirror support ----
_PAIRS = [("L","R")]
def mirror_name(n):
    import re
    m = re.match(r"^(.*?)(L|R)(\d*)$", n)
    if m and not n.startswith(("Left","Right")) and n not in ("hair",):
        base, side, num = m.groups()
        return base + ("R" if side == "L" else "L") + num
    if n.startswith("Left"): return "Right" + n[4:]
    if n.startswith("Right"): return "Left" + n[5:]
    return n

def mirror_pose(pose):
    out = {}
    for b, pz in pose.items():
        nb = mirror_name(b)
        q = {}
        if "rot" in pz: q["rot"] = [pz["rot"][0], -pz["rot"][1], -pz["rot"][2]]
        if "pos" in pz: q["pos"] = [-pz["pos"][0], pz["pos"][1], pz["pos"][2]]
        if "scale" in pz: q["scale"] = list(pz["scale"])
        out[nb] = q
    return out
