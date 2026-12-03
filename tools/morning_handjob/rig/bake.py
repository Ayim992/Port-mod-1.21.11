import sys, json, math, copy, re
SP = sys.argv[1]
exec(open(SP + "/rig/gen.py").read())

REST = sample_clip(CW, 0.0, 0, 0)      # sleep pose == hj t=0 for the arm chain
TH_REST = {"L": np.array(REST["armL"]["rot"] + REST["lowerArmL"]["rot"][:2], float),
           "R": np.array(REST["armR"]["rot"] + REST["lowerArmR"]["rot"][:2], float)}

# tuning ---------------------------------------------------------------------
T_REACH0, T_TOUCH = 1.05, 2.45          # reach window; touch cue is at 2.4
T_REL0, T_RET1 = 15.25, 17.0            # release start, back at rest
U_FIRST = 0.64                          # first contact: just under the glans
U_HALF = 0.17                           # half travel (fraction of shaft)
ARC_H = 1.6                             # px, reach arc

BONES_S = {"head", "hair", "torso", "weightChestL", "weightChestR", "weightBraL", "weightBraR", "irisL", "irisR"}
LAG_BONES = {"weightChestL", "weightChestR", "weightBraL", "weightBraR", "hair"}

def blend_pose(base, other, names):
    for n in names:
        if n in other: base[n] = other[n]

frames = []     # per frame dict(t, pose)
thL_list = []; cached = []
th_prev = {"L": TH_REST["L"].copy()}
R_hist = []
metrics = []
for t in TIMES:
    t = float(t)
    pose, s, sl, e = get_pose_sans_arms(t)
    lag = sample_clip(CW, t, sl, e)
    blend_pose(pose, lag, LAG_BONES)
    # ---- secondary: torso rocks with the stroke, cock drags a little
    tr = pose["torso"]["rot"]
    pose["torso"]["rot"] = [tr[0] + 1.1 * sl, tr[1] + 0.5 * sl, tr[2] + 0.9 * sl]
    ck = pose["cock"]["rot"]
    pose["cock"]["rot"] = [ck[0] + 1.4 * sl, ck[1], ck[2]]
    W = rig.world(pose)
    Wt = W["torso"]
    b, ax = cock_frame(W)
    armL = ARM["L"]

    # ---------------- working arm (L)
    rest_lm = armL.landmarks(Wt, TH_REST["L"])
    G_rest = rest_lm["G"]
    mode = "rest"
    if t < T_REACH0:
        th = TH_REST["L"].copy()
    else:
        # hand target along the shaft
        if t < T_TOUCH:
            tau = float(ease_io((t - T_REACH0) / (T_TOUCH - T_REACH0)))
            u = U_FIRST
            G_shaft = b + ax * (u * COCK_LEN)
            G_t = np.array(lerp(list(G_rest), list(G_shaft), tau))
            G_t = G_t + np.array([0, 1, 0]) * ARC_H * 4 * tau * (1 - tau)
            w_align = float(smoothstep((tau - 0.5) / 0.5))
            mode = "reach"
        else:
            hand_u = C_of(t) - U_HALF * S_of(t)
            u = float(np.clip(hand_u, 0.30, 0.72))
            # entry: ease from first-contact height into the stroke
            if t < T_TOUCH + 0.9:
                k = float(smoothstep((t - T_TOUCH) / 0.9)); u = U_FIRST + (u - U_FIRST) * k
            G_shaft = b + ax * (u * COCK_LEN)
            G_t = G_shaft
            w_align = 1.0
            mode = "stroke"
            if t >= T_REL0:
                tr_ = float(ease_io((t - T_REL0) / (T_RET1 - T_REL0)))
                G_t = np.array(lerp(list(G_shaft), list(G_rest), tr_)) + np.array([0, 1, 0]) * ARC_H * 4 * tr_ * (1 - tr_)
                w_align = float(1 - smoothstep((t - T_REL0) / 0.9))
                mode = "release"
        sh = armL.landmarks(Wt, th_prev["L"])["Sh"]
        reach = 9.62
        d = np.linalg.norm(G_t - sh)
        h = math.sqrt(max(0.0, (reach / 2) ** 2 - (d / 2) ** 2))
        Eh = (sh + G_t) / 2 + np.array([0, -1., 0]) * h * 0.8
        th, cost = solve_arm(armL, Wt, th_prev["L"], G_t, ax, Eh, w_align, 0.15, 0.03, th_pref=TH_REST["L"])
        if t >= T_RET1:
            th = np.array(lerp(list(th), list(TH_REST["L"]), float(smoothstep((t - T_RET1) / (T_END - T_RET1 + 1e-6)))))
    th_prev["L"] = th
    pose["armL"] = {"rot": [float(th[0]), float(th[1]), float(th[2])]}
    pose["lowerArmL"] = {"rot": [float(th[3]), float(th[4]), 0.0]}

    # ---------------- support arm (R): Sol's effective pose, Euler-unwrapped, eased in/out (no windmill)
    sol_R = sample_clip(CW, t, s, e)
    aR = [wrap180(v) for v in sol_R["armR"]["rot"]]; lR = [wrap180(v) for v in sol_R["lowerArmR"]["rot"]]
    thR_sol = np.array(aR + lR[:2], float)
    T_A, T_B = 2.3, 15.4
    if t < T_A:
        thR_hold = sample_clip(CW, T_A, S_of(T_A), E_of(T_A))
        thR_hold = np.array([wrap180(v) for v in thR_hold["armR"]["rot"]] + [wrap180(v) for v in thR_hold["lowerArmR"]["rot"][:2]], float)
        f = float(smoothstep((t - 0.9) / (T_A - 0.9)))
        thR = np.array(lerp(list(TH_REST["R"]), list(thR_hold), f))
    elif t > T_B:
        thR_hold = sample_clip(CW, T_B, S_of(T_B), E_of(T_B))
        thR_hold = np.array([wrap180(v) for v in thR_hold["armR"]["rot"]] + [wrap180(v) for v in thR_hold["lowerArmR"]["rot"][:2]], float)
        f = float(smoothstep((t - T_B) / (T_END - T_B)))
        thR = np.array(lerp(list(thR_hold), list(TH_REST["R"]), f))
    else:
        thR = thR_sol
    pose["armR"] = {"rot": [float(x) for x in thR[:3]]}
    pose["lowerArmR"] = {"rot": [float(thR[3]), float(thR[4]), 0.0]}

    frames.append((t, pose)); thL_list.append(th.copy()); cached.append((W, ))
    continue
    # contact metric (working hand vs shaft)
    W2 = rig.world(pose)
    b2, ax2 = cock_frame(W2)
    lm = armL.landmarks(W2["torso"], th)
    v = lm["G"] - b2; along = (v @ ax2) / COCK_LEN; dist = float(np.linalg.norm(v - (v @ ax2) * ax2))
    metrics.append((t, mode, dist, along, abs(float(lm["za"] @ ax2)), float(S_of(t))))
    frames.append((t, pose))

