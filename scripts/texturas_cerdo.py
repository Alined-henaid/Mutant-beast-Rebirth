#!/usr/bin/env python3
"""Pinta los jinetes, la armadura del cerdo arana y sus artilugios a partir de los cubos de PigModels.java.
Reparte las coordenadas de textura y las escribe en ese mismo archivo.
Requiere: python-numpy python-pillow. Uso: python scripts/texturas_cerdo.py"""
import re
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
MODEL = ROOT / "src/main/java/com/mutantrework/client/pig/PigModels.java"
OUT = ROOT / "src/main/resources/assets/mutantrework/textures/entity"
SIZE = 128
rng = np.random.default_rng(33)

BOX = re.compile(r"box\((\w+, [\w ]+(?:== 1)?), (\d+), (\d+), (.+?, )(\d+), (\d+), (\d+), (-?[\d.]+F)\); // (\w+)")
source = MODEL.read_text()
boxes = [(i, *map(int, (m[5], m[6], m[7])), m[9]) for i, m in enumerate(BOX.finditer(source))]
assert len(boxes) == source.count("; // "), "Algun cubo no tiene el formato esperado"

# Los cubos iguales del mismo material comparten sitio
place, seen, x, y, shelf = {}, {}, 0, 0, 0
for i, w, h, d, material in sorted(boxes, key=lambda b: (-(b[2] + b[3]), -b[1])):
    if (w, h, d, material) not in seen:
        if x + 2 * (w + d) > SIZE:
            x, y, shelf = 0, y + shelf, 0
        seen[w, h, d, material] = (x, y)
        x += 2 * (w + d)
        shelf = max(shelf, h + d)
    place[i] = seen[w, h, d, material]
assert y + shelf <= SIZE, f"La textura se quedo pequena: {y + shelf}"

count = iter(range(len(boxes)))


def write_uv(m):
    u, v = place[next(count)]
    return f"box({m[1]}, {u}, {v}, {m[4]}{m[5]}, {m[6]}, {m[7]}, {m[8]}); // {m[9]}"


MODEL.write_text(BOX.sub(write_uv, source))

base = np.zeros((SIZE, SIZE, 4))
glow = np.zeros((SIZE, SIZE, 4))
hexa = lambda s: np.array([int(s[k:k + 2], 16) for k in (0, 2, 4)], float)
BONE, HOOD, WINE = hexa("E3D3A4"), hexa("33363B"), hexa("6E2A2E")
LEATHER, STEEL, BLACK = hexa("6B4226"), hexa("8A9096"), hexa("24272B")
RED, HOT, RUST = hexa("FF2A1A"), hexa("FFD9C2"), hexa("7A4526")
LIGHT = {"top": 1.15, "bottom": 0.62, "front": 1.0, "back": 0.88, "right": 0.92, "left": 0.92}


def tone(color, h, w, hard=0.2, noise=0.05):
    s = 1 + rng.normal(0, noise, (h, w))
    if h > 2:
        s[0] += hard
        s[-1] -= hard
    if w > 2:
        s[:, 0] += hard * 0.4
        s[:, -1] -= hard * 0.6
    return color * s[..., None]


