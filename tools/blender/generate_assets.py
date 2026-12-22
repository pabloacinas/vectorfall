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
    bone="d7c892", black="10161b")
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


def export(name):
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
    if len(parts)>1:
        doc["animations"] = []
        for clip,duration in [("Idle",2.0),("Walk",.8),("Attack",.62 if name=="zombie" else .21)]:
            times = track([(duration*i/16,) for i in range(17)],"SCALAR",min=[0],max=[duration])
            samplers, channels = [], []
            for node,joint in enumerate(parts):
                rotations = []
                for i in range(17):
                    half = motion(clip,joint,i/16,name=="zombie")/2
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
    return dict(name=name,origin="Procedural • Blender",path=path.relative_to(HERE.parents[1]).as_posix(),
                bytes=path.stat().st_size,triangles=triangles)


manifest = []
for build in [floor,lane,wall,gate,crate,barrel,terminal]:
    parts.clear()
    part(build.__name__)
    build()
    manifest.append(export(build.__name__))
for name in ["ceniza","zombie"]:
    parts.clear()
    actor(name=="zombie")
    manifest.append(export(name))
(HERE/"asset_manifest.json").write_text(json.dumps(manifest,indent=2,ensure_ascii=False)+"\n")
