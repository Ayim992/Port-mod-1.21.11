"""
Procedural character builder for Blender (4.x / 5.x) - no external generators.

Builds a stylised adult anime character from the reference sheet: pastel
pink/cyan blunt bob, violet eyes with red eyeshadow, curvy figure, white crop
top and navy dolphin shorts.  Everything is generated from numbers in this
file, so proportions are easy to tweak.

Run inside Blender:   Scripting tab -> open this file -> Run Script
Run headless:         blender -b -P build_character.py
Or with the `bpy` pip module:  python build_character.py

Environment switches (all optional):
  CHAR_OUT      output folder (default: ./output next to this file)
  CHAR_OUTLINE  1 = inverted-hull ink outline (Eevee look, default), 0 = off
  CHAR_RENDER   1 = also render preview_front.png / preview_back.png (Cycles CPU)
  CHAR_EXPORT   1 = also write character.glb (default 1)

Scene units: metres, Z up, character faces -Y, about 1.65 m tall.
"""
import math
import os
import sys

import bpy
import bmesh
from mathutils import Vector, Quaternion

# ----------------------------------------------------------------------------
# config
# ----------------------------------------------------------------------------
try:
    HERE = os.path.dirname(os.path.abspath(__file__))
except NameError:  # Blender text editor has no __file__
    HERE = os.getcwd()
OUT = os.environ.get("CHAR_OUT", os.path.join(HERE, "output"))
OUTLINE = os.environ.get("CHAR_OUTLINE", "1") == "1"
RENDER = os.environ.get("CHAR_RENDER", "0") == "1"
EXPORT = os.environ.get("CHAR_EXPORT", "1") == "1"
os.makedirs(OUT, exist_ok=True)

HZ = 1.525          # head centre height
HS = 1.20           # head scale (anime proportions: bigger head)
SKIN = (0.96, 0.70, 0.64)


def hz(dz):
    """world Z of a point dz (unscaled units) above the head centre"""
    return HZ + dz * HS


def smoothstep(a, b, x):
    t = max(0.0, min(1.0, (x - a) / (b - a)))
    return t * t * (3 - 2 * t)


def lerp(a, b, t):
    return a + (b - a) * t


# ----------------------------------------------------------------------------
# scene + materials
# ----------------------------------------------------------------------------
def clear_scene():
    for ob in list(bpy.data.objects):
        bpy.data.objects.remove(ob, do_unlink=True)
    for coll in (bpy.data.meshes, bpy.data.materials, bpy.data.curves,
                 bpy.data.lights, bpy.data.cameras):
        for blk in list(coll):
            coll.remove(blk)


def link(ob, collection=None):
    (collection or bpy.context.scene.collection).objects.link(ob)
    return ob


def set_input(node, names, value):
    for n in names:
        if n in node.inputs:
            node.inputs[n].default_value = value
            return


def make_mat(name, color, rough=0.55, alpha=1.0, spec=0.35):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes["Principled BSDF"]
    set_input(b, ["Base Color"], (*color, 1.0))
    set_input(b, ["Roughness"], rough)
    set_input(b, ["Specular IOR Level", "Specular"], spec)
    if alpha < 1.0:
        set_input(b, ["Alpha"], alpha)
        try:
            m.surface_render_method = "BLENDED"
        except Exception:
            m.blend_method = "BLEND"
    return m


def make_outline_mat():
    m = bpy.data.materials.new("Outline")
    m.use_nodes = True
    nt = m.node_tree
    nt.nodes.clear()
    em = nt.nodes.new("ShaderNodeEmission")
    em.inputs["Color"].default_value = (0.02, 0.01, 0.03, 1)
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    nt.links.new(em.outputs[0], out.inputs[0])
    m.use_backface_culling = True
    return m


