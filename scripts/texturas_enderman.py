#!/usr/bin/env python3
"""Pinta la obsidiana (mitad de arriba) y el cristal (mitad de abajo) de client/enderman/EndermanCrest.java.
Requiere: python-numpy python-pillow. Uso: python scripts/texturas_enderman.py"""
from pathlib import Path
import numpy as np
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/mutantrework/textures/entity"
SIZE, HALF = 64, 32
rng = np.random.default_rng(7)
base, glow = np.zeros((SIZE, SIZE, 4)), np.zeros((SIZE, SIZE, 4))
base[..., 3] = glow[..., 3] = 255

grain = rng.random((HALF, SIZE, 1))
base[:HALF, :, :3] = np.array([24, 17, 36]) + grain * np.array([26, 18, 40])
base[:HALF, :, :3][rng.random((HALF, SIZE)) > 0.93] = (74, 52, 110)
# Vetas que bajan torcidas
for _ in range(9):
    i, j = int(rng.integers(0, 8)), int(rng.integers(0, SIZE))
    for _ in range(int(rng.integers(8, 20))):
        base[i, j, :3] = (150, 60, 230)
        glow[i, j, :3] = (150, 50, 235)
        i, j = min(HALF - 1, i + int(rng.integers(0, 2))), (j + int(rng.integers(-1, 2))) % SIZE

grain = rng.random((HALF, SIZE, 1))
base[HALF:, :, :3] = np.array([150, 70, 220]) + grain * np.array([80, 90, 35])
glow[HALF:, :, :3] = np.array([110, 30, 190]) + grain * np.array([90, 90, 60])
for name, data in (("enderman_crest", base), ("enderman_crest_glow", glow)):
    Image.fromarray(np.clip(data, 0, 255).astype(np.uint8), "RGBA").save(OUT / f"{name}.png", optimize=True)
print("enderman_crest listo")
