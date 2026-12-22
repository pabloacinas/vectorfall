"""Procedural 3D enemy, boss, and elite chevron beacon kit for VECTORFALL.

Coordinate convention (Blender): Z is UP, +X is forward (facing/attacking),
Y is left/right (-Y is right, +Y is left). Ground sits at z = 0.0.
All actors use articulated rigid joints exported by kit_common.export().
"""
import math

import kit_common as kc

KIT = "enemies"
TAU = math.tau


# ---------------------------------------------------------------------------
# Local low-poly geometry helpers (zero extra dependencies)
# ---------------------------------------------------------------------------

def _euler_basis(rx, ry, rz):
    """Right-handed orthonormal basis (u, v, w) for XYZ Euler angles (radians)."""
    cx, sx = math.cos(rx), math.sin(rx)
    cy, sy = math.cos(ry), math.sin(ry)
    cz, sz = math.cos(rz), math.sin(rz)
    u = (cy * cz, cy * sz, -sy)
    v = (sx * sy * cz - cx * sz, sx * sy * sz + cx * cz, sx * cy)
    w = (cx * sy * cz + sx * sz, cx * sy * sz - sx * cz, cx * cy)
    return u, v, w


def _rbox(c, x, y, z, w, d, h, rx=0.0, ry=0.0, rz=0.0):
    """Rotated rectangular box (8 verts, 6 quads / 12 tris) for trim, plates, teeth & blades."""
    hw, hd, hh = w * 0.5, d * 0.5, h * 0.5
    u, v, n = _euler_basis(rx, ry, rz)
    base = len(kc.verts)
    for su, sv, sn in [
        (-hw, -hd, -hh), (hw, -hd, -hh), (hw, hd, -hh), (-hw, hd, -hh),
        (-hw, -hd, hh), (hw, -hd, hh), (hw, hd, hh), (-hw, hd, hh),
    ]:
        kc.verts.append((
            x + su * u[0] + sv * v[0] + sn * n[0],
            y + su * u[1] + sv * v[1] + sn * n[1],
            z + su * u[2] + sv * v[2] + sn * n[2],
        ))
    kc.faces.extend([
        (base + 3, base + 2, base + 1, base + 0),
        (base + 4, base + 5, base + 6, base + 7),
        (base + 0, base + 1, base + 5, base + 4),
        (base + 1, base + 2, base + 6, base + 5),
        (base + 2, base + 3, base + 7, base + 6),
        (base + 3, base + 0, base + 4, base + 7),
    ])
    kc.colors.extend([c] * 6)


def _hloft(c, stations, sides=8):
    """Horizontal elliptical loft along +X. Stations: (x, y, z, ry, rz) with ascending x."""
    base = len(kc.verts)
    outline = [(math.cos(i * TAU / sides), math.sin(i * TAU / sides)) for i in range(sides)]
    for x, y, z, ry, rz in stations:
        kc.verts.extend((x, y + u * ry, z + v * rz) for u, v in outline)
    kc.faces.append(tuple(reversed(range(base, base + sides))))
    for j in range(len(stations) - 1):
        for i in range(sides):
            a = base + j * sides + i
            b = base + j * sides + (i + 1) % sides
            kc.faces.append((a, b, b + sides, a + sides))
    kc.faces.append(tuple(range(len(kc.verts) - sides, len(kc.verts))))
    kc.colors.extend([c] * (2 + sides * (len(stations) - 1)))


def _octa(c, x, y, z, rx, ry, rz):
    """Alias for kc.diamond for readability (8 tris)."""
    kc.diamond(c, x, y, z, rx, ry, rz)


def _eyes(x, y_off, z, socket_c, glow_c, sx=0.05, sy=0.085, sz=0.068,
          gx=0.032, gy=0.062, gz=0.038, tilt=0.0, core_c=None):
    """Recessed dark eye sockets with forward glowing eyes (+X)."""
    for s in (-1, 1):
        _rbox(socket_c, x, s * y_off, z, sx, sy, sz, rx=s * tilt)
        _rbox(glow_c, x + sx * 0.45, s * y_off, z, gx, gy, gz, rx=s * tilt)
        if core_c is not None:
            _rbox(core_c, x + sx * 0.72, s * y_off, z, gx * 0.55, gy * 0.48, gz * 0.48, rx=s * tilt)


def _biped_leg(side, pants, boot, sole, y, hip_z=0.86, knee_x=0.075, knee_z=0.47,
               ankle_x=-0.02, thigh_r=0.132, knee_r=0.106, ankle_r=0.08,
               boot_w=0.33, boot_d=0.20, sole_h=0.07, boot_h=0.13, sides=7,
               pad_c=None, trim_c=None, boot_x=0.04, strap_c=None):
    """Articulated biped leg grounded exactly at z = 0.0."""
    kc.part("Leg" + side, (0.0, y, hip_z))
    kc.limb(pants, (0.0, y, hip_z + 0.01), (knee_x, y, knee_z), thigh_r, knee_r, sides)
    kc.limb(pants, (knee_x, y, knee_z), (ankle_x, y, sole_h + boot_h * 0.6), knee_r * 0.96, ankle_r, sides)
    _rbox(boot, boot_x, y, sole_h + boot_h * 0.5, boot_w, boot_d, boot_h)
    _rbox(sole, boot_x + 0.005, y, sole_h * 0.5, boot_w + 0.025, boot_d + 0.016, sole_h)
    if pad_c is not None:
        _rbox(pad_c, knee_x + knee_r * 0.72, y, knee_z + 0.01, 0.085, knee_r * 1.45, 0.16, ry=0.14)
    if trim_c is not None:
        _rbox(trim_c, boot_x + boot_w * 0.44, y, sole_h + boot_h * 0.55, 0.06, boot_d + 0.018, boot_h * 0.55)
    if strap_c is not None:
        _rbox(strap_c, ankle_x + 0.01, y, sole_h + boot_h + 0.05, ankle_r * 2.15, ankle_r * 2.25, 0.055)


def _claws(c, origin, s, count=3, spread=0.052, length=0.17, drop=-0.065, r=0.036, t=0.012):
    ox, oy, oz = origin
    mid = (count - 1) * 0.5
    for i in range(count):
        off = (i - mid) * spread
        kc.limb(c, (ox, oy + off * 0.65, oz), (ox + length, oy + off + s * 0.01, oz + drop), r, t, 5)


def _belt(c, x, y, z, r, h, buckle_c=None, sides=8):
    kc.tube(c, x, y, z, r, h, sides)
    if buckle_c is not None:
        _rbox(buckle_c, x + r * 0.94, y, z, 0.055, 0.11, h * 0.9)


def _pustule(c_outer, c_tip, x, y, z, r, rx=0.0, ry=0.0, rz=0.0):
    _octa(c_outer, x, y, z, r, r * 0.92, r * 0.88)
    _rbox(c_tip, x + (0.015 if x >= 0 else -0.015), y, z + r * 0.42, r * 0.65, r * 0.65, r * 0.5, rx, ry, rz)


# ---------------------------------------------------------------------------
# 1. enemy_crypt_zombie — Osario crypt infected (~2.0m)
# ---------------------------------------------------------------------------

def build_crypt_zombie():
    kc.clear_parts()
    lean = 0.19

    kc.part("Torso", (0.0, 0.0, 0.86))
    # Tattered lower crypt skirt over pelvis
    kc.loft("crypt_robe", [
        (-0.02, 0.0, 0.58, 0.23, 0.29),
        (0.0, 0.0, 0.82, 0.19, 0.24),
        (0.02, 0.0, 1.00, 0.18, 0.22),
        (lean, 0.0, 1.38, 0.22, 0.31),
        (lean + 0.02, 0.0, 1.54, 0.18, 0.25),
    ], 8)
    # Tattered cloak back panel & hem shards
    _rbox("stone_dark", lean - 0.19, 0.0, 1.15, 0.09, 0.44, 0.68, ry=-0.18)
    for y_off, z_drop, ang in [(-0.18, 0.56, 0.16), (0.0, 0.50, 0.22), (0.18, 0.55, 0.16)]:
        _rbox("crypt_robe", -0.22, y_off, z_drop, 0.06, 0.16, 0.34, ry=-ang)
    # Broad draped mantle shoulders (overhead silhouette)
    _rbox("stone_dark", lean - 0.02, 0.0, 1.44, 0.40, 0.68, 0.18, ry=0.14)
    # Exposed hollow ribcage opening + crypt_bone ribs
    _rbox("stone_crack", lean + 0.17, 0.0, 1.24, 0.08, 0.27, 0.29)
    _rbox("crypt_bone", lean + 0.20, 0.0, 1.24, 0.045, 0.055, 0.31)
    for i in range(4):
        w_rib = 0.26 - i * 0.02
        _rbox("crypt_bone", lean + 0.198, 0.0, 1.13 + i * 0.072, 0.052, w_rib, 0.032)
    # Exposed dorsal spine studs
    for i in range(3):
        _rbox("crypt_bone", lean - 0.23, 0.0, 1.15 + i * 0.11, 0.055, 0.075, 0.055)
    # Chain belt & rusted clasp
    _belt("iron_dark", 0.0, 0.0, 0.89, 0.215, 0.09, buckle_c="brass", sides=8)
    kc.limb("crypt_bone", (lean + 0.02, 0.0, 1.46), (lean + 0.08, 0.0, 1.66), 0.105, 0.098, 6)

    # Head with skull face, glowing flame/amber eyes, and tall pointed hood
    hx = lean + 0.14
    kc.part("Head", (hx, 0.0, 1.54))
    kc.loft("crypt_bone", [
        (hx + 0.04, 0.0, 1.53, 0.105, 0.09),
        (hx + 0.01, 0.0, 1.66, 0.155, 0.145),
        (hx, 0.0, 1.81, 0.15, 0.145),
        (hx - 0.02, 0.0, 1.88, 0.115, 0.115),
    ], 8)
    # Skull jaw & nose cavity
    _rbox("stone_crack", hx + 0.145, 0.0, 1.60, 0.05, 0.145, 0.068)
    for ty in (-0.048, 0.0, 0.048):
        _rbox("crypt_bone", hx + 0.162, ty, 1.622, 0.026, 0.026, 0.032)
    _octa("stone_crack", hx + 0.155, 0.0, 1.675, 0.028, 0.028, 0.034)
    _eyes(hx + 0.142, 0.068, 1.735, "black", "flame", sx=0.05, sy=0.08, sz=0.068, core_c="amber")
    # Draped crypt hood wrapping top/sides/back, pointed peak reaching ~2.01m
    _rbox("crypt_robe", hx - 0.05, 0.0, 1.76, 0.34, 0.38, 0.34, ry=-0.16)
    _rbox("crypt_robe", hx + 0.06, 0.0, 1.91, 0.28, 0.37, 0.09, ry=0.14)
    for s in (-1, 1):
        _rbox("crypt_robe", hx + 0.02, s * 0.185, 1.72, 0.28, 0.075, 0.30, rx=s * 0.08)
    kc.limb("crypt_robe", (hx - 0.08, 0.0, 1.84), (hx - 0.34, 0.0, 1.99), 0.16, 0.04, 6)
    _rbox("stone_dark", hx + 0.16, 0.0, 1.90, 0.045, 0.35, 0.05)

    for sign, side in [(-1, "R"), (1, "L")]:
        _biped_leg(side, "stone_dark", "iron_dark", "black", sign * 0.138,
                   thigh_r=0.105, knee_r=0.082, ankle_r=0.065, sides=6,
                   pad_c="crypt_robe", boot_w=0.31, boot_d=0.18)
        y = sign * 0.305
        sh = (lean, y, 1.41)
        kc.part("Arm" + side, sh)
        elbow = (0.48, y * 1.15, 1.24 + sign * 0.07)
        wrist = (0.78, y * 0.96, 1.32 + sign * 0.09)
        kc.limb("crypt_robe", sh, elbow, 0.138, 0.115, 6)
        # Hanging tattered robe sleeve drape
        _rbox("stone_dark", 0.34, y * 1.08, 1.19 + sign * 0.05, 0.22, 0.10, 0.19, ry=0.35)
        kc.limb("crypt_bone", elbow, wrist, 0.068, 0.050, 6)
        _rbox("crypt_bone", *wrist, 0.13, 0.115, 0.11)
        _claws("crypt_bone", (wrist[0] + 0.04, wrist[1], wrist[2]), sign, count=3,
               spread=0.045, length=0.18, drop=-0.06, r=0.028, t=0.01)

    return kc.export("enemy_crypt_zombie", KIT, anim_style="zombie")


