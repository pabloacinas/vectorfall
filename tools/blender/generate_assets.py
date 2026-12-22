"""Bunker 17. Run with Blender 4.3 --background --factory-startup."""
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
    concrete="646861", slab="51554f", seam="373c38", coal="1c2326",
    iron="424d51", steel="899491", ivory="ece7cf", amber="ffb62b",
    light="ffe39a", red="ff3421", olive="576241", sage="879260",
    moss="333e32", leather="744a34", skin="ba9473", blue="52dad4",
    dead="9ea472", blood="912e25", rag="9c482d", denim="30434c",
    bone="d7c892", black="10161b",
    lab_white="dce8f0", lab_panel="a4bac8", lab_slate="4e6374",
    lab_dark="22303c", lab_deep="131c24", lab_tile="7f96a6",
    lab_grate="2d3d4a", cyan="2ce8ff", cyan_mid="1aa2c4",
    cyan_dark="0d566e", ice="c4f8ff", alarm="ff382e",
    warn="ff9e2c", scrubs="235869", coat="d1dde5",
    mutated="7ec9b8", bio_glow="4cffd2")
RGB = {key: bytes(round(255*(v/255)**2.2) for v in bytes.fromhex(value)) for key, value in PALETTE.items()}
TAU = math.tau
parts = {}


def part(name, pivot=(0, 0, 0)):
    global verts, faces, colors
    verts, faces, colors = [], [], []
    parts[name] = (Vector(pivot), verts, faces, colors)


def loft(color, levels, sides=8, square=False):
    """Planar rings (x,y,z,half-width,half-depth). Chamfered corners on crates."""
    base = len(verts)
    outline = [(-.86,-1),(.86,-1),(1,-.86),(1,.86),(.86,1),(-.86,1),(-1,.86),(-1,-.86)]
    if not square:
        outline = [(math.cos(i*TAU/sides), math.sin(i*TAU/sides)) for i in range(sides)]
    for x,y,z,a,b in levels:
        verts.extend((x+u*a,y+v*b,z) for u,v in outline)
    faces.append(tuple(reversed(range(base,base+sides))))
    for j in range(len(levels)-1):
        for i in range(sides):
            a = base+j*sides+i
            b = base+j*sides+(i+1)%sides
            faces.append((a,b,b+sides,a+sides))
    faces.append(tuple(range(len(verts)-sides,len(verts))))
    colors.extend([color]*(2+sides*(len(levels)-1)))


def box(c,x,y,z,w,d,h):
    loft(c,[(x,y,z-h/2,w/2,d/2),(x,y,z+h/2,w/2,d/2)],square=True)


def tube(c,x,y,z,r,h,n=12):
    loft(c,[(x,y,z-h/2,r,r),(x,y,z+h/2,r,r)],n)


def limb(c,a,b,r,t):
    # A tapered octagonal segment with its local axis along the two joints.
    axis = (Vector(b)-Vector(a)).normalized()
    u = axis.orthogonal().normalized()
    v = axis.cross(u)
    base = len(verts)
    for o,radius in [(a,r),(b,t)]:
        for i in range(8):
            verts.append(tuple(Vector(o)+radius*(math.cos(i*TAU/8)*u+math.sin(i*TAU/8)*v)))
    faces.extend([tuple(reversed(range(base,base+8))),tuple(range(base+8,base+16))])
    for i in range(8):
        p,q = base+i,base+(i+1)%8
        faces.append((p,q,q+8,p+8))
    colors.extend([c]*10)


def floor():
    box("seam",0,0,-.076,2,2,.12)
    box("concrete",0,0,-.05,1.98,1.98,.1)
    for i in [-.85,.85]:
        for j in [-.85,.85]:
            tube("slab",i,j,.003,.035,.006,6)
    box("slab",-.44,.92,.003,.55,.027,.006)


def lane():
    floor()
    for x in [-.89,.89]:
        for y in [-.5,.5]:
            box("amber",x,y,.011,.078,.77,.012)
    box("seam",0,0,.01,1.08,.46,.02)
    for i in range(-5,6):
        box("iron",i*.091,0,.027,.046,.414,.022)


