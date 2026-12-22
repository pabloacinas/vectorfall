"""Interactive stations, weapons, pickups, and ordnance Blender kits for VECTORFALL.

Exports two kits via `build_all()`:
- `stations` (11 models): Operación Ceniza interactive machines & shrine props.
- `arsenal` (14 models): 8 weapons centered at the `ceniza` Rifle pivot (+X forward),
  5 ground pickups, and 1 proximity mine.

Coordinate convention: Blender Z-up, X-right, -Y-forward (exports to glTF Y-up, +Z-forward).
"""
import math

from mathutils import Vector

import kit_common as kc


# ---------------------------------------------------------------------------
# Local low-poly geometric helpers (zero coplanar overlap, outward winding)
# ---------------------------------------------------------------------------

def obar(c, a, b, hw, hh, up=(0, 0, 1)):
    """Oriented rectangular beam (8 verts, 6 faces, 12 tris) from point `a` to `b`."""
    va = Vector(a)
    vb = Vector(b)
    diff = vb - va
    if diff.length < 1e-5:
        return
    axis = diff.normalized()
    vup = Vector(up)
    if abs(axis.dot(vup)) > 0.96:
        vup = Vector((0, 1, 0)) if abs(axis.y) < 0.9 else Vector((1, 0, 0))
    side = axis.cross(vup).normalized()
    n_up = side.cross(axis).normalized()
    base = len(kc.verts)
    for o in (va, vb):
        kc.verts.extend([
            tuple(o - side * hw - n_up * hh),
            tuple(o + side * hw - n_up * hh),
            tuple(o + side * hw + n_up * hh),
            tuple(o - side * hw + n_up * hh),
        ])
    kc.faces.extend([
        (base + 0, base + 1, base + 2, base + 3),
        (base + 7, base + 6, base + 5, base + 4),
        (base + 0, base + 4, base + 5, base + 1),
        (base + 1, base + 5, base + 6, base + 2),
        (base + 2, base + 6, base + 7, base + 3),
        (base + 3, base + 7, base + 4, base + 0),
    ])
    kc.colors.extend([c] * 6)


def extrude_y(c, pts_xz, y, depth):
    """Extrude a convex/simple polygon in XZ (CCW viewed from -Y) along the Y axis."""
    n = len(pts_xz)
    hd = depth / 2
    base = len(kc.verts)
    for px, pz in pts_xz:
        kc.verts.append((px, y - hd, pz))
    for px, pz in pts_xz:
        kc.verts.append((px, y + hd, pz))
    kc.faces.append(tuple(range(base, base + n)))
    kc.faces.append(tuple(reversed(range(base + n, base + 2 * n))))
    for i in range(n):
        j = (i + 1) % n
        kc.faces.append((base + i, base + i + n, base + j + n, base + j))
    kc.colors.extend([c] * (2 + n))


def cross_emblem(c, x, y, z, size, thick, depth, face="front"):
    """Crisp `+` cross made of 3 non-overlapping rect_box segments (36 tris)."""
    stub = (size - thick) / 2
    off = (thick + stub) / 2
    if face == "front":
        kc.rect_box(c, x, y, z, size, depth, thick)
        kc.rect_box(c, x, y, z + off, thick, depth, stub)
        kc.rect_box(c, x, y, z - off, thick, depth, stub)
    elif face == "top":
        kc.rect_box(c, x, y, z, size, thick, depth)
        kc.rect_box(c, x, y + off, z, thick, stub, depth)
        kc.rect_box(c, x, y - off, z, thick, stub, depth)
    else:  # "side" (facing +/- X)
        kc.rect_box(c, x, y, z, depth, size, thick)
        kc.rect_box(c, x, y, z + off, depth, thick, stub)
        kc.rect_box(c, x, y, z - off, depth, thick, stub)


def chevron_emblem(c, x, y, z, w, h, thick, depth, face="front"):
    """Bold `>` chevron pointing +X, staggered slightly to avoid apex Z-fighting."""
    hw, hh, ht, hd = w / 2, h / 2, thick / 2, depth / 2
    if face == "front":
        obar(c, (x - hw, y - 0.004, z + hh), (x + hw, y - 0.004, z), hd, ht, up=(0, 1, 0))
        obar(c, (x - hw, y, z - hh), (x + hw, y, z), hd, ht, up=(0, 1, 0))
    else:  # "top"
        obar(c, (x - hw, y + hh, z + 0.004), (x + hw, y, z + 0.004), ht, hd, up=(0, 0, 1))
        obar(c, (x - hw, y - hh, z), (x + hw, y, z), ht, hd, up=(0, 0, 1))


def question_mark(c, x, y, z, w, h, thick, depth, face="front"):
    """Crisp low-poly `?` relief with staggered segments to prevent Z-fighting."""
    hw, hh = w / 2, h / 2
    t = thick
    if face == "front":
        # Top cap, upper-left hook tick, right bar, stem down, center bar, bottom dot
        kc.rect_box(c, x, y - 0.005, z + hh - t * 0.5, w, depth, t)
        kc.rect_box(c, x - hw + t * 0.5, y, z + hh - t * 1.4, t, depth, t * 1.2)
        kc.rect_box(c, x + hw - t * 0.5, y, z + hh * 0.42, t, depth, hh * 0.72)
        kc.rect_box(c, x + hw * 0.25, y - 0.005, z + hh * 0.04, w * 0.58, depth, t)
        kc.rect_box(c, x, y, z - hh * 0.22, t, depth, hh * 0.48)
        kc.rect_box(c, x, y - 0.005, z - hh + t * 0.58, t * 1.15, depth, t * 1.15)
    else:  # "top" — oriented upright for front-top camera (+Y is up, -Y is down)
        kc.rect_box(c, x, y + hh - t * 0.5, z + 0.005, w, t, depth)
        kc.rect_box(c, x - hw + t * 0.5, y + hh - t * 1.4, z, t, t * 1.2, depth)
        kc.rect_box(c, x + hw - t * 0.5, y + hh * 0.42, z, t, hh * 0.72, depth)
        kc.rect_box(c, x + hw * 0.25, y + hh * 0.04, z + 0.005, w * 0.58, t, depth)
        kc.rect_box(c, x, y - hh * 0.22, z, t, hh * 0.48, depth)
        kc.rect_box(c, x, y - hh + t * 0.58, z + 0.005, t * 1.15, t * 1.15, depth)


