"""Procedural node icons for the «Лучи» screen, drawn as grey masks (255 = main, 150 = detail, 0 = cut out)."""
import math
SEC = 150  # secondary detail: drawn half-bright, the icon is tinted in game
from PIL import ImageDraw
def P(cx,cy,s,pts): return [(cx+x*s,cy+y*s) for x,y in pts]
def icon(d,kind,cx,cy,s,col,dark=0):
    # s = half size in px; shapes in unit coords -1..1
    if kind=='flame':
        d.polygon(P(cx,cy,s,[(0,-1),(.45,-.2),(.6,.35),(.3,.85),(-.3,.85),(-.6,.35),(-.35,-.15),(-.1,.1)]),fill=col)
        d.polygon(P(cx,cy,s,[(0,-.2),(.25,.3),(.15,.7),(-.15,.7),(-.25,.35)]),fill=0)
    elif kind=='spark':
        pts=[]
        for i in range(8):
            r=1 if i%2==0 else .35; a=i*math.pi/4-math.pi/2; pts.append((math.cos(a)*r,math.sin(a)*r))
        d.polygon(P(cx,cy,s,pts),fill=col)
    elif kind=='pick':
        d.line(P(cx,cy,s,[(-.6,.8),(.5,-.4)]),fill=SEC,width=max(2,int(s*.22)))
        d.arc([cx-s*.9,cy-s*1.0,cx+s*.9,cy+s*.5],200,340,fill=col,width=max(2,int(s*.25)))
    elif kind=='eye':
        d.arc([cx-s,cy-s*.6,cx+s,cy+s*.6],20,160,fill=col,width=max(2,int(s*.2)))
        for k in (-.5,0,.5): d.line(P(cx,cy,s,[(k,.45),(k*1.2,.8)]),fill=col,width=max(1,int(s*.12)))
    elif kind=='lantern':
        d.rectangle([cx-s*.45,cy-s*.5,cx+s*.45,cy+s*.75],outline=col,width=max(1,int(s*.15)))
        d.ellipse([cx-s*.22,cy-s*.2,cx+s*.22,cy+s*.45],fill=255)
        d.arc([cx-s*.3,cy-s*1.0,cx+s*.3,cy-s*.4],180,360,fill=col,width=max(1,int(s*.15)))
    elif kind=='shield':
        d.polygon(P(cx,cy,s,[(-.75,-.8),(.75,-.8),(.7,.1),(0,.95),(-.7,.1)]),fill=col)
        d.polygon(P(cx,cy,s,[(-.45,-.55),(.45,-.55),(.4,.05),(0,.6),(-.4,.05)]),fill=dark)
    elif kind=='heart':
        d.ellipse([cx-s*.9,cy-s*.75,cx+s*.05,cy+s*.15],fill=col); d.ellipse([cx-s*.05,cy-s*.75,cx+s*.9,cy+s*.15],fill=col)
        d.polygon(P(cx,cy,s,[(-.88,-.2),(.88,-.2),(0,.9)]),fill=col)
    elif kind=='food':
        d.ellipse([cx-s*.8,cy-s*.8,cx+s*.3,cy+s*.3],fill=col)
        d.line(P(cx,cy,s,[(.1,.1),(.75,.75)]),fill=SEC,width=max(2,int(s*.25)))
    elif kind=='hand':
        d.rounded_rectangle([cx-s*.55,cy-s*.1,cx+s*.45,cy+s*.85],radius=s*.25,fill=col)
        for i,k in enumerate((-.45,-.15,.15)): d.rounded_rectangle([cx+s*k-s*.11,cy-s*.85+abs(i-1)*s*.12,cx+s*k+s*.11,cy],radius=s*.1,fill=col)
        d.rounded_rectangle([cx+s*.35,cy-s*.2,cx+s*.85,cy+s*.1],radius=s*.12,fill=col)
    elif kind=='bond':
        w=max(2,int(s*.2)); d.ellipse([cx-s*.95,cy-s*.45,cx+s*.15,cy+s*.45],outline=col,width=w); d.ellipse([cx-s*.15,cy-s*.45,cx+s*.95,cy+s*.45],outline=col,width=w)
    elif kind=='sword':
        d.polygon(P(cx,cy,s,[(.85,-.85),(.95,-.95),(-.2,.3),(-.3,.2)]),fill=col)
        d.line(P(cx,cy,s,[(-.55,.05),(-.05,.55)]),fill=SEC,width=max(2,int(s*.2)))
        d.line(P(cx,cy,s,[(-.3,.3),(-.75,.75)]),fill=SEC,width=max(2,int(s*.2)))
    elif kind=='sun':
        for i in range(12):
            a=i*math.pi/6; d.line([(cx+math.cos(a)*s*.55,cy+math.sin(a)*s*.55),(cx+math.cos(a)*s,cy+math.sin(a)*s)],fill=col,width=max(1,int(s*.13)))
        d.ellipse([cx-s*.45,cy-s*.45,cx+s*.45,cy+s*.45],fill=col)
    elif kind=='moon':
        d.ellipse([cx-s*.8,cy-s*.8,cx+s*.8,cy+s*.8],fill=col); d.ellipse([cx-s*.4,cy-s*.95,cx+s*1.0,cy+s*.55],fill=dark)
    elif kind=='crystal':
        d.polygon(P(cx,cy,s,[(0,-1),(.55,-.3),(.35,.85),(-.35,.85),(-.55,-.3)]),fill=col)
        d.line(P(cx,cy,s,[(0,-1),(0,.85)]),fill=0,width=1)
    elif kind=='leaf':
        d.ellipse([cx-s*.5,cy-s*.95,cx+s*.5,cy+s*.75],fill=col); d.line(P(cx,cy,s,[(0,-.7),(0,.95)]),fill=dark,width=max(1,int(s*.1)))
    elif kind=='paw':
        d.ellipse([cx-s*.45,cy-s*.05,cx+s*.45,cy+s*.75],fill=col)
        for x,y in ((-.6,-.3),(-.22,-.7),(.22,-.7),(.6,-.3)): d.ellipse([cx+s*(x-.18),cy+s*(y-.2),cx+s*(x+.18),cy+s*(y+.2)],fill=col)
    elif kind=='feather':
        d.polygon(P(cx,cy,s,[(.7,-.9),(.3,.2),(-.6,.8),(-.2,-.1)]),fill=col); d.line(P(cx,cy,s,[(.7,-.9),(-.7,.9)]),fill=dark,width=1)
    elif kind=='home':
        d.polygon(P(cx,cy,s,[(-.8,0),(0,-.8),(.8,0)]),fill=col); d.rectangle([cx-s*.55,cy,cx+s*.55,cy+s*.8],fill=col); d.rectangle([cx-s*.15,cy+s*.3,cx+s*.15,cy+s*.8],fill=dark)
    elif kind=='magnet':
        w=max(2,int(s*.36)); d.arc([cx-s*.8,cy-s*.35,cx+s*.8,cy+s*.95],0,180,fill=col,width=w)
        for x in (-.8,.44): d.rectangle([cx+s*x,cy-s*.3,cx+s*(x+.36),cy+s*.32],fill=col); d.rectangle([cx+s*x,cy-s*.62,cx+s*(x+.36),cy-s*.38],fill=SEC)
        for x in (-.62,.62): d.line(P(cx,cy,s,[(x,-.75),(x,-.98)]),fill=col,width=max(1,int(s*.12)))
    elif kind=='haste':
        for y,c in ((-.75,col),(-.1,col),(.5,SEC)): d.line(P(cx,cy,s,[(-.75,y+.45),(0,y),(.75,y+.45)]),fill=c,width=max(2,int(s*.24)),joint='curve')
    elif kind=='comet':
        for a,b in (((-.95,.55),(.2,-.45)),((-.75,.95),(.45,-.1)),((-.95,.95),(.3,-.3))): d.line(P(cx,cy,s,[a,b]),fill=SEC,width=max(1,int(s*.16)))
        d.ellipse([cx-s*.1,cy-s*.9,cx+s*.9,cy+s*.1],fill=col)
    elif kind=='look':
        pts=[(math.cos(t*math.pi/12)*.98,-math.sin(t*math.pi/12)*.62) for t in range(13)]
        d.polygon(P(cx,cy,s,pts+[(-x,-y) for x,y in pts]),fill=col); d.ellipse([cx-s*.42,cy-s*.42,cx+s*.42,cy+s*.42],fill=0); d.ellipse([cx-s*.2,cy-s*.2,cx+s*.2,cy+s*.2],fill=col)
    elif kind=='burst':
        for i in range(8):
            a=i*math.pi/4; r=.95 if i%2==0 else .7
            d.line(P(cx,cy,s,[(math.cos(a)*.38,math.sin(a)*.38),(math.cos(a)*r,math.sin(a)*r)]),fill=col,width=max(2,int(s*.16)))
            d.ellipse([cx+math.cos(a)*r*s-s*.12,cy+math.sin(a)*r*s-s*.12,cx+math.cos(a)*r*s+s*.12,cy+math.sin(a)*r*s+s*.12],fill=col)
        d.ellipse([cx-s*.22,cy-s*.22,cx+s*.22,cy+s*.22],fill=SEC)
    elif kind=='amulet':
        d.arc([cx-s*.6,cy-s*1.25,cx+s*.6,cy+s*.05],10,170,fill=SEC,width=max(1,int(s*.14)))
        d.polygon(P(cx,cy,s,[(0,-.25),(.55,.3),(0,.95),(-.55,.3)]),fill=col); d.polygon(P(cx,cy,s,[(0,.08),(.24,.32),(0,.62),(-.24,.32)]),fill=0)
    else:
        d.ellipse([cx-s*.5,cy-s*.5,cx+s*.5,cy+s*.5],fill=col)