def wall():
    box("slab",0,0,.68,2,.38,1.36)
    box("seam",0,0,.15,2,.45,.30)
    box("iron",0,0,1.39,2,.42,.09)
    box("amber",0,-.201,.91,2,.027,.064)
    for i in [-.86,.86]:
        box("iron",i,0,.72,.13,.46,1.44)
        box("steel",i,-.24,1.21,.06,.02,.1)
    box("coal",0,-.21,.29,.88,.05,.27)
    for i in range(7):
        box("iron",(i-3)*.108,-.245,.29,.045,.02,.21)


def gate():
    box("coal",0,0,1.32,3.98,.52,2.64)
    for s in [-1,1]:
        box("iron",s*.86,-.29,1.19,1.64,.11,2.38)
        for i in range(5):
            box("seam",s*.86,-.36,.26+i*.46,1.55,.045,.065)
        box("amber",s*.12,-.38,1.25,.1,.06,2.35)
        box("steel",s*1.83,-.03,1.34,.26,.84,2.68)
        box("coal",s*1.83,-.47,1.42,.27,.12,1.46)
        for i in range(4):
            box("amber",s*1.83,-.54,.9+i*.33,.235,.04,.16)
        box("red",s*1.37,-.34,2.54,.64,.14,.12)
    box("black",0,-.39,1.12,.66,.17,.55)
    box("red",0,-.49,1.18,.36,.04,.068)
    for x in [-.49,.49]:
        box("red",x,0,2.69,.55,.22,.11)


def crate():
    box("moss",0,0,.54,1.36,1.36,1.08)
    box("olive",0,0,1.08,1.42,1.42,.14)
    for s in [-1,1]:
        box("iron",s*.49,0,.60,.115,1.45,1.2)
        box("amber",s*.49,0,1.204,.116,.42,.018)
        box("coal",0,s*.69,.75,.49,.05,.14)
        box("steel",0,s*.72,.76,.32,.035,.035)
        box("seam",0,0,.52+s*.37,1.44,1.44,.095)
    for i in range(3):
        box("sage",0,(i-1)*.18,1.16,.52,.06,.02)


def barrel():
    tube("rag",0,0,.52,.40,1.04,14)
    for z in [.06,.30,.78,1.03]:
        tube("coal",0,0,z,.42,.065,14)
    tube("iron",0,0,1.07,.37,.025,14)
    tube("steel",.22,0,1.10,.067,.05,8)
    tube("amber",0,0,.55,.406,.19,14)


def terminal():
    box("coal",0,0,.20,1.33,.79,.4)
    box("olive",0,0,.89,1.20,.68,1.34)
    box("iron",0,0,1.6,1.34,.81,.19)
    box("black",0,-.38,1.23,.99,.08,.54)
    box("blue",0,-.435,1.23,.89,.036,.43)
    for i in range(3):
        box("coal",.18*(i-1),-.46,1.23,.095,.03,.29)
    box("coal",0,-.37,.52,.92,.10,.39)
    box("amber",0,-.44,.67,.78,.08,.06)
    box("steel",0,-.46,.39,.94,.33,.06)
    box("amber",0,0,1.71,1,.13,.035)
    box("amber",0,0,1.71,.13,.61,.036)


