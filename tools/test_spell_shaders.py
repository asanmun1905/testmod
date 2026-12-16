"""Run from the repo with Python, ModernGL and Mesa EGL. Optional PNG requires Pillow."""
import json
from pathlib import Path
import struct
import sys

import moderngl as gl

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/frieren_magic/shaders/core"
ctx = gl.create_standalone_context(backend="egl", require=320)
programs = {}
for path in sorted(ROOT.glob("*.json")):
    meta = json.loads(path.read_text())
    def shader(key):
        return (ROOT / (meta[key].split(":")[-1] + "." + key[0] + "sh")).read_text()
    program = ctx.program(vertex_shader=shader("vertex"), fragment_shader=shader("fragment"))
    for uniform in meta["uniforms"]:
        if uniform["name"] in program:
            values = uniform["values"]
            program[uniform["name"]].value = values[0] if len(values) == 1 else tuple(values)
    programs[path.stem] = program

def target(w, h):
    texture = ctx.texture((w, h), 4)
    texture.repeat_x = texture.repeat_y = False
    return ctx.framebuffer([texture])

def draw(program, vertices, layout, *names):
    data = b"".join(struct.pack(f"{len(v)}f", *v) for v in vertices)
    buf = ctx.buffer(data)
    vao = ctx.vertex_array(program, [(buf, layout, *names)])
    vao.render(gl.TRIANGLE_STRIP)
    vao.release()
    buf.release()

def filter_pass(src, dst, before=None, intensity=None):
    dst.use()
    prog = programs["bloom_down" if intensity is None else "bloom_up"]
    prog["TexelSize"].value = (1/src.width, 1/src.height)
    src.color_attachments[0].use(0)
    prog["DiffuseSampler"].value = 0
    if intensity is None:
        (before if before is not None else src).color_attachments[0].use(1)
        prog["BeforeSpells"].value = 1
        prog["Prefilter"].value = 2 if before is not None else 0
        prog["BloomBoost"].value = 1.6
    else:
        prog["BloomIntensity"].value = intensity
    draw(prog, [(x,y,0,(x+1)/2,(y+1)/2) for y in (-1,1) for x in (-1,1)],
         "3f 2f", "Position", "UV0")