# ---- smooth the reach window (joint-space velocity spikes from the roll-over), fade out before contact
tarr = np.array([f[0] for f in frames]); TH = np.array(thL_list)
def gs(arr, sigma, dt=1.0 / FPS):
    n = int(sigma / dt * 3) + 1
    k = np.exp(-0.5 * (np.arange(-n, n + 1) * dt / sigma) ** 2); k /= k.sum()
    pad = np.pad(arr, ((n, n), (0, 0)), mode="edge")
    return np.stack([np.convolve(pad[:, i], k, mode="valid") for i in range(arr.shape[1])], axis=1)
SM = gs(TH, 0.10)
wfade = np.where(tarr < 2.15, 1.0, np.where(tarr > 2.5, 0.0, 1 - smoothstep((tarr - 2.15) / 0.35)))
wfade = np.where(tarr < T_REACH0 - 0.2, 0.0, wfade)
TH2 = TH * (1 - wfade[:, None]) + SM * wfade[:, None]
for i, (t, pose) in enumerate(frames):
    th = TH2[i]
    pose["armL"] = {"rot": [float(th[0]), float(th[1]), float(th[2])]}
    pose["lowerArmL"] = {"rot": [float(th[3]), float(th[4]), 0.0]}
    W2 = rig.world(pose); b2, ax2 = cock_frame(W2)
    lm = ARM["L"].landmarks(W2["torso"], th)
    v = lm["G"] - b2; along = (v @ ax2) / COCK_LEN; dist = float(np.linalg.norm(v - (v @ ax2) * ax2))
    metrics.append((t, "stroke" if 2.9 <= t <= 15.2 else "other", dist, along, abs(float(lm["za"] @ ax2)), float(S_of(t))))
json.dump({"times": [f[0] for f in frames], "metrics": metrics}, open(SP + "/rig/bake_metrics.json", "w"))
import pickle
pickle.dump(frames, open(SP + "/rig/frames.pkl", "wb"))
print("frames", len(frames))
mm = [m for m in metrics if m[1] in ("stroke",)]
print("stroke: max dist-to-axis %.3f  along range %.2f..%.2f  min z-align %.3f" % (
    max(m[2] for m in mm), min(m[3] for m in mm), max(m[3] for m in mm), min(m[4] for m in mm)))
for m in metrics[::40]: print("  t=%.2f %-7s dist %.2f along %.2f zal %.2f s %.2f" % m)
