import bpy,math,sys
from math import pi,cos,sin,sqrt
RES,SMP,OUT=int(sys.argv[1]),int(sys.argv[2]),sys.argv[3]
bpy.ops.wm.read_factory_settings(use_empty=True);S=bpy.context.scene
def lin(h):
    r=[int(h[i:i+2],16)/255 for i in(1,3,5)];return[*(c/12.92 if c<=.04045 else((c+.055)/1.055)**2.4 for c in r),1]
def mat(h,rough=.22,metal=0,coat=.45,em=0):
    m=bpy.data.materials.new(h);m.use_nodes=True;b=next(n for n in m.node_tree.nodes if n.type=='BSDF_PRINCIPLED');b.inputs['Base Color'].default_value=lin(h);b.inputs['Roughness'].default_value=rough;b.inputs['Metallic'].default_value=metal;b.inputs['Coat Weight'].default_value=coat;b.inputs['Coat Roughness'].default_value=.06
    if em:b.inputs['Emission Color'].default_value=lin(h);b.inputs['Emission Strength'].default_value=em
    return m
root=bpy.data.objects.new('root',None);S.collection.objects.link(root)
def add(o,m,par=True):
    if o.name not in S.collection.objects:S.collection.objects.link(o)
    o.data.materials.append(m)
    if par:o.parent=root
    return o
def prism(pts,z0,z1,m,bev=.03,par=True):
    n=len(pts);me=bpy.data.meshes.new('p');me.from_pydata([(x,y,z0)for x,y in pts]+[(x,y,z1)for x,y in pts],[],[tuple(range(n))[::-1],tuple(range(n,2*n))]+[(i,(i+1)%n,n+(i+1)%n,n+i)for i in range(n)]);me.update()
    o=add(bpy.data.objects.new('p',me),m,par)
    b=o.modifiers.new('b','BEVEL');b.width=bev;b.segments=5;b.limit_method='ANGLE';b.angle_limit=.6
    for f in me.polygons:f.use_smooth=True
    w=o.modifiers.new('w','WEIGHTED_NORMAL');w.keep_sharp=False
    return o
def tube(pts,r,m,cyc=False,par=True):
    c=bpy.data.curves.new('c','CURVE');c.dimensions='3D';c.bevel_depth=r;c.bevel_resolution=6;c.use_fill_caps=True;s=c.splines.new('POLY');s.points.add(len(pts)-1)
    for p,q in zip(s.points,pts):p.co=(*q,1)
    s.use_cyclic_u=cyc;s.use_smooth=True;return add(bpy.data.objects.new('t',c),m,par)
def ball(loc,sc,m,par=True):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=64,ring_count=32,location=loc);o=bpy.context.object;o.scale=sc;bpy.ops.object.shade_smooth();o.data.materials.append(m)
    if par:o.parent=root
    return o
def torus(R,r,z,m):
    bpy.ops.mesh.primitive_torus_add(major_radius=R,minor_radius=r,major_segments=128,minor_segments=32,location=(0,0,z));o=bpy.context.object;bpy.ops.object.shade_smooth();o.data.materials.append(m);o.parent=root;return o
C=['#ee2a20','#ffbe12','#12a045','#1f62ee','#fb6f10','#8a2fc0','#ff3f97','#08a8c4','#ffbe12','#12a045','#1f62ee','#fb6f10']
ink=mat('#0a1433',.25);white=mat('#ffffff',.12);silver=mat('#dfe7f2',.16,1,0);red=mat('#f0231a',.18)
# δίσκος
prism([(1.03*cos(i*pi/64),1.03*sin(i*pi/64))for i in range(128)],-.22,-.02,mat('#f4f7fc',.3),.04)
n=12;A=2*pi/n
for i in range(n):
    a=pi/2-A/2-i*A;g=.012;R=1.0
    pts=[(.03*cos(a-A/2),.03*sin(a-A/2))]+[(R*cos(a+g-(A)*k/14+ (0)),R*sin(a+g-A*k/14))for k in range(1,14)]
    a0=a+A;pts=[(.05*cos(a0-A/2),.05*sin(a0-A/2))]+[(R*cos(a0-g-(A-2*g)*k/14),R*sin(a0-g-(A-2*g)*k/14))for k in range(15)]
    prism(pts,-.05,.07,mat(C[i]),.035)
torus(1.09,.115,.0,silver)
for i in range(24):
    t=pi/2+A/4+i*A/2;ball((1.09*cos(t),1.09*sin(t),.115),(.045,.045,.04),white)
# μάτια
for sx,rr in((-1,.345),(1,.31)):
    ex,ey=sx*.345,.17;ball((ex,ey,.12),(rr,rr,.24),white);torus(rr*.985,.035,.12,ink).location=(ex,ey,.13)
    P=[]
    for k in range(90):
        u=k/89;t=u*2.35*2*pi+(0 if sx<0 else pi);r=rr*.70*u+.012;x,y=r*cos(t)*sx,r*sin(t);P.append((ex+x,ey+y,.12+.24*sqrt(max(0,1-(r/rr)**2))+.004))
    tube(P,.030,ink)
