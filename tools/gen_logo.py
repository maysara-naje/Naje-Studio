"""Generate VectorDrawables from the official NAJE logo (bars recolored black/white; gold robot marks kept)."""
R='app/src/main/res/'
def rr(x,y,w,h,r): return f"M{x+r},{y}H{x+w-r}A{r},{r} 0 0 1 {x+w},{y+r}V{y+h-r}A{r},{r} 0 0 1 {x+w-r},{y+h}H{x+r}A{r},{r} 0 0 1 {x},{y+h-r}V{y+r}A{r},{r} 0 0 1 {x+r},{y}Z"
bars=''.join(rr(x,y,61,61,14) for x in (106,345) for y in (146,221,296))
def robot(dx,dy): return rr(191.5+dx,225+dy,57,44,10)+f"M{219.5+dx},{225+dy}V{212+dy}H{208+dx}M{184+dx},{247+dy}H{191.5+dx}M{248.5+dx},{247+dy}H{256+dx}M{210+dx},{242+dy}V{252+dy}M{229+dx},{242+dy}V{252+dy}"
rob=robot(0,0)+robot(73,34)
GOLD='''<aapt:attr name="android:strokeColor"><gradient android:type="linear" android:startX="0" android:startY="209" android:endX="0" android:endY="306"><item android:offset="0" android:color="#E9C756"/><item android:offset="1" android:color="#D3A834"/></gradient></aapt:attr>'''
def vd(size,bar,robot_gold=True,scale=1.0,robot_color=None):
    s=f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt" android:width="{size}dp" android:height="{size}dp" android:viewportWidth="512" android:viewportHeight="512">
  <group android:pivotX="256" android:pivotY="256" android:scaleX="{scale}" android:scaleY="{scale}">
    <path android:fillColor="{bar}" android:pathData="{bars}"/>
'''
    if robot_gold: s+=f'    <path android:strokeWidth="7" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{rob}">{GOLD}</path>\n'
    else: s+=f'    <path android:strokeColor="{robot_color}" android:strokeWidth="7" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{rob}"/>\n'
    return s+'  </group>\n</vector>\n'
import os
os.makedirs(R+'drawable-night',exist_ok=True)
open(R+'drawable/ic_fg.xml','w').write(vd(108,'#000000',scale=.94))
open(R+'drawable/ic_mono.xml','w').write(vd(108,'#000000',False,.78,'#000000'))
open(R+'drawable/ic_bg.xml','w').write('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108"><path android:fillColor="#FFFFFF" android:pathData="M0,0h108v108h-108z"/></vector>\n')
open(R+'drawable/ic_splash.xml','w').write(vd(288,'#000000',scale=.7))
open(R+'drawable-night/ic_splash.xml','w').write(vd(288,'#FFFFFF',scale=.7))
open(R+'drawable/ic_logo.xml','w').write(vd(96,'#000000'))
open(R+'drawable-night/ic_logo.xml','w').write(vd(96,'#FFFFFF'))
open(R+'mipmap-anydpi-v26/ic_launcher.xml','w').write('<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android"><background android:drawable="@drawable/ic_bg"/><foreground android:drawable="@drawable/ic_fg"/><monochrome android:drawable="@drawable/ic_mono"/></adaptive-icon>\n')