# ---------------------------------------------------------------------------
# 2. enemy_wanderer — Contaminado hazmat zombie (~2.0m)
# ---------------------------------------------------------------------------

def build_wanderer():
    kc.clear_parts()
    lean = 0.16

    kc.part("Torso", (0.0, 0.0, 0.86))
    # Bloated yellow hazmat torso
    kc.loft("hazmat", [
        (0.0, 0.0, 0.76, 0.21, 0.24),
        (0.05, 0.0, 1.04, 0.26, 0.28),
        (lean + 0.02, 0.0, 1.34, 0.24, 0.33),
        (lean, 0.0, 1.54, 0.18, 0.26),
    ], 8)
    # Dark utility harness & torn chest rip
    _belt("coal", 0.02, 0.0, 0.90, 0.25, 0.095, buckle_c="brass", sides=8)
    for s in (-1, 1):
        _rbox("coal", lean + 0.02, s * 0.16, 1.24, 0.44, 0.065, 0.46, ry=0.20)
    _rbox("toxic_dark", lean + 0.21, -0.05, 1.12, 0.08, 0.22, 0.24)
    # Back air pack tank with toxic strip
    kc.tube("iron_dark", lean - 0.27, 0.0, 1.26, 0.125, 0.48, 8)
    kc.tube("steel", lean - 0.27, 0.0, 1.51, 0.132, 0.05, 8)
    kc.tube("brass", lean - 0.27, 0.0, 1.55, 0.055, 0.06, 6)
    _rbox("toxic", lean - 0.39, 0.0, 1.27, 0.032, 0.075, 0.32)
    # Glowing toxic pustules across belly, chest, shoulders, back
    _pustule("toxic", "plasma_green", lean + 0.24, -0.06, 1.08, 0.095)
    _pustule("toxic", "plasma_green", lean + 0.23, 0.11, 1.18, 0.075)
    _pustule("toxic", "bio_glow", lean + 0.17, -0.18, 1.44, 0.085)
    _pustule("toxic", "plasma_green", lean - 0.18, 0.19, 1.40, 0.095)
    _pustule("toxic", "bio_glow", lean - 0.22, -0.18, 1.46, 0.08)
    _pustule("toxic", "plasma_green", lean + 0.02, 0.0, 1.53, 0.065)
    # Neck seal ring & collar
    kc.tube("iron_dark", lean + 0.02, 0.0, 1.54, 0.155, 0.08, 8)

    hx = lean + 0.13
    kc.part("Head", (hx, 0.0, 1.55))
    # Hazmat hood shell (reads clearly yellow from overhead)
    kc.loft("hazmat", [
        (hx + 0.01, 0.0, 1.55, 0.155, 0.16),
        (hx, 0.0, 1.72, 0.195, 0.195),
        (hx, 0.0, 1.88, 0.18, 0.18),
        (hx - 0.02, 0.0, 1.98, 0.11, 0.11),
    ], 8)
    # Mutated tear patch on hood side
    _octa("mutated", hx - 0.04, 0.18, 1.83, 0.065, 0.045, 0.075)
    _octa("toxic", hx - 0.08, 0.14, 1.92, 0.055, 0.05, 0.055)
    # Dark gas mask face + glowing cracked eyepieces
    _rbox("coal", hx + 0.125, 0.0, 1.69, 0.15, 0.29, 0.24)
    _rbox("iron_dark", hx + 0.19, 0.0, 1.755, 0.045, 0.26, 0.095)
    _eyes(hx + 0.195, 0.074, 1.755, "black", "toxic", sx=0.042, sy=0.092, sz=0.078,
          gx=0.028, gy=0.068, gz=0.052, core_c="plasma_green")
    # Cracked diagonal seam on right eye lens
    _rbox("black", hx + 0.222, -0.074, 1.755, 0.018, 0.06, 0.014, rx=0.65)
    # Snout respirator + twin glowing toxic canisters
    kc.limb("iron_dark", (hx + 0.16, 0.0, 1.64), (hx + 0.26, 0.0, 1.61), 0.065, 0.052, 6)
    for s in (-1, 1):
        kc.limb("toxic", (hx + 0.16, s * 0.11, 1.64), (hx + 0.25, s * 0.22, 1.60), 0.068, 0.068, 8)
        kc.limb("brass", (hx + 0.23, s * 0.20, 1.61), (hx + 0.265, s * 0.235, 1.595), 0.074, 0.070, 8)
        kc.limb("coal", (hx + 0.26, s * 0.23, 1.597), (hx + 0.275, s * 0.245, 1.59), 0.042, 0.04, 6)

    for sign, side in [(-1, "R"), (1, "L")]:
        _biped_leg(side, "hazmat", "coal", "black", sign * 0.155,
                   thigh_r=0.145, knee_r=0.115, ankle_r=0.09, sides=7,
                   pad_c="iron_dark", trim_c="hazmat", boot_w=0.35, boot_d=0.22)
        if sign > 0:
            _octa("toxic", 0.16, sign * 0.18, 0.62, 0.06, 0.055, 0.06)
        y = sign * 0.34
        sh = (lean, y, 1.40)
        kc.part("Arm" + side, sh)
        elbow = (0.46, y * 1.15, 1.24 + sign * 0.08)
        wrist = (0.78, y * 0.96, 1.32 + sign * 0.10)
        kc.limb("hazmat", sh, elbow, 0.145, 0.105, 7)
        kc.limb("hazmat" if sign < 0 else "mutated", elbow, wrist, 0.102, 0.075, 7)
        _rbox("coal", *wrist, 0.155, 0.14, 0.145)
        _claws("toxic" if sign > 0 else "coal", (wrist[0] + 0.05, wrist[1], wrist[2]), sign,
               count=2, spread=0.06, length=0.15, drop=-0.055, r=0.036, t=0.015)

    return kc.export("enemy_wanderer", KIT, anim_style="zombie")


# ---------------------------------------------------------------------------
# 3. enemy_splitter — Incubador brood carrier (~2.05m)
# ---------------------------------------------------------------------------

