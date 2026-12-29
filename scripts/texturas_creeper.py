#!/usr/bin/env python3
"""Pinta el robot, el equipo militar y los artilugios del creeper mutante a partir de los cubos de CreeperModels.java.
Reparte las coordenadas de textura y las escribe en ese mismo archivo.
Requiere: python-numpy python-pillow. Uso: python scripts/texturas_creeper.py"""
import re
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
MODEL = ROOT / "src/main/java/com/mutantrework/client/creeper/CreeperModels.java"
OUT = ROOT / "src/main/resources/assets/mutantrework/textures/entity"
SIZE = 256
rng = np.random.default_rng(75)

BOX = re.compile(r"box\((\w+, [\w ]+(?:== 1)?), (\d+), (\d+), ((?:[^,()]+, ){3})(\d+), (\d+), (\d+), (-?[\d.]+F)\); // (\w+)")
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

# Etapa End: el acero pasa a netherite, el cobre y los circuitos a morado y las piezas verdes a netherite claro
END = {"3B3F45": "2F2A2E", "8A9096": "6F6470", "B8683A": "6E2FB0", "5A0A08": "3A0F5C", "4E5B31": "443B41", "7A4526": "4B2A66",
       "33401F": "322B30", "6B6238": "5A2E86", "FF5A20": "B04CFF", "FF6A28": "A040FF", "FF7A30": "B45CFF", "C9C3A4": "FF2A1A",
       "5C5A3A": "3A3238", "68633F": "463C44", "4F5033": "302A2F", "6E7A3A": "5A3A78"}
swap = {}


def hexa(s):
    s = swap.get(s, s)
    return np.array([int(s[k:k + 2], 16) for k in (0, 2, 4)], float)


