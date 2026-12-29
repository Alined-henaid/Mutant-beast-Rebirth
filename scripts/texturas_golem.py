#!/usr/bin/env python3
"""Pinta la armadura de hielo y el equipo del golem de nieve a partir de los cubos de GolemModels.java, y los iconos
del hacha, del huevo mecanizado y de la armadura quebradiza.
Reparte las coordenadas de textura y las escribe en ese mismo archivo.
Requiere: python-numpy python-pillow. Uso: python scripts/texturas_golem.py"""
import re
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
MODEL = ROOT / "src/main/java/com/mutantrework/client/golem/GolemModels.java"
OUT = ROOT / "src/main/resources/assets/mutantrework/textures"
SIZE = 256
rng = np.random.default_rng(12)

BOX = re.compile(r"box\((.+?), (\d+), (\d+), ((?:[^,()]+, ){3})(\d+), (\d+), (\d+), (-?[\d.]+F)\); // (\w+)")
source = MODEL.read_text()
boxes = [(i, *map(int, (m[5], m[6], m[7])), m[9]) for i, m in enumerate(BOX.finditer(source))]
assert len(boxes) == source.count("; // "), "Algun cubo no tiene el formato esperado"

# Los cubos iguales del mismo material comparten sitio
place, seen, x, y, shelf = {}, {}, 0, 0, 0
for i, w, h, d, material in sorted(boxes, key=lambda b: (-(b[2] + b[3]), -b[1])):
    if (w, h, d, material) in seen:
        place[i] = seen[w, h, d, material]
        continue
    if x + 2 * (w + d) > SIZE:
        x, y, shelf = 0, y + shelf, 0
    place[i] = seen[w, h, d, material] = (x, y)
    x += 2 * (w + d)
    shelf = max(shelf, h + d)
assert y + shelf <= SIZE, "La textura se quedo pequena"

count = iter(range(len(boxes)))


def write_uv(m):
    u, v = place[next(count)]
    return f"box({m[1]}, {u}, {v}, {m[4]}{m[5]}, {m[6]}, {m[7]}, {m[8]}); // {m[9]}"


MODEL.write_text(BOX.sub(write_uv, source))


def hexa(s):
    return np.array([int(s[k:k + 2], 16) for k in (0, 2, 4)], float)


LIGHT = {"top": 1.15, "bottom": 0.66, "front": 1.0, "back": 0.9, "right": 0.93, "left": 0.93}


def tone(color, h, w, hard=0.2, noise=0.04):
    s = 1 + rng.normal(0, noise, (h, w))
    if h > 2:
        s[0] += hard
        s[-1] -= hard
    if w > 2:
        s[:, 0] += hard * 0.4
        s[:, -1] -= hard * 0.6
    return color * s[..., None]


