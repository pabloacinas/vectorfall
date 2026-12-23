"""Shared procedural geometry, palette, animation, and glTF 2.0 exporter for VECTORFALL Blender kits."""
import json
import math
from pathlib import Path
import struct

import bpy
from mathutils import Vector

HERE = Path(__file__).resolve().parent
OUT = HERE.parents[1] / "app/src/main/assets/models3d"
OUT.mkdir(parents=True, exist_ok=True)

PALETTE = dict(
    # Búnker 17 (existing exact hex values)
    concrete="646861", slab="51554f", seam="373c38", coal="1c2326",
    iron="424d51", steel="899491", ivory="ece7cf", amber="ffb62b",
    light="ffe39a", red="ff3421", olive="576241", sage="879260",
    moss="333e32", leather="744a34", skin="ba9473", blue="52dad4",
    dead="9ea472", blood="912e25", rag="9c482d", denim="30434c",
    bone="d7c892", black="10161b",
    # Complejo Hélix (existing exact hex values)
    lab_white="dce8f0", lab_panel="a4bac8", lab_slate="4e6374",
    lab_dark="22303c", lab_deep="131c24", lab_tile="7f96a6",
    lab_grate="2d3d4a", cyan="2ce8ff", cyan_mid="1aa2c4",
    cyan_dark="0d566e", ice="c4f8ff", alarm="ff382e",
    warn="ff9e2c", scrubs="235869", coat="d1dde5",
    mutated="7ec9b8", bio_glow="4cffd2",
    # Osario stones & crypts
    stone_dark="292420", stone="554b42", stone_light="867a6d",
    stone_crack="181412", crypt_moss="3d5634", earth="3b2d22",
    candle="f2e4c2", flame="ff9b2e", ember="ff4a1c",
    iron_dark="202326", gold="eab438", crypt_robe="2a1f24",
    crypt_bone="dfd4b3",
    # Stations, weapons, pickups, enemies & bosses
    pap_violet="b944ff", pap_dark="2b143b", perk_blue="2ea8ff",
    supply_green="4cd964", bench_orange="ff8c28", toxic="8ce830",
    toxic_dark="3a6b18", phantom_cloak="1c1f2e", phantom_glow="56f0ff",
    hazmat="d9b82a", brass="d4a843", plasma_green="a8e840",
    crimson="cc2020", officer="3c352d", copper="b86b3a",
    wood="5c4028", glass_blue="36748f", shield_gray="343f47",
    hound_flesh="6e3a32", gunmetal="2f363c", white="f2f5f7",
    # Weathered military Búnker 17 PBR-tinted tones (desaturated concrete/olive/rust)
    bunker_slab="7b7870", bunker_slab_alt="6b6860", bunker_seam="2c2b27",
    bunker_rust="5e4030", bunker_ochre="9e7e34", bunker_olive="4b5539",
    bunker_olive_dark="343b28", bunker_gunmetal="3a3f3e", bunker_steel="686f6a",
    bunker_red="a62d24",
)

RGB = {key: bytes(round(255 * (v / 255) ** 2.2) for v in bytes.fromhex(value)) for key, value in PALETTE.items()}
TAU = math.tau

parts = {}
verts = []
faces = []
colors = []


def clear_parts():
    parts.clear()


def part(name, pivot=(0, 0, 0)):
    global verts, faces, colors
    verts, faces, colors = [], [], []
    parts[name] = (Vector(pivot), verts, faces, colors)


def loft(color, levels, sides=8, square=False):
    """Planar rings (x, y, z, half-width, half-depth). Chamfered corners when square=True."""
    base = len(verts)
    outline = [(-.86, -1), (.86, -1), (1, -.86), (1, .86), (.86, 1), (-.86, 1), (-1, .86), (-1, -.86)]
    if not square:
        outline = [(math.cos(i * TAU / sides), math.sin(i * TAU / sides)) for i in range(sides)]
    actual_sides = len(outline)
    for x, y, z, a, b in levels:
        verts.extend((x + u * a, y + v * b, z) for u, v in outline)
    faces.append(tuple(reversed(range(base, base + actual_sides))))
    for j in range(len(levels) - 1):
        for i in range(actual_sides):
            a = base + j * actual_sides + i
            b = base + j * actual_sides + (i + 1) % actual_sides
            faces.append((a, b, b + actual_sides, a + actual_sides))
    faces.append(tuple(range(len(verts) - actual_sides, len(verts))))
    colors.extend([color] * (2 + actual_sides * (len(levels) - 1)))


