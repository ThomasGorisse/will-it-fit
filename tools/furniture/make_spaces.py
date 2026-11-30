"""Miniatures of the four passages for the onboarding cards: the door, the hallway with a turn, the
car boot and the lift, each with the vermilion sofa going through. Our own procedural geometry,
built with make_furniture's part builder and rendered like the preset thumbnails (Cycles, shadow
catcher, transparent background).

  blender -b --factory-startup --python tools/furniture/make_spaces.py -- --out app/src/main/res/drawable-nodpi

Writes space_door.webp, space_hall.webp, space_boot.webp, space_lift.webp (480 x 360, < 60 KB)
and previews/spaces.png. Needs cwebp.
"""
import math
import os
import subprocess
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy  # noqa: E402
import make_furniture as mf  # noqa: E402
from make_furniture import Model, norm  # noqa: E402

W_PX, H_PX = 480, 360

# Walls and trims: the app's warm whites, a step apart so the edges read without outlines.
TABLE = dict(mf.MATERIALS)
TABLE.update({
    "wall": ("EFE9E1", 0.92, 0.0),
    "wall_cut": ("D9D0C4", 0.92, 0.0),
    "trim": ("FBF8F3", 0.70, 0.0),
    "floorboard": ("CFAE84", 0.60, 0.0),
    "car": ("5B6470", 0.38, 0.55),
    "tyre": ("232427", 0.85, 0.0),
    "cabin": ("C9CDD2", 0.32, 0.65),
    "button": ("C2410C", 0.40, 0.0),
})


# ---------------------------------------------------------------------------- helpers
def merge(dst, src, xf, nxf):
    """Copy every part of [src] into [dst], positions through [xf], normals through [nxf]."""
    for mat, (verts, normals, faces) in src.parts.items():
        P = dst.parts.setdefault(mat, [[], [], []])
        base = len(P[0])
        P[0].extend(xf(v) for v in verts)
        P[1].extend(norm(nxf(n)) for n in normals)
        P[2].extend([base + i for i in f] for f in faces)


def sofa(dst, size=(1.70, 0.85, 0.90), roll=0.0, yaw=0.0, at=(0, 0, 0), model="sofa2"):
    """The two-seat sofa at its real size, rolled about its depth axis (z) then turned about y.

    Rolled +90 deg it stands on its right arm, seat facing the camera's left: how movers carry a
    sofa through a narrow opening. Placed so its lowest point touches y = at.y."""
    m = mf.BUILDERS[model](size)
    allv = [v for P in m.parts.values() for v in P[0]]
    lo = [min(v[k] for v in allv) for k in range(3)]
    hi = [max(v[k] for v in allv) for k in range(3)]
    sc = [size[k] / (hi[k] - lo[k]) for k in range(3)]
    ctr = [(lo[k] + hi[k]) / 2 for k in range(3)]
    cr, sr, cy, sy = math.cos(roll), math.sin(roll), math.cos(yaw), math.sin(yaw)

    def rot(p):
        x, y, z = p
        x, y = x * cr - y * sr, x * sr + y * cr
        x, z = x * cy + z * sy, -x * sy + z * cy
        return (x, y, z)

    def local(v):
        return tuple((v[k] - ctr[k]) * sc[k] for k in range(3))

    pts = [rot(local(v)) for v in allv]
    drop = -min(p[1] for p in pts)
    merge(dst, m, lambda v: (lambda p: (p[0] + at[0], p[1] + drop + at[1], p[2] + at[2]))(rot(local(v))),
          lambda n: rot(tuple(n[k] / sc[k] for k in range(3))))


def tilted(dst, mat, hinge, length, width, thick, angle):
    """A flat panel hinged on the x axis at [hinge], [length] long, opened [angle] rad up from
    hanging straight down (a tailgate)."""
    t = Model()
    t.rbox(mat, -width / 2, width / 2, -length, 0, -thick / 2, thick / 2, r=0.02, seg=2)
    ca, sa = math.cos(angle), math.sin(angle)

    def rot(p):  # about x: y down turns towards +z
        x, y, z = p
        return (x, y * ca - z * sa, y * sa + z * ca)

    merge(dst, t, lambda v: (lambda p: (p[0] + hinge[0], p[1] + hinge[1], p[2] + hinge[2]))(rot(v)), rot)