def make_hair_mat():
    """Pink crown/bangs -> cyan -> blue at the lower side locks (by world Z)."""
    m = bpy.data.materials.new("Hair")
    m.use_nodes = True
    nt = m.node_tree
    b = nt.nodes["Principled BSDF"]
    set_input(b, ["Roughness"], 0.45)
    set_input(b, ["Specular IOR Level", "Specular"], 0.5)
    tc = nt.nodes.new("ShaderNodeTexCoord")
    sep = nt.nodes.new("ShaderNodeSeparateXYZ")
    mr = nt.nodes.new("ShaderNodeMapRange")
    ramp = nt.nodes.new("ShaderNodeValToRGB")
    nt.links.new(tc.outputs["Object"], sep.inputs[0])
    nt.links.new(sep.outputs["Z"], mr.inputs["Value"])
    mr.inputs["From Min"].default_value = hz(-0.145)
    mr.inputs["From Max"].default_value = hz(0.140)
    nt.links.new(mr.outputs["Result"], ramp.inputs["Fac"])
    cr = ramp.color_ramp
    cr.interpolation = "LINEAR"
    stops = [(0.00, (0.18, 0.50, 0.90)),
             (0.30, (0.45, 0.88, 0.92)),
             (0.52, (0.52, 0.93, 0.93)),
             (0.68, (0.98, 0.70, 0.84)),
             (1.00, (0.99, 0.74, 0.86))]
    cr.elements[0].position, cr.elements[0].color = stops[0][0], (*stops[0][1], 1)
    cr.elements[1].position, cr.elements[1].color = stops[-1][0], (*stops[-1][1], 1)
    for pos, col in stops[1:-1]:
        e = cr.elements.new(pos)
        e.color = (*col, 1)
    nt.links.new(ramp.outputs["Color"], b.inputs["Base Color"])
    return m


def add_outline(ob, material_offset):
    """Inverted-hull ink line (needs Eevee backface culling, see make_outline_mat)."""
    if not OUTLINE:
        return
    ob.data.materials.append(OUTLINE_MAT)
    md = ob.modifiers.new("Outline", "SOLIDIFY")
    md.thickness = 0.0035
    md.offset = 1.0
    md.use_flip_normals = True
    md.material_offset = material_offset
    md.use_rim = False


# ----------------------------------------------------------------------------
# body (Skin modifier on a stick skeleton = easy to repose / re-proportion)
# ----------------------------------------------------------------------------
def build_skeleton():
    verts, radii, edges = [], [], []

    def V(p, r):
        verts.append(Vector(p))
        radii.append(r)
        return len(verts) - 1

    def E(a, b):
        edges.append((a, b))

    pelvis = V((0, 0, 0.93), (0.200, 0.140))
    waist = V((0, 0, 1.045), (0.122, 0.092)); E(pelvis, waist)
    chest = V((0, 0, 1.215), (0.150, 0.105)); E(waist, chest)
    upper = V((0, 0, 1.315), (0.140, 0.085)); E(chest, upper)
    neck = V((0, 0, 1.375), (0.042, 0.042)); E(upper, neck)
    neck2 = V((0, 0, 1.420), (0.040, 0.040)); E(neck, neck2)

    for s in (-1, 1):
        # bust
        b = V((s * 0.078, -0.085, 1.200), (0.098, 0.098)); E(chest, b)
        # arm (A-pose)
        sh = V((s * 0.178, 0.0, 1.305), (0.050, 0.050)); E(upper, sh)
        el = V((s * 0.290, 0.006, 1.060), (0.040, 0.038)); E(sh, el)
        wr = V((s * 0.365, 0.0, 0.830), (0.029, 0.027)); E(el, wr)
        hd = V((s * 0.384, -0.012, 0.765), (0.034, 0.016)); E(wr, hd)
        ft = V((s * 0.393, -0.018, 0.705), (0.023, 0.012)); E(hd, ft)
        # hips / butt / legs
        hip = V((s * 0.115, 0.0, 0.83), (0.135, 0.125)); E(pelvis, hip)
        bt = V((s * 0.074, 0.088, 0.870), (0.112, 0.112)); E(pelvis, bt)
        th = V((s * 0.112, 0.0, 0.645), (0.118, 0.112)); E(hip, th)
        kn = V((s * 0.104, 0.005, 0.440), (0.080, 0.076)); E(th, kn)
        cf = V((s * 0.100, 0.018, 0.285), (0.070, 0.072)); E(kn, cf)
        an = V((s * 0.098, 0.0, 0.075), (0.040, 0.038)); E(cf, an)
        to = V((s * 0.100, -0.120, 0.032), (0.038, 0.030)); E(an, to)

    me = bpy.data.meshes.new("Body")
    me.from_pydata([tuple(v) for v in verts], edges, [])
    ob = link(bpy.data.objects.new("Body", me))
    sk = ob.modifiers.new("Skin", "SKIN")
    sk.use_smooth_shade = True
    sk.branch_smoothing = 1.0
    for i, r in enumerate(radii):
        me.skin_vertices[0].data[i].radius = r
    me.skin_vertices[0].data[pelvis].use_root = True
    ss = ob.modifiers.new("Subsurf", "SUBSURF")
    ss.levels = 2
    ss.render_levels = 2
    ob.data.materials.append(MAT["skin"])
    return ob


