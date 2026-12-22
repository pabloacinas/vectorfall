"""Reimport shipped GLBs and render contact sheets and lab room previews in Cycles."""
import json
import math
import shutil
import subprocess
from pathlib import Path
import bpy
from mathutils import Vector, Matrix

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OUT_BUNKER = ROOT / "docs/screens/3d-slice"
OUT_HELIX = ROOT / "docs/screens/3d-slice-helix"
OUT_FULL = ROOT / "docs/screens/3d-full"
TILES_FULL = OUT_FULL / "_tiles"
for d in (OUT_BUNKER, OUT_HELIX, OUT_FULL, TILES_FULL):
    d.mkdir(exist_ok=True, parents=True)

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.device = "CPU"
scene.cycles.samples = 4
scene.cycles.use_denoising = False
scene.cycles.seed = 17
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = "PNG"
scene.view_settings.view_transform = "Standard"
scene.world = bpy.data.worlds.new("Silo")
scene.world.color = (.034, .045, .054)
bpy.ops.object.camera_add()
cam = scene.camera = bpy.context.object
cam.data.type = "ORTHO"


def light(kind, pos, color, power, size, rot=None):
    bpy.ops.object.light_add(type=kind, location=pos)
    lamp = bpy.context.object
    lamp.data.energy = power
    lamp.data.color = color
    if kind == "SUN":
        lamp.rotation_euler = rot if rot is not None else (.55, -.48, -.4)
        lamp.data.angle = size
    else:
        lamp.data.shadow_soft_size = size
    return lamp


sun_warm = light("SUN", (0, 0, 9), (1, .89, .73), 3.1, .22, (.55, -.48, -.4))
sun_cool = light("SUN", (0, 0, 9), (.55, .77, 1), 1.6, .5, (-.65, .6, 0))
material = bpy.data.materials.new("Vectorfall paint")
material.use_nodes = True
nodes = material.node_tree.nodes
nodes["Principled BSDF"].inputs["Roughness"].default_value = .74
color = nodes.new("ShaderNodeVertexColor")
color.layer_name = ""
material.node_tree.links.new(color.outputs[0], nodes["Principled BSDF"].inputs["Base Color"])


def render(out_dir, name, target, azimuth, elevation, span, w, h, persp_fov=None, dist=32):
    direction = Vector((math.cos(azimuth) * math.cos(elevation),
                        math.sin(azimuth) * math.cos(elevation), math.sin(elevation)))
    cam.location = Vector(target) + direction * dist
    cam.rotation_euler = (-direction).to_track_quat("-Z", "Y").to_euler()
    if persp_fov is not None:
        cam.data.type = "PERSP"
        cam.data.angle = math.radians(persp_fov)
    else:
        cam.data.type = "ORTHO"
        cam.data.ortho_scale = span
    scene.render.resolution_x, scene.render.resolution_y = w, h
    scene.render.filepath = str(out_dir / (name + ".png"))
    bpy.ops.render.render(write_still=True)


def set_lighting(kit):
    if kit in ("helix", "map_helix"):
        sun_warm.data.color = (.74, .90, 1.0)
        sun_warm.data.energy = 2.8
        sun_cool.data.color = (.24, .76, 1.0)
        sun_cool.data.energy = 1.9
        scene.world.color = (.018, .036, .052)
    elif kit == "map_osario":
        sun_warm.data.color = (1.0, .78, .54)
        sun_warm.data.energy = 3.2
        sun_cool.data.color = (.45, .52, .72)
        sun_cool.data.energy = 1.3
        scene.world.color = (.036, .024, .020)
    else:
        sun_warm.data.color = (1, .89, .73)
        sun_warm.data.energy = 3.1
        sun_cool.data.color = (.55, .77, 1)
        sun_cool.data.energy = 1.6
        scene.world.color = (.034, .045, .054)


models = {}
bunker_names = []
helix_names = []
map_tiles = []
station_tiles = []
enemy_tiles = []
arsenal_tiles = []

