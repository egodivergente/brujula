"""Genera los pacientes inventados del panel.

Simula los registros de cada persona día a día y saca de ellos los mismos resúmenes que
exportaría BRÚJULA 1.7.0 (FhirSummaryExport.kt): mismos códigos, las cifras acumuladas desde
el primer día, las de lo ocurrido desde el resumen anterior y el mismo redondeo. Con la misma
semilla sale siempre lo mismo.

    python panel/herramientas/generar_pacientes.py

Escribe en panel/datos y, para las pruebas, los valores reales de cada periodo en
panel/pruebas/verdad.json.
"""
import json
import math
import random
import uuid
from datetime import datetime, timedelta, timezone
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
SISTEMA = "http://example.org/fhir/brujula/CodeSystem/resumen-pactado"
UCUM = "http://unitsofmeasure.org"
# Etiqueta estándar de HL7 para datos de prueba. cargar.py no sube nada que no la lleve.
PRUEBA = {"system": "http://terminology.hl7.org/CodeSystem/v3-ActReason", "code": "HTEST", "display": "test health data"}

# impulso, margen y ánimo: valor al empezar y al acabar. registro: probabilidad diaria.
# dias: cuánto dura la simulación, si pasa de la última consulta.
PACIENTES = [
    dict(id="brj-demo-1", nombre="Iván", meta="Tomarme una pausa", semilla=11, inicio="2026-09-24", consultas=[14, 28, 42, 56, 70, 84],
         impulso=(6.8, 3.4), margen=(3.9, 7.2), animo=(4.6, 6.7), registro=(0.72, 0.86), alivio=-2.6, util=0.62),
    dict(id="brj-demo-2", nombre="Samuel", meta="Hoy, sin consumir", semilla=23, inicio="2026-10-08", consultas=[14, 28, 42, 56, 70],
         impulso=(5.6, 5.4), margen=(5.0, 5.2), animo=(5.4, 5.0), registro=(0.80, 0.42), alivio=-1.2, util=0.28),
    dict(id="brj-demo-3", nombre="Adrià", meta="Hoy, sin consumir", semilla=37, inicio="2026-10-15", consultas=[14, 28, 42, 63],
         impulso=(4.6, 6.6), margen=(6.4, 4.2), animo=(6.2, 4.6), registro=(0.84, 0.74), alivio=-1.6, util=0.5),
    dict(id="brj-demo-4", nombre="Óscar", meta="Tomarme una pausa", semilla=41, inicio="2026-12-02", consultas=[14], dias=28,
         impulso=(6.0, 5.4), margen=(4.8, 5.4), animo=(5.2, 5.6), registro=(0.78, 0.78), alivio=-1.8, util=0.5),
    dict(id="brj-demo-5", nombre="Nico", meta="Tomarme una pausa", semilla=59, inicio="2026-11-05", consultas=[14, 28, 42],
         impulso=(2.6, 2.0), margen=(7.8, 8.2), animo=(6.8, 7.2), registro=(0.70, 0.76), alivio=-2.0, util=0.5),
]


def redondea(x):
    """Como roundToInt() de Kotlin: los medios, hacia arriba."""
    return math.floor(x + 0.5)


def media(valores):
    return redondea(sum(valores) / len(valores) * 10) / 10 if valores else 0.0


def nota(rng, centro, ancho=1.5):
    return max(0, min(10, round(rng.gauss(centro, ancho))))


def simula(p):
    rng = random.Random(p["semilla"])
    total = p.get("dias", p["consultas"][-1])
    entre = lambda par, dia: par[0] + (par[1] - par[0]) * dia / total
    registros, pares, pausas, avisos = [], [], [], []
    for dia in range(total):
        if dia and rng.random() > entre(p["registro"], dia):
            continue
        impulso = nota(rng, entre(p["impulso"], dia), 1.8)
        margen = nota(rng, entre(p["margen"], dia))
        registros.append((dia, impulso, margen, nota(rng, entre(p["animo"], dia))))
        if rng.random() < 0.12:
            pausas.append(dia)
        if impulso < 7 and margen > 3:
            continue
        valor = "util" if rng.random() < p["util"] else rng.choice(["inoportuno", "repetido", None])
        avisos.append((dia, valor))
        if rng.random() < 0.7:
            pausas.append(dia)
        if rng.random() < 0.85:
            despues = max(0, min(10, impulso + round(rng.gauss(p["alivio"], 1.5))))
            margen2 = max(0, min(10, margen + round(rng.gauss(-p["alivio"] * 0.7, 1.2))))
            registros.append((dia, despues, margen2, nota(rng, entre(p["animo"], dia))))
            pares.append((dia, despues - impulso, margen2 - margen))
    return registros, pares, pausas, avisos


