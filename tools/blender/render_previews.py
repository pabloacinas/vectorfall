"""Reimport shipped GLBs and render the batch once. No external graphics."""
import json
import math
import subprocess
from pathlib import Path
import bpy
from mathutils import Vector, Matrix

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OUT = ROOT / "docs/screens/3d-slice"
OUT.mkdir(exist_ok=True,parents=True)
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.device = "CPU"
scene.cycles.samples = 5
scene.cycles.use_denoising = False
scene.cycles.seed = 17
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = "PNG"
scene.view_settings.view_transform = "Standard"
scene.world = bpy.data.worlds.new("Silo")
scene.world.color = (.034,.045,.054)
bpy.ops.object.camera_add()
cam = scene.camera = bpy.context.object
cam.data.type = "ORTHO"


def light(kind, pos, color, power, size):
    bpy.ops.object.light_add(type=kind,location=pos)
    lamp = bpy.context.object
    lamp.data.energy = power
    lamp.data.color = color
    if kind == "SUN":
        lamp.rotation_euler = (.55,-.48,-.4)
        lamp.data.angle = size
    else:
        lamp.data.shadow_soft_size = size


light("SUN",(0,0,9),(1,.89,.73),3.1,.22)
light("SUN",(0,0,9),(.55,.77,1),1.6,.5)
bpy.context.object.rotation_euler = (-.65,.6,0)
material = bpy.data.materials.new("Bunker paint")
material.use_nodes = True
nodes = material.node_tree.nodes
nodes["Principled BSDF"].inputs["Roughness"].default_value = .76
color = nodes.new("ShaderNodeVertexColor")
color.layer_name = "Color"
material.node_tree.links.new(color.outputs[0],nodes["Principled BSDF"].inputs["Base Color"])


def render(name, target, azimuth, elevation, span, w, h):
    direction = Vector((math.cos(azimuth)*math.cos(elevation),
                        math.sin(azimuth)*math.cos(elevation),math.sin(elevation)))
    cam.location = Vector(target) + direction*32
    cam.rotation_euler = (-direction).to_track_quat("-Z","Y").to_euler()
    cam.data.ortho_scale = span
    scene.render.resolution_x,scene.render.resolution_y = w,h
    scene.render.filepath = str(OUT/(name+".png"))
    bpy.ops.render.render(write_still=True)


models = {}
for asset in json.loads((HERE/"asset_manifest.json").read_text()):
    name = asset["name"]
    before = set(scene.objects)
    bpy.ops.import_scene.gltf(filepath=str(ROOT/asset["path"]))
    items = [o for o in scene.objects if o not in before and o.type=="MESH"]
    assert sum(len(o.data.polygons) for o in items) == asset["triangles"]
    for obj in items:
        obj.animation_data_clear()
        obj.data.materials.clear()
        obj.data.materials.append(material)
    bpy.context.view_layer.update()
    models[name] = items
    points = [obj.matrix_world @ Vector(v) for obj in items for v in obj.bound_box]
    bounds = [(min(a),max(a)) for a in zip(*points)]
    target = [(a+b)/2 for a,b in bounds]
    span = max(b-a for a,b in bounds)
    actor = name in ("ceniza","zombie")
    render(name,target,-.89 if actor else -1.15,.42 if actor else .62,span*1.52,384,324)
    for obj in items:
        obj.hide_render = True


def place(name,x,z,yaw=0):
    for obj in models[name]:
        instance = bpy.data.objects.new(name,obj.data)
        scene.collection.objects.link(instance)
        instance.matrix_world = (Matrix.Translation((x,-z,0)) @
                                 Matrix.Rotation(math.radians(yaw),4,"Z") @ obj.matrix_world)


for x in range(-7,8,2):
    for z in range(-4,5,2):
        place("lane" if abs(x)==1 else "floor",x,z)
    if abs(x)>1:
        place("wall",x,-5)
for z in range(-4,5,2):
    place("wall",-8,z,90)
    place("wall",8,z,-90)
place("gate",0,-5)
for row in (ROOT/"app/src/main/assets/models3d/room.txt").read_text().splitlines():
    if row and not row.startswith("#"):
        name,x,z,a,_,_ = row.split()
        place(name,float(x),float(z),float(a))
place("ceniza",0,2.1,90)
for x,z,angle in [(-6,-2.5,-35),(0,-3.6,-90),(6,-2.5,-145)]:
    place("zombie",x,z,angle)
light("POINT",(0,3.8,2.9),(1,.045,.012),380,.8)
light("POINT",(-5,3.3,1.8),(.05,.73,1),100,.6)
render("sala-blender",(0,0,.78),-math.pi/2,math.radians(49),18.6,1280,720)
command = ["montage","-font","DejaVu-Sans-Bold","-pointsize","17","-fill","#ffbf56"]
for name in models:
    command.extend(["-label",name.upper(),str(OUT/(name+".png"))])
subprocess.run(command+["-tile","3x3","-geometry","320x270+3+5","-background","#10191d",
                        str(OUT/"contacto.png")],check=True)
