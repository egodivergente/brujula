#!/usr/bin/env python3
"""Prepara las capturas del README a partir de las de tools/capturas.py.

Recorta la barra de estado y la del gesto de inicio, reduce a la mitad y guarda en WebP con el
nombre `tema-NN-pantalla.webp`. Necesita Pillow (`pip install pillow`).

    python3 tools/capturas.py app/build/outputs/apk/debug/app-debug.apk capturas
    python3 tools/capturas_readme.py capturas docs/capturas
"""
import sys
from pathlib import Path

from PIL import Image

# Las doce del README, en tres filas: cómo se presenta la app (bienvenida y tres escenas del
# recorrido), el uso diario y lo que llega a la consulta, y lo que sostiene la propuesta.
README = [
    "escenario/01-welcome", "escenario/03-tour-2", "escenario/07-tour-6", "escenario/09-tour-8",
    "claro/01-home", "claro/02-checkin", "claro/08-why", "claro/09-summary",
    "claro/03-zones", "claro/12-milestone-6", "claro/11-design", "oscuro/05-support",
]
# Tamaño de pantalla y recorte sin la barra de estado ni el gesto de inicio. Todos los recortes
# miden 1080x2240 para que las capturas salgan iguales venga de donde venga el juego.
CROPS = {
    (1080, 2400): (0, 112, 1080, 2352),  # Pixel 7 del emulador de capturas.yml
    (1080, 2340): (0, 75, 1080, 2315),  # Huawei P30 Pro
}


def main(src: Path, dst: Path) -> None:
    dst.mkdir(parents=True, exist_ok=True)
    for item in README:
        image = Image.open(src / f"{item}.png").convert("RGB")
        if image.size not in CROPS:
            raise SystemExit(f"{item}: mide {image.size}, se esperaba una de {list(CROPS)}")
        image = image.crop(CROPS[image.size]).resize((540, 1120), Image.LANCZOS)
        out = dst / (item.replace("/", "-") + ".webp")
        image.save(out, "WEBP", quality=90, method=6)
        print(f"{out} ({out.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("uso: capturas_readme.py <carpeta de tools/capturas.py> <destino>")
    main(Path(sys.argv[1]), Path(sys.argv[2]))