def gauss(d, sigma):
    return math.exp(-(d * d) / (2.0 * sigma * sigma))


def build_body():
    """Skin-modifier mannequin -> baked mesh -> sculpted curves (bust, hips, butt)."""
    skel = build_skeleton()
    dg = bpy.context.evaluated_depsgraph_get()
    me = bpy.data.meshes.new_from_object(skel.evaluated_get(dg), depsgraph=dg)
    bpy.data.objects.remove(skel, do_unlink=True)
    bm = bmesh.new()
    bm.from_mesh(me)

    bust_c = [Vector((s * 0.074, -0.050, 1.205)) for s in (-1, 1)]
    butt_c = [Vector((s * 0.072, 0.040, 0.865)) for s in (-1, 1)]
    for v in bm.verts:
        p = v.co
        if abs(p.x) < 0.30:                                   # hips / thighs wider
            p.x *= 1.0 + 0.12 * gauss(p.z - 0.80, 0.13)
        if abs(p.x) < 0.20:                                   # waist pinch
            k = 1.0 - 0.12 * gauss(p.z - 1.06, 0.06)
            p.x *= k
            p.y *= k
    for centres, amp, sig in ((bust_c, 0.050, 0.060), (butt_c, 0.050, 0.075)):
        for v in bm.verts:
            p = v.co
            for c in centres:
                d = (p - c).length
                if d < 3.2 * sig and (p.y - c.y) * (1 if centres is butt_c else -1) > -0.01:
                    p += (p - c).normalized() * amp * gauss(d, sig)
    for _ in range(3):
        bmesh.ops.smooth_vert(bm, verts=bm.verts, factor=0.5, use_axis_x=True,
                              use_axis_y=True, use_axis_z=True)
    for f in bm.faces:
        f.smooth = True
    bm.to_mesh(me)
    bm.free()
    me.name = "Body"
    ob = link(bpy.data.objects.new("Body", me))
    ob.data.materials.append(MAT["skin"])
    return ob


# ----------------------------------------------------------------------------
# clothes cut from the evaluated body
# ----------------------------------------------------------------------------
def cut_clothes(body, name, keep, mat_index_fn, mats, thickness, cuts):
    dg = bpy.context.evaluated_depsgraph_get()
    me = bpy.data.meshes.new_from_object(body.evaluated_get(dg), depsgraph=dg)
    bm = bmesh.new()
    bm.from_mesh(me)
    for co, no in cuts:                      # straight, clean hem / edge lines
        geom = list(bm.verts) + list(bm.edges) + list(bm.faces)
        bmesh.ops.bisect_plane(bm, geom=geom, plane_co=Vector(co), plane_no=Vector(no))
    kill = [f for f in bm.faces if not keep(f.calc_center_median())]
    bmesh.ops.delete(bm, geom=kill, context="FACES")
    bm.faces.ensure_lookup_table()
    bm.verts.ensure_lookup_table()
    bm.normal_update()
    torso = [f for f in bm.faces if abs(f.calc_center_median().x) < 0.12]
    outward = sum(f.normal.dot(Vector((0, f.calc_center_median().y, 0))) > 0 for f in torso)
    if torso and outward < len(torso) / 2:
        bmesh.ops.reverse_faces(bm, faces=bm.faces)      # make normals face outward
    for f in bm.faces:
        f.material_index = mat_index_fn(f.calc_center_median())
        f.smooth = True
    for v in bm.verts:                       # nudge off the skin
        v.co += v.normal * 0.0015
    bm.to_mesh(me)
    bm.free()
    me.name = name
    ob = link(bpy.data.objects.new(name, me))
    me.materials.clear()                      # drop the skin slot copied from the body
    for m in mats:
        ob.data.materials.append(m)
    sol = ob.modifiers.new("Thickness", "SOLIDIFY")
    sol.thickness = thickness
    sol.offset = 1.0
    sol.use_rim = True
    return ob