def actor(zombie):
    cloth = "rag" if zombie else "olive"
    pants = "denim" if zombie else "moss"
    flesh = "dead" if zombie else "skin"
    lean = .18 if zombie else .035
    part("Torso",(0,0,.87))
    loft(cloth,[(0,0,.77,.17,.21),(0,0,1.02,.16,.20),
                (lean,0,1.38,.22,.31),(lean,0,1.55,.16,.24)],10)
    tube("coal",0,0,.9,.214,.105)
    limb(flesh,(lean,0,1.46),(lean+.06,0,1.68),.118,.115)
    if zombie:
        for i in range(3):
            box("bone",lean+.188,.05,1.22+i*.071,.05,.20-i*.028,.028)
        box("blood",lean,-.23,1.45,.29,.12,.17)
        limb("blood",(.03,.17,.99),(.05,.2,.77),.08,.04)
    else:
        loft("moss",[(0,0,1,.205,.22),(.03,0,1.36,.246,.32),(.03,0,1.5,.205,.29)],square=True)
        box("olive",-.217,0,1.257,.18,.43,.475)
        box("coal",-.235,0,1.41,.2,.42,.06)
        for i in [-1,0,1]:
            box("sage",.232,i*.145,1.13,.098,.126,.21)
            box("coal",.277,i*.145,1.17,.03,.128,.036)
        box("amber",-.318,0,1.32,.014,.235,.06)

    x = lean + (.16 if zombie else .04)
    part("Head",(x,0,1.54))
    loft(flesh,[(x+.035,0,1.52,.118,.092),(x,0,1.65,.18,.158),
                (x,0,1.83,.166,.155),(x-.02,0,1.90,.12,.12)],10)
    if zombie:
        box("blood",x+.158,0,1.592,.058,.19,.076)
        for s in [-1,1]:
            box("coal",x+.15,s*.075,1.734,.052,.09,.078)
            box("red",x+.18,s*.075,1.735,.033,.066,.042)
        box("blood",x-.06,-.045,1.891,.12,.14,.06)
    else:
        box("coal",x+.105,0,1.63,.19,.29,.168)
        box("black",x+.16,0,1.746,.128,.379,.135)
        box("amber",x+.229,0,1.75,.024,.299,.075)
        loft("olive",[(x,0,1.79,.235,.226),(x,0,1.91,.222,.207),
                      (x,0,2,.136,.134)],12)
        tube("ivory",x,0,1.85,.236,.055)
        box("ivory",x,0,2.006,.25,.061,.018)
        box("moss",x+.17,0,1.831,.25,.39,.04)
        for s in [-1,1]:
            box("coal",x,s*.196,1.723,.16,.086,.2)

    for sign,side in [(-1,"R"),(1,"L")]:
        y = sign*.139
        part("Leg"+side,(0,y,.855))
        knee = (.078,y,.48)
        limb(pants,(0,y,.868),knee,.132,.107)
        limb(pants,knee,(-.025,y,.143),.103,.079)
        box("coal",.035,y,.104,.33,.205,.195)
        box("black",.039,y,.041,.356,.213,.072)
        if not zombie:
            box("iron",.15,y,.467,.093,.149,.174)
            box("leather",0,y,.256,.20,.205,.069)
        y = sign*.30
        shoulder = (lean,y,1.424)
        part("Arm"+side,shoulder)
        if zombie:
            elbow = (.48,y*1.16,1.26+sign*.094)
            wrist = (.80,y,1.33+sign*.115)
        else:
            elbow = (.028 if sign<0 else .19,y*1.17,1.182)
            wrist = (.344 if sign<0 else .59,-.094,1.338)
        limb(cloth,shoulder,elbow,.132,.088)
        limb(flesh if zombie else "sage",elbow,wrist,.091,.062)
        box(flesh if zombie else "coal",*wrist,.15,.13,.142)
        if zombie:
            for j in [-1,1]:
                limb("dead",wrist,(.963,y+j*.052,wrist[2]-.067),.043,.022)
        else:
            tube("olive",lean,y,1.433,.148,.156,8)
            tube("ivory",lean,y,1.445,.152,.052,8)
    if not zombie:
        part("Rifle",(.14,-.095,1.444))
        box("coal",.423,-.094,1.427,.706,.144,.146)
        box("black",.395,-.094,1.538,.184,.087,.087)
        box("iron",.478,-.094,1.535,.034,.094,.1)
        box("black",.498,-.094,1.282,.097,.097,.183)
        limb("iron",(.74,-.094,1.44),(1,-.094,1.44),.045,.038)
        box("amber",.693,-.094,1.434,.064,.15,.15)
        box("coal",.974,-.094,1.44,.113,.108,.107)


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


def helix_floor():
    # Recessed dark containment subfloor with multi-panel clinical tiles, corner fasteners and drainage strip.
    box("lab_deep", 0, 0, -.09, 2.0, 2.0, .14)
    # Four beveled clinical ceramic sub-tiles with visible expansion seams
    for sx in [-1, 1]:
        for sy in [-1, 1]:
            bevel_box("lab_tile" if (sx * sy > 0) else "lab_panel",
                      sx * .485, sy * .485, -.042, .94, .94, .095, .022)
            tube("lab_dark", sx * .84, sy * .84, .006, .032, .008, 6)
    # Recessed central inspection hatch & steel rim
    box("lab_dark", 0, 0, -.018, .54, .54, .048)
    bevel_box("lab_slate", 0, 0, -.004, .44, .44, .024, .01)
    box("cyan_dark", 0, 0, .009, .30, .04, .008)
    # Subtle technical alignment ticks along edges
    box("lab_slate", -.48, .93, .005, .34, .03, .008)
    box("lab_slate", .48, -.93, .005, .34, .03, .008)


