#!/usr/bin/env python3
"""Render the Doomgate 11x11 ring placement diagram as a PNG (stdlib only).

Rows v=+5..-5 (top to bottom), columns u=-5..+5 (left to right).
Band cells: 3.5 < hypot(u,v) <= 5.5 (60 cells). Sockets replace 9 band cells.
Output: doomgate-ring.png next to this script's parent dir (workspace root arg).
"""
import math, random, struct, sys, zlib

# ---- 3x5 pixel font (rows top->bottom, '#' = pixel) ----
FONT = {
 '0': ["111","101","101","101","111"], '1': ["010","110","010","010","111"],
 '2': ["111","001","111","100","111"], '3': ["111","001","111","001","111"],
 '4': ["101","101","111","001","001"], '5': ["111","100","111","001","111"],
 '6': ["111","100","111","101","111"], '7': ["111","001","010","010","010"],
 '8': ["111","101","111","101","111"], '9': ["111","101","111","001","111"],
 '+': ["000","010","111","010","000"], '-': ["000","000","111","000","000"],
 '.': ["000","000","000","000","010"], ':': ["000","010","000","010","000"],
 ' ': ["000","000","000","000","000"],
 'A': ["010","101","111","101","101"], 'B': ["110","101","110","101","110"],
 'C': ["011","100","100","100","011"], 'D': ["110","101","101","101","110"],
 'E': ["111","100","110","100","111"], 'G': ["011","100","101","101","011"],
 'I': ["111","010","010","010","111"], 'K': ["101","110","100","110","101"],
 'L': ["100","100","100","100","111"], 'M': ["101","111","101","101","101"],
 'N': ["101","111","111","101","101"], 'O': ["010","101","101","101","010"],
 'R': ["110","101","110","101","101"], 'S': ["011","100","010","001","110"],
 'T': ["111","010","010","010","010"], 'U': ["101","101","101","101","111"],
 'X': ["101","101","010","101","101"], 'Y': ["101","101","010","101","101"],
}

SOCKETS = {(0,4):0,(3,3):1,(4,1):2,(4,-2):3,(2,-4):4,(-2,-4):5,(-4,-2):6,(-4,1):7,(-3,3):8}

def in_band(u,v):
    return 3.5 < math.hypot(u,v) <= 5.5

CELL=64; GAP=6; PITCH=CELL+GAP
GRID=11*PITCH-GAP
LEFT=118; TOP=128; RIGHT=36; BOTTOM=104
W=LEFT+GRID+RIGHT; H=TOP+GRID+BOTTOM

# image buffer RGB
img=bytearray(W*H*3)
def px(x,y,c):
    if 0<=x<W and 0<=y<H:
        i=(y*W+x)*3; img[i:i+3]=bytes(c)
def rect(x,y,w,h,c):
    for yy in range(y,y+h):
        if 0<=yy<H:
            row=bytearray(bytes(c)*w)
            base=(yy*W+x)*3
            if 0<=x and x+w<=W: img[base:base+w*3]=row
            else:
                for xx in range(x,x+w): px(xx,yy,c)
def shade(c,f):
    return tuple(max(0,min(255,int(v*f))) for v in c)
def text(s,x,y,scale,color):
    cx=x
    for ch in s:
        g=FONT.get(ch.upper(), FONT[' '])
        for r in range(5):
            for cc in range(3):
                if g[r][cc]=='1':
                    rect(cx+cc*scale, y+r*scale, scale, scale, color)
        cx+=4*scale
    return cx-x
def text_w(s,scale): return len(s)*4*scale-scale

def draw_ring_block(x,y,rng):
    base=(138,143,152)
    for yy in range(CELL):
        for xx in range(CELL):
            # per-pixel brightness jitter + soft vertical gradient
            f=0.92+0.10*(yy/CELL)+rng.uniform(-0.06,0.06)
            px(x+xx,y+yy,shade(base,f))
    # bevel: light top/left, dark bottom/right
    for i in range(3):
        rect(x+i,y+i,CELL-2*i,2,shade(base,1.22-i*0.08))
        rect(x+i,y+CELL-2-i,CELL-2*i,2,shade(base,0.55+i*0.05))
        rect(x+i,y+i,2,CELL-2*i,shade(base,1.16-i*0.06))
        rect(x+CELL-2-i,y+i,2,CELL-2*i,shade(base,0.62+i*0.04))
    # inner panel
    rect(x+9,y+9,CELL-18,CELL-18,shade(base,0.82))
    rect(x+9,y+9,CELL-18,2,shade(base,1.05)); rect(x+9,y+9,2,CELL-18,shade(base,1.0))
    rect(x+9,y+CELL-11,CELL-18,2,shade(base,0.6)); rect(x+CELL-11,y+9,2,CELL-18,shade(base,0.66))
    # rivets
    for (rx,ry) in [(7,7),(CELL-9,7),(7,CELL-9),(CELL-9,CELL-9)]:
        rect(x+rx-2,y+ry-2,4,4,(58,62,69)); px(x+rx-1,y+ry-1,(190,196,205))

