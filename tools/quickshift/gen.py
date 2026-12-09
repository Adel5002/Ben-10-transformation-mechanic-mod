"""Generates Quickshift: GeckoLib model, animations, texture, glow mask and first-person arm skin.

Run from the repository root:  python3 tools/quickshift/gen.py

Design: an organic speedster. Dark body with flowing silver "mercury" plates and thin cyan energy lines;
digitigrade legs with three-toed feet, a long segmented tail, an elongated head with three swept-back fins
and slit eyes, and the mod's own device emblem (a ring with a diamond) on the chest.
Model space is Blockbench pixels: y up, feet at 0, the front faces -z. Textures are painted at DENS texels
per model pixel on a LAYOUT-sized box-UV layout.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/alienshift"
NAME = "quickshift"
LAYOUT = 64          # box-UV layout size declared in the model
DENS = 2              # texels per model pixel
TEX = LAYOUT * DENS

# ---------------------------------------------------------------- palette
DARK_HI, DARK_LO = (36, 46, 60), (13, 17, 24)        # #10151D body
SILVER_HI, SILVER_LO = (238, 244, 250), (150, 166, 184)  # #C5D1DF mercury plates
GRAPHITE, GRAPHITE_LO = (86, 98, 115), (58, 66, 80)  # #566273
GLOW, GLOW_CORE = (131, 233, 255), (226, 250, 255)   # #83E9FF

# ---------------------------------------------------------------- model
bones = []


def bone(name, parent, pivot, cubes=(), rotation=None):
    b = {"name": name, "pivot": list(pivot), "cubes": list(cubes)}
    if parent:
        b["parent"] = parent
    if rotation:
        b["rotation"] = list(rotation)
    bones.append(b)


def cube(origin, size, paint="dark", rot=None, pivot=None, **faces):
    """paint: default pattern for every face; faces: per-face pattern overrides (front, back, sides, top, bottom).
    rot/pivot: optional rotation of this cube alone (degrees, about pivot), for angled shapes without extra bones."""
    c = {"origin": list(origin), "size": list(size), "paint": paint, "faces": faces}
    if rot:
        c["rotation"], c["pivot"] = list(rot), list(pivot)
    return c


def spike(x, y, z, length, height, paint="fin"):
    """A blade pointing back (+z) that tapers to a point; the upper edge falls faster than the lower one rises."""
    parts, seg = [], length / 4
    for k, f in enumerate((1.0, 0.7, 0.45, 0.22)):
        h = max(0.5, height * f)
        parts.append(cube((x, y + (height - h) * 0.3, z + k * seg), (1, h, seg), paint))
    return parts


HIP = 16
NECK = 0
NECK_COUNTER = -0.85  # neck tilt per degree of body lean that keeps the head level

bone("root", None, (0, 0, 0))
bone("body", "root", (0, HIP, 0), [
    cube((-2.5, 16, -1.5), (5, 2, 3), "dark", front="pelvis", back="graphite"),   # pelvis
    cube((-2, 18, -1.5), (4, 3, 3), "dark", front="abs", sides="waist_side"),     # waist
    cube((-4, 21, -2.5), (8, 6, 5), "dark", front="chest", back="spine", sides="ribs"),
    cube((-5.5, 24.5, -2), (3, 2, 4), "silver", rot=(0, 0, 14), pivot=(-2.5, 26.5, 0)),   # shoulder plates
    cube((2.5, 24.5, -2), (3, 2, 4), "silver", rot=(0, 0, -14), pivot=(2.5, 26.5, 0)),
])
bone("neck", "body", (0, 27, -0.5), [cube((-1, 26.5, -1.5), (2, 3, 2), "graphite")], rotation=(NECK, 0, 0))
bone("head", "neck", (0, 29.5, -1), [
    cube((-2, 29, -3), (4, 4, 5), "dark", front="face", sides="cheek", top="crown", back="graphite"),  # skull
    # muzzle: a stepped wedge, low on the face so the eyes above it stay visible from ahead
    cube((-1.5, 29, -4.5), (3, 2.4, 1.5), "dark", top="snout_top", sides="snout_side", front="tip_side"),
    cube((-1, 29.1, -5.5), (2, 1.6, 1), "dark", top="snout_top", sides="tip_side", front="graphite"),
    cube((-0.5, 29.3, -6.5), (1, 1, 1), "graphite"),
], rotation=(-18, 0, 0))
# crest: a tall centre spike, two flanking ones splayed outward, a short low one at the back
bone("fin_center", "head", (0, 33, -2), spike(-0.5, 32.2, -2.5, 13, 2.6), rotation=(17, 0, 0))
for side, sx in (("right", -1), ("left", 1)):
    bone(f"fin_{side}", "head", (1.4 * sx, 32.6, -1.5), spike(1.4 * sx - 0.5, 31.8, -2, 11, 2.2), rotation=(9, 16 * sx, 0))
bone("fin_back", "head", (0, 31.5, 1.5), spike(-0.5, 30.6, 1, 7, 1.6), rotation=(-4, 0, 0))

# tail: five tapering segments, each a bone so it can wave
TAIL = [(3, 4.5), (2.5, 4.5), (2, 4.5), (1.5, 4), (1.2, 4), (1, 3.5)]
TAIL_REST = [-42, 10, 10, 12, 14, 16]
z = 1.5
prev = "body"
for i, (w, length) in enumerate(TAIL, start=1):
    yc = 17
    bone(f"tail{i}", prev, (0, yc, z), [
        cube((-w / 2, yc - w / 2, z), (w, w, length), "tail", glow_seg=(i in (2, 4, 6)))],
        rotation=(TAIL_REST[i - 1], 0, 0))
    prev = f"tail{i}"
    z += length
bones[-1]["cubes"] += [cube((-0.4, 16.6, z), (0.8, 0.8, 2), "silver"),            # tip spike
                       cube((-0.2, 16.8, z + 2), (0.4, 0.4, 1.5), "silver")]
TAIL_N = len(TAIL)


def arm(side):
    s = -1 if side == "right" else 1
    x0 = -6 if side == "right" else 4
    bone(f"{side}_arm", "body", (5 * s, 26, 0), [cube((x0, 19, -1), (2, 7, 2), "dark", sides="upperarm", front="upperarm")])
    bone(f"{side}_forearm", f"{side}_arm", (5 * s, 19, 0), [
        cube((x0, 12, -1), (2, 7, 2), "dark", sides="forearm", front="forearm", back="forearm"),
        cube((x0, 16.5, 1), (2, 2, 1), "silver"),                                  # elbow plate
        cube((x0 + (2 if s > 0 else -0.5), 13, -0.5), (0.5, 6, 1.5), "silver"),     # outer forearm blade
    ])
    bone(f"{side}_hand", f"{side}_forearm", (5 * s, 12, 0), [
        cube((x0, 10, -1), (2, 2, 2), "graphite"),
        cube((x0, 7, -1), (0.5, 3, 0.5), "claw"),
        cube((x0 + 0.75, 6.5, -1), (0.5, 3.5, 0.5), "claw"),
        cube((x0 + 1.5, 7, -1), (0.5, 3, 0.5), "claw"),
    ])


def leg(side):
    """Digitigrade: thigh forward, shin back, long foot forward, three toes on the ground."""
    s = -1 if side == "right" else 1
    x0 = -3.5 if side == "right" else 0.5
    bone(f"{side}_leg", "root", (2 * s, HIP, 0), [cube((x0 + 0.25, HIP - 6, -1.25), (2.5, 6, 2.5), "dark", front="thigh", sides="thigh_side")],
         rotation=(-20, 0, 0))
    bone(f"{side}_shin", f"{side}_leg", (2 * s, HIP - 5.5, 0), [cube((x0 + 0.5, HIP - 12.5, -1), (2, 7, 2), "dark", front="shin", back="calf")],
         rotation=(55, 0, 0))
    bone(f"{side}_foot", f"{side}_shin", (2 * s, HIP - 12, 0), [cube((x0 + 0.5, HIP - 16, -1), (2, 4, 2), "silver")],
         rotation=(-50, 0, 0))
    bone(f"{side}_toes", f"{side}_foot", (2 * s, HIP - 15.5, 0), [
        cube((x0, HIP - 16.5, -3.5), (1, 1, 3), "toe"),
        cube((x0 + 1, HIP - 16.5, -4.5), (1, 1, 4), "toe"),
        cube((x0 + 2, HIP - 16.5, -3.5), (1, 1, 3), "toe"),
        cube((x0 + 0.25, HIP - 16.5, -5), (0.5, 0.6, 1.5), "silver"),               # claw points
        cube((x0 + 1.25, HIP - 16.5, -6), (0.5, 0.6, 1.5), "silver"),
        cube((x0 + 2.25, HIP - 16.5, -5), (0.5, 0.6, 1.5), "silver"),
    ], rotation=(15, 0, 0))


arm("right"); arm("left"); leg("right"); leg("left")

# ---------------------------------------------------------------- UV packing (box UV, layout pixels)
cubes = [c for b in bones for c in b["cubes"]]
order = sorted(cubes, key=lambda c: -(c["size"][2] + c["size"][1]))
x = y = row_h = 0.0
for c in order:
    w, h, d = c["size"]
    bw, bh = 2 * (d + w), d + h
    bw, bh = math.ceil(bw), math.ceil(bh)
    if x + bw > LAYOUT:
        x, y, row_h = 0, y + row_h, 0
    c["uv"] = [x, y]
    x += bw
    row_h = max(row_h, bh)
assert y + row_h <= LAYOUT, "layout too small"

# ---------------------------------------------------------------- painting
tex = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
glow = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
rng = random.Random(11)


def lerp(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def dark(fx, fy):
    c = lerp(DARK_HI, DARK_LO, fy)
    return lerp(c, (60, 74, 94), 0.5 * math.exp(-((fx - 0.3) ** 2) / 0.02))  # soft sheen


def silver(fx, fy):
    c = lerp(SILVER_HI, SILVER_LO, fy * 0.9 + 0.1 * fx)
    return lerp(c, (255, 255, 255), 0.6 * math.exp(-((fx + 0.4 * fy - 0.45) ** 2) / 0.008))


def graphite(fx, fy):
    return lerp(GRAPHITE, GRAPHITE_LO, fy)


# A pattern returns ("dark"|"silver"|"graphite"|"glow", fx, fy) per texel; the colour comes from above.
def P(fx, fy, face, ctx):
    p = ctx["pattern"]
    if p == "dark":
        return "dark"
    if p in ("silver", "graphite"):
        return p
    if p == "claw":
        return "silver" if fy > 0.4 else "graphite"
    if p == "toe":
        return "silver" if face in ("front",) or fx < 0.3 and face in ("top", "sides") else "dark"
    if p == "fin":
        # dark blade with a silver upper edge and a glowing lower edge
        if face == "sides":
            if fy > 0.75:
                return "glow"
            return "silver" if fy < 0.28 else "dark"
        return "graphite" if face == "top" else "dark"
    if p == "tail":
        # each segment: a silver chevron at its root pointing to the tip; some segments carry a glow line on top
        if face in ("top", "sides"):
            band = fx if face == "sides" else 1 - fy        # 0 at the segment's root
            across = fy if face == "sides" else fx
            if band < 0.22 + 0.3 * (0.5 - abs(across - 0.5)):
                return "silver"
            if ctx.get("glow_seg") and face == "top" and abs(across - 0.5) < 0.14 and band > 0.5:
                return "glow"
        return "dark"
    if p == "chest":
        # wide silver V plate down the front, the device emblem in a dark disc high on the chest
        ex, ey = fx - 0.5, fy - 0.36
        r = math.hypot(ex, ey * 1.33)
        if r < 0.2:
            if abs(ex) + abs(ey * 1.33) < 0.09:
                return "glow"
            return "glow" if 0.13 < r < 0.17 else "dark"
        half = 0.5 - fy * 0.3
        if abs(fx - 0.5) < half:
            return "graphite" if abs(fx - 0.5) > half - 0.06 else "silver"
        return "glow" if abs(fx - 0.5) > 0.44 and 0.4 < fy < 0.9 else "dark"
    if p == "abs":
        half = 0.38 - 0.1 * fy
        if abs(fx - 0.5) < half:
            return "graphite" if abs(fx - 0.5) > half - 0.1 or (fy * 3) % 1 < 0.12 else "silver"
        return "dark"
    if p == "pelvis":
        return "silver" if abs(fx - 0.5) < 0.28 * (1 - fy) + 0.02 else "dark"
    if p == "waist_side":
        return "glow" if abs(fx - 0.5) < 0.1 else "dark"
    if p == "spine":
        if abs(fx - 0.5) < 0.05:
            return "glow"
        if abs(fx - 0.5) < 0.18 + 0.1 * math.sin(fy * 9):
            return "silver"
        return "dark"
    if p == "ribs":
        return "silver" if (fy * 4 + fx * 1.5) % 1 < 0.22 and fy < 0.7 else "dark"
    if p == "face":
        # angled slit eyes, outer ends raised, above the muzzle
        d = abs(fx - 0.5)
        if 0.05 < d < 0.5 and abs(fy - (0.36 - 0.42 * (d - 0.05))) < 0.085:
            return "glow"
        return "dark"
    if p == "cheek":
        # (sides: fx 0 = front) the eye slit runs back from the face, a silver streak sweeps on behind it
        if fx < 0.55 and abs(fy - (0.24 - 0.12 * fx)) < 0.09:
            return "glow"
        if fx >= 0.45 and abs(fy - (0.18 - 0.1 * fx)) < 0.11:
            return "silver"
        return "graphite" if fy > 0.85 else "dark"
    if p == "crown":
        return "dark"
    if p == "snout_top":
        return "silver" if abs(fx - 0.5) < 0.12 else "dark"
    if p == "brow":
        # (top: fy 1 at the front) the eyes are slits along both edges of the sloping forehead, a V seen from ahead
        d = abs(fx - 0.5)
        if abs(d - (0.3 + 0.16 * (1 - fy))) < 0.08 and 0.3 < fy < 0.95:
            return "glow"
        return "silver" if d < 0.07 and fy < 0.6 else "dark"
    if p == "snout_side":
        if fy < 0.2:
            return "silver"                     # a silver lip along the top edge of the muzzle
        return "graphite" if fy > 0.8 else "dark"
    if p == "tip_side":
        return "graphite" if fy > 0.7 else "dark"
    if p == "snout_front":
        # angled slit eyes across the upper face, inner ends low, outer ends high
        d = abs(fx - 0.5)
        if 0.08 < d < 0.5 and abs(fy - (0.42 - 0.55 * (d - 0.08))) < 0.1:
            return "glow"
        return "graphite" if fy > 0.75 else "dark"
    if p in ("forearm", "upperarm", "thigh", "thigh_side", "shin", "calf"):
        wave = 0.08 * math.sin(fy * 7 + (1 if face == "sides" else 0))
        if p == "forearm":
            if abs(fx - 0.5 - wave) < 0.07:
                return "glow"
            return "silver" if fx < 0.3 + wave else "dark"
        if p == "upperarm":
            return "silver" if fy < 0.35 - fx * 0.15 else ("glow" if face == "sides" and abs(fx - 0.6 - wave) < 0.07 and fy > 0.5 else "dark")
        if p == "thigh":
            return "silver" if abs(fx - 0.5) < 0.38 * math.sin(math.pi * min(1, fy * 1.1)) else "dark"
        if p == "thigh_side":
            return "glow" if abs(fx - 0.5 - wave) < 0.06 and 0.2 < fy < 0.9 else "dark"
        if p == "shin":
            return "silver" if fy > 0.15 and abs(fx - 0.5) < 0.42 - 0.1 * fy else "dark"
        if p == "calf":
            return "glow" if abs(fx - 0.5) < 0.1 and 0.3 < fy < 0.8 else "dark"
    return "dark"


def colour(mat, fx, fy):
    if mat == "glow":
        return GLOW_CORE if rng.random() < 0.25 else GLOW
    if mat == "silver":
        return silver(fx, fy)
    if mat == "graphite":
        return graphite(fx, fy)
    return dark(fx, fy)


def face_regions(size, uv):
    w, h, d = (v * DENS for v in size)
    u, v = (q * DENS for q in uv)
    return {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "east": (u, v + d, d, h), "front": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h),
    }


def paint_cube(img_tex, img_glow, c):
    for face, (x0, y0, fw, fh) in face_regions(c["size"], c["uv"]).items():
        group = "sides" if face in ("east", "west") else face
        pattern = c["faces"].get(group, c["paint"])
        if face == "bottom" and pattern not in ("silver", "graphite"):
            pattern = "dark"
        ctx = {"pattern": pattern, "glow_seg": c.get("glow_seg", False)}
        nx, ny = max(1, round(fw)), max(1, round(fh))
        for i in range(nx):
            for j in range(ny):
                fx, fy = (i + 0.5) / nx, (j + 0.5) / ny
                if face == "east":
                    fx = 1 - fx                 # both sides: fx 0 at the front edge
                mat = P(fx, fy, group, ctx)
                rgb = colour(mat, fx, fy)
                n = rng.uniform(-3, 3) if mat != "glow" else 0
                rgb = tuple(max(0, min(255, round(v + n))) for v in rgb)
                px, py = round(x0) + i, round(y0) + j
                img_tex.putpixel((px, py), (*rgb, 255))
                if mat == "glow":
                    img_glow.putpixel((px, py), (*rgb, 255))


for b in bones:
    for c in b["cubes"]:
        c["glow_seg"] = c.get("glow_seg", False)
for c in cubes:
    paint_cube(tex, glow, c)

tex_dir = ASSETS / "textures/entity"
tex_dir.mkdir(parents=True, exist_ok=True)
tex.save(tex_dir / f"{NAME}.png")
glow.save(tex_dir / f"{NAME}_glowmask.png")

# ---------------------------------------------------------------- first-person arms (64x64 player skin layout)
skin = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
skin_glow = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
for (u, v) in ((40, 16), (32, 48)):
    w, h, d = 4, 12, 4
    regions = {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "east": (u, v + d, d, h),
               "front": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}
    for face, (x0, y0, fw, fh) in regions.items():
        for i in range(fw):
            for j in range(fh):
                fx, fy = (i + 0.5) / fw, (j + 0.5) / fh
                if fy > 0.85:
                    mat = "graphite"
                elif face in ("east", "west", "back") and fx < 0.4:
                    mat = "silver"
                elif face in ("front", "east", "west") and i == fw // 2 and 0.3 < fy < 0.8:
                    mat = "glow"
                else:
                    mat = "dark"
                rgb = colour(mat, fx, fy)
                skin.putpixel((x0 + i, y0 + j), (*rgb, 255))
                if mat == "glow":
                    skin_glow.putpixel((x0 + i, y0 + j), (*rgb, 255))
skin.save(tex_dir / f"{NAME}_arms.png")
skin_glow.save(tex_dir / f"{NAME}_arms_glowmask.png")

# ---------------------------------------------------------------- geo json
geo_bones = []
for b in bones:
    out = {"name": b["name"], "pivot": b["pivot"]}
    for k in ("parent", "rotation"):
        if k in b:
            out[k] = b[k]
    if b["cubes"]:
        out["cubes"] = [{"origin": c["origin"], "size": c["size"], "uv": c["uv"],
                         **({"pivot": c["pivot"], "rotation": c["rotation"]} if "rotation" in c else {})}
                        for c in b["cubes"]]
    geo_bones.append(out)
geo = {"format_version": "1.12.0", "minecraft:geometry": [{
    "description": {"identifier": f"geometry.{NAME}", "texture_width": LAYOUT, "texture_height": LAYOUT,
                    "visible_bounds_width": 4, "visible_bounds_height": 3, "visible_bounds_offset": [0, 1.5, 0]},
    "bones": geo_bones}]}
(ASSETS / "geo/entity").mkdir(parents=True, exist_ok=True)
(ASSETS / f"geo/entity/{NAME}.geo.json").write_text(json.dumps(geo, indent=1))


# ---------------------------------------------------------------- animations
# Rotation signs (checked in game): +x swings a hanging limb's end backward, lifts a backward-pointing one.
def keys(length, fn, steps=8):
    return {f"{length * k / steps:.4f}".rstrip("0").rstrip("."): fn(k / steps) for k in range(steps + 1)}


def sine(length, amp, phase=0.0, offset=0.0):
    return keys(length, lambda t: round(offset + amp * math.sin(2 * math.pi * t + phase), 3))


def channel(kind, x=0, y=0, z=0):
    chans = (x, y, z)
    times = sorted({t for c in chans if isinstance(c, dict) for t in c}, key=float)
    if not times:
        return {kind: {"vector": list(chans)}}
    return {kind: {t: {"vector": [c[t] if isinstance(c, dict) else c for c in chans]} for t in times}}


def rot(x=0, y=0, z=0):
    return channel("rotation", x, y, z)


def pos(x=0, y=0, z=0):
    return channel("position", x, y, z)


def merge(*parts):
    out = {}
    for p in parts:
        for k, v in p.items():
            out.setdefault(k, {}).update(v)
    return out


def tail(length, amp_y, amp_x, lift, lag=0.7):
    return {f"tail{i}": rot(x=sine(length, amp_x, -lag * i, lift if i == 1 else 0),
                            y=sine(length, amp_y * (0.6 + 0.2 * i), -lag * i)) for i in range(1, TAIL_N + 1)}


def fins(length, amp, lift):
    return {"fin_center": rot(x=sine(length, amp, 0, lift)),
            "fin_left": rot(x=sine(length, amp, 0.5, lift)), "fin_right": rot(x=sine(length, amp, 0.5, lift)),
            "fin_back": rot(x=sine(length, amp, 1.0, lift))}


def gait(length, legs, knee, arms, elbow, lean, bob, tail_lift):
    half = math.pi
    def leg_bones(side, ph):
        return {f"{side}_leg": rot(x=sine(length, legs, ph)),
                f"{side}_shin": rot(x=sine(length, knee, ph - 0.9, knee * 0.6)),
                f"{side}_foot": rot(x=sine(length, knee * 0.6, ph - 1.6)),
                f"{side}_toes": rot(x=sine(length, knee * 0.5, ph - 2.2))}
    return {
        "loop": True, "animation_length": length,
        "bones": merge(tail(length, 6, 4, tail_lift, 0.5), fins(length, 3, -lean * 0.4), leg_bones("right", 0), leg_bones("left", half), {
            "body": merge(rot(x=lean), pos(y=sine(length * 0.5, bob) if bob else 0)),
            "neck": rot(x=NECK_COUNTER * lean),
            "right_arm": rot(x=sine(length, arms, half)),
            "left_arm": rot(x=sine(length, arms)),
            "right_forearm": rot(x=-elbow), "left_forearm": rot(x=-elbow),
        }),
    }


anims = {
    "idle": {
        "loop": True, "animation_length": 3.0,
        "bones": merge(tail(3.0, 8, 3, 0, 0.6), fins(3.0, 2, 0), {
            "body": merge(pos(y=sine(3.0, 0.2)), rot(x=sine(3.0, 1, 0, 4))),
            "neck": rot(x=sine(3.0, 2, 1.0), y=sine(3.0, 4, 0.3)),
            "right_arm": rot(x=-6, z=sine(3.0, 2, 0, 5)), "left_arm": rot(x=-6, z=sine(3.0, 2, 0, -5)),
            "right_forearm": rot(x=-18), "left_forearm": rot(x=-18),
            "right_hand": rot(x=sine(3.0, 4, 2)), "left_hand": rot(x=sine(3.0, 4, 2.5)),
        }),
    },
    "walk": gait(0.9, 26, 16, 22, 20, 6, 0.3, -4),
    "run": gait(0.4, 50, 30, 50, 75, 28, 0.6, -24),
    "dash": {
        "loop": True, "animation_length": 0.3,
        "bones": merge(tail(0.3, 3, 2, -44, 0.4), fins(0.3, 2, 2), {
            "body": rot(x=48), "neck": rot(x=NECK_COUNTER * 48),
            "right_arm": rot(x=70, z=14), "left_arm": rot(x=70, z=-14),
            "right_forearm": rot(x=10), "left_forearm": rot(x=10),
            "right_leg": rot(x=sine(0.3, 65)), "left_leg": rot(x=sine(0.3, 65, math.pi)),
            "right_shin": rot(x=sine(0.3, 35, -0.9, 25)), "left_shin": rot(x=sine(0.3, 35, math.pi - 0.9, 25)),
        }),
    },
    "attack": {
        "animation_length": 0.3,
        "bones": {
            "right_arm": {"rotation": {"0": {"vector": [0, 0, 0]}, "0.07": {"vector": [-140, 30, 20]},
                                       "0.17": {"vector": [-30, -40, -20]}, "0.3": {"vector": [0, 0, 0]}}},
            "right_hand": {"rotation": {"0": {"vector": [0, 0, 0]}, "0.07": {"vector": [-30, 0, 0]},
                                        "0.17": {"vector": [20, 0, 0]}, "0.3": {"vector": [0, 0, 0]}}},
            "body": {"rotation": {"0": {"vector": [0, 0, 0]}, "0.08": {"vector": [0, 20, 0]},
                                  "0.18": {"vector": [8, -18, 0]}, "0.3": {"vector": [0, 0, 0]}}},
            "tail1": {"rotation": {"0": {"vector": [0, 0, 0]}, "0.1": {"vector": [0, -20, 0]},
                                   "0.2": {"vector": [0, 20, 0]}, "0.3": {"vector": [0, 0, 0]}}},
        },
    },
    "pose": {
        "animation_length": 1.5,
        "bones": {
            "body": {"rotation": {"0": {"vector": [25, 0, 0]}, "0.35": {"vector": [25, 0, 0]},
                                  "0.7": {"vector": [-6, 0, 0]}, "1.5": {"vector": [0, 0, 0]}},
                     "position": {"0": {"vector": [0, -2, 0]}, "0.35": {"vector": [0, -2, 0]},
                                  "0.7": {"vector": [0, 0.5, 0]}, "1.5": {"vector": [0, 0, 0]}}},
            "neck": {"rotation": {"0": {"vector": [-20, 0, 0]}, "0.7": {"vector": [-15, 0, 0]},
                                  "1.5": {"vector": [0, 0, 0]}}},
            "right_arm": {"rotation": {"0": {"vector": [-30, 0, 25]}, "0.7": {"vector": [-10, 0, 55]},
                                       "1.5": {"vector": [0, 0, 0]}}},
            "left_arm": {"rotation": {"0": {"vector": [-30, 0, -25]}, "0.7": {"vector": [-10, 0, -55]},
                                      "1.5": {"vector": [0, 0, 0]}}},
            "right_leg": {"rotation": {"0": {"vector": [-20, 0, 0]}, "0.5": {"vector": [-20, 0, 0]},
                                       "1.0": {"vector": [0, 0, 0]}}},
            "left_leg": {"rotation": {"0": {"vector": [-20, 0, 0]}, "0.5": {"vector": [-20, 0, 0]},
                                      "1.0": {"vector": [0, 0, 0]}}},
            "right_shin": {"rotation": {"0": {"vector": [30, 0, 0]}, "0.5": {"vector": [30, 0, 0]},
                                        "1.0": {"vector": [0, 0, 0]}}},
            "left_shin": {"rotation": {"0": {"vector": [30, 0, 0]}, "0.5": {"vector": [30, 0, 0]},
                                       "1.0": {"vector": [0, 0, 0]}}},
            "tail1": {"rotation": {"0": {"vector": [20, 0, 0]}, "0.5": {"vector": [35, 0, 0]},
                                   "1.5": {"vector": [0, 0, 0]}}},
            "tail3": {"rotation": {"0": {"vector": [0, 30, 0]}, "0.8": {"vector": [0, -25, 0]},
                                   "1.5": {"vector": [0, 0, 0]}}},
            "fin_center": {"rotation": {"0": {"vector": [-10, 0, 0]}, "0.7": {"vector": [10, 0, 0]},
                                        "1.5": {"vector": [0, 0, 0]}}},
        },
    },
}
anim_json = {"format_version": "1.8.0", "animations": {f"animation.{NAME}.{k}": v for k, v in anims.items()}}
(ASSETS / "animations/entity").mkdir(parents=True, exist_ok=True)
(ASSETS / f"animations/entity/{NAME}.animation.json").write_text(json.dumps(anim_json, indent=1))
print("cubes", len(cubes), "layout rows used", y + row_h, "of", LAYOUT)