def wrench_icon(c, x, y, z, length, width, depth, face="front"):
    """Oversized open-end wrench silhouette (shaft + angled jaw heads)."""
    hl = length / 2
    sw = width * 0.28
    head = width * 0.72
    if face == "front":
        obar(c, (x - hl * 0.72, y, z - hl * 0.26), (x + hl * 0.72, y, z + hl * 0.26),
             depth / 2, sw / 2, up=(0, 1, 0))
        # Left upper jaw + lower jaw
        obar(c, (x - hl * 0.62, y - 0.004, z - hl * 0.14), (x - hl * 0.96, y - 0.004, z - hl * 0.10),
             depth / 2, sw * 0.58, up=(0, 1, 0))
        obar(c, (x - hl * 0.56, y - 0.004, z - hl * 0.36), (x - hl * 0.90, y - 0.004, z - hl * 0.46),
             depth / 2, sw * 0.58, up=(0, 1, 0))
        # Right head block + twin jaws
        obar(c, (x + hl * 0.60, y - 0.004, z + hl * 0.36), (x + hl * 0.96, y - 0.004, z + hl * 0.48),
             depth / 2, sw * 0.58, up=(0, 1, 0))
        obar(c, (x + hl * 0.66, y - 0.004, z + hl * 0.14), (x + hl * 1.00, y - 0.004, z + hl * 0.12),
             depth / 2, sw * 0.58, up=(0, 1, 0))
        kc.rect_box(c, x - hl * 0.62, y + 0.002, z - hl * 0.24, head * 0.45, depth, head * 0.55)
        kc.rect_box(c, x + hl * 0.62, y + 0.002, z + hl * 0.24, head * 0.45, depth, head * 0.55)
    else:  # "top" lying on worktop
        obar(c, (x - hl * 0.72, y - hl * 0.18, z), (x + hl * 0.72, y + hl * 0.18, z),
             sw / 2, depth / 2, up=(0, 0, 1))
        obar(c, (x - hl * 0.60, y - hl * 0.06, z + 0.004), (x - hl * 0.96, y - hl * 0.04, z + 0.004),
             sw * 0.58, depth / 2, up=(0, 0, 1))
        obar(c, (x - hl * 0.56, y - hl * 0.30, z + 0.004), (x - hl * 0.90, y - hl * 0.38, z + 0.004),
             sw * 0.58, depth / 2, up=(0, 0, 1))
        obar(c, (x + hl * 0.60, y + hl * 0.28, z + 0.004), (x + hl * 0.96, y + hl * 0.38, z + 0.004),
             sw * 0.58, depth / 2, up=(0, 0, 1))
        obar(c, (x + hl * 0.66, y + hl * 0.06, z + 0.004), (x + hl * 1.00, y + hl * 0.04, z + 0.004),
             sw * 0.58, depth / 2, up=(0, 0, 1))


# ---------------------------------------------------------------------------
# Kit 1: "stations" (11 models, ~1.3-1.6m footprint; teleporter ~2.0m)
# ---------------------------------------------------------------------------

def station_power():
    """Industrial generator: dark frame, amber turbine drum, copper coils, lever & beacon."""
    # Heavy skid base & corner anchor pads
    kc.bevel_box("coal", 0, 0, 0.09, 1.50, 1.16, 0.18, 0.04)
    for sx in (-0.64, 0.64):
        for sy in (-0.48, 0.48):
            kc.rect_box("iron", sx, sy, 0.03, 0.18, 0.16, 0.06)

    # Amber turbine drum (horizontal along X) with dark caps & glowing copper coils
    kc.limb("coal", (-0.62, 0, 0.64), (-0.54, 0, 0.64), 0.34, 0.37, 8)
    kc.limb("amber", (-0.54, 0, 0.64), (0.14, 0, 0.64), 0.36, 0.36, 8)
    for cx in (-0.40, -0.20, 0.00):
        kc.limb("copper", (cx - 0.035, 0, 0.64), (cx + 0.035, 0, 0.64), 0.405, 0.405, 8)
    # Turbine support cradle legs
    for sx in (-0.44, -0.02):
        kc.rect_box("iron_dark", sx, 0, 0.28, 0.14, 0.72, 0.24)

    # Overhead iron roll-cage frame around turbine
    for sx in (-0.64, 0.18):
        for sy in (-0.48, 0.48):
            kc.rect_box("iron", sx, sy, 0.68, 0.08, 0.08, 1.00)
    for sy in (-0.48, 0.48):
        kc.rect_box("iron", -0.23, sy, 1.18, 0.92, 0.08, 0.08)
    kc.rect_box("coal", -0.23, 0, 1.18, 0.10, 0.96, 0.09)

    # Rear-left vertical exhaust stack
    kc.limb("iron_dark", (-0.56, 0.36, 0.96), (-0.56, 0.36, 1.48), 0.075, 0.068, 6)
    kc.limb("coal", (-0.56, 0.36, 1.48), (-0.64, 0.42, 1.54), 0.082, 0.068, 6)

    # Right control cabinet with gauge panel & lever
    kc.box("iron", 0.46, 0, 0.66, 0.50, 0.80, 0.96)
    kc.rect_box("black", 0.46, -0.408, 0.82, 0.36, 0.03, 0.34)
    kc.rect_box("amber", 0.38, -0.428, 0.88, 0.13, 0.02, 0.10)
    kc.rect_box("supply_green", 0.55, -0.428, 0.88, 0.12, 0.02, 0.10)
    kc.rect_box("steel", 0.46, -0.428, 0.72, 0.28, 0.02, 0.05)
    # Throw lever on front lower cabinet
    kc.rect_box("coal", 0.46, -0.422, 0.48, 0.18, 0.05, 0.16)
    obar("steel", (0.46, -0.44, 0.46), (0.46, -0.58, 0.62), 0.022, 0.022)
    kc.rect_box("red", 0.46, -0.59, 0.63, 0.16, 0.06, 0.06)

    # Top glowing amber / supply_green beacon dome
    kc.tube("coal", 0.46, 0, 1.18, 0.15, 0.10, 8)
    kc.tube("amber", 0.46, 0, 1.32, 0.115, 0.18, 8)
    kc.diamond("supply_green", 0.46, 0, 1.49, 0.11, 0.11, 0.12)


def station_supply():
    """Military supply chest: open olive crate with brass cartridges, blue plate & green +."""
    # Bottom skids
    for sy in (-0.36, 0.36):
        kc.rect_box("coal", 0, sy, 0.05, 1.42, 0.14, 0.10)

    # Main olive crate body + dark interior cavity floor
    kc.bevel_box("olive", 0, 0, 0.34, 1.38, 0.90, 0.50, 0.03)
    kc.rect_box("coal", 0, 0, 0.595, 1.22, 0.74, 0.04)

    # Upper perimeter rim walls framing the open bay (z=0.58..0.74)
    kc.rect_box("olive", 0, -0.40, 0.66, 1.36, 0.10, 0.16)
    kc.rect_box("olive", 0, 0.40, 0.66, 1.36, 0.10, 0.16)
    kc.rect_box("olive", -0.63, 0, 0.66, 0.10, 0.70, 0.16)
    kc.rect_box("olive", 0.63, 0, 0.66, 0.10, 0.70, 0.16)

    # Iron reinforcement ribs & steel clasps
    for sx in (-0.48, 0.48):
        kc.rect_box("iron", sx, -0.458, 0.41, 0.10, 0.03, 0.64)
        kc.rect_box("iron", sx, 0.458, 0.41, 0.10, 0.03, 0.64)
        kc.rect_box("steel", sx, -0.476, 0.62, 0.08, 0.025, 0.12)

    # Inside contents: brass cartridges (left) & tilted blue armor plate (right)
    kc.rect_box("iron_dark", -0.28, -0.02, 0.63, 0.50, 0.44, 0.06)
    for row in (-0.12, 0.08):
        for col in (-0.41, -0.17):
            kc.tube("brass", col, row, 0.73, 0.052, 0.15, 6)
            kc.cone("copper", col, row, 0.835, 0.048, 0.014, 0.065, 6)
    # Tilted perk_blue armor plate sitting in right half of crate
    obar("perk_blue", (0.28, 0.18, 0.64), (0.28, -0.10, 0.90), 0.22, 0.055, up=(0, 0, 1))
    obar("cyan", (0.28, 0.06, 0.77), (0.28, -0.02, 0.85), 0.14, 0.018, up=(0, 0, 1))
    # Olive cloth pouch tuck
    kc.rect_box("sage", 0.04, 0.16, 0.69, 0.18, 0.24, 0.14)

    # Open hinged lid angled backward ~62 degrees + support stays
    obar("olive", (0, 0.44, 0.73), (0, 0.84, 1.38), 0.70, 0.055, up=(0, 1, 0))
    for sx in (-0.64, 0.64):
        obar("iron", (sx, 0.45, 0.73), (sx, 0.85, 1.38), 0.045, 0.065, up=(0, 1, 0))
        obar("steel", (sx, 0.28, 0.72), (sx, 0.62, 1.04), 0.02, 0.02)
    # Green + cross emblem on front face and facing camera inside open lid
    kc.rect_box("coal", 0, -0.458, 0.36, 0.44, 0.02, 0.44)
    cross_emblem("supply_green", 0, -0.474, 0.36, 0.34, 0.10, 0.024, face="front")
    # Inner lid green + (shifted cleanly out along lid inward normal (-0.852Y, +0.524Z))
    obar("coal", (0, 0.517, 1.006), (0, 0.657, 1.236), 0.22, 0.014, up=(0, 1, 0))
    obar("supply_green", (0, 0.515, 1.031), (0, 0.635, 1.221), 0.052, 0.015, up=(0, 1, 0))
    obar("supply_green", (-0.15, 0.562, 1.132), (0.15, 0.562, 1.132), 0.052, 0.015, up=(0, 1, 0))


