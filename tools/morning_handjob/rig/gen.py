"""
Rebuild of Sol's morning_handjob: keeps Sol's staging/effects layer, replaces the arm layer with
world-space IK baked to keys, bakes the runtime-driven stroke (query.sexmod.morningstroke/excited)
into plain keyframes so the clip previews identically in Blockbench and in-game.
"""
import sys, json, math, copy
import numpy as np
SP = sys.argv[1] if len(sys.argv) > 1 else "."
sys.path.insert(0, SP + "/rig")
from rig import *

GEO = SP + "/jenny_extract/assets/sexmod/geo/jenny/jennynude.geo.json"
rig = Rig(GEO)
SOL = json.load(open(SP + "/sol/sol.animation.json"))["animations"]
CW = SOL["animation.jenny.morning_handjob_cw"]

FPS = 40
T_END = 17.4
TIMES = np.round(np.arange(0, T_END + 1e-9, 1.0 / FPS), 5)
if abs(TIMES[-1] - T_END) > 1e-6: TIMES = np.append(TIMES, T_END)

# ------------------------------------------------------------------ small helpers
def smoothstep(x):
    x = np.clip(x, 0.0, 1.0); return x * x * x * (x * (x * 6 - 15) + 10)   # smootherstep, zero 1st+2nd deriv at ends
def ease_io(x):
    x = np.clip(x, 0.0, 1.0); return 0.5 - 0.5 * np.cos(np.pi * x)
def lerp(a, b, f): return [x + (y - x) * f for x, y in zip(a, b)]
def wrap180(a): return (a + 180.0) % 360.0 - 180.0
def curve(points, t):
    ts = [p[0] for p in points]; vs = [p[1] for p in points]
    return float(np.interp(t, ts, vs))
def gsmooth(arr, dt, sigma):
    n = int(sigma / dt * 4) + 1
    k = np.exp(-0.5 * (np.arange(-n, n + 1) * dt / sigma) ** 2); k /= k.sum()
    pad = np.pad(arr, n, mode="edge")
    return np.convolve(pad, k, mode="valid")

# ------------------------------------------------------------------ stroke signal
# keypoints: (time, tempo Hz, amplitude 0..1 of travel, centre 0..1 on the shaft)
FINE = 1.0 / 480.0
TF = np.arange(0, T_END + FINE, FINE)
def env(points_f, points_a, points_c):
    f = np.array([curve(points_f, t) for t in TF]); a = np.array([curve(points_a, t) for t in TF])
    c = np.array([curve(points_c, t) for t in TF])
    return gsmooth(f, FINE, 0.25), gsmooth(a, FINE, 0.22), gsmooth(c, FINE, 0.30)

TEMPO = [(0, 0), (3.2, 0), (3.5, .55), (5.0, .62), (6.25, .72), (8.0, .85), (10.2, .98), (11.4, 1.35),
         (12.4, 1.85), (12.95, 2.05), (13.0, 3.2), (13.55, 3.2), (13.7, 1.1), (14.4, .75), (15.0, .55), (15.4, .5), (17.4, 0)]
AMP   = [(0, 0), (3.2, 0), (3.6, .22), (4.6, .55), (6.0, .88), (8.0, 1.0), (10.2, 1.0), (11.8, .78),
         (12.9, .45), (13.0, .08), (13.55, .08), (13.8, .55), (14.5, .42), (15.1, .28), (15.5, 0), (17.4, 0)]
CENT  = [(0, .5), (3.2, .52), (6.0, .50), (9.0, .50), (11.5, .55), (12.9, .60), (13.0, .58), (14.0, .52), (15.0, .47), (17.4, .46)]
f_t, A_t, C_t = env(TEMPO, AMP, CENT)
PHI = np.cumsum(2 * np.pi * f_t * FINE)
# slight skew: slower on the way up the shaft (s<0 -> toward the glans) than on the way down
S_RAW = A_t * np.sin(PHI + 0.28 * np.sin(PHI))
S_LAG = gsmooth(S_RAW, FINE, 0.045)

def S_of(t):  return float(np.interp(t, TF, S_RAW))
def Sl_of(t): return float(np.interp(t, TF, S_LAG))
def A_of(t):  return float(np.interp(t, TF, A_t))
def C_of(t):  return float(np.interp(t, TF, C_t))

EXC = [(0, 0), (2.1, 0), (3.2, .12), (5.0, .30), (8.0, .55), (10.0, .78), (12.9, 1.0), (14.85, .8), (17.4, .2)]
def E_of(t): return curve(EXC, t)

