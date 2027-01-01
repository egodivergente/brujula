"""Sirve el panel en este ordenador, con un servidor FHIR mínimo al lado para desarrollar.

    python panel/herramientas/servidor_local.py [puerto]

Solo escucha en este equipo y guarda en memoria: al cerrarlo, vuelve a los datos de muestra.
Imita lo que el panel usa de Azure (búsqueda por etiqueta, páginas y transacciones); no
valida los recursos como lo haría un servidor de verdad.
"""
import json
import sys
import uuid
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlsplit

RAIZ = Path(__file__).resolve().parent.parent
ALMACEN = {}
PAGINA_MAXIMA = 100


def aplicar(bundle):
    if bundle.get("resourceType") != "Bundle" or bundle.get("type") != "transaction":
        raise ValueError("se esperaba un Bundle de tipo transaction")
    nuevos = {}
    for entrada in bundle["entry"]:
        recurso, tipo = dict(entrada["resource"]), entrada["resource"]["resourceType"]
        if entrada["request"]["method"] == "POST":
            recurso["id"] = str(uuid.uuid4())
        nuevos[(tipo, recurso["id"])] = recurso
    ALMACEN.update(nuevos)
    return {"resourceType": "Bundle", "type": "transaction-response", "entry": [{"response": {"status": "200"}} for _ in nuevos]}


class Peticion(SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(RAIZ), **kwargs)

    def responde(self, estado, contenido):
        cuerpo = json.dumps(contenido, ensure_ascii=False).encode()
        self.send_response(estado)
        self.send_header("Content-Type", "application/fhir+json; charset=utf-8")
        self.send_header("Content-Length", str(len(cuerpo)))
        self.end_headers()
        self.wfile.write(cuerpo)

    def end_headers(self):
        self.send_header("Cache-Control", "no-store")
        super().end_headers()

    def do_GET(self):
        url = urlsplit(self.path)
        if url.path == "/config.json":
            return self.responde(200, {"fhir": "/fhir"})
        if not url.path.startswith("/fhir/"):
            return super().do_GET()
        tipo, q = url.path.removeprefix("/fhir/"), parse_qs(url.query)
        etiqueta = q.get("_tag", [None])[0]
        lista = [r for (t, _), r in ALMACEN.items() if t == tipo and (etiqueta is None or any(x["code"] == etiqueta for x in r.get("meta", {}).get("tag", [])))]
        n, desde = min(int(q.get("_count", [10])[0]), PAGINA_MAXIMA), int(q.get("ct", [0])[0])
        bundle = {"resourceType": "Bundle", "type": "searchset", "entry": [{"resource": r} for r in lista[desde:desde + n]], "link": []}
        if desde + n < len(lista):
            bundle["link"].append({"relation": "next", "url": f"http://{self.headers['Host']}/fhir/{tipo}?_tag={etiqueta or ''}&_count={n}&ct={desde + n}"})
        self.responde(200, bundle)

    def do_POST(self):
        if self.path.rstrip("/") != "/fhir":
            return self.responde(404, {"resourceType": "OperationOutcome"})
        try:
            self.responde(200, aplicar(json.loads(self.rfile.read(int(self.headers["Content-Length"])))))
        except (ValueError, KeyError, TypeError) as error:
            self.responde(400, {"resourceType": "OperationOutcome", "issue": [{"severity": "error", "code": "invalid", "diagnostics": str(error)}]})

    def log_message(self, *_):
        pass


if __name__ == "__main__":
    puerto = int(sys.argv[1]) if len(sys.argv) > 1 else 8765
    aplicar(json.loads((RAIZ / "datos/pacientes.json").read_text(encoding="utf-8")))
    print(f"http://127.0.0.1:{puerto}", flush=True)
    ThreadingHTTPServer(("127.0.0.1", puerto), Peticion).serve_forever()