# φρύδια
for sx,y0,rot in((-1,.60,.10),(1,.585,-.16)):
    P=[(sx*.345+u*.2,y0+.085*(1-u*u)+u*rot*.35,.30)for u in[k/12-1 for k in range(25)]];tube(P,.047,ink)
# στόμα
W=.52;top=lambda x:-.27-.10*(1-(x/W)**2);bot=lambda x:-.27-.52*sqrt(max(0,1-(x/W)**2))
xs=[W*cos(pi*k/40)for k in range(41)]
M=[(x,top(x))for x in xs]+[(x,bot(x))for x in xs[::-1]][1:-1]
prism(M,.0,.10,mat('#6b0a1a',.5,0,.1),.01);tube([(x,y,.115)for x,y in M],.036,ink,True)
T=[x*.80 for x in xs];prism([(x,top(x)-.02)for x in T]+[(x,top(x)-.135+.05*(x/W)**2)for x in T[::-1]],.09,.155,white,.022)
# γλώσσα
pink=mat('#ff5f7e',.2)
def tongue():
    pts=[];cx=.10;w=.185
    for k in range(25):t=pi*k/24;pts.append((cx+w*cos(t),-.62+.10*sin(t)))
    for k in range(25):t=pi+pi*k/24;pts.append((cx+.02+w*1.08*cos(t),-.86+w*1.05*sin(t)))
    o=prism(pts,.08,.24,pink,.075);o.modifiers['b'].segments=8
    tube([(cx+.004*k,-.60-.028*k,.243)for k in range(11)],.012,mat('#d8315a',.3))
tongue()
# δείκτης
Pn=[(-.20,1.36),(.20,1.36),(.235,1.30),(.03,.80),(-.03,.80),(-.235,1.30)]
prism(Pn,.16,.36,red,.05);prism([(x*1.24,1.08+(y-1.08)*1.17)for x,y in Pn],.10,.24,white,.05)
root.rotation_euler=(-.20,.16,.05);root.scale=(.93,)*3;root.location=(0,-.11,0)
# φόντο
bg=bpy.data.materials.new('bg');bg.use_nodes=True;N=bg.node_tree;b=next(x for x in N.nodes if x.type=='BSDF_PRINCIPLED');b.inputs['Roughness'].default_value=.6
tc=N.nodes.new('ShaderNodeTexCoord');g=N.nodes.new('ShaderNodeTexGradient');g.gradient_type='SPHERICAL';mp=N.nodes.new('ShaderNodeMapping');mp.inputs['Scale'].default_value=(.42,.42,.42);mp.inputs['Location'].default_value=(.0,-.12,0);r=N.nodes.new('ShaderNodeValToRGB');r.color_ramp.elements[0].color=lin('#0a63d8');r.color_ramp.elements[1].color=lin('#39d3ff');r.color_ramp.elements[1].position=.85
N.links.new(tc.outputs['Object'],mp.inputs[0]);N.links.new(mp.outputs[0],g.inputs[0]);N.links.new(g.outputs['Fac'],r.inputs[0]);N.links.new(r.outputs[0],b.inputs['Base Color'])
bpy.ops.mesh.primitive_plane_add(size=9,location=(0,0,-.75));bpy.context.object.data.materials.append(bg)
def area(loc,size,e,col=(1,1,1)):
    l=bpy.data.lights.new('a','AREA');l.size=size;l.energy=e;l.color=col;o=bpy.data.objects.new('a',l);S.collection.objects.link(o);o.location=loc
    from mathutils import Vector;o.rotation_euler=(-Vector(loc)).to_track_quat('-Z','Y').to_euler()
area((-2.4,3.0,4.2),1.8,285);area((3.2,.6,3.6),2.5,42,(.85,.93,1));area((0,-3.4,2.6),2.4,14,(1,.9,.85))
w=bpy.data.worlds.new('w');S.world=w;w.use_nodes=True;w.node_tree.nodes['Background'].inputs[0].default_value=(.75,.88,1,1);w.node_tree.nodes['Background'].inputs[1].default_value=.54
c=bpy.data.cameras.new('c');c.lens=90;co=bpy.data.objects.new('c',c);S.collection.objects.link(co);co.location=(0,0,7.1);S.camera=co
S.render.engine='CYCLES';S.cycles.samples=SMP;S.cycles.use_denoising=True;S.cycles.device='CPU';S.render.resolution_x=S.render.resolution_y=RES;S.view_settings.view_transform='Standard';S.view_settings.look='None';S.render.filepath=OUT;S.render.image_settings.file_format='PNG'
bpy.ops.render.render(write_still=True)