def build_splitter():
    kc.clear_parts()
    lean = 0.25

    kc.part("Torso", (0.0, 0.0, 0.85))
    # Wide hunched brood-carrier torso
    kc.loft("denim", [
        (0.0, 0.0, 0.74, 0.22, 0.28),
        (0.04, 0.0, 1.00, 0.25, 0.31),
        (lean - 0.02, 0.0, 1.32, 0.28, 0.39),
        (lean + 0.04, 0.0, 1.54, 0.22, 0.31),
    ], 8)
    # Bloated mutated chest belly panel
    kc.loft("toxic_dark", [
        (0.14, 0.0, 0.86, 0.14, 0.19),
        (0.24, 0.0, 1.08, 0.18, 0.24),
        (0.30, 0.0, 1.34, 0.16, 0.25),
    ], 8)
    _octa("toxic", 0.38, -0.05, 1.12, 0.075, 0.085, 0.095)
    _octa("plasma_green", 0.36, 0.10, 1.24, 0.065, 0.07, 0.075)
    _belt("leather", 0.03, 0.0, 0.88, 0.26, 0.09, buckle_c="iron_dark", sides=8)
    # Harness straps framing giant egg cluster
    for s in (-1, 1):
        _rbox("leather", 0.08, s * 0.22, 1.26, 0.56, 0.06, 0.44, ry=0.28)
    # Cradle hump on upper back holding 3 HUGE glowing egg sacs
    _rbox("toxic_dark", -0.18, 0.0, 1.44, 0.34, 0.62, 0.38, ry=-0.20)
    egg_specs = [
        # (x, y, z, radius, height, top_color)
        (-0.18, 0.0, 1.72, 0.23, 0.48, "plasma_green"),
        (-0.27, -0.25, 1.49, 0.195, 0.41, "bio_glow"),
        (-0.25, 0.25, 1.52, 0.205, 0.43, "plasma_green"),
    ]
    for ex, ey, ez, er, eh, top_c in egg_specs:
        kc.loft("toxic", [
            (ex, ey, ez - eh * 0.50, er * 0.55, er * 0.55),
            (ex, ey, ez - eh * 0.14, er, er * 0.96),
            (ex, ey, ez + eh * 0.22, er * 0.90, er * 0.86),
            (ex, ey, ez + eh * 0.50, er * 0.38, er * 0.38),
        ], 8)
        _octa(top_c, ex, ey, ez + eh * 0.46, er * 0.48, er * 0.46, er * 0.34)
        # Organic base ring holding sac
        kc.tube("toxic_dark", ex + 0.03, ey, ez - eh * 0.32, er * 0.86, 0.09, 8)
    # Small pulsing spore buds around sacs
    for bx, by, bz in [(-0.04, -0.20, 1.62), (-0.06, 0.22, 1.65), (-0.36, 0.0, 1.38)]:
        _octa("bio_glow", bx, by, bz, 0.065, 0.065, 0.075)

    # Low hunched head forward of egg hump
    hx = lean + 0.17
    kc.part("Head", (hx, 0.0, 1.48))
    kc.loft("toxic_dark", [
        (hx + 0.04, 0.0, 1.44, 0.135, 0.125),
        (hx + 0.02, 0.0, 1.58, 0.185, 0.175),
        (hx, 0.0, 1.72, 0.175, 0.165),
        (hx - 0.02, 0.0, 1.80, 0.115, 0.115),
    ], 8)
    # Splitting glowing jaw
    _rbox("black", hx + 0.165, 0.0, 1.50, 0.06, 0.20, 0.09)
    _rbox("plasma_green", hx + 0.18, 0.0, 1.50, 0.035, 0.14, 0.052)
    _eyes(hx + 0.16, 0.082, 1.645, "black", "plasma_green", sx=0.05, sy=0.095, sz=0.075,
          core_c="bio_glow", tilt=0.18)
    _octa("toxic", hx - 0.03, 0.12, 1.79, 0.07, 0.065, 0.065)

    for sign, side in [(-1, "R"), (1, "L")]:
        _biped_leg(side, "denim", "coal", "black", sign * 0.19,
                   hip_z=0.84, thigh_r=0.148, knee_r=0.118, ankle_r=0.092, sides=7,
                   pad_c="toxic_dark", boot_w=0.35, boot_d=0.22)
        y = sign * 0.39
        sh = (lean - 0.02, y, 1.38)
        kc.part("Arm" + side, sh)
        elbow = (0.50, y * 1.15, 1.18 + sign * 0.07)
        wrist = (0.82, y * 0.94, 1.24 + sign * 0.09)
        kc.limb("denim", sh, elbow, 0.16, 0.115, 7)
        kc.limb("toxic_dark", elbow, wrist, 0.115, 0.085, 7)
        _octa("toxic", elbow[0] - 0.04, elbow[1] + sign * 0.06, elbow[2] + 0.06, 0.07, 0.065, 0.07)
        _rbox("mutated", *wrist, 0.165, 0.15, 0.15)
        _claws("plasma_green", (wrist[0] + 0.05, wrist[1], wrist[2]), sign,
               count=3, spread=0.052, length=0.17, drop=-0.06, r=0.032, t=0.012)

    return kc.export("enemy_splitter", KIT, anim_style="zombie")


# ---------------------------------------------------------------------------
# 4. enemy_hound — Sabueso infectado quadruped (~1.15m tall, ~1.55m long)
# ---------------------------------------------------------------------------

def build_hound():
    kc.clear_parts()

    kc.part("Torso", (-0.08, 0.0, 0.62))
    # Muscular arched torso along +X (rump at -0.58 to chest front at +0.46)
    _hloft("hound_flesh", [
        (-0.56, 0.0, 0.67, 0.145, 0.14),
        (-0.36, 0.0, 0.72, 0.195, 0.185),
        (-0.14, 0.0, 0.71, 0.16, 0.155),
        (0.10, 0.0, 0.69, 0.21, 0.23),
        (0.32, 0.0, 0.72, 0.225, 0.25),
        (0.46, 0.0, 0.76, 0.165, 0.175),
    ], 8)
    # Dark crimson muscle mantle across shoulders and upper spine
    _hloft("blood", [
        (-0.42, 0.0, 0.79, 0.12, 0.09),
        (-0.10, 0.0, 0.82, 0.13, 0.095),
        (0.24, 0.0, 0.84, 0.17, 0.115),
        (0.42, 0.0, 0.83, 0.14, 0.10),
    ], 6)
    # Ribbed flanks (4 pale bone ribs per side on raw blood backing)
    for s in (-1, 1):
        _rbox("blood", 0.08, s * 0.185, 0.66, 0.36, 0.045, 0.20)
        for i in range(4):
            rx = -0.05 + i * 0.085
            _rbox("bone", rx, s * 0.205, 0.665, 0.036, 0.04, 0.23, ry=0.22)
    # Exposed arched dorsal spine spikes (super readable overhead!)
    for i in range(6):
        sx = -0.44 + i * 0.145
        sz = 0.86 + math.sin((i + 1) / 7 * math.pi) * 0.085
        _octa("bone" if i % 2 == 0 else "blood", sx, 0.0, sz + 0.055, 0.055, 0.038, 0.095)
    # Whip tail extending back to x = -0.71
    kc.limb("hound_flesh", (-0.52, 0.0, 0.69), (-0.64, 0.0, 0.76), 0.068, 0.042, 6)
    kc.limb("blood", (-0.64, 0.0, 0.76), (-0.72, 0.0, 0.86), 0.042, 0.02, 5)
    # Neck muscular bridge
    kc.limb("hound_flesh", (0.34, 0.0, 0.75), (0.50, 0.0, 0.83), 0.155, 0.135, 7)

    # Head with snarling jaw, fangs, swept ears & crimson/red eyes
    kc.part("Head", (0.45, 0.0, 0.81))
    _hloft("hound_flesh", [
        (0.42, 0.0, 0.85, 0.155, 0.145),
        (0.58, 0.0, 0.88, 0.15, 0.135),
        (0.72, 0.0, 0.86, 0.095, 0.082),
        (0.86, 0.0, 0.84, 0.062, 0.058),
    ], 7)
    _rbox("coal", 0.855, 0.0, 0.845, 0.05, 0.095, 0.062)
    # Snarling dropped lower jaw + blood mouth + fangs
    _rbox("blood", 0.71, 0.0, 0.79, 0.25, 0.125, 0.06, ry=0.22)
    _rbox("hound_flesh", 0.71, 0.0, 0.725, 0.26, 0.11, 0.058, ry=0.26)
    for s in (-1, 1):
        _octa("ivory", 0.81, s * 0.042, 0.795, 0.016, 0.014, 0.042)
        _octa("ivory", 0.77, s * 0.036, 0.742, 0.014, 0.012, 0.034)
        _octa("ivory", 0.71, s * 0.045, 0.795, 0.014, 0.012, 0.030)
        # Sharp swept-back ears peaking at ~1.15m
        kc.limb("blood", (0.48, s * 0.095, 0.96), (0.37, s * 0.145, 1.14), 0.058, 0.018, 5)
    # Glowing red/crimson predator eyes
    _eyes(0.62, 0.095, 0.915, "black", "crimson", sx=0.052, sy=0.068, sz=0.055,
          gx=0.038, gy=0.052, gz=0.038, core_c="red", tilt=0.25)

    # 4 taut legs grounded at z = 0.0
    for sign, side in [(-1, "R"), (1, "L")]:
        fy = sign * 0.175
        kc.part("LegF" + side, (0.32, fy, 0.66))
        elbow = (0.24, fy, 0.36)
        ankle = (0.35, fy, 0.08)
        kc.limb("hound_flesh", (0.32, fy, 0.68), elbow, 0.098, 0.065, 6)
        kc.limb("blood", elbow, ankle, 0.065, 0.046, 6)
        _rbox("coal", 0.39, fy, 0.038, 0.17, 0.11, 0.076)
        for dy in (-0.03, 0.03):
            _octa("bone", 0.48, fy + dy, 0.025, 0.042, 0.016, 0.025)

        by = sign * 0.185
        kc.part("LegB" + side, (-0.42, by, 0.68))
        hock = (-0.56, by, 0.36)
        bankle = (-0.43, by, 0.08)
        kc.limb("hound_flesh", (-0.42, by, 0.70), hock, 0.115, 0.068, 6)
        kc.limb("blood", hock, bankle, 0.066, 0.046, 6)
        _rbox("coal", -0.39, by, 0.038, 0.165, 0.11, 0.076)
        for dy in (-0.03, 0.03):
            _octa("bone", -0.30, by + dy, 0.025, 0.04, 0.016, 0.024)

    return kc.export("enemy_hound", KIT, anim_style="hound")


# ---------------------------------------------------------------------------
# 5. enemy_orbiter — Antidisturbios with large ballistic riot shield (~2.05m)
# ---------------------------------------------------------------------------

