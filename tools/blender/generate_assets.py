"""VECTORFALL procedural Blender asset generator (Búnker 17, Complejo Hélix, Osario + full gameplay kit).

Run from repository root:
    blender -b --factory-startup --python-exit-code 1 --python tools/blender/generate_assets.py
"""
import json
import math
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
if str(HERE) not in sys.path:
    sys.path.insert(0, str(HERE))

import kit_common as kc  # noqa: E402
from kit_common import box, bevel_box, limb, loft, part, tube, TAU  # noqa: E402
import kit_maps  # noqa: E402
import kit_stations  # noqa: E402
import kit_enemies  # noqa: E402


# ---------------------------------------------------------------------------
# Existing Búnker 17 lab kit (preserved unchanged)
# ---------------------------------------------------------------------------
def floor():
    box("seam", 0, 0, -.076, 2, 2, .12)
    box("concrete", 0, 0, -.05, 1.98, 1.98, .1)
    for i in [-.85, .85]:
        for j in [-.85, .85]:
            tube("slab", i, j, .003, .035, .006, 6)
    box("slab", -.44, .92, .003, .55, .027, .006)


def lane():
    floor()
    for x in [-.89, .89]:
        for y in [-.5, .5]:
            box("amber", x, y, .011, .078, .77, .012)
    box("seam", 0, 0, .01, 1.08, .46, .02)
    for i in range(-5, 6):
        box("iron", i * .091, 0, .027, .046, .414, .022)


def wall():
    box("slab", 0, 0, .68, 2, .38, 1.36)
    box("seam", 0, 0, .15, 2, .45, .30)
    box("iron", 0, 0, 1.39, 2, .42, .09)
    box("amber", 0, -.201, .91, 2, .027, .064)
    for i in [-.86, .86]:
        box("iron", i, 0, .72, .13, .46, 1.44)
        box("steel", i, -.24, 1.21, .06, .02, .1)
    box("coal", 0, -.21, .29, .88, .05, .27)
    for i in range(7):
        box("iron", (i - 3) * .108, -.245, .29, .045, .02, .21)


def gate():
    box("coal", 0, 0, 1.32, 3.98, .52, 2.64)
    for s in [-1, 1]:
        box("iron", s * .86, -.29, 1.19, 1.64, .11, 2.38)
        for i in range(5):
            box("seam", s * .86, -.36, .26 + i * .46, 1.55, .045, .065)
        box("amber", s * .12, -.38, 1.25, .1, .06, 2.35)
        box("steel", s * 1.83, -.03, 1.34, .26, .84, 2.68)
        box("coal", s * 1.83, -.47, 1.42, .27, .12, 1.46)
        for i in range(4):
            box("amber", s * 1.83, -.54, .9 + i * .33, .235, .04, .16)
        box("red", s * 1.37, -.34, 2.54, .64, .14, .12)
    box("black", 0, -.39, 1.12, .66, .17, .55)
    box("red", 0, -.49, 1.18, .36, .04, .068)
    for x in [-.49, .49]:
        box("red", x, 0, 2.69, .55, .22, .11)


def crate():
    box("moss", 0, 0, .54, 1.36, 1.36, 1.08)
    box("olive", 0, 0, 1.08, 1.42, 1.42, .14)
    for s in [-1, 1]:
        box("iron", s * .49, 0, .60, .115, 1.45, 1.2)
        box("amber", s * .49, 0, 1.204, .116, .42, .018)
        box("coal", 0, s * .69, .75, .49, .05, .14)
        box("steel", 0, s * .72, .76, .32, .035, .035)
        box("seam", 0, 0, .52 + s * .37, 1.44, 1.44, .095)
    for i in range(3):
        box("sage", 0, (i - 1) * .18, 1.16, .52, .06, .02)


def barrel():
    tube("rag", 0, 0, .52, .40, 1.04, 14)
    for z in [.06, .30, .78, 1.03]:
        tube("coal", 0, 0, z, .42, .065, 14)
    tube("iron", 0, 0, 1.07, .37, .025, 14)
    tube("steel", .22, 0, 1.10, .067, .05, 8)
    tube("amber", 0, 0, .55, .406, .19, 14)


