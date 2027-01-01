// La puerta de la nube: quién entra, qué deja pasar y qué no sale nunca.
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { createServer, get } from "node:http";
import { after, before, beforeEach, test } from "node:test";
import { asignar } from "../fuente.js";
import { crearServidor, resumirClave } from "../nube/servidor.mjs";
import { leerArchivo, SISTEMA } from "../resumen.js";

const CLAVE = "jara encina río 27";
const recibidas = [];
let responder, falso, panel, base, reloj = Date.now();

const escuchar = (s) => new Promise((listo) => s.listen(0, "127.0.0.1", () => listo(`http://127.0.0.1:${s.address().port}`)));
const etiqueta = { tag: [{ code: "HTEST" }] };
const observacion = (cambios = {}) => ({
  resourceType: "Observation", meta: etiqueta, subject: { reference: "Patient/oscar" }, effectiveDateTime: "2026-12-30T09:27:00Z", valueInteger: 4,
  code: { coding: [{ system: SISTEMA, code: "registros-totales", display: "Registros" }] }, ...cambios,
});
const envio = (recurso = observacion(), request = { method: "POST", url: "Observation" }) =>
  JSON.stringify({ resourceType: "Bundle", type: "transaction", entry: [{ resource: recurso, request }] });

before(async () => {
  falso = createServer(async (p, r) => {
    let cuerpo = "";
    for await (const parte of p) cuerpo += parte;
    recibidas.push({ metodo: p.method, url: p.url, credencial: p.headers.authorization, cuerpo });
    const [estado, contenido] = responder(p);
    r.writeHead(estado).end(JSON.stringify(contenido));
  });
  const fhir = await escuchar(falso);
  panel = crearServidor({ fhir, clave: await resumirClave(CLAVE), secreto: "s".repeat(64), credencial: async () => "TOKEN-SECRETO", ahora: () => reloj });
  base = await escuchar(panel);
});
after(() => { falso.close(); panel.close(); });
beforeEach(() => { recibidas.length = 0; responder = () => [200, { resourceType: "Bundle", entry: [] }]; });

const pide = (ruta, opciones = {}) => fetch(base + ruta, { redirect: "manual", ...opciones });
const entra = (clave, ip = "1.1.1.1:50") => pide("/entrar", { method: "POST", body: new URLSearchParams({ clave }), headers: { "x-forwarded-for": ip } });
const sesion = async () => (await entra(CLAVE)).headers.get("set-cookie").split(";")[0];

test("sin entrar no se ve nada, ni se llama al servidor de datos", async () => {
  assert.equal((await pide("/")).headers.get("location"), "/entrar");
  for (const ruta of ["/config.json", "/app.js", "/fhir/Patient", "/fhir/Observation", "/datos/ejemplo-del-telefono.json"]) assert.equal((await pide(ruta)).status, 401, ruta);
  assert.equal((await pide("/fhir/", { method: "POST", body: envio() })).status, 401);
  for (const ruta of ["/entrar", "/estilo.css", "/tema.js"]) assert.equal((await pide(ruta)).status, 200, ruta);
  assert.equal(recibidas.length, 0);
});

test("la clave buena entra y la mala no", async () => {
  const mala = await entra("otra");
  assert.equal(mala.headers.get("location"), "/entrar#no");
  assert.equal(mala.headers.get("set-cookie"), null);
  const buena = await entra(` ${CLAVE.normalize("NFD")} `);
  assert.equal(buena.headers.get("location"), "/");
  assert.match(buena.headers.get("set-cookie"), /^__Host-sesion=.*Secure; HttpOnly; SameSite=Lax$/);
  const cookie = buena.headers.get("set-cookie").split(";")[0];
  assert.equal((await pide("/", { headers: { cookie } })).status, 200);
});

test("una sesión caducada o retocada no vale", async () => {
  const cookie = await sesion();
  const [nombre, valor] = cookie.split("=");
  const [caduca, firma] = valor.split(".");
  assert.equal((await pide("/config.json", { headers: { cookie: `${nombre}=${Number(caduca) + 1}.${firma}` } })).status, 401);
  reloj += 13 * 60 * 60 * 1000;
  assert.equal((await pide("/config.json", { headers: { cookie } })).status, 401);
});

test("a los ocho fallos espera, aunque lleguen a la vez o finjan otra dirección", async () => {
  const ip = "2.2.2.2:80";
  await Promise.all(Array.from({ length: 12 }, (_, i) => entra("mala", `9.9.9.${i}, ${ip}`)));
  assert.equal((await entra(CLAVE, ip)).headers.get("location"), "/entrar#espera");
  assert.equal((await entra(CLAVE, "3.3.3.3:80")).headers.get("location"), "/");
  reloj += 11 * 60 * 1000;
  assert.equal((await entra(CLAVE, ip)).headers.get("location"), "/");
});

