#!/usr/bin/env python3
"""Pinta la armadura y el hacha del zombie mutante, una textura por etapa, a partir de los cubos de ZombieGearModel.java.
Reparte las coordenadas de textura y las escribe en ese mismo archivo.
Requiere: python-numpy python-pillow. Uso: python scripts/texturas_zombie.py"""
import re
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
MODEL = ROOT / "src/main/java/com/mutantrework/client/zombie/ZombieGearModel.java"
OUT = ROOT / "src/main/resources/assets/mutantrework/textures/entity"
SIZE = 256
rng = np.random.default_rng(1211)

BOX = re.compile(r"box\(([^,]+, [^,]+), (\d+), (\d+), ((?:-?\d+, ){3})(\d+), (\d+), (\d+), (-?[\d.]+F)\); // (\w+)")
source = MODEL.read_text()
boxes = [(i, *map(int, (m[5], m[6], m[7])), m[9]) for i, m in enumerate(BOX.finditer(source))]
# Metodo que dibuja cada cubo: dice a que pieza pertenece
METHODS = [(m.start(), m[1]) for m in re.finditer(r"private static void (\w+)\(", source)]
owners = [[name for at, name in METHODS if at < m.start()][-1] for m in BOX.finditer(source)]

# Reparto por estantes: primero los mas altos
place, x, y, shelf = {}, 0, 0, 0
for i, w, h, d, _ in sorted(boxes, key=lambda b: -(b[2] + b[3])):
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

STEEL = np.array([54, 58, 68.0])
TRIM = np.array([92, 96, 106.0])
HORN = np.array([118, 112, 104.0])
LEATHER = np.array([58, 40, 30.0])
WOOD = np.array([52, 38, 30.0])
HOT = [np.array(c, float) for c in ((120, 22, 8), (255, 84, 12), (255, 170, 50), (255, 236, 170))]
# Luz por cara: arriba clara, abajo oscura
LIGHT = {"top": 1.18, "bottom": 0.62, "front": 1.0, "back": 0.86, "right": 0.92, "left": 0.92}


def hot(t):
    """Color del metal caliente: 0 rojo apagado, 1 casi blanco."""
    t = np.clip(t, 0, 1)[..., None] * 3
    out = np.zeros(t.shape[:-1] + (3,))
    for k in range(3):
        f = np.clip(t - k, 0, 1)
        out = np.where(t >= k, HOT[k] * (1 - f) + HOT[k + 1] * f, out)
    return out


def bevel(h, w):
    """Borde superior izquierdo claro, inferior derecho oscuro."""
    s = np.ones((h, w))
    if h > 2:
        s[0], s[-1] = 1.32, 0.66
    if w > 2:
        s[:, 0] *= 1.16
        s[:, -1] *= 0.80
    return s


def wear(h, w, amount):
    """Vetas y manchas del metal."""
    grain = rng.normal(0, amount, (h, w))
    streak = rng.normal(0, amount * 0.7, (1, w))
    return 1 + grain + streak


def scratches(rgb, n):
    h, w = rgb.shape[:2]
    for _ in range(n):
        i, j = rng.integers(0, h), rng.integers(0, w)
        for s in range(int(rng.integers(2, 5))):
            if i + s < h and j + s < w:
                rgb[i + s, j + s] *= 1.35