def station_workbench():
    """Attachment bench: steel frame, bench_orange worktop & visor hood, wrench silhouette."""
    # Four heavy steel legs + footpads
    for sx in (-0.68, 0.68):
        for sy in (-0.42, 0.42):
            kc.rect_box("coal", sx, sy, 0.38, 0.10, 0.10, 0.76)
            kc.rect_box("iron", sx, sy, 0.03, 0.16, 0.16, 0.06)

    # Lower utility shelf + parts bin
    kc.rect_box("iron_dark", 0, 0, 0.22, 1.38, 0.80, 0.06)
    kc.rect_box("olive", -0.34, -0.02, 0.35, 0.44, 0.46, 0.20)
    kc.rect_box("bench_orange", 0.38, -0.04, 0.32, 0.34, 0.40, 0.14)

    # Front modesty apron backing panel with bright bench_orange wrench emblem
    kc.rect_box("coal", 0, -0.38, 0.56, 1.28, 0.05, 0.34)
    wrench_icon("bench_orange", 0, -0.415, 0.56, 0.66, 0.20, 0.032, face="front")

    # Thick bench_orange worktop
    kc.bevel_box("bench_orange", 0, 0, 0.81, 1.54, 1.00, 0.12, 0.03)
    kc.rect_box("coal", 0, -0.506, 0.81, 1.52, 0.024, 0.05)

    # Worktop props: large recognizable wrench + gun barrel/clamp + small amber tray
    wrench_icon("steel", -0.24, -0.26, 0.89, 0.64, 0.18, 0.035, face="top")
    kc.rect_box("coal", 0.42, -0.14, 0.90, 0.38, 0.14, 0.06)
    kc.limb("iron", (0.28, -0.14, 0.95), (0.64, -0.14, 0.95), 0.028, 0.024, 6)
    kc.rect_box("amber", 0.44, 0.16, 0.91, 0.28, 0.18, 0.08)

    # Rear pegboard/tool rack wall & side steel uprights
    for sx in (-0.68, 0.68):
        kc.rect_box("iron", sx, 0.42, 1.14, 0.09, 0.09, 0.62)
    kc.rect_box("coal", 0, 0.40, 1.12, 1.32, 0.06, 0.54)
    kc.rect_box("steel", -0.36, 0.355, 1.16, 0.04, 0.02, 0.30)
    kc.rect_box("red", -0.36, 0.355, 1.24, 0.065, 0.028, 0.11)
    kc.rect_box("steel", -0.18, 0.355, 1.14, 0.04, 0.02, 0.26)
    kc.rect_box("bench_orange", 0.24, 0.355, 1.12, 0.44, 0.025, 0.16)

    # Angled bench_orange visor hood at top + under-hood task lamp
    obar("bench_orange", (0, 0.46, 1.48), (0, -0.14, 1.38), 0.77, 0.045, up=(0, 0, 1))
    kc.rect_box("coal", 0, -0.155, 1.38, 1.54, 0.035, 0.09)
    kc.rect_box("light", 0, 0.12, 1.38, 1.10, 0.10, 0.03)
    wrench_icon("coal", 0, 0.16, 1.505, 0.72, 0.20, 0.03, face="top")


def station_pap():
    """Pack-a-Punch forge: obsidian machine, violet energy chamber, 3 >>> chevrons."""
    # Heavy stepped obsidian plinth
    kc.box("pap_dark", 0, 0, 0.13, 1.56, 1.22, 0.26)
    for sx in (-0.68, 0.68):
        kc.rect_box("coal", sx, -0.54, 0.14, 0.18, 0.16, 0.26)

    # Lower front pedestal housing + 3 glowing violet chevrons
    kc.box("coal", 0, 0.04, 0.46, 1.40, 1.04, 0.42)
    for i in (-1, 0, 1):
        chevron_emblem("pap_violet", i * 0.34, -0.495, 0.44, 0.24, 0.22, 0.055, 0.03, face="front")

    # Left & right thick forged buttress pillars flanking open violet energy chamber
    for sx in (-0.54, 0.54):
        kc.box("coal", sx, 0.04, 0.94, 0.32, 0.98, 0.56)
        kc.rect_box("pap_violet", sx, -0.462, 0.94, 0.08, 0.025, 0.42)
        kc.rect_box("iron", sx * 1.28, 0.04, 0.94, 0.08, 0.68, 0.44)

    # Central recessed energy chamber backplate + glowing violet crystal & feed anvil
    kc.rect_box("pap_dark", 0, 0.32, 0.94, 0.78, 0.38, 0.56)
    kc.rect_box("iron_dark", 0, -0.10, 0.72, 0.68, 0.58, 0.10)
    kc.rect_box("pap_violet", 0, -0.12, 0.78, 0.56, 0.14, 0.03)
    kc.diamond("pap_violet", 0, -0.02, 0.98, 0.18, 0.14, 0.20)
    kc.diamond("ice", 0, -0.16, 0.98, 0.06, 0.04, 0.09)

    # Heavy overhanging top marquee header + twin exhaust capacitors
    kc.bevel_box("pap_dark", 0, -0.02, 1.42, 1.50, 0.98, 0.38, 0.04)
    kc.rect_box("coal", 0, -0.02, 1.63, 1.38, 0.84, 0.06)
    for sx in (-0.58, 0.58):
        kc.tube("iron", sx, 0.32, 1.70, 0.12, 0.18, 6)
        kc.tube("pap_violet", sx, 0.32, 1.80, 0.105, 0.04, 6)

    # 3 prominent bright pap_violet chevron bars >>> on front header AND roof top
    for i in (-1, 0, 1):
        chevron_emblem("pap_violet", i * 0.36, -0.525, 1.42, 0.26, 0.24, 0.06, 0.032, face="front")
        chevron_emblem("pap_violet", i * 0.36, -0.02, 1.668, 0.26, 0.42, 0.075, 0.028, face="top")