def box(c, x, y, z, w, d, h):
    loft(c, [(x, y, z - h / 2, w / 2, d / 2), (x, y, z + h / 2, w / 2, d / 2)], square=True)


def bevel_box(c, x, y, z, w, d, h, ch=0.04):
    """Chamfered box with beveled top and bottom rims for clean low-poly highlights."""
    hw, hd, hh = w / 2, d / 2, h / 2
    b = min(ch, hw * .35, hd * .35, hh * .35)
    loft(c, [
        (x, y, z - hh, hw - b, hd - b),
        (x, y, z - hh + b, hw, hd),
        (x, y, z + hh - b, hw, hd),
        (x, y, z + hh, hw - b, hd - b),
    ], square=True)


def tube(c, x, y, z, r, h, n=12):
    loft(c, [(x, y, z - h / 2, r, r), (x, y, z + h / 2, r, r)], n)


def cone(c, x, y, z, r_bot, r_top, h, n=8):
    loft(c, [(x, y, z - h / 2, r_bot, r_bot), (x, y, z + h / 2, r_top, r_top)], n)


def limb(c, a, b, r, t, sides=8):
    """Tapered segment with its local axis along points a -> b."""
    va = Vector(a)
    vb = Vector(b)
    diff = vb - va
    if diff.length < 1e-5:
        return
    axis = diff.normalized()
    u = axis.orthogonal().normalized()
    v = axis.cross(u)
    base = len(verts)
    for o, radius in [(va, r), (vb, t)]:
        for i in range(sides):
            verts.append(tuple(o + radius * (math.cos(i * TAU / sides) * u + math.sin(i * TAU / sides) * v)))
    faces.extend([tuple(reversed(range(base, base + sides))), tuple(range(base + sides, base + 2 * sides))])
    for i in range(sides):
        p, q = base + i, base + (i + 1) % sides
        faces.append((p, q, q + sides, p + sides))
    colors.extend([c] * (2 + sides))


def rect_box(c, x, y, z, w, d, h):
    """Sharp rectangular box (8 verts, 6 faces) — ideal for thin trim, floors, and crisp slats."""
    hw, hd, hh = w / 2, d / 2, h / 2
    base = len(verts)
    verts.extend([
        (x - hw, y - hd, z - hh), (x + hw, y - hd, z - hh),
        (x + hw, y + hd, z - hh), (x - hw, y + hd, z - hh),
        (x - hw, y - hd, z + hh), (x + hw, y - hd, z + hh),
        (x + hw, y + hd, z + hh), (x - hw, y + hd, z + hh),
    ])
    faces.extend([
        (base + 3, base + 2, base + 1, base + 0),
        (base + 4, base + 5, base + 6, base + 7),
        (base + 0, base + 1, base + 5, base + 4),
        (base + 1, base + 2, base + 6, base + 5),
        (base + 2, base + 3, base + 7, base + 6),
        (base + 3, base + 0, base + 4, base + 7),
    ])
    colors.extend([c] * 6)


def diamond(c, x, y, z, rx, ry, rz):
    """Octahedron crystal/star/flame primitive."""
    base = len(verts)
    verts.extend([
        (x, y, z - rz),
        (x + rx, y, z), (x, y + ry, z), (x - rx, y, z), (x, y - ry, z),
        (x, y, z + rz),
    ])
    faces.extend([
        (base + 0, base + 2, base + 1),
        (base + 0, base + 3, base + 2),
        (base + 0, base + 4, base + 3),
        (base + 0, base + 1, base + 4),
        (base + 5, base + 1, base + 2),
        (base + 5, base + 2, base + 3),
        (base + 5, base + 3, base + 4),
        (base + 5, base + 4, base + 1),
    ])
    colors.extend([c] * 8)


def wheel(c_tire, c_rim, x, y, z, radius, width, sides=10):
    """Horizontal-axis wheel aligned along local Y axis (rolls along X)."""
    limb(c_tire, (x, y - width / 2, z), (x, y + width / 2, z), radius, radius, sides)
    limb(c_rim, (x, y - width * 0.56, z), (x, y + width * 0.56, z), radius * 0.48, radius * 0.48, 8)


