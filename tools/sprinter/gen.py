"""Generates the Sprinter form: GeckoLib model, animations, texture, glow mask and first-person arm skin.

Run from the repository root:  python3 tools/sprinter/gen.py
Design: a lean liquid-metal runner. Chrome body with amber glow (eyes, chest core, seams), running-blade
legs, fins on the forearms and liquid streamers trailing from the back of the head.
Model space is Bedrock/Blockbench pixels: y up, feet at 0, the front faces -z.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/alienshift"
TEX_W, TEX_H = 64, 64

# ---------------------------------------------------------------- palette
CHROME_HI = (236, 242, 247)
CHROME_MID = (176, 188, 199)
CHROME_LO = (104, 116, 130)
STEEL_HI = (200, 210, 220)
STEEL_LO = (70, 80, 94)
GUN = (52, 58, 68)
GUN_LO = (34, 38, 46)
AMBER = (255, 160, 40)
AMBER_CORE = (255, 228, 160)

# ---------------------------------------------------------------- model
# Each bone: name, parent, pivot, cubes. Each cube: origin (min corner), size (ints), material, glow
# decorations. Left side is mirrored from the right one below.
bones = []


def bone(name, parent, pivot, cubes=(), rotation=None):
    b = {"name": name, "pivot": list(pivot), "cubes": list(cubes)}
    if parent:
        b["parent"] = parent
    if rotation:
        b["rotation"] = list(rotation)
    bones.append(b)


def cube(origin, size, mat="chrome", deco=()):
    return {"origin": list(origin), "size": list(size), "mat": mat, "deco": set(deco)}


bone("root", None, (0, 0, 0))
bone("body", "root", (0, 13, 0), [
    cube((-2, 12.5, -1.5), (4, 5, 3), "gun"),                        # narrow waist
    cube((-4, 17, -2.5), (8, 6, 5), "chrome", {"chest_seam"}),       # chest
    cube((-5, 21, -2), (10, 2, 4), "chrome"),                        # shoulders
    cube((-1, 18.5, -3.5), (2, 2, 1), "glow"),                       # chest core
    cube((-3, 17.5, 2), (6, 4, 1), "steel"),                         # back plate
])
bone("neck", "body", (0, 23, 0), [cube((-1, 23, -1), (2, 2, 2), "gun")])
bone("head", "neck", (0, 25, -0.5), [
    cube((-2.5, 25, -3.5), (5, 5, 5), "chrome", {"eyes"}),          # face
    cube((-2, 25.5, 1.5), (4, 4, 2), "chrome"),                      # skull swept back
    cube((-1.5, 26, 3.5), (3, 3, 1), "chrome"),
    cube((-2, 25, -4.5), (4, 2, 1), "chrome"),                       # jaw
])
bone("streamer1", "head", (0, 28, 4.5), [cube((-1, 26.5, 4.5), (2, 2, 4), "steel", {"edge_glow"})])
bone("streamer2", "streamer1", (0, 27.5, 8.5), [cube((-0.5, 26.5, 8.5), (1, 2, 4), "steel", {"edge_glow"})])
bone("streamer3", "streamer2", (0, 27.5, 12.5), [
    cube((-0.5, 27, 12.5), (1, 1, 2), "steel"),
    cube((-1, 26.5, 14.5), (2, 2, 2), "chrome"),                      # droplet at the tip
])


def arm(side):
    s = -1 if side == "right" else 1
    x0 = -6.5 if side == "right" else 4.5          # min x of a 2-wide limb
    fin = -6 if side == "right" else 5
    bone(f"{side}_arm", "body", (5 * s, 22, 0), [cube((x0, 16, -1), (2, 6, 2), "chrome")])
    bone(f"{side}_forearm", f"{side}_arm", (5.5 * s, 16, 0), [
        cube((x0, 10, -1), (2, 6, 2), "chrome", {"front_line"}),
        cube((fin, 10, 1), (1, 6, 3), "steel", {"edge_glow"}),        # fin swept back behind the forearm
        cube((fin, 14, 4), (1, 2, 2), "steel"),
        cube((x0, 8, -1), (2, 2, 2), "gun"),                          # hand
    ])


def leg(side):
    """Digitigrade: thigh forward, shin back, then a curved running blade instead of a foot."""
    s = -1 if side == "right" else 1
    x0 = -3.5 if side == "right" else 0.5
    bone(f"{side}_leg", "root", (2 * s, HIP, 0), [cube((x0, HIP - 7, -1.5), (3, 7, 3), "chrome", {"front_line"})],
         rotation=(LEG_THIGH, 0, 0))
    bone(f"{side}_shin", f"{side}_leg", (2 * s, HIP - 6.5, 0), [cube((x0 + 0.5, HIP - 13.5, -1), (2, 7, 2), "steel")],
         rotation=(LEG_SHIN, 0, 0))
    bone(f"{side}_blade", f"{side}_shin", (2 * s, HIP - 13, 0), [
        cube((x0 + 0.5, HIP - 16, 0), (2, 3, 1), "gun"),               # heel curve
        cube((x0 + 0.5, HIP - 17, -3), (2, 1, 4), "steel", {"edge_glow"}),  # running blade
    ], rotation=(LEG_BLADE, 0, 0))


HIP = 16.5
LEG_THIGH, LEG_SHIN, LEG_BLADE = -25, 50, -25
arm("right"); arm("left")
# the upper body sits on longer legs: lift it
BODY_LIFT = 2.5
for b in bones:
    if b["name"] != "root":
        b["pivot"][1] += BODY_LIFT
        for c in b["cubes"]:
            c["origin"][1] += BODY_LIFT
leg("right"); leg("left")

# ---------------------------------------------------------------- UV packing (box UV)
cubes = [c for b in bones for c in b["cubes"]]
order = sorted(cubes, key=lambda c: -(c["size"][2] + c["size"][1]))
x = y = row_h = 0
for c in order:
    w, h, d = c["size"]
    bw, bh = 2 * (d + w), d + h
    if x + bw > TEX_W:
        x, y, row_h = 0, y + row_h, 0
    c["uv"] = [x, y]
    x += bw
    row_h = max(row_h, bh)
assert y + row_h <= TEX_H, "texture too small"

# ---------------------------------------------------------------- painting
tex = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
glow = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
rng = random.Random(7)


def lerp(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


SKY_HI, SKY_LO = (246, 250, 255), (190, 210, 232)
HORIZON = (58, 64, 78)
GROUND_HI, GROUND_LO = (150, 138, 124), (86, 80, 76)


def shade(mat, fx, fy, face):
    """Base colour of a texel; fx, fy in 0..1 across the face (fy=0 at the top)."""
    if mat == "glow":
        return lerp(AMBER_CORE, AMBER, min(1, 2 * math.hypot(fx - 0.5, fy - 0.5)))
    if mat == "gun":
        return lerp(GUN, GUN_LO, fy)
    if face == "top":
        base = lerp(SKY_HI, SKY_LO, 0.3 * fx)
    elif face == "bottom":
        base = GROUND_LO
    else:
        # polished metal mirrors the world: bright sky, a sharp dark horizon, warm ground below
        h = 0.42 + 0.08 * math.sin(fx * 3.1 + (1 if face in ("east", "west") else 0))
        if fy < h - 0.06:
            base = lerp(SKY_HI, SKY_LO, fy / h)
        elif fy < h + 0.06:
            base = HORIZON
        else:
            base = lerp(GROUND_HI, GROUND_LO, (fy - h) / (1 - h))
    if mat == "steel":
        base = lerp(base, (70, 84, 102), 0.35)
    band = math.exp(-((fx - 0.25) ** 2) / 0.01)  # vertical specular streak
    base = lerp(base, (255, 255, 255), 0.35 * band)
    n = rng.uniform(-4, 4)
    return tuple(max(0, min(255, round(v + n))) for v in base)


def faces(c):
    w, h, d = c["size"]
    u, v = c["uv"]
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "east": (u, v + d, d, h),
        "front": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h),
        "back": (u + 2 * d + w, v + d, w, h),
    }


def put(img, px, py, rgb, a=255):
    img.putpixel((px, py), (*rgb, a))


for c in cubes:
    for face, (fx0, fy0, fw, fh) in faces(c).items():
        for i in range(fw):
            for j in range(fh):
                put(tex, fx0 + i, fy0 + j, shade(c["mat"], (i + 0.5) / fw, (j + 0.5) / fh, face))
                if c["mat"] == "glow":
                    put(glow, fx0 + i, fy0 + j, shade("glow", (i + 0.5) / fw, (j + 0.5) / fh, face))
        deco = c["deco"]
        if face == "front" and "eyes" in deco:
            for ex in (1, fw - 2):
                for ey in (2,):
                    put(tex, fx0 + ex, fy0 + ey, AMBER_CORE); put(glow, fx0 + ex, fy0 + ey, AMBER_CORE)
            for ex in range(fw):  # dark band behind the eyes
                if ex not in (1, fw - 2):
                    put(tex, fx0 + ex, fy0 + 2, GUN)
        if face == "front" and "chest_seam" in deco:
            for j in range(fh):  # amber seam down the sternum, split around the core
                if j < 1 or j > 3:
                    cx = fx0 + fw // 2 - (1 if j % 2 else 0)
                    put(tex, cx, fy0 + j, AMBER); put(glow, cx, fy0 + j, AMBER)
            for i in range(fw):  # pectoral line
                put(tex, fx0 + i, fy0 + 1, lerp(CHROME_LO, GUN, 0.5))
        if face == "front" and "front_line" in deco:
            cx = fx0 + fw // 2
            for j in range(1, fh - 1):
                put(tex, cx, fy0 + j, AMBER); put(glow, cx, fy0 + j, AMBER)
        if "edge_glow" in deco and face in ("east", "west", "front", "back"):
            for i in range(fw):  # glowing lower edge
                put(tex, fx0 + i, fy0 + fh - 1, AMBER); put(glow, fx0 + i, fy0 + fh - 1, AMBER)

tex_dir = ASSETS / "textures/entity"
tex_dir.mkdir(parents=True, exist_ok=True)
tex.save(tex_dir / "sprinter.png")
glow.save(tex_dir / "sprinter_glowmask.png")

# ---------------------------------------------------------------- first-person arms (player skin layout)
skin = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
skin_glow = Image.new("RGBA", (64, 64), (0, 0, 0, 0))


def skin_arm(u, v, w=4, h=12, d=4):
    fake = {"size": [w, h, d], "uv": [u, v]}
    for face, (fx0, fy0, fw, fh) in faces(fake).items():
        for i in range(fw):
            for j in range(fh):
                mat = "gun" if j >= fh - 2 else "chrome"
                put(skin, fx0 + i, fy0 + j, shade(mat, (i + 0.5) / fw, (j + 0.5) / fh, face))
        if face in ("front", "east", "west", "back"):
            for j in range(4, fh - 3):
                put(skin, fx0 + fw // 2, fy0 + j, AMBER)
                put(skin_glow, fx0 + fw // 2, fy0 + j, AMBER)


skin_arm(40, 16)   # right arm
skin_arm(32, 48)   # left arm
skin.save(tex_dir / "sprinter_arms.png")
skin_glow.save(tex_dir / "sprinter_arms_glowmask.png")

# ---------------------------------------------------------------- geo json
geo_bones = []
for b in bones:
    out = {"name": b["name"], "pivot": b["pivot"]}
    if "parent" in b:
        out["parent"] = b["parent"]
    if "rotation" in b:
        out["rotation"] = b["rotation"]
    if b["cubes"]:
        out["cubes"] = [{"origin": c["origin"], "size": c["size"], "uv": c["uv"]} for c in b["cubes"]]
    geo_bones.append(out)
geo = {"format_version": "1.12.0", "minecraft:geometry": [{
    "description": {"identifier": "geometry.sprinter", "texture_width": TEX_W, "texture_height": TEX_H,
                    "visible_bounds_width": 3, "visible_bounds_height": 3, "visible_bounds_offset": [0, 1.5, 0]},
    "bones": geo_bones}]}
(ASSETS / "geo/entity").mkdir(parents=True, exist_ok=True)
(ASSETS / "geo/entity/sprinter.geo.json").write_text(json.dumps(geo, indent=1))

# ---------------------------------------------------------------- animations
def wave(length, amp, phase=0.0, offset=0.0, steps=8):
    """Sine keyframes over one loop: {time: value}."""
    return {f"{length * k / steps:.4f}".rstrip("0").rstrip("."):
            round(offset + amp * math.sin(2 * math.pi * k / steps + phase), 3) for k in range(steps + 1)}


def rot(x=None, y=None, z=None):
    """Combine per-axis keyframe dicts (or constants) into a rotation channel."""
    chans = [a if a is not None else 0 for a in (x, y, z)]
    if all(not isinstance(c, dict) for c in chans):
        return {"rotation": {"vector": chans}}
    times = sorted({t for c in chans if isinstance(c, dict) for t in c}, key=float)
    return {"rotation": {t: {"vector": [c[t] if isinstance(c, dict) else c for c in chans]} for t in times}}


def merge(*parts):
    out = {}
    for p in parts:
        out.update(p)
    return out


def pos(x=None, y=None, z=None):
    chans = [a if a is not None else 0 for a in (x, y, z)]
    times = sorted({t for c in chans if isinstance(c, dict) for t in c}, key=float)
    if not times:
        return {"position": {"vector": chans}}
    return {"position": {t: {"vector": [c[t] if isinstance(c, dict) else c for c in chans]} for t in times}}


def streamers(length, amp, lift):
    return {
        "streamer1": rot(x=wave(length, amp * 0.5, 0, lift), y=wave(length, amp, 0.0)),
        "streamer2": rot(x=wave(length, amp * 0.6, 0.8, lift * 0.5), y=wave(length, amp * 1.3, 0.9)),
        "streamer3": rot(x=wave(length, amp * 0.7, 1.6), y=wave(length, amp * 1.6, 1.8)),
    }


def gait(length, legs, knee, arms, elbow, lean, bob, stream_amp, stream_lift):
    half = math.pi
    return {
        "loop": True, "animation_length": length,
        "bones": merge(streamers(length, stream_amp, stream_lift), {
            "body": merge(rot(x=lean), pos(y=wave(length, bob, 0, 0, 8) if bob else None)),
            "head": rot(x=-0.8 * lean),
            "right_leg": rot(x=wave(length, legs)),
            "left_leg": rot(x=wave(length, legs, half)),
            "right_shin": rot(x=wave(length, knee, -0.9, knee)),
            "left_shin": rot(x=wave(length, knee, half - 0.9, knee)),
            "right_arm": rot(x=wave(length, arms, half)),
            "left_arm": rot(x=wave(length, arms)),
            "right_forearm": rot(x=-elbow),
            "left_forearm": rot(x=-elbow),
        }),
    }


anims = {
    "idle": {
        "loop": True, "animation_length": 2.4,
        "bones": merge(streamers(2.4, 6, 4), {
            "body": pos(y=wave(2.4, 0.25)),
            "right_arm": rot(z=wave(2.4, 2, 0, 4)),
            "left_arm": rot(z=wave(2.4, 2, 0, -4)),
            "right_forearm": rot(x=-10),
            "left_forearm": rot(x=-10),
            "right_shin": rot(x=8), "left_shin": rot(x=8),
            "right_leg": rot(x=-6), "left_leg": rot(x=-6),
        }),
    },
    "walk": gait(0.9, 28, 18, 24, 18, 4, 0.3, 8, 0),
    "run": gait(0.45, 55, 35, 55, 70, 18, 0.6, 7, -12),
    "dash": {
        "loop": True, "animation_length": 0.3,
        "bones": merge(streamers(0.3, 3, -14), {
            "body": rot(x=38),
            "head": rot(x=-30),
            "right_arm": rot(x=55, z=10), "left_arm": rot(x=55, z=-10),
            "right_forearm": rot(x=-10), "left_forearm": rot(x=-10),
            "right_leg": rot(x=wave(0.3, 70)), "left_leg": rot(x=wave(0.3, 70, math.pi)),
            "right_shin": rot(x=wave(0.3, 40, -0.9, 40)), "left_shin": rot(x=wave(0.3, 40, math.pi - 0.9, 40)),
        }),
    },
    "attack": {
        "animation_length": 0.3,
        "bones": {
            "right_arm": {"rotation": {"0": {"vector": [0, 0, 0]}, "0.08": {"vector": [-150, 20, 10]},
                                       "0.18": {"vector": [-40, -30, -10]}, "0.3": {"vector": [0, 0, 0]}}},
            "right_forearm": {"rotation": {"0": {"vector": [0, 0, 0]}, "0.08": {"vector": [-40, 0, 0]},
                                           "0.18": {"vector": [0, 0, 0]}}},
            "body": {"rotation": {"0": {"vector": [0, 0, 0]}, "0.1": {"vector": [0, 18, 0]},
                                  "0.2": {"vector": [6, -15, 0]}, "0.3": {"vector": [0, 0, 0]}}},
        },
    },
    "pose": {
        "animation_length": 1.5,
        "bones": {
            "body": {"rotation": {"0": {"vector": [22, 0, 0]}, "0.35": {"vector": [22, 0, 0]},
                                  "0.7": {"vector": [-8, 0, 0]}, "1.5": {"vector": [0, 0, 0]}},
                     "position": {"0": {"vector": [0, -1.5, 0]}, "0.35": {"vector": [0, -1.5, 0]},
                                  "0.7": {"vector": [0, 0.5, 0]}, "1.5": {"vector": [0, 0, 0]}}},
            "right_arm": {"rotation": {"0": {"vector": [-20, 0, 30]}, "0.7": {"vector": [0, 0, 70]},
                                       "1.5": {"vector": [0, 0, 0]}}},
            "left_arm": {"rotation": {"0": {"vector": [-20, 0, -30]}, "0.7": {"vector": [0, 0, -70]},
                                      "1.5": {"vector": [0, 0, 0]}}},
            "right_leg": {"rotation": {"0": {"vector": [-22, 0, 0]}, "0.5": {"vector": [-22, 0, 0]},
                                       "1.0": {"vector": [0, 0, 0]}}},
            "left_leg": {"rotation": {"0": {"vector": [-22, 0, 0]}, "0.5": {"vector": [-22, 0, 0]},
                                      "1.0": {"vector": [0, 0, 0]}}},
            "right_shin": {"rotation": {"0": {"vector": [35, 0, 0]}, "0.5": {"vector": [35, 0, 0]},
                                        "1.0": {"vector": [0, 0, 0]}}},
            "left_shin": {"rotation": {"0": {"vector": [35, 0, 0]}, "0.5": {"vector": [35, 0, 0]},
                                       "1.0": {"vector": [0, 0, 0]}}},
            "streamer1": {"rotation": {"0": {"vector": [40, 0, 0]}, "0.7": {"vector": [-20, 0, 0]},
                                       "1.5": {"vector": [0, 0, 0]}}},
        },
    },
}
anim_json = {"format_version": "1.8.0",
             "animations": {f"animation.sprinter.{k}": v for k, v in anims.items()}}
(ASSETS / "animations/entity").mkdir(parents=True, exist_ok=True)
(ASSETS / "animations/entity/sprinter.animation.json").write_text(json.dumps(anim_json, indent=1))
print("cubes", len(cubes), "texture rows used", y + row_h)