def station_perk():
    """Tall retro-tactical perk dispenser (~1.94m): perk_blue cabinet, glowing screen & marquee."""
    # Heavy chamfered perk_blue base plinth
    kc.bevel_box("perk_blue", 0, 0, 0.14, 1.18, 0.98, 0.28, 0.045)
    kc.rect_box("coal", 0, -0.495, 0.10, 0.88, 0.025, 0.08)

    # Main tall chamfered cabinet
    kc.bevel_box("coal", 0, 0.02, 0.92, 1.06, 0.86, 1.28, 0.04)
    # Corner perk_blue vertical trim pilasters
    for sx in (-0.50, 0.50):
        kc.rect_box("perk_blue", sx, -0.39, 0.92, 0.09, 0.09, 1.24)
        for sz in (0.64, 0.82, 1.00):
            kc.rect_box("steel", sx * 1.06, 0.04, sz, 0.03, 0.44, 0.05)

    # Lower dispense bay with twin glowing perk bottles inside
    kc.rect_box("steel", 0, -0.422, 0.49, 0.72, 0.06, 0.30)
    kc.rect_box("black", 0, -0.456, 0.48, 0.60, 0.025, 0.22)
    kc.tube("perk_blue", -0.14, -0.445, 0.45, 0.055, 0.13, 6)
    kc.tube("amber", 0.14, -0.445, 0.45, 0.055, 0.13, 6)

    # Central glowing cyan/blue front display screen with shield/plus motif
    kc.rect_box("steel", 0, -0.425, 1.08, 0.78, 0.055, 0.62)
    kc.rect_box("perk_blue", 0, -0.456, 1.08, 0.68, 0.025, 0.52)
    kc.rect_box("cyan", 0, -0.472, 1.08, 0.54, 0.018, 0.38)
    cross_emblem("ice", 0, -0.486, 1.08, 0.24, 0.07, 0.016, face="front")

    # Upper illuminated marquee header crown (z=1.56..1.90, crest to 1.94)
    kc.bevel_box("perk_blue", 0, -0.02, 1.72, 1.18, 0.98, 0.32, 0.04)
    kc.rect_box("coal", 0, -0.52, 1.72, 1.00, 0.04, 0.20)
    kc.rect_box("cyan", 0, -0.545, 1.72, 0.88, 0.022, 0.13)
    kc.rect_box("ice", 0, -0.56, 1.72, 0.62, 0.014, 0.055)
    kc.bevel_box("cyan", 0, -0.02, 1.905, 0.84, 0.62, 0.07, 0.02)


def station_box():
    """Mystery weapon chest: iron-bound steel & gold crate, amber seam & gold ? relief."""
    # Bottom iron skid plinth
    kc.box("iron_dark", 0, 0, 0.07, 1.56, 0.94, 0.14)

    # Main heavy steel body
    kc.bevel_box("iron", 0, 0, 0.38, 1.48, 0.86, 0.48, 0.03)

    # Warm amber glowing seam between chest body & lid
    kc.rect_box("amber", 0, 0, 0.64, 1.49, 0.87, 0.05)

    # Beveled upper steel lid
    kc.bevel_box("steel", 0, 0, 0.785, 1.52, 0.90, 0.24, 0.04)

    # Gold structural binding straps & side handles
    for sx in (-0.54, 0.54):
        kc.rect_box("gold", sx, 0, 0.38, 0.10, 0.89, 0.48)
        kc.rect_box("gold", sx, 0, 0.79, 0.11, 0.93, 0.26)
    for sx in (-0.77, 0.77):
        obar("gold", (sx, -0.18, 0.42), (sx, 0.18, 0.42), 0.028, 0.035)
    # Front padlock plate
    kc.rect_box("gold", 0, -0.455, 0.635, 0.16, 0.035, 0.14)
    kc.rect_box("coal", 0, -0.478, 0.615, 0.05, 0.02, 0.06)

    # Glowing gold ? relief on top lid and front face
    kc.rect_box("iron_dark", 0, 0, 0.912, 0.56, 0.58, 0.02)
    question_mark("gold", 0, 0, 0.932, 0.32, 0.46, 0.075, 0.03, face="top")

    kc.rect_box("iron_dark", 0, -0.436, 0.35, 0.44, 0.02, 0.38)
    question_mark("gold", 0, -0.454, 0.35, 0.24, 0.30, 0.052, 0.028, face="front")


def station_wallgun():
    """Angled dark tactical weapon rack pedestal (~1.50x0.72x0.78m) with amber accent rail."""
    # Grounded steel base
    kc.bevel_box("coal", 0, 0, 0.07, 1.50, 0.72, 0.14, 0.03)

    # Tapered dark iron pedestal core
    kc.loft("iron", [
        (0, 0, 0.14, 0.68, 0.30),
        (0, 0.02, 0.54, 0.64, 0.22),
    ], square=True)

    # Angled upper weapon display deck tilted slightly toward -Y
    obar("iron_dark", (0, -0.24, 0.52), (0, 0.24, 0.64), 0.74, 0.045, up=(0, 0, 1))
    # Bright amber front accent rail + side edge trim
    kc.rect_box("amber", 0, -0.265, 0.52, 1.48, 0.045, 0.055)
    for sx in (-0.71, 0.71):
        obar("amber", (sx, -0.24, 0.55), (sx, 0.24, 0.67), 0.032, 0.022, up=(0, 0, 1))

    # Twin Y-fork cradle stanchions to hold floating 3D weapon above rack
    for sx in (-0.38, 0.38):
        kc.rect_box("coal", sx, 0.02, 0.66, 0.09, 0.14, 0.14)
        kc.rect_box("steel", sx, -0.04, 0.74, 0.08, 0.04, 0.09)
        kc.rect_box("steel", sx, 0.08, 0.74, 0.08, 0.04, 0.09)
        kc.rect_box("amber", sx, -0.04, 0.788, 0.07, 0.035, 0.018)

    # Left status module light
    kc.rect_box("coal", -0.74, -0.02, 0.38, 0.07, 0.22, 0.16)
    kc.rect_box("amber", -0.78, -0.02, 0.38, 0.02, 0.14, 0.06)


def station_trap():
    """Electric/laser trap emitter pylon (~2.04m tall): octagonal base, coils & cyan arc crown."""
    # Octagonal armored base + 4 diagonal anchor feet
    kc.loft("coal", [
        (0, 0, 0.00, 0.64, 0.64),
        (0, 0, 0.22, 0.52, 0.52),
    ], sides=8)
    for ang in (math.pi * 0.25, math.pi * 0.75, math.pi * 1.25, math.pi * 1.75):
        cx, cy = math.cos(ang), math.sin(ang)
        obar("iron", (cx * 0.42, cy * 0.42, 0.115), (cx * 0.68, cy * 0.68, 0.055), 0.10, 0.05)
        obar("amber", (cx * 0.56, cy * 0.56, 0.112), (cx * 0.66, cy * 0.66, 0.092), 0.065, 0.014)

    # Armored collar & tapered central pylon shaft
    kc.tube("iron_dark", 0, 0, 0.32, 0.40, 0.20, 8)
    kc.cone("iron", 0, 0, 1.04, 0.23, 0.15, 1.26, 8)

    # Stacked alternating copper & glowing cyan insulator rings
    for sz, sr, col in (
        (0.62, 0.36, "copper"),
        (0.86, 0.33, "cyan"),
        (1.10, 0.30, "copper"),
        (1.36, 0.27, "cyan"),
    ):
        kc.tube(col, 0, 0, sz, sr, 0.095, 10)

    # Upper emitter head collar
    kc.tube("coal", 0, 0, 1.63, 0.28, 0.16, 8)

    # 4 outward-angled arc prongs framing the glowing cyan crown
    for ang in (0.0, math.pi * 0.5, math.pi, math.pi * 1.5):
        cx, cy = math.cos(ang), math.sin(ang)
        obar("steel", (cx * 0.24, cy * 0.24, 1.66), (cx * 0.38, cy * 0.38, 1.92), 0.036, 0.036)
        kc.diamond("cyan", cx * 0.38, cy * 0.38, 1.95, 0.045, 0.045, 0.055)

    # Glowing cyan arc crown orb + ice core apex (total height ~2.04m)
    kc.diamond("cyan", 0, 0, 1.86, 0.17, 0.17, 0.18)
    kc.diamond("ice", 0, 0, 1.86, 0.075, 0.075, 0.20)


