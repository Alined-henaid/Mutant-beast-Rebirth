#!/usr/bin/env bash
# Prepara el entorno: codigo de referencia, primera compilacion y fuentes de Minecraft.
set -euo pipefail
cd "$(dirname "$0")/.."

for c in java git unzip; do
  command -v "$c" >/dev/null || { echo "Falta $c. En CachyOS: sudo pacman -S --needed jdk21-openjdk git unzip"; exit 1; }
done

# Commit que corresponde a MutantMonsters v21.1.1 (el jar de libs/)
COMMIT=6557016
if [ ! -d referencia/mutantmonsters ]; then
  mkdir -p referencia
  git clone -q -b 1.21.1 https://github.com/Fuzss/mutantmonsters referencia/mutantmonsters
fi
git -C referencia/mutantmonsters checkout -q "$COMMIT"
echo "OK  codigo de Mutant Monsters en referencia/mutantmonsters"

[ -d .git ] || { git init -q; echo "OK  repositorio git creado"; }

./gradlew build

SRC=$(find build/moddev/artifacts -name '*-sources.jar' 2>/dev/null | head -1 || true)
if [ -n "$SRC" ]; then
  rm -rf referencia/minecraft && mkdir -p referencia/minecraft
  unzip -qo "$SRC" -d referencia/minecraft
  echo "OK  codigo de Minecraft/NeoForge en referencia/minecraft"
else
  echo "AVISO: no encontre el jar de fuentes de Minecraft en build/moddev/artifacts"
fi
echo
echo "Listo. Prueba el juego con ./gradlew runClient, o abre Claude Code aqui y escribe: /fase 0"