def build_orbiter():
    kc.clear_parts()
    lean = 0.12

    kc.part("Torso", (0.0, 0.0, 0.87))
    kc.loft("coal", [
        (0.0, 0.0, 0.78, 0.19, 0.23),
        (0.02, 0.0, 1.04, 0.20, 0.25),
        (lean, 0.0, 1.40, 0.23, 0.32),
        (lean, 0.0, 1.56, 0.18, 0.26),
    ], 8)
    # Ballistic armor vest chest & back plates
    kc.bevel_box("shield_gray", lean + 0.08, 0.0, 1.27, 0.38, 0.50, 0.46, ch=0.04)
    _rbox("gunmetal", lean + 0.24, 0.0, 1.28, 0.075, 0.38, 0.34)
    _rbox("amber", lean - 0.14, 0.0, 1.38, 0.04, 0.38, 0.075)
    # Back tactical pack
    _rbox("gunmetal", lean - 0.20, 0.0, 1.24, 0.14, 0.34, 0.40)
    _rbox("coal", lean - 0.28, 0.0, 1.20, 0.04, 0.24, 0.24)
    _belt("black", 0.0, 0.0, 0.90, 0.24, 0.10, buckle_c="gunmetal", sides=8)
    for s in (-1, 1):
        _rbox("shield_gray", 0.02, s * 0.23, 0.91, 0.16, 0.10, 0.16)
    kc.tube("dead", lean + 0.02, 0.0, 1.54, 0.11, 0.12, 6)

    # Riot helmet head (~2.05m top)
    hx = lean + 0.08
    kc.part("Head", (hx, 0.0, 1.56))
    kc.loft("dead", [
        (hx + 0.02, 0.0, 1.56, 0.11, 0.11),
        (hx + 0.01, 0.0, 1.66, 0.155, 0.145),
    ], 8)
    kc.loft("shield_gray", [
        (hx, 0.0, 1.72, 0.22, 0.215),
        (hx, 0.0, 1.90, 0.215, 0.205),
        (hx, 0.0, 2.04, 0.14, 0.135),
    ], 10)
    # Amber top crest stripe for overhead read
    _rbox("amber", hx, 0.0, 2.035, 0.29, 0.075, 0.038)
    # Rear neck apron
    _rbox("black", hx - 0.15, 0.0, 1.66, 0.10, 0.30, 0.18)
    # Cracked riot visor & glowing cyan eyes behind it
    _rbox("coal", hx + 0.14, 0.0, 1.76, 0.13, 0.35, 0.16)
    _rbox("glass_blue", hx + 0.21, 0.0, 1.755, 0.036, 0.30, 0.12)
    _eyes(hx + 0.20, 0.072, 1.755, "coal", "cyan", sx=0.035, sy=0.068, sz=0.044, core_c="ice")
    _rbox("shield_gray", hx + 0.16, 0.0, 1.855, 0.18, 0.37, 0.045)

    for sign, side in [(-1, "R"), (1, "L")]:
        _biped_leg(side, "coal", "gunmetal", "black", sign * 0.15,
                   thigh_r=0.135, knee_r=0.11, ankle_r=0.085, sides=7,
                   pad_c="shield_gray", trim_c="coal", boot_w=0.34, boot_d=0.21)

    # Right arm: armored pauldron + tactical stun baton
    ry = -0.34
    kc.part("ArmR", (lean, ry, 1.41))
    kc.bevel_box("shield_gray", lean, ry - 0.03, 1.44, 0.26, 0.19, 0.20, ch=0.03)
    kc.limb("coal", (lean, ry, 1.41), (0.28, ry * 1.12, 1.18), 0.125, 0.092, 6)
    kc.limb("shield_gray", (0.28, ry * 1.12, 1.18), (0.52, ry * 0.96, 1.24), 0.092, 0.072, 6)
    _rbox("black", 0.52, ry * 0.96, 1.24, 0.14, 0.13, 0.13)
    # Stun baton
    kc.limb("gunmetal", (0.52, ry * 0.96, 1.18), (0.76, ry * 0.92, 1.62), 0.036, 0.032, 6)
    kc.limb("cyan", (0.71, ry * 0.93, 1.53), (0.80, ry * 0.91, 1.70), 0.040, 0.028, 6)

    # Left arm: armored pauldron + LARGE forward-facing ballistic riot shield at +X!
    ly = 0.34
    kc.part("ArmL", (lean, ly, 1.41))
    kc.bevel_box("shield_gray", lean, ly + 0.03, 1.44, 0.26, 0.19, 0.20, ch=0.03)
    kc.limb("coal", (lean, ly, 1.41), (0.34, ly * 0.96, 1.22), 0.125, 0.092, 6)
    kc.limb("shield_gray", (0.34, ly * 0.96, 1.22), (0.50, 0.14, 1.16), 0.092, 0.072, 6)
    _rbox("black", 0.51, 0.12, 1.16, 0.13, 0.13, 0.13)
    # Handle bracket connecting hand to shield back
    _rbox("gunmetal", 0.54, 0.06, 1.12, 0.09, 0.24, 0.08)
    _rbox("gunmetal", 0.54, 0.06, 0.88, 0.08, 0.24, 0.08)

    # Large curved-wing ballistic riot shield centered at x=+0.60, blocking forward (+X)
    sx, sy, sz = 0.60, 0.0, 0.98
    # Main front slab (z: 0.27..1.69, y: -0.25..+0.35)
    kc.bevel_box("shield_gray", sx, sy, sz, 0.085, 0.62, 1.40, ch=0.022)
    # Angled protective wing flanges extending width to ~0.96m total!
    _rbox("shield_gray", sx - 0.055, sy - 0.39, sz, 0.075, 0.26, 1.34, rz=-0.40)
    _rbox("shield_gray", sx - 0.055, sy + 0.39, sz, 0.075, 0.26, 1.34, rz=0.40)
    # Reinforced gunmetal perimeter ribs
    _rbox("gunmetal", sx + 0.036, sy, 1.65, 0.055, 0.62, 0.085)
    _rbox("gunmetal", sx + 0.036, sy, 0.32, 0.055, 0.62, 0.095)
    _rbox("gunmetal", sx + 0.036, sy, 1.24, 0.05, 0.62, 0.05)
    # Viewport slit recessed with glowing glass_blue & cyan highlights
    _rbox("coal", sx + 0.032, sy, 1.41, 0.055, 0.50, 0.23)
    _rbox("glass_blue", sx + 0.052, sy, 1.41, 0.032, 0.44, 0.165)
    _rbox("cyan", sx + 0.064, sy, 1.43, 0.018, 0.38, 0.042)
    # Bold amber & black hazard stripe across mid shield & top lip for overhead clarity
    _rbox("amber", sx + 0.045, sy, 1.00, 0.035, 0.60, 0.16)
    for k in (-0.21, -0.07, 0.07, 0.21):
        _rbox("black", sx + 0.058, sy + k, 1.00, 0.018, 0.055, 0.165, rx=0.42)
    _rbox("amber", sx + 0.01, sy, 1.685, 0.095, 0.58, 0.042)

    return kc.export("enemy_orbiter", KIT, anim_style="zombie")


# ---------------------------------------------------------------------------
# 6. enemy_bomber — Demolicionista volatile canister runner (~2.0m)
# ---------------------------------------------------------------------------

def build_bomber():
    kc.clear_parts()
    lean = 0.22

    kc.part("Torso", (0.0, 0.0, 0.86))
    kc.loft("coal", [
        (0.0, 0.0, 0.77, 0.18, 0.22),
        (0.02, 0.0, 1.04, 0.20, 0.24),
        (lean, 0.0, 1.40, 0.23, 0.31),
        (lean + 0.02, 0.0, 1.54, 0.17, 0.24),
    ], 8)
    _belt("leather", 0.01, 0.0, 0.88, 0.23, 0.10, buckle_c="brass", sides=8)
    for s in (-1, 1):
        _rbox("leather", lean + 0.04, s * 0.16, 1.24, 0.45, 0.06, 0.44, ry=0.22)
    # Front volatile crimson/red fuel canisters strapped across chest
    for s in (-1, 1):
        cx, cy, cz = lean + 0.23, s * 0.11, 1.15
        kc.tube("crimson", cx, cy, cz, 0.088, 0.38, 8)
        kc.tube("iron_dark", cx, cy, cz + 0.08, 0.096, 0.04, 8)
        kc.tube("iron_dark", cx, cy, cz - 0.10, 0.096, 0.04, 8)
        kc.tube("brass", cx, cy, cz + 0.21, 0.056, 0.06, 6)
    # Center chest blinking detonator beacon
    _rbox("iron_dark", lean + 0.28, 0.0, 1.33, 0.08, 0.14, 0.14)
    _octa("flame", lean + 0.33, 0.0, 1.33, 0.052, 0.052, 0.058)
    _rbox("amber", lean + 0.30, 0.0, 1.33, 0.032, 0.11, 0.032)
    # Back rack frame + 3 prominent volatile red/crimson canisters (overhead pop!)
    _rbox("iron_dark", lean - 0.22, 0.0, 1.32, 0.10, 0.56, 0.52)
    for cy, cz, h, c_tank in [(-0.20, 1.38, 0.62, "crimson"), (0.0, 1.48, 0.66, "red"), (0.20, 1.38, 0.62, "crimson")]:
        tx = lean - 0.30
        kc.tube(c_tank, tx, cy, cz, 0.105, h, 8)
        kc.tube("iron_dark", tx, cy, cz + 0.12, 0.114, 0.045, 8)
        kc.tube("iron_dark", tx, cy, cz - 0.16, 0.114, 0.045, 8)
        kc.tube("brass", tx, cy, cz + h * 0.5 + 0.035, 0.068, 0.075, 6)
    # Top glowing amber/flame warning beacon rising behind head
    kc.tube("iron_dark", lean - 0.29, 0.0, 1.85, 0.065, 0.08, 6)
    _octa("flame", lean - 0.29, 0.0, 1.94, 0.08, 0.08, 0.10)
    kc.tube("amber", lean - 0.29, 0.0, 1.90, 0.09, 0.032, 8)
    kc.limb("dead", (lean + 0.02, 0.0, 1.46), (lean + 0.08, 0.0, 1.66), 0.11, 0.105, 6)

    hx = lean + 0.16
    kc.part("Head", (hx, 0.0, 1.52))
    kc.loft("dead", [
        (hx + 0.03, 0.0, 1.51, 0.115, 0.10),
        (hx, 0.0, 1.66, 0.17, 0.155),
        (hx, 0.0, 1.81, 0.16, 0.15),
        (hx - 0.02, 0.0, 1.89, 0.115, 0.11),
    ], 8)
    # Scorched welding headband & strap
    kc.tube("gunmetal", hx, 0.0, 1.80, 0.172, 0.07, 8)
    _rbox("brass", hx + 0.165, 0.0, 1.80, 0.04, 0.08, 0.08)
    _rbox("blood", hx + 0.15, 0.0, 1.59, 0.055, 0.18, 0.07)
    _eyes(hx + 0.145, 0.072, 1.715, "black", "flame", sx=0.048, sy=0.084, sz=0.07, core_c="amber")

    for sign, side in [(-1, "R"), (1, "L")]:
        _biped_leg(side, "denim", "leather", "iron_dark", sign * 0.148,
                   thigh_r=0.132, knee_r=0.105, ankle_r=0.08, sides=7,
                   pad_c="coal", trim_c="brass", boot_w=0.33, boot_d=0.20)
        y = sign * 0.32
        sh = (lean, y, 1.40)
        kc.part("Arm" + side, sh)
        elbow = (0.48, y * 1.15, 1.24 + sign * 0.08)
        wrist = (0.78, y * 0.96, 1.32 + sign * 0.10)
        kc.limb("rag", sh, elbow, 0.132, 0.092, 6)
        kc.limb("dead", elbow, wrist, 0.088, 0.065, 6)
        _rbox("leather", *wrist, 0.145, 0.13, 0.135)
        if sign < 0:
            # Right hand flares a live volatile ignition canister
            fx, fy, fz = wrist[0] + 0.04, wrist[1], wrist[2] + 0.08
            kc.tube("crimson", fx, fy, fz, 0.058, 0.24, 7)
            kc.tube("brass", fx, fy, fz + 0.13, 0.045, 0.04, 6)
            _octa("flame", fx, fy, fz + 0.22, 0.065, 0.065, 0.10)
        else:
            _claws("dead", (wrist[0] + 0.05, wrist[1], wrist[2]), sign, count=2,
                   spread=0.055, length=0.14, drop=-0.05, r=0.032, t=0.012)

    return kc.export("enemy_bomber", KIT, anim_style="zombie")