def station_teleporter():
    """Quantum transfer platform (~2.04m wide): low octagonal pad, concentric glow & 4 fins."""
    # Main octagonal base pad (z=0..0.24)
    kc.loft("iron_dark", [
        (0, 0, 0.00, 1.02, 1.02),
        (0, 0, 0.18, 0.98, 0.98),
    ], sides=8)
    kc.loft("steel", [
        (0, 0, 0.18, 0.86, 0.86),
        (0, 0, 0.25, 0.82, 0.82),
    ], sides=8)

    # Concentric stacked glowing cyan / bio_glow discs (zero Z-fighting via +0.008 steps)
    kc.tube("cyan", 0, 0, 0.252, 0.72, 0.016, 12)
    kc.tube("coal", 0, 0, 0.260, 0.58, 0.016, 12)
    kc.tube("bio_glow", 0, 0, 0.268, 0.44, 0.016, 12)
    kc.tube("cyan_dark", 0, 0, 0.276, 0.26, 0.016, 10)
    kc.diamond("ice", 0, 0, 0.295, 0.12, 0.12, 0.035)

    # 4 cardinal amber threshold edge ticks
    for ang in (0.0, math.pi * 0.5, math.pi, math.pi * 1.5):
        cx, cy = math.cos(ang), math.sin(ang)
        obar("amber", (cx * 0.78, cy * 0.78, 0.205), (cx * 0.95, cy * 0.95, 0.175), 0.14, 0.022)

    # 4 angled perimeter emitter fins at diagonals
    for ang in (math.pi * 0.25, math.pi * 0.75, math.pi * 1.25, math.pi * 1.75):
        cx, cy = math.cos(ang), math.sin(ang)
        obar("coal", (cx * 0.90, cy * 0.90, 0.16), (cx * 0.72, cy * 0.72, 0.68), 0.08, 0.055)
        obar("cyan", (cx * 0.82, cy * 0.82, 0.24), (cx * 0.68, cy * 0.68, 0.62), 0.032, 0.022)


def station_salvage():
    """Military salvage footlocker: olive/iron heavy case with amber star/chevron badge."""
    # Bottom skids
    for sx in (-0.48, 0.48):
        kc.rect_box("coal", sx, 0, 0.035, 0.16, 0.80, 0.07)

    # Main olive case body & overhanging sage/olive lid
    kc.bevel_box("olive", 0, 0, 0.31, 1.38, 0.82, 0.48, 0.03)
    kc.bevel_box("sage", 0, 0, 0.62, 1.42, 0.86, 0.16, 0.03)

    # Iron reinforcement straps
    for sx in (-0.46, 0.46):
        kc.rect_box("iron", sx, 0, 0.31, 0.09, 0.84, 0.48)
        kc.rect_box("iron", sx, 0, 0.62, 0.10, 0.88, 0.17)
        kc.rect_box("steel", sx, -0.44, 0.56, 0.07, 0.03, 0.14)

    # Side carry handles
    for sx in (-0.71, 0.71):
        obar("iron_dark", (sx, -0.18, 0.36), (sx, 0.18, 0.36), 0.024, 0.028)

    # Bright amber star/chevron badge on lid (top) and compact chevron on front
    kc.rect_box("coal", 0, 0, 0.706, 0.56, 0.44, 0.018)
    chevron_emblem("amber", -0.12, 0, 0.720, 0.22, 0.30, 0.06, 0.022, face="top")
    kc.diamond("amber", 0.14, 0, 0.732, 0.13, 0.13, 0.032)

    kc.rect_box("coal", 0, -0.418, 0.34, 0.42, 0.02, 0.26)
    chevron_emblem("amber", -0.06, -0.432, 0.34, 0.18, 0.16, 0.045, 0.022, face="front")
    kc.diamond("gold", 0.11, -0.436, 0.34, 0.07, 0.025, 0.07)


def station_brazier():
    """Carved stone & wrought-iron votive fire brazier with ember coals & flame tongues."""
    # Stepped octagonal stone pedestal
    kc.loft("stone_dark", [
        (0, 0, 0.00, 0.58, 0.58),
        (0, 0, 0.14, 0.52, 0.52),
    ], sides=8)
    kc.loft("stone", [
        (0, 0, 0.14, 0.36, 0.36),
        (0, 0, 0.50, 0.30, 0.30),
    ], sides=8)
    kc.loft("stone_light", [
        (0, 0, 0.50, 0.44, 0.44),
        (0, 0, 0.62, 0.40, 0.40),
    ], sides=8)
    # Subtle moss accent patch on plinth corner
    kc.rect_box("crypt_moss", -0.34, -0.34, 0.145, 0.22, 0.18, 0.03)

    # 4 wrought-iron curved bracket legs supporting the bowl
    for ang in (math.pi * 0.25, math.pi * 0.75, math.pi * 1.25, math.pi * 1.75):
        cx, cy = math.cos(ang), math.sin(ang)
        obar("iron_dark", (cx * 0.34, cy * 0.34, 0.50), (cx * 0.58, cy * 0.58, 0.86), 0.048, 0.04)
        kc.diamond("gold", cx * 0.60, cy * 0.60, 0.89, 0.042, 0.042, 0.055)

    # Wide flared octagonal iron_dark fire bowl
    kc.loft("iron_dark", [
        (0, 0, 0.58, 0.34, 0.34),
        (0, 0, 0.84, 0.62, 0.62),
        (0, 0, 0.90, 0.58, 0.58),
    ], sides=8)

    # Glowing ember coal mound + chunky ember/coal lumps
    kc.loft("ember", [
        (0, 0, 0.84, 0.46, 0.46),
        (0, 0, 0.95, 0.30, 0.30),
    ], sides=8)
    for ox, oy, oz, col in (
        (-0.24, -0.14, 0.92, "coal"),
        (0.22, -0.18, 0.93, "ember"),
        (0.14, 0.22, 0.92, "coal"),
        (-0.18, 0.20, 0.93, "ember"),
    ):
        kc.diamond(col, ox, oy, oz, 0.12, 0.11, 0.075)

    # Stylized low-poly flame tongues (diamond primitives)
    kc.diamond("flame", 0, 0, 1.16, 0.19, 0.18, 0.30)
    kc.diamond("amber", 0, -0.06, 1.22, 0.10, 0.10, 0.24)
    kc.diamond("ember", -0.18, 0.06, 1.09, 0.11, 0.10, 0.19)
    kc.diamond("flame", 0.19, -0.04, 1.10, 0.10, 0.10, 0.18)
    kc.diamond("amber", 0.02, 0.18, 1.08, 0.09, 0.09, 0.16)