def draw_socket(x,y,idx,rng):
    frame=(58,62,69)
    for yy in range(CELL):
        for xx in range(CELL):
            f=0.9+rng.uniform(-0.05,0.05)
            px(x+xx,y+yy,shade(frame,f))
    for i in range(3):
        rect(x+i,y+i,CELL-2*i,2,shade(frame,1.5-i*0.12))
        rect(x+i,y+CELL-2-i,CELL-2*i,2,shade(frame,0.5))
        rect(x+i,y+i,2,CELL-2*i,shade(frame,1.35-i*0.1))
        rect(x+CELL-2-i,y+i,2,CELL-2*i,shade(frame,0.6))
    # emerald gem: concentric circles
    cx,cy=CELL//2,CELL//2
    rings=[(24,(10,62,38)),(19,(16,110,64)),(14,(31,168,102)),(9,(47,212,122))]
    for r,c in rings:
        for yy in range(CELL):
            for xx in range(CELL):
                if (xx-cx)**2+(yy-cy)**2<=r*r: px(x+xx,y+yy,c)
    # gem facets + highlight
    for (dx,dy) in [(-6,-6),(-5,-6),(-6,-5)]:
        px(x+cx+dx,y+cy+dy,(196,255,232))
    for d in range(24):
        px(x+cx+d,y+cy,(8,50,32)); px(x+cx-d,y+cy,(8,50,32))
    # digit in bottom-right corner, cream, scale 3
    s=str(idx); tw=text_w(s,3)
    text(s, x+CELL-6-tw, y+CELL-6-15, 3, (255,246,220))

def draw_aperture(x,y):
    rect(x,y,CELL,CELL,(18,21,27))
    rect(x,y,CELL,2,(34,38,45)); rect(x,y,2,CELL,(34,38,45))
    rect(x,y+CELL-2,CELL,2,(10,12,16)); rect(x+CELL-2,y,2,CELL,(10,12,16))
    # faint center dot grid
    for gy in (16,32,48):
        for gx in (16,32,48): px(x+gx,y+gy,(30,34,42))

def main():
    out=sys.argv[1] if len(sys.argv)>1 else "doomgate-ring.png"
    bg=(22,25,31)
    for yy in range(H): rect(0,yy,W,1,bg)
    rng=random.Random(20261226)
    # slight bg noise
    for _ in range(6000):
        px(rng.randrange(W),rng.randrange(H),shade(bg,1.12))
    cream=(238,232,214); dim=(150,156,166); green=(47,212,122)
    # title
    t1="DOOMGATE RING"; text(t1,(W-text_w(t1,4))//2,18,4,cream)
    t2="51 RING BLOCKS - 9 LOCKSOCKETS"; text(t2,(W-text_w(t2,2))//2,58,2,dim)
    t3="11 X 11 - APERTURE 7 WIDE"; text(t3,(W-text_w(t3,2))//2,76,2,dim)
    # grid
    for vi,v in enumerate(range(5,-6,-1)):
        gy=TOP+vi*PITCH
        # row label
        lab=(("+" if v>0 else ("-" if v<0 else ""))+str(abs(v)))
        text(lab, LEFT-14-text_w(lab,3), gy+CELL//2-7, 3, green if v==5 else dim)
        for ui,u in enumerate(range(-5,6)):
            gx=LEFT+ui*PITCH
            crng=random.Random(u*1000+v*77+5)
            if (u,v) in SOCKETS: draw_socket(gx,gy,SOCKETS[(u,v)],crng)
            elif in_band(u,v): draw_ring_block(gx,gy,crng)
            else: draw_aperture(gx,gy)
        # col labels on first row render pass below
    for ui,u in enumerate(range(-5,6)):
        lab=(("+" if u>0 else ("-" if u<0 else ""))+str(abs(u)))
        gx=LEFT+ui*PITCH+CELL//2
        text(lab, gx-text_w(lab,3)//2, TOP-30, 3, dim)
    # axis caption
    text("U - LEFT/RIGHT", LEFT+GRID-140, TOP-52, 2, dim)
    # legend
    ly=TOP+GRID+26
    draw_ring_block(LEFT,ly,random.Random(7))
    # shrink legend cells: redraw scaled-down copies manually (sample squares)
    text("RING BLOCK X51", LEFT+80, ly+8, 3, cream)
    # socket sample: small gem square
    sx=LEFT+430
    rect(sx,ly,64,64,(58,62,69)); rect(sx+10,ly+10,44,44,(16,110,64)); rect(sx+20,ly+20,24,24,(47,212,122))
    text("LOCKSOCKET 0-8", sx+80, ly+8, 3, green)
    text("0 = POINT OF ORIGIN (TOP)", sx+80, ly+32, 2, dim)
    ax=LEFT+790-180
    draw_aperture(ax,ly)
    text("KEEP EMPTY", ax-150, ly+8, 3, cream)
    text("APERTURE 7 WIDE", ax-170, ly+32, 2, dim)
    text("EVERY BLOCK SAME FACING - BOTTOM CENTER NEEDS SUPPORT", (W-text_w("EVERY BLOCK SAME FACING - BOTTOM CENTER NEEDS SUPPORT",2))//2, ly+78, 2, dim)
    # write PNG
    raw=bytearray()
    for yy in range(H):
        raw.append(0); raw+=img[yy*W*3:(yy+1)*W*3]
    comp=zlib.compress(bytes(raw),9)
    def chunk(typ,data):
        c=typ+data; return struct.pack(">I",len(data))+c+struct.pack(">I",zlib.crc32(c)&0xffffffff)
    png=b"\x89PNG\r\n\x1a\n"
    png+=chunk(b"IHDR",struct.pack(">IIBBBBB",W,H,8,2,0,0,0))
    png+=chunk(b"IDAT",comp); png+=chunk(b"IEND",b"")
    open(out,"wb").write(png)
    print(f"wrote {out} {W}x{H} {len(png)} bytes")

if __name__=="__main__": main()