def cracks(h, w):
    """Vetas en diagonal, como en el hielo."""
    line = np.zeros((h, w), bool)
    for _ in range(max(1, h * w // 40)):
        i, j = int(rng.integers(0, h)), int(rng.integers(0, w))
        step = 1 if rng.random() < 0.5 else -1
        for _ in range(int(rng.integers(2, 6))):
            if 0 <= i < h and 0 <= j < w:
                line[i, j] = True
            i += 1
            j += step if rng.random() < 0.75 else 0
    return line


def ice(h, w, clear, rim):
    """Gris claro para que el tinte mande. Borde casi opaco y centro translucido."""
    rgb = tone(hexa("DDE6EE"), h, w, 0.12, 0.05)
    alpha = np.full((h, w), clear)
    line = cracks(h, w)
    rgb[line] = 255
    alpha[line] = min(1.0, clear + 0.25)
    if h > 2 and w > 2:
        edge = np.zeros((h, w), bool)
        edge[[0, -1]] = edge[:, [0, -1]] = True
        rgb[edge] *= 1.12
        alpha[edge] = rim
    return rgb, alpha


def carved(h, w):
    """Cara de calabaza: ojos en triangulo y boca dentada."""
    hole = np.zeros((h, w), bool)
    e = max(1, w // 5)
    for k in range(e):
        a = h // 4 + k
        for c in (w // 4, w - 1 - w // 4):
            hole[a, max(0, c - k // 2):c + (k + 1) // 2 + 1] = True
    low = h - max(2, h // 3)
    hole[low, 1:-1] = True
    hole[low + 1, 2:-2:2] = True
    return hole


def frost(name, rgb, reach):
    """Escarcha que baja desde arriba, a manchas. Tapa casi toda la cara de encima."""
    h, w = rgb.shape[:2]
    white = hexa("DCEEFA")
    if name == "top":
        patch = np.repeat(np.repeat(rng.random((h // 2 + 1, w // 2 + 1)), 2, 0), 2, 1)[:h, :w] < 0.8
        rgb[patch] = rgb[patch] * 0.15 + white * 0.85
    elif name != "bottom" and h > 2:
        depth = 0.0
        for b in range(w):
            depth = np.clip(depth + rng.normal(0, 0.8), 0, h * reach)
            for a in range(int(depth) + 1):
                k = 0.85 - 0.5 * a / (depth + 1)
                rgb[a, b] = rgb[a, b] * (1 - k) + white * k


def face(name, h, w, material):
    alpha, light = np.ones((h, w)), None
    side = name not in ("top", "bottom")
    if material == "hielo":
        rgb, alpha = ice(h, w, 0.5, 0.8)
    elif material == "peto":
        rgb, alpha = ice(h, w, 0.52, 0.85)
        if name == "front":
            # Placas marcadas sobre el pecho
            rgb[h // 2, 1:-1] *= 0.72
            rgb[1:-1, w // 2 - 1:w // 2 + 1] *= 0.78
            alpha[h // 2, 1:-1] = alpha[1:-1, w // 2 - 1:w // 2 + 1] = 0.85
    elif material == "casco":
        rgb, alpha = ice(h, w, 0.42, 0.85)
        if name == "front":
            alpha[2:, 1:-1] = 0
            alpha[2:5, w // 2 - 1:w // 2 + 1] = 0.8
        if name == "bottom":
            alpha[:] = 0
    elif material == "hombrera":
        rgb, alpha = ice(h, w, 0.72, 0.95)
    elif material == "filo":
        rgb = tone(hexa("F4F9FF"), h, w, 0.15)
        alpha[:] = 0.92
    elif material == "pico":
        rgb = tone(hexa("22406F"), h, w, 0.35, 0.06)
        rgb[cracks(h, w)] = hexa("5C86C4")
    elif material == "punta":
        ramp = np.linspace(1.7, 0.75, h)[:, None, None]
        rgb = tone(hexa("5E95CF"), h, w, 0.2) * ramp
        if name == "top":
            rgb = tone(hexa("D6EFFF"), h, w)
    elif material == "emblema":
        rgb = tone(hexa("1B3158"), h, w, 0.4)
        if name == "front":
            light = np.zeros((h, w, 3))
            c = h // 2
            for k in range(h):
                for i, j in ((c, k), (k, c), (k, k), (k, h - 1 - k)):
                    if abs(i - c) != abs(j - c) or abs(i - c) < 3:
                        rgb[i, j], light[i, j] = hexa("BFE6FF"), hexa("4C8CD8")
    elif material in ("hueso", "costilla", "craneal", "craneo", "mandibula"):
        rgb = tone(hexa("A9E6F7"), h, w, 0.22, 0.05)
        alpha[:] = 0.93
        if material == "hueso" and h > 5:
            rgb[2::4] *= 0.8
        if material == "craneal" and h > 2 and w > 2:
            rgb[1:-1, 1:-1] = tone(hexa("7CC8E4"), h - 2, w - 2, 0.1)
        if material == "costilla":
            rgb = tone(hexa("C4F1FC"), h, w, 0.05, 0.05)
            # Por arriba y por abajo solo se ve el aro
            if not side:
                alpha[2:-2, 2:-2] = 0
        if material == "mandibula" and side:
            rgb[0, ::2] = hexa("24506A")
        if material == "craneo":
            if name == "bottom":
                alpha[:] = 0
            if name == "front":
                light = np.zeros((h, w, 3))
                for a in (1, w - 3):
                    rgb[2:5, a:a + 2] = hexa("143248")
                    rgb[3, a], light[3, a] = hexa("E8FFFF"), hexa("60E0FF")
                rgb[4:6, w // 2 - 1:w // 2 + 1] = hexa("245068")
                rgb[-1, ::2] = hexa("2C5C78")
    elif material == "brillo":
        rgb = tone(hexa("D8F8FF"), h, w, 0.1)
        light = np.ones((h, w, 1)) * hexa("4AA6D0")
    elif material == "calabaza":
        rgb = tone(hexa("D97B16"), h, w, 0.22, 0.05)
        if side:
            rgb[:, ::3] *= 0.8
        else:
            rgb[::3] *= 0.85
            rgb[:, ::3] *= 0.9
        if name == "front":
            hole = carved(h, w)
            light = np.zeros((h, w, 3))
            rgb[hole], light[hole] = hexa("FFE070"), hexa("FF9A20")
    elif material == "boca":
        rgb = tone(hexa("5A6470"), h, w, 0.35)
        if not side:
            rgb[1:-1, 1:-1] = hexa("16181C")
    elif material == "acero":
        rgb = tone(hexa("6B7684"), h, w, 0.32, 0.05)
        if h > 4 and w > 4:
            rgb[[1, 1, -2, -2], [1, -2, 1, -2]] = hexa("C6D2DE")
    elif material == "cohete":
        rgb = tone(hexa("E88A20"), h, w, 0.25)
        light = np.zeros((h, w, 3))
        light[h // 2, w // 2] = hexa("FF8020")
        rgb[h // 2, w // 2] = hexa("FFF0A0")
    elif material == "tallo":
        rgb = tone(hexa("5F7A33"), h, w, 0.25, 0.08)
    elif material == "nucleo":
        rgb = tone(hexa("FFC040"), h, w, 0.3)
        light = np.ones((h, w, 1)) * hexa("C05A10")
        if name == "front" and h > 3:
            rgb[[0, -1]] = rgb[:, [0, -1]] = hexa("5A6470")
            light[[0, -1]] = light[:, [0, -1]] = 0
    elif material == "vacio":
        rgb = tone(hexa("1C1426"), h, w, 0.6, 0.1)
        line = cracks(h, w)
        light = np.zeros((h, w, 3))
        if h > 3:
            rgb[line], light[line] = hexa("C060F0"), hexa("7020A0")
    elif material == "morado":
        rgb = tone(hexa("B48CFF"), h, w, 0.25) * np.linspace(1.25, 0.8, h)[:, None, None]
        light = np.ones((h, w, 1)) * hexa("50289A")
        alpha[:] = 0.92
    elif material == "nieve":
        rgb = tone(hexa("F2F8FA"), h, w, 0.06, 0.02)
        if name == "front" and h > 4:
            rgb[2:-1:3, w // 2 - 1:w // 2 + 1] = hexa("30343A")
    elif material in ("plancha", "marco", "yelmo"):
        rgb = tone(hexa("3E444D" if material != "marco" else "59616C"), h, w, 0.3, 0.05)
        light = np.zeros((h, w, 3))
        if material == "plancha" and side and h > 5 and w > 5:
            # Junta entre planchas y algo de oxido por el calor de dentro
            rgb[h * 2 // 3] *= 0.6
            rgb[h * 2 // 3 + 1] *= 1.25
            for _ in range(w // 4):
                a, b = int(rng.integers(h // 2, h)), int(rng.integers(0, w))
                rgb[a:a + 2, b] = hexa("7A4A2C")
        if h > 3 and w > 3:
            for a in (1, h - 2):
                rgb[a, 1::4 if w > 8 else max(1, w - 3)] = hexa("AEB8C4")
        elif w > 5:
            rgb[h // 2, 1::3] = hexa("AEB8C4")
        if material == "yelmo":
            if name == "bottom":
                alpha[:] = 0
            if name == "front":
                # Marco abierto con una rejilla en la boca
                alpha[2:6, 1:-1] = 0
                rgb[6, 1:-1] = hexa("1C1E22")
                rgb[6, 1:-1:2] = hexa("FFC060")
                light[6, 1:-1:2] = hexa("E87818")
        frost(name, rgb, 0.4 if material == "marco" else 0.3)
    elif material == "escarcha":
        rgb = tone(hexa("E6F3FC"), h, w, 0.05, 0.03)
        if side and h > 1:
            # Cuelga a distinta altura
            for b in range(w):
                alpha[int(rng.integers(1, h + 1)):, b] = 0
    elif material == "carambano":
        rgb = tone(hexa("BFE4F8"), h, w, 0.05) * np.linspace(0.92, 1.2, h)[:, None, None]
        alpha[:] = 0.9
    elif material == "rejilla":
        rgb = tone(hexa("2A2D33"), h, w, 0.4)
        light = np.zeros((h, w, 3))
        if min(h, w) > 2:
            rgb[1:-1:2, 1:-1] = hexa("FFB648")
            light[1:-1:2, 1:-1] = hexa("F07A14")
    elif material == "reactor":
        rgb = tone(hexa("4A515B"), h, w, 0.3)
        light = np.zeros((h, w, 3))
        if name in ("front", "left", "right") and min(h, w) > 4:
            i, j = np.mgrid[0:h, 0:w]
            r = np.hypot((i - (h - 1) / 2) / (h / 2), (j - (w - 1) / 2) / (w / 2))
            for limit, color, shine in ((0.95, "B5673A", "381402"), (0.72, "FF8A1E", "D85A08"), (0.45, "FFD070", "FFA030"), (0.25, "FFF8D8", "FFE0A0")):
                rgb[r < limit], light[r < limit] = hexa(color), hexa(shine)
        frost(name, rgb, 0.12)
    elif material == "faro":
        rgb = tone(hexa("4A515B"), h, w, 0.3)
        if name == "front":
            light = np.zeros((h, w, 3))
            rgb[:] = hexa("FFA030")
            light[:] = hexa("D06810")
            rgb[h // 2, w // 2], light[h // 2, w // 2] = hexa("FFF6C8"), hexa("FFE090")
    elif material == "cobre":
        rgb = tone(hexa("B0663A"), h, w, 0.2, 0.06)
        rgb[::4] *= 1.35
        rgb[1::4] *= 0.8
        if side and h > 5:
            rgb[:2] = rgb[:2] * 0.4 + hexa("DCEEFA") * 0.6
    elif material == "escape":
        rgb = tone(hexa("34373D"), h, w, 0.2)
        light = np.zeros((h, w, 3))
        if side:
            # Al rojo por la boca
            for a, (color, shine) in enumerate((("FF9A38", "E06010"), ("C84818", "7A2404"), ("6E2C18", "240800"))):
                if a < h - 1:
                    rgb[a], light[a] = hexa(color), hexa(shine)
        elif name == "top":
            rgb[1:-1, 1:-1], light[1:-1, 1:-1] = hexa("FFE08A"), hexa("FFA030")
    elif material == "bobina":
        rgb = tone(hexa("8E4C2A"), h, w, 0.2)
        light = np.zeros((h, w, 3))
        if side:
            rgb[:, ::2] = hexa("FFA23C")
            light[:, ::2] = hexa("E06A10")
            rgb[[0, -1]] = hexa("3A3E45")
            light[[0, -1]] = 0
    elif material == "cascaron":
        rgb = tone(hexa("4F9B45"), h, w, 0.12, 0.06)
        spots = np.repeat(np.repeat(rng.random((h // 2 + 1, w // 2 + 1)), 2, 0), 2, 1)[:h, :w]
        rgb[spots > 0.7] *= 0.7
        rgb[spots < 0.1] *= 1.3
    elif material == "chasis":
        rgb = tone(hexa("4A4E57"), h, w, 0.32, 0.05)
        if h > 3 and w > 3:
            for r in (1, h - 2):
                rgb[r, [1, w - 2]] = hexa("AEB8C4")
        light = np.zeros((h, w, 3))
        if side and w > 5:
            # Hilera de luces entre remaches
            rgb[h // 2, 2:-2:3], light[h // 2, 2:-2:3] = hexa("FF4A30"), hexa("C01C08")
    elif material == "circuito":
        rgb = tone(hexa("33373F"), h, w, 0.3, 0.06)
        light = np.zeros((h, w, 3))
        if h > 3 and w > 2:
            # Pista de redstone que baja en zigzag, con un nodo en cada quiebro
            b, step = w // 2, 1
            for r in range(1, h - 1):
                rgb[r, b], light[r, b] = hexa("E02814"), hexa("A81404")
                if r % 3 == 0 and w > 3:
                    n = int(np.clip(b + step, 1, w - 2))
                    step = -step if n == b else step
                    n = int(np.clip(b + step, 1, w - 2))
                    rgb[r, [b, n]], light[r, [b, n]] = hexa("FF8A60"), hexa("FF3C18")
                    b = n
            rgb[[0, -1]] = hexa("5E646F")
    elif material == "cable":
        rgb = tone(hexa("9A1C12"), h, w, 0.12, 0.05)
        light = np.ones((h, w, 1)) * hexa("300400")
        for r in (rgb, light):
            r[::4] = r[::4] * 0.35 if h > w else r[::4]
        if w >= h:
            rgb[:, ::4] *= 0.4
    elif material == "lampara":
        rgb = tone(hexa("FF7A40"), h, w, 0.05)
        light = np.ones((h, w, 1)) * hexa("E04014")
        if min(h, w) > 2:
            rgb[[0, -1]] = rgb[:, [0, -1]] = hexa("6E2A18")
            light[[0, -1]] = light[:, [0, -1]] = hexa("380800")
            rgb[h // 2, w // 2], light[h // 2, w // 2] = hexa("FFE8B0"), hexa("FFB060")
    elif material == "palo":
        rgb = tone(hexa("7A5836"), h, w, 0.2, 0.06)
    elif material == "luz":
        rgb = tone(hexa("FF5030"), h, w, 0.1)
        light = np.ones((h, w, 1)) * hexa("D03010")
    else:
        raise ValueError(material)
    return rgb * LIGHT[name], alpha, light


base, glow = np.zeros((SIZE, SIZE, 4)), np.zeros((SIZE, SIZE, 4))
glow[..., 3] = 255
for (w, h, d, material), (u, v) in seen.items():
    for name, (a, b, wide, tall) in {"top": (d, 0, w, d), "bottom": (d + w, 0, w, d), "right": (0, d, d, h), "front": (d, d, w, h),
                                     "left": (d + w, d, d, h), "back": (2 * d + w, d, w, h)}.items():
        rgb, alpha, light = face(name, tall, wide, material)
        area = np.s_[v + b:v + b + tall, u + a:u + a + wide]
        base[area][..., :3], base[area][..., 3] = rgb, alpha * 255
        if light is not None:
            glow[area][..., :3] = light


def save(data, path):
    Image.fromarray(np.clip(data, 0, 255).astype(np.uint8), "RGBA").save(OUT / path, optimize=True)


save(base, "entity/golem_gear.png")
save(glow, "entity/golem_gear_glow.png")

# --- Iconos ---


def outline(img, color="14161C"):
    solid = img[..., 3] > 0
    p = np.pad(solid, 1)
    near = p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:]
    img[near & ~solid] = [*hexa(color), 255]
    return img


def axe():
    n = 32
    img = np.zeros((n, n, 4))
    i, j = np.mgrid[0:n, 0:n]
    along, across = (j - i + n - 1) / 2, i + j - (n - 1)
    # Mango en diagonal, de abajo a la izquierda hacia arriba a la derecha
    handle = (np.abs(across) <= 1.5) & (along > 3) & (along < 28)
    img[handle] = [*hexa("5A3A22"), 255]
    img[handle & (across > 0)] = [*hexa("3E2716"), 255]
    img[handle & (along.astype(int) % 5 == 0)] = [*hexa("8C8F98"), 255]
    # Dos hojas: la grande hacia abajo a la derecha
    for sign, reach in ((1, 14), (-1, 9)):
        s = across * sign
        blade = (s > 1) & (s < reach) & (np.abs(along - 22) < 2.5 + s * 0.38)
        shade = 1 - 0.25 * (along - 22) / 8
        img[blade] = np.c_[(hexa("5B6069") * shade[blade][:, None]), np.full(blade.sum(), 255)]
        edge = blade & (s >= reach - 3)
        img[edge] = [*hexa("FF7A20"), 255]
        img[blade & (s >= reach - 1.5)] = [*hexa("FFD070"), 255]
    return outline(img)


def egg():
    n = 32
    img = np.zeros((n, n, 4))
    i, j = np.mgrid[0:n, 0:n] + 0.5
    ry = np.where(i < 17, 14, 12)
    body = ((j - 16) / 10.5) ** 2 + ((i - 17) / ry) ** 2 < 1
    shade = np.clip(1.25 - ((j - 11) ** 2 + (i - 11) ** 2) / 420, 0.45, 1.3)
    img[body] = np.c_[hexa("4F9B45") * shade[body][:, None], np.full(body.sum(), 255)]
    spots = body & (np.repeat(np.repeat(rng.random((8, 8)), 4, 0), 4, 1) > 0.7)
    img[spots, :3] *= 0.75
    # Banda de acero con remaches y luz
    band = body & (np.abs(i - 18) < 3.2)
    img[band, :3] = hexa("707B88") * shade[band][:, None]
    img[body & (np.abs(np.abs(i - 18) - 3.5) < 0.6), :3] = hexa("333941")
    img[17:19, 8:25:4, :3] = hexa("D3DCE6")
    core = (i - 18) ** 2 + (j - 16) ** 2 < 10
    img[core, :3] = hexa("FF9A20")
    img[(i - 18) ** 2 + (j - 16) ** 2 < 3.5, :3] = hexa("FFF0A0")
    plate = body & (i < 9)
    img[plate, :3] = hexa("8A95A2") * shade[plate][:, None]
    img[2:4, 15:17] = [*hexa("FF5030"), 255]
    return outline(img)


def brittle():
    """Peto agrietado con una estaca de hielo."""
    rows = ["..##....##..", ".####..####.", "############", "############", ".##########.", "..########..", "..########..", "..########..", "..########..", "...######..."]
    img = np.zeros((18, 18, 4))
    for a, row in enumerate(rows):
        for b, c in enumerate(row):
            if c == "#":
                img[a + 4, b + 3] = [*(hexa("8E9AA8") * (1.15 - a * 0.05)), 255]
    for a, b in ((4, 9), (5, 9), (6, 8), (7, 9), (8, 10), (9, 9), (10, 8), (11, 9), (12, 9), (8, 11), (7, 12), (10, 7), (11, 6)):
        img[a, b] = [*hexa("20262E"), 255]
    for k in range(6):
        img[1 + k, 15 - k] = img[1 + k, 16 - k] = [*hexa("A8E4FF"), 255]
    return outline(img)


save(axe(), "item/zombie_axe.png")
save(egg(), "item/mechanized_egg.png")
save(brittle(), "mob_effect/brittle.png")
print(f"{len(boxes)} cubos pintados; la textura ocupa {y + shelf} de {SIZE} filas")
