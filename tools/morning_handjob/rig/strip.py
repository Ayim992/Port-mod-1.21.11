import sys, json, numpy as np
SP = sys.argv[1]; OUT = sys.argv[2]; t0 = float(sys.argv[3]); t1 = float(sys.argv[4]); n = int(sys.argv[5]); png = sys.argv[6]
sys.argv = [sys.argv[0], SP]
exec(open(SP + "/rig/gen.py").read())
from render import *
d = json.load(open(OUT))["animations"]["animation.jenny.morning_handjob_cw"]
ims = []
for t in np.linspace(t0, t1, n):
    pose = sample_clip(d, float(t), 0, 0); W = rig.world(pose); b, ax = cock_frame(W)
    cen = b + ax * COCK_LEN * 0.5
    dv = np.array([1, 0.35, 0.0]); dv /= np.linalg.norm(dv)
    im = render(rig, pose, cen + dv * 11, cen, size=(300, 300), fov=45, W=W, hide=("head",))
    ImageDraw.Draw(im).text((4, 4), "t=%.2f" % t, fill=(255, 255, 255)); ims.append(im)
cols = 6; rows = (n + cols - 1) // cols
sheet = Image.new("RGB", (300 * cols, 300 * rows))
for i, im in enumerate(ims): sheet.paste(im, (300 * (i % cols), 300 * (i // cols)))
sheet.save(png); print("saved", sheet.size)
