import sys, json, os, numpy as np
from multiprocessing import Pool
SP = sys.argv[1]; OUT = sys.argv[2]; FRAMES = sys.argv[3]; CLIP = sys.argv[4] if len(sys.argv) > 4 else "cw"
sys.argv = [sys.argv[0], SP]
exec(open(SP + "/rig/gen.py").read())
from render import *
anim = json.load(open(OUT))["animations"]["animation.jenny.morning_handjob_" + CLIP]
VFPS = 30; PW, PH = 640, 576
SIDE = "L" if CLIP == "cw" else "R"
SX = 1 if CLIP == "cw" else -1
PHASES = [(0, 1.05, "waking"), (1.05, 2.45, "reach"), (2.45, 3.3, "first touch"), (3.3, 13.0, "stroke"), (13.0, 13.7, "climax"),
          (13.7, 15.25, "slow strokes"), (15.25, 17.5, "release / return")]
CUES = {1.1: "breath", 2.4: "touch", 6.25: "breath", 10.2: "breath", 13.0: "climax", 14.85: "after", 17.4: "done"}
def label(t):
    for a, b, n in PHASES:
        if a <= t < b: return n
    return "release / return"
def frame(i):
    t = min(i / VFPS, T_END)
    pose = sample_clip(anim, t, 0, 0); W = rig.world(pose); b, ax = cock_frame(W)
    cen = b + ax * COCK_LEN * 0.5
    ims = []
    for off, dist, tgt in [((SX * 0.7, 0.7, 0.9), 40, cen + np.array([-2 * SX, 4, 0])), ((SX * 0.9, 0.25, 0.5), 15, cen)]:
        o = np.array(off, float); o /= np.linalg.norm(o)
        ims.append(render(rig, pose, tgt + o * dist, tgt, size=(PW, PH), fov=45, W=W))
    fr = Image.new("RGB", (PW * 2, PH)); fr.paste(ims[0], (0, 0)); fr.paste(ims[1], (PW, 0))
    dr = ImageDraw.Draw(fr)
    dr.rectangle([0, 0, PW * 2, 26], fill=(20, 18, 28))
    cue = [n for c, n in CUES.items() if 0 <= t - c < 0.6]
    dr.text((8, 7), "t=%5.2fs   %s%s" % (t, label(t), ("   [sfx: " + cue[0] + "]") if cue else ""), fill=(255, 255, 255))
    dr.text((PW * 2 - 330, 7), "flat-shaded geometry preview (no textures)", fill=(170, 170, 190))
    dr.line([(PW, 26), (PW, PH)], fill=(20, 18, 28), width=2)
    fr.save("%s/f_%04d.png" % (FRAMES, i))
    return i
if __name__ == "__main__":
    os.makedirs(FRAMES, exist_ok=True)
    n = int(round(T_END * VFPS)) + 1
    with Pool(4) as p: list(p.imap_unordered(frame, range(n), chunksize=4))
    print("frames", n)
