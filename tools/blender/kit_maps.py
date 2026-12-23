"""Procedural 3D map cells, walls, gates, voids, and props for VECTORFALL maps.

Coordinate convention:
- Blender Z is UP, X is right, -Y is forward (exported as glTF +Z).
- Ground surface top sits at z = 0.0 (floor slabs extend slightly downward).
- Scale: 1.0 3D unit = 80 simulation units -> 1 map cell = 4.0 x 4.0 3D units.
- Overlapping surface decals and trim are offset by >= 0.004 to prevent Z-fighting.
"""
import math

import kit_common as kc


def _rot_box(c, x, y, z, w, d, h, rx=0.0, ry=0.0, rz=0.0):
    """Sharp 8-vert box rotated locally by Rx -> Ry -> Rz then translated to (x, y, z)."""
    hw, hd, hh = w / 2, d / 2, h / 2
    cx, sx = math.cos(rx), math.sin(rx)
    cy, sy = math.cos(ry), math.sin(ry)
    cz, sz = math.cos(rz), math.sin(rz)
    local = [
        (-hw, -hd, -hh), (hw, -hd, -hh), (hw, hd, -hh), (-hw, hd, -hh),
        (-hw, -hd, hh), (hw, -hd, hh), (hw, hd, hh), (-hw, hd, hh),
    ]
    base = len(kc.verts)
    for px, py, pz in local:
        y1 = py * cx - pz * sx
        z1 = py * sx + pz * cx
        x2 = px * cy + z1 * sy
        z2 = -px * sy + z1 * cy
        x3 = x2 * cz - y1 * sz
        y3 = x2 * sz + y1 * cz
        kc.verts.append((x + x3, y + y3, z + z2))
    kc.faces.extend([
        (base + 3, base + 2, base + 1, base + 0),
        (base + 4, base + 5, base + 6, base + 7),
        (base + 0, base + 1, base + 5, base + 4),
        (base + 1, base + 2, base + 6, base + 5),
        (base + 2, base + 3, base + 7, base + 6),
        (base + 3, base + 0, base + 4, base + 7),
    ])
    kc.colors.extend([c] * 6)


def _draw_oct_ring(c, r_in, r_out, z0, z1, n=8, phase=None):
    """Hollow polygonal ring with strictly outward-wound quad faces."""
    if phase is None:
        phase = math.pi / n
    base = len(kc.verts)
    for i in range(n):
        ang = i * kc.TAU / n + phase
        ca, sa = math.cos(ang), math.sin(ang)
        kc.verts.extend([
            (ca * r_in, sa * r_in, z0),
            (ca * r_out, sa * r_out, z0),
            (ca * r_out, sa * r_out, z1),
            (ca * r_in, sa * r_in, z1),
        ])
    for i in range(n):
        a = base + i * 4
        b = base + ((i + 1) % n) * 4
        kc.faces.extend([
            (b + 0, b + 1, a + 1, a + 0),  # bottom (-Z)
            (a + 3, a + 2, b + 2, b + 3),  # top (+Z)
            (a + 1, b + 1, b + 2, a + 2),  # outer (+radial)
            (b + 0, a + 0, a + 3, b + 3),  # inner (-radial)
        ])
        kc.colors.extend([c] * 4)


# ---------------------------------------------------------------------------
# Búnker 17 (kit = "map_bunker")
# ---------------------------------------------------------------------------

def bunker_cell_a():
    """4.0x4.0m weathered concrete hangar floor with beveled expansion joints and rusted drain hatch."""
    kc.rect_box("bunker_seam", 0, 0, -0.09, 4.0, 4.0, 0.14)  # top at -0.02
    for sx in (-1, 1):
        for sy in (-1, 1):
            col = "bunker_slab" if sx * sy > 0 else "bunker_slab_alt"
            kc.bevel_box(col, sx * 1.0, sy * 1.0, -0.05, 1.94, 1.94, 0.10, 0.025)  # top at 0.0
            kc.tube("bunker_gunmetal", sx * 1.76, sy * 1.76, 0.002, 0.05, 0.012, 6)

    # Recessed rusted cast-iron inspection hatch at slab intersection
    kc.rect_box("bunker_seam", 0, 0, -0.008, 0.68, 0.68, 0.028)
    kc.box("bunker_gunmetal", 0, 0, 0.006, 0.56, 0.56, 0.012)
    kc.rect_box("bunker_rust", 0, 0, 0.014, 0.44, 0.05, 0.008)
    kc.rect_box("bunker_steel", 0, 0, 0.015, 0.22, 0.045, 0.008)


def bunker_cell_b():
    """4.0x4.0m military convoy lane with faded single dashed ochre stripe and rusted drainage grate."""
    kc.rect_box("bunker_seam", 0, 0, -0.09, 4.0, 4.0, 0.14)  # top at -0.02
    for sx in (-1, 1):
        for sy in (-1, 1):
            kc.bevel_box("bunker_slab", sx * 1.26, sy * 0.98, -0.05, 1.40, 1.92, 0.10, 0.025)
        # Heavy rusted iron trench curb rails
        kc.rect_box("bunker_gunmetal", sx * 0.56, 0, -0.002, 0.08, 3.94, 0.032)

    # Single muted worn ochre dashed military lane marking on one side (no saturated double stripes)
    for y_off in (-1.05, 1.05):
        kc.rect_box("bunker_ochre", -1.42, y_off, 0.003, 0.11, 1.15, 0.008)

    # Central recessed industrial drainage trench & rusted iron grate slats
    kc.rect_box("coal", 0, 0, -0.046, 1.12, 3.92, 0.06)
    kc.rect_box("bunker_seam", 0, 0, -0.018, 0.08, 3.88, 0.04)
    for sx in (-0.26, 0.26):
        kc.rect_box("bunker_rust", sx, 0, -0.007, 0.05, 3.88, 0.018)
    for i in range(-5, 6):
        kc.rect_box("bunker_gunmetal", 0, i * 0.34, -0.004, 1.02, 0.10, 0.024)