# ---------------------------------------------------------------------------
# 7. enemy_parasite — Low wide quadruped bio-crawler (~0.68m tall, ~1.05m long)
# ---------------------------------------------------------------------------

def build_parasite():
    kc.clear_parts()

    kc.part("Torso", (-0.04, 0.0, 0.30))
    # Armored front thorax connecting head & legs
    _hloft("toxic_dark", [
        (-0.08, 0.0, 0.31, 0.21, 0.15),
        (0.08, 0.0, 0.30, 0.22, 0.14),
        (0.24, 0.0, 0.28, 0.16, 0.11),
    ], 7)
    # Huge bulbous segmented glowing abdomen extending back to -0.47, peaking at ~0.68m
    _hloft("toxic", [
        (-0.47, 0.0, 0.42, 0.11, 0.09),
        (-0.36, 0.0, 0.455, 0.235, 0.185),
        (-0.21, 0.0, 0.42, 0.285, 0.22),
        (-0.06, 0.0, 0.33, 0.18, 0.15),
    ], 8)
    # Dark chitinous armor bands segmenting the abdomen
    for bx, bz, ry, rz in [(-0.14, 0.40, 0.25, 0.19), (-0.27, 0.455, 0.29, 0.225), (-0.40, 0.455, 0.195, 0.155)]:
        _rbox("toxic_dark", bx, 0.0, bz + rz * 0.48, 0.072, ry * 1.55, rz * 0.92, ry=-0.26)
    # Bright glowing dorsal pustules & rear stinger barb
    _octa("plasma_green", -0.20, 0.0, 0.60, 0.095, 0.11, 0.058)
    _octa("bio_glow", -0.34, 0.0, 0.595, 0.08, 0.09, 0.052)
    _octa("plasma_green", -0.27, -0.17, 0.535, 0.06, 0.055, 0.052)
    _octa("plasma_green", -0.27, 0.17, 0.535, 0.06, 0.055, 0.052)
    kc.limb("bio_glow", (-0.45, 0.0, 0.44), (-0.51, 0.0, 0.57), 0.042, 0.012, 5)

    # Low wide head with 4 glowing eyes & large curved plasma_green mandibles
    kc.part("Head", (0.20, 0.0, 0.27))
    _hloft("toxic_dark", [
        (0.16, 0.0, 0.27, 0.18, 0.12),
        (0.30, 0.0, 0.25, 0.155, 0.10),
        (0.37, 0.0, 0.23, 0.09, 0.065),
    ], 7)
    _eyes(0.32, 0.085, 0.305, "black", "plasma_green", sx=0.04, sy=0.055, sz=0.042, core_c="bio_glow")
    _eyes(0.355, 0.036, 0.295, "black", "bio_glow", sx=0.03, sy=0.034, sz=0.03)
    # Sweeping curved mandibles reaching x = +0.54
    for s in (-1, 1):
        base_m = (0.30, s * 0.11, 0.22)
        mid_m = (0.44, s * 0.15, 0.20)
        tip_m = (0.54, s * 0.052, 0.19)
        kc.limb("toxic_dark", base_m, mid_m, 0.052, 0.038, 5)
        kc.limb("plasma_green", mid_m, tip_m, 0.038, 0.012, 5)
        _octa("bio_glow", (mid_m[0] + tip_m[0]) * 0.5, s * 0.092, 0.20, 0.028, 0.022, 0.02)

    # 4 splayed articulated claw legs grounded exactly at z = 0.0
    for sign, side in [(-1, "R"), (1, "L")]:
        fy = sign * 0.19
        kc.part("LegF" + side, (0.16, fy, 0.28))
        fknee = (0.32, sign * 0.43, 0.50)
        ffoot = (0.41, sign * 0.52, 0.015)
        kc.limb("toxic_dark", (0.16, fy, 0.28), fknee, 0.062, 0.046, 6)
        _octa("toxic", *fknee, 0.052, 0.052, 0.048)
        kc.limb("toxic_dark", fknee, (0.39, sign * 0.50, 0.14), 0.045, 0.028, 5)
        kc.limb("plasma_green", (0.39, sign * 0.50, 0.14), ffoot, 0.028, 0.012, 5)
        _rbox("plasma_green", ffoot[0], ffoot[1], 0.015, 0.06, 0.05, 0.03)

        by = sign * 0.21
        kc.part("LegB" + side, (-0.16, by, 0.29))
        bknee = (-0.33, sign * 0.46, 0.48)
        bfoot = (-0.43, sign * 0.54, 0.015)
        kc.limb("toxic_dark", (-0.16, by, 0.29), bknee, 0.066, 0.048, 6)
        _octa("toxic", *bknee, 0.054, 0.054, 0.048)
        kc.limb("toxic_dark", bknee, (-0.41, sign * 0.52, 0.14), 0.046, 0.028, 5)
        kc.limb("plasma_green", (-0.41, sign * 0.52, 0.14), bfoot, 0.028, 0.012, 5)
        _rbox("plasma_green", bfoot[0], bfoot[1], 0.015, 0.06, 0.05, 0.03)

    return kc.export("enemy_parasite", KIT, anim_style="crawler")


# ---------------------------------------------------------------------------
# 8. enemy_brute — Coloso massive armored juggernaut (~2.6m)
# ---------------------------------------------------------------------------

def build_brute():
    kc.clear_parts()
    lean = 0.08

    kc.part("Torso", (0.0, 0.0, 1.05))
    # Massive barrel juggernaut chest
    kc.loft("iron_dark", [
        (0.0, 0.0, 0.92, 0.28, 0.34),
        (0.04, 0.0, 1.32, 0.35, 0.46),
        (lean, 0.0, 1.80, 0.38, 0.52),
        (lean, 0.0, 2.02, 0.30, 0.42),
    ], 8)
    # Beveled steel/gunmetal front breastplate & armored gorget
    kc.bevel_box("gunmetal", lean + 0.16, 0.0, 1.62, 0.42, 0.72, 0.62, ch=0.06)
    _rbox("steel", lean + 0.35, 0.0, 1.68, 0.08, 0.54, 0.24)
    _rbox("amber", lean + 0.38, 0.0, 1.79, 0.04, 0.42, 0.075)
    # Heavy collar shroud cradling helmet from back/sides
    _rbox("gunmetal", lean - 0.12, 0.0, 2.06, 0.36, 0.68, 0.24)
    _rbox("steel", lean - 0.22, 0.0, 2.15, 0.12, 0.62, 0.14)
    # Armored waist & groin flap
    _belt("coal", 0.0, 0.0, 1.04, 0.35, 0.15, buckle_c="steel", sides=8)
    _rbox("gunmetal", 0.24, 0.0, 0.88, 0.12, 0.30, 0.26)
    # Back power pack + twin exhaust stacks + amber core
    kc.bevel_box("gunmetal", lean - 0.34, 0.0, 1.56, 0.26, 0.58, 0.58, ch=0.05)
    _rbox("amber", lean - 0.47, 0.0, 1.56, 0.04, 0.24, 0.28)
    for s in (-1, 1):
        kc.tube("steel", lean - 0.34, s * 0.24, 2.02, 0.072, 0.38, 7)
        kc.tube("iron_dark", lean - 0.34, s * 0.24, 2.22, 0.082, 0.055, 7)

    # Heavy slit visor helm peaking at ~2.60m
    hx = lean + 0.06
    kc.part("Head", (hx, 0.0, 2.00))
    kc.loft("gunmetal", [
        (hx, 0.0, 2.00, 0.24, 0.25),
        (hx, 0.0, 2.24, 0.28, 0.285),
        (hx, 0.0, 2.46, 0.245, 0.245),
        (hx, 0.0, 2.59, 0.15, 0.15),
    ], 8)
    _rbox("steel", hx, 0.0, 2.55, 0.34, 0.11, 0.11)
    _rbox("iron_dark", hx + 0.21, 0.0, 2.16, 0.14, 0.36, 0.18)
    # Glowing amber slit visor
    _rbox("black", hx + 0.24, 0.0, 2.30, 0.12, 0.41, 0.12)
    _rbox("amber", hx + 0.29, 0.0, 2.30, 0.04, 0.33, 0.062)
    _rbox("light", hx + 0.305, 0.0, 2.30, 0.02, 0.24, 0.026)
    for s in (-1, 1):
        kc.tube("steel", hx, s * 0.27, 2.28, 0.085, 0.08, 6)

    for sign, side in [(-1, "R"), (1, "L")]:
        _biped_leg(side, "iron_dark", "gunmetal", "black", sign * 0.24,
                   hip_z=1.04, knee_x=0.06, knee_z=0.56, ankle_x=-0.02,
                   thigh_r=0.20, knee_r=0.165, ankle_r=0.14,
                   boot_w=0.46, boot_d=0.30, sole_h=0.09, boot_h=0.18,
                   sides=7, pad_c="steel", trim_c="steel", boot_x=0.06, strap_c="gunmetal")
        y = sign * 0.56
        sh = (lean, y, 1.88)
        kc.part("Arm" + side, sh)
        # Oversized layered pauldrons (huge overhead silhouette!)
        kc.bevel_box("gunmetal", lean, y + sign * 0.08, 1.98, 0.52, 0.42, 0.38, ch=0.06)
        _rbox("steel", lean, y + sign * 0.15, 2.13, 0.42, 0.32, 0.095, rx=-sign * 0.24)
        _rbox("amber", lean + 0.24, y + sign * 0.08, 2.00, 0.06, 0.32, 0.09)
        elbow = (0.28, y * 1.18, 1.38)
        wrist = (0.56, y * 1.06, 1.24)
        kc.limb("iron_dark", sh, elbow, 0.21, 0.165, 7)
        kc.limb("gunmetal", elbow, wrist, 0.18, 0.155, 7)
        # Massive crusher gauntlet fist
        kc.bevel_box("gunmetal", wrist[0] + 0.06, wrist[1], wrist[2], 0.34, 0.30, 0.30, ch=0.05)
        _rbox("steel", wrist[0] + 0.22, wrist[1], wrist[2] - 0.01, 0.09, 0.28, 0.20)
        _rbox("amber", wrist[0] + 0.06, wrist[1] + sign * 0.155, wrist[2] + 0.04, 0.22, 0.036, 0.08)

    return kc.export("enemy_brute", KIT, anim_style="heavy")


# ---------------------------------------------------------------------------
# 9. enemy_phantom — Acechador gaunt cloaked stalker (~2.12m)
# ---------------------------------------------------------------------------

