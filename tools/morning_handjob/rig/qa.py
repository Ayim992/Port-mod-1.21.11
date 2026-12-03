import sys, pickle, json, numpy as np, collections
SP = sys.argv[1]; STEP = int(sys.argv[2]) if len(sys.argv) > 2 else 4
sys.argv = [sys.argv[0], SP]
exec(open(SP + "/rig/gen.py").read())
frames = pickle.load(open(SP + "/rig/frames.pkl", "rb"))
# ---- 1. frame-to-frame angular steps for arm bones
print("== max per-frame rotation step (deg) @40fps")
for b in ["armL", "lowerArmL", "armR", "lowerArmR", "torso", "head", "upperBody", "body"]:
    mx = 0; at = 0
    for (t0, p0), (t1, p1) in zip(frames, frames[1:]):
        a = np.array(p0[b]["rot"]); c = np.array(p1[b]["rot"])
        d = np.abs(a - c).max()
        if d > mx: mx, at = d, t1
    print("  %-10s %.2f deg at t=%.3f" % (b, mx, at))

# ---- 2. interpenetration of forearm cubes
def cube_list(pose, W):
    out = []
    for n, b in rig.bones.items():
        hidden = any(max(abs(x) for x in pose.get(a, {}).get("scale", [1,1,1])) < 0.01 for a in rig.chain(n))
        if hidden: continue
        for c in b.get("cubes", []):
            if min(c["size"]) <= 0.01: continue
            m = np.eye(4)
            if c.get("rotation") and c.get("pivot"):
                p = S(c["pivot"]); m = T(p) @ R4(euler_file(c["rotation"])) @ T(-p)
            M = W[n] @ m
            lo = np.array(c["origin"]) - (c.get("inflate") or 0); hi = lo + np.array(c["size"]) + 2 * (c.get("inflate") or 0)
            out.append((n, np.linalg.inv(M), lo, hi))
    return out
def sample_pts(arm, W, th):
    Wa, Wl, Wc = arm.fk(W["torso"], th)
    cb = arm.cube; pts = []
    for fx in np.linspace(0.15, 0.85, 3):
        for fy in np.linspace(0.1, 0.9, 5):
            for fz in np.linspace(0.15, 0.85, 3):
                pf = np.array([cb["origin"][0] + cb["size"][0] * fx, cb["origin"][1] + cb["size"][1] * fy, cb["origin"][2] + cb["size"][2] * fz])
                pts.append((Wc @ np.append(S(pf), 1))[:3])
    return np.array(pts)
tl = {}
res = {"L": collections.defaultdict(float), "R": collections.defaultdict(float)}
worst = {"L": (0, 0, ""), "R": (0, 0, "")}
for k in range(0, len(frames), STEP):
    t, pose = frames[k]; W = rig.world(pose)
    cubes = cube_list(pose, W)
    for side in "LR":
        arm = ARM[side]
        th = np.array(pose["arm" + side]["rot"] + pose["lowerArm" + side]["rot"][:2])
        P = sample_pts(arm, W, th)
        own = set(rig.descendants("arm" + side))
        for n, inv, lo, hi in cubes:
            if n in own or n in rig.descendants("cock") or "armor" in n.lower() or n in ('mouth',): continue
            loc = (inv @ np.hstack([P, np.ones((len(P), 1))]).T).T[:, :3]
            loc[:, 0] *= -1     # S -> file x
            inside = np.all((loc > lo) & (loc < hi), axis=1)
            if inside.any():
                depth = np.minimum(loc[inside] - lo, hi - loc[inside]).min(axis=1).max()
                if depth > 0.25:
                    res[side][n] += 1; tl.setdefault((side, n), []).append(round(t,2))
                    if depth > worst[side][0]: worst[side] = (depth, t, n)
for side in "LR":
    top = sorted(res[side].items(), key=lambda kv: -kv[1])[:8]
    print("== forearm %s penetrations (frames hit, of %d sampled):" % (side, len(range(0, len(frames), STEP))), top)
    print("   worst depth %.2f px at t=%.2f into %s" % worst[side])

for (side, n), ts in sorted(tl.items(), key=lambda kv: -len(kv[1]))[:8]:
    print("   ", side, n, "t range", ts[0], "->", ts[-1], "n", len(ts))