def helix_lane():
    # Biocontainment corridor tile with recessed conduit trench, glowing cyan coolant rails and steel grate slats.
    box("lab_deep", 0, 0, -.09, 2.0, 2.0, .14)
    for sx in [-1, 1]:
        bevel_box("lab_panel", sx * .68, 0, -.042, .58, 1.94, .096, .024)
        # Cyan clinical guidance strips along corridor borders
        box("cyan_dark", sx * .89, 0, .008, .085, 1.76, .012)
        for sy in [-.54, .54]:
            box("cyan", sx * .89, sy, .014, .055, .62, .012)
    # Central recessed grate trench with glowing cryo conduit underneath
    box("lab_dark", 0, 0, -.04, .74, 1.94, .08)
    box("cyan_mid", 0, 0, -.006, .16, 1.88, .016)
    for i in range(-6, 7):
        box("lab_grate", 0, i * .145, .01, .68, .055, .022)
    for sx in [-.34, .34]:
        box("lab_slate", sx, 0, .012, .055, 1.92, .024)


def helix_wall():
    # Tall 2.45m clinical bulkhead wall with heavy plinth, layered chamfered panels, buttress columns, cyan LED strip and cornice.
    # Heavy armored baseboard / plinth
    bevel_box("lab_dark", 0, 0, .20, 2.0, .58, .40, .05)
    # Main tall structural core
    box("lab_slate", 0, .02, 1.24, 2.0, .44, 2.08)
    # Layered clinical ceramic front panels (upper & lower)
    bevel_box("lab_white", 0, -.18, .82, 1.62, .12, .78, .035)
    bevel_box("lab_panel", 0, -.18, 1.78, 1.62, .12, .74, .035)
    # Recessed horizontal cyan containment light channel between panels
    box("lab_deep", 0, -.20, 1.31, 1.68, .10, .16)
    box("cyan", 0, -.235, 1.31, 1.56, .04, .068)
    # Vertical armored structural buttress columns on both sides
    for sx in [-.87, .87]:
        bevel_box("lab_dark", sx, -.04, 1.26, .24, .60, 2.36, .04)
        bevel_box("lab_slate", sx, -.28, 1.31, .14, .14, 1.78, .025)
        box("cyan_mid", sx, -.355, 1.98, .07, .025, .18)
        box("warn", sx, -.355, .64, .07, .025, .08)
    # Lower recessed filtration intake grille
    box("lab_deep", 0, -.25, .28, .92, .10, .24)
    for i in range(-3, 4):
        box("lab_slate", i * .115, -.295, .28, .048, .03, .17)
    # Heavy stepped top cornice / crown (remate)
    bevel_box("lab_dark", 0, 0, 2.36, 2.02, .62, .22, .045)
    box("lab_panel", 0, -.04, 2.48, 1.84, .44, .06)


def helix_gate():
    # Tall 3.10m biocontainment airlock bulkhead with stepped pillars, split armored blast doors, cyan viewport slits and red/amber alarm header.
    # Outer containment frame & backing
    box("lab_deep", 0, .04, 1.50, 3.98, .64, 3.00)
    for sx in [-1, 1]:
        # Heavy stepped side jamb pillars
        bevel_box("lab_dark", sx * 1.80, -.02, 1.52, .38, .92, 3.04, .05)
        bevel_box("lab_panel", sx * 1.80, -.36, 1.54, .26, .24, 2.48, .035)
        for i in range(4):
            box("cyan", sx * 1.80, -.49, .80 + i * .46, .14, .035, .16)
        # Split clinical blast door leaves with layered armor ribs
        bevel_box("lab_slate", sx * .86, -.24, 1.32, 1.62, .18, 2.58, .04)
        bevel_box("lab_white", sx * .86, -.33, 1.86, 1.38, .08, .88, .03)
        bevel_box("lab_panel", sx * .86, -.33, .74, 1.38, .08, .94, .03)
        # Recessed frosted cyan observation slits
        box("lab_deep", sx * .86, -.37, 1.88, .86, .04, .26)
        box("cyan", sx * .86, -.39, 1.88, .76, .025, .16)
        # Interlocking central seam ribs
        box("lab_dark", sx * .11, -.36, 1.32, .12, .10, 2.52)
        box("cyan_mid", sx * .11, -.415, 1.32, .045, .025, 2.20)
        # Overhead bio-alarm strobes (warm red contrast)
        bevel_box("lab_dark", sx * 1.18, -.32, 2.86, .88, .30, .26, .035)
        box("alarm", sx * 1.18, -.47, 2.86, .70, .06, .12)
    # Central biometric lock core
    bevel_box("lab_dark", 0, -.39, 1.34, .68, .22, .62, .04)
    box("alarm", 0, -.51, 1.44, .38, .04, .09)
    box("cyan", 0, -.51, 1.24, .30, .04, .08)
    # Stepped top header cornice & twin alarm beacons
    bevel_box("lab_dark", 0, -.02, 2.96, 4.02, .88, .32, .05)
    for sx in [-.56, .56]:
        bevel_box("alarm", sx, -.12, 3.16, .62, .26, .14, .025)