# ---------------------------------------------------------------------------- scenes (app space)
def door():
    m = Model()
    ow, oh, wt = 0.98, 2.04, 0.14  # opening, wall thickness
    wx, wh = 1.45, 2.42
    hw = ow / 2
    # The wall, cut around the opening.
    m.box("wall", -wx, -hw, 0, wh, -wt / 2, wt / 2)
    m.box("wall", hw, wx, 0, wh, -wt / 2, wt / 2)
    m.box("wall", -hw, hw, oh, wh, -wt / 2, wt / 2)
    m.box("wall_cut", -wx, wx, wh, wh + 0.012, -wt / 2, wt / 2)  # the cut top reads as a section
    # Casing on the room side.
    c, ct = 0.07, 0.02
    m.box("trim", -hw - c, -hw, 0, oh + c, wt / 2, wt / 2 + ct)
    m.box("trim", hw, hw + c, 0, oh + c, wt / 2, wt / 2 + ct)
    m.box("trim", -hw - c, hw + c, oh, oh + c, wt / 2, wt / 2 + ct)
    m.box("trim", -wx, wx, 0, 0.09, wt / 2, wt / 2 + 0.012)  # skirting
    # The leaf, swung open into the far room.
    leaf = Model()
    leaf.box("trim", 0, ow - 0.04, 0.01, oh - 0.02, -0.02, 0.02, r=0.006)
    leaf.cyl("metal", (ow - 0.12, 1.02, 0.03), (ow - 0.12, 1.02, 0.08), 0.012)
    a = math.radians(105)
    ca, sa = math.cos(a), math.sin(a)
    merge(m, leaf, lambda p: (-hw + p[0] * ca + p[2] * sa, p[1], -wt / 2 - p[0] * sa + p[2] * ca),
          lambda n: (n[0] * ca + n[2] * sa, n[1], -n[0] * sa + n[2] * ca))
    # Floorboards through the opening, so the threshold reads.
    m.box("floorboard", -hw, hw, 0, 0.006, -wt / 2, wt / 2)
    # The sofa on its arm, halfway through.
    sofa(m, roll=math.radians(90), yaw=math.radians(90), at=(0.0, 0.0, 0.02))
    return m, (1.0, -0.85, 0.48)


def hall():
    m = Model()
    w, h, t = 1.0, 0.62, 0.08  # corridor width, cut-away wall height, wall thickness
    run, side = 2.6, 2.4
    # Floor: the long run towards the camera, then the turn to the right at the back.
    m.box("floorboard", -w / 2, w / 2, 0, 0.012, -w / 2, run)
    m.box("floorboard", w / 2, side, 0, 0.012, -w / 2, w / 2)
    # Outer walls (left of the run, behind the turn) and the inner corner.
    m.box("wall", -w / 2 - t, -w / 2, 0, h, -w / 2 - t, run)
    m.box("wall", -w / 2 - t, side, 0, h, -w / 2 - t, -w / 2)
    m.box("wall", w / 2, w / 2 + t, 0, h, w / 2, run)
    m.box("wall", w / 2, side, 0, h, w / 2, w / 2 + t)
    for x0, x1, z0, z1 in ((-w / 2 - t, -w / 2, -w / 2 - t, run), (-w / 2 - t, side, -w / 2 - t, -w / 2),
                           (w / 2, w / 2 + t, w / 2, run), (w / 2, side, w / 2, w / 2 + t)):
        m.box("wall_cut", x0, x1, h, h + 0.01, z0, z1)
    # The sofa on its back, feet first, swinging round the corner.
    sofa(m, size=(1.70, 0.85, 0.90), roll=0.0, yaw=math.radians(-38), at=(0.02, 0.0, 0.45))
    return m, (0.42, -0.62, 1.0)