def motion(clip, joint, t, style):
    """Local Z rotation (radians) in glTF Y-up space for articulated rigid joints."""
    wave = math.sin(TAU * t)
    sign = -1 if joint.endswith("R") else 1
    attack = math.sin(math.pi * t) ** 2

    if style == "hound":
        if clip == "Idle":
            if joint == "Head":
                return wave * .09
            if joint == "Torso":
                return wave * .04
            return 0.0
        if clip == "Walk":
            if joint.startswith("LegF"):
                return sign * wave * .65
            if joint.startswith("LegB"):
                return -sign * wave * .65
            if joint == "Head":
                return math.sin(2 * TAU * t) * .09
            return math.sin(2 * TAU * t) * .06
        # Attack lunge
        if joint == "Head":
            return -.38 * attack
        if joint == "Torso":
            return .22 * attack
        if joint.startswith("LegF"):
            return .55 * attack
        if joint.startswith("LegB"):
            return -.30 * attack
        return 0.0

    if style == "crawler":
        if clip == "Idle":
            return wave * .08 if joint.startswith("Head") else wave * .03
        if clip == "Walk":
            if joint.startswith("LegF"):
                return sign * math.sin(2 * TAU * t) * .52
            if joint.startswith("LegB"):
                return -sign * math.sin(2 * TAU * t) * .52
            if joint == "Head":
                return wave * .12
            return wave * .06
        if joint.startswith("LegF"):
            return .70 * attack
        if joint == "Head":
            return -.42 * attack
        return .16 * attack

    if style == "heavy":
        if clip == "Idle":
            return wave * .045 if not joint.startswith("Leg") else 0.0
        if clip == "Walk":
            if joint.startswith("Leg"):
                return sign * wave * .34
            if joint.startswith("Arm"):
                return -sign * wave * .26
            return math.sin(2 * TAU * t) * .035
        # Heavy overhead slam
        if joint.startswith("Leg"):
            return 0.0
        if joint == "ArmR":
            return 1.35 * attack - .35 * wave
        if joint == "ArmL":
            return .85 * attack + .15 * wave
        return -.28 * attack

    infected = (style == "zombie")
    if clip == "Idle":
        return wave * (.065 if infected else .025) if not joint.startswith("Leg") else 0.0
    if clip == "Walk":
        if joint.startswith("Leg"):
            return sign * wave * (.43 if infected else .58)
        if joint.startswith("Arm") and infected:
            return -sign * wave * .24
        return math.sin(2 * TAU * t) * .045
    if joint.startswith("Leg"):
        return 0.0
    if infected:
        return (1.05 * wave - .31 * attack) if joint.startswith("Arm") else -.48 * attack
    return (.30 if joint == "Rifle" else .13) * attack