def build_phantom():
    kc.clear_parts()
    lean = 0.16

    kc.part("Torso", (0.0, 0.0, 0.90))
    # Gaunt slender waist flaring sharply into angular shoulder mantle
    kc.loft("phantom_cloak", [
        (0.0, 0.0, 0.80, 0.145, 0.18),
        (0.04, 0.0, 1.10, 0.14, 0.175),
        (lean, 0.0, 1.48, 0.20, 0.31),
        (lean, 0.0, 1.62, 0.16, 0.25),
    ], 8)
    # Dark inner spectral core with glowing cyan rib-slits
    _rbox("black", lean + 0.15, 0.0, 1.32, 0.06, 0.24, 0.36)
    for i in range(3):
        _rbox("cyan", lean + 0.175, 0.0, 1.21 + i * 0.09, 0.035, 0.21 - i * 0.025, 0.026)
    # Swept angular collar wing fins behind neck
    for s in (-1, 1):
        _rbox("phantom_cloak", lean - 0.08, s * 0.24, 1.62, 0.24, 0.09, 0.30, rx=s * 0.25, ry=-0.28)
        _rbox("cyan_dark", lean - 0.04, s * 0.26, 1.64, 0.16, 0.03, 0.22, rx=s * 0.25, ry=-0.28)
    # Layered razor-tattered spectral cloak sweeping down back
    for oy, w_t, drop_z, rot in [(-0.20, 0.14, 0.56, -0.22), (0.0, 0.22, 0.42, -0.28), (0.20, 0.14, 0.56, -0.22)]:
        _rbox("phantom_cloak", -0.20, oy, 0.96, 0.075, w_t, 1.02 - (drop_z - 0.42) * 0.5, ry=rot)
    _rbox("cyan_dark", -0.28, 0.0, 0.54, 0.04, 0.12, 0.24, ry=-0.32)

    # Deep pointed shadowed hood with piercing cyan/phantom_glow eyes (~2.13m peak)
    hx = lean + 0.12
    kc.part("Head", (hx, 0.0, 1.62))
    # Shadowed void face inside hood
    _rbox("black", hx + 0.06, 0.0, 1.80, 0.16, 0.20, 0.26)
    _eyes(hx + 0.14, 0.06, 1.81, "black", "phantom_glow", sx=0.032, sy=0.078, sz=0.042,
          gx=0.025, gy=0.068, gz=0.032, core_c="ice", tilt=0.30)
    # Deep overhanging hood walls + tall swept peak
    _rbox("phantom_cloak", hx - 0.04, 0.0, 1.84, 0.38, 0.34, 0.34, ry=-0.12)
    _rbox("phantom_cloak", hx + 0.08, 0.0, 1.99, 0.32, 0.33, 0.09, ry=0.18)
    for s in (-1, 1):
        _rbox("phantom_cloak", hx + 0.05, s * 0.165, 1.80, 0.32, 0.065, 0.30, rx=s * 0.08)
    kc.limb("phantom_cloak", (hx - 0.05, 0.0, 1.93), (hx - 0.36, 0.0, 2.13), 0.17, 0.025, 6)
    _rbox("cyan_dark", hx + 0.20, 0.0, 1.96, 0.035, 0.32, 0.04)

    for sign, side in [(-1, "R"), (1, "L")]:
        _biped_leg(side, "phantom_cloak", "lab_deep", "black", sign * 0.125,
                   hip_z=0.88, knee_x=0.06, knee_z=0.48,
                   thigh_r=0.092, knee_r=0.070, ankle_r=0.050,
                   boot_w=0.29, boot_d=0.14, sole_h=0.05, boot_h=0.10, sides=6)
        y = sign * 0.285
        sh = (lean, y, 1.50)
        kc.part("Arm" + side, sh)
        elbow = (0.46, y * 1.18, 1.32 + sign * 0.06)
        wrist = (0.76, y * 0.98, 1.36 + sign * 0.08)
        kc.limb("phantom_cloak", sh, elbow, 0.115, 0.085, 6)
        kc.limb("phantom_cloak", elbow, wrist, 0.095, 0.078, 6)
        kc.limb("cyan_mid", (wrist[0] - 0.08, wrist[1], wrist[2]), wrist, 0.085, 0.072, 6)
        _rbox("black", *wrist, 0.13, 0.115, 0.11)
        # LONG jagged phantom_glow / cyan spectral claws!
        for k, (dy, ln, dz) in enumerate([(-0.055, 0.42, -0.05), (0.0, 0.48, -0.02), (0.055, 0.40, -0.07)]):
            mid_c = (wrist[0] + ln * 0.55, wrist[1] + dy * 1.25, wrist[2] + 0.03)
            tip_c = (wrist[0] + ln, wrist[1] + dy * 1.65, wrist[2] + dz)
            kc.limb("cyan" if k != 1 else "phantom_glow", (wrist[0] + 0.04, wrist[1] + dy * 0.5, wrist[2]),
                    mid_c, 0.030, 0.022, 5)
            kc.limb("phantom_glow" if k != 1 else "ice", mid_c, tip_c, 0.022, 0.008, 4)

    return kc.export("enemy_phantom", KIT, anim_style="zombie")


# ---------------------------------------------------------------------------
# 10. boss_verdugo — EL VERDUGO executioner boss (~2.9m)
# ---------------------------------------------------------------------------

def build_verdugo():
    kc.clear_parts()
    lean = 0.10

    kc.part("Torso", (0.0, 0.0, 1.15))
    # Towering executioner torso
    kc.loft("iron_dark", [
        (0.0, 0.0, 1.00, 0.30, 0.38),
        (0.05, 0.0, 1.48, 0.38, 0.50),
        (lean, 0.0, 1.98, 0.40, 0.56),
        (lean, 0.0, 2.22, 0.32, 0.44),
    ], 8)
    # Crimson executioner apron front & tattered cape back
    _rbox("crimson", 0.27, 0.0, 0.86, 0.08, 0.44, 0.56, ry=-0.10)
    _rbox("gold", 0.31, 0.0, 0.62, 0.04, 0.42, 0.06, ry=-0.10)
    _rbox("crimson", -0.32, 0.0, 1.24, 0.08, 0.72, 1.10, ry=-0.16)
    _rbox("iron_dark", -0.37, 0.0, 1.28, 0.05, 0.56, 0.90, ry=-0.16)
    # Glowing furnace-ember chest grate (front overhead read!)
    _rbox("gunmetal", lean + 0.25, 0.0, 1.72, 0.22, 0.62, 0.54)
    _rbox("ember", lean + 0.34, 0.0, 1.72, 0.09, 0.48, 0.38)
    _rbox("flame", lean + 0.37, 0.0, 1.72, 0.05, 0.34, 0.24)
    for by in (-0.18, -0.06, 0.06, 0.18):
        _rbox("iron_dark", lean + 0.39, by, 1.72, 0.048, 0.04, 0.46)
    _rbox("iron_dark", lean + 0.39, 0.0, 1.72, 0.048, 0.52, 0.048)
    # Heavy studded iron belt
    _belt("gunmetal", 0.02, 0.0, 1.14, 0.38, 0.16, buckle_c="crimson", sides=8)
    # Twin furnace vent chimneys behind shoulders blazing ember/flame
    for s in (-1, 1):
        kc.tube("iron_dark", lean - 0.28, s * 0.30, 2.26, 0.095, 0.46, 6)
        kc.tube("steel", lean - 0.28, s * 0.30, 2.48, 0.105, 0.055, 6)
        _octa("flame", lean - 0.28, s * 0.30, 2.58, 0.08, 0.08, 0.11)

    # Horned skull helm peaking at ~2.92m
    hx = lean + 0.08
    kc.part("Head", (hx, 0.0, 2.20))
    kc.loft("iron_dark", [
        (hx, 0.0, 2.20, 0.24, 0.24),
        (hx, 0.0, 2.45, 0.28, 0.27),
        (hx, 0.0, 2.68, 0.22, 0.22),
        (hx, 0.0, 2.78, 0.14, 0.14),
    ], 8)
    # Sculpted bone skull faceplate inside dark helm
    _rbox("crypt_bone", hx + 0.22, 0.0, 2.40, 0.12, 0.28, 0.28)
    _rbox("black", hx + 0.27, 0.0, 2.30, 0.05, 0.18, 0.075)
    for ty in (-0.06, -0.02, 0.02, 0.06):
        _rbox("crypt_bone", hx + 0.29, ty, 2.31, 0.03, 0.025, 0.04)
    _eyes(hx + 0.26, 0.09, 2.46, "black", "flame", sx=0.05, sy=0.095, sz=0.075,
          core_c="amber", tilt=0.22)
    # Crimson helm crest ridge
    _rbox("crimson", hx - 0.04, 0.0, 2.79, 0.36, 0.085, 0.13)
    # Massive sweeping curved horns reaching z = ~2.92m
    for s in (-1, 1):
        p0 = (hx + 0.02, s * 0.23, 2.58)
        p1 = (hx + 0.05, s * 0.44, 2.68)
        p2 = (hx + 0.16, s * 0.50, 2.91)
        kc.limb("iron_dark", p0, p1, 0.095, 0.068, 6)
        kc.limb("bone", p1, p2, 0.068, 0.018, 5)

    for sign, side in [(-1, "R"), (1, "L")]:
        _biped_leg(side, "iron_dark", "gunmetal", "black", sign * 0.26,
                   hip_z=1.14, knee_x=0.06, knee_z=0.61, ankle_x=-0.02,
                   thigh_r=0.215, knee_r=0.175, ankle_r=0.15,
                   boot_w=0.50, boot_d=0.33, sole_h=0.10, boot_h=0.20,
                   sides=6, pad_c="crimson", trim_c="steel", boot_x=0.06, strap_c="steel")
        _octa("steel", 0.26, sign * 0.26, 0.63, 0.085, 0.05, 0.06)

    # Left arm: massive spiked pauldron + ember-veined crusher gauntlet
    ly = 0.60
    kc.part("ArmL", (lean, ly, 2.08))
    _rbox("iron_dark", lean, ly + 0.09, 2.18, 0.56, 0.46, 0.40)
    _rbox("crimson", lean, ly + 0.16, 2.34, 0.46, 0.34, 0.09, rx=-0.24)
    for spx in (-0.15, 0.0, 0.15):
        kc.limb("steel", (lean + spx, ly + 0.18, 2.32), (lean + spx, ly + 0.30, 2.66), 0.055, 0.012, 5)
    kc.limb("iron_dark", (lean, ly, 2.08), (0.30, ly * 1.15, 1.54), 0.22, 0.175, 6)
    kc.limb("gunmetal", (0.30, ly * 1.15, 1.54), (0.58, ly * 1.04, 1.44), 0.185, 0.16, 6)
    _rbox("iron_dark", 0.64, ly * 1.02, 1.44, 0.34, 0.30, 0.30)
    _rbox("ember", 0.66, ly * 1.02, 1.49, 0.22, 0.28, 0.055)
    _claws("steel", (0.78, ly * 1.02, 1.44), 1, count=3, spread=0.08, length=0.14, drop=-0.04, r=0.042, t=0.014)

    # Right arm: massive spiked pauldron + MASSIVE brutal cleaver-hammer welded into ArmR!
    ry = -0.60
    kc.part("ArmR", (lean, ry, 2.08))
    _rbox("iron_dark", lean, ry - 0.09, 2.18, 0.56, 0.46, 0.40)
    _rbox("crimson", lean, ry - 0.16, 2.34, 0.46, 0.34, 0.09, rx=0.24)
    for spx in (-0.15, 0.0, 0.15):
        kc.limb("steel", (lean + spx, ry - 0.18, 2.32), (lean + spx, ry - 0.30, 2.66), 0.055, 0.012, 5)
    kc.limb("iron_dark", (lean, ry, 2.08), (0.34, ry * 1.10, 1.58), 0.22, 0.175, 6)
    kc.limb("gunmetal", (0.34, ry * 1.10, 1.58), (0.68, ry * 0.96, 1.56), 0.185, 0.16, 6)
    _rbox("iron_dark", 0.72, ry * 0.96, 1.56, 0.34, 0.30, 0.30)

    # Welded colossal cleaver-hammer extending forward/up along X
    wy = ry * 0.96
    kc.limb("iron_dark", (0.38, wy, 1.24), (1.32, wy, 1.98), 0.072, 0.072, 6)
    kc.tube("brass", 0.38, wy, 1.24, 0.095, 0.10, 6)
    # Massive cleaver blade head angled with haft
    bx, bz = 1.24, 1.92
    _rbox("iron_dark", bx, wy, bz, 0.36, 0.16, 0.56, ry=0.68)
    # Sharp wide forward cleaver edge stained crimson + heated ember spine
    _rbox("steel", bx + 0.19, wy, bz - 0.14, 0.18, 0.075, 0.74, ry=0.68)
    _rbox("crimson", bx + 0.24, wy, bz - 0.18, 0.10, 0.088, 0.66, ry=0.68)
    _rbox("ember", bx + 0.03, wy, bz - 0.02, 0.085, 0.175, 0.50, ry=0.68)
    # Brutal flat hammer anvil block on opposite side
    _rbox("gunmetal", bx - 0.22, wy, bz + 0.18, 0.26, 0.34, 0.32, ry=0.68)
    _rbox("steel", bx - 0.32, wy, bz + 0.26, 0.08, 0.30, 0.28, ry=0.68)

    return kc.export("boss_verdugo", KIT, anim_style="heavy")