test("leer: siempre con la etiqueta de prueba, páginas propias y sin enseñar la credencial", async () => {
  responder = (p) => [200, { resourceType: "Bundle", entry: [{ resource: observacion() }, { resource: observacion({ meta: {} }) }],
    link: [{ relation: "next", url: `https://interno.fhir.azurehealthcareapis.com${p.url}&ct=abc%2B1` }] }];
  const r = await pide("/fhir/Observation?_tag=OTRA&_count=9999&_include=*", { headers: { cookie: await sesion() } });
  const texto = await r.text();
  assert.equal(recibidas[0].url, "/Observation?_tag=HTEST&_count=100");
  assert.equal(recibidas[0].credencial, "Bearer TOKEN-SECRETO");
  assert.doesNotMatch(texto, /TOKEN-SECRETO|interno/);
  const pagina = JSON.parse(texto);
  assert.equal(pagina.entry.length, 1);
  await pide(pagina.link[0].url, { headers: { cookie: await sesion() } });
  assert.equal(new URL(recibidas[1].url, "http://x").searchParams.get("ct"), "abc+1");
});

const conPaciente = () => [200, { resourceType: "Bundle", entry: [{ resource: { resourceType: "Patient" } }] }];
const manda = async (body, extra = {}) => pide("/fhir/", { method: "POST", body, headers: { cookie: await sesion(), ...extra } });

test("añadir: lo que no es un resumen de prueba no llega al servidor de datos", async () => {
  responder = conPaciente;
  const malos = {
    "sin etiqueta": envio(observacion({ meta: {} })),
    "paciente de fuera": envio(observacion({ subject: { reference: "https://otro/Patient/1" } })),
    "paciente por búsqueda": envio(observacion({ subject: { reference: "Patient?name=x" } })),
    borrar: envio(observacion(), { method: "DELETE", url: "Observation/1" }),
    "otro recurso": envio(observacion({ resourceType: "Patient" })),
    "otro código": envio(observacion({ code: { coding: [{ system: "http://loinc.org", code: "1-1", display: "x" }] } })),
    "valor imposible": envio(observacion({ valueInteger: 1e9 })),
    "valor de texto": envio(observacion({ valueInteger: "4" })),
    "sin fecha": envio(observacion({ effectiveDateTime: undefined })),
    "fecha y periodo a la vez": envio(observacion({ effectivePeriod: { start: "2026-12-01T00:00:00Z", end: "2026-12-30T00:00:00Z" } })),
    "periodo al revés": envio(observacion({ effectiveDateTime: undefined, effectivePeriod: { start: "2026-12-30T00:00:00Z", end: "2026-12-01T00:00:00Z" } })),
    "periodo sin final": envio(observacion({ effectiveDateTime: undefined, effectivePeriod: { start: "2026-12-01T00:00:00Z" } })),
    "texto en otra cifra": envio(observacion({ valueInteger: undefined, valueString: "hola" })),
    "texto de más": envio(observacion({ valueString: "hola" })),
    "meta larga": envio(observacion({ code: { coding: [{ system: SISTEMA, code: "meta", display: "Meta" }] }, valueInteger: undefined, valueString: "x".repeat(81) })),
    "meta con etiquetas": envio(observacion({ code: { coding: [{ system: SISTEMA, code: "meta", display: "Meta" }] }, valueInteger: undefined, valueString: "<b>x</b>" })),
    "meta con saltos": envio(observacion({ code: { coding: [{ system: SISTEMA, code: "meta", display: "Meta" }] }, valueInteger: undefined, valueString: "a\nb" })),
    "primer registro sin fecha": envio(observacion({ code: { coding: [{ system: SISTEMA, code: "primer-registro", display: "Primer registro" }] } })),
    "primer registro que no es fecha": envio(observacion({ code: { coding: [{ system: SISTEMA, code: "primer-registro", display: "Primer registro" }] }, valueInteger: undefined, valueDateTime: "ayer" })),
    "fecha en otra cifra": envio(observacion({ valueDateTime: "2026-12-01T00:00:00Z" })),
    "meta sin texto": envio(observacion({ code: { coding: [{ system: SISTEMA, code: "meta", display: "Meta" }] } })),
    "demasiadas": JSON.stringify({ resourceType: "Bundle", type: "transaction", entry: Array(51).fill(JSON.parse(envio()).entry[0]) }),
    "dos pacientes": JSON.stringify({ resourceType: "Bundle", type: "transaction", entry: [envio(), envio(observacion({ subject: { reference: "Patient/ivan" } }))].map((e) => JSON.parse(e).entry[0]) }),
    vacío: "{", nulo: "null", lista: '{"resourceType":"Bundle","type":"transaction","entry":[null]}',
  };
  for (const [nombre, cuerpo] of Object.entries(malos)) assert.equal((await manda(cuerpo)).status, 400, nombre);
  assert.equal((await manda("x".repeat(1024 * 1024 + 1))).status, 413);
  assert.equal((await manda(envio(), { origin: "https://otro.example" })).status, 403);
  assert.equal((await manda(envio(), { origin: "null" })).status, 403);
  assert.equal(recibidas.length, 0);
});