def build_clothes(body):
    def top_keep(c):
        x, z = abs(c.x), c.z
        front = c.y < -0.02
        if z < 1.15:
            return False
        if z <= (1.30 if front else 1.26):
            return x < 0.165
        return z < 1.375 and 0.085 < x < 0.125          # straps

    top_cuts = [((0, 0, z), (0, 0, 1)) for z in (1.15, 1.26, 1.30, 1.375)]
    top_cuts += [((sx * x, 0, 0), (1, 0, 0)) for x in (0.085, 0.125, 0.165) for sx in (-1, 1)]
    top = cut_clothes(body, "CropTop", top_keep, lambda c: 0,
                      [MAT["top"]], 0.008, top_cuts)
    add_outline(top, 1)

    def sh_keep(c):
        return 0.805 < c.z < 0.985 and abs(c.x) < 0.268

    def sh_idx(c):                                          # white trim
        return 1 if (c.z > 0.952 or c.z < 0.832) else 0

    sh_cuts = [((0, 0, z), (0, 0, 1)) for z in (0.805, 0.832, 0.952, 0.985)]
    shorts = cut_clothes(body, "Shorts", sh_keep, sh_idx,
                         [MAT["shorts"], MAT["trim"]], 0.009, sh_cuts)
    add_outline(shorts, 2)
    return top, shorts


# ----------------------------------------------------------------------------
# head, face, hair
# ----------------------------------------------------------------------------
def build_head():
    bm = bmesh.new()
    bmesh.ops.create_uvsphere(bm, u_segments=64, v_segments=40, radius=1.0)
    for v in bm.verts:
        z = v.co.z
        t = max(0.0, -z)                               # 0..1 toward the chin
        taper = 1.0 - 0.40 * t ** 1.6
        v.co.x *= 0.093 * HS * taper
        v.co.y *= 0.100 * HS * (1.0 - 0.14 * t)
        v.co.z = z * 0.118 * HS + HZ
        if t > 0.7:                                     # soft pointed chin
            v.co.y -= 0.006 * HS * (t - 0.7) / 0.3
    for f in bm.faces:
        f.smooth = True
    me = bpy.data.meshes.new("Head")
    bm.to_mesh(me)
    bm.free()
    ob = link(bpy.data.objects.new("Head", me))
    ob.data.materials.append(MAT["skin"])
    return ob


def surface_point(head, x, z):
    ok, loc, nor, _ = head.ray_cast(Vector((x, -1.0, z)), Vector((0, 1, 0)))
    if not ok:
        raise RuntimeError("face raycast missed at x=%.3f z=%.3f" % (x, z))
    return loc, nor


def decal(head, name, mat, cx, cz, rx, rz, layer, angle=0.0, segs=32, rings=4):
    """Flat disc projected onto the head with a Shrinkwrap (stays on the face)."""
    pts, faces = [(cx, -0.5, cz)], []
    ca, sa = math.cos(angle), math.sin(angle)
    for r in range(1, rings + 1):
        for s in range(segs):
            a = 2 * math.pi * s / segs
            lx, lz = math.cos(a) * rx * r / rings, math.sin(a) * rz * r / rings
            pts.append((cx + lx * ca - lz * sa, -0.5, cz + lx * sa + lz * ca))
    for s in range(segs):
        faces.append((0, 1 + s, 1 + (s + 1) % segs))
    for r in range(1, rings):
        base, nxt = 1 + (r - 1) * segs, 1 + r * segs
        for s in range(segs):
            s2 = (s + 1) % segs
            faces.append((base + s, base + s2, nxt + s2, nxt + s))
    me = bpy.data.meshes.new(name)
    me.from_pydata(pts, [], faces)
    ob = link(bpy.data.objects.new(name, me))
    ob.data.materials.append(mat)
    for p in me.polygons:
        p.use_smooth = True
    sw = ob.modifiers.new("Wrap", "SHRINKWRAP")
    sw.target = head
    sw.wrap_method = "PROJECT"
    sw.use_project_y = True
    sw.use_negative_direction = False
    sw.use_positive_direction = True
    sw.offset = 0.0006 + 0.0006 * layer
    return ob