def palette(colors):
    global swap, STEEL, PALE, COPPER, RED, DARK, GREEN, RUST, OIL, HOT
    swap = colors
    STEEL, PALE, COPPER = hexa("3B3F45"), hexa("8A9096"), hexa("B8683A")
    RED, DARK, GREEN = hexa("FF2A1A"), hexa("5A0A08"), hexa("4E5B31")
    RUST, OIL, HOT = hexa("7A4526"), hexa("17181A"), hexa("FFD9C2")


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
    small = rng.random((h // scale + 3, w // scale + 3))
    img = Image.fromarray((small * 255).astype(np.uint8)).resize((w + 2 * scale, h + 2 * scale), Image.BICUBIC)
    return np.asarray(img, float)[scale:scale + h, scale:scale + w] / 255


def metal(color, h, w, wear=1.0):
    """Metal viejo: rayones, oxido en los bordes y alguna mancha de aceite."""
    rgb = color * (bevel(h, w, 0.32) * grain(h, w, 0.055))[..., None]
    if h > 3 and w > 3:
        edge = np.zeros((h, w), bool)
        edge[[0, -1]] = edge[:, [0, -1]] = True
        rusty = blotches(h, w, 2) > np.where(edge, 0.62, 0.86)
        rgb[rusty] = rgb[rusty] * 0.45 + RUST * 0.55 * wear
        for _ in range(max(1, h * w // 45)):
            i, j, n = rng.integers(0, h), rng.integers(0, w - 2), rng.integers(2, 4)
            rgb[i, j:j + n] *= 1.45
        rgb[blotches(h, w, 3) > 0.80] *= 0.55
        if h > 4 and w > 4:
            for i, j in ((1, 1), (1, -2), (-2, 1), (-2, -2)):
                rgb[i, j] = PALE * 1.15
    return rgb


def path_lines(h, w, count):
    """Lineas de circuito en angulo recto."""
    line = np.zeros((h, w), bool)
    for _ in range(count):
        i, j = int(rng.integers(0, h)), int(rng.integers(0, w))
        for _ in range(4):
            if rng.random() < 0.5:
                k = int(rng.integers(0, h))
                line[min(i, k):max(i, k) + 1, j] = True
                i = k
            else:
                k = int(rng.integers(0, w))
                line[i, min(j, k):max(j, k) + 1] = True
                j = k
    return line


def skull(name, h, w):
    rgb, light = metal(STEEL * 1.15, h, w), np.zeros((h, w, 3))
    if name == "top":  # La cara: la fila 0 es la frente
        # Cuencas y mueca de creeper, que es la rejilla de un horno
        rgb[1:5, 0:4] = rgb[1:5, 5:9] = OIL * 0.7
        mouth = np.zeros((h, w), bool)
        mouth[4:7, 3:6] = mouth[5:8, 2:7] = mouth[8, 2:3] = mouth[8, 6:7] = True
        rgb[mouth] = OIL * 0.8
        fire = mouth & (np.add.outer(np.zeros(h, int), np.arange(w)) % 2 == 0)
        rgb[fire] = RED * 0.9
        heat = np.linspace(0.55, 1.0, h)[:, None, None]
        light[fire] = (np.broadcast_to(hexa("FF5A20") * heat, (h, w, 3)))[fire]
    elif name in ("right", "left"):
        line = path_lines(h, w, 2)
        rgb[line] = DARK * 1.3
        light[line] = RED * 0.8
    return rgb, light


def face(name, h, w, material):
    if h == 0 or w == 0:
        return np.zeros((h, w, 3)), np.ones((h, w)), None
    alpha = np.ones((h, w))
    light = None
    v = (np.arange(h)[:, None] + 0.5) / h
    side = name not in ("top", "bottom")
    if material == "acero":
        rgb = metal(STEEL * 1.1, h, w)
        if h > 5 and w > 5 and side:
            line = path_lines(h, w, 1)
            rgb[line] = DARK
            light = np.zeros((h, w, 3))
            light[line] = RED * 0.65
    elif material == "circuito":
        rgb = metal(STEEL * 0.85, h, w)
        line = path_lines(h, w, max(2, h * w // 40))
        rgb[line] = DARK * 1.2
        light = np.zeros((h, w, 3))
        light[line] = RED
    elif material == "craneo":
        rgb, light = skull(name, h, w)
    elif material in ("claro", "chapa", "metal"):
        rgb = metal(PALE * {"claro": 0.95, "chapa": 0.62, "metal": 0.75}[material], h, w)
    elif material == "cobre":
        rgb = metal(COPPER, h, w, 0.4)
    elif material == "bobina":
        rgb = COPPER * (np.where(np.arange(h) % 2 == 0, 1.2, 0.6)[:, None] * grain(h, w, 0.05))[..., None]
    elif material == "varilla":
        shine = 1.25 - 0.55 * np.abs((np.arange(w) + 0.5) / w * 2 - 0.7)
        rgb = PALE * (shine[None, :] * grain(h, w, 0.03))[..., None]
    elif material == "engranaje":
        rgb = metal(COPPER * 0.8, h, w, 0.5)
        if h > 3 and w > 3:
            rgb[h // 2 - 1:h // 2 + 1, w // 2 - 1:w // 2 + 1] = STEEL * 0.6
            rgb[0, ::2] *= 0.45
            rgb[-1, ::2] *= 0.45
            rgb[::2, 0] *= 0.45
            rgb[::2, -1] *= 0.45
    elif material == "rejilla":
        rgb = metal(STEEL * 0.9, h, w)
        if side or h > 6:
            rgb[1:-1:2] = OIL
    elif material in ("tubo", "riel", "chimenea"):
        rgb = metal(STEEL * (0.8 if material == "riel" else 0.95), h, w)
        if side and h > 5:
            rgb[1] = COPPER * 0.9
            if material == "tubo":
                rgb[-2] = COPPER * 0.7
            if material == "riel":
                rgb[2:-1:2, w // 2] = OIL
        if name == "top":
            rgb[:] = OIL * 0.6
    elif material == "tapa":
        rgb = metal(PALE * 0.6, h, w)
        if name == "top" and h > 3 and w > 3:
            rgb[(np.add.outer(np.arange(h), np.arange(w)) // 2) % 2 == 0] *= 0.7
            rgb[0] = rgb[-1] = rgb[:, 0] = rgb[:, -1] = PALE * 0.7
    elif material == "pie":
        rgb = metal(STEEL * 1.25, h, w)
        if side and h > 2:
            rgb[-1] = OIL
            rgb[0] = PALE
    elif material == "propulsor":
        rgb = np.broadcast_to(DARK, (h, w, 3)).copy()
        light = np.broadcast_to(hexa("FF6A28"), (h, w, 3)).copy()
    elif material == "nucleo":
        rgb = RED * (0.75 + 0.35 * rng.random((h, w)))[..., None]
        light = RED * (0.55 + 0.45 * rng.random((h, w)))[..., None]
        light[h // 2, w // 2] = HOT
    elif material == "ojo":
        rgb = np.broadcast_to(hexa("C8301C"), (h, w, 3)).copy()
        light = np.broadcast_to(RED, (h, w, 3)).copy()
        if h > 2 and w > 2:
            light[1, 1] = HOT
            light[0, ::2] *= 0.45
            light[-1, ::2] *= 0.45
    elif material == "luz":
        rgb = np.broadcast_to(hexa("D03020"), (h, w, 3)).copy()
        light = np.broadcast_to(RED, (h, w, 3)).copy()
    elif material == "brasa":
        rgb = RED * (0.85 + 0.3 * rng.random((h, w)))[..., None]
        light = np.where(rng.random((h, w, 1)) < 0.35, hexa("FFE2A8"), hexa("FF6A30"))
    elif material == "manguera":
        rgb = hexa("1D1E21") * (np.where(np.arange(h) % 2 == 0, 1.5, 0.85)[:, None] * grain(h, w, 0.05))[..., None]
    elif material in ("madera", "mango"):
        rgb = hexa("9A7B4C" if material == "madera" else "5E4528") * (bevel(h, w) * grain(h, w, 0.05))[..., None]
        if h > 2:
            rgb[1::3] *= 0.75
    elif material == "hoja":
        rgb = hexa("D8DCE0") * (bevel(h, w, 0.2) * grain(h, w, 0.03))[..., None]
        if w > 1:
            rgb[:, 0] *= 0.72
    elif material in ("placa", "petalo"):
        steel = metal(PALE * 0.62, h, w)
        paint = GREEN * (1.12 * bevel(h, w, 0.3) * grain(h, w, 0.06))[..., None]
        worn = blotches(h, w, 2) + (rng.random((h, w)) - 0.5) * 0.25
        edge = np.zeros((h, w))
        if h > 3 and w > 3:
            edge[[0, -1]] = edge[:, [0, -1]] = 0.28
        rgb = np.where((worn + edge > 0.70)[..., None], steel, paint)
        if h > 4 and w > 4:
            for i, j in ((1, 1), (1, -2), (-2, 1), (-2, -2)):
                rgb[i, j] = PALE * 1.2
        if material == "placa" and h > 8 and w > 7 and name == "front":
            rgb[h // 2 - 1:h // 2 + 2, w // 2 - 1:w // 2 + 1] = hexa("C9C3A4") * 0.8
    elif material == "grieta":
        # Transparente salvo la grieta, que nace en un borde
        line = np.zeros((h, w), bool)
        if h > 3 and w > 3:
            for _ in range(3):
                i, j = (0, rng.integers(0, w)) if rng.random() < 0.5 else (rng.integers(0, h), 0)
                aim = np.array([h / 2 - i, w / 2 - j]) + rng.normal(0, 2, 2)
                aim = aim / max(1, np.abs(aim).max())
                p = np.array([i, j], float)
                for _ in range(max(h, w)):
                    a, b = int(p[0]), int(p[1])
                    if not (0 <= a < h and 0 <= b < w):
                        break
                    line[a, b] = True
                    p += aim + rng.normal(0, 0.45, 2)
        rgb = np.where(line[..., None], DARK, 0.0)
        alpha = line.astype(float)
        light = np.where(line[..., None], hexa("FF7A30"), 0.0)
    elif material in ("casco", "rodillera"):
        rgb = GREEN * (1.1 * bevel(h, w, 0.3) * grain(h, w, 0.05))[..., None]
        a, b = blotches(h, w, 3), blotches(h, w, 3)
        if material == "casco":
            rgb = np.where((a > 0.62)[..., None], hexa("33401F") * grain(h, w, 0.05)[..., None], rgb)
            rgb = np.where((b > 0.70)[..., None], hexa("6B6238") * grain(h, w, 0.05)[..., None], rgb)
        elif h > 3 and w > 3:
            rgb[1, 1:-1] *= 1.3
            rgb[h // 2] *= 0.7
    elif material in ("mochila", "bolsa", "solapa", "lona"):
        tone = {"mochila": "5C5A3A", "bolsa": "68633F", "solapa": "4F5033", "lona": "6E7A3A"}[material]
        weave = 0.07 * ((np.add.outer(np.arange(h), np.arange(w)) % 2) - 0.5)
        rgb = hexa(tone) * ((1.1 - 0.25 * v + weave) * bevel(h, w, 0.18) * grain(h, w, 0.04))[..., None]
        if material == "mochila" and side and h > 6:
            rgb[:, [1, -2]] = hexa("3A3322")
            rgb[h // 2, [1, -2]] = PALE
        if material == "bolsa" and side:
            rgb[2] *= 0.6
        if material == "lona" and w > 6:
            rgb[:, 2::5] *= 0.7
    elif material == "correa":
        rgb = hexa("3A3322") * (bevel(h, w, 0.2) * grain(h, w, 0.06))[..., None]
    elif material == "bota":
        rgb = hexa("2E2A24") * (bevel(h, w, 0.3) * grain(h, w, 0.07))[..., None]
        if name == "front" and h > 4:
            rgb[1:-1:2, w // 2 - 1:w // 2 + 1] = hexa("8E8464")
    elif material == "suela":
        rgb = hexa("1A1A1B") * grain(h, w, 0.1)[..., None]
    elif material in ("cara", "creeper"):
        # Verde a manchas propio, no el del original
        rgb = hexa("4FA83C") * (0.72 + 0.6 * rng.random((h, w)))[..., None]
        if material == "cara" and name == "front":
            rgb[1, [0, 1, 3, 4]] = rgb[2, [0, 1, 3, 4]] = OIL
            rgb[3, 1:4] = rgb[4, [1, 3]] = OIL
            light = np.zeros((h, w, 3))
            light[1, [1, 3]] = RED
    elif material == "franjas":
        band = ((np.add.outer(np.arange(h), np.arange(w))) // 2) % 2 == 0
        rgb = np.where(band[..., None], hexa("D8A51E"), hexa("1E1E20")) * (bevel(h, w) * grain(h, w, 0.05))[..., None]
    elif material == "dinamita":
        rgb = hexa("B8311F") * (bevel(h, w) * grain(h, w, 0.05))[..., None]
        if side and h > 2:
            rgb[h // 2] = hexa("D8D0BC")
    elif material == "broca":
        spiral = (np.add.outer(np.arange(h) * 2, np.arange(w)) % 4) < 2
        rgb = PALE * (np.where(spiral, 1.25, 0.6) * grain(h, w, 0.04))[..., None]
    elif material == "disco":
        yy, xx = np.mgrid[0:h, 0:w]
        r = np.hypot(yy + 0.5 - h / 2, xx + 0.5 - w / 2) / (w / 2)
        rgb = np.broadcast_to(hexa("AEB6BC"), (h, w, 3)).copy()
        alpha = np.where(r < 1.05, 0.22 + 0.25 * (r > 0.8), 0)
    else:
        raise SystemExit(f"Material desconocido: {material}")
    return rgb, alpha, light


def paint(colors, suffix):
    palette(colors)
    base, glow = np.zeros((SIZE, SIZE, 4)), np.zeros((SIZE, SIZE, 4))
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
    for name, data in ((f"creeper_gear{suffix}", base), (f"creeper_gear{suffix}_glow", glow)):
        Image.fromarray(np.clip(data, 0, 255).astype(np.uint8), "RGBA").save(OUT / f"{name}.png", optimize=True)



def shield():
    """Escudo que orbita al creeper: cara a la izquierda y dorso a la derecha."""
    n = 64
    y, x = np.mgrid[0:n, 0:n] + 0.5
    side = np.abs(x - n / 2)
    # Recto arriba, con las esquinas mordidas, y acabado en punta
    mask = (y > 3) & (side < 28 * np.sqrt(np.clip(1 - np.clip((y - 18) / 43, 0, 1) ** 1.9, 0, 1)))
    mask &= np.hypot(side - 29, y - 3) > 10

    def shrink(m, times):
        for _ in range(times):
            p = np.pad(m, 1)
            m = m & p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:]
        return m

    rim, band, line = shrink(mask, 2), shrink(mask, 8), shrink(mask, 10)
    base, glow = np.zeros((n, 2 * n, 4)), np.zeros((n, 2 * n, 4))
    glow[..., 3] = 255
    for back in (False, True):
        rgb, light = np.zeros((n, n, 3)), np.zeros((n, n, 3))
        rgb[mask] = light[mask] = hexa("FF4DFF")
        rgb[rim], light[rim] = hexa("6B3A74" if back else "A356AE"), hexa("2A0A30")
        rgb[band], light[band] = hexa("08080A"), 0
        rgb[line] = hexa("1D1D27" if back else "292936")
        rgb[rim] *= grain(n, n, 0.05)[..., None][rim]
        if back:
            rgb[24:36, 29:35] = hexa("4A4A58")
        else:
            for i, j, h, w in ((20, 21, 6, 7), (20, 36, 6, 7), (28, 28, 5, 8), (31, 22, 8, 6), (31, 36, 8, 6)):
                rgb[i:i + h, j:j + w] = hexa("050506")
        area = np.s_[:, n * back:n * back + n]
        base[area][..., :3], base[area][..., 3], glow[area][..., :3] = rgb, mask * 255, light
    for name, data in (("creeper_shield", base), ("creeper_shield_glow", glow)):
        Image.fromarray(np.clip(data, 0, 255).astype(np.uint8), "RGBA").save(OUT / f"{name}.png", optimize=True)


paint({}, "")
paint(END, "_end")
palette({})
shield()
print(f"{len(boxes)} cubos pintados; la textura ocupa {y + shelf} de {SIZE} filas")
