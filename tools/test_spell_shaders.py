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

w, h = 1120, 192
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
for i, rgb in enumerate([0x74deff,0xffb6d2,0xffc356,0x74deff,0xffdb94,0x74deff,0xb5edff]):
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
print(f"{len(programs)} programs linked, 7 materials and selective bloom passed")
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

# The two detached pieces must reconstruct one cell before they drift apart.
def facet_alpha(green):
    probe.use()
    probe.clear()
    draw(programs["barrier"], [(x,y,0,(x+1)/2,(y+1)/2,.58,green,1,1)
         for y in (-1,1) for x in (-1,1)], "3f 2f 4f", "Position", "UV0", "Color")
    return probe.read(components=4)[3::4]

whole, cracked, left, right = map(facet_alpha, (.99,.64,.125,.375))
assert sum(cracked) > sum(whole) and sum(left) > 0 and sum(right) > 0
assert all(a + b == c and not (a and b) for a,b,c in zip(left,right,cracked))
print("Barrier fracture and both detached halves passed")