def terminal():
    box("coal", 0, 0, .20, 1.33, .79, .4)
    box("olive", 0, 0, .89, 1.20, .68, 1.34)
    box("iron", 0, 0, 1.6, 1.34, .81, .19)
    box("black", 0, -.38, 1.23, .99, .08, .54)
    box("blue", 0, -.435, 1.23, .89, .036, .43)
    for i in range(3):
        box("coal", .18 * (i - 1), -.46, 1.23, .095, .03, .29)
    box("coal", 0, -.37, .52, .92, .10, .39)
    box("amber", 0, -.44, .67, .78, .08, .06)
    box("steel", 0, -.46, .39, .94, .33, .06)
    box("amber", 0, 0, 1.71, 1, .13, .035)
    box("amber", 0, 0, 1.71, .13, .61, .036)


def actor(zombie):
    cloth = "rag" if zombie else "olive"
    pants = "denim" if zombie else "moss"
    flesh = "dead" if zombie else "skin"
    lean = .18 if zombie else .035
    part("Torso", (0, 0, .87))
    loft(cloth, [(0, 0, .77, .17, .21), (0, 0, 1.02, .16, .20),
                 (lean, 0, 1.38, .22, .31), (lean, 0, 1.55, .16, .24)], 10)
    tube("coal", 0, 0, .9, .214, .105)
    limb(flesh, (lean, 0, 1.46), (lean + .06, 0, 1.68), .118, .115)
    if zombie:
        for i in range(3):
            box("bone", lean + .188, .05, 1.22 + i * .071, .05, .20 - i * .028, .028)
        box("blood", lean, -.23, 1.45, .29, .12, .17)
        limb("blood", (.03, .17, .99), (.05, .2, .77), .08, .04)
    else:
        loft("moss", [(0, 0, 1, .205, .22), (.03, 0, 1.36, .246, .32), (.03, 0, 1.5, .205, .29)], square=True)
        box("olive", -.217, 0, 1.257, .18, .43, .475)
        box("coal", -.235, 0, 1.41, .2, .42, .06)
        for i in [-1, 0, 1]:
            box("sage", .232, i * .145, 1.13, .098, .126, .21)
            box("coal", .277, i * .145, 1.17, .03, .128, .036)
        box("amber", -.318, 0, 1.32, .014, .235, .06)

    x = lean + (.16 if zombie else .04)
    part("Head", (x, 0, 1.54))
    loft(flesh, [(x + .035, 0, 1.52, .118, .092), (x, 0, 1.65, .18, .158),
                 (x, 0, 1.83, .166, .155), (x - .02, 0, 1.90, .12, .12)], 10)
    if zombie:
        box("blood", x + .158, 0, 1.592, .058, .19, .076)
        for s in [-1, 1]:
            box("coal", x + .15, s * .075, 1.734, .052, .09, .078)
            box("red", x + .18, s * .075, 1.735, .033, .066, .042)
        box("blood", x - .06, -.045, 1.891, .12, .14, .06)
    else:
        box("coal", x + .105, 0, 1.63, .19, .29, .168)
        box("black", x + .16, 0, 1.746, .128, .379, .135)
        box("amber", x + .229, 0, 1.75, .024, .299, .075)
        loft("olive", [(x, 0, 1.79, .235, .226), (x, 0, 1.91, .222, .207),
                       (x, 0, 2, .136, .134)], 12)
        tube("ivory", x, 0, 1.85, .236, .055)
        box("ivory", x, 0, 2.006, .25, .061, .018)
        box("moss", x + .17, 0, 1.831, .25, .39, .04)
        for s in [-1, 1]:
            box("coal", x, s * .196, 1.723, .16, .086, .2)

    for sign, side in [(-1, "R"), (1, "L")]:
        y = sign * .139
        part("Leg" + side, (0, y, .855))
        knee = (.078, y, .48)
        limb(pants, (0, y, .868), knee, .132, .107)
        limb(pants, knee, (-.025, y, .143), .103, .079)
        box("coal", .035, y, .104, .33, .205, .195)
        box("black", .039, y, .041, .356, .213, .072)
        if not zombie:
            box("iron", .15, y, .467, .093, .149, .174)
            box("leather", 0, y, .256, .20, .205, .069)
        y = sign * .30
        shoulder = (lean, y, 1.424)
        part("Arm" + side, shoulder)
        if zombie:
            elbow = (.48, y * 1.16, 1.26 + sign * .094)
            wrist = (.80, y, 1.33 + sign * .115)
        else:
            elbow = (.028 if sign < 0 else .19, y * 1.17, 1.182)
            wrist = (.344 if sign < 0 else .59, -.094, 1.338)
        limb(cloth, shoulder, elbow, .132, .088)
        limb(flesh if zombie else "sage", elbow, wrist, .091, .062)
        box(flesh if zombie else "coal", *wrist, .15, .13, .142)
        if zombie:
            for j in [-1, 1]:
                limb("dead", wrist, (.963, y + j * .052, wrist[2] - .067), .043, .022)
        else:
            tube("olive", lean, y, 1.433, .148, .156, 8)
            tube("ivory", lean, y, 1.445, .152, .052, 8)
    if not zombie:
        part("Rifle", (.14, -.095, 1.444))
        box("coal", .423, -.094, 1.427, .706, .144, .146)
        box("black", .395, -.094, 1.538, .184, .087, .087)
        box("iron", .478, -.094, 1.535, .034, .094, .1)
        box("black", .498, -.094, 1.282, .097, .097, .183)
        limb("iron", (.74, -.094, 1.44), (1, -.094, 1.44), .045, .038)
        box("amber", .693, -.094, 1.434, .064, .15, .15)
        box("coal", .974, -.094, 1.44, .113, .108, .107)