def bunker_wall_long():
    """4.0x0.56x2.45m DOUBLE-SIDED armored concrete bunker wall (~1.65x operator height)."""
    # Heavy reinforced concrete plinth base (z: 0.0 .. 0.36)
    kc.bevel_box("bunker_seam", 0, 0, 0.18, 4.0, 0.58, 0.36, 0.03)
    # Main thick concrete bulkhead core (z: 0.34 .. 2.28)
    kc.rect_box("bunker_slab_alt", 0, 0, 1.31, 4.0, 0.46, 1.94)
    # Top armored steel parapet coping (z: 2.24 .. 2.45)
    kc.bevel_box("bunker_gunmetal", 0, 0, 2.33, 4.0, 0.58, 0.18, 0.03)
    kc.rect_box("bunker_steel", 0, 0, 2.43, 3.92, 0.22, 0.04)

    # 3 heavy vertical concrete/iron buttress ribs on both faces
    for x in (-1.72, 0.0, 1.72):
        kc.bevel_box("bunker_gunmetal", x, 0, 1.20, 0.34, 0.62, 2.36, 0.03)
        for sy in (-1, 1):
            kc.rect_box("bunker_rust", x, sy * 0.315, 0.55, 0.20, 0.025, 0.28)
            kc.rect_box("bunker_steel", x, sy * 0.318, 1.92, 0.18, 0.030, 0.24)

    # Double-sided recessed concrete bays with subtle low ochre stencil trim & rusted louver vents
    for bx in (-0.86, 0.86):
        for sy in (-1, 1):
            kc.rect_box("bunker_slab", bx, sy * 0.236, 1.32, 1.30, 0.034, 1.56)
            # Subtle weathered low ochre safety band near base
            kc.rect_box("bunker_ochre", bx, sy * 0.256, 0.52, 1.24, 0.016, 0.075)
            kc.rect_box("bunker_seam", bx, sy * 0.254, 0.44, 1.24, 0.014, 0.035)
            # Dark recessed intake louvers high on the wall
            kc.rect_box("coal", bx, sy * 0.258, 1.72, 0.90, 0.036, 0.36)
            for k in (-1, 0, 1):
                kc.rect_box("bunker_gunmetal", bx, sy * 0.280, 1.72 + k * 0.095, 0.80, 0.024, 0.042)


def bunker_gate_full():
    """4.0x0.58x2.65m DOUBLE-SIDED armored blast door with weathered steel leaves & alarm lamps."""
    kc.rect_box("coal", 0, 0, 1.28, 3.98, 0.48, 2.56)
    for sx in (-1, 1):
        # Heavy steel jamb pillars
        kc.bevel_box("bunker_gunmetal", sx * 1.78, 0, 1.30, 0.46, 0.62, 2.60, 0.035)
        kc.rect_box("bunker_rust", sx * 1.55, 0, 1.25, 0.16, 0.52, 2.50)
        for sy in (-1, 1):
            for z in (0.55, 1.15, 1.75):
                kc.rect_box("bunker_ochre", sx * 1.78, sy * 0.320, z, 0.28, 0.024, 0.11)
            # Heavy ribbed armored blast leaves
            kc.rect_box("bunker_gunmetal", sx * 0.75, sy * 0.248, 1.22, 1.44, 0.056, 2.40)
            for z in (0.38, 0.92, 1.46, 2.00):
                kc.rect_box("bunker_rust", sx * 0.75, sy * 0.282, z, 1.32, 0.030, 0.085)
            kc.rect_box("bunker_ochre", sx * 0.11, sy * 0.284, 1.22, 0.08, 0.028, 2.30)

    # Central reinforced lock mechanism with red alarm indicator
    for sy in (-1, 1):
        kc.box("black", 0, sy * 0.315, 1.24, 0.50, 0.11, 0.46)
        kc.rect_box("red", 0, sy * 0.378, 1.31, 0.28, 0.026, 0.075)
        kc.rect_box("bunker_ochre", 0, sy * 0.378, 1.13, 0.22, 0.022, 0.05)

    # Heavy top lintel & twin crimson overhead warning lamps
    kc.rect_box("bunker_gunmetal", 0, 0, 2.52, 4.0, 0.60, 0.18)
    for sx in (-0.65, 0.65):
        kc.rect_box("coal", sx, 0, 2.60, 0.46, 0.34, 0.05)
        kc.rect_box("red", sx, 0, 2.63, 0.34, 0.20, 0.04)
        for sy in (-1, 1):
            kc.rect_box("red", sx, sy * 0.312, 2.52, 0.42, 0.028, 0.075)


def bunker_void():
    """4.0x4.0m recessed industrial maintenance pit with rusted pipes and weathered concrete curb."""
    kc.rect_box("black", 0, 0, -0.22, 4.0, 4.0, 0.10)
    for sy in (-1, 1):
        kc.rect_box("coal", 0, sy * 0.75, -0.15, 3.20, 0.55, 0.04)

    # Rusted industrial conduits across trench
    kc.limb("bunker_gunmetal", (-1.75, -0.60, -0.07), (1.75, -0.60, -0.07), 0.14, 0.14, 8)
    for x in (-0.75, 0.75):
        kc.limb("bunker_rust", (x - 0.05, -0.60, -0.07), (x + 0.05, -0.60, -0.07), 0.18, 0.18, 8)
    kc.limb("bunker_rust", (-1.75, 0.45, -0.09), (1.75, 0.45, -0.09), 0.09, 0.09, 8)
    kc.limb("bunker_gunmetal", (0.70, -1.75, -0.11), (0.70, 1.75, -0.11), 0.08, 0.08, 8)

    # Recessed rusted machinery blocks
    kc.bevel_box("bunker_seam", -0.55, 0.35, -0.06, 0.92, 0.72, 0.22, 0.03)
    kc.tube("bunker_steel", -0.55, 0.35, 0.07, 0.16, 0.06, 8)
    kc.box("bunker_gunmetal", 0.78, -0.25, -0.08, 0.68, 0.62, 0.18)

    # Weathered concrete perimeter curb without bright yellow stripes
    for sy in (-1, 1):
        kc.bevel_box("bunker_slab_alt", 0, sy * 1.80, -0.01, 4.0, 0.40, 0.30, 0.035)
    for sx in (-1, 1):
        kc.bevel_box("bunker_slab_alt", sx * 1.80, 0, -0.01, 0.40, 3.20, 0.30, 0.035)
        for sy in (-1, 1):
            kc.rect_box("bunker_gunmetal", sx * 1.76, sy * 1.76, 0.01, 0.44, 0.44, 0.30)


