#!/usr/bin/env python3
"""Genera las texturas de efectos de Mutant Rebirth desde cero (blanco + alfa; el color lo pone el juego).
Requiere: python-numpy python-pillow. Uso: python scripts/texturas.py"""
from pathlib import Path
import numpy as np
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/mutantrework/textures"
rng = np.random.default_rng(1211)


def grid(n):
    c = (np.arange(n) + 0.5) / n * 2 - 1
    x, y = np.meshgrid(c, c)
    return x, y, np.hypot(x, y)


def smooth(a, b, v):
    t = np.clip((v - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def noise(n, cells):
    """Ruido de valor en varias octavas, 0..1."""
    total, amp, norm = np.zeros((n, n)), 1.0, 0.0
    while cells <= n:
        g = rng.random((cells + 1, cells + 1))
        p = np.arange(n) / n * cells
        i = p.astype(int)
        f = p - i
        f = f * f * (3 - 2 * f)
        fx, fy = f[None, :], f[:, None]
        a, b = g[i][:, i], g[i][:, i + 1]
        c, d = g[i + 1][:, i], g[i + 1][:, i + 1]
        total += amp * ((a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy)
        norm += amp
        amp *= 0.5
        cells *= 2
    return total / norm


def save(name, alpha, light=None, levels=6):
    """Cuantiza en pocos niveles para mantener el aspecto pixelado de Minecraft."""
    alpha = np.round(np.clip(alpha, 0, 1) * levels) / levels
    light = np.ones_like(alpha) if light is None else np.round(np.clip(light, 0, 1) * 5) / 5
    l = (light * 255).astype(np.uint8)
    img = np.dstack([l, l, l, (alpha * 255).astype(np.uint8)])
    path = OUT / f"{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(img, "RGBA").save(path)


# Resplandor suave
x, y, r = grid(32)
save("particle/glow", (1 - smooth(0, 1, r)) ** 1.6, levels=10)

# Chispa de cuatro puntas
x, y, r = grid(16)
save("particle/spark", np.clip(0.10 / (np.abs(x * y) * 6 + 0.07) * (1 - smooth(0.3, 1, r)), 0, 1))

# Escombro: tres trozos irregulares
for k in range(3):
    x, y, r = grid(8)
    ang = np.arctan2(y, x)
    edge = 0.72 + 0.16 * np.sin(3 * ang + k * 2.1) + 0.10 * np.sin(5 * ang + k)
    save(f"particle/debris_{k}", (r < edge).astype(float), 0.75 - 0.25 * (x + y) / 2 + 0.2 * (rng.random((8, 8)) - 0.5), 1)

# Humo: 8 cuadros que crecen y se deshacen
x, y, r = grid(32)
shape, detail = noise(32, 4), noise(32, 8)
for k in range(8):
    t = k / 7
    size = 0.50 + 0.42 * t
    body = 1 - smooth(size - 0.25, size, r + (shape - 0.5) * 0.75)
    hole = smooth(t * 0.68 - 0.12, t * 0.68 + 0.10, detail)
    save(f"particle/smoke_{k}", body * hole, 0.72 + 0.28 * (-y * 0.6 + shape), 5)

# Onda expansiva
x, y, r = grid(64)
save("vfx/ring", smooth(0.45, 0.88, r) * (1 - smooth(0.88, 0.97, r)), levels=8)

# Estela: opaca a la izquierda (cabeza), se apaga a la derecha
u = (np.arange(64) + 0.5) / 64
v = np.abs((np.arange(16) + 0.5) / 16 * 2 - 1)
save("vfx/trail", (1 - u)[None, :] ** 1.3 * (1 - smooth(0.15, 1, v))[:, None], levels=8)

# Aviso en el suelo: borde marcado, relleno tenue y cuatro marcas
x, y, r = grid(64)
ang = np.arctan2(y, x)
border = (np.abs(r - 0.90) < 0.05) * 1.0
ticks = ((np.abs(np.sin(2 * ang)) < 0.16) & (r > 0.66) & (r < 0.90)) * 0.85
save("vfx/warning", np.maximum(np.maximum(border, ticks), (r < 0.88) * 0.18), levels=8)

# Grietas: caminos aleatorios desde el centro
crack = np.zeros((64, 64))
for k in range(9):
    a, p = k / 9 * 2 * np.pi + rng.normal(0, 0.2), np.array([31.5, 31.5])
    steps = int(rng.integers(30, 46))
    for s in range(steps):
        a += rng.normal(0, 0.22)
        p = p + [np.cos(a), np.sin(a)]
        i, j = int(p[1]), int(p[0])
        if not (0 <= i < 63 and 0 <= j < 63):
            break
        crack[i, j] = max(crack[i, j], 1 - 0.6 * s / steps)
        if s < steps * 0.35:
            crack[i + 1, j] = crack[i, j + 1] = 0.9
save("vfx/crack", crack, levels=6)

# Aviso en franja: bordes laterales y flechas que apuntan hacia +u. Se repite cada 2 bloques
u, v = np.meshgrid((np.arange(32) + 0.5) / 32, np.abs((np.arange(32) + 0.5) / 32 * 2 - 1))
chevron = ((u * 32 + v * 12) % 32 < 7) & (v < 0.7)
save("vfx/lane", np.maximum((v > 0.88) * 1.0, np.maximum(chevron * 0.7, 0.18)), levels=8)

# Grieta de lava: franja de bordes rotos que se repite a lo largo (u)
n = 64
v = np.abs((np.arange(n) + 0.5) / n * 2 - 1)[:, None]
side = ((np.arange(n) + 0.5) / n * 2 - 1)[:, None] > 0
u = (np.arange(n) + 0.5) / n * 2 * np.pi


def ragged():
    return 0.62 + sum(a * np.sin(k * u + rng.uniform(0, 6.3)) for k, a in ((2, 0.10), (5, 0.09), (9, 0.07), (17, 0.05)))


edge = np.where(side, ragged()[None, :], ragged()[None, :])
save("vfx/fissure", 1 - smooth(-0.06, 0.06, v - edge), levels=6)

# Corte: brillante en el borde de fuera (v = 0) y en la cabeza (u = 0); la cola se deshace en vetas
u, v = np.meshgrid((np.arange(64) + 0.5) / 64, (np.arange(32) + 0.5) / 32)
streak = 0.75 + 0.25 * np.repeat(rng.random((16, 1)), 2, axis=0)
save("vfx/slash", (1 - u) ** 1.2 * (1 - v) ** 1.4 * streak * smooth(0, 0.05, v), levels=8)

# Camuflaje: un hexagono suelto y una malla que se repite en las dos direcciones
def hexagon(x, y):
    """Distancia al centro de un hexagono de punta hacia arriba; 1 en el borde."""
    return np.maximum(np.abs(x), np.abs(x) * 0.5 + np.abs(y) * np.sqrt(3) / 2)


x, y, r = grid(16)
d = hexagon(x, y) / 0.86
save("vfx/hex", np.where(d > 1, 0, np.where(d > 0.74, 1.0, 0.35)), levels=6)

# 4 columnas por 4 filas; la altura se estira un poco para que encaje en un cuadrado
n, cols, rows = 64, 4, 4
px, py = np.meshgrid((np.arange(n) + 0.5) / n * cols, (np.arange(n) + 0.5) / n * rows)
best = np.full((n, n), 9.0)
for row in range(-1, rows + 1):
    for col in range(-1, cols + 1):
        cx, cy = col + 0.5 + 0.5 * (row % 2), row + 0.5
        best = np.minimum(best, hexagon((px - cx) * 2, (py - cy) * 2 * np.sqrt(3) / 2))
save("vfx/hexes", np.where(best > 0.8, 1.0, 0.3), levels=6)

# --- Creeper mutante ---
save("vfx/solid", np.ones((4, 4)))
_, v = np.meshgrid(np.arange(16), np.abs((np.arange(16) + 0.5) / 16 * 2 - 1))
save("vfx/beam", (1 - v) ** 1.5, levels=8)

# Marca de peligro: borde doble y relleno tenue
x, y, r = grid(64)
angle = np.arctan2(y, x)
rim = ((r > 0.90) & (r < 0.99)) | ((r > 0.80) & (r < 0.84) & (np.sin(angle * 12) > 0))
save("vfx/mark", np.where(r > 1, 0, np.maximum(rim * 1.0, 0.16 + 0.2 * smooth(0.3, 0.9, r))), levels=8)

# Marca de circuito: pistas en angulo recto que van del borde al centro
circuit = np.where(r > 1, 0, 0.14)
circuit[(r > 0.90) & (r < 0.99)] = 1
for k in range(4):
    path = np.zeros((64, 64))
    for lane, turn in ((25, 9), (31, 0), (37, 13)):
        path[2 + turn:14 + turn, lane] = 1
        step = 31 + int(np.sign(lane - 31)) * 3
        path[14 + turn, min(lane, step):max(lane, step) + 1] = 1
        path[14 + turn:29, step] = 1
        path[1 + turn:4 + turn, lane - 1:lane + 2] = 1
    circuit = np.maximum(circuit, np.where(r < 0.95, np.rot90(path, k), 0))
save("vfx/circuit", circuit, levels=8)

# Mira
cross = ((np.abs(x) < 0.035) | (np.abs(y) < 0.035)) & (r > 0.3) & (r < 1)
save("vfx/crosshair", np.where(r > 1, 0, np.maximum.reduce([cross * 1.0, ((r > 0.72) & (r < 0.80)) * 1.0, (r < 0.07) * 1.0, 0.12 * (r < 0.8)])), levels=8)

# Pisada cuadrada y quemadura
x, y, r = grid(32)
square = np.maximum(np.abs(x), np.abs(y)) + 0.18 * rng.random((32, 32))
save("vfx/scorch", (1 - smooth(0.6, 1.0, square)) * (0.65 + 0.35 * rng.random((32, 32))), levels=6)

# Salpicadura con goterones
x, y, r = grid(48)
angle = np.arctan2(y, x)
blob = 0.45 + 0.13 * np.sin(angle * 5 + 1) + 0.09 * np.sin(angle * 9 + 2) + 0.05 * np.sin(angle * 14)
splat = (r < blob).astype(float)
for k in range(9):
    a, d, s = rng.uniform(0, 6.28), rng.uniform(0.65, 0.88), rng.uniform(0.04, 0.10)
    splat = np.maximum(splat, np.hypot(x - d * np.cos(a), y - d * np.sin(a)) < s)
save("vfx/splat", splat * 0.9, 1 - 0.25 * (r > blob - 0.1), levels=8)

# Destello en cruz
x, y, r = grid(64)
star = np.maximum((1 - np.abs(x)) ** 2 * (np.abs(y) < 0.10 * (1 - np.abs(x))), (1 - np.abs(y)) ** 2 * (np.abs(x) < 0.10 * (1 - np.abs(y))))
save("vfx/cross", np.clip(star * 1.6 + np.clip(1 - r * 4, 0, 1), 0, 1), levels=8)

# --- Enderman mutante ---
def save_rgb(name, rgb, alpha):
    rgb = np.round(np.clip(rgb, 0, 1) * 15) / 15
    img = np.dstack([rgb * 255, np.round(np.clip(alpha, 0, 1) * 6) / 6 * 255]).astype(np.uint8)
    path = OUT / f"{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(img, "RGBA").save(path)


# Vacio con estrellas, repetible: las nubes son ondas de periodo entero
n = 64
u, v = np.meshgrid(np.arange(n) / n * 2 * np.pi, np.arange(n) / n * 2 * np.pi)
cloud = np.clip(0.5 + 0.25 * np.sin(u + 2 * np.sin(v)) + 0.25 * np.sin(2 * v + np.cos(u * 2)), 0, 1)
sky = np.dstack([0.04 + 0.16 * cloud, 0.0 + 0.02 * cloud, 0.09 + 0.24 * cloud])
for k in range(70):
    i, j, s = rng.integers(0, n), rng.integers(0, n), rng.uniform(0.5, 1.0)
    tone = np.array([(1, 1, 1), (0.91, 0.62, 1), (0.69, 0.35, 1)][k % 3])
    sky[i, j] = np.maximum(sky[i, j], tone * s)
    if s > 0.9:
        for di, dj in ((0, 1), (1, 0), (0, -1), (-1, 0)):
            sky[(i + di) % n, (j + dj) % n] = np.maximum(sky[(i + di) % n, (j + dj) % n], tone * 0.45)
save_rgb("vfx/stars", sky, np.ones((n, n)))

# Fisura negra con luz morada en los bordes: ramas quebradas desde el centro
n = 96
dist = np.full((n, n), 9.0)
x, y, r = grid(n)


def branch(px, py, a, left, width):
    while left > 0:
        step = min(left, rng.uniform(0.10, 0.20))
        qx, qy = px + np.cos(a) * step, py + np.sin(a) * step
        t = np.clip(((x - px) * (qx - px) + (y - py) * (qy - py)) / step ** 2, 0, 1)
        d = np.hypot(x - px - t * (qx - px), y - py - t * (qy - py))
        np.minimum(dist, d / max(width * (0.35 + left), 0.012), out=dist)
        px, py, left = qx, qy, left - step
        a += rng.uniform(-0.65, 0.65)
        if left > 0.2 and rng.random() < 0.35:
            branch(px, py, a + rng.choice([-1, 1]) * rng.uniform(0.6, 1.1), left * 0.55, width * 0.7)


for k in range(7):
    branch(0, 0, k * 2 * np.pi / 7 + rng.uniform(-0.3, 0.3), rng.uniform(0.75, 0.95), 0.05)
light = np.clip(1.9 - dist, 0, 1)[..., None]
core = (dist < 0.75)[..., None]
save_rgb("vfx/void_crack", np.where(core, [0.05, 0.0, 0.08], light * [0.91, 0.55, 1.0] + (1 - light) * [0.55, 0.1, 0.9]),
         np.where(dist < 0.75, 1.0, np.clip((2.4 - dist) / 1.4, 0, 1)))

# Malla de las ondas: se repite una vez por celda
x, y, r = grid(16)
edge = np.maximum(np.abs(x), np.abs(y))
save("vfx/mesh", np.where(edge > 0.86, 1.0, 0.10), levels=6)

# Venas de lava sobre la piel del Enderman mutante (128x64, encaja con cualquier UV)
seeds = rng.random((150, 2)) * [128, 64]
gx, gy = np.meshgrid(np.arange(128) + 0.5, np.arange(64) + 0.5)
near = np.sort(np.hypot(gx[..., None] - seeds[:, 0], gy[..., None] - seeds[:, 1]), axis=2)
gap = near[..., 1] - near[..., 0]
save("entity/enderman_veins", np.where(gap < 1.1, 1.0, np.where(gap < 2.2, 0.35, 0.0)), 1 - 0.3 * (gap > 0.6))

# Capa de pixeles de la invulnerabilidad: bloques de 2x2
cells = rng.random((32, 64))
save("entity/enderman_pixels", np.kron(np.where(cells > 0.8, 0.9, np.where(cells > 0.55, 0.35, 0.05)), np.ones((2, 2))),
     np.kron(0.4 + 0.6 * rng.random((32, 64)), np.ones((2, 2))))

print("Texturas creadas en", OUT)
