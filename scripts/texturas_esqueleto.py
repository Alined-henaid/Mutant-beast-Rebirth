#!/usr/bin/env python3
"""Pinta la ropa, la ballesta y las trampas del esqueleto mutante a partir de los cubos de HunterModels.java.
Reparte las coordenadas de textura y las escribe en ese mismo archivo. Tambien crea la llama del ojo y la red.
Requiere: python-numpy python-pillow. Uso: python scripts/texturas_esqueleto.py"""
import re
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
MODEL = ROOT / "src/main/java/com/mutantrework/client/skeleton/HunterModels.java"
OUT = ROOT / "src/main/resources/assets/mutantrework/textures/entity"
SIZE = 256
rng = np.random.default_rng(1211)

BOX = re.compile(r"box\((\w+, \w+), (\d+), (\d+), ((?:[^,()]+, ){3})(\d+), (\d+), (\d+), (-?[\d.]+F)\); // (\w+)")
source = MODEL.read_text()
boxes = [(i, *map(int, (m[5], m[6], m[7])), m[9]) for i, m in enumerate(BOX.finditer(source))]
assert len(boxes) == source.count("; // "), "Algun cubo no tiene el formato esperado"

place, x, y, shelf = {}, 0, 0, 0
for i, w, h, d, _ in sorted(boxes, key=lambda b: (-(b[2] + b[3]), -b[1])):
    if x + 2 * (w + d) > SIZE:
        x, y, shelf = 0, y + shelf, 0
    place[i] = (x, y)
    x += 2 * (w + d)
    shelf = max(shelf, h + d)
assert y + shelf <= SIZE, "La textura se quedo pequena"

count = iter(range(len(boxes)))


def write_uv(m):
    u, v = place[next(count)]
    return f"box({m[1]}, {u}, {v}, {m[4]}{m[5]}, {m[6]}, {m[7]}, {m[8]}); // {m[9]}"


MODEL.write_text(BOX.sub(write_uv, source))

base = np.zeros((SIZE, SIZE, 4))
glow = np.zeros((SIZE, SIZE, 4))
rgb8 = lambda *c: np.array(c, float)
COLOR = {
    "tela": rgb8(47, 50, 42), "harapo": rgb8(43, 45, 38), "cuero": rgb8(74, 50, 34), "bolsa": rgb8(88, 68, 44),
    "correa": rgb8(58, 40, 29), "carcaj": rgb8(66, 44, 31), "venda": rgb8(142, 128, 102), "brazal": rgb8(70, 48, 34),
    "hombrera": rgb8(64, 46, 34), "pantalon": rgb8(60, 58, 44), "bota": rgb8(48, 36, 28), "metal": rgb8(96, 100, 106),
    "granada": rgb8(66, 78, 50), "polimero": rgb8(35, 36, 40), "riel": rgb8(41, 42, 47), "goma": rgb8(26, 26, 29),
    "polea": rgb8(30, 31, 35), "camo": rgb8(122, 104, 80), "cuerda": rgb8(120, 122, 126), "tubo": rgb8(42, 44, 50),
    "pluma": rgb8(44, 214, 108), "punta": rgb8(150, 156, 166), "carga": rgb8(150, 42, 30), "hueso": rgb8(206, 198, 172),
    "enterrada": rgb8(200, 200, 200), "oxido": rgb8(92, 66, 50), "diente": rgb8(158, 154, 148), "sombra": rgb8(9, 10, 12),
    "acero": rgb8(150, 158, 170), "foco": rgb8(127, 200, 255),
}
# Ultima etapa: ropa casi negra, brazales, hombreras y flechas de acero, plumas moradas
END = {
    "tela": rgb8(34, 31, 40), "harapo": rgb8(40, 30, 48), "cuero": rgb8(46, 42, 48), "bolsa": rgb8(56, 50, 58),
    "correa": rgb8(38, 34, 40), "carcaj": rgb8(42, 38, 46), "venda": rgb8(72, 66, 78), "brazal": rgb8(118, 124, 136),
    "hombrera": rgb8(92, 97, 108), "pantalon": rgb8(38, 36, 44), "bota": rgb8(52, 52, 60), "metal": rgb8(168, 175, 188),
    "granada": rgb8(70, 58, 84), "tubo": rgb8(140, 147, 160), "pluma": rgb8(156, 72, 235), "punta": rgb8(196, 203, 216),
    "hueso": rgb8(58, 56, 62), "polea": rgb8(120, 126, 138), "riel": rgb8(62, 64, 74),
}
STEEL_COLOR = {**COLOR, **END}
LIGHTS = {"ojo": (rgb8(150, 232, 255), rgb8(70, 190, 255)), "lente": (rgb8(60, 130, 160), rgb8(30, 90, 120)),
          "alarma": (rgb8(255, 90, 50), rgb8(255, 60, 25))}
