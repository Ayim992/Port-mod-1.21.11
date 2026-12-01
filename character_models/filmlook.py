"""Render Jenny under SlipperyT-style sunset lighting next to a film frame.
    python3 filmlook.py Jenny_Nude_SlipperyT out.png"""
import bpy, sys, os, math
from mathutils import Vector
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
from lib.blend import setup_render
title, outp = sys.argv[1], sys.argv[2]
bpy.ops.wm.open_mainfile(filepath=os.path.join(HERE, "out", f"{title}.blend"))
sc = bpy.context.scene
rig = next(o for o in bpy.data.objects if o.type == "ARMATURE" and o.name.endswith("_rig"))
sc.frame_set(0)
setup_render((560, 680), 48); sc.cycles.transparent_max_bounces = 128; sc.view_settings.view_transform = "AgX"
for n in ("KeyLight", "FillLight"):
    if n in bpy.data.objects: bpy.data.objects.remove(bpy.data.objects[n])
w = sc.world; bg = w.node_tree.nodes["Background"]
bg.inputs[0].default_value = (0.55, 0.32, 0.18, 1); bg.inputs[1].default_value = 0.35
for name, e, loc, col, size in (("Sun", 260, (2.2, -2.0, 2.6), (1.0, 0.78, 0.55), 0.35),
                                ("Rim", 220, (-1.6, 1.8, 2.2), (1.0, 0.6, 0.35), 0.3),
                                ("Fill", 40, (-1.5, -2.5, 1.2), (0.6, 0.7, 1.0), 2.5)):
    ld = bpy.data.lights.new(name, "AREA"); ld.energy = e; ld.color = col; ld.size = size
    lo = bpy.data.objects.new(name, ld); sc.collection.objects.link(lo); lo.location = loc
    lo.rotation_euler = (Vector((0, 0, 1.1)) - Vector(loc)).to_track_quat("-Z", "Y").to_euler()
cd = bpy.data.cameras.new("C"); cd.lens = 60; cam = bpy.data.objects.new("C", cd); sc.collection.objects.link(cam)
paths = []
for i, (az, el, tz, dist) in enumerate(((20, 4, 1.18, 2.4), (200, 8, 0.95, 2.4))):
    a, e = math.radians(az), math.radians(el); t = Vector((0, 0, tz))
    cam.location = t + Vector((math.sin(a) * math.cos(e), -math.cos(a) * math.cos(e), math.sin(e))) * dist
    cam.rotation_euler = (t - cam.location).to_track_quat("-Z", "Y").to_euler(); sc.camera = cam
    sc.render.filepath = outp.replace(".png", f"_{i}.png"); bpy.ops.render.render(write_still=True); paths.append(sc.render.filepath)
from PIL import Image
U = '/root/.claude/uploads/041a3851-cc56-5eec-b608-dd5f8b64d61c/'
ref = Image.open(U + 'c46ace04-image.jpg').convert('RGB').crop((300, 440, 1179, 1110))
ref2 = Image.open(U + '539d81f6-image.webp').convert('RGB').crop((0, 60, 470, 500))
H = 680; ims = [r.resize((int(r.width * H / r.height), H)) for r in (ref, ref2)] + [Image.open(p) for p in paths]
s = Image.new('RGB', (sum(i.width for i in ims) + 30, H), 'white'); x = 0
for im in ims: s.paste(im, (x, 0)); x += im.width + 10
s.save(outp); print("RESULT ok")