def build_face(head):
    ez, ex = hz(-0.022), 0.039 * HS
    for s in (-1, 1):
        tilt = s * math.radians(-7)         # relaxed, slightly sleepy slant
        n = "L" if s < 0 else "R"
        k = HS
        decal(head, "EyeShadow." + n, MAT["shadow"], s * (ex + 0.002 * k), ez - 0.002 * k,
              0.0315 * k, 0.0225 * k, 0, tilt)
        decal(head, "Lid." + n, MAT["ink"], s * ex, ez + 0.0035 * k, 0.0285 * k, 0.0215 * k, 1, tilt)
        decal(head, "Sclera." + n, MAT["white"], s * ex, ez, 0.0265 * k, 0.0185 * k, 2, tilt)
        decal(head, "Iris." + n, MAT["iris"], s * (ex - 0.001 * k), ez - 0.0005 * k,
              0.0150 * k, 0.0172 * k, 3)
        decal(head, "Pupil." + n, MAT["ink"], s * (ex - 0.001 * k), ez - 0.0005 * k,
              0.0072 * k, 0.0092 * k, 4)
        decal(head, "Glint." + n, MAT["white"], s * (ex - 0.0055 * k), ez + 0.0065 * k,
              0.0034 * k, 0.0034 * k, 5, 0, 16, 2)
        decal(head, "Blush." + n, MAT["blush"], s * 0.060 * k, hz(-0.057), 0.024 * k, 0.0125 * k, 1,
              s * math.radians(-12))
    decal(head, "Nose", MAT["nose"], 0.0, hz(-0.053), 0.0045 * HS, 0.0030 * HS, 1, 0, 16, 2)

    # smirk: poly curve with a round bevel, points snapped onto the face
    pts = []
    for i in range(9):
        t = i / 8.0
        xl = lerp(-0.019, 0.019, t)
        x = (xl + 0.002) * HS
        z = hz(-0.075) - 0.0042 * HS * (1 - (xl / 0.019) ** 2) + 0.0028 * HS * max(0, t - 0.55) * 3
        loc, nor = surface_point(head, x, z)
        pts.append(loc + nor * 0.0009)
    cu = bpy.data.curves.new("Mouth", "CURVE")
    cu.dimensions = "3D"
    cu.bevel_depth = 0.0012
    cu.bevel_resolution = 2
    sp = cu.splines.new("POLY")
    sp.points.add(len(pts) - 1)
    for p, co in zip(sp.points, pts):
        p.co = (*co, 1.0)
    mo = link(bpy.data.objects.new("Mouth", cu))
    mo.data.materials.append(MAT["lip"])