def bunker_vehicle():
    """Weathered armored military 4x4 jeep (2.45x1.64x1.54m), length along X, front +X, resting at z=0."""
    # 4 heavy off-road wheels (radius 0.34, touching z = 0.0)
    for sx in (-0.74, 0.74):
        for sy in (-0.68, 0.68):
            kc.wheel("coal", "bunker_steel", sx, sy, 0.34, 0.34, 0.26, sides=8)
        kc.limb("bunker_rust", (sx, -0.66, 0.34), (sx, 0.66, 0.34), 0.06, 0.06, 6)

    # Underbody chassis, rusted skid plate & heavy steel bumpers
    kc.rect_box("coal", 0, 0, 0.38, 2.08, 1.06, 0.18)
    kc.rect_box("bunker_gunmetal", 1.16, 0, 0.48, 0.16, 1.48, 0.18)
    kc.rect_box("bunker_gunmetal", -1.16, 0, 0.48, 0.14, 1.44, 0.16)

    # Chamfered tactical olive drab hull, hood, wheel arches & stowage skirts
    kc.bevel_box("bunker_olive", -0.02, 0, 0.64, 2.24, 1.38, 0.38, 0.05)
    kc.bevel_box("bunker_olive", 0.64, 0, 0.87, 0.90, 1.26, 0.16, 0.035)
    for sy in (-1, 1):
        kc.rect_box("bunker_olive_dark", 0, sy * 0.72, 0.65, 0.78, 0.14, 0.14)
        kc.rect_box("bunker_rust", -0.22, sy * 0.696, 0.54, 0.96, 0.018, 0.08)
        # Blackout military headlights & muted taillights
        kc.rect_box("bunker_steel", 1.11, sy * 0.42, 0.71, 0.04, 0.18, 0.12)
        kc.rect_box("bunker_red", -1.14, sy * 0.46, 0.68, 0.03, 0.16, 0.09)

    # Armored radiator grille & worn military stencil star on hood
    kc.rect_box("coal", 1.105, 0, 0.70, 0.035, 0.58, 0.24)
    for k in (-2, -1, 0, 1, 2):
        kc.rect_box("bunker_gunmetal", 1.124, k * 0.10, 0.70, 0.018, 0.04, 0.20)
    kc.diamond("ivory", 0.68, 0, 0.956, 0.20, 0.20, 0.010)

    # Armored cab interior & side armor plates
    kc.rect_box("coal", -0.42, 0, 0.86, 1.04, 1.06, 0.12)
    for sy in (-1, 1):
        kc.rect_box("bunker_olive_dark", -0.38, sy * 0.58, 0.99, 1.14, 0.12, 0.38)

    # Angled dark reinforced windshield & heavy roll cage
    _rot_box("coal", 0.19, 0, 1.09, 0.07, 1.16, 0.44, ry=-0.32)
    _rot_box("glass_blue", 0.225, 0, 1.09, 0.02, 1.04, 0.34, ry=-0.32)
    for sy in (-1, 1):
        kc.limb("bunker_olive_dark", (0.26, sy * 0.61, 0.86), (0.11, sy * 0.61, 1.35), 0.05, 0.05, 6)
        kc.limb("bunker_gunmetal", (-0.98, sy * 0.60, 0.82), (-0.86, sy * 0.60, 1.37), 0.048, 0.048, 6)
        kc.limb("bunker_gunmetal", (-0.88, sy * 0.60, 1.37), (0.13, sy * 0.60, 1.37), 0.048, 0.048, 6)
    kc.rect_box("bunker_olive", 0.11, 0, 1.35, 0.07, 1.28, 0.08)

    # Roof rack with weathered spare tire & cargo box (top at ~1.54m)
    kc.rect_box("bunker_gunmetal", -0.38, 0, 1.38, 1.08, 1.22, 0.07)
    kc.tube("coal", -0.46, 0, 1.47, 0.30, 0.13, 8)
    kc.tube("bunker_steel", -0.46, 0, 1.48, 0.14, 0.14, 6)
    kc.bevel_box("bunker_olive_dark", -0.04, 0.32, 1.46, 0.36, 0.38, 0.14, 0.02)


def bunker_cover():
    """Weathered military cargo pallet (1.56x1.56x1.32m) with olive ammo crates, dark steel straps & rusted drum."""
    # Weathered timber pallet base (z: 0.0 .. 0.14)
    for sx in (-1, 0, 1):
        kc.rect_box("wood", sx * 0.60, 0, 0.045, 0.15, 1.54, 0.09)
    for i in range(-2, 3):
        kc.rect_box("wood", 0, i * 0.32, 0.115, 1.54, 0.21, 0.05)

    # Stacked beveled weathered olive drab military crates
    kc.bevel_box("bunker_olive", -0.28, -0.08, 0.47, 0.92, 1.12, 0.66, 0.035)
    kc.rect_box("bunker_olive_dark", -0.28, -0.08, 0.77, 0.96, 1.16, 0.075)
    kc.bevel_box("bunker_olive_dark", -0.30, -0.14, 1.05, 0.72, 0.76, 0.50, 0.03)
    kc.bevel_box("bunker_olive", -0.25, 0.60, 0.29, 0.52, 0.32, 0.30, 0.025)

    # Dark steel latches & muted stencil marking (NO bright yellow straps!)
    kc.rect_box("bunker_gunmetal", -0.28, -0.66, 0.66, 0.18, 0.03, 0.15)
    kc.rect_box("bunker_gunmetal", -0.30, -0.54, 1.05, 0.14, 0.03, 0.11)
    kc.rect_box("ivory", -0.30, -0.14, 1.305, 0.24, 0.16, 0.010)

    # Dark weathered iron tie-down bands
    for y_pos in (-0.34, 0.04):
        kc.rect_box("bunker_gunmetal", -0.28, y_pos, 0.47, 0.97, 0.055, 0.68)
        kc.rect_box("bunker_gunmetal", -0.30, y_pos, 1.05, 0.77, 0.050, 0.52)

    # Weathered dark red/rust fuel drum beside crates
    kc.tube("bunker_rust", 0.46, 0.16, 0.61, 0.30, 0.94, 12)
    kc.tube("bunker_red", 0.46, 0.16, 0.66, 0.306, 0.20, 12)
    for z in (0.19, 0.45, 1.06):
        kc.tube("coal", 0.46, 0.16, z, 0.315, 0.05, 12)
    kc.tube("bunker_steel", 0.56, 0.20, 1.10, 0.055, 0.04, 6)


def bunker_vent():
    """1.2x1.2x0.08m recessed rusted cast-iron floor grate."""
    kc.rect_box("black", 0, 0, 0.015, 1.06, 1.06, 0.03)
    for sy in (-1, 1):
        kc.rect_box("bunker_gunmetal", 0, sy * 0.53, 0.0375, 1.18, 0.12, 0.075)
    for sx in (-1, 1):
        kc.rect_box("bunker_gunmetal", sx * 0.53, 0, 0.0375, 0.12, 0.94, 0.075)
        for sy in (-1, 1):
            kc.rect_box("bunker_rust", sx * 0.50, sy * 0.50, 0.045, 0.20, 0.20, 0.070)

    for i in range(-3, 4):
        _rot_box("bunker_steel", 0, i * 0.13, 0.046, 0.94, 0.105, 0.018, rx=0.38)
    kc.rect_box("coal", 0, 0, 0.044, 0.045, 0.94, 0.068)


