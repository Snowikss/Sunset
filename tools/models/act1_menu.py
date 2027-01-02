"""The circle menu of act 1, cut from the picture Alex has chosen (project files, act-1/menu): a dark circle, six lit sectors, the hand."""
import numpy as np
from PIL import Image, ImageFilter
import glob, math
src=Image.open(glob.glob('/mnt/project-files/act-1/menu/*.png')[0]).convert('RGB')
W,H=1100,round(1100*src.height/src.width)
im=src.resize((W,H),Image.LANCZOS); a=np.asarray(im).astype(float)
cx,cy=550,292
yy,xx=np.mgrid[0:H,0:W]; r=np.hypot(xx-cx,yy-cy); ang=np.degrees(np.arctan2(yy-cy,xx-cx))
def sector(k,half=30,r0=72,r1=212):
    c=-90+60*k; d=(ang-c+180)%360-180
    # the gaps between the sectors are as wide everywhere
    gap=np.abs(r*np.sin(np.radians(np.abs(d)-30)))
    return (np.abs(d)<30)&(r>r0)&(r<r1)&(gap>3)
lum=a@[.299,.587,.114]
base=a.copy()
# sector 4 (down left) is lit in the picture: its frame is the mirror of sector 2, its inside is dark, the eye is put back
S4=sector(4); mir=a[:,::-1]; off=W-1-2*cx
mir=np.roll(mir,-off,axis=1)
big=sector(4,r0=66,r1=222)
base[big]=mir[big]
inner=Image.fromarray((S4*255).astype('uint8')).filter(ImageFilter.MinFilter(21)); inner=np.asarray(inner)>0
eye=(np.hypot(xx-414,(yy-361))<53)&(r>88)
rng=np.random.default_rng(3)
dark=a[150:200,395:420].reshape(-1,3); dark=np.median(a[(sector(2))&(lum<28)],axis=0)
ins=S4&(np.hypot(xx-cx,yy-cy)>84)&(r<196)
base[ins&inner]=dark
m=np.clip((lum-105)/40,0,1)*eye; m=np.asarray(Image.fromarray((m*255).astype('uint8')).filter(ImageFilter.MaxFilter(3))).astype(float)/255
base=base*(1-m[...,None])+a*m[...,None]
# the caption is written by the game
cap=(xx>478)&(xx<622)&(yy>545)&(yy<576); base[cap]=np.median(a[545:576,462:474].reshape(-1,3),axis=0)
def lit(k):
    if k==4: return a
    s=sector(k); o=base.copy(); l=base@[.299,.587,.114]
    d=np.clip(1-np.abs(r-150)/110,0,1)
    t=np.clip((60-l)/40,0,1)*(.55+.45*d)
    o+=t[...,None]*np.array([62,38,98]); 
    e=~(np.asarray(Image.fromarray((s*255).astype('uint8')).filter(ImageFilter.MinFilter(25)))>0)
    f=(np.clip((l-62)/50,0,1)*(e&s))[...,None]
    o=o*(1-f)+(o*np.array([1.5,1.15,1.0])+np.array([40,24,20]))*f
    return np.clip(o*1.08,0,255)
Image.fromarray(np.clip(base,0,255).astype('uint8')).save('/tmp/base.png')
boxes=[]
for k in range(6):
    s=sector(k,r0=60,r1=216); A=np.asarray(Image.fromarray((s*255).astype('uint8')).filter(ImageFilter.GaussianBlur(1.2)))
    L=np.dstack([lit(k).astype('uint8'),A]); ys,xs=np.where(A>3); b=(xs.min(),ys.min(),xs.max()+1,ys.max()+1); boxes.append(b)
    Image.fromarray(L).crop(b).save(f'/tmp/lit{k}.png')
hand=Image.fromarray(np.asarray(im)).crop((518,4,582,60)); h=np.asarray(hand).astype(float); hl=h.max(axis=2)
Image.fromarray(np.dstack([h.astype('uint8'),np.clip((hl-70)*2.2,0,255).astype('uint8')])).save('/tmp/hand.png')
print(W,H,boxes)
t=Image.open('/tmp/base.png').convert('RGBA'); 
for k in (0,1,2,3,5): t.alpha_composite(Image.open(f'/tmp/lit{k}.png'),boxes[k][:2])
t.convert('RGB').save('/tmp/m1.jpg')

import os
D='/home/user/sunset/mod/src/main/resources/assets/fadedworld/textures/gui/act1/'; os.makedirs(D,exist_ok=True)
Image.open('/tmp/base.png').save(D+'circle.png',optimize=True)
atlas=Image.new('RGBA',(672,448))
for k in range(6): atlas.paste(Image.open(f'/tmp/lit{k}.png'),((k%3)*224,(k//3)*224))
atlas.save(D+'circle_lit.png',optimize=True); Image.open('/tmp/hand.png').save(D+'hand.png')
print([tuple(int(v) for v in b) for b in boxes], Image.open('/tmp/hand.png').size)