def helix_capsule():
    # Tall 2.35m cylindrical cryo-containment pod with octagonal base, 4 armored frame struts, glowing cyan fluid chamber and specimen core.
    # Heavy octagonal pedestal with floor-anchoring feet
    loft("lab_dark", [
        (0, 0, 0.0, .68, .68),
        (0, 0, .14, .68, .68),
        (0, 0, .24, .60, .60),
        (0, 0, .42, .56, .56),
    ], 8)
    loft("lab_panel", [(0, 0, .42, .56, .56), (0, 0, .50, .52, .52)], 8)
    # Glowing lower cryo emitter ring
    tube("cyan", 0, 0, .53, .47, .06, 12)
    # Translucent-styled stepped cyan containment column
    loft("cyan_dark", [(0, 0, .56, .43, .43), (0, 0, 1.88, .43, .43)], 12)
    loft("cyan_mid", [(0, 0, .62, .445, .445), (0, 0, 1.82, .445, .445)], 12)
    # Internal glowing core / suspended specimen silhouette bands
    for z in [.92, 1.22, 1.52]:
        tube("ice", 0, 0, z, .455, .045, 12)
    tube("bio_glow", 0, 0, 1.22, .452, .38, 10)
    # Four heavy vertical armored ribs framing the cryo glass
    for i in range(4):
        ang = math.radians(45 + i * 90)
        rx, ry = math.cos(ang) * .51, math.sin(ang) * .51
        bevel_box("lab_slate", rx, ry, 1.20, .16, .16, 1.46, .03)
        box("lab_white", rx * 1.07, ry * 1.07, 1.20, .07, .07, 1.18)
    # Front status telemetry plate on pedestal
    bevel_box("lab_deep", 0, -.58, .26, .48, .12, .26, .02)
    box("cyan", -.08, -.645, .28, .18, .025, .09)
    box("alarm", .13, -.645, .28, .08, .025, .09)
    # Heavy top cap, coolant manifold & beacon ring
    tube("cyan", 0, 0, 1.91, .47, .06, 12)
    loft("lab_panel", [(0, 0, 1.94, .56, .56), (0, 0, 2.08, .62, .62)], 8)
    loft("lab_dark", [(0, 0, 2.08, .62, .62), (0, 0, 2.26, .54, .54), (0, 0, 2.34, .40, .40)], 8)
    tube("cyan", 0, 0, 2.36, .24, .05, 10)
    tube("alarm", .26, -.26, 2.30, .055, .08, 8)