# ---------------------------------------------------------------------------
# Existing Complejo Hélix lab kit (preserved unchanged)
# ---------------------------------------------------------------------------
def helix_floor():
    box("lab_deep", 0, 0, -.09, 2.0, 2.0, .14)
    for sx in [-1, 1]:
        for sy in [-1, 1]:
            bevel_box("lab_tile" if (sx * sy > 0) else "lab_panel",
                      sx * .485, sy * .485, -.042, .94, .94, .095, .022)
            tube("lab_dark", sx * .84, sy * .84, .006, .032, .008, 6)
    box("lab_dark", 0, 0, -.018, .54, .54, .048)
    bevel_box("lab_slate", 0, 0, -.004, .44, .44, .024, .01)
    box("cyan_dark", 0, 0, .009, .30, .04, .008)
    box("lab_slate", -.48, .93, .005, .34, .03, .008)
    box("lab_slate", .48, -.93, .005, .34, .03, .008)


def helix_lane():
    box("lab_deep", 0, 0, -.09, 2.0, 2.0, .14)
    for sx in [-1, 1]:
        bevel_box("lab_panel", sx * .68, 0, -.042, .58, 1.94, .096, .024)
        box("cyan_dark", sx * .89, 0, .008, .085, 1.76, .012)
        for sy in [-.54, .54]:
            box("cyan", sx * .89, sy, .014, .055, .62, .012)
    box("lab_dark", 0, 0, -.04, .74, 1.94, .08)
    box("cyan_mid", 0, 0, -.006, .16, 1.88, .016)
    for i in range(-6, 7):
        box("lab_grate", 0, i * .145, .01, .68, .055, .022)
    for sx in [-.34, .34]:
        box("lab_slate", sx, 0, .012, .055, 1.92, .024)


def helix_wall():
    bevel_box("lab_dark", 0, 0, .20, 2.0, .58, .40, .05)
    box("lab_slate", 0, .02, 1.24, 2.0, .44, 2.08)
    bevel_box("lab_white", 0, -.18, .82, 1.62, .12, .78, .035)
    bevel_box("lab_panel", 0, -.18, 1.78, 1.62, .12, .74, .035)
    box("lab_deep", 0, -.20, 1.31, 1.68, .10, .16)
    box("cyan", 0, -.235, 1.31, 1.56, .04, .068)
    for sx in [-.87, .87]:
        bevel_box("lab_dark", sx, -.04, 1.26, .24, .60, 2.36, .04)
        bevel_box("lab_slate", sx, -.28, 1.31, .14, .14, 1.78, .025)
        box("cyan_mid", sx, -.355, 1.98, .07, .025, .18)
        box("warn", sx, -.355, .64, .07, .025, .08)
    box("lab_deep", 0, -.25, .28, .92, .10, .24)
    for i in range(-3, 4):
        box("lab_slate", i * .115, -.295, .28, .048, .03, .17)
    bevel_box("lab_dark", 0, 0, 2.36, 2.02, .62, .22, .045)
    box("lab_panel", 0, -.04, 2.48, 1.84, .44, .06)