w, h = 1440, 192
scene, before = target(w,h), target(w,h)
mips = [target(w//k,h//k) for k in (2,4,8)]
for surface in [scene, before]:
    surface.clear(0.94, 0.97, 1, 1)
filter_pass(scene, mips[0], before)
assert not any(mips[0].read(components=3)), "Unchanged daylight contributed to the halo"
for surface in [scene, before]:
    surface.clear(0.035,0.055,0.105,1)
scene.use()
ctx.enable(gl.BLEND)
ctx.blend_func = gl.ONE, gl.ONE
for i, rgb in enumerate([0x74deff,0xffb6d2,0xffc356,0x74deff,0xffdb94,0x74deff,0xb5edff,0xff99db,0xd18c52]):
    color = tuple(((rgb >> shift) & 255)/255 for shift in (16,8,0))
    verts = [((160*i+80+71*x)*2/w-1,y*(0.26 if i==0 else 0.76),0,
              2*i+(x+1)/2,(y+1)/2,*color,0.94) for y in (-1,1) for x in (-1,1)]
    draw(programs["spell_material"], verts, "3f 2f 4f", "Position", "UV0", "Color")
    assert max(scene.read(viewport=(160*i,0,160,h),components=3)) > 100, i
ctx.disable(gl.BLEND)
filter_pass(scene,mips[0],before)
assert max(mips[0].read(components=3)) > 60
filter_pass(mips[0],mips[1])
filter_pass(mips[1],mips[2])
filter_pass(mips[2],mips[1],intensity=1)
filter_pass(mips[1],mips[0],intensity=1)
ctx.enable(gl.BLEND)
raw = scene.read(components=3)
filter_pass(mips[0],scene,intensity=0.38)
result = scene.read(components=3)
assert sum(result) > sum(raw)
assert ctx.error == "GL_NO_ERROR"
print(f"{len(programs)} programs linked, 9 materials and selective bloom passed")
if len(sys.argv) > 1:
    from PIL import Image
    Image.frombytes("RGB",(w,h),result,"raw","RGB",0,-1).save(sys.argv[1])

# A nearly axial camera used to wash out the whole trumpet. In view space
# with the beam along Z, x>0 and y=0, X is radial and Y is tangent.
probe = target(65, 65)
probe.use()
ctx.disable(gl.BLEND)
large = programs["zoltraak_large"]
large["BeamAxis"].value = (0, 0, 1)
def sample_large(normal):
    probe.clear()
    color = tuple(.5 + .5*k for k in normal)
    verts = [(x,y,-.95,0,0,*color,1) for y in (-1,1) for x in (-1,1)]
    draw(large, verts, "3f 2f 4f", "Position", "UV0", "Color")
    return probe.read(viewport=(35,32,1,1),components=3)
assert max(sample_large((1,0,0))) < 12, "white beam core"
assert min(sample_large((0,1,0))) > 180, "lost silhouette"
assert max(sample_large((0,0,1))) < 12, "bright cap"
# Probe a fixed angle across the frame. Only the fringe should have high contrast grain.
assert max(sample_large((.8,.6,0))) < 8, "blue spill inside void"
sample_large((.335,.942,0))
rim = probe.read(viewport=(33,32,31,1),components=3)[::3]
assert max(rim) - min(rim) > 140, "missing chalk grain"
print("Zoltraak grazing view: dark core, white edge and dark cap passed")

# A transparent film, luminous shared edge, and transparent corners.
def quad_sample(name):
    probe.use()
    probe.clear()
    verts = [(x,y,0,(x+1)/2,(y+1)/2,.58,.99,1,1) for y in (-1,1) for x in (-1,1)]
    draw(programs[name], verts, "3f 2f 4f", "Position", "UV0", "Color")
    return lambda x,y: tuple(probe.read(viewport=(x,y,1,1),components=4))

cell = quad_sample("barrier")
assert 0 < cell(32,32)[3] < 55 and cell(1,1)[3] == 0
assert cell(32,59)[3] > 170 and cell(32,59)[1] > 190
bolt = quad_sample("zoltraak_beam")
assert min(bolt(32,32)[:3]) > 220 and bolt(32,44)[2] > bolt(32,44)[0]
assert max(bolt(32,0)[:3]) < 8
large["ShieldPlane"].value = (-.8, -.6, 0, 0)
probe.clear()
draw(large, [(x,y,-.8,0,0,.5,.5,1,1) for y in (-1,1) for x in (-1,1)],
     "3f 2f 4f", "Position", "UV0", "Color")
assert probe.read(viewport=(48,48,1,1),components=4)[3] == 0
assert probe.read(viewport=(16,16,1,1),components=4)[3] == 255
print("Barrier film, seam, Single/Rapid core and oblique Large clipping passed")

# Compare the same cone surface during ignition and sustained casting.
fire = programs["vollzanbel_hellfire"]
ctx.disable(gl.BLEND)
def fire_pass(mode, ignition, band):
    fire["PassMode"].value = mode
    probe.use()
    probe.clear()
    draw(fire, [(x,y,0,(x+1)/2,(y+1)/2,ignition,(240 if band < 3 else 110)/255,(12+21*band)/255,.98)
                for y in (-1,1) for x in (-1,1)],
         "3f 2f 4f", "Position", "UV0", "Color")
    return probe.read(components=3)

def plumes(mode, ignition):
    return b"".join(fire_pass(mode, ignition, band) for band in range(11))

fire_pass(0,0,0)
alpha = probe.read(components=4)[3::4]
assert sum(20 < a < 160 for a in alpha) > 250 and max(alpha) > 230
base = plumes(0, 0)
steady = plumes(1, 0)
flash = plumes(1, .88)
assert sum(b > 2*r and b > 36 for r,b in zip(base[::3],base[2::3])) > 1500
assert sum(r > 140 and b < 70 for r,b in zip(base[::3],base[2::3])) > 1500
assert sum(r == 0 for r in base[::3]) > 2000
assert sum(0 < r < 50 for r in base[::3]) > 300
assert max(base[::3]) > 120
assert sum(steady[::3]) > 3 * sum(steady[2::3])
assert sum(flash[1::3]) > sum(steady[1::3])
assert all(flash[i:i+3] == steady[i:i+3] for i in range(0,len(steady),3) if (i//3)%probe.width > probe.width/3)
assert ctx.error == "GL_NO_ERROR"
print("Vollzanbel dark pockets, scarlet glow and localized ignition passed")

# Every detached polygon is an exact subset of its original cracked facet.
def facet_alpha(code, seed, width=1.0):
    probe.use()
    probe.clear()
    draw(programs["barrier"], [(x*width,y,0,(x+1)/2,(y+1)/2,.58,code/255,seed/255,1)
         for y in (-1,1) for x in (-1,1)], "3f 2f 4f", "Position", "UV0", "Color")
    return probe.read(components=4)[3::4]

for width in (1, .53, .24):
    patterns = set()
    for seed in range(0,256,17):
        whole, stress, cracked = (facet_alpha(code, seed, width) for code in (255,195,128))
        pieces = [facet_alpha(16+32*i, seed, width) for i in range(4)]
        assert sum(whole) < sum(stress) < sum(cracked)
        assert all(any(piece) for piece in pieces)
        for pixel, original in zip(zip(*pieces),cracked):
            assert sum(v > 0 for v in pixel) <= 1
            assert max(pixel) >= original
        patterns.add(cracked)
    assert len(patterns) >= 14
print("Progressive cracks and four disjoint pieces at three angles passed")

# Compare arrival with contact using the front cap's real Cartesian UVs.
import math
large["ShieldPlane"].value = (0,0,0,0)
def cap(origin):
    verts = []
    for i in range(65):
        angle = math.tau*i/64
        x,y = math.cos(angle),math.sin(angle)
        verts.extend([(0,0,-.8,origin,0,.5,.5,1,1),(x,y,-.8,origin+x,y,.5,.5,1,1)])
    draw(large,verts,"3f 2f 4f","Position","UV0","Color")

probe.use()
probe.clear()
cap(3)
assert max(probe.read(viewport=(32,32,1,1),components=3)) < 12
assert max(probe.read(viewport=(62,32,2,1),components=3)) > 150
cap(6)
contact = probe.read(viewport=(32,32,1,1),components=3)
assert min(contact) > 145 and contact[0] >= contact[1], "contact should be pearl, not cyan"
print("Large free front and shield contact passed")

if len(sys.argv) > 2:
    size = 240
    sheet = target(size*4, size*2)
    sheet.use()
    sheet.clear(.045,.065,.115,1)
    ctx.enable(gl.BLEND)
    ctx.blend_func = gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA
    def cell(cx,cy,radius,seed,code,angle=0):
        c,s = math.cos(angle),math.sin(angle)
        draw(programs["barrier"],[(cx+radius*(1.18*x*c-1.022*y*s),cy+radius*(1.022*y*c+1.18*x*s),
             0,(x+1)/2,(y+1)/2,.65,code/255,seed/255,1) for y in (-1,1) for x in (-1,1)],
             "3f 2f 4f", "Position", "UV0", "Color")
    for col in range(4):
        ctx.viewport = (size*col,size,size,size)
        if col < 3:
            cell(0,0,.72,41,[255,198,128][col])
        else:
            for i in range(4):
                a = 41*math.tau/255 + math.atan2(1 if i&2 else -1,1 if i&1 else -1)
                cell(.26*math.cos(a),.26*math.sin(a),.72,41,16+32*i,(i-1.5)*.11)
        ctx.viewport = (size*col,0,size,size)
        cap(3 if col == 0 else 6)
        if col < 2:
            continue
        for q in range(-2,3):
            for j in range(-2,3):
                if abs(q+j)>2 or (col==3 and q==j==0):
                    continue
                cell(.42*q,.485*(j+.5*q),.28,(q*97+j*41+41)%256,
                     255 if col==2 else 128 if max(abs(q),abs(j),abs(q+j))==1 else 225)
    Image.frombytes("RGB",sheet.size,sheet.read(components=3),"raw","RGB",0,-1).save(sys.argv[2])

# Camera-relative clipping applies to the incident beam and lightning only.
# UV-encoded spill is emitted after the CPU tests each opening.
ctx.disable(gl.BLEND)
probe.use()
lightning = programs["judradjim_lightning"]
for program in (lightning,large):
    program["ShieldPlane"].value = (-1,0,0,0)
    probe.clear()
    draw(program, [(x,y,-.8,(x+1)*.5,(y+1)*.5,.4,.5,1,1) for y in (-1,1) for x in (-1,1)],
         "3f 2f 4f", "Position", "UV0", "Color")
    assert not any(probe.read(viewport=(35,0,30,65),components=4))
    assert any(probe.read(viewport=(0,0,30,65),components=4))
for mode in (10,12,14,16,18,20):
    probe.clear()
    draw(large, [(x,y,-.8,mode+(x+1)*.5,(y+1)*.5,.4,.5,1,1)
                 for y in (-1,1) for x in (-1,1)], "3f 2f 4f", "Position", "UV0", "Color")
    pixels=probe.read(viewport=(35,0,20,65),components=4)
    assert max(pixels[3::4])>200
    if mode in (10,12,14,18,20):
        assert not any(g > r+4 and b > r+4 for r,g,b in zip(pixels[::4],pixels[1::4],pixels[2::4]))
    if mode==16:
        assert sum(pixels[::4]) > sum(pixels[2::4])
    else:
        assert sum(pixels[2::4]) > sum(pixels[::4])
        if mode==18:
            assert sum(pixels[::4])/len(pixels[::4]) < 22, "overbright bypass"
        else:
            assert max(pixels[::4])>195
assert ctx.error=="GL_NO_ERROR"
print("Lightning plane, seal, impact, transmitted ink and fire passed")