manifest = json.loads((HERE / "asset_manifest.json").read_text())
for asset in manifest:
    name = asset["name"]
    kit = asset.get("kit", "bunker")
    before = set(scene.objects)
    bpy.ops.import_scene.gltf(filepath=str(ROOT / asset["path"]))
    items = [o for o in scene.objects if o not in before and o.type == "MESH"]
    assert sum(len(o.data.polygons) for o in items) == asset["triangles"], f"Tri mismatch: {name}"
    for obj in items:
        obj.animation_data_clear()
        obj.data.materials.clear()
        obj.data.materials.append(material)
    bpy.context.view_layer.update()
    models[name] = items

    points = [obj.matrix_world @ Vector(v) for obj in items for v in obj.bound_box]
    bounds = [(min(a), max(a)) for a in zip(*points)]
    target = [(a + b) / 2 for a, b in bounds]
    span = max(b - a for a, b in bounds)
    is_actor = kit == "enemies" or name in ("ceniza", "zombie", "helix_zombie")
    is_wpn = name.startswith("wpn_")

    set_lighting(kit)
    if kit == "bunker":
        bunker_names.append(name)
        render(OUT_BUNKER, name, target, -.89 if is_actor else -1.15, .42 if is_actor else .62, span * 1.52, 320, 270)
    elif kit == "helix":
        helix_names.append(name)
        render(OUT_HELIX, name, target, -.89 if is_actor else -1.15, .42 if is_actor else .62, span * 1.52, 320, 270)
    else:
        az = -0.82 if is_actor else (-1.35 if is_wpn else -1.12)
        el = 0.36 if is_actor else (0.28 if is_wpn else 0.58)
        render(TILES_FULL, name, target, az, el, max(0.35, span * 1.48), 288, 240)
        if kit in ("map_bunker", "map_helix", "map_osario"):
            map_tiles.append((name, TILES_FULL / f"{name}.png"))
        elif kit == "stations":
            station_tiles.append((name, TILES_FULL / f"{name}.png"))
        elif kit == "enemies":
            enemy_tiles.append((name, TILES_FULL / f"{name}.png"))
        elif kit == "arsenal":
            arsenal_tiles.append((name, TILES_FULL / f"{name}.png"))

    for obj in items:
        obj.hide_render = True


# Also include reused assets on the full contact sheets
if (OUT_HELIX / "helix_purge.png").exists():
    station_tiles.append(("helix_purge", OUT_HELIX / "helix_purge.png"))
for reused, src_dir in [("ceniza", OUT_BUNKER), ("zombie", OUT_BUNKER), ("helix_zombie", OUT_HELIX)]:
    if (src_dir / f"{reused}.png").exists():
        enemy_tiles.insert(0, (reused, src_dir / f"{reused}.png"))


def make_sheet(entries, out_path, cols, bg, fg):
    if not entries:
        return
    rows = math.ceil(len(entries) / cols)
    cmd = ["montage", "-font", "DejaVu-Sans-Bold", "-pointsize", "14", "-fill", fg]
    for label, img_path in entries:
        short = label.replace("station_", "").replace("enemy_", "").replace("pickup_", "").replace("wpn_", "").upper()
        cmd.extend(["-label", short, str(img_path)])
    cmd.extend(["-tile", f"{cols}x{rows}", "-geometry", "256x214+3+5", "-background", bg, str(out_path)])
    subprocess.run(cmd, check=True)


make_sheet(map_tiles, OUT_FULL / "contacto-mapas.png", 5, "#11161a", "#ffd06b")
make_sheet(station_tiles, OUT_FULL / "contacto-estaciones.png", 4, "#101820", "#6cf0ff")
make_sheet(enemy_tiles, OUT_FULL / "contacto-enemigos.png", 4, "#181316", "#ff9e5a")
make_sheet(arsenal_tiles, OUT_FULL / "contacto-armas.png", 5, "#12171b", "#d8e6f0")

# Lab room previews (preserved)
room_objects = []


def clear_room():
    for obj in room_objects:
        bpy.data.objects.remove(obj, do_unlink=True)
    room_objects.clear()