def helix_console():
    # Multi-layered clinical scientific workstation with stepped chassis, angled control deck, wide cyan monitor hood and side analyzer rack.
    # Heavy dark base plinth
    bevel_box("lab_dark", 0, 0, .16, 1.52, .92, .32, .04)
    # Lower clinical cabinet body
    bevel_box("lab_white", -.10, .04, .66, 1.22, .76, .72, .04)
    bevel_box("lab_slate", -.10, -.34, .64, 1.04, .08, .54, .02)
    # Ergonomic keyboard / control deck jutting forward
    bevel_box("lab_panel", -.10, -.32, 1.04, 1.24, .42, .12, .03)
    box("lab_deep", -.12, -.38, 1.11, .92, .22, .03)
    for i in range(-3, 4):
        box("cyan" if i != 3 else "warn", -.12 + i * .12, -.38, 1.13, .07, .12, .02)
    # Upper wide angled holographic/clinical monitor hood
    bevel_box("lab_dark", -.10, .14, 1.44, 1.26, .54, .62, .045)
    box("lab_deep", -.10, -.14, 1.44, 1.10, .08, .46)
    box("cyan", -.10, -.185, 1.44, .98, .03, .36)
    # Crisp telemetry bars on the screen
    for i, h in enumerate([.16, .26, .20, .30, .14]):
        box("ice" if i != 3 else "warn", -.42 + i * .16, -.205, 1.30 + h / 2, .08, .02, h)
    # Top sensor bar
    bevel_box("lab_panel", -.10, .16, 1.78, 1.18, .44, .10, .025)
    box("cyan_mid", -.10, -.06, 1.78, .66, .03, .035)
    # Side sample analyzer / diagnostic tower (breaks boxiness!)
    bevel_box("lab_slate", .62, .06, .88, .28, .72, 1.16, .035)
    for z in [.56, .88, 1.20]:
        box("lab_deep", .62, -.30, z, .18, .04, .18)
        box("cyan" if z != 1.20 else "alarm", .62, -.325, z, .12, .025, .09)


def helix_purge():
    # Centerpiece interactive cryo-purge unit (~2.15m tall): heavy octagonal base, finned cryo core, twin dispersal nozzles, front switch & beacon ring.
    # Heavy octagonal base with warning trim
    loft("lab_dark", [
        (0, 0, 0.0, .72, .72),
        (0, 0, .16, .72, .72),
        (0, 0, .30, .62, .62),
    ], 8)
    loft("lab_panel", [(0, 0, .30, .62, .62), (0, 0, .44, .54, .54)], 8)
    # Four angled cryo-hazard bumper pads around base
    for i in range(4):
        ang = math.radians(i * 90)
        bx, by = math.cos(ang) * .62, math.sin(ang) * .62
        box("warn" if i % 2 == 0 else "cyan", bx, by, .14, .28 if i % 2 else .12, .12 if i % 2 else .28, .09)
    # Central pressurized ice-cyan cryo-tank
    tube("cyan_mid", 0, 0, 1.08, .36, 1.26, 12)
    tube("ice", 0, 0, 1.08, .375, .44, 12)
    tube("cyan", 0, 0, 1.08, .385, .14, 12)
    # Six vertical dark cooling fins around tank
    for i in range(6):
        ang = i * TAU / 6
        fx, fy = math.cos(ang) * .42, math.sin(ang) * .42
        bevel_box("lab_slate", fx, fy, 1.08, .12, .12, 1.16, .02)
    # Front activation terminal panel (clear visual cue for interactive station)
    bevel_box("lab_dark", 0, -.56, .84, .52, .22, .62, .035)
    box("cyan", 0, -.675, .96, .34, .03, .18)
    box("warn", 0, -.675, .72, .28, .04, .09)
    # Upper dispersal manifold & four radial cryo-mist emitter nozzles
    loft("lab_white", [(0, 0, 1.66, .52, .52), (0, 0, 1.84, .58, .58)], 8)
    loft("lab_dark", [(0, 0, 1.84, .58, .58), (0, 0, 2.02, .44, .44)], 8)
    for i in range(4):
        ang = math.radians(45 + i * 90)
        nx, ny = math.cos(ang) * .56, math.sin(ang) * .56
        bevel_box("lab_slate", nx, ny, 1.76, .20, .20, .18, .03)
        tube("ice", nx * 1.12, ny * 1.12, 1.76, .06, .08, 8)
    # Top glowing cryo-beacon spire
    tube("cyan", 0, 0, 2.08, .34, .08, 12)
    tube("ice", 0, 0, 2.16, .18, .10, 10)