def export(name, kit="bunker", anim_style=None, uv_scale=None, bake_ao=None):
    """glTF 2.0 exporter: stride 28 for legacy lab kits, stride 36 (+TEXCOORD_0 box UVs & ground AO) for full-game kits."""
    emit_uv = kit not in ("bunker", "helix")
    if uv_scale is None:
        uv_scale = 0.25 if ("cell_" in name or "wall_long" in name or "gate_full" in name or "void" in name) else 0.50
    if bake_ao is None:
        bake_ao = kit in ("map_bunker", "stations")
    stride = 36 if emit_uv else 28

    binary = bytearray()
    nodes, meshes, views, accessors = [], [], [], []
    doc = dict(
        asset=dict(version="2.0", generator="VECTORFALL • Blender " + bpy.app.version_string),
        scene=0,
        scenes=[dict(nodes=list(range(len(parts))))],
        nodes=nodes,
        meshes=meshes,
        bufferViews=views,
        accessors=accessors,
    )

    def accessor(view, count, kind, offset=0, component=5126, **kwargs):
        accessors.append(dict(
            bufferView=view, byteOffset=offset, componentType=component,
            count=count, type=kind, **kwargs,
        ))
        return len(accessors) - 1

    def track(values, kind, **kwargs):
        start = len(binary)
        for key in values:
            binary.extend(struct.pack("<" + "f" * len(key), *key))
        views.append(dict(buffer=0, byteOffset=start, byteLength=len(binary) - start))
        return accessor(len(views) - 1, len(values), kind, **kwargs)

    def yup(v):
        return v.x, v.z, -v.y

    triangles = 0
    for joint, (origin, points, polygons, cols) in parts.items():
        mesh = bpy.data.meshes.new(joint)
        mesh.from_pydata(points, [], polygons)
        assert not mesh.validate(), f"Invalid mesh in {name}/{joint}"
        mesh.update()
        mesh.calc_loop_triangles()
        start = len(binary)
        coords = [yup(v.co - origin) for v in mesh.vertices]
        world_coords = [yup(v.co) for v in mesh.vertices]
        for tri in mesh.loop_triangles:
            face = tri.polygon_index
            n = yup(tri.normal)
            nx, ny, nz = abs(n[0]), abs(n[1]), abs(n[2])
            base_col = RGB[cols[face]]
            for vi in tri.vertices:
                wx, wy, wz = world_coords[vi]
                if bake_ao:
                    # Subtle baked contact darkening near floor (y in [0, 0.45]) on walls/props & recessed pits (y < -0.01)
                    if wy < -0.015:
                        ao = 0.72
                    elif ny < 0.70 and wy < 0.48:
                        ao = 0.76 + 0.24 * max(0.0, wy / 0.48)
                    else:
                        ao = 1.0
                    color = bytes(max(0, min(255, round(ch * ao))) for ch in base_col)
                else:
                    color = base_col
                if emit_uv:
                    if ny >= nx and ny >= nz:
                        u, v = wx * uv_scale + 0.5, wz * uv_scale + 0.5
                    elif nx >= nz:
                        u, v = wz * uv_scale + 0.5, wy * uv_scale
                    else:
                        u, v = wx * uv_scale + 0.5, wy * uv_scale
                    binary.extend(struct.pack("<6f3sB2f", *coords[vi], *n, color, 255, u, v))
                else:
                    binary.extend(struct.pack("<6f3sB", *coords[vi], *n, color, 255))
        count = len(mesh.loop_triangles) * 3
        triangles += count // 3
        idx = len(views)
        views.append(dict(buffer=0, byteOffset=start, byteLength=count * stride, byteStride=stride, target=34962))
        attr = dict(
            POSITION=accessor(
                idx, count, "VEC3",
                min=list(map(min, zip(*coords))),
                max=list(map(max, zip(*coords))),
            ),
            NORMAL=accessor(idx, count, "VEC3", 12),
            COLOR_0=accessor(idx, count, "VEC4", 24, 5121, normalized=True),
        )
        if emit_uv:
            attr["TEXCOORD_0"] = accessor(idx, count, "VEC2", 28)
        nodes.append(dict(name=joint, mesh=len(meshes), translation=yup(origin)))
        meshes.append(dict(name=joint, primitives=[dict(attributes=attr, mode=4)]))
        bpy.data.meshes.remove(mesh)

    if len(parts) > 1:
        if anim_style is None:
            anim_style = "zombie" if "zombie" in name else "hero"
        attack_dur = 0.21 if anim_style == "hero" else (0.72 if anim_style == "heavy" else 0.62)
        doc["animations"] = []
        for clip, duration in [("Idle", 2.0), ("Walk", 0.8), ("Attack", attack_dur)]:
            times = track([(duration * i / 16,) for i in range(17)], "SCALAR", min=[0], max=[duration])
            samplers, channels = [], []
            for node, joint in enumerate(parts):
                rotations = []
                for i in range(17):
                    half = motion(clip, joint, i / 16, anim_style) / 2
                    rotations.append((0, 0, math.sin(half), math.cos(half)))
                out = track(rotations, "VEC4")
                channels.append(dict(sampler=len(samplers), target=dict(node=node, path="rotation")))
                samplers.append(dict(input=times, output=out, interpolation="LINEAR"))
            doc["animations"].append(dict(name=clip, channels=channels, samplers=samplers))

    doc["buffers"] = [dict(byteLength=len(binary))]
    header = json.dumps(doc, separators=(",", ":"), sort_keys=True).encode()
    header += b" " * (-len(header) % 4)
    path = OUT / (name + ".glb")
    with path.open("wb") as file:
        file.write(struct.pack("<4sIII4s", b"glTF", 2, 28 + len(header) + len(binary), len(header), b"JSON"))
        file.write(header)
        file.write(struct.pack("<I4s", len(binary), b"BIN\0"))
        file.write(binary)
    return dict(
        name=name,
        kit=kit,
        origin="Procedural • Blender",
        path=path.relative_to(HERE.parents[1]).as_posix(),
        bytes=path.stat().st_size,
        triangles=triangles,
    )