# ---------------------------------------------------------------------------
# 11. boss_portador — EL PORTADOR bio-plague boss (~2.85m)
# ---------------------------------------------------------------------------

def build_portador():
    kc.clear_parts()
    lean = 0.14

    kc.part("Torso", (0.0, 0.0, 1.12))
    # Hulking necrotic mutant torso
    kc.loft("stone_dark", [
        (0.0, 0.0, 0.98, 0.30, 0.36),
        (0.06, 0.0, 1.46, 0.38, 0.49),
        (lean, 0.0, 1.94, 0.38, 0.53),
        (lean, 0.0, 2.18, 0.30, 0.40),
    ], 8)
    # Glowing bio_glow rib fissures across chest
    _rbox("toxic_dark", lean + 0.29, 0.0, 1.66, 0.14, 0.46, 0.50)
    for i in range(3):
        _rbox("bio_glow", lean + 0.36, 0.0, 1.49 + i * 0.16, 0.045, 0.38 - i * 0.04, 0.055)
    # Heavy bolted containment frame wrapping waist & back
    _belt("iron_dark", 0.03, 0.0, 1.10, 0.37, 0.15, buckle_c="brass", sides=8)
    _rbox("iron_dark", lean - 0.26, 0.0, 1.72, 0.14, 0.88, 0.48)
    # Twin MASSIVE glowing pressurized containment tanks fused to back (overhead hero feature!)
    for s in (-1, 1):
        tx, ty = lean - 0.40, s * 0.36
        kc.tube("toxic", tx, ty, 2.02, 0.225, 1.12, 8)
        kc.tube("bio_glow", tx, ty, 2.38, 0.215, 0.28, 6)
        for rz in (1.45, 1.98, 2.60):
            kc.tube("iron_dark" if rz in (1.45, 2.60) else "gunmetal", tx, ty, rz, 0.245, 0.085, 8)
        # Brass dome valve caps rising to ~2.85m
        kc.tube("brass", tx, ty, 2.71, 0.155, 0.14, 6)
        kc.tube("copper", tx, ty, 2.81, 0.075, 0.08, 6)
        # Curved pressure feed pipes arcing over shoulders into chest collar
        kc.limb("copper", (tx, ty, 2.74), (lean - 0.08, s * 0.34, 2.52), 0.055, 0.052, 5)
        kc.limb("toxic", (lean - 0.08, s * 0.34, 2.52), (lean + 0.18, s * 0.22, 2.04), 0.052, 0.048, 5)
    # Center bridge pipe between tanks
    kc.limb("brass", (lean - 0.40, -0.22, 2.22), (lean - 0.40, 0.22, 2.22), 0.065, 0.065, 5)

    # Mutated head with iron respirator muzzle & crystal brow growth
    hx = lean + 0.14
    kc.part("Head", (hx, 0.0, 2.18))
    kc.loft("stone_dark", [
        (hx, 0.0, 2.18, 0.21, 0.22),
        (hx + 0.02, 0.0, 2.40, 0.25, 0.24),
        (hx, 0.0, 2.60, 0.21, 0.21),
        (hx - 0.02, 0.0, 2.70, 0.13, 0.13),
    ], 8)
    _rbox("iron_dark", hx + 0.20, 0.0, 2.27, 0.14, 0.30, 0.18)
    kc.tube("brass", hx + 0.28, 0.0, 2.26, 0.072, 0.09, 6)
    _eyes(hx + 0.21, 0.088, 2.45, "black", "bio_glow", sx=0.05, sy=0.09, sz=0.072,
          core_c="plasma_green", tilt=-0.15)
    # Glowing bio crystals sprouting on left brow
    kc.limb("plasma_green", (hx + 0.02, 0.16, 2.58), (hx - 0.06, 0.30, 2.80), 0.055, 0.015, 5)
    kc.limb("bio_glow", (hx + 0.08, 0.14, 2.60), (hx + 0.04, 0.22, 2.75), 0.038, 0.012, 5)

    for sign, side in [(-1, "R"), (1, "L")]:
        _biped_leg(side, "stone_dark", "iron_dark" if sign < 0 else "toxic_dark", "black",
                   sign * 0.26, hip_z=1.10, knee_x=0.07, knee_z=0.58,
                   thigh_r=0.215, knee_r=0.175, ankle_r=0.145,
                   boot_w=0.48, boot_d=0.31, sole_h=0.095, boot_h=0.19,
                   sides=6, pad_c="brass" if sign < 0 else "toxic_dark", trim_c="toxic")
        if sign > 0:
            _pustule("toxic", "plasma_green", 0.18, sign * 0.34, 0.78, 0.10)

    # Left arm: HUGE asymmetric bulging mutation shoulder + oversized bio-claw arm!
    ly = 0.60
    kc.part("ArmL", (lean, ly, 2.04))
    kc.loft("toxic_dark", [
        (lean, ly + 0.10, 1.88, 0.30, 0.28),
        (lean, ly + 0.14, 2.22, 0.38, 0.36),
        (lean - 0.02, ly + 0.12, 2.54, 0.26, 0.26),
    ], 8)
    _pustule("toxic", "bio_glow", lean + 0.16, ly + 0.30, 2.38, 0.145)
    _pustule("plasma_green", "bio_glow", lean - 0.12, ly + 0.26, 2.52, 0.125)
    _pustule("toxic", "plasma_green", lean + 0.24, ly + 0.08, 2.48, 0.11)
    kc.limb("toxic_dark", (lean, ly + 0.06, 2.04), (0.38, ly * 1.24, 1.50), 0.24, 0.19, 6)
    kc.limb("stone_dark", (0.38, ly * 1.24, 1.50), (0.76, ly * 1.12, 1.38), 0.22, 0.185, 6)
    _rbox("toxic_dark", 0.80, ly * 1.10, 1.38, 0.36, 0.33, 0.30)
    _claws("plasma_green", (0.94, ly * 1.10, 1.38), 1, count=3, spread=0.105, length=0.38,
           drop=-0.08, r=0.055, t=0.015)

    # Right arm: restrained heavy containment claw arm
    ry = -0.56
    kc.part("ArmR", (lean, ry, 2.00))
    _rbox("iron_dark", lean, ry - 0.06, 2.08, 0.44, 0.36, 0.34)
    kc.limb("stone_dark", (lean, ry, 2.00), (0.30, ry * 1.16, 1.50), 0.20, 0.165, 6)
    kc.tube("brass", 0.30, ry * 1.16, 1.50, 0.19, 0.10, 6)
    kc.limb("toxic_dark", (0.30, ry * 1.16, 1.50), (0.64, ry * 1.06, 1.40), 0.18, 0.155, 6)
    _rbox("stone_dark", 0.68, ry * 1.04, 1.40, 0.30, 0.28, 0.27)
    _claws("bio_glow", (0.80, ry * 1.04, 1.40), -1, count=3, spread=0.09, length=0.30,
           drop=-0.07, r=0.046, t=0.014)

    return kc.export("boss_portador", KIT, anim_style="heavy")


# ---------------------------------------------------------------------------
# 12. boss_coronel — EL CORONEL rogue commander boss (~2.8m)
# ---------------------------------------------------------------------------

