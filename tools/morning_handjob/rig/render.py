import numpy as np
from PIL import Image, ImageDraw
from rig import *

FACES = [  # corner index quads (corner idx = ix*4+iy*2+iz), outward normals by ordering irrelevant (we shade by computed normal)
    (0,1,3,2), (4,6,7,5), (0,4,5,1), (2,3,7,6), (0,2,6,4), (1,5,7,3)]

def classify(rig, bone):
    chain = rig.chain(bone)
    if "cock" in chain: return "cock"
    if "steve" in chain:
        if "Torso2" in chain and not any(x in chain for x in ("LeftArm","RightArm","Head2")): return "shirt"
        if "LeftLeg" in chain or "RightLeg" in chain: return "pants"
        if "Head2" in chain: return "mhead"
        return "male"
    if "cock" in chain: return "cock"
    if bone in ("lowerArmL","lowerArmR"): return "fore"
    if bone in ("armL","armR"): return "uarm"
    if "head" in chain or "hair" in chain: return "head"
    return "jenny"

COL = {"shirt": (40,170,170), "pants": (70,60,170), "mhead": (140,95,65), "male": (150,100,70), "cock": (235,150,160), "fore": (255,190,120), "uarm": (240,200,170),
       "head": (120,80,50), "jenny": (225,185,160)}

def cubes_world(rig, pose, W=None, hide=()):
    W = W or rig.world(pose)
    out = []
    for n, b in rig.bones.items():
        pz = pose.get(n, {})
        sc = pz.get("scale")
        # also hide bones whose ancestors are scaled to ~0
        hidden = False
        for a in rig.chain(n):
            s2 = pose.get(a, {}).get("scale")
            if s2 and max(abs(x) for x in s2) < 0.01: hidden = True
        if hidden or "armor" in n.lower(): continue
        if any(h in rig.chain(n) for h in hide): continue
        for c in b.get("cubes", []):
            out.append((n, rig.cube_corners(n, c, W)))
    return out

def look_at(eye, target, up=(0,1,0)):
    eye = np.array(eye, float); target = np.array(target, float)
    f = target - eye; f /= np.linalg.norm(f)
    r = np.cross(f, np.array(up, float)); r /= np.linalg.norm(r)
    u = np.cross(r, f)
    return eye, f, r, u

def render(rig, pose, eye, target, size=(960, 640), fov=45, W=None, markers=(), lines=(), bg=(60,56,70), hide=()):
    img = Image.new("RGB", size, bg); dr = ImageDraw.Draw(img)
    eye, f, r, u = look_at(eye, target)
    fpx = (size[1] / 2) / np.tan(np.radians(fov) / 2)
    def proj(p):
        d = p - eye
        z = d @ f
        return np.array([size[0]/2 + fpx * (d @ r) / z, size[1]/2 - fpx * (d @ u) / z]), z
    polys = []
    for bone, P in cubes_world(rig, pose, W, hide):
        cat = classify(rig, bone)
        base = np.array(COL[cat], float)
        cen = P.mean(0)
        for q in FACES:
            pts = P[list(q)]
            n = np.cross(pts[1] - pts[0], pts[2] - pts[0]); ln = np.linalg.norm(n)
            if ln < 1e-9: continue
            n /= ln
            if n @ (cen - pts.mean(0)) > 0: n = -n   # outward
            if n @ (eye - pts.mean(0)) <= 0: continue  # backface
            zs = []; xy = []
            for p in pts:
                a, z = proj(p); xy.append(a); zs.append(z)
            if min(zs) < 0.5: continue
            lam = 0.45 + 0.55 * max(0.0, n @ (-f * 0.6 + u * 0.5 + r * 0.3) / 1.0)
            polys.append((np.mean(zs), [tuple(a) for a in xy], tuple(int(x) for x in np.clip(base * lam, 0, 255)), cat))
    polys.sort(key=lambda t: -t[0])
    for z, xy, col, cat in polys:
        dr.polygon(xy, fill=col, outline=(40,30,30))
    for p, col, rad in markers:
        a, z = proj(np.array(p, float))
        if z > 0.5: dr.ellipse([a[0]-rad, a[1]-rad, a[0]+rad, a[1]+rad], outline=col, width=2)
    for p0, p1, col in lines:
        a, z0 = proj(np.array(p0, float)); b, z1 = proj(np.array(p1, float))
        if z0 > 0.5 and z1 > 0.5: dr.line([tuple(a), tuple(b)], fill=col, width=2)
    return img
