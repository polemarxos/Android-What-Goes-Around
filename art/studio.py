import sys
sys.argv=['x','64','8','/tmp/x.png'];src=open('icon.py').read();exec(src[:src.index("ink=mat")]);from mathutils import Vector
def box(x,y,z,sx,sy,sz,m,rot=0,b=.04):
    bpy.ops.mesh.primitive_cube_add(size=1,location=(x,y,z),rotation=(0,0,rot));o=bpy.context.object;o.scale=(sx,sy,sz);bpy.ops.object.transform_apply(location=False,rotation=False);v=o.modifiers.new('b','BEVEL');v.width=b;v.segments=3;o.data.materials.append(m);return o
def cyl(x,y,z,r,h,m,v=96):
    bpy.ops.mesh.primitive_cylinder_add(vertices=v,radius=r,depth=h,location=(x,y,z));o=bpy.context.object;bpy.ops.object.shade_smooth_by_angle(angle=.7);o.data.materials.append(m);return o
def glow(h,e):
    m=bpy.data.materials.new('g');m.use_nodes=True;N=m.node_tree;N.nodes.clear();a=N.nodes.new('ShaderNodeEmission');a.inputs[0].default_value=lin(h);a.inputs[1].default_value=e;o=N.nodes.new('ShaderNodeOutputMaterial');N.links.new(a.outputs[0],o.inputs[0]);return m
def panel():
    m=glow('#19c4ff',1);N=m.node_tree;em=[n for n in N.nodes if n.type=='EMISSION'][0];t=N.nodes.new('ShaderNodeTexCoord');s=N.nodes.new('ShaderNodeSeparateXYZ');r=N.nodes.new('ShaderNodeValToRGB');r.color_ramp.elements[0].color=lin('#0a3fc4');r.color_ramp.elements[1].color=lin('#5fe6ff');N.links.new(t.outputs['Generated'],s.inputs[0]);N.links.new(s.outputs[2],r.inputs[0]);N.links.new(r.outputs[0],em.inputs[0]);em.inputs[1].default_value=.75;return m
white=mat('#ffffff',.25);floor=mat('#0b2f9a',.12,.1,.5);step=mat('#1238a8',.14);met=mat('#cfd8e8',.25,1,0);pm=panel();wh=glow('#ffffff',3);gold=glow('#ffc83d',2.2);cy=glow('#3fdcff',2.5)
bpy.ops.mesh.primitive_plane_add(size=60);bpy.context.object.data.materials.append(floor)
Rr=7.5
for i in range(-6,7):
    a=i*.235;x,y=Rr*sin(a),Rr*cos(a)
    box(x,y,4,.34,.34,9,white,-a,.08);box(x*.968,y*.968,4,.05,.05,8.6,wh,-a,.01)
    b=a+.1175;box(7.7*sin(b),7.7*cos(b),4,1.55,.08,9,pm,-b,.01)
for r,z,m in((5.6,.12,step),(4.6,.24,step),(3.6,.36,step)):cyl(0,0,z/2,r,z,m)
for r,z,m in((5.62,.12,cy),(4.62,.24,cy),(3.62,.34,gold)):
    bpy.ops.mesh.primitive_torus_add(major_radius=r,minor_radius=.035,major_segments=160,location=(0,0,z));bpy.context.object.data.materials.append(m)
# οροφή με προβολείς
for r,z in((5.4,7.7),(5.4,8.15)):
    bpy.ops.mesh.primitive_torus_add(major_radius=r,minor_radius=.06,major_segments=128,location=(0,0,z));bpy.context.object.data.materials.append(met)
for i in range(-5,6):
    a=i*.27;x,y=5.4*sin(a),5.4*cos(a);d=(Vector((x*.12,-1,0))-Vector((x,y,7.5))).normalized();q=d.to_track_quat('-Z','Y').to_euler()
    o=cyl(x,y,7.4,.2,.5,met,32);o.rotation_euler=q;l=cyl(x+d.x*.26,y+d.y*.26,7.4+d.z*.26,.17,.02,glow('#ffffff',14),32);l.rotation_euler=q
    if i%2==0:
        p=bpy.data.lights.new('s','SPOT');p.energy=900;p.spot_size=.55;p.spot_blend=.6;p.color=(1,.95,.85)if i%4 else(.6,.85,1);so=bpy.data.objects.new('s',p);S.collection.objects.link(so);so.location=(x,y,7.3);so.rotation_euler=q
l=bpy.data.lights.new('a','AREA');l.size=6;l.energy=420;o=bpy.data.objects.new('a',l);S.collection.objects.link(o);o.location=(0,-5,9);o.rotation_euler=(Vector((0,1,1))-o.location).to_track_quat('-Z','Y').to_euler()
w=bpy.data.worlds.new('w');S.world=w;w.use_nodes=True;w.node_tree.nodes['Background'].inputs[0].default_value=(.01,.03,.14,1);w.node_tree.nodes['Background'].inputs[1].default_value=.6
c=bpy.data.cameras.new('c');c.lens=30;c.sensor_fit='VERTICAL';c.sensor_height=36;co=bpy.data.objects.new('c',c);S.collection.objects.link(co);co.location=(0,-7.2,6.6);co.rotation_euler=(Vector((0,3.2,2.9))-co.location).to_track_quat('-Z','Y').to_euler();S.camera=co
S.render.engine='CYCLES';S.cycles.samples=56;S.cycles.use_denoising=True;S.render.resolution_x=640;S.render.resolution_y=1320;S.view_settings.view_transform='Standard';S.render.filepath='studio.png';bpy.ops.render.render(write_still=True)