def helix_crate():
    # Clinical biocontainment container (~1.12m tall) with chamfered ceramic shell, dark slate corner bumpers, cyan bio-seal and top rails.
    bevel_box("lab_white", 0, 0, .52, 1.24, 1.24, .98, .05)
    bevel_box("lab_panel", 0, 0, 1.04, 1.28, 1.28, .14, .035)
    # Reinforced corner bumpers
    for sx in [-.54, .54]:
        for sy in [-.54, .54]:
            bevel_box("lab_dark", sx, sy, .54, .22, .22, 1.08, .03)
    # Cyan bio-seal bands & latches
    for s in [-1, 1]:
        box("lab_slate", s * .42, 0, .56, .11, 1.30, 1.04)
        box("cyan", s * .42, 0, 1.125, .12, .44, .022)
        box("lab_dark", 0, s * .63, .68, .44, .06, .16)
        box("cyan_mid", 0, s * .665, .68, .28, .025, .05)
    # Clinical cross emblem on lid
    box("cyan", 0, 0, 1.12, .44, .11, .022)
    box("cyan", 0, 0, 1.121, .11, .44, .024)


def helix_zombie():
    # Infected Hélix lab scientist: torn white lab coat over teal scrubs, hunched posture, bio-glow mutations & cracked goggles.
    lean = .20
    part("Torso", (0, 0, .88))
    # Inner teal scrubs core
    loft("scrubs", [(0, 0, .78, .18, .22), (0, 0, 1.04, .17, .21),
                    (lean, 0, 1.42, .23, .32), (lean, 0, 1.60, .17, .25)], 10)
    # Torn clinical white lab coat shell & flared coat tails
    loft("coat", [(-.04, 0, .62, .22, .27), (-.02, 0, .96, .21, .26),
                  (lean - .02, 0, 1.40, .25, .34), (lean - .02, 0, 1.56, .19, .27)], 10)
    # Dark utility belt & ID lanyard badge
    tube("lab_dark", 0, 0, .92, .225, .09, 10)
    box("cyan", lean + .21, -.11, 1.30, .04, .09, .14)
    # Exposed mutated bio-glow chest wound & dark blood stain on coat
    box("blood", lean + .21, .08, 1.22, .06, .18, .22)
    box("bio_glow", lean + .23, .08, 1.24, .045, .10, .12)
    box("blood", -.10, -.21, .76, .14, .12, .28)
    # Neck
    limb("mutated", (lean, 0, 1.50), (lean + .08, 0, 1.72), .12, .115)

    x = lean + .17
    part("Head", (x, 0, 1.58))
    loft("mutated", [(x + .03, 0, 1.56, .12, .095), (x, 0, 1.70, .185, .165),
                     (x, 0, 1.88, .17, .16), (x - .02, 0, 1.96, .125, .125)], 10)
    # Cracked lab visor / goggles strap + bright glowing eyes
    tube("lab_dark", x, 0, 1.78, .185, .06, 10)
    for s in [-1, 1]:
        box("lab_dark", x + .155, s * .078, 1.78, .055, .10, .088)
        box("cyan" if s > 0 else "alarm", x + .185, s * .078, 1.78, .035, .072, .052)
    # Jaw / blood smear & mutated cranial patch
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


def motion(clip, joint, t, infected):
    # Local Z rotation in glTF. Feet alternate and the gun recoils with the arms.
    wave = math.sin(TAU*t)
    sign = -1 if joint.endswith("R") else 1
    if clip == "Idle":
        return wave * (.065 if infected else .025) if not joint.startswith("Leg") else 0
    if clip == "Walk":
        if joint.startswith("Leg"):
            return sign * wave * (.43 if infected else .58)
        if joint.startswith("Arm") and infected:
            return -sign*wave*.24
        return math.sin(2*TAU*t)*.045
    attack = math.sin(math.pi*t)**2
    if joint.startswith("Leg"):
        return 0
    if infected:
        return (1.05*wave-.31*attack) if joint.startswith("Arm") else -.48*attack
    return (.30 if joint=="Rifle" else .13)*attack