# ---------------------------------------------------------------------------
# Kit 2: "arsenal" — 8 weapons centered at (0,0,0), pointing +X
# ---------------------------------------------------------------------------

def wpn_pistol():
    """Compact dark-steel tactical pistol P-9 (~0.42m long, ivory grip)."""
    obar("ivory", (0.04, 0, -0.15), (0.09, 0, -0.01), 0.036, 0.044, up=(0, 1, 0))
    kc.rect_box("coal", 0.035, 0, -0.162, 0.095, 0.078, 0.025)
    kc.rect_box("gunmetal", 0.18, 0, 0.015, 0.28, 0.078, 0.055)
    kc.rect_box("iron", 0.14, 0, -0.035, 0.09, 0.024, 0.04)  # trigger guard
    kc.box("steel", 0.18, 0, 0.065, 0.31, 0.082, 0.072)
    kc.limb("coal", (0.32, 0, 0.068), (0.40, 0, 0.068), 0.026, 0.024, 8)
    kc.rect_box("coal", 0.055, 0, 0.112, 0.035, 0.055, 0.026)
    kc.rect_box("amber", 0.31, 0, 0.112, 0.028, 0.022, 0.024)


def wpn_smg():
    """Compact K-45 submachine gun (~0.62m long): foregrip, curved mag, cyan sight."""
    obar("coal", (-0.08, 0, 0.02), (0.04, 0, 0.02), 0.022, 0.045, up=(0, 1, 0))
    kc.rect_box("iron_dark", -0.085, 0, -0.005, 0.028, 0.05, 0.12)
    obar("coal", (0.05, 0, -0.14), (0.09, 0, -0.03), 0.034, 0.036, up=(0, 1, 0))
    kc.box("gunmetal", 0.21, 0, 0.015, 0.34, 0.105, 0.125)
    # Curved extended magazine sweeping slightly forward
    obar("coal", (0.28, 0, -0.04), (0.295, 0, -0.14), 0.032, 0.032, up=(0, 1, 0))
    obar("coal", (0.295, 0, -0.13), (0.335, 0, -0.22), 0.030, 0.030, up=(0, 1, 0))
    # Front foregrip & shrouded barrel
    kc.limb("iron", (0.37, 0, -0.03), (0.37, 0, -0.13), 0.028, 0.025, 6)
    kc.limb("steel", (0.37, 0, 0.025), (0.54, 0, 0.025), 0.032, 0.028, 8)
    kc.rect_box("coal", 0.51, 0, 0.025, 0.05, 0.072, 0.072)
    # Holographic cyan sight
    kc.rect_box("coal", 0.19, 0, 0.105, 0.12, 0.072, 0.058)
    kc.rect_box("cyan", 0.252, 0, 0.108, 0.018, 0.052, 0.038)


def wpn_shotgun():
    """Heavy pump-action R-12 shotgun (~0.82m long): wood stock/pump, amber trim, thick barrel."""
    obar("wood", (-0.12, 0, -0.08), (0.08, 0, -0.01), 0.046, 0.055, up=(0, 1, 0))
    kc.rect_box("coal", -0.125, 0, -0.082, 0.026, 0.095, 0.13)
    kc.box("gunmetal", 0.21, 0, 0.015, 0.31, 0.115, 0.125)
    # Side shell saddle on viewer side (-Y)
    for sx in (0.14, 0.21, 0.28):
        kc.tube("red", sx, -0.068, 0.015, 0.016, 0.07, 6)
    # Heavy upper barrel + lower magazine tube
    kc.limb("iron", (0.34, 0, 0.042), (0.70, 0, 0.042), 0.040, 0.038, 8)
    kc.limb("steel", (0.34, 0, -0.032), (0.64, 0, -0.032), 0.028, 0.026, 8)
    kc.rect_box("coal", 0.67, 0, 0.042, 0.06, 0.092, 0.092)
    kc.rect_box("amber", 0.68, 0, 0.098, 0.028, 0.024, 0.024)
    # Chunky wood pump forend with amber front collar
    kc.box("wood", 0.45, 0, -0.036, 0.20, 0.125, 0.088)
    kc.rect_box("amber", 0.545, 0, -0.036, 0.035, 0.13, 0.092)


def wpn_railgun():
    """Long sleek anti-materiel railgun (~1.05m long): scope, bipod lugs, glowing cyan coils."""
    obar("coal", (-0.14, 0, -0.04), (0.08, 0, 0.01), 0.046, 0.052, up=(0, 1, 0))
    obar("iron_dark", (0.06, 0, -0.14), (0.10, 0, -0.03), 0.032, 0.034, up=(0, 1, 0))
    kc.box("gunmetal", 0.25, 0, 0.015, 0.38, 0.118, 0.13)
    # Twin parallel upper/lower rail barrels + glowing cyan core rail between them
    kc.rect_box("iron", 0.66, 0, 0.058, 0.48, 0.072, 0.042)
    kc.rect_box("iron", 0.66, 0, -0.024, 0.48, 0.072, 0.042)
    kc.rect_box("cyan", 0.65, 0, 0.017, 0.44, 0.048, 0.030)
    # Three perk_blue / cyan induction coil clamps
    for cx in (0.50, 0.66, 0.82):
        kc.rect_box("perk_blue", cx, 0, 0.017, 0.048, 0.118, 0.138)
    # Sleek elevated sniper scope
    for mx in (0.18, 0.34):
        kc.rect_box("iron", mx, 0, 0.092, 0.038, 0.062, 0.048)
    kc.limb("coal", (0.12, 0, 0.135), (0.42, 0, 0.135), 0.038, 0.044, 8)
    kc.limb("cyan", (0.415, 0, 0.135), (0.43, 0, 0.135), 0.036, 0.036, 8)
    # Folded bipod lugs
    obar("steel", (0.56, -0.045, -0.045), (0.48, -0.055, -0.105), 0.018, 0.018)
    obar("steel", (0.56, 0.045, -0.045), (0.48, 0.055, -0.105), 0.018, 0.018)


def wpn_launcher():
    """Bulky M-6 revolving drum grenade launcher (~0.78m long) with bench_orange band."""
    obar("coal", (-0.12, 0, -0.05), (0.06, 0, 0.02), 0.036, 0.046, up=(0, 1, 0))
    kc.rect_box("coal", -0.125, 0, -0.055, 0.025, 0.085, 0.12)
    obar("coal", (0.05, 0, -0.15), (0.09, 0, -0.03), 0.034, 0.038, up=(0, 1, 0))
    kc.rect_box("iron", 0.22, 0, 0.055, 0.36, 0.11, 0.085)
    # Huge revolving drum cylinder
    kc.limb("gunmetal", (0.16, 0, -0.022), (0.36, 0, -0.022), 0.125, 0.125, 8)
    kc.limb("iron", (0.145, 0, -0.022), (0.165, 0, -0.022), 0.112, 0.112, 8)
    kc.limb("iron", (0.355, 0, -0.022), (0.375, 0, -0.022), 0.112, 0.112, 8)
    # Wide grenade barrel + bench_orange hazard band + muzzle collar
    kc.limb("coal", (0.36, 0, 0.012), (0.66, 0, 0.012), 0.064, 0.062, 8)
    kc.limb("bench_orange", (0.49, 0, 0.012), (0.58, 0, 0.012), 0.072, 0.072, 8)
    kc.limb("iron_dark", (0.62, 0, 0.012), (0.665, 0, 0.012), 0.070, 0.070, 8)
    # Front foregrip + leaf sight
    kc.limb("coal", (0.44, 0, -0.045), (0.44, 0, -0.15), 0.028, 0.025, 6)
    kc.rect_box("bench_orange", 0.36, 0, 0.118, 0.032, 0.065, 0.058)