def face(name, h, w, material):
    rgb, heat = np.zeros((h, w, 3)), np.zeros((h, w))
    v = (np.arange(h)[:, None] + 0.5) / h
    if material in ("placa", "remache", "rejilla"):
        shade = bevel(h, w) * wear(h, w, 0.05) * (1.10 - 0.28 * v)
        rgb = STEEL * shade[..., None]
        scratches(rgb, h * w // 40)
        if material == "remache":
            for i in (1, h - 2):
                for j in (1, w - 2):
                    if h > 3 and w > 3:
                        rgb[i, j] = TRIM * 1.35
                        rgb[min(i + 1, h - 1), j] = STEEL * 0.5
            if h > 6 and w > 6:
                rgb[3:h - 3, 3:w - 3] *= 0.80
                rgb[3, 3:w - 3] *= 0.7
        if material == "rejilla":
            rgb[1:-1:2] *= 0.45
        # Oxido en las juntas de abajo
        rust = (rng.random((h, w)) < 0.22 * v) & (v > 0.7)
        rgb[rust] = rgb[rust] * 0.6 + np.array([70, 38, 22]) * 0.4
    elif material == "borde":
        rgb = TRIM * (bevel(h, w) * wear(h, w, 0.06) * (1.05 - 0.25 * v))[..., None]
        scratches(rgb, h * w // 30)
    elif material == "cuerno":
        rgb = HORN * (bevel(h, w) * wear(h, w, 0.06) * (1.15 - 0.45 * v))[..., None]
    elif material == "cuero":
        rgb = LEATHER * (bevel(h, w) * wear(h, w, 0.08))[..., None]
        rgb[:, ::4] *= 0.72
    elif material == "madera":
        rgb = WOOD * (wear(h, w, 0.10) * (1 + 0.12 * np.sin(np.arange(h) * 1.7))[:, None])[..., None]
    elif material == "brasa":
        heat = 0.62 + 0.25 * np.sin(np.arange(h) * 1.3)[:, None] + rng.normal(0, 0.08, (h, w))
        rgb = hot(heat)
    return rgb, heat


def put(u, v, rgb, heat, light, mask_heat):
    h, w = rgb.shape[:2]
    base[v:v + h, u:u + w, :3] = np.where(heat[..., None] > 0.02, rgb, rgb * light)
    base[v:v + h, u:u + w, 3] = 255
    if mask_heat:
        glow[v:v + h, u:u + w, :3] = hot(heat) * np.clip(heat * 1.6, 0, 1)[..., None] * (heat[..., None] > 0.02)


def edge_heat(name, h, w, d_first, inner):
    """Filo: casi blanco en el corte y rojo hacia el cuerpo del hacha. El corte mira a +y."""
    t = (np.arange(h)[:, None] + 0.5) / h
    if name == "top":
        t = np.zeros((h, 1))
    elif name == "bottom":
        t = np.ones((h, 1))
    low, high = (0.12, 0.66) if inner else (0.55, 1.0)
    return np.clip(low + (high - low) * t + rng.normal(0, 0.05, (h, w)), 0.04, 1)


def paint(target, tone=None, glows=True):
    """Una textura completa. tone cambia los colores segun la pieza."""
    global base, glow
    base = np.zeros((SIZE, SIZE, 4))
    glow = np.zeros((SIZE, SIZE, 4))
    first_edge = True
    for i, w, h, d, material in boxes:
        u, v = place[i]
        if tone:
            tone(owners[i])
        # Orden de caras de ModelPart: arriba, abajo; derecha, frente, izquierda, espalda
        faces = {"top": (u + d, v, d, w), "bottom": (u + d + w, v, d, w), "right": (u, v + d, h, d),
                 "front": (u + d, v + d, h, w), "left": (u + d + w, v + d, h, d), "back": (u + 2 * d + w, v + d, h, w)}
        inner = material == "filo" and first_edge
        if material == "filo":
            first_edge = False
        for name, (fu, fv, fh, fw) in faces.items():
            if material == "filo":
                heat = edge_heat(name, fh, fw, d, inner)
                put(fu, fv, hot(heat), heat, 1, True)
            else:
                rgb, heat = face(name, fh, fw, material)
                put(fu, fv, rgb, heat, LIGHT[name], material == "brasa")
    glow[..., 3] = 255
    for file, data in ((target, base), (target + "_glow", glow)):
        if file == target or glows:
            Image.fromarray(np.clip(data, 0, 255).astype(np.uint8), "RGBA").save(OUT / f"{file}.png", optimize=True)


def colors(steel, trim, horn, leather, wood, ramp):
    global STEEL, TRIM, HORN, LEATHER, WOOD, HOT
    STEEL, TRIM, HORN, LEATHER, WOOD = (np.array(c, float) for c in (steel, trim, horn, leather, wood))
    HOT = [np.array(c, float) for c in ramp]


def start_tone(owner):
    """Casco de hierro, hacha de piedra y lo demas de cuero. Nada arde."""
    if owner.startswith("helmet"):
        colors((158, 160, 164), (196, 197, 200), (150, 150, 152), (92, 62, 40), (110, 82, 50),
               ((26, 26, 30), (34, 34, 38), (42, 42, 46), (50, 50, 54)))
    elif owner == "axe":
        colors((118, 118, 118), (98, 98, 98), (108, 108, 108), (96, 62, 38), (122, 90, 52),
               ((88, 88, 88), (118, 118, 118), (146, 146, 146), (176, 176, 176)))
    else:
        colors((116, 72, 44), (84, 52, 32), (84, 52, 32), (70, 44, 28), (122, 90, 52),
               ((56, 34, 20), (66, 40, 24), (76, 46, 28), (86, 54, 32)))


def end_tone(owner):
    """Netherite con fuego morado."""
    colors((66, 58, 64), (104, 92, 100), (58, 46, 66), (46, 32, 44), (40, 30, 38),
           ((52, 10, 96), (138, 44, 255), (196, 120, 255), (244, 222, 255)))


def robot_tone(owner):
    """Armadura con nucleo de energia: carmesi oscuro, laton y luz cian."""
    colors((122, 24, 28), (186, 142, 62), (90, 92, 100), (44, 40, 46), (40, 30, 38),
           ((10, 60, 110), (40, 160, 255), (120, 220, 255), (232, 252, 255)))


OUT.mkdir(parents=True, exist_ok=True)
paint("zombie_gear")
paint("zombie_gear_start", start_tone, glows=False)
paint("zombie_gear_end", end_tone)
paint("zombie_gear_robot", robot_tone)
# Llamarada de la espalda: 8 cuadros de 32x64 en fila, sobre negro. Se repite sin salto
FRAMES, W, H = 8, 32, 64
flame = np.zeros((H, W * FRAMES, 4))
flame[..., 3] = 255
i, j = np.mgrid[0:H, 0:W]
t = 1 - (i + 0.5) / H  # 0 abajo, 1 en la punta
for f in range(FRAMES):
    phase = f / FRAMES * 2 * np.pi
    heat = np.zeros((H, W))
    # Una lengua grande y dos cortas a los lados
    for x, tall, broad, turn in ((0, 1.0, 9.5, 0.0), (-6, 0.62, 5.0, 2.1), (6, 0.7, 5.0, 4.2)):
        s = t / tall
        sway = 4.5 * s * np.sin(phase + turn + s * 5) + 1.8 * s * np.sin(2 * phase + turn + s * 9)
        width = broad * np.clip(1 - s, 0, 1) ** 0.75 * np.minimum(1, s * 6 + 0.5) * (1 + 0.16 * np.sin(phase * 2 + turn + s * 12))
        heat = np.maximum(heat, np.clip(1 - np.abs(j + 0.5 - W / 2 - x - sway) / np.maximum(width, 0.01), 0, 1) * (1 - np.clip(s, 0, 1) ** 2.5))
    heat = np.ceil(heat * 5) / 5
    color = np.array((118.0, 26, 235)) * np.clip(heat * 1.9, 0, 1)[..., None] + np.array((130.0, 190, 60)) * np.clip(heat * 1.7 - 0.7, 0, 1)[..., None]
    flame[:, f * W:(f + 1) * W, :3] = color
Image.fromarray(np.clip(flame, 0, 255).astype(np.uint8), "RGBA").save(OUT / "zombie_flame.png", optimize=True)
print(f"{len(boxes)} cubos pintados; la textura ocupa {y + shelf} de {SIZE} filas")