def place(name, x, z, yaw=0, scale=1.0):
    for obj in models[name]:
        instance = bpy.data.objects.new(name, obj.data)
        scene.collection.objects.link(instance)
        instance.matrix_world = (Matrix.Translation((x, -z, 0)) @
                                 Matrix.Rotation(math.radians(yaw), 4, "Z") @
                                 Matrix.Scale(scale, 4) @ obj.matrix_world)
        room_objects.append(instance)


# --- Búnker 17 lab preview ---
set_lighting("bunker")
for x in range(-7, 8, 2):
    for z in range(-4, 5, 2):
        place("lane" if abs(x) == 1 else "floor", x, z)
    if abs(x) > 1:
        place("wall", x, -5)
for z in range(-4, 5, 2):
    place("wall", -8, z, 90)
    place("wall", 8, z, -90)
place("gate", 0, -5)
for row in (ROOT / "app/src/main/assets/models3d/room.txt").read_text().splitlines():
    if row and not row.startswith("#"):
        n, x, z, a, _, _ = row.split()
        place(n, float(x), float(z), float(a))
place("ceniza", 0, 2.1, 90)
for x, z, angle in [(-6, -2.5, -35), (0, -3.6, -90), (6, -2.5, -145)]:
    place("zombie", x, z, angle)
room_objects.append(light("POINT", (0, 3.8, 2.9), (1, .045, .012), 380, .8))
room_objects.append(light("POINT", (-5, 3.3, 1.8), (.05, .73, 1), 100, .6))
render(OUT_BUNKER, "sala-blender", (0, 0, .78), -math.pi / 2, math.radians(49), 18.6, 960, 540)
make_sheet([(n, OUT_BUNKER / f"{n}.png") for n in bunker_names], OUT_BUNKER / "contacto.png", 3, "#10191d", "#ffbf56")

# --- Complejo Hélix lab preview ---
clear_room()
set_lighting("helix")
for x in range(-7, 8, 2):
    for z in range(-4, 5, 2):
        is_lane = abs(x) == 1 or z == 0
        yaw = 90 if (z == 0 and abs(x) != 1) else 0
        place("helix_lane" if is_lane else "helix_floor", x, z, yaw)
    if abs(x) > 1:
        place("helix_wall", x, -5)
for z in range(-4, 5, 2):
    place("helix_wall", -8, z, 90)
    place("helix_wall", 8, z, -90)
place("helix_gate", 0, -5)
for row in (ROOT / "app/src/main/assets/models3d/room_helix.txt").read_text().splitlines():
    if row and not row.startswith("#"):
        n, x, z, a, _, _ = row.split()
        place(n, float(x), float(z), float(a))
place("ceniza", 0, 2.75, 90, scale=1.18)
for x, z, angle in [(-6.0, -2.3, -35), (0.0, -3.65, -90), (6.0, -2.3, -145)]:
    place("helix_zombie", x, z, angle, scale=1.18)
room_objects.append(light("POINT", (0, 0.4, 2.8), (.12, .88, 1.0), 420, .9))
room_objects.append(light("POINT", (0, 4.2, 3.4), (1.0, .14, .08), 320, .7))
room_objects.append(light("POINT", (-4.2, 2.0, 2.4), (.14, .80, 1.0), 180, .7))
room_objects.append(light("POINT", (4.2, 2.0, 2.4), (.14, .80, 1.0), 180, .7))
render(OUT_HELIX, "sala-blender", (0, 0.0, 0.95), -math.pi / 2, math.radians(38), 16.0, 960, 540, persp_fov=32, dist=27.8)
make_sheet([(n.replace("helix_", ""), OUT_HELIX / f"{n}.png") for n in helix_names], OUT_HELIX / "contacto.png", 3, "#0c1720", "#4ceeff")

# Clean up loose temporary tiles for full kit (keep contact sheets in docs/screens/3d-full/)
shutil.rmtree(TILES_FULL, ignore_errors=True)