def wpn_tesla():
    """Experimental Tesla coil rifle (~0.86m long): copper/cyan rings & forked prongs."""
    obar("coal", (-0.10, 0, -0.03), (0.07, 0, 0.01), 0.046, 0.052, up=(0, 1, 0))
    kc.rect_box("copper", -0.105, 0, -0.032, 0.026, 0.095, 0.115)
    obar("coal", (0.06, 0, -0.14), (0.10, 0, -0.03), 0.034, 0.036, up=(0, 1, 0))
    kc.box("iron_dark", 0.22, 0, 0.018, 0.34, 0.128, 0.138)
    # Side cyan capacitor canister
    kc.limb("cyan", (0.18, -0.088, 0.02), (0.34, -0.088, 0.02), 0.038, 0.038, 8)
    # Insulator spine & 3 stacked copper/cyan Tesla coil discs
    kc.limb("steel", (0.36, 0, 0.022), (0.62, 0, 0.022), 0.036, 0.030, 8)
    for cx, sr, col in ((0.41, 0.102, "copper"), (0.50, 0.094, "cyan"), (0.59, 0.084, "copper")):
        kc.limb(col, (cx - 0.018, 0, 0.022), (cx + 0.018, 0, 0.022), sr, sr, 8)
    # Forked emitter prongs + suspended cyan arc crystal
    obar("steel", (0.60, -0.03, 0.022), (0.76, -0.085, 0.065), 0.020, 0.020)
    obar("steel", (0.60, 0.03, 0.022), (0.76, 0.085, 0.065), 0.020, 0.020)
    obar("steel", (0.60, 0, -0.01), (0.75, 0, -0.065), 0.020, 0.020)
    kc.diamond("cyan", 0.72, 0, 0.022, 0.055, 0.055, 0.055)


def wpn_ray():
    """Retro-scifi experimental projector (~0.82m long): cooling fins & plasma_green core."""
    obar("coal", (-0.08, 0, -0.04), (0.07, 0, 0.01), 0.036, 0.046, up=(0, 1, 0))
    obar("crimson", (0.05, 0, -0.14), (0.09, 0, -0.03), 0.032, 0.034, up=(0, 1, 0))
    # Flared retro crimson receiver housing
    kc.box("crimson", 0.18, 0, 0.024, 0.28, 0.148, 0.155)
    kc.rect_box("steel", 0.18, 0, 0.125, 0.18, 0.028, 0.058)  # retro dorsal fin
    # Glowing plasma_green core chamber
    kc.limb("plasma_green", (0.31, 0, 0.024), (0.40, 0, 0.024), 0.085, 0.075, 8)
    # Tapered emitter barrel + 3 cooling disc fins
    kc.limb("steel", (0.38, 0, 0.024), (0.67, 0, 0.024), 0.058, 0.032, 8)
    for cx, sr in ((0.46, 0.105), (0.54, 0.092), (0.62, 0.078)):
        kc.limb("white", (cx - 0.014, 0, 0.024), (cx + 0.014, 0, 0.024), sr, sr, 8)
    kc.diamond("plasma_green", 0.70, 0, 0.024, 0.068, 0.058, 0.058)


def wpn_knife():
    """Tactical combat knife (~0.48m long): olive handle, iron crossguard, steel blade."""
    kc.rect_box("coal", -0.088, 0, 0, 0.028, 0.052, 0.062)  # pommel
    kc.limb("olive", (-0.074, 0, 0), (0.088, 0, 0), 0.038, 0.038, 6)
    for gx in (-0.044, -0.008, 0.028, 0.062):
        kc.limb("iron_dark", (gx - 0.007, 0, 0), (gx + 0.007, 0, 0), 0.042, 0.042, 6)
    kc.rect_box("iron_dark", 0.098, 0, 0, 0.030, 0.068, 0.155)  # crossguard
    kc.rect_box("steel", 0.098, 0, 0.080, 0.024, 0.052, 0.018)
    kc.rect_box("steel", 0.098, 0, -0.080, 0.024, 0.052, 0.018)
    # Clip-point tactical steel blade (extruded along Y, centered at y=0)
    extrude_y("steel", [
        (0.112, -0.044),
        (0.285, -0.044),
        (0.380, 0.018),
        (0.305, 0.046),
        (0.112, 0.046),
    ], 0.0, 0.024)
    kc.rect_box("coal", 0.20, 0, 0.022, 0.16, 0.030, 0.016)  # spine fuller accent


# ---------------------------------------------------------------------------
# Kit 2: "arsenal" — 5 pickups & 1 proximity mine (grounded near z=0)
# ---------------------------------------------------------------------------

def pickup_ammo():
    """Small olive/brass ammo box (~0.65x0.42x0.45m)."""
    kc.bevel_box("olive", 0, 0, 0.17, 0.62, 0.38, 0.34, 0.025)
    kc.bevel_box("sage", 0, 0, 0.37, 0.65, 0.42, 0.085, 0.022)
    kc.rect_box("coal", -0.32, 0, 0.26, 0.03, 0.14, 0.14)
    kc.rect_box("steel", -0.338, 0, 0.28, 0.02, 0.10, 0.06)
    obar("iron_dark", (-0.15, 0, 0.435), (0.15, 0, 0.435), 0.028, 0.022, up=(0, 0, 1))
    # Brass cartridge stripe ticks on front (-Y) and lid (+Z)
    for ox in (-0.12, 0.0, 0.12):
        kc.rect_box("brass", ox, -0.198, 0.18, 0.055, 0.022, 0.16)
        kc.rect_box("brass", ox, -0.10, 0.418, 0.055, 0.12, 0.018)


def pickup_medkit():
    """White clinical medkit box (~0.62x0.52x0.36m) with bright supply_green + crosses."""
    kc.bevel_box("white", 0, 0, 0.16, 0.60, 0.50, 0.32, 0.035)
    kc.rect_box("lab_panel", 0, 0, 0.24, 0.612, 0.512, 0.024)
    # Front snap clasps
    for sx in (-0.18, 0.18):
        kc.rect_box("coal", sx, -0.258, 0.24, 0.08, 0.025, 0.065)
    # Rear-edge carry handle so top cross remains bold & readable
    obar("iron", (-0.13, 0.24, 0.338), (0.13, 0.24, 0.338), 0.026, 0.022, up=(0, 0, 1))
    # Bright supply_green + on top and front/sides
    cross_emblem("supply_green", 0, -0.02, 0.328, 0.28, 0.09, 0.020, face="top")
    cross_emblem("supply_green", 0, -0.258, 0.125, 0.16, 0.052, 0.020, face="front")
    cross_emblem("supply_green", -0.308, 0, 0.135, 0.15, 0.048, 0.020, face="side")
    cross_emblem("supply_green", 0.308, 0, 0.135, 0.15, 0.048, 0.020, face="side")