# ---------------------------------------------------------------------------
# Complejo Hélix (kit = "map_helix")
# ---------------------------------------------------------------------------

def helix_cell_a():
    """4.0x4.0m clinical ceramic lab floor with 4 beveled panels, hatch, and cyan_dark accent."""
    kc.rect_box("lab_deep", 0, 0, -0.09, 4.0, 4.0, 0.14)  # top at -0.02
    for sx in (-1, 1):
        for sy in (-1, 1):
            col = "lab_tile" if sx * sy > 0 else "lab_panel"
            kc.bevel_box(col, sx * 1.0, sy * 1.0, -0.05, 1.92, 1.92, 0.10, 0.035)  # top at 0.0
            kc.tube("lab_dark", sx * 1.74, sy * 1.74, 0.004, 0.055, 0.016, 6)  # top at 0.012

    # Central hatch with subtle cyan_dark bars
    kc.rect_box("lab_dark", 0, 0, -0.008, 0.78, 0.78, 0.032)  # top at 0.008
    kc.box("lab_slate", 0, 0, 0.009, 0.64, 0.64, 0.014)  # top at 0.016
    for sy in (-0.16, 0.16):
        kc.rect_box("cyan_dark", 0, sy, 0.019, 0.44, 0.055, 0.008)  # top at 0.023
    for sx in (-1, 1):
        for sy in (-1, 1):
            kc.rect_box("cyan_dark", sx * 0.95, sy * 1.84, 0.004, 0.38, 0.055, 0.012)  # top at 0.010


def helix_cell_b():
    """4.0x4.0m biocontainment corridor with cyan guide strips and central cryo-conduit grates."""
    kc.rect_box("lab_deep", 0, 0, -0.09, 4.0, 4.0, 0.14)  # top at -0.02
    for sx in (-1, 1):
        for sy in (-1, 1):
            kc.bevel_box("lab_panel", sx * 1.32, sy * 0.98, -0.05, 1.28, 1.90, 0.10, 0.03)
        kc.rect_box("cyan_dark", sx * 1.76, 0, 0.003, 0.12, 3.60, 0.010)  # top at 0.008
        for sy in (-0.95, 0.95):
            kc.rect_box("cyan", sx * 1.76, sy, 0.008, 0.068, 1.35, 0.010)  # top at 0.013
        kc.rect_box("lab_slate", sx * 0.66, 0, 0.002, 0.08, 3.92, 0.028)  # top at 0.016

    # Recessed cryo-conduit trench & steel grate slats
    kc.rect_box("lab_dark", 0, 0, -0.06, 1.36, 3.92, 0.06)  # top at -0.03
    kc.rect_box("cyan_mid", 0, 0, -0.020, 0.28, 3.84, 0.024)  # top at -0.008
    kc.rect_box("bio_glow", 0, 0, -0.007, 0.10, 3.82, 0.010)  # top at -0.002
    for i in range(-5, 6):
        kc.rect_box("lab_grate", 0, i * 0.34, 0.002, 1.24, 0.11, 0.022)  # top at 0.013


def helix_wall_long():
    """4.0x0.50x1.85m DOUBLE-SIDED clinical bulkhead with ceramic panels and cyan LED strip."""
    kc.bevel_box("lab_dark", 0, 0, 0.16, 4.0, 0.52, 0.32, 0.035)  # z: 0.0 .. 0.32
    kc.rect_box("lab_slate", 0, 0, 1.00, 4.0, 0.42, 1.48)  # z: 0.26 .. 1.74

    # 3 buttress columns with glowing cyan strip and warn base tag on both faces
    for x in (-1.72, 0.0, 1.72):
        kc.bevel_box("lab_dark", x, 0, 0.90, 0.30, 0.56, 1.72, 0.03)
        for sy in (-1, 1):
            kc.rect_box("cyan_mid", x, sy * 0.292, 1.38, 0.075, 0.028, 0.36)
            kc.rect_box("warn", x, sy * 0.292, 0.44, 0.095, 0.026, 0.08)

    # Layered ceramic panels & horizontal cyan LED strip on both sides
    for bx in (-0.86, 0.86):
        for sy in (-1, 1):
            kc.box("lab_white", bx, sy * 0.220, 0.64, 1.32, 0.044, 0.54)
            kc.box("lab_panel", bx, sy * 0.220, 1.38, 1.32, 0.044, 0.50)
            kc.rect_box("lab_deep", bx, sy * 0.222, 1.02, 1.36, 0.032, 0.14)
            kc.rect_box("cyan", bx, sy * 0.242, 1.02, 1.28, 0.026, 0.064)

    # Stepped crown cornice (top at 1.85)
    kc.bevel_box("lab_dark", 0, 0, 1.76, 4.0, 0.54, 0.12, 0.025)
    kc.rect_box("lab_panel", 0, 0, 1.83, 3.92, 0.36, 0.04)


def helix_gate_full():
    """4.0x0.54x2.25m DOUBLE-SIDED biocontainment airlock door."""
    kc.rect_box("lab_deep", 0, 0, 1.09, 3.98, 0.44, 2.18)  # z: 0.0 .. 2.18
    for sx in (-1, 1):
        kc.bevel_box("lab_dark", sx * 1.78, 0, 1.10, 0.44, 0.58, 2.20, 0.035)
        kc.rect_box("lab_panel", sx * 1.54, 0, 1.06, 0.16, 0.50, 2.12)
        for sy in (-1, 1):
            for z in (0.55, 1.05, 1.55):
                kc.rect_box("cyan", sx * 1.78, sy * 0.302, z, 0.16, 0.028, 0.16)
            # Split doors with cyan viewport slits on both faces
            kc.rect_box("lab_panel", sx * 0.75, sy * 0.232, 0.58, 1.44, 0.056, 1.14)
            kc.rect_box("lab_white", sx * 0.75, sy * 0.232, 1.58, 1.44, 0.056, 0.86)
            kc.rect_box("lab_dark", sx * 0.75, sy * 0.262, 1.15, 1.40, 0.022, 0.06)
            kc.rect_box("lab_deep", sx * 0.78, sy * 0.268, 1.54, 0.78, 0.026, 0.22)
            kc.rect_box("cyan", sx * 0.78, sy * 0.284, 1.54, 0.66, 0.022, 0.13)
            kc.rect_box("lab_dark", sx * 0.10, sy * 0.266, 1.06, 0.10, 0.036, 1.98)

    # Central biometric lock on both faces
    for sy in (-1, 1):
        kc.box("lab_dark", 0, sy * 0.302, 1.12, 0.46, 0.11, 0.44)
        kc.rect_box("alarm", 0, sy * 0.365, 1.20, 0.26, 0.028, 0.08)
        kc.rect_box("cyan", 0, sy * 0.365, 1.03, 0.22, 0.028, 0.07)

    # Red alarm header cornice (top at 2.25)
    kc.rect_box("lab_dark", 0, 0, 2.13, 4.0, 0.56, 0.14)
    for sx in (-1, 1):
        kc.rect_box("alarm", sx * 0.60, 0, 2.22, 0.52, 0.26, 0.06)
        for sy in (-1, 1):
            kc.rect_box("alarm", sx * 0.95, sy * 0.292, 2.13, 0.72, 0.028, 0.07)