LIGHT = {"top": 1.18, "bottom": 0.62, "front": 1.0, "back": 0.88, "right": 0.92, "left": 0.92}


def grain(h, w, amount):
    return 1 + rng.normal(0, amount, (h, w))


def bevel(h, w, hard=0.25):
    s = np.ones((h, w))
    if h > 2:
        s[0] += hard
        s[-1] -= hard
    if w > 2:
        s[:, 0] += hard * 0.4
        s[:, -1] -= hard * 0.6
    return s


def blotches(h, w, scale):
    """Manchas suaves de 0 a 1."""
    small = rng.random((h // scale + 3, w // scale + 3))
    img = Image.fromarray((small * 255).astype(np.uint8)).resize((w + 2 * scale, h + 2 * scale), Image.BICUBIC)
    return np.asarray(img, float)[scale:scale + h, scale:scale + w] / 255


def cloth(color, h, w):
    # Pliegues verticales y trama
    fold = 0.10 * np.sin(np.arange(w) * 1.35 + rng.random() * 6)[None, :] + 0.07 * np.sin(np.arange(w) * 0.55)[None, :]
    weave = 0.05 * ((np.add.outer(np.arange(h), np.arange(w)) % 2) - 0.5)
    v = (np.arange(h)[:, None] + 0.5) / h
    out = color * ((1.10 - 0.26 * v + fold + weave) * grain(h, w, 0.045))[..., None]
    stain = blotches(h, w, 4)
    out = np.where((stain > 0.62)[..., None], out * 0.80, out)
    return out


def face(name, h, w, material):
    alpha = np.ones((h, w))
    color = COLOR.get(material)
    v = (np.arange(h)[:, None] + 0.5) / h
    if material in LIGHTS:
        rgb = np.broadcast_to(LIGHTS[material][0], (h, w, 3)).copy()
        return rgb, alpha, np.broadcast_to(LIGHTS[material][1], (h, w, 3)).copy()
    if material in ("tela", "harapo"):
        rgb = cloth(color, h, w)
        if h > 3 and w > 3 and name not in ("top", "bottom"):
            rgb[0] *= 1.25
            if material == "tela":
                rgb[-1] *= 0.72
        if material == "harapo" and h > 3:
            # Borde inferior roto
            for j in range(w):
                cut = int(rng.integers(0, max(2, h // 3)))
                if cut:
                    alpha[h - cut:, j] = 0
        if material == "harapo" and name == "bottom":
            alpha[:] = 0
    elif material in ("cuero", "bolsa", "correa", "carcaj", "brazal", "hombrera", "bota"):
        rgb = color * (bevel(h, w) * grain(h, w, 0.06) * (1.08 - 0.2 * v))[..., None]
        wear = blotches(h, w, 3)
        rgb = np.where((wear > 0.70)[..., None], rgb * 1.22, rgb)
        if name not in ("top", "bottom"):
            if material == "bolsa" and h > 3:
                rgb[h // 3] *= 0.6
                rgb[h // 3 + (h > 4), w // 2] = COLOR["metal"] * 1.3
            if material in ("brazal", "bota") and h > 5:
                for i in range(1, h - 1, 3):
                    rgb[i] = COLOR["correa"] * 0.75
                    if name in ("front", "left"):
                        rgb[i, w // 2] = COLOR["metal"] * 1.3
            if material == "correa" and w > 4:
                rgb[0, ::2] *= 1.35
                rgb[-1, ::2] *= 1.35
            if material == "carcaj" and h > 6:
                rgb[:, 1] *= 0.7
                rgb[:, -2] *= 0.7
                rgb[h // 2 - 1:h // 2 + 1] = COLOR["correa"] * 0.8
            if material == "hombrera" and w > 4:
                rgb[h - 2, 1::2] = COLOR["metal"] * 1.2
    elif material == "pantalon":
        a, b = blotches(h, w, 3), blotches(h, w, 3)
        rgb = np.where((a > 0.58)[..., None], rgb8(42, 44, 34), color)
        rgb = np.where((b > 0.64)[..., None], rgb8(82, 72, 52), rgb) * grain(h, w, 0.05)[..., None]
        rgb = rgb * (1.08 - 0.25 * v)[..., None]
    elif material == "camo":
        a, b, c = blotches(h, w, 2), blotches(h, w, 2), blotches(h, w, 2)
        rgb = np.where((a > 0.55)[..., None], rgb8(74, 58, 42), color)
        rgb = np.where((b > 0.62)[..., None], rgb8(176, 160, 130), rgb)
        rgb = np.where((c > 0.68)[..., None], rgb8(52, 58, 38), rgb) * grain(h, w, 0.05)[..., None]
    elif material == "venda":
        rgb = color * (grain(h, w, 0.06) * np.where(np.arange(h) % 2 == 0, 1.06, 0.78)[:, None])[..., None]
    elif material == "granada":
        rgb = color * (bevel(h, w) * grain(h, w, 0.05))[..., None]
        rgb[1::2] *= 0.72
        rgb[:, 1::2] *= 0.84
    elif material == "riel":
        rgb = color * (bevel(h, w, 0.35) * grain(h, w, 0.04))[..., None]
        if name in ("left", "right") and w > 8 and h > 2:
            for j in range(2, w - 4, 6):
                rgb[1, j:j + 4] *= 0.3
        if name in ("top", "bottom") and h > 8:
            rgb[::2] *= 0.72
        if name in ("left", "right") and h == 1:
            rgb[:, ::2] *= 0.5
    elif material in ("polimero", "goma", "polea"):
        rgb = color * (bevel(h, w, 0.4) * grain(h, w, 0.05))[..., None]
        if material == "goma" and h > 3:
            rgb[1::2] *= 0.75
        if material == "polea" and h > 3 and w > 3:
            rgb[h // 2, :] *= 1.9
            rgb[:, w // 2] *= 1.9
            alpha[1, 1] = alpha[1, -2] = alpha[-2, 1] = alpha[-2, -2] = 0
    elif material == "tubo":
        rgb = color * grain(h, w, 0.04)[..., None]
        long = max(h, w)
        if long > 5 and COLOR is not STEEL_COLOR:
            t = (np.arange(long) + 0.5) / long
            white = (t > 0.55) & (t < 0.78)
            if w >= h:
                rgb[:, white] = rgb8(212, 216, 220)
            else:
                rgb[white] = rgb8(212, 216, 220)
    elif material == "pluma":
        rgb = color * (grain(h, w, 0.07) * np.where(np.add.outer(np.arange(h), np.arange(w)) % 3 == 0, 0.78, 1.0))[..., None]
        if h > 2 and w > 2 and max(h, w) > 3:
            rgb[-1] = rgb8(20, 22, 26)
    elif material == "carga":
        stripe = (np.add.outer(np.arange(h), np.arange(w)) // 2) % 2 == 0
        rgb = np.where(stripe[..., None], color, rgb8(34, 32, 32)) * (bevel(h, w) * grain(h, w, 0.05))[..., None]
    elif material == "acero":
        # Cepillado en horizontal, con canto claro y remaches en las esquinas
        brushed = 1 + rng.normal(0, 0.05, (h, 1)) + rng.normal(0, 0.025, (h, w))
        rgb = color * (bevel(h, w, 0.35) * brushed * (1.12 - 0.3 * v))[..., None]
        if h > 4 and w > 4:
            for i, j in ((1, 1), (1, w - 2), (h - 2, 1), (h - 2, w - 2)):
                rgb[i, j] = rgb8(86, 90, 100)
        if h > 3 and w > 3:
            scratch = blotches(h, w, 3)
            rgb = np.where((scratch > 0.72)[..., None], rgb * 0.78, rgb)
    elif material == "sombra":
        rgb = color * grain(h, w, 0.1)[..., None]
        if name == "front" and h >= 9 and w >= 8:
            # El craneo apenas se adivina
            skull = np.array(["..####..", ".######.", "########", "#..##..#", "#..##..#", "###..###", ".######.", ".#.##.#.", "..#..#.."])
            for i in range(9):
                for j in range(8):
                    rgb[i, j] = rgb8(25, 26, 28) * (1.1 - i * 0.05) if skull[i][j] == "#" else rgb8(4, 4, 6)
    elif material == "enterrada":
        # Casi blanca: el juego la tine con el color del bloque
        rgb = color * (bevel(h, w, 0.15) * grain(h, w, 0.10))[..., None]
        if name == "top" and h > 4:
            rgb[blotches(h, w, 2) > 0.62] *= 0.78
    elif material == "foco":
        light = np.full((h, w, 3), rgb8(127, 200, 255))
        return light, alpha, light
    elif material == "oxido":
        rgb = color * grain(h, w, 0.12)[..., None]
        rgb[rng.random((h, w)) < 0.25] = rgb8(122, 74, 44)
    else:
        rgb = color * (bevel(h, w) * grain(h, w, 0.06) * (1.1 - 0.25 * v))[..., None]
        if material == "diente" and h > 1:
            rgb[0] *= 1.25
            rgb[-1] = COLOR["oxido"]
    return rgb, alpha, None


def paint(base, glow):
    for i, w, h, d, material in boxes:
        u, v = place[i]
        faces = {"top": (u + d, v, d, w), "bottom": (u + d + w, v, d, w), "right": (u, v + d, h, d),
                 "front": (u + d, v + d, h, w), "left": (u + d + w, v + d, h, d), "back": (u + 2 * d + w, v + d, h, w)}
        for name, (fu, fv, fh, fw) in faces.items():
            rgb, alpha, light = face(name, fh, fw, material)
            area = np.s_[fv:fv + fh, fu:fu + fw]
            base[area][..., :3] = rgb * (1 if light is not None else LIGHT[name])
            base[area][..., 3] = alpha * 255
            if light is not None:
                glow[area][..., :3] = light


def save(name, data):
    Image.fromarray(np.clip(data, 0, 255).astype(np.uint8), "RGBA").save(OUT / f"{name}.png", optimize=True)


OUT.mkdir(parents=True, exist_ok=True)
paint(base, glow)
glow[..., 3] = 255
save("skeleton_gear", base)
save("skeleton_gear_glow", glow)
COLOR = STEEL_COLOR
rng = np.random.default_rng(1211)
base = np.zeros((SIZE, SIZE, 4))
paint(base, np.zeros((SIZE, SIZE, 4)))
save("skeleton_gear_end", base)

# Llama del ojo: 8 cuadros de 16x32 en fila, sobre negro. Se repite sin salto
FRAMES, W, H = 8, 16, 32
flame = np.zeros((H, W * FRAMES, 4))
flame[..., 3] = 255
for f in range(FRAMES):
    phase = f / FRAMES * 2 * np.pi
    for i in range(H):
        t = 1 - (i + 0.5) / H  # 0 abajo, 1 en la punta
        sway = 2.6 * t * np.sin(phase + t * 5.0) + 1.0 * t * np.sin(2 * phase + t * 9.0)
        width = 5.2 * (1 - t) ** 0.8 * min(1, t * 7 + 0.45) * (1 + 0.18 * np.sin(phase * 2 + t * 11))
        for j in range(W):
            r = abs(j + 0.5 - W / 2 - sway) / max(width, 0.01)
            if r < 1:
                core = max(0, 1 - r * 1.7) * (1 - t) ** 0.5
                edge = np.ceil((1 - r) * 4) / 4 * (1 - t ** 2)
                flame[i, f * W + j, :3] = rgb8(24, 120, 220) * edge + rgb8(190, 225, 235) * core
save("hunter_flame", flame)

# Red: rombos de cuerda de 32x32 que se repiten
net = np.zeros((32, 32, 4))
for i in range(32):
    for j in range(32):
        for k in ((i + j) % 8, (i - j) % 8):
            if k in (0, 1):
                net[i, j] = [*(rgb8(172, 160, 130) * (1.1 if k == 0 else 0.68) * rng.uniform(0.9, 1.08)), 255]
        if (i + j) % 8 in (0, 1) and (i - j) % 8 in (0, 1):
            net[i, j] = [118, 104, 78, 255]
save("hunter_net", net)
print(f"{len(boxes)} cubos pintados; la textura ocupa {y + shelf} de {SIZE} filas")