def resumen(datos, hasta, desde=0):
    """Lo que la app exportaría el día `hasta`. Con `desde`, lo que pasó solo en ese periodo."""
    registros, pares, pausas, avisos = ([x for x in lista if desde <= (x if isinstance(x, int) else x[0]) < hasta] for lista in datos)
    dias = {r[0] for r in registros}
    r = {
        "animo-medio": media([x[3] for x in registros]),
        "impulso-medio": media([x[1] for x in registros]),
        "margen-medio": media([x[2] for x in registros]),
        "dias-con-registro-7d": redondea(len([d for d in dias if d >= hasta - 7]) * 100 / 7),
        "dias-con-registro-desde-inicio": redondea(len(dias) * 100 / (hasta - desde)),
        "registros-totales": len(registros),
        "pausas-de-calma": len(pausas),
    }
    if pares:
        r["reevaluaciones"] = len(pares)
        r["reevaluaciones-con-menos-impulso"] = len([x for x in pares if x[1] < 0])
        r["cambio-impulso-tras-momento-intenso"] = media([x[1] for x in pares])
        r["cambio-margen-tras-momento-intenso"] = media([x[2] for x in pares])
    if avisos:
        r["avisos-recibidos"] = len(avisos)
        for codigo, valor in (("avisos-utiles", "util"), ("avisos-inoportunos", "inoportuno"), ("avisos-repetidos", "repetido")):
            r[codigo] = len([x for x in avisos if x[1] == valor])
    return r


TEXTOS = {
    "animo-medio": "Ánimo medio autoinformado (0-10)",
    "impulso-medio": "Impulso de consumo medio autoinformado (0-10)",
    "margen-medio": "Margen percibido medio autoinformado (0-10)",
    "dias-con-registro-7d": "Días con registro en los últimos 7 días",
    "dias-con-registro-desde-inicio": "Días con registro desde el primero",
    "registros-totales": "Registros completados",
    "pausas-de-calma": "Pausas de calma completadas",
    "reevaluaciones": "Reevaluaciones tras un momento intenso",
    "reevaluaciones-con-menos-impulso": "Reevaluaciones en las que el impulso bajó",
    "cambio-impulso-tras-momento-intenso": "Cambio medio del impulso tras un momento intenso (puntos)",
    "cambio-margen-tras-momento-intenso": "Cambio medio del margen tras un momento intenso (puntos)",
    "avisos-recibidos": "Avisos recibidos",
    "avisos-utiles": "Avisos valorados como útiles",
    "avisos-inoportunos": "Avisos valorados como en mal momento",
    "avisos-repetidos": "Avisos valorados como repetidos",
    "semana-programa": "Semana del programa (de 12)",
    "meta": "Meta elegida",
    "primer-registro": "Fecha del primer registro",
    "dias-con-registro": "Días con registro en el periodo",
}
PUNTOS = {"animo-medio", "impulso-medio", "margen-medio", "cambio-impulso-tras-momento-intenso", "cambio-margen-tras-momento-intenso"}


def del_periodo(datos, hasta, desde):
    """Las mismas cifras contadas solo desde el resumen anterior, como las separa la app."""
    r = resumen(datos, hasta, desde)
    dias = r.pop("dias-con-registro-desde-inicio")
    del r["dias-con-registro-7d"]
    if not r["registros-totales"]:
        r = {c: v for c, v in r.items() if c not in PUNTOS}
    return {**r, "dias-con-registro": dias}


