"""Render transparent 3D UI atlases of Blender weapons and stations for Shop & Field Guide.

Outputs:
- app/src/main/assets/ui_weapons_3d.png  (512x512 RGBA, 2 cols x 4 rows matching WeaponId.ordinal + knife)
- app/src/main/assets/ui_stations_3d.png (512x384 RGBA, 4 cols x 3 rows matching InteractableKind.ordinal)

Run:
    blender -b --factory-startup --python-exit-code 1 --python tools/blender/render_ui_icons.py
"""
import math
import shutil
import subprocess
from pathlib import Path

import bpy
from mathutils import Vector

ROOT = Path(__file__).resolve().parents[2]
MODELS = ROOT / "app/src/main/assets/models3d"
ASSETS = ROOT / "app/src/main/assets"
TMP = ROOT / "tools/blender/_ui_tmp"

WEAPONS = [
    "wpn_pistol", "wpn_smg",
    "wpn_shotgun", "wpn_railgun",
    "wpn_launcher", "wpn_tesla",
    "wpn_ray", "wpn_knife",
]

STATIONS = [
    "station_power", "station_box", "station_pap", "station_perk",
    "station_wallgun", "station_trap", "station_teleporter", "station_supply",
    "station_workbench", "station_salvage", "helix_purge", "station_brazier",
]


def setup_scene(res_x, res_y):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.cycles.device = "CPU"
    scene.cycles.samples = 12
    scene.cycles.use_denoising = False
    scene.cycles.max_bounces = 2
    scene.cycles.seed = 42
    scene.render.resolution_x = res_x
    scene.render.resolution_y = res_y
    scene.render.resolution_percentage = 100
    scene.render.film_transparent = True
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    scene.view_settings.view_transform = "Standard"

    world = bpy.data.worlds.new("World")
    scene.world = world
    world.use_nodes = True
    bg = world.node_tree.nodes["Background"]
    bg.inputs[0].default_value = (0.14, 0.16, 0.19, 1.0)
    bg.inputs[1].default_value = 0.85

    def add_sun(name, rot, energy, color):
        ld = bpy.data.lights.new(name, "SUN")
        ld.energy = energy
        ld.color = color
        lo = bpy.data.objects.new(name, ld)
        lo.rotation_euler = tuple(math.radians(a) for a in rot)
        scene.collection.objects.link(lo)

    add_sun("Key", (45, 0, -35), 3.2, (1.0, 0.96, 0.88))
    add_sun("Rim", (55, 0, 145), 1.6, (0.65, 0.82, 1.0))

    mat = bpy.data.materials.new("VCol")
    mat.use_nodes = True
    nt = mat.node_tree
    bsdf = nt.nodes["Principled BSDF"]
    bsdf.inputs["Roughness"].default_value = 0.52
    vcol = nt.nodes.new("ShaderNodeVertexColor")
    vcol.layer_name = ""
    nt.links.new(vcol.outputs["Color"], bsdf.inputs["Base Color"])

    cam_d = bpy.data.cameras.new("Cam")
    cam_d.lens = 45
    cam = bpy.data.objects.new("Cam", cam_d)
    scene.collection.objects.link(cam)
    scene.camera = cam
    return scene, cam, mat


def render_item(glb_path, out_png, cam_dir, scene, cam, mat, pad=1.22):
    before = set(bpy.data.objects)
    bpy.ops.import_scene.gltf(filepath=str(glb_path))
    objs = [o for o in bpy.data.objects if o not in before]
    pts = []
    for o in objs:
        if o.type == "MESH":
            o.data.materials.clear()
            o.data.materials.append(mat)
            pts.extend(o.matrix_world @ Vector(c) for c in o.bound_box)

    mn = Vector((min(p.x for p in pts), min(p.y for p in pts), min(p.z for p in pts)))
    mx = Vector((max(p.x for p in pts), max(p.y for p in pts), max(p.z for p in pts)))
    center = (mn + mx) * 0.5
    size = mx - mn
    radius = max(0.25, size.length * 0.5)

    d = Vector(cam_dir).normalized()
    aspect = scene.render.resolution_x / scene.render.resolution_y
    tan_v = math.tan(math.radians(17.5))
    dist_v = (max(size.z, size.y) * 0.56) * pad / tan_v
    dist_h = (max(size.x, size.y) * 0.56) * pad / (tan_v * aspect)
    dist = max(dist_v, dist_h, radius * 0.95 / tan_v)
    cam.location = center + d * dist
    cam.rotation_euler = (center - cam.location).to_track_quat("-Z", "Y").to_euler()

    scene.render.filepath = str(out_png)
    bpy.ops.render.render(write_still=True)

    for o in objs:
        bpy.data.objects.remove(o, do_unlink=True)


def main():
    if TMP.exists():
        shutil.rmtree(TMP)
    TMP.mkdir(parents=True)

    # 1. Weapons (2x4 grid, each tile 256x128 -> 512x512)
    scene, cam, mat = setup_scene(256, 128)
    wpn_pngs = []
    for name in WEAPONS:
        out = TMP / f"{name}.png"
        render_item(MODELS / f"{name}.glb", out, (0.28, -1.0, 0.24), scene, cam, mat, pad=1.28)
        wpn_pngs.append(str(out))
    subprocess.run([
        "montage", *wpn_pngs,
        "-tile", "2x4", "-geometry", "256x128+0+0", "-background", "none",
        str(ASSETS / "ui_weapons_3d.png"),
    ], check=True)

    # 2. Stations (4x3 grid, each tile 128x128 -> 512x384)
    scene, cam, mat = setup_scene(128, 128)
    st_pngs = []
    for name in STATIONS:
        out = TMP / f"{name}.png"
        render_item(MODELS / f"{name}.glb", out, (0.65, -1.0, 0.72), scene, cam, mat, pad=1.18)
        st_pngs.append(str(out))
    subprocess.run([
        "montage", *st_pngs,
        "-tile", "4x3", "-geometry", "128x128+0+0", "-background", "none",
        str(ASSETS / "ui_stations_3d.png"),
    ], check=True)

    shutil.rmtree(TMP)
    print("Rendered ui_weapons_3d.png and ui_stations_3d.png")


if __name__ == "__main__":
    main()
