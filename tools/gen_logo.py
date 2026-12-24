"""Generate VectorDrawables from the official NAJE logo (2026-12-24 identity).

The mark: three shapes (white on dark / black on light) plus the gold wave,
in a 1254x1254 viewport. Running this regenerates ic_fg / ic_mono /
ic_splash (light+night) / ic_logo (light+night) exactly as committed; it
never touches the adaptive-icon XML, whose background/foreground/monochrome
layers live in mipmap-anydpi-v26/ic_launcher.xml + ic_launcher_* drawables.
"""
R = 'app/src/main/res/'
SHAPES = [
    "M346 448C420 385 480 300 550 256C600 226 660 228 710 260L866 418C925 480 940 560 912 596L872 634C800 540 700 420 610 384C520 352 420 380 346 448Z",
    "M218 735C220 680 320 630 405 610C455 600 490 635 520 680L752 1006L300 815C245 790 218 772 218 735Z",
    "M985 512C1030 555 1055 590 1048 640C1040 720 1010 760 965 800L768 984C735 930 710 880 714 845C720 790 800 750 880 680C960 610 990 580 985 512Z",
]
WAVE = "M207 696C235 620 330 540 415 462C455 430 515 432 560 465C640 530 720 650 842 654C770 675 710 715 662 748Q640 758 628 740C580 670 530 585 480 560C420 530 300 590 207 696Z"
GOLD = ('<aapt:attr name="android:{attr}"><gradient android:type="linear" '
        'android:startX="207" android:startY="430" android:endX="842" android:endY="748">'
        '<item android:offset="0" android:color="#FFC933"/>'
        '<item android:offset="1" android:color="#F29A0D"/></gradient></aapt:attr>')


def vd(size, shape_color, scale, mono=False):
    paths = ''.join(
        f'    <path android:fillColor="{shape_color}" android:strokeColor="{shape_color}" '
        f'android:strokeWidth="14" android:strokeLineJoin="round" android:strokeLineCap="round" '
        f'android:pathData="{d}"/>\n' for d in SHAPES)
    if mono:
        paths += (f'    <path android:fillColor="{shape_color}" android:strokeColor="{shape_color}" '
                  f'android:strokeWidth="12" android:strokeLineJoin="round" android:pathData="{WAVE}"/>\n')
    else:
        paths += (f'    <path android:strokeWidth="12" android:strokeLineJoin="round" android:pathData="{WAVE}">'
                  + GOLD.format(attr='fillColor') + GOLD.format(attr='strokeColor') + '</path>\n')
    return (f'<vector xmlns:android="http://schemas.android.com/apk/res/android" '
            f'xmlns:aapt="http://schemas.android.com/aapt" android:width="{size}dp" android:height="{size}dp" '
            f'android:viewportWidth="1254" android:viewportHeight="1254">\n'
            f'  <group android:pivotX="627" android:pivotY="627" android:scaleX="{scale}" android:scaleY="{scale}">\n'
            + paths + '  </group>\n</vector>\n')


import os
os.makedirs(R + 'drawable-night', exist_ok=True)
open(R + 'drawable/ic_fg.xml', 'w').write(vd(108, '#0B0B0F', 0.82))
open(R + 'drawable/ic_mono.xml', 'w').write(vd(108, '#000000', 0.82, mono=True))
open(R + 'drawable/ic_splash.xml', 'w').write(vd(288, '#0B0B0F', 0.78))
open(R + 'drawable-night/ic_splash.xml', 'w').write(vd(288, '#FFFFFF', 0.78))
open(R + 'drawable/ic_logo.xml', 'w').write(vd(96, '#0B0B0F', 1.0))
open(R + 'drawable-night/ic_logo.xml', 'w').write(vd(96, '#FFFFFF', 1.0))
