import sys
A_=sys.argv[:];sys.argv=['x','384','40','/tmp/x.png']
src=open('icon.py').read();exec(src[:src.index('# μάτια')])
i=src.index('# δείκτης');j=src.index('root.rotation_euler');exec(src[i:j])
import bpy
# παπιγιόν
for s in(-1,1):prism([(s*.05,-1.22),(s*.40,-1.02),(s*.44,-1.06),(s*.44,-1.42),(s*.40,-1.46),(s*.05,-1.28)][::s],.12,.30,red,.06)
ball((0,-1.24,.24),(.11,.12,.12),mat('#ffc021',.2))
i=src.index('def area');j=src.index('S.render.engine');exec(src[i:j])
root.rotation_euler=(-.16,.13,.03);root.location=(0,0,0);root.scale=(.9,)*3;c.lens=84
S.render.engine='CYCLES';S.cycles.samples=40;S.cycles.use_denoising=True;S.render.resolution_x=S.render.resolution_y=384;S.view_settings.view_transform='Standard';S.render.film_transparent=True;S.render.image_settings.file_format='PNG';S.render.image_settings.color_mode='RGBA'
base=set(bpy.data.objects);blue=mat('#1f62ee',.1);tear=mat('#4fc3ff',.05);dark=mat('#6b0a1a',.5,0,.1);pink=mat('#ff5f7e',.2)
def eyes(kind,look=(0,0),rr=.33,sy=1):
    for s in(-1,1):
        ex,ey=s*.345,.17;ball((ex,ey,.12),(rr,rr*sy,.24),white);o=torus(rr*.985,.035,.12,ink);o.location=(ex,ey,.13);o.scale=(1,sy,1)
        if kind=='dizzy':
            P=[]
            for k in range(90):
                u=k/89;t=u*2.35*2*pi+(0 if s<0 else pi);r=rr*.70*u+.012;P.append((ex+r*cos(t)*s,ey+r*sin(t),.124+.24*sqrt(max(0,1-(r/rr)**2))))
            tube(P,.030,ink)
        else:
            px,py=ex+look[0],ey+look[1];q=.30;ball((px,py,q),(.165,.175,.075),blue);ball((px,py,q+.045),(.105,.115,.05),ink);ball((px-.05,py+.07,q+.09),(.042,.042,.02),white)
def brows(ly,ry,lt,rt,arch=.085):
    for s,y0,rot in((-1,ly,lt),(1,ry,rt)):tube([(s*.345+u*.2,y0+arch*(1-u*u)+u*rot,.30)for u in[k/12-1 for k in range(25)]],.047,ink)
def mouth(W,yt,sag,dep,tongue=0,teeth=1,cx=0):
    top=lambda x:yt-sag*(1-(x/W)**2);bot=lambda x:yt-dep*sqrt(max(0,1-(x/W)**2));xs=[W*cos(pi*k/40)for k in range(41)]
    M=[(cx+x,top(x))for x in xs]+[(cx+x,bot(x))for x in xs[::-1]][1:-1];prism(M,.0,.10,dark,.01);tube([(x,y,.115)for x,y in M],.036,ink,True)
    if teeth:
        T=[x*.80 for x in xs];prism([(cx+x,top(x)-.02)for x in T]+[(cx+x,top(x)-.125+.05*(x/W)**2)for x in T[::-1]],.09,.155,white,.022)
    if tongue:ball((cx,yt-dep*.80,.10),(W*.5,dep*.22,.05),pink)
def line(P,r=.05):tube(P,r,ink)
def talk():eyes('n',(.02,0));brows(.60,.60,.02,-.02);mouth(.46,-.29,.08,.44,1)
def spin():eyes('dizzy');brows(.60,.585,.035,-.056);mouth(.52,-.27,.10,.52,0);exec(src[src.index('def tongue'):src.index('# δείκτης')],globals())
def happy():eyes('n',(0,.05),.35);brows(.68,.68,.03,-.03,.12);mouth(.58,-.22,.06,.64,1)
def sad():
    eyes('n',(.0,-.09),.32);brows(.60,.60,.11,-.11,.02);line([(.36*cos(t),-.66+.20*sin(t),.12)for t in[pi*k/24 for k in range(25)]])
    for x,y,r in((-.42,-.24,.075),(.45,-.33,.062)):
        ball((x,y,.17),(r,r*1.1,.06),tear);prism([(x-r*.8,y+r*.4),(x+r*.8,y+r*.4),(x,y+r*2.7)],.13,.19,tear,.02)
def shock():
    eyes('n',(0,0),.365,1.08);brows(.72,.72,-.03,.03,.10)
    P=[(.20*cos(2*pi*k/40),-.56+.25*sin(2*pi*k/40))for k in range(40)];prism(P,0,.1,dark,.01);tube([(x,y,.115)for x,y in P],.04,ink,True);ball((0,-.72,.10),(.12,.07,.04),pink)
def think():eyes('n',(.10,.11),.32);brows(.58,.70,.0,-.05);line([(-.22+.5*u,-.50+.07*sin(u*pi*1.6-.6)+.05*u,.12)for u in[k/20 for k in range(21)]])
for n in['talk','spin','happy','sad','shock','think']:
    globals()[n]();S.render.filepath=f'm_{n}.png';bpy.ops.render.render(write_still=True)
    for o in set(bpy.data.objects)-base:bpy.data.objects.remove(o,do_unlink=True)