def steel(h, w):
    """Acero gastado: rayones, abolladuras y algo de oxido."""
    rgb = tone(STEEL * 0.88, h, w, 0.3)
    if h > 2 and w > 2:
        for _ in range(max(1, h * w // 14)):
            i, j = rng.integers(0, h), rng.integers(0, w - 1)
            rgb[i, j:j + 2] *= rng.choice([0.6, 1.3])
        rgb[rng.random((h, w)) > 0.92] = RUST
        if h > 4 and w > 4:
            rgb[[1, 1, -2, -2], [1, -2, 1, -2]] = STEEL * 1.3
    return rgb


def skull(name, h, w):
    rgb = tone(BONE, h, w, 0.12, 0.04)
    if name == "front":
        rgb[2:4, 1:3] = rgb[2:4, 4:6] = BLACK * 0.5
        rgb[4, 3] = BLACK * 0.6
        rgb[5:, 1:6:2] = BONE * 0.55
    return rgb


def face(name, h, w, material):
    alpha, light = np.ones((h, w)), None
    side = name not in ("top", "bottom")
    if h == 0 or w == 0:
        return np.zeros((h, w, 3)), alpha, None
    if material == "hueso":
        rgb = tone(BONE, h, w, 0.12, 0.05)
        if h > 5:
            rgb[rng.integers(1, h - 1), :] *= 0.8
    elif material == "costillas":
        rgb = tone(BONE, h, w, 0.1)
        if side:
            rgb[1::2] = BLACK * 0.8
            rgb[:, w // 2] = BONE * 0.95
    elif material == "craneo":
        rgb = skull(name, h, w)
    elif material == "acero":
        rgb = steel(h, w)
    elif material == "pulido":
        # Acero nuevo de la etapa End: azulado, con filo claro y remaches
        rgb = tone(hexa("7F8C99"), h, w, 0.35, 0.03)
        if h > 2 and w > 3:
            rgb[0] = hexa("C4D0DA")
            rgb[h // 2, 1::3] = hexa("55606B")
        if h > 3 and w > 3:
            rgb[[1, 1, -2, -2], [1, -2, 1, -2]] = hexa("DCE4EA")
    elif material == "hoja":
        rgb = tone(hexa("C9CFD4"), h, w, 0.25, 0.03)
    elif material == "capucha":
        rgb = tone(HOOD, h, w, 0.15, 0.08)
        if h > 4 and w > 4:
            rgb[:, ::3] *= 0.85
    elif material == "vino":
        # Tela rota por abajo
        rgb = tone(WINE, h, w, 0.1, 0.07)
        rgb[:, 1::2] *= 0.86
        for j in range(w):
            alpha[h - rng.integers(0, 4):, j] = 0
    elif material in ("cuero", "carcaj", "funda", "bolsillo"):
        rgb = tone(LEATHER * (0.9 if material == "carcaj" else 1.0), h, w, 0.2, 0.07)
        if side and h > 2:
            rgb[1] *= 0.65
        if material == "carcaj" and side:
            rgb[:, w // 2] = STEEL * 0.8
        if material == "bolsillo" and side:
            rgb[1, w // 2] = STEEL
    elif material == "correa":
        rgb = tone(LEATHER * 0.62, h, w, 0.15)
        if h > 6 and side:
            rgb[2::4, w // 2] = STEEL * 0.9
        # Las cinchas solo se ven por el borde
        if min(h, w) > 6:
            alpha[2:-2, 2:-2] = 0
    elif material == "hebilla":
        rgb = tone(hexa("B9A36A"), h, w, 0.3)
    elif material == "negro":
        rgb = tone(BLACK * 1.25, h, w, 0.35, 0.05)
    elif material == "visor":
        rgb = tone(BLACK * 1.6, h, w, 0.3)
    elif material == "radio":
        rgb = tone(BLACK * 1.3, h, w, 0.2)
        if name == "front":
            rgb[1] = STEEL * 0.7
            light = np.zeros((h, w, 3))
            rgb[0, 0] = light[0, 0] = RED
    elif material == "virote":
        rgb = tone(hexa("8A6B45"), h, w, 0.05)
        if name == "top" or h == 4:
            rgb[0] = STEEL * 1.2
    elif material == "soga":
        rgb = tone(hexa("A98F5E"), h, w, 0.1, 0.08)
        rgb[(np.add.outer(np.arange(h), np.arange(w)) % 2) == 0] *= 0.72
    elif material == "trampa":
        rgb = steel(h, w)
        if side:
            rgb[0, ::2] = STEEL * 1.35
            rgb[1, 1::2] = BLACK
    elif material == "madera":
        rgb = tone(hexa("7A5A38"), h, w, 0.1, 0.07)
    elif material == "rojo":
        rgb = tone(hexa("A8241C"), h, w, 0.2)
        if h > 4 and side:
            rgb[2] = hexa("D8D0BC")
    elif material == "farol":
        rgb = np.broadcast_to(hexa("FFD98A"), (h, w, 3)).copy()
        light = rgb * 0.9
    elif material == "luz":
        rgb = np.broadcast_to(hexa("D03020"), (h, w, 3)).copy()
        light = np.broadcast_to(RED, (h, w, 3)).copy()
        light[0, 0] = HOT
    elif material == "grieta":
        # Transparente salvo la grieta y la abolladura
        line = np.zeros((h, w), bool)
        if h > 3 and w > 3:
            for _ in range(2):
                i, j = 0.0, float(rng.integers(0, w))
                while 0 <= i < h and 0 <= j < w:
                    line[int(i), int(j)] = True
                    i, j = i + 0.7, j + rng.normal(0.3, 0.8)
        rgb = np.where(line[..., None], BLACK * 0.45, 0.0)
        alpha = line.astype(float)
    else:
        raise SystemExit(f"Material desconocido: {material}")
    return rgb, alpha, light


painted = set()
for i, w, h, d, material in boxes:
    if place[i] in painted:
        continue
    painted.add(place[i])
    u, v = place[i]
    faces = {"top": (u + d, v, d, w), "bottom": (u + d + w, v, d, w), "right": (u, v + d, h, d),
             "front": (u + d, v + d, h, w), "left": (u + d + w, v + d, h, d), "back": (u + 2 * d + w, v + d, h, w)}
    for name, (fu, fv, fh, fw) in faces.items():
        rgb, alpha, light = face(name, fh, fw, material)
        area = np.s_[fv:fv + fh, fu:fu + fw]
        base[area][..., :3] = rgb * LIGHT[name]
        base[area][..., 3] = alpha * 255
        if light is not None:
            glow[area][..., :3] = light

glow[..., 3] = 255
for name, data in (("pig_gear", base), ("pig_gear_glow", glow)):
    Image.fromarray(np.clip(data, 0, 255).astype(np.uint8), "RGBA").save(OUT / f"{name}.png", optimize=True)
print(f"{len(boxes)} cubos pintados; la textura ocupa {y + shelf} de {SIZE} filas")