def helix_gate():
    box("lab_deep", 0, .04, 1.50, 3.98, .64, 3.00)
    for sx in [-1, 1]:
        bevel_box("lab_dark", sx * 1.80, -.02, 1.52, .38, .92, 3.04, .05)
        bevel_box("lab_panel", sx * 1.80, -.36, 1.54, .26, .24, 2.48, .035)
        for i in range(4):
            box("cyan", sx * 1.80, -.49, .80 + i * .46, .14, .035, .16)
        bevel_box("lab_slate", sx * .86, -.24, 1.32, 1.62, .18, 2.58, .04)
        bevel_box("lab_white", sx * .86, -.33, 1.86, 1.38, .08, .88, .03)
        bevel_box("lab_panel", sx * .86, -.33, .74, 1.38, .08, .94, .03)
        box("lab_deep", sx * .86, -.37, 1.88, .86, .04, .26)
        box("cyan", sx * .86, -.39, 1.88, .76, .025, .16)
        box("lab_dark", sx * .11, -.36, 1.32, .12, .10, 2.52)
        box("cyan_mid", sx * .11, -.415, 1.32, .045, .025, 2.20)
        bevel_box("lab_dark", sx * 1.18, -.32, 2.86, .88, .30, .26, .035)
        box("alarm", sx * 1.18, -.47, 2.86, .70, .06, .12)
    bevel_box("lab_dark", 0, -.39, 1.34, .68, .22, .62, .04)
    box("alarm", 0, -.51, 1.44, .38, .04, .09)
    box("cyan", 0, -.51, 1.24, .30, .04, .08)
    bevel_box("lab_dark", 0, -.02, 2.96, 4.02, .88, .32, .05)
    for sx in [-.56, .56]:
        bevel_box("alarm", sx, -.12, 3.16, .62, .26, .14, .025)


def helix_capsule():
    loft("lab_dark", [(0, 0, 0.0, .68, .68), (0, 0, .14, .68, .68), (0, 0, .24, .60, .60), (0, 0, .42, .56, .56)], 8)
    loft("lab_panel", [(0, 0, .42, .56, .56), (0, 0, .50, .52, .52)], 8)
    tube("cyan", 0, 0, .53, .47, .06, 12)
    loft("cyan_dark", [(0, 0, .56, .43, .43), (0, 0, 1.88, .43, .43)], 12)
    loft("cyan_mid", [(0, 0, .62, .445, .445), (0, 0, 1.82, .445, .445)], 12)
    for z in [.92, 1.22, 1.52]:
        tube("ice", 0, 0, z, .455, .045, 12)
    tube("bio_glow", 0, 0, 1.22, .452, .38, 10)
    for i in range(4):
        ang = math.radians(45 + i * 90)
        rx, ry = math.cos(ang) * .51, math.sin(ang) * .51
        bevel_box("lab_slate", rx, ry, 1.20, .16, .16, 1.46, .03)
        box("lab_white", rx * 1.07, ry * 1.07, 1.20, .07, .07, 1.18)
    bevel_box("lab_deep", 0, -.58, .26, .48, .12, .26, .02)
    box("cyan", -.08, -.645, .28, .18, .025, .09)
    box("alarm", .13, -.645, .28, .08, .025, .09)
    tube("cyan", 0, 0, 1.91, .47, .06, 12)
    loft("lab_panel", [(0, 0, 1.94, .56, .56), (0, 0, 2.08, .62, .62)], 8)
    loft("lab_dark", [(0, 0, 2.08, .62, .62), (0, 0, 2.26, .54, .54), (0, 0, 2.34, .40, .40)], 8)
    tube("cyan", 0, 0, 2.36, .24, .05, 10)
    tube("alarm", .26, -.26, 2.30, .055, .08, 8)