def boot():
    m = Model()
    W, belt, roof, floor_y = 1.80, 0.98, 1.42, 0.62
    tail_z, rear_seat_z, nose_z = 0.0, -1.05, -4.1
    # Lower body from the bumper to the nose, under the boot floor.
    m.rbox("car", -W / 2, W / 2, 0.30, floor_y, nose_z + 0.3, tail_z + 0.06, r=0.10, seg=3)
    # Bonnet and front.
    m.rbox("car", -W / 2, W / 2, floor_y - 0.05, 0.98, nose_z + 0.3, -2.95, r=0.12, seg=3)
    # Body sides up to the belt line, either side of the boot.
    for x0, x1 in ((-W / 2, -W / 2 + 0.09), (W / 2 - 0.09, W / 2)):
        m.rbox("car", x0, x1, floor_y - 0.05, belt, -2.95, tail_z, r=0.03, seg=2)
    # Cabin: glass all round, pillars, roof.
    m.box("glass", -W / 2 + 0.07, W / 2 - 0.07, belt, roof - 0.06, -2.85, -0.12, r=0.02)
    m.rbox("car", -W / 2 + 0.05, W / 2 - 0.05, roof - 0.07, roof, -2.80, -0.05, r=0.05, seg=2)
    for x0, x1 in ((-W / 2 + 0.05, -W / 2 + 0.16), (W / 2 - 0.16, W / 2 - 0.05)):
        m.box("car", x0, x1, belt, roof - 0.04, -0.18, -0.03)
    # Boot: floor, back of the rear seats, and the open bay.
    m.box("wall_cut", -W / 2 + 0.09, W / 2 - 0.09, floor_y - 0.02, floor_y, rear_seat_z, tail_z)
    m.box("wall_cut", -W / 2 + 0.09, W / 2 - 0.09, floor_y, belt + 0.05, rear_seat_z - 0.06, rear_seat_z)
    # Bumper and lights.
    m.rbox("tyre", -W / 2 + 0.02, W / 2 - 0.02, 0.32, 0.46, tail_z - 0.05, tail_z + 0.10, r=0.05, seg=2)
    for s in (-1, 1):
        m.rbox("button", s * (W / 2 - 0.16) - 0.07, s * (W / 2 - 0.16) + 0.07, belt - 0.22, belt + 0.02,
               tail_z - 0.01, tail_z + 0.03, r=0.02, seg=1)
    # Wheels.
    for z in (-0.78, -3.3):
        for s in (-1, 1):
            m.cyl("tyre", (s * (W / 2 - 0.12), 0.34, z), (s * (W / 2 + 0.01), 0.34, z), 0.34, seg=28)
            m.cyl("metal", (s * (W / 2 + 0.005), 0.34, z), (s * (W / 2 + 0.02), 0.34, z), 0.2, seg=20)
    # The tailgate, lifted.
    tilted(m, "car", (0.0, roof - 0.03, -0.02), 0.95, W - 0.12, 0.05, math.radians(-128))
    # A compact pram, the boot's everyday passenger.
    sofa(m, size=(0.52, 0.74, 0.72), yaw=0.0, at=(0.0, floor_y, -0.30), model="stroller")
    return m, (0.48, -1.0, 0.16)


def lift():
    m = Model()
    cw, cd, ch, t = 1.10, 1.40, 2.10, 0.05  # cabin
    cut = 1.05  # cut-away height of the side walls, so the cabin reads from above
    # Cabin: floor, back and the left wall full height, the right wall cut low.
    m.box("dark", -cw / 2, cw / 2, 0, 0.03, -cd, 0)
    m.box("cabin", -cw / 2, cw / 2, 0, ch, -cd - t, -cd)
    m.box("cabin", -cw / 2 - t, -cw / 2, 0, ch, -cd - t, 0)
    m.box("cabin", cw / 2, cw / 2 + t, 0, cut, -cd - t, 0)
    m.box("trim", -cw / 2 - t, -cw / 2, ch, ch + 0.01, -cd - t, 0)
    m.box("wall_cut", cw / 2, cw / 2 + t, cut, cut + 0.01, -cd - t, 0)
    m.box("metal", -cw / 2 + 0.05, cw / 2 - 0.05, 0.92, 0.95, -cd + 0.002, -cd + 0.04)  # handrail
    # Landing wall around the doorway, with the doors slid open into it.
    dw, dh, lw, lh, lt = 0.90, 2.05, 1.05, 2.40, 0.16
    hw = dw / 2
    m.box("wall", -lw, -hw, 0, lh, 0, lt)
    m.box("wall", hw, lw, 0, lh, 0, lt)
    m.box("wall", -hw, hw, dh, lh, 0, lt)
    m.box("wall_cut", -lw, lw, lh, lh + 0.012, 0, lt)
    m.box("steel", -hw - 0.06, -hw, 0, dh + 0.06, lt, lt + 0.02)
    m.box("steel", hw, hw + 0.06, 0, dh + 0.06, lt, lt + 0.02)
    m.box("steel", -hw - 0.06, hw + 0.06, dh, dh + 0.06, lt, lt + 0.02)
    m.box("steel", -hw, hw, 0, 0.01, 0, lt)  # sill
    m.box("steel", -hw - 0.42, -hw + 0.04, 0.01, dh, 0.03, 0.06)  # door panels, slid aside
    m.box("steel", hw - 0.04, hw + 0.42, 0.01, dh, 0.03, 0.06)
    m.rbox("steel", hw + 0.16, hw + 0.30, 1.0, 1.24, lt, lt + 0.025, r=0.01, seg=1)  # call panel
    m.cyl("button", (hw + 0.23, 1.15, lt + 0.02), (hw + 0.23, 1.15, lt + 0.04), 0.025)
    m.cyl("button", (hw + 0.23, 1.08, lt + 0.02), (hw + 0.23, 1.08, lt + 0.04), 0.025)
    # The sofa standing on its arm, already inside.
    sofa(m, roll=math.radians(90), yaw=math.radians(90), at=(-0.05, 0.03, -0.72))
    return m, (1.0, -0.75, 0.62)