def helix_void():
    """4.0x4.0m recessed cryo-subdeck bay with glowing vat core, cooling pipes, and rim."""
    kc.rect_box("lab_deep", 0, 0, -0.20, 4.0, 4.0, 0.08)  # top at -0.16

    # Recessed glowing containment vat core
    kc.loft("lab_dark", [(0, 0, -0.17, 0.92, 0.92), (0, 0, -0.02, 0.82, 0.82)], 8)
    kc.tube("cyan_mid", 0, 0, -0.02, 0.68, 0.14, 12)
    kc.tube("bio_glow", 0, 0, 0.02, 0.44, 0.12, 10)
    kc.tube("ice", 0, 0, 0.07, 0.22, 0.05, 8)

    # 4 radial cooling pipes with cyan cuffs
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        kc.limb("lab_slate", (dx * 0.78, dy * 0.78, -0.08), (dx * 1.65, dy * 1.65, -0.08), 0.11, 0.11, 8)
        kc.limb("cyan", (dx * 1.15, dy * 1.15, -0.08), (dx * 1.25, dy * 1.25, -0.08), 0.14, 0.14, 6)

    # Corner sub-deck grate pads
    for sx in (-1, 1):
        for sy in (-1, 1):
            kc.rect_box("lab_slate", sx * 1.05, sy * 1.05, -0.14, 0.64, 0.64, 0.04)

    # Chamfered perimeter rim (top at 0.14) with butt-joined E/W segments & corner caps
    for sy in (-1, 1):
        kc.bevel_box("lab_slate", 0, sy * 1.80, -0.01, 4.0, 0.40, 0.30, 0.035)
        kc.rect_box("cyan", 0, sy * 1.80, 0.145, 0.90, 0.06, 0.014)
    for sx in (-1, 1):
        kc.bevel_box("lab_slate", sx * 1.80, 0, -0.01, 0.40, 3.20, 0.30, 0.035)
        kc.rect_box("cyan", sx * 1.80, 0, 0.145, 0.06, 0.90, 0.014)
        for sy in (-1, 1):
            kc.rect_box("lab_dark", sx * 1.76, sy * 1.76, 0.01, 0.44, 0.44, 0.30)  # top at 0.16, inset 0.02


def helix_vent():
    """1.2x1.2x0.08m octagonal bio-filtration grate with cyan_dark rim."""
    kc.bevel_box("lab_dark", 0, 0, 0.025, 1.20, 1.20, 0.05, 0.02)  # z: 0.0 .. 0.05
    kc.tube("lab_deep", 0, 0, 0.016, 0.49, 0.032, 8)  # pit floor top at 0.032

    # Clean hollow octagonal cyan_dark rim (z: 0.026 .. 0.080)
    _draw_oct_ring("cyan_dark", 0.44, 0.54, 0.026, 0.080, n=8)

    # Central glowing filter hub and 4 angled fan blades
    kc.tube("cyan", 0, 0, 0.056, 0.14, 0.020, 8)
    kc.tube("lab_slate", 0, 0, 0.068, 0.08, 0.014, 8)
    for i in range(4):
        ang = i * math.pi / 2 + 0.4
        cx, cy = math.cos(ang) * 0.22, math.sin(ang) * 0.22
        _rot_box("lab_grate", cx, cy, 0.052, 0.34, 0.09, 0.016, rx=0.22, rz=ang)

    # Protective grate cross-bars (offset slightly in Z to avoid crossing Z-fighting)
    kc.rect_box("lab_slate", 0, 0, 0.073, 0.90, 0.038, 0.008)  # top at 0.077
    kc.rect_box("lab_slate", 0, 0, 0.075, 0.038, 0.90, 0.008)  # top at 0.079


# ---------------------------------------------------------------------------
# Osario (kit = "map_osario")
# ---------------------------------------------------------------------------

def osario_cell_a():
    """4.0x4.0m cracked stone crypt flagstones with earth mortar, moss, and bone fragments."""
    kc.rect_box("earth", 0, 0, -0.09, 4.0, 4.0, 0.14)  # top at -0.02
    kc.rect_box("stone_crack", 0.15, -0.58, -0.018, 1.80, 0.14, 0.02)
    kc.rect_box("stone_crack", -0.64, 0.66, -0.018, 1.50, 0.14, 0.02)

    # 8 non-overlapping beveled flagstones with subtle height variation
    slabs = [
        ("stone",       -1.26, -1.24, 1.32, 1.36, 0.004),
        ("stone_light",  0.12, -1.30, 1.24, 1.24, 0.010),
        ("stone_dark",   1.36, -1.16, 1.12, 1.52, -0.002),
        ("stone_light", -1.30,  0.10, 1.24, 1.16, 0.008),
        ("stone",        0.06, -0.02, 1.32, 1.14, 0.000),
        ("stone",        1.38,  0.22, 1.08, 1.06, 0.006),
        ("stone_dark",  -0.98,  1.34, 1.86, 1.16, -0.004),
        ("stone_light",  0.96,  1.36, 1.84, 1.10, 0.005),
    ]
    for col, x, y, w, d, top_z in slabs:
        kc.bevel_box(col, x, y, top_z - 0.05, w, d, 0.10, 0.035)

    # Moss tufts tucked in mortar joints
    for x, y, rx, ry in (
        (-0.56, -0.58, 0.14, 0.09),
        (0.78, -0.35, 0.10, 0.14),
        (-0.02, 0.72, 0.16, 0.10),
        (0.82, 0.76, 0.11, 0.10),
    ):
        kc.diamond("crypt_moss", x, y, 0.014, rx, ry, 0.034)

    # Scattered small bone fragments
    kc.limb("crypt_bone", (-0.90, -0.46, 0.018), (-0.64, -0.38, 0.018), 0.024, 0.018, 5)
    kc.limb("crypt_bone", (0.74, 0.12, 0.018), (0.86, 0.34, 0.018), 0.022, 0.016, 5)
    kc.limb("crypt_bone", (-0.28, 1.54, 0.020), (-0.06, 1.62, 0.020), 0.020, 0.016, 5)