def build_hair():
    """Blunt bob + bangs: a parametric shell, thickened, gradient material."""
    zc, zcrown = HZ, HZ + 0.140 * HS
    segs, rows = 96, 30
    ax, ay, yshift = 0.113 * HS, 0.122 * HS, 0.006 * HS

    def hem(theta):
        d = abs(math.atan2(math.sin(theta), math.cos(theta)))      # 0 = front
        front = 1.0 - smoothstep(math.radians(50), math.radians(80), d)
        back = smoothstep(math.radians(95), math.radians(175), d)
        side_z = lerp(hz(-0.133), hz(-0.090), back)
        return lerp(side_z, hz(0.023), front)

    def scale_at(z):
        if z >= zc:
            t = (z - zc) / (zcrown - zc)
            return math.sqrt(max(0.0, 1.0 - t * t))
        u = (zc - z) / (0.13 * HS)
        return 1.0 + 0.12 * u - 0.10 * u * u

    bm = bmesh.new()
    grid = []
    for j in range(rows + 1):
        row = []
        for i in range(segs):
            th = 2 * math.pi * i / segs
            z = lerp(zcrown, hem(th), j / rows)
            sc = scale_at(z)
            p = Vector((math.sin(th) * ax * sc, -math.cos(th) * ay * sc + yshift, z))
            row.append(bm.verts.new(p))
        grid.append(row)
    for j in range(rows):
        for i in range(segs):
            i2 = (i + 1) % segs
            try:
                bm.faces.new((grid[j][i], grid[j][i2], grid[j + 1][i2], grid[j + 1][i]))
            except ValueError:
                pass
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-5)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    f0 = bm.faces[len(bm.faces) // 2]
    if f0.normal.dot(f0.calc_center_median() - Vector((0, 0, zc))) < 0:
        bmesh.ops.reverse_faces(bm, faces=bm.faces)
    for f in bm.faces:
        f.smooth = True
    me = bpy.data.meshes.new("Hair")
    bm.to_mesh(me)
    bm.free()
    ob = link(bpy.data.objects.new("Hair", me))
    ob.data.materials.append(MAT["hair"])
    sol = ob.modifiers.new("Thickness", "SOLIDIFY")
    sol.thickness = 0.008
    sol.offset = -1.0                         # grow inward, keep the outer shape
    sub = ob.modifiers.new("Subsurf", "SUBSURF")
    sub.levels = 1
    sub.render_levels = 1
    add_outline(ob, 1)
    for s in (-1, 1):                          # locks falling over the shoulders
        build_lock(s)
    return ob


def build_lock(side):
    pts = [(0.108, -0.045, hz(-0.02), 1.0), (0.124, -0.075, 1.40, 1.0),
           (0.128, -0.105, 1.31, 0.9), (0.118, -0.150, 1.245, 0.65),
           (0.110, -0.168, 1.195, 0.2)]
    cu = bpy.data.curves.new("Lock", "CURVE")
    cu.dimensions = "3D"
    cu.bevel_depth = 0.016
    cu.bevel_resolution = 3
    sp = cu.splines.new("POLY")
    sp.points.add(len(pts) - 1)
    for p, (x, y, z, r) in zip(sp.points, pts):
        p.co = (side * x, y, z, 1.0)
        p.radius = r
    ob = link(bpy.data.objects.new("HairLock.%s" % ("R" if side > 0 else "L"), cu))
    ob.data.materials.append(MAT["hair"])
    return ob


# ----------------------------------------------------------------------------
# scene dressing + export
# ----------------------------------------------------------------------------
def build_scene():
    sc = bpy.context.scene
    world = bpy.data.worlds.get("World") or bpy.data.worlds.new("World")
    sc.world = world
    world.use_nodes = True
    bg = world.node_tree.nodes.get("Background")
    if bg:
        bg.inputs["Color"].default_value = (0.012, 0.012, 0.02, 1)
        bg.inputs["Strength"].default_value = 1.0

    moon = bpy.data.meshes.new("Moon")
    bm = bmesh.new()
    bmesh.ops.create_uvsphere(bm, u_segments=48, v_segments=24, radius=1.4)
    bm.to_mesh(moon)
    bm.free()
    mo = link(bpy.data.objects.new("Moon", moon))
    mo.location = (1.1, 5.5, 1.9)
    mm = bpy.data.materials.new("MoonMat")
    mm.use_nodes = True
    nt = mm.node_tree
    nt.nodes.clear()
    em = nt.nodes.new("ShaderNodeEmission")
    em.inputs["Color"].default_value = (0.80, 0.78, 0.52, 1)
    em.inputs["Strength"].default_value = 0.55
    outn = nt.nodes.new("ShaderNodeOutputMaterial")
    nt.links.new(em.outputs[0], outn.inputs[0])
    mo.data.materials.append(mm)

    def light(name, kind, loc, rot, energy, size, color=(1, 1, 1)):
        ld = bpy.data.lights.new(name, kind)
        ld.energy = energy
        ld.color = color
        if kind == "AREA":
            ld.size = size
        lo = link(bpy.data.objects.new(name, ld))
        lo.location = loc
        aim = Vector((0, 0, 0.95)) - Vector(loc)
        lo.rotation_euler = aim.to_track_quat("-Z", "Y").to_euler()
        return lo

    light("Key", "AREA", (-1.8, -2.6, 2.6), (62, 0, -32), 90, 2.2, (1.0, 0.96, 0.92))
    light("Fill", "AREA", (2.4, -2.2, 1.0), (80, 0, 48), 35, 3.0, (0.8, 0.9, 1.0))
    light("Back", "AREA", (0.0, 3.2, 1.6), (-100, 0, 180), 45, 3.0)
    light("RimR", "AREA", (1.6, 2.2, 2.2), (-60, 0, 150), 80, 1.5, (0.7, 0.85, 1.0))
    light("RimL", "AREA", (-1.8, 2.0, 1.8), (-60, 0, -150), 60, 1.5, (1.0, 0.8, 0.95))

    cd = bpy.data.cameras.new("Cam")
    cd.lens = 55
    cam = link(bpy.data.objects.new("Cam", cd))
    sc.camera = cam
    return cam


def render_preview(cam):
    sc = bpy.context.scene
    sc.render.engine = "CYCLES"
    sc.cycles.device = "CPU"
    sc.cycles.samples = 24
    sc.view_settings.view_transform = "Standard"
    sc.cycles.use_denoising = False
    sc.render.resolution_x, sc.render.resolution_y = 700, 1050
    sc.render.image_settings.file_format = "PNG"
    for name, loc, rotz in (("front", (0, -3.4, 0.86), 0),
                            ("back", (0, 3.4, 0.86), 180)):
        cam.location = loc
        cam.rotation_euler = (math.radians(90), 0, math.radians(rotz))
        sc.render.filepath = os.path.join(OUT, "preview_%s.png" % name)
        bpy.ops.render.render(write_still=True)


def main():
    global MAT, OUTLINE_MAT
    clear_scene()
    OUTLINE_MAT = make_outline_mat()
    MAT = {
        "skin": make_mat("Skin", SKIN, 0.55),
        "top": make_mat("TopWhite", (1.0, 1.0, 1.0), 0.6),
        "shorts": make_mat("ShortsNavy", (0.05, 0.08, 0.22), 0.55),
        "trim": make_mat("ShortsTrim", (0.95, 0.96, 1.0), 0.6),
        "white": make_mat("EyeWhite", (1.0, 0.98, 0.98), 0.3),
        "iris": make_mat("Iris", (0.38, 0.30, 0.85), 0.25),
        "ink": make_mat("Ink", (0.02, 0.01, 0.03), 0.4),
        "shadow": make_mat("EyeShadow", (0.90, 0.25, 0.38), 0.6, 0.85),
        "blush": make_mat("Blush", (1.0, 0.42, 0.52), 0.7, 0.45),
        "nose": make_mat("Nose", (0.93, 0.55, 0.55), 0.6, 0.7),
        "lip": make_mat("Lip", (0.75, 0.18, 0.28), 0.4),
        "hair": make_hair_mat(),
    }

    body = build_body()
    build_clothes(body)          # must run before the body outline is added
    add_outline(body, 1)
    head = build_head()
    bpy.context.view_layer.update()
    build_face(head)
    build_hair()
    add_outline(head, 1)
    cam = build_scene()
    bpy.context.view_layer.update()

    blend = os.path.join(OUT, "character.blend")
    bpy.ops.wm.save_as_mainfile(filepath=blend)
    print("saved", blend)
    if EXPORT:
        # glTF: no moon backdrop, no inverted-hull ink shells (they only work in Eevee)
        outlines = [m for o in bpy.data.objects for m in o.modifiers if m.name == "Outline"]
        for m in outlines:
            m.show_viewport = False
        bpy.ops.object.select_all(action="DESELECT")
        for o in bpy.context.scene.objects:
            if o.type in {"MESH", "CURVE"} and o.name != "Moon":
                o.select_set(True)
        try:
            bpy.ops.export_scene.gltf(filepath=os.path.join(OUT, "character.glb"),
                                      export_format="GLB", use_selection=True, export_apply=True,
                                      export_lights=False, export_cameras=False)
            print("exported character.glb")
        except Exception as exc:
            print("GLB export skipped:", exc)
        for m in outlines:
            m.show_viewport = True
    if RENDER:
        render_preview(cam)


main()