def helix_console():
    bevel_box("lab_dark", 0, 0, .16, 1.52, .92, .32, .04)
    bevel_box("lab_white", -.10, .04, .66, 1.22, .76, .72, .04)
    bevel_box("lab_slate", -.10, -.34, .64, 1.04, .08, .54, .02)
    bevel_box("lab_panel", -.10, -.32, 1.04, 1.24, .42, .12, .03)
    box("lab_deep", -.12, -.38, 1.11, .92, .22, .03)
    for i in range(-3, 4):
        box("cyan" if i != 3 else "warn", -.12 + i * .12, -.38, 1.13, .07, .12, .02)
    bevel_box("lab_dark", -.10, .14, 1.44, 1.26, .54, .62, .045)
    box("lab_deep", -.10, -.14, 1.44, 1.10, .08, .46)
    box("cyan", -.10, -.185, 1.44, .98, .03, .36)
    for i, h in enumerate([.16, .26, .20, .30, .14]):
        box("ice" if i != 3 else "warn", -.42 + i * .16, -.205, 1.30 + h / 2, .08, .02, h)
    bevel_box("lab_panel", -.10, .16, 1.78, 1.18, .44, .10, .025)
    box("cyan_mid", -.10, -.06, 1.78, .66, .03, .035)
    bevel_box("lab_slate", .62, .06, .88, .28, .72, 1.16, .035)
    for z in [.56, .88, 1.20]:
        box("lab_deep", .62, -.30, z, .18, .04, .18)
        box("cyan" if z != 1.20 else "alarm", .62, -.325, z, .12, .025, .09)


def helix_purge():
    loft("lab_dark", [(0, 0, 0.0, .72, .72), (0, 0, .16, .72, .72), (0, 0, .30, .62, .62)], 8)
    loft("lab_panel", [(0, 0, .30, .62, .62), (0, 0, .44, .54, .54)], 8)
    for i in range(4):
        ang = math.radians(i * 90)
        bx, by = math.cos(ang) * .62, math.sin(ang) * .62
        box("warn" if i % 2 == 0 else "cyan", bx, by, .14, .28 if i % 2 else .12, .12 if i % 2 else .28, .09)
    tube("cyan_mid", 0, 0, 1.08, .36, 1.26, 12)
    tube("ice", 0, 0, 1.08, .375, .44, 12)
    tube("cyan", 0, 0, 1.08, .385, .14, 12)
    for i in range(6):
        ang = i * TAU / 6
        fx, fy = math.cos(ang) * .42, math.sin(ang) * .42
        bevel_box("lab_slate", fx, fy, 1.08, .12, .12, 1.16, .02)
    bevel_box("lab_dark", 0, -.56, .84, .52, .22, .62, .035)
    box("cyan", 0, -.675, .96, .34, .03, .18)
    box("warn", 0, -.675, .72, .28, .04, .09)
    loft("lab_white", [(0, 0, 1.66, .52, .52), (0, 0, 1.84, .58, .58)], 8)
    loft("lab_dark", [(0, 0, 1.84, .58, .58), (0, 0, 2.02, .44, .44)], 8)
    for i in range(4):
        ang = math.radians(45 + i * 90)
        nx, ny = math.cos(ang) * .56, math.sin(ang) * .56
        bevel_box("lab_slate", nx, ny, 1.76, .20, .20, .18, .03)
        tube("ice", nx * 1.12, ny * 1.12, 1.76, .06, .08, 8)
    tube("cyan", 0, 0, 2.08, .34, .08, 12)
    tube("ice", 0, 0, 2.16, .18, .10, 10)


def helix_crate():
    bevel_box("lab_white", 0, 0, .52, 1.24, 1.24, .98, .05)
    bevel_box("lab_panel", 0, 0, 1.04, 1.28, 1.28, .14, .035)
    for sx in [-.54, .54]:
        for sy in [-.54, .54]:
            bevel_box("lab_dark", sx, sy, .54, .22, .22, 1.08, .03)
    for s in [-1, 1]:
        box("lab_slate", s * .42, 0, .56, .11, 1.30, 1.04)
        box("cyan", s * .42, 0, 1.125, .12, .44, .022)
        box("lab_dark", 0, s * .63, .68, .44, .06, .16)
        box("cyan_mid", 0, s * .665, .68, .28, .025, .05)
    box("cyan", 0, 0, 1.12, .44, .11, .022)
    box("cyan", 0, 0, 1.121, .11, .44, .024)