def osario_cell_b():
    """4.0x4.0m sanctuary rune floor with octagonal gold ritual ring and 2 candle clusters."""
    kc.rect_box("earth", 0, 0, -0.09, 4.0, 4.0, 0.14)  # top at -0.02
    for sx in (-1, 1):
        for sy in (-1, 1):
            col = "stone" if sx * sy > 0 else "stone_dark"
            kc.bevel_box(col, sx * 1.0, sy * 1.0, -0.05, 1.90, 1.90, 0.10, 0.035)  # top at 0.0

    # Carved octagonal ritual ring & gold rune inlay
    _draw_oct_ring("stone_light", 1.08, 1.34, -0.01, 0.022, n=8)
    _draw_oct_ring("gold", 0.92, 1.04, -0.005, 0.028, n=8)
    kc.tube("stone_dark", 0, 0, 0.002, 0.88, 0.032, 8)  # top at 0.018
    kc.rect_box("gold", 0, 0, 0.022, 1.64, 0.06, 0.012)  # top at 0.028
    kc.rect_box("gold", 0, 0, 0.024, 0.06, 1.64, 0.012)  # top at 0.030
    kc.diamond("gold", 0, 0, 0.032, 0.22, 0.22, 0.018)

    # 2 tiny clustered candle groups with glowing flame tips
    for gx, gy in ((-1.18, -1.16), (1.20, 1.14)):
        kc.tube("candle", gx, gy, 0.004, 0.12, 0.016, 6)
        for dx, dy, r, h in ((-0.04, -0.03, 0.038, 0.22), (0.05, -0.01, 0.034, 0.16), (0.0, 0.05, 0.032, 0.14)):
            kc.tube("candle", gx + dx, gy + dy, h / 2, r, h, 6)
            kc.diamond("flame", gx + dx, gy + dy, h + 0.048, 0.028, 0.028, 0.054)

    # Subtle moss tufts on outer flagstones
    for x, y in ((-1.62, 1.56), (1.58, -1.52), (-1.52, -0.35), (1.48, 0.38)):
        kc.diamond("crypt_moss", x, y, 0.012, 0.11, 0.09, 0.028)


def osario_wall_long():
    """4.0x0.52x1.85m DOUBLE-SIDED Gothic stone crypt wall with skull/candle niches."""
    kc.bevel_box("stone_dark", 0, 0, 0.16, 4.0, 0.54, 0.32, 0.035)  # z: 0.0 .. 0.32
    kc.rect_box("stone", 0, 0, 1.00, 4.0, 0.44, 1.44)  # z: 0.28 .. 1.72

    # 3 buttress pilasters
    for x in (-1.72, 0.0, 1.72):
        kc.bevel_box("stone_dark", x, 0, 0.48, 0.34, 0.60, 0.68, 0.03)
        kc.box("stone_light", x, 0, 1.24, 0.28, 0.54, 0.90)

    # Double-sided stepped blockwork, recessed stone_crack niches, skull & candle sconce
    for bx in (-0.86, 0.86):
        for sy in (-1, 1):
            kc.rect_box("stone_light", bx - 0.36, sy * 0.226, 0.52, 0.60, 0.028, 0.20)
            kc.rect_box("stone_dark", bx + 0.36, sy * 0.226, 1.50, 0.58, 0.028, 0.20)
            kc.rect_box("stone_crack", bx, sy * 0.230, 1.04, 0.58, 0.048, 0.56)
            kc.rect_box("stone_light", bx, sy * 0.252, 0.74, 0.66, 0.08, 0.07)
            if bx < 0:
                # Tiny crypt skull seated on niche sill
                kc.tube("crypt_bone", bx, sy * 0.258, 0.85, 0.075, 0.13, 6)
            else:
                # Iron sconce bracket & lit candle inside niche
                kc.rect_box("iron_dark", bx, sy * 0.258, 0.82, 0.12, 0.06, 0.06)
                kc.tube("candle", bx, sy * 0.264, 0.92, 0.032, 0.14, 6)
                kc.diamond("flame", bx, sy * 0.264, 1.045, 0.032, 0.032, 0.064)

    # Worn stone cornice (top at 1.85)
    kc.bevel_box("stone_light", 0, 0, 1.75, 4.0, 0.56, 0.14, 0.03)
    kc.rect_box("stone_dark", 0, 0, 1.83, 3.84, 0.40, 0.04)

    for x, sy in ((-1.15, -1), (1.18, -1), (-0.42, 1), (0.98, 1)):
        kc.diamond("crypt_moss", x, sy * 0.28, 0.04, 0.12, 0.07, 0.04)


def osario_gate_full():
    """4.0x0.54x2.25m DOUBLE-SIDED stone crypt archway with iron_dark portcullis & braziers."""
    # Stepped side stone pillars & top flame braziers
    for sx in (-1, 1):
        kc.bevel_box("stone_dark", sx * 1.66, 0, 0.24, 0.68, 0.60, 0.48, 0.035)
        kc.bevel_box("stone", sx * 1.66, 0, 1.15, 0.56, 0.52, 1.42, 0.035)
        kc.rect_box("stone_light", sx * 1.66, 0, 1.88, 0.64, 0.60, 0.12)  # top at 1.94
        kc.cone("iron_dark", sx * 1.66, 0, 1.99, 0.16, 0.24, 0.10, 6)  # z: 1.94 .. 2.04
        kc.tube("ember", sx * 1.66, 0, 2.05, 0.18, 0.04, 6)
        kc.diamond("flame", sx * 1.66, 0, 2.14, 0.10, 0.10, 0.11)  # peaks at 2.25
        for sy in (-1, 1):
            kc.rect_box("gold", sx * 1.66, sy * 0.27, 1.48, 0.14, 0.03, 0.14)

    # Overhead stone arch lintel, molding, corbels, and keystone
    kc.rect_box("stone_light", 0, 0, 1.98, 2.86, 0.50, 0.24)  # z: 1.86 .. 2.10
    kc.rect_box("stone", 0, 0, 1.86, 2.76, 0.56, 0.08)
    kc.bevel_box("stone", 0, 0, 2.04, 0.52, 0.58, 0.36, 0.03)  # peaks at 2.22
    for sx in (-1, 1):
        kc.rect_box("stone_dark", sx * 1.20, 0, 1.72, 0.42, 0.48, 0.30)
        kc.rect_box("stone_dark", sx * 0.78, 0, 2.13, 1.05, 0.44, 0.12)

    # Wrought-iron portcullis bars (double-sided)
    for x in (-1.14, -0.76, -0.38, 0.0, 0.38, 0.76, 1.14):
        kc.rect_box("iron_dark", x, 0, 0.94, 0.065, 0.075, 1.88)
    for z in (0.42, 1.00, 1.54):
        kc.rect_box("iron_dark", 0, 0, z, 2.80, 0.095, 0.07)

    # Glowing crimson/gold ward seal protruding on both faces
    kc.diamond("gold", 0, 0, 1.00, 0.34, 0.14, 0.34)
    kc.diamond("crimson", 0, 0, 1.00, 0.22, 0.18, 0.22)