test("añadir: los campos de más se quedan en la puerta y la respuesta no enseña el servidor", async () => {
  responder = conPaciente;
  const raro = JSON.parse(envio(observacion({ id: "x", contained: [{ resourceType: "Patient" }], performer: [{ reference: "Patient?name=x" }], note: [{ text: "x" }] })));
  Object.assign(raro.entry[0], { fullUrl: "https://interno/1" });
  raro.entry[0].request.ifNoneExist = "code=x";
  const r = await manda(JSON.stringify(raro));
  assert.deepEqual(await r.json(), { guardadas: 1 });
  assert.equal(recibidas[0].url, "/Patient?_id=oscar&_tag=HTEST");
  assert.doesNotMatch(recibidas[1].cuerpo, /contained|performer|note|fullUrl|interno|ifNoneExist|"id"/);
});

test("añadir: a un paciente que no existe, no", async () => {
  assert.equal((await manda(envio())).status, 400);
  assert.equal(recibidas.length, 1);
});

test("añadir: el archivo del teléfono pasa entero y sin cambiar sus cifras", async () => {
  responder = conPaciente;
  const { observaciones } = leerArchivo(readFileSync(new URL("../datos/ejemplo-del-telefono.json", import.meta.url), "utf8"));
  const entry = asignar(observaciones, "oscar").map((resource) => ({ resource, request: { method: "POST", url: "Observation" } }));
  assert.equal((await manda(JSON.stringify({ resourceType: "Bundle", type: "transaction", entry }))).status, 200);
  const cuando = (o) => o.effectivePeriod ? [Date.parse(o.effectivePeriod.start), Date.parse(o.effectivePeriod.end)] : [Date.parse(o.effectiveDateTime)];
  const cifras = (lista) => lista.map((o) => [o.code.coding[0].code, o.valueInteger ?? o.valueQuantity ?? o.valueString ?? Date.parse(o.valueDateTime), cuando(o)]);
  assert.deepEqual(cifras(JSON.parse(recibidas[1].cuerpo).entry.map((e) => e.resource)), cifras(observaciones));
});

test("una dirección malformada no tumba nada", async () => {
  const estado = await new Promise((listo) => get({ host: "127.0.0.1", port: panel.address().port, path: "//[" }, (r) => { r.resume(); listo(r.statusCode); }));
  assert.equal(estado, 400);
});

test("un fallo del servidor de datos no enseña sus tripas", async () => {
  responder = () => [500, { error: "detalle interno" }];
  const r = await pide("/fhir/Patient", { headers: { cookie: await sesion() } });
  assert.equal(r.status, 502);
  assert.doesNotMatch(await r.text(), /detalle interno/);
});

test("no se sirven otros archivos y salir borra la sesión", async () => {
  const cookie = await sesion();
  for (const ruta of ["/nube/servidor.mjs", "/datos/pacientes.json", "/../README.md", "/%2e%2e/README.md", "/fhir/Patient/oscar", "/constructor"]) {
    assert.equal((await pide(ruta, { headers: { cookie } })).status, 404, ruta);
  }
  assert.match((await pide("/salir", { method: "POST", headers: { cookie } })).headers.get("set-cookie"), /Max-Age=0/);
});

test("cada resumen de muestra cabe y pasa el filtro de la puerta", async () => {
  responder = conPaciente;
  const porResumen = new Map();
  for (const { resource: o } of JSON.parse(readFileSync(new URL("../datos/pacientes.json", import.meta.url), "utf8")).entry) {
    assert.ok(o.meta.tag.some((t) => t.code === "HTEST"));
    if (o.resourceType !== "Observation") continue;
    const clave = `${o.subject.reference} ${o.effectivePeriod?.end ?? o.effectiveDateTime}`;
    porResumen.set(clave, [...(porResumen.get(clave) ?? []), o]);
  }
  const cookie = await sesion();
  for (const [clave, lista] of porResumen) {
    const entry = lista.map((resource) => ({ resource, request: { method: "POST", url: "Observation" } }));
    const r = await pide("/fhir/", { method: "POST", body: JSON.stringify({ resourceType: "Bundle", type: "transaction", entry }), headers: { cookie } });
    assert.equal(r.status, 200, `${clave}: ${lista.length}`);
  }
  assert.equal(porResumen.size, 19);
});