def helix_zombie():
    lean = .20
    part("Torso", (0, 0, .88))
    loft("scrubs", [(0, 0, .78, .18, .22), (0, 0, 1.04, .17, .21),
                    (lean, 0, 1.42, .23, .32), (lean, 0, 1.60, .17, .25)], 10)
    loft("coat", [(-.04, 0, .62, .22, .27), (-.02, 0, .96, .21, .26),
                  (lean - .02, 0, 1.40, .25, .34), (lean - .02, 0, 1.56, .19, .27)], 10)
    tube("lab_dark", 0, 0, .92, .225, .09, 10)
    box("cyan", lean + .21, -.11, 1.30, .04, .09, .14)
    box("blood", lean + .21, .08, 1.22, .06, .18, .22)
    box("bio_glow", lean + .23, .08, 1.24, .045, .10, .12)
    box("blood", -.10, -.21, .76, .14, .12, .28)
    limb("mutated", (lean, 0, 1.50), (lean + .08, 0, 1.72), .12, .115)

    x = lean + .17
    part("Head", (x, 0, 1.58))
    loft("mutated", [(x + .03, 0, 1.56, .12, .095), (x, 0, 1.70, .185, .165),
                     (x, 0, 1.88, .17, .16), (x - .02, 0, 1.96, .125, .125)], 10)
    tube("lab_dark", x, 0, 1.78, .185, .06, 10)
    for s in [-1, 1]:
        box("lab_dark", x + .155, s * .078, 1.78, .055, .10, .088)
        box("cyan" if s > 0 else "alarm", x + .185, s * .078, 1.78, .035, .072, .052)
    box("blood", x + .16, 0, 1.63, .055, .18, .075)
    box("bio_glow", x - .05, .06, 1.94, .11, .11, .055)

    for sign, side in [(-1, "R"), (1, "L")]:
        y = sign * .142
        part("Leg" + side, (0, y, .87))
        knee = (.08, y, .49)
        limb("scrubs", (0, y, .88), knee, .136, .11)
        limb("scrubs", knee, (-.025, y, .145), .106, .082)
        box("lab_dark", .035, y, .105, .34, .21, .20)
        box("lab_deep", .04, y, .042, .365, .218, .074)
        y = sign * .315
        shoulder = (lean, y, 1.46)
        part("Arm" + side, shoulder)
        elbow = (.50, y * 1.14, 1.29 + sign * .10)
        wrist = (.84, y * .98, 1.37 + sign * .12)
        limb("coat", shoulder, elbow, .138, .094)
        limb("mutated", elbow, wrist, .094, .066)
        box("mutated", *wrist, .155, .135, .145)
        for j in [-1, 1]:
            limb("bio_glow" if j > 0 else "mutated", wrist, (1.01, y + j * .055, wrist[2] - .065), .045, .022)


def main():
    manifest = []
    # 1. Existing Búnker 17 lab kit
    for build in [floor, lane, wall, gate, crate, barrel, terminal]:
        kc.clear_parts()
        part(build.__name__)
        build()
        manifest.append(kc.export(build.__name__, "bunker"))
    for name in ["ceniza", "zombie"]:
        kc.clear_parts()
        actor(name == "zombie")
        manifest.append(kc.export(name, "bunker", "zombie" if name == "zombie" else "hero"))

    # 2. Existing Complejo Hélix lab kit
    for build in [helix_floor, helix_lane, helix_wall, helix_gate, helix_capsule,
                  helix_console, helix_purge, helix_crate]:
        kc.clear_parts()
        part(build.__name__)
        build()
        manifest.append(kc.export(build.__name__, "helix"))
    kc.clear_parts()
    helix_zombie()
    manifest.append(kc.export("helix_zombie", "helix", "zombie"))

    # 3. Full-game procedural kits (all 3 maps, stations, arsenal, enemies & bosses)
    manifest.extend(kit_maps.build_all())
    manifest.extend(kit_stations.build_all())
    manifest.extend(kit_enemies.build_all())

    manifest_path = HERE / "asset_manifest.json"
    manifest_path.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n")
    total_tris = sum(x["triangles"] for x in manifest)
    total_bytes = sum(x["bytes"] for x in manifest)
    print(f"Generated {len(manifest)} GLBs: {total_tris} triangles, {total_bytes} bytes")


if __name__ == "__main__":
    main()
