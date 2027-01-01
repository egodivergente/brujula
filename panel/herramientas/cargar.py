"""Sube los pacientes inventados a un servidor FHIR.

    python panel/herramientas/cargar.py https://<espacio>-<servicio>.fhir.azurehealthcareapis.com

Contra Azure lee la credencial de la variable FHIR_TOKEN. Sube cada paciente en una
transacción (o entra entero o no entra) y se puede repetir: cada recurso tiene un
identificador fijo. Se niega a subir nada que no lleve la etiqueta de datos de prueba.
"""
import json
import os
import sys
import urllib.error
import urllib.request
from itertools import groupby
from pathlib import Path

DATOS = Path(__file__).resolve().parent.parent / "datos/pacientes.json"


class SinDesvios(urllib.request.HTTPRedirectHandler):
    """No seguir redirecciones: se llevarían la credencial a otro sitio."""

    def redirect_request(self, *_):
        return None


def es_de_prueba(recurso):
    return any(t.get("code") == "HTEST" for t in recurso.get("meta", {}).get("tag", []))


def paciente_de(entrada):
    r = entrada["resource"]
    return f"Patient/{r['id']}" if r["resourceType"] == "Patient" else r["subject"]["reference"]


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    servidor = sys.argv[1].rstrip("/")
    token = os.environ.get("FHIR_TOKEN")
    if token and not servidor.startswith("https://"):
        sys.exit("La credencial solo se envía por https.")
    entradas = json.loads(DATOS.read_text(encoding="utf-8"))["entry"]
    if not all(es_de_prueba(e["resource"]) for e in entradas):
        sys.exit("Hay recursos sin la etiqueta de datos de prueba (HTEST). No se sube nada.")
    abrir = urllib.request.build_opener(SinDesvios).open
    for paciente, grupo in groupby(entradas, paciente_de):
        grupo = list(grupo)
        cuerpo = json.dumps({"resourceType": "Bundle", "type": "transaction", "entry": grupo}, ensure_ascii=False).encode()
        cabeceras = {"Content-Type": "application/fhir+json", "Accept": "application/fhir+json"}
        if token:
            cabeceras["Authorization"] = f"Bearer {token}"
        try:
            with abrir(urllib.request.Request(servidor + "/", cuerpo, cabeceras), timeout=60) as respuesta:
                print(f"{paciente}: {len(grupo)} recursos ({respuesta.status})")
        except urllib.error.HTTPError as error:
            sys.exit(f"{paciente}: {error.code}\n{error.read().decode(errors='replace')[:1500]}")


if __name__ == "__main__":
    main()