def osario_void():
    """4.0x4.0m sunken catacomb abyss with broken fluted column ruin and mossy parapet."""
    kc.rect_box("earth", 0, 0, -0.20, 4.0, 4.0, 0.08)  # top at -0.16
    kc.rect_box("stone_crack", 0.45, -0.50, -0.15, 1.40, 1.20, 0.04)

    # Broken fluted stone column ruin: upright stump + fallen tilted drum
    kc.bevel_box("stone_dark", -0.15, 0.10, -0.07, 1.12, 1.12, 0.18, 0.03)
    kc.tube("stone_light", -0.15, 0.10, 0.20, 0.34, 0.36, 10)
    kc.limb("stone", (0.28, -0.18, 0.11), (1.02, -0.58, 0.19), 0.26, 0.24, 10)
    kc.box("stone_light", -0.78, -0.62, -0.06, 0.42, 0.34, 0.20)
    kc.limb("crypt_bone", (-0.98, 0.85, -0.13), (-0.70, 0.96, -0.13), 0.03, 0.022, 5)
    kc.limb("crypt_bone", (0.18, 0.98, -0.13), (0.42, 0.86, -0.13), 0.028, 0.022, 5)

    # Mossy stone parapet border (top at 0.14) with corner caps
    for sy in (-1, 1):
        kc.bevel_box("stone", 0, sy * 1.80, -0.01, 4.0, 0.40, 0.30, 0.04)
    for sx in (-1, 1):
        kc.bevel_box("stone", sx * 1.80, 0, -0.01, 0.40, 3.20, 0.30, 0.04)
        for sy in (-1, 1):
            kc.rect_box("stone_dark", sx * 1.76, sy * 1.76, 0.01, 0.44, 0.44, 0.30)  # top at 0.16, inset 0.02

    for x, y in ((-1.15, -1.78), (0.72, -1.76), (1.76, -0.45), (0.95, 1.78), (-1.78, 0.68), (-0.42, 1.75)):
        kc.diamond("crypt_moss", x, y, 0.146, 0.18, 0.13, 0.04)


def osario_sarcophagus():
    """Carved stone sarcophagus (~1.5x1.8x1.18m) with beveled lid, cross relief, and moss."""
    kc.bevel_box("stone_dark", 0, 0, 0.09, 1.50, 1.80, 0.18, 0.03)  # z: 0.0 .. 0.18
    kc.bevel_box("stone", 0, 0, 0.25, 1.30, 1.60, 0.16, 0.03)  # z: 0.17 .. 0.33
    kc.bevel_box("stone", 0, 0, 0.62, 1.08, 1.38, 0.60, 0.04)  # z: 0.32 .. 0.92

    for sx in (-1, 1):
        kc.rect_box("stone_dark", sx * 0.545, 0, 0.62, 0.03, 0.92, 0.38)
        for sy in (-1, 1):
            kc.rect_box("stone_light", sx * 0.53, sy * 0.68, 0.62, 0.12, 0.12, 0.58)
    for sy in (-1, 1):
        kc.rect_box("stone_dark", 0, sy * 0.695, 0.62, 0.68, 0.03, 0.38)

    # Heavy beveled lid & carved cross relief (peaks ~1.18-1.20m)
    kc.bevel_box("stone_light", 0, 0, 0.99, 1.20, 1.50, 0.16, 0.035)
    kc.loft("stone_light", [(0, 0, 1.06, 0.54, 0.69), (0, 0, 1.15, 0.40, 0.56)], square=True)
    kc.rect_box("gold", 0, 0, 1.162, 0.14, 0.92, 0.032)
    kc.rect_box("crypt_bone", 0, -0.18, 1.168, 0.54, 0.13, 0.028)
    kc.diamond("gold", 0, -0.18, 1.185, 0.08, 0.08, 0.020)

    for sx in (-1, 1):
        for sy in (-1, 1):
            kc.diamond("crypt_moss", sx * 0.68, sy * 0.80, 0.04, 0.13, 0.11, 0.04)


def osario_statue():
    """Weathered stone angel/sentinel monument (~1.4x1.4x2.05m) with wings and gold halo."""
    kc.bevel_box("stone_dark", 0, 0, 0.12, 1.38, 1.38, 0.24, 0.04)  # z: 0.0 .. 0.24
    kc.bevel_box("stone", 0, 0, 0.44, 0.98, 0.98, 0.42, 0.035)  # z: 0.23 .. 0.65
    kc.bevel_box("stone_light", 0, 0, 0.72, 1.12, 1.12, 0.16, 0.03)  # z: 0.64 .. 0.80
    kc.rect_box("gold", 0, -0.50, 0.44, 0.24, 0.04, 0.22)

    # Draped robed sentinel figure facing -Y
    kc.loft("stone", [
        (0, 0, 0.79, 0.34, 0.30),
        (0, 0, 1.08, 0.28, 0.24),
        (0, 0, 1.44, 0.24, 0.18),
        (0, 0, 1.58, 0.28, 0.20),
    ], 8)
    kc.loft("stone_light", [(0, -0.02, 1.46, 0.34, 0.24), (0, 0.02, 1.62, 0.24, 0.20)], 8)
    kc.loft("stone", [
        (0, -0.02, 1.61, 0.13, 0.13),
        (0, -0.04, 1.76, 0.16, 0.17),
        (0, 0.0, 1.90, 0.11, 0.12),
    ], 8)

    # Sentinel sword held down front
    kc.rect_box("iron_dark", 0, -0.25, 1.16, 0.06, 0.05, 0.64)
    kc.rect_box("gold", 0, -0.26, 1.40, 0.26, 0.06, 0.05)

    # Folded flared stone wings angled upward and backward (+Y)
    for sx in (-1, 1):
        _rot_box("stone_light", sx * 0.42, 0.16, 1.56, 0.48, 0.10, 0.56, rx=-0.16, ry=sx * 0.32, rz=sx * 0.35)
        _rot_box("stone", sx * 0.36, 0.20, 1.18, 0.34, 0.09, 0.52, rx=-0.10, ry=sx * 0.16, rz=sx * 0.28)
        _rot_box("stone_light", sx * 0.56, 0.20, 1.84, 0.28, 0.08, 0.34, rx=-0.20, ry=sx * 0.40, rz=sx * 0.38)

    # Faint octagonal gold halo behind head (peaks ~2.04m)
    halo_r = 0.22
    halo_y = 0.12
    halo_z = 1.80
    for i in range(8):
        a0 = i * kc.TAU / 8
        a1 = (i + 1) * kc.TAU / 8
        p0 = (math.cos(a0) * halo_r, halo_y, halo_z + math.sin(a0) * halo_r)
        p1 = (math.cos(a1) * halo_r, halo_y, halo_z + math.sin(a1) * halo_r)
        kc.limb("gold", p0, p1, 0.022, 0.022, 5)

    for sx in (-1, 1):
        for sy in (-1, 1):
            kc.diamond("crypt_moss", sx * 0.58, sy * 0.58, 0.04, 0.12, 0.12, 0.04)