def build_coronel():
    kc.clear_parts()
    lean = 0.06

    kc.part("Torso", (0.0, 0.0, 1.12))
    # Armored tactical greatcoat upper chest
    kc.loft("officer", [
        (0.0, 0.0, 1.02, 0.28, 0.35),
        (0.04, 0.0, 1.48, 0.33, 0.45),
        (lean, 0.0, 1.96, 0.35, 0.50),
        (lean, 0.0, 2.18, 0.28, 0.40),
    ], 8)
    # Flared greatcoat skirt panels with crimson inner trim & gold hem
    _rbox("officer", -0.26, 0.0, 0.88, 0.10, 0.72, 0.62, ry=-0.16)
    _rbox("crimson", -0.32, 0.0, 0.62, 0.045, 0.70, 0.09, ry=-0.16)
    for s in (-1, 1):
        _rbox("officer", 0.16, s * 0.26, 0.86, 0.28, 0.18, 0.54, rx=s * 0.08, ry=0.14)
        _rbox("crimson", 0.29, s * 0.22, 0.86, 0.04, 0.10, 0.50, ry=0.14)
    # Tactical chest breastplate, crimson sash & gold insignia buttons
    _rbox("gunmetal", lean + 0.16, 0.0, 1.66, 0.34, 0.64, 0.58)
    _rbox("crimson", lean + 0.34, 0.0, 1.66, 0.05, 0.14, 0.56, rx=0.45)
    for gz in (1.50, 1.68, 1.86):
        _rbox("gold", lean + 0.35, -0.14, gz, 0.036, 0.05, 0.045)
        _rbox("gold", lean + 0.35, 0.14, gz, 0.036, 0.05, 0.045)
    _belt("black", 0.02, 0.0, 1.12, 0.34, 0.15, buckle_c="gold", sides=8)
    # Gold commander epaulettes
    for s in (-1, 1):
        _rbox("gold", lean + 0.02, s * 0.45, 2.08, 0.28, 0.20, 0.075, rx=-s * 0.14)
    # Back tactical ammo/comms rack
    _rbox("gunmetal", lean - 0.28, 0.0, 1.68, 0.20, 0.58, 0.54)
    _rbox("crimson", lean - 0.39, 0.0, 1.72, 0.036, 0.44, 0.085)

    # TWIN SHOULDER MORTAR / MINE PODS mounted on Torso (big overhead read!)
    for s in (-1, 1):
        px, py, pz = lean - 0.14, s * 0.56, 2.48
        kc.limb("brass", (lean - 0.14, s * 0.34, 2.08), (px, py, pz - 0.18), 0.068, 0.06, 5)
        _rbox("gunmetal", px, py, pz, 0.42, 0.30, 0.34)
        _rbox("crimson", px + 0.02, py + s * 0.155, pz, 0.36, 0.03, 0.095)
        for ox in (-0.09, 0.09):
            kc.tube("coal", px + ox, py, pz + 0.18, 0.072, 0.08, 6)
            _octa("red", px + ox, py, pz + 0.24, 0.062, 0.062, 0.065)
            # Small glowing forward warhead lip
            kc.tube("amber", px + ox, py, pz + 0.20, 0.068, 0.025, 6)

    # Head with peaked officer cap, gold insignia & glowing red visor (~2.79m peak)
    hx = lean + 0.06
    kc.part("Head", (hx, 0.0, 2.18))
    # Armored chin & jaw respirator
    kc.loft("skin", [
        (hx + 0.02, 0.0, 2.18, 0.19, 0.19),
        (hx + 0.02, 0.0, 2.38, 0.21, 0.205),
    ], 8)
    _rbox("iron_dark", hx + 0.16, 0.0, 2.26, 0.16, 0.29, 0.14)
    # Full-width glowing red visor
    _rbox("black", hx + 0.17, 0.0, 2.40, 0.14, 0.36, 0.115)
    _rbox("red", hx + 0.24, 0.0, 2.40, 0.042, 0.31, 0.064)
    _rbox("amber", hx + 0.258, 0.0, 2.40, 0.02, 0.20, 0.022)
    # Iconic peaked officer cap
    kc.loft("officer", [
        (hx, 0.0, 2.47, 0.25, 0.25),
        (hx + 0.02, 0.0, 2.66, 0.30, 0.31),
        (hx - 0.04, 0.0, 2.79, 0.28, 0.29),
    ], 8)
    _rbox("crimson", hx, 0.0, 2.52, 0.50, 0.50, 0.085)
    # Glossy peaked forward visor brim
    _rbox("black", hx + 0.25, 0.0, 2.49, 0.24, 0.42, 0.048, ry=0.16)
    # Bold gold front badge insignia
    _octa("gold", hx + 0.29, 0.0, 2.65, 0.048, 0.105, 0.095)

    for sign, side in [(-1, "R"), (1, "L")]:
        _biped_leg(side, "officer", "black", "iron_dark", sign * 0.23,
                   hip_z=1.10, knee_x=0.055, knee_z=0.58,
                   thigh_r=0.19, knee_r=0.155, ankle_r=0.13,
                   boot_w=0.45, boot_d=0.28, sole_h=0.085, boot_h=0.24,
                   sides=6, pad_c="gunmetal", trim_c="gold", boot_x=0.055, strap_c="gold")
        _rbox("crimson", 0.03, sign * (0.23 + 0.16), 0.78, 0.08, 0.036, 0.48)

    # Left arm: armored greatcoat command gauntlet with red holo strip
    ly = 0.54
    kc.part("ArmL", (lean, ly, 2.02))
    _rbox("officer", lean, ly + 0.05, 2.08, 0.42, 0.36, 0.32)
    kc.limb("officer", (lean, ly, 2.02), (0.26, ly * 1.14, 1.54), 0.18, 0.145, 6)
    kc.limb("gunmetal", (0.26, ly * 1.14, 1.54), (0.52, ly * 1.04, 1.46), 0.165, 0.145, 6)
    kc.tube("gold", 0.32, ly * 1.12, 1.52, 0.168, 0.06, 6)
    _rbox("gunmetal", 0.58, ly * 1.02, 1.46, 0.28, 0.26, 0.26)
    _rbox("red", 0.54, ly * 1.14, 1.58, 0.14, 0.045, 0.075)

    # Right arm: armored sleeve + HEAVY RIFLE CANNON welded into ArmR!
    ry = -0.54
    kc.part("ArmR", (lean, ry, 2.02))
    _rbox("officer", lean, ry - 0.05, 2.08, 0.42, 0.36, 0.32)
    kc.limb("officer", (lean, ry, 2.02), (0.24, ry * 1.08, 1.60), 0.18, 0.145, 6)
    kc.limb("gunmetal", (0.24, ry * 1.08, 1.60), (0.56, ry * 0.96, 1.60), 0.165, 0.145, 6)
    kc.tube("gold", 0.29, ry * 1.06, 1.60, 0.168, 0.06, 6)
    _rbox("iron_dark", 0.58, ry * 0.96, 1.60, 0.24, 0.24, 0.24)

    # Heavy rifle cannon extending boldly forward (+X = 0.06 .. 1.46)
    wy = ry * 0.96
    _rbox("gunmetal", 0.58, wy, 1.72, 0.86, 0.24, 0.26)
    _rbox("crimson", 0.62, wy, 1.855, 0.72, 0.18, 0.055)
    _rbox("amber", 0.68, wy - 0.125, 1.73, 0.28, 0.032, 0.068)
    _rbox("amber", 0.68, wy + 0.125, 1.73, 0.28, 0.032, 0.068)
    # Underslung drum magazine
    kc.wheel("coal", "brass", 0.76, wy, 1.48, 0.15, 0.22, sides=6)
    # Heavy cannon barrel, brass cooling collars & flared muzzle brake
    kc.limb("iron_dark", (0.98, wy, 1.72), (1.44, wy, 1.72), 0.088, 0.080, 6)
    for cx in (1.06, 1.20):
        kc.limb("brass", (cx, wy, 1.72), (cx + 0.05, wy, 1.72), 0.105, 0.105, 6)
    _rbox("gunmetal", 1.42, wy, 1.72, 0.14, 0.20, 0.20)
    _rbox("red", 1.495, wy, 1.72, 0.025, 0.10, 0.10)

    return kc.export("boss_coronel", KIT, anim_style="heavy")


# ---------------------------------------------------------------------------
# 13. elite_plate — Static striped amber & black tactical chevron beacon
# ---------------------------------------------------------------------------

def build_elite_plate():
    kc.clear_parts()
    # Single static part "Plate" centered cleanly at (0, 0, 0) — NO animations exported!
    # ~0.75m wide (along Y), ~0.55m tall (along Z). Reads cleanly from front (+X), back (-X) & overhead.
    kc.part("Plate", (0.0, 0.0, 0.0))

    # Central iron_dark spine bracket backing both wings
    _rbox("iron_dark", 0.0, 0.0, -0.02, 0.11, 0.13, 0.42)
    # Slanted chevron wings meeting at apex (0, 0, +0.15)
    for s in (-1, 1):
        # Upper outer amber armor plate
        _rbox("amber", 0.0, s * 0.175, 0.075, 0.10, 0.36, 0.165, rx=-s * 0.56)
        # Bold black diagonal hazard stripe blocks hugging front & back of wing
        for k in (0.075, 0.19, 0.295):
            cz = 0.075 + (0.175 - k) * math.tan(0.56)
            _rbox("black", 0.0, s * k, cz, 0.118, 0.056, 0.178, rx=-s * 0.56)
        # Lower parallel thinner chevron wing for unmistakable elite rank badge look
        _rbox("black", 0.0, s * 0.155, -0.13, 0.088, 0.31, 0.098, rx=-s * 0.56)
        _rbox("amber", 0.0, s * 0.155, -0.13, 0.098, 0.19, 0.058, rx=-s * 0.56)
        # Crisp end-cap plates capping wingtips (~y = ±0.35)
        _rbox("iron_dark", 0.0, s * 0.335, -0.03, 0.11, 0.05, 0.15, rx=-s * 0.56)

    # Central glowing amber apex diamond beacon (visible clearly from 43° overhead!)
    _octa("light", 0.0, 0.0, 0.19, 0.09, 0.09, 0.085)
    _octa("amber", 0.0, 0.0, 0.04, 0.08, 0.10, 0.07)

    return kc.export("elite_plate", KIT, anim_style=None)


# ---------------------------------------------------------------------------
# Entry point
# ---------------------------------------------------------------------------

def build_all():
    return [
        build_crypt_zombie(),
        build_wanderer(),
        build_splitter(),
        build_hound(),
        build_orbiter(),
        build_bomber(),
        build_parasite(),
        build_brute(),
        build_phantom(),
        build_verdugo(),
        build_portador(),
        build_coronel(),
        build_elite_plate(),
    ]


if __name__ == "__main__":
    build_all()
