"""يضبط المقاييس الرأسية لخط Cairo (صعود 866، نزول 134 = 1em بنفس مركز Cairo الأصلي 1303/571) حتى يُحترم ارتفاع السطر المحدد كما في CSS: python3 patch-font-metrics.py <font dir>"""
import sys, glob
from fontTools.ttLib import TTFont
for f in glob.glob(sys.argv[1] + "/cairo_*.ttf"):
    t = TTFont(f); h, o = t["hhea"], t["OS/2"]
    h.ascent, h.descent, h.lineGap = 866, -134, 0
    o.sTypoAscender, o.sTypoDescender, o.sTypoLineGap = 866, -134, 0
    o.usWinAscent, o.usWinDescent = 866, 134
    t.save(f); print(f)