def pickup_plate():
    """Beveled tactical perk_blue ballistic armor plate (~0.56x0.16x0.62m)."""
    # Outer dark Kevlar SAPI silhouette seated cleanly at z=0
    sapi_outer = [
        (-0.26, 0.00), (0.26, 0.00),
        (0.28, 0.38), (0.15, 0.59),
        (-0.15, 0.59), (-0.28, 0.38),
    ]
    extrude_y("iron_dark", sapi_outer, 0.0, 0.115)
    # Inner raised perk_blue ballistic ceramic face on both sides
    sapi_inner = [
        (-0.21, 0.048), (0.21, 0.048),
        (0.225, 0.365), (0.125, 0.535),
        (-0.125, 0.535), (-0.225, 0.365),
    ]
    extrude_y("perk_blue", sapi_inner, 0.0, 0.145)
    # Top shoulder strap tabs, lower base foot strip & tactical corner rivets
    for sx in (-0.11, 0.11):
        kc.rect_box("coal", sx, 0, 0.595, 0.075, 0.115, 0.048)
    kc.rect_box("coal", 0, 0, 0.028, 0.42, 0.158, 0.036)
    for sx in (-0.16, 0.16):
        kc.rect_box("steel", sx, -0.078, 0.12, 0.038, 0.022, 0.038)
        kc.rect_box("steel", sx, 0.078, 0.12, 0.038, 0.022, 0.038)
    chevron_emblem("cyan", 0, -0.080, 0.31, 0.18, 0.16, 0.042, 0.018, face="front")
    chevron_emblem("cyan", 0, 0.080, 0.31, 0.18, 0.16, 0.042, 0.018, face="front")


def pickup_grenade():
    """Ribbed olive/red frag grenade (~0.32m diameter, 0.46m tall)."""
    kc.loft("olive", [
        (0, 0, 0.00, 0.09, 0.09),
        (0, 0, 0.06, 0.145, 0.145),
        (0, 0, 0.11, 0.132, 0.132),
        (0, 0, 0.17, 0.160, 0.160),
        (0, 0, 0.23, 0.145, 0.145),
        (0, 0, 0.29, 0.135, 0.135),
        (0, 0, 0.32, 0.085, 0.085),
    ], sides=8)
    kc.tube("red", 0, 0, 0.23, 0.158, 0.044, 8)
    # Steel fuse neck
    kc.tube("steel", 0, 0, 0.365, 0.058, 0.095, 8)
    kc.rect_box("coal", 0, 0, 0.415, 0.13, 0.085, 0.032)
    # Spoon lever arcing down +X side
    obar("iron", (0.04, 0, 0.41), (0.165, 0, 0.32), 0.024, 0.014, up=(0, 1, 0))
    obar("iron", (0.165, 0, 0.32), (0.18, 0, 0.14), 0.024, 0.014, up=(0, 1, 0))
    # Brass pull-pin ring protruding to -X
    obar("brass", (-0.06, 0, 0.395), (-0.135, 0, 0.44), 0.014, 0.014)
    obar("brass", (-0.135, 0, 0.44), (-0.175, 0, 0.39), 0.014, 0.014)
    obar("brass", (-0.175, 0, 0.39), (-0.135, 0, 0.34), 0.014, 0.014)
    obar("brass", (-0.135, 0, 0.34), (-0.06, 0, 0.395), 0.014, 0.014)


def pickup_drop():
    """Floating faceted gold tactical star/diamond emblem beacon (~0.70m across, 0.78m tall)."""
    kc.diamond("gold", 0, 0, 0.42, 0.18, 0.18, 0.36)
    kc.diamond("gold", 0, 0, 0.42, 0.35, 0.095, 0.12)
    kc.diamond("gold", 0, 0, 0.42, 0.095, 0.35, 0.12)
    # Octagonal tilted beacon frame around the star core (8 obar segments = 96 tris)
    ring_r = 0.28
    for i in range(8):
        a0 = i * math.tau / 8
        a1 = (i + 1) * math.tau / 8
        p0 = (math.cos(a0) * ring_r, math.sin(a0) * ring_r, 0.42 + math.sin(a0 * 2) * 0.04)
        p1 = (math.cos(a1) * ring_r, math.sin(a1) * ring_r, 0.42 + math.sin(a1 * 2) * 0.04)
        obar("gold", p0, p1, 0.024, 0.024)
    # Subtle light inner facet corner star pips
    for sx in (-0.23, 0.23):
        for sy in (-0.23, 0.23):
            kc.diamond("light", sx, sy, 0.42, 0.055, 0.055, 0.09)


def prop_mine():
    """Low octagonal dark proximity mine (~0.68m diameter, 0.24m tall)."""
    kc.loft("coal", [
        (0, 0, 0.00, 0.34, 0.34),
        (0, 0, 0.10, 0.31, 0.31),
    ], sides=8)
    kc.loft("iron_dark", [
        (0, 0, 0.10, 0.285, 0.285),
        (0, 0, 0.175, 0.20, 0.20),
    ], sides=8)
    # 4 perimeter lugs & 4 amber hazard ticks
    for ang in (0.0, math.pi * 0.5, math.pi, math.pi * 1.5):
        cx, cy = math.cos(ang), math.sin(ang)
        obar("iron", (cx * 0.26, cy * 0.26, 0.05), (cx * 0.36, cy * 0.36, 0.04), 0.048, 0.032)
    for ang in (math.pi * 0.25, math.pi * 0.75, math.pi * 1.25, math.pi * 1.75):
        cx, cy = math.cos(ang), math.sin(ang)
        obar("amber", (cx * 0.20, cy * 0.20, 0.178), (cx * 0.275, cy * 0.275, 0.118), 0.042, 0.014)
    # Trigger collar + glowing red center dome (top z=0.24)
    kc.tube("coal", 0, 0, 0.185, 0.135, 0.030, 8)
    kc.cone("red", 0, 0, 0.212, 0.112, 0.068, 0.056, 8)


# ---------------------------------------------------------------------------
# Entry point
# ---------------------------------------------------------------------------

STATIONS = [
    ("station_power", station_power),
    ("station_supply", station_supply),
    ("station_workbench", station_workbench),
    ("station_pap", station_pap),
    ("station_perk", station_perk),
    ("station_box", station_box),
    ("station_wallgun", station_wallgun),
    ("station_trap", station_trap),
    ("station_teleporter", station_teleporter),
    ("station_salvage", station_salvage),
    ("station_brazier", station_brazier),
]

ARSENAL = [
    ("wpn_pistol", wpn_pistol),
    ("wpn_smg", wpn_smg),
    ("wpn_shotgun", wpn_shotgun),
    ("wpn_railgun", wpn_railgun),
    ("wpn_launcher", wpn_launcher),
    ("wpn_tesla", wpn_tesla),
    ("wpn_ray", wpn_ray),
    ("wpn_knife", wpn_knife),
    ("pickup_ammo", pickup_ammo),
    ("pickup_medkit", pickup_medkit),
    ("pickup_plate", pickup_plate),
    ("pickup_grenade", pickup_grenade),
    ("pickup_drop", pickup_drop),
    ("prop_mine", prop_mine),
]


def build_all():
    manifest = []
    for name, fn in STATIONS:
        kc.clear_parts()
        kc.part(name)
        fn()
        manifest.append(kc.export(name, "stations"))
    for name, fn in ARSENAL:
        kc.clear_parts()
        kc.part(name)
        fn()
        manifest.append(kc.export(name, "arsenal"))
    return manifest