def exportado(p, datos, hasta, desde, primero):
    """(código, valor, del periodo) de todo lo que lleva el archivo del día `hasta`."""
    filas = [(c, v, False) for c, v in resumen(datos, hasta).items()]
    filas += [("semana-programa", min(12, (hasta - 1) // 7 + 1), False), ("meta", p["meta"], False), ("primer-registro", primero, False)]
    if desde:
        filas += [(c, v, True) for c, v in del_periodo(datos, hasta, desde).items()]
    return filas


def observacion(codigo, valor, fecha, desde=None):
    """Con `desde`, la observación cubre un periodo en vez de un instante."""
    o = {
        "resourceType": "Observation",
        "status": "final",
        "category": [{"coding": [{"system": "http://terminology.hl7.org/CodeSystem/observation-category", "code": "survey", "display": "Survey"}]}],
        "code": {"coding": [{"system": SISTEMA, "code": codigo, "display": TEXTOS[codigo]}], "text": TEXTOS[codigo]},
        **({"effectivePeriod": {"start": desde, "end": fecha}} if desde else {"effectiveDateTime": fecha}),
    }
    if codigo == "meta":
        o["valueString"] = valor
    elif codigo == "primer-registro":
        o["valueDateTime"] = valor
    elif codigo in PUNTOS:
        o["valueQuantity"] = {"value": valor, "unit": "puntos", "system": UCUM, "code": "{score}"}
    elif codigo.startswith("dias-"):
        o["valueQuantity"] = {"value": valor, "unit": "%", "system": UCUM, "code": "%"}
    else:
        o["valueInteger"] = valor
    return o


def identificador(*partes):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, "/".join(partes)))


def main():
    entradas, verdad = [], {}
    for p in PACIENTES:
        datos = simula(p)
        inicio = datetime.fromisoformat(p["inicio"]).replace(hour=9, minute=20, tzinfo=timezone.utc)
        paciente = {"resourceType": "Patient", "id": p["id"], "meta": {"tag": [PRUEBA]}, "active": True, "name": [{"use": "usual", "text": p["nombre"]}]}
        entradas.append({"fullUrl": f"urn:uuid:{identificador(p['id'])}", "resource": paciente, "request": {"method": "PUT", "url": f"Patient/{p['id']}"}})
        verdad[p["id"]] = []
        anterior, fecha_anterior = 0, None
        for n, dia in enumerate(p["consultas"]):
            fecha = (inicio + timedelta(days=dia, minutes=7 * n)).strftime("%Y-%m-%dT%H:%M:%SZ")
            primero = inicio.strftime("%Y-%m-%dT%H:%M:%SZ")
            for codigo, valor, periodo in exportado(p, datos, dia, anterior, primero):
                o = observacion(codigo, valor, fecha, fecha_anterior if periodo else None)
                ident = identificador(p["id"], fecha, codigo, *(["periodo"] if periodo else []))
                o = {"resourceType": "Observation", "id": ident, "meta": {"tag": [PRUEBA]},
                     **{k: v for k, v in o.items() if k != "resourceType"}, "subject": {"reference": f"Patient/{p['id']}"}}
                entradas.append({"fullUrl": f"urn:uuid:{o['id']}", "resource": o, "request": {"method": "PUT", "url": f"Observation/{o['id']}"}})
            verdad[p["id"]].append({"fecha": fecha, **resumen(datos, dia, anterior)})
            anterior, fecha_anterior = dia, fecha

    escribe(RAIZ / "datos/pacientes.json", {"resourceType": "Bundle", "type": "transaction", "entry": entradas})

    # Un archivo tal y como sale del teléfono: sin paciente. Es la segunda consulta de Óscar,
    # sacada de la misma simulación que la primera para que las dos encajen.
    oscar = next(p for p in PACIENTES if p["id"] == "brj-demo-4")
    datos = simula(oscar)
    fecha = "2026-12-30T09:27:00Z"
    primera = verdad[oscar["id"]][-1]["fecha"]
    anterior = oscar["consultas"][-1]
    verdad["telefono"] = [{"fecha": fecha, **resumen(datos, 28, anterior)}]
    escribe(RAIZ / "pruebas/verdad.json", verdad)
    escribe(RAIZ / "datos/ejemplo-del-telefono.json", {
        "resourceType": "Bundle", "type": "collection", "timestamp": fecha,
        "entry": [{"fullUrl": f"urn:uuid:{identificador('telefono', fecha, c, *(['periodo'] if periodo else []))}",
                   "resource": observacion(c, v, fecha, primera if periodo else None)}
                  for c, v, periodo in exportado(oscar, datos, 28, anterior, f"{oscar['inicio']}T09:20:00Z")],
    })
    print(f"{len(PACIENTES)} pacientes, {len(entradas)} recursos")


def escribe(ruta, contenido):
    ruta.write_text(json.dumps(contenido, ensure_ascii=False, indent=1) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