def export(name, kit="bunker"):
    """Narrow glTF 2.0 profile. Use Blender evaluated triangles, flat normals and vertex colors."""
    binary = bytearray()
    nodes, meshes, views, accessors = [], [], [], []
    doc = dict(asset=dict(version="2.0", generator="VECTORFALL • Blender "+bpy.app.version_string),
               scene=0, scenes=[dict(nodes=list(range(len(parts))))], nodes=nodes,
               meshes=meshes, bufferViews=views, accessors=accessors)

    def accessor(view, count, kind, offset=0, component=5126, **kwargs):
        accessors.append(dict(bufferView=view,byteOffset=offset,componentType=component,
                              count=count,type=kind,**kwargs))
        return len(accessors)-1

    def track(values, kind, **kwargs):
        start = len(binary)
        for key in values:
            binary.extend(struct.pack("<"+"f"*len(key),*key))
        views.append(dict(buffer=0,byteOffset=start,byteLength=len(binary)-start))
        return accessor(len(views)-1,len(values),kind,**kwargs)

    def yup(v):
        return v.x, v.z, -v.y

    triangles = 0
    for joint,(origin,points,polygons,colors) in parts.items():
        mesh = bpy.data.meshes.new(joint)
        mesh.from_pydata(points,[],polygons)
        assert not mesh.validate(), joint
        mesh.update()
        mesh.calc_loop_triangles()
        start = len(binary)
        coords = [yup(v.co-origin) for v in mesh.vertices]
        for tri in mesh.loop_triangles:
            face = tri.polygon_index
            n = yup(tri.normal)
            color = RGB[colors[face]]
            for vi in tri.vertices:
                binary.extend(struct.pack("<6f3sB",*coords[vi],*n,color,255))
        count = len(mesh.loop_triangles)*3
        triangles += count//3
        idx = len(views)
        views.append(dict(buffer=0,byteOffset=start,byteLength=count*28,byteStride=28,target=34962))
        attr = dict(POSITION=accessor(idx,count,"VEC3",min=list(map(min,zip(*coords))),
                                      max=list(map(max,zip(*coords)))),
                    NORMAL=accessor(idx,count,"VEC3",12),
                    COLOR_0=accessor(idx,count,"VEC4",24,5121,normalized=True))
        nodes.append(dict(name=joint,mesh=len(meshes),translation=yup(origin)))
        meshes.append(dict(name=joint,primitives=[dict(attributes=attr,mode=4)]))
        bpy.data.meshes.remove(mesh)
    infected = "zombie" in name
    if len(parts)>1:
        doc["animations"] = []
        for clip,duration in [("Idle",2.0),("Walk",.8),("Attack",.62 if infected else .21)]:
            times = track([(duration*i/16,) for i in range(17)],"SCALAR",min=[0],max=[duration])
            samplers, channels = [], []
            for node,joint in enumerate(parts):
                rotations = []
                for i in range(17):
                    half = motion(clip,joint,i/16,infected)/2
                    rotations.append((0,0,math.sin(half),math.cos(half)))
                out = track(rotations,"VEC4")
                channels.append(dict(sampler=len(samplers),target=dict(node=node,path="rotation")))
                samplers.append(dict(input=times,output=out,interpolation="LINEAR"))
            doc["animations"].append(dict(name=clip,channels=channels,samplers=samplers))
    doc["buffers"] = [dict(byteLength=len(binary))]
    header = json.dumps(doc,separators=(",",":"),sort_keys=True).encode()
    header += b" "*(-len(header)%4)
    path = OUT/(name+".glb")
    with path.open("wb") as file:
        file.write(struct.pack("<4sIII4s",b"glTF",2,28+len(header)+len(binary),len(header),b"JSON"))
        file.write(header)
        file.write(struct.pack("<I4s",len(binary),b"BIN\0"))
        file.write(binary)
    return dict(name=name,kit=kit,origin="Procedural • Blender",
                path=path.relative_to(HERE.parents[1]).as_posix(),
                bytes=path.stat().st_size,triangles=triangles)


manifest = []
for build in [floor,lane,wall,gate,crate,barrel,terminal]:
    parts.clear()
    part(build.__name__)
    build()
    manifest.append(export(build.__name__,"bunker"))
for name in ["ceniza","zombie"]:
    parts.clear()
    actor(name=="zombie")
    manifest.append(export(name,"bunker"))
for build in [helix_floor,helix_lane,helix_wall,helix_gate,helix_capsule,
              helix_console,helix_purge,helix_crate]:
    parts.clear()
    part(build.__name__)
    build()
    manifest.append(export(build.__name__,"helix"))
parts.clear()
helix_zombie()
manifest.append(export("helix_zombie","helix"))
(HERE/"asset_manifest.json").write_text(json.dumps(manifest,indent=2,ensure_ascii=False)+"\n")
