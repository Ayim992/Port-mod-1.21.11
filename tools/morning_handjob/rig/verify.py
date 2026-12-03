import sys, json, pickle, numpy as np, collections
SP = sys.argv[1]; OUT = sys.argv[2]
sys.argv = [sys.argv[0], SP]
exec(open(SP + "/rig/gen.py").read())
d = json.load(open(OUT))
frames = pickle.load(open(SP + "/rig/frames.pkl", "rb"))
print("anims:", list(d["animations"]))
ok = True
for name, a in d["animations"].items():
    L = a["animation_length"]; mol = "query." in json.dumps(a)
    bad_t = 0; bad_len = 0; jumps = []
    for b, chs in a["bones"].items():
        for c, data in chs.items():
            if isinstance(data, dict) and not ({"vector", "pre", "post"} & set(data)):
                prev = None
                for k, v in data.items():
                    if float(k) > L + 1e-9: bad_t += 1
                    vv = v.get("post", v.get("pre", v.get("vector"))) if isinstance(v, dict) else v
                    if vv is None or len(vv) != 3: bad_len += 1; continue
                    if c == "rotation" and prev is not None and max(abs(x - y) for x, y in zip(vv, prev)) > 90 and not (isinstance(v, dict)):
                        jumps.append((b, k, prev, vv))
                    prev = vv
    print(f"{name}: len {L} loop {a['loop']} bones {len(a['bones'])} molang_left={mol} keys_after_len={bad_t} bad_vec={bad_len} rot_jumps>90deg={len(jumps)}")
    for j in jumps[:6]: print("    JUMP", j)

cw = d["animations"]["animation.jenny.morning_handjob_cw"]
ccw = d["animations"]["animation.jenny.morning_handjob_ccw"]
# 2. baked == cached frames
err = collections.defaultdict(float)
for t, pose in frames[::3]:
    smp = sample_clip(cw, t, 0, 0)
    for b, pz in pose.items():
        for ch in ("rot", "pos"):
            if ch in pz and b in smp and ch in smp[b]:
                e = max(abs(x - y) for x, y in zip(pz[ch], smp[b][ch]))
                e = min(e, max(min(abs(x - y) % 360, 360 - abs(x - y) % 360) for x, y in zip(pz[ch], smp[b][ch]))) if ch == "rot" else e
                err[(b, ch)] = max(err[(b, ch)], e)
worst = sorted(err.items(), key=lambda kv: -kv[1])[:5]
print("max baked-vs-solved error (deg/px):", [(k, round(v, 3)) for k, v in worst])

# 3. end-to-end contact check from the FILE (cw: L hand, ccw: R hand)
for label, anim, side in [("cw", cw, "L"), ("ccw", ccw, "R")]:
    dist = []; along = []; zal = []
    for t in np.arange(3.0, 15.2, 0.025):
        pose = sample_clip(anim, float(t), 0, 0)
        W = rig.world(pose); b, ax = cock_frame(W)
        arm = ARM[side]
        th = np.array(pose["arm" + side]["rot"] + pose["lowerArm" + side]["rot"][:2])
        lm = arm.landmarks(W["torso"], th)
        v = lm["G"] - b; dist.append(np.linalg.norm(v - (v @ ax) * ax)); along.append((v @ ax) / COCK_LEN); zal.append(abs(lm["za"] @ ax))
    print(f"{label} stroke window 3.0-15.2s: hand-to-shaft dist max {max(dist):.3f}px  travel {min(along):.2f}-{max(along):.2f}  min wrist alignment {min(zal):.2f}")
# stroke cadence from file: count direction reversals of 'along'
pose_t = np.arange(3.0, 15.2, 0.025); al = []
for t in pose_t:
    pose = sample_clip(cw, float(t), 0, 0); W = rig.world(pose); b, ax = cock_frame(W)
    th = np.array(pose["armL"]["rot"] + pose["lowerArmL"]["rot"][:2]); lm = ARM["L"].landmarks(W["torso"], th)
    al.append(((lm["G"] - b) @ ax) / COCK_LEN)
al = np.array(al); sm = np.convolve(al, np.ones(3) / 3, mode="same")
peaks = [(round(float(pose_t[i]), 2)) for i in range(2, len(sm) - 2) if sm[i] > sm[i-1] and sm[i] >= sm[i+1] and sm[i] > 0.0 and (sm[i] - sm[max(0,i-12):i+12].min()) > 0.12]
print("stroke tops at:", peaks)
if len(peaks) > 2: print("cadence (Hz) first/mid/last:", round(1/(peaks[1]-peaks[0]),2), round(1/(peaks[len(peaks)//2+1]-peaks[len(peaks)//2]),2), round(1/(peaks[-1]-peaks[-2]),2))
# 4. mouth step keys
for b in ["morningMouthRest", "morningMouthSoftSmile", "morningMouthExcited"]:
    print(b, json.dumps(cw["bones"][b]["scale"])[:420])
# 5. verbatim channels untouched?
sol = SOL["animation.jenny.morning_handjob_cw"]
changed = []; kept = 0
for b, chs in sol["bones"].items():
    for c, data in chs.items():
        if "query." not in json.dumps(data) and b not in {"armL","lowerArmL","armR","lowerArmR","torso","cock"}:
            if cw["bones"][b][c] == data: kept += 1
            else: changed.append((b, c))
print("verbatim Sol channels kept:", kept, "unexpectedly changed:", changed)