def osario_ossuary():
    """Stone skull reliquary altar (~1.5x1.5x1.35m) with skull alcoves and top candles."""
    kc.bevel_box("stone_dark", 0, 0, 0.12, 1.50, 1.50, 0.24, 0.04)  # z: 0.0 .. 0.24
    kc.rect_box("stone_crack", 0, 0, 0.62, 1.06, 1.06, 0.76)  # z: 0.24 .. 1.00
    for sx in (-1, 1):
        for sy in (-1, 1):
            kc.bevel_box("stone", sx * 0.54, sy * 0.54, 0.62, 0.30, 0.30, 0.78, 0.03)
    kc.bevel_box("stone_light", 0, 0, 1.06, 1.44, 1.44, 0.16, 0.035)  # z: 0.98 .. 1.14

    # 20 stacked small crypt_bone skulls packed into all 4 recessed alcoves (5 per face)
    skull_offsets = [(-0.24, 0.42), (0.0, 0.42), (0.24, 0.42), (-0.13, 0.64), (0.13, 0.64)]
    for u, z in skull_offsets:
        for sy in (-1, 1):
            kc.rect_box("crypt_bone", u, sy * 0.555, z, 0.16, 0.15, 0.15)
        for sx in (-1, 1):
            kc.rect_box("crypt_bone", sx * 0.555, u, z, 0.15, 0.16, 0.15)

    # Tabletop gold inlay, small bone reliquary spire, and 4 glowing corner candles
    kc.rect_box("gold", 0, 0, 1.145, 0.56, 0.56, 0.018)
    kc.tube("stone_dark", 0, 0, 1.175, 0.14, 0.05, 6)
    kc.diamond("crypt_bone", 0, 0, 1.27, 0.10, 0.10, 0.11)  # peaks at 1.38
    candle_heights = {(-1, -1): 0.14, (1, -1): 0.17, (-1, 1): 0.16, (1, 1): 0.12}
    for (sx, sy), h in candle_heights.items():
        cx, cy = sx * 0.46, sy * 0.46
        kc.tube("candle", cx, cy, 1.14 + h / 2, 0.038, h, 6)
        kc.diamond("flame", cx, cy, 1.14 + h + 0.045, 0.030, 0.030, 0.052)


def osario_vent():
    """1.2x1.2x0.10m cracked stone tomb grate with iron_dark bars over dark pit."""
    kc.rect_box("stone_crack", 0, 0, 0.015, 1.06, 1.06, 0.03)  # pit bottom top at 0.03
    kc.bevel_box("stone", 0, -0.51, 0.048, 1.20, 0.18, 0.096, 0.02)
    kc.bevel_box("stone_light", 0, 0.51, 0.050, 1.20, 0.18, 0.100, 0.02)
    kc.bevel_box("stone_dark", -0.51, 0, 0.045, 0.18, 0.84, 0.090, 0.02)
    kc.bevel_box("stone", 0.51, 0, 0.048, 0.18, 0.84, 0.096, 0.02)

    for x in (-0.30, -0.15, 0.0, 0.15, 0.30):
        kc.rect_box("iron_dark", x, 0, 0.058, 0.048, 0.90, 0.046)
    for y in (-0.22, 0.22):
        kc.rect_box("iron_dark", 0, y, 0.046, 0.90, 0.044, 0.032)

    kc.diamond("crypt_moss", -0.48, 0.48, 0.102, 0.11, 0.09, 0.028)
    kc.diamond("crypt_moss", 0.46, -0.49, 0.100, 0.10, 0.08, 0.026)


# ---------------------------------------------------------------------------
# Public export entry point
# ---------------------------------------------------------------------------

MAP_SPECS = [
    ("map_bunker", [
        ("bunker_cell_a", bunker_cell_a),
        ("bunker_cell_b", bunker_cell_b),
        ("bunker_wall_long", bunker_wall_long),
        ("bunker_gate_full", bunker_gate_full),
        ("bunker_void", bunker_void),
        ("bunker_vehicle", bunker_vehicle),
        ("bunker_cover", bunker_cover),
        ("bunker_vent", bunker_vent),
    ]),
    ("map_helix", [
        ("helix_cell_a", helix_cell_a),
        ("helix_cell_b", helix_cell_b),
        ("helix_wall_long", helix_wall_long),
        ("helix_gate_full", helix_gate_full),
        ("helix_void", helix_void),
        ("helix_vent", helix_vent),
    ]),
    ("map_osario", [
        ("osario_cell_a", osario_cell_a),
        ("osario_cell_b", osario_cell_b),
        ("osario_wall_long", osario_wall_long),
        ("osario_gate_full", osario_gate_full),
        ("osario_void", osario_void),
        ("osario_sarcophagus", osario_sarcophagus),
        ("osario_statue", osario_statue),
        ("osario_ossuary", osario_ossuary),
        ("osario_vent", osario_vent),
    ]),
]


def build_all():
    manifest = []
    for kit, builders in MAP_SPECS:
        for name, fn in builders:
            kc.clear_parts()
            kc.part(name)
            fn()
            manifest.append(kc.export(name, kit))
    return manifest