# ---------------------------------------------------------------------------- render
def render(objs, d_blender, png, margin=0.86):
    from mathutils import Vector
    pts = [o.matrix_world @ v.co for o in objs for v in o.data.vertices]
    lo = Vector([min(p[k] for p in pts) for k in range(3)])
    hi = Vector([max(p[k] for p in pts) for k in range(3)])
    ctr, R = (lo + hi) / 2, (hi - lo).length / 2
    d = Vector(d_blender).normalized()
    rot = d.to_track_quat("Z", "Y")
    right, up = rot @ Vector((1, 0, 0)), rot @ Vector((0, 1, 0))
    xs = [(p - ctr).dot(right) for p in pts]
    ys = [(p - ctr).dot(up) for p in pts]
    aspect = W_PX / H_PX
    span_x, span_y = max(xs) - min(xs), max(ys) - min(ys)
    scn = bpy.context.scene
    cam = bpy.data.objects.new("cam", bpy.data.cameras.new("cam"))
    cam.data.type = "ORTHO"
    cam.data.ortho_scale = max(span_x, span_y * aspect) / margin
    cam.data.clip_end = 200
    cam.location = ctr + right * (max(xs) + min(xs)) / 2 + up * (max(ys) + min(ys)) / 2 + d * 30
    cam.rotation_euler = rot.to_euler()
    scn.collection.objects.link(cam)
    scn.camera = cam
    bpy.ops.mesh.primitive_plane_add(size=80, location=(ctr.x, ctr.y, 0))
    bpy.context.object.is_shadow_catcher = True
    world = bpy.data.worlds.new("w")
    world.use_nodes = True
    world.node_tree.nodes["Background"].inputs["Color"].default_value = (1, 1, 1, 1)
    world.node_tree.nodes["Background"].inputs["Strength"].default_value = mf.THUMB_WORLD
    scn.world = world
    key = bpy.data.objects.new("key", bpy.data.lights.new("key", "AREA"))
    key.data.size = 3.0 * R
    key.location = ctr + Vector((-0.2, -0.35, 3.0)).normalized() * 4 * R
    key.data.energy = mf.THUMB_KEY * (4 * R) ** 2
    key.rotation_euler = (ctr - key.location).to_track_quat("-Z", "Y").to_euler()
    scn.collection.objects.link(key)
    scn.render.engine = "CYCLES"
    scn.cycles.device = "CPU"
    scn.cycles.samples = 128
    scn.cycles.use_denoising = True
    scn.render.film_transparent = True
    scn.render.resolution_x, scn.render.resolution_y = W_PX, H_PX
    scn.render.resolution_percentage = 100
    scn.render.image_settings.file_format = "PNG"
    scn.render.image_settings.color_mode = "RGBA"
    scn.view_settings.view_transform = "Standard"
    scn.render.filepath = png
    bpy.ops.render.render(write_still=True)
    mf.clean_alpha(png)


SCENES = ["door", "hall", "boot", "lift"]


def build(name):
    mf.clear_scene()
    m, d = {"door": door, "hall": hall, "boot": boot, "lift": lift}[name]()
    return mf.objects_from_model(name, m, table=TABLE), d


def main():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    out = "app/src/main/res/drawable-nodpi"
    only = SCENES
    i = 0
    while i < len(argv):
        if argv[i] == "--out":
            out = argv[i + 1]; i += 1
        elif argv[i] == "--only":
            only = argv[i + 1].split(","); i += 1
        i += 1
    out = os.path.abspath(out)
    os.makedirs(out, exist_ok=True)
    tmp = os.path.join(mf.HERE, "previews", "_spaces_png")
    os.makedirs(tmp, exist_ok=True)
    cwebp = next(p for p in ("/opt/homebrew/bin/cwebp", "/usr/local/bin/cwebp") if os.path.exists(p))
    for name in [n for n in SCENES if n in only]:
        objs, d = build(name)
        png = os.path.join(tmp, f"space_{name}.png")
        render(objs, d, png)
        webp = os.path.join(out, f"space_{name}.webp")
        for q in (86, 80, 72, 64):
            subprocess.run([cwebp, "-quiet", "-q", str(q), "-alpha_q", "90", "-m", "6", "-exact", png, "-o", webp],
                           check=True)
            if os.path.getsize(webp) <= 60 * 1024:
                break
        print(f"[space] {name:<5} {os.path.getsize(webp) / 1024:5.1f} KB  {webp}", flush=True)


if __name__ == "__main__":
    main()