# ------------------------------------------------------------------ cock frame (stable, bone based)
W0 = rig.world({})
_P = np.vstack([rig.cube_corners(n, c, W0) for n in rig.descendants("cock") for c in rig.bones[n].get("cubes", [])])
_cen = _P.mean(0); _u, _s, _vt = np.linalg.svd(_P - _cen); _ax = _vt[0]
_pr = (_P - _cen) @ _ax
_base0 = _cen + _ax * _pr.min(); _tip0 = _cen + _ax * _pr.max()
_pivot0 = rig.pt("cock", rig.bones["cock"]["pivot"], W0)
if np.linalg.norm(_tip0 - _pivot0) < np.linalg.norm(_base0 - _pivot0): _base0, _tip0 = _tip0, _base0
_inv0 = np.linalg.inv(W0["cock"])
COCK_BASE_L = (_inv0 @ np.append(_base0, 1))[:3]; COCK_TIP_L = (_inv0 @ np.append(_tip0, 1))[:3]
COCK_LEN = float(np.linalg.norm(_tip0 - _base0))
def cock_frame(W):
    b = (W["cock"] @ np.append(COCK_BASE_L, 1))[:3]; t = (W["cock"] @ np.append(COCK_TIP_L, 1))[:3]
    d = t - b; d /= np.linalg.norm(d)
    return b, d

# ------------------------------------------------------------------ arm IK
class Arm:
    def __init__(self, side):
        self.side = side; self.a = "arm" + side; self.l = "lowerArm" + side
        self.pa = S(rig.bones[self.a]["pivot"]); self.pl = S(rig.bones[self.l]["pivot"])
        self.ba = list(rig.bones[self.a]["rotation"]); self.bl = list(rig.bones[self.l]["rotation"])
        cb = rig.bones[self.l]["cubes"][0]
        self.cube = cb
        self.ccx = cb["origin"][0] + cb["size"][0] / 2; self.ccz = cb["origin"][2] + cb["size"][2] / 2
        self.ybot = cb["origin"][1]; self.ytop = cb["origin"][1] + cb["size"][1]
        p = S(cb["pivot"]); self.Mcube = T(p) @ R4(euler_file(cb["rotation"])) @ T(-p)
    def fk(self, Wt, th):
        ra = [self.ba[0] + th[0], self.ba[1] + th[1], self.ba[2] + th[2]]
        Wa = Wt @ T(self.pa) @ R4(euler_file(ra)) @ T(-self.pa)
        rl = [self.bl[0] + th[3], self.bl[1] + th[4], self.bl[2]]
        Wl = Wa @ T(self.pl) @ R4(euler_file(rl)) @ T(-self.pl)
        return Wa, Wl, Wl @ self.Mcube
    def grip_local(self, back=1.3): return S([self.ccx, self.ybot + back, self.ccz])
    def landmarks(self, Wt, th):
        Wa, Wl, Wc = self.fk(Wt, th)
        G = (Wc @ np.append(self.grip_local(), 1))[:3]
        tip = (Wc @ np.append(S([self.ccx, self.ybot, self.ccz]), 1))[:3]
        E = (Wa @ np.append(self.pl, 1))[:3]
        Sh = (Wt @ np.append(self.pa, 1))[:3]
        R3 = Wc[:3, :3]
        return dict(G=G, tip=tip, E=E, Sh=Sh, xa=R3 @ np.array([1., 0, 0]), ya=R3 @ np.array([0, -1., 0]), za=R3 @ np.array([0, 0, 1.]))

ARM = {"L": Arm("L"), "R": Arm("R")}
LIM_LO = np.array([-170, -60, -120, -150, -40.]); LIM_HI = np.array([120, 60, 120, 5, 40.])

def solve_arm(arm, Wt, th0, G_t, ax, Eh, w_align, w_pole, w_reg, th_pref=None, iters=40):
    th = np.array(th0, float)
    def resid(p):
        lm = arm.landmarks(Wt, p)
        r = [(lm["G"] - G_t) * 6.0]
        z = lm["za"]
        r.append(np.cross(z, ax) * (7.0 * w_align))
        r.append((lm["E"] - Eh) * w_pole)
        r.append((p - th0) * w_reg)
        if th_pref is not None: r.append((p - th_pref) * 0.01)
        lo = np.maximum(LIM_LO - p, 0) * 0.3; hi = np.maximum(p - LIM_HI, 0) * 0.3
        r.append(lo); r.append(hi)
        return np.concatenate(r)
    lam = 1e-2
    r = resid(th); cost = r @ r
    for _ in range(iters):
        J = np.zeros((len(r), 5))
        for i in range(5):
            d = np.zeros(5); d[i] = 0.05
            J[:, i] = (resid(th + d) - r) / 0.05
        H = J.T @ J; g = J.T @ r
        improved = False
        for _try in range(6):
            try: step = np.linalg.solve(H + lam * np.eye(5), -g)
            except np.linalg.LinAlgError: lam *= 10; continue
            step = np.clip(step, -15, 15)
            r2 = resid(th + step); c2 = r2 @ r2
            if c2 < cost:
                th = th + step; r = r2; cost = c2; lam = max(lam / 3, 1e-6); improved = True; break
            lam *= 4
        if not improved or np.abs(step).max() < 1e-3: break
    return th, cost

def get_pose_sans_arms(t):
    """Sol pose with s/e baked from our own signals; arms are filled in later."""
    s = S_of(t); sl = Sl_of(t); e = E_of(t)
    pose = sample_clip(CW, t, s, e)
    return pose, s, sl, e
