#!/usr/bin/env python3
"""Capturas de BRÚJULA en un emulador o teléfono conectado por adb.

Instala el APK, abre cada pantalla con los datos de demostración (`--es open_destination …`)
y guarda una captura por pantalla en tema claro y oscuro, más la bienvenida y las ocho escenas
del recorrido (carpeta `escenario`). Antes de cada captura espera a que la pantalla tenga
contenido estable y cierra los avisos de «no responde» del sistema.

    python3 tools/capturas.py app/build/outputs/apk/debug/app-debug.apk capturas [--scroll N]

Con `--scroll N` guarda además N capturas de cada pantalla desplazando hacia abajo (`-2`, `-3`…),
para revisar las pantallas largas enteras. Las del README salen de las primeras con
tools/capturas_readme.py.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PACKAGE = "es.brujula.jitai"
ACTIVITY = f"{PACKAGE}/.MainActivity"
SCREENS = [
    "home", "checkin", "zones", "myday", "support", "progress", "settings",
    "why", "summary", "about", "design", "milestone/6",
]
# La bienvenida y el recorrido van siempre sobre fondo oscuro: una sola pasada. `tour:N` abre
# el recorrido parado en la escena N.
STAGE = ["welcome"] + [f"tour:{n}" for n in range(1, 9)]
THEMES = {"claro": "no", "oscuro": "yes"}
# Barra superior y barra de pestañas suman menos de 10 textos; una pantalla con contenido, más.
MIN_TEXTS = 12
# La bienvenida y las escenas del recorrido llevan poco texto.
MIN_TEXTS_STAGE = 3
ANR_TEXTS = ("isn't responding", "no responde", "keeps stopping", "se detiene")
ANR_BUTTONS = ("Wait", "Esperar", "Close app", "Cerrar aplicación")


def adb(*args: str, check: bool = True) -> str:
    result = subprocess.run(["adb", *args], capture_output=True, text=True)
    if check and result.returncode != 0:
        raise SystemExit(f"adb {' '.join(args)} falló: {result.stderr.strip()}")
    return result.stdout.strip()


def shell(command: str, check: bool = True) -> str:
    return adb("shell", command, check=check)


def wait_for_boot() -> None:
    adb("wait-for-device")
    for _ in range(150):
        if shell("getprop sys.boot_completed", check=False) == "1":
            return
        time.sleep(2)
    raise SystemExit("El dispositivo no terminó de arrancar.")


def clean_status_bar() -> None:
    shell("settings put global sysui_demo_allowed 1", check=False)
    for extra in (
        "-e command enter",
        "-e command clock -e hhmm 0930",
        "-e command battery -e level 100 -e plugged false -e powersave false",
        "-e command network -e wifi show -e level 4 -e fully true -e mobile hide -e airplane hide -e nosim hide",
        "-e command notifications -e visible false",
    ):
        shell(f"am broadcast -a com.android.systemui.demo {extra}", check=False)


def ui_nodes() -> list[ET.Element] | None:
    """Árbol de accesibilidad de la pantalla, o None si uiautomator no lo da."""
    out = shell("uiautomator dump /sdcard/brujula-ui.xml", check=False)
    if "dumped" not in out.lower():
        return None
    raw = adb("exec-out", "cat", "/sdcard/brujula-ui.xml", check=False)
    try:
        return list(ET.fromstring(raw).iter("node"))
    except ET.ParseError:
        return None


def dismiss_system_dialog(nodes: list[ET.Element]) -> bool:
    texts = " ".join(n.get("text", "") for n in nodes).lower()
    if not any(t.lower() in texts for t in ANR_TEXTS):
        return False
    for label in ANR_BUTTONS:
        for node in nodes:
            if node.get("text") == label:
                x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds", "")))
                shell(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}", check=False)
                print(f"  aviso del sistema cerrado ({label})", flush=True)
                time.sleep(1.5)
                return True
    return False


def wait_until_ready(screen: str, timeout: float = 40, min_texts: int = MIN_TEXTS) -> bool:
    """Espera a que la app esté delante, sin avisos encima y con un número de textos estable."""
    deadline = time.monotonic() + timeout
    previous = -1
    while time.monotonic() < deadline:
        nodes = ui_nodes()
        if nodes is None:
            time.sleep(1)
            continue
        if dismiss_system_dialog(nodes):
            previous = -1
            continue
        ours = [n for n in nodes if n.get("package") == PACKAGE and (n.get("text") or n.get("content-desc"))]
        others = {n.get("package") for n in nodes} - {PACKAGE, "com.android.systemui", None}
        count = len(ours)
        if not others and count >= min_texts and count == previous:
            return True
        previous = count
        time.sleep(1.5)
    return False


def open_screen(destination: str, attempts: int = 3, min_texts: int = MIN_TEXTS) -> None:
    for attempt in range(1, attempts + 1):
        # -S cierra la app antes: si ya está abierta, `am start` solo la trae delante y no entrega el extra.
        # allow_screenshots: la app protege la pantalla por defecto (FLAG_SECURE) y la captura
        # saldría en negro; el extra solo lo atiende la compilación de depuración.
        shell(f"am start -S -W -n {ACTIVITY} --es open_destination {destination} --ez allow_screenshots true")
        time.sleep(1.5)
        if wait_until_ready(destination, min_texts=min_texts):
            time.sleep(1)
            return
        print(f"  {destination} no estaba lista (intento {attempt} de {attempts})", flush=True)
    print(f"  aviso: {destination} se captura sin confirmar que esté lista", flush=True)


def scroll_down() -> None:
    width, height = map(int, re.search(r"(\d+)x(\d+)", shell("wm size")).groups())
    shell(f"input swipe {width // 2} {int(height * 0.78)} {width // 2} {int(height * 0.26)} 450", check=False)
    time.sleep(1.5)


def file_name(screen: str) -> str:
    """El destino sin los signos que no valen en un nombre de archivo."""
    return re.sub(r"[:/]", "-", screen)


def capture(target: Path) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    png = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, check=True).stdout
    if not png.startswith(b"\x89PNG"):
        raise SystemExit(f"Captura no válida para {target.name}")
    target.write_bytes(png)
    print(f"  {target} ({len(png) // 1024} KB)", flush=True)


def main() -> None:
    args = sys.argv[1:]
    scrolls = 0
    if "--scroll" in args:
        position = args.index("--scroll")
        scrolls = int(args[position + 1])
        del args[position:position + 2]
    if len(args) != 2:
        raise SystemExit(__doc__)
    apk, out = Path(args[0]), Path(args[1])
    wait_for_boot()
    for setting in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        shell(f"settings put global {setting} 0", check=False)
    # Sin diálogos de «no responde»: en un emulador lento el lanzador los provoca sin motivo.
    shell("settings put global hide_error_dialogs 1", check=False)
    adb("install", "-r", str(apk))
    shell(f"pm grant {PACKAGE} android.permission.POST_NOTIFICATIONS", check=False)

    # Primer arranque: crea la base de datos local, siembra los datos de demostración y
    # enseña la bienvenida.
    shell(f"am start -W -n {ACTIVITY} --ez allow_screenshots true")
    time.sleep(8)
    wait_until_ready("primer arranque", timeout=60, min_texts=MIN_TEXTS_STAGE)

    # Calentamiento: recién arrancado el emulador y con el APK de depuración, las primeras
    # aperturas pueden tardar más de 5 s en pintar y Android las da por bloqueadas.
    print("Calentamiento", flush=True)
    for screen in SCREENS:
        open_screen(screen, attempts=1)
    shell("logcat -b all -c", check=False)

    for theme, night in THEMES.items():
        shell(f"cmd uimode night {night}")
        time.sleep(3)
        clean_status_bar()
        print(f"Tema {theme}", flush=True)
        for index, screen in enumerate(SCREENS, start=1):
            open_screen(screen)
            capture(out / theme / f"{index:02d}-{file_name(screen)}.png")
            for extra in range(2, scrolls + 2):
                scroll_down()
                capture(out / theme / f"{index:02d}-{file_name(screen)}-{extra}.png")

    print("Escenario", flush=True)
    for index, screen in enumerate(STAGE, start=1):
        open_screen(screen, min_texts=MIN_TEXTS_STAGE)
        capture(out / "escenario" / f"{index:02d}-{file_name(screen)}.png")

    shell("am broadcast -a com.android.systemui.demo -e command exit", check=False)

    # Si la app se colgó o se cerró durante las capturas (tras el calentamiento), que conste.
    events = shell("logcat -d -b events", check=False).splitlines()
    problems = [line for line in events if ("am_anr" in line or "am_crash" in line) and PACKAGE in line]
    crashes = shell("logcat -d -b crash", check=False)
    for line in problems:
        print(f"AVISO {line}", flush=True)
    if PACKAGE in crashes:
        print(crashes[-4000:], flush=True)
    if not problems and PACKAGE not in crashes:
        print("Sin cierres ni bloqueos de la app.", flush=True)


if __name__ == "__main__":
    main()
