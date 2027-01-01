// Sirve el panel en Azure App Service: pide la clave y hace de puerta al servidor FHIR.
//
// El navegador nunca habla con el servidor FHIR ni ve su credencial. Esta puerta solo deja
// leer y añadir datos con la etiqueta de prueba (HTEST).
import { createHmac, randomBytes, scrypt, timingSafeEqual } from "node:crypto";
import { readFile } from "node:fs/promises";
import { createServer } from "node:http";
import { fileURLToPath } from "node:url";
import { promisify } from "node:util";
import { PRUEBA } from "../fuente.js";
import { esValor, SISTEMA } from "../resumen.js";

const derivar = promisify(scrypt);
const RAIZ = new URL("../", import.meta.url);
const SESION = 12 * 60 * 60;
const TAMANO_MAXIMO = 1024 * 1024;
const OBSERVACIONES_MAXIMAS = 50;
const INTENTOS = 8;
const ESPERA = 10 * 60 * 1000;

const TIPOS = { html: "text/html", css: "text/css", js: "text/javascript", svg: "image/svg+xml", json: "application/json" };
const PUBLICOS = { "/entrar": "nube/entrada.html", "/estilo.css": "estilo.css", "/tema.js": "tema.js", "/icono.svg": "icono.svg" };
const PRIVADOS = {
  "/": "index.html", "/app.js": "app.js", "/fuente.js": "fuente.js", "/resumen.js": "resumen.js",
  "/datos/ejemplo-del-telefono.json": "datos/ejemplo-del-telefono.json",
};
const CABECERAS = {
  "Cache-Control": "no-store",
  "Strict-Transport-Security": "max-age=31536000",
  "X-Content-Type-Options": "nosniff",
  "X-Frame-Options": "DENY",
  "Referrer-Policy": "same-origin",
  "Content-Security-Policy": "default-src 'self'; img-src 'self' data:; base-uri 'none'; form-action 'self'; frame-ancestors 'none'",
};

class Rechazo extends Error {
  constructor(estado, mensaje) {
    super(mensaje);
    this.estado = estado;
  }
}

/** «sal:resumen», para no guardar la clave en ningún sitio. */
export async function resumirClave(clave, sal = randomBytes(16).toString("hex")) {
  return `${sal}:${(await derivar(clave.normalize("NFC"), sal, 32)).toString("hex")}`;
}

const iguales = (a, b) => a.length === b.length && timingSafeEqual(Buffer.from(a), Buffer.from(b));

/** Identidad del propio servicio en Azure: no hay contraseña del servidor FHIR que guardar. */
function identidadDeAzure(recurso) {
  let guardado = { token: null, caduca: 0 };
  return async () => {
    if (Date.now() / 1000 > guardado.caduca - 300) {
      const url = `${process.env.IDENTITY_ENDPOINT}?api-version=2019-08-01&resource=${encodeURIComponent(recurso)}`;
      const r = await fetch(url, { headers: { "X-IDENTITY-HEADER": process.env.IDENTITY_HEADER } });
      if (!r.ok) throw new Error(`identidad: ${r.status}`);
      const { access_token: token, expires_on: caduca } = await r.json();
      guardado = { token, caduca: Number(caduca) };
    }
    return guardado.token;
  };
}

const esDePrueba = (recurso) => recurso?.meta?.tag?.some((t) => t.code === "HTEST") === true;

/**
 * Solo observaciones nuevas, de prueba y de un mismo paciente. Nada de borrar ni cambiar.
 * Se rehacen campo a campo: lo que no está aquí no llega al servidor de datos.
 */
function revisarEnvio(texto) {
  const no = () => { throw new Rechazo(400, "Solo se aceptan resúmenes de prueba."); };
  let envio;
  try { envio = JSON.parse(texto); } catch { no(); }
  const entradas = envio?.resourceType === "Bundle" && envio.type === "transaction" && Array.isArray(envio.entry) ? envio.entry : [];
  if (entradas.length === 0 || entradas.length > OBSERVACIONES_MAXIMAS) no();
  const sujeto = entradas[0]?.resource?.subject?.reference;
  if (typeof sujeto !== "string" || !/^Patient\/[A-Za-z0-9.-]{1,64}$/.test(sujeto)) no();

  const entry = entradas.map((e) => {
    const o = e?.resource;
    if (e?.request?.method !== "POST" || e.request.url !== "Observation" || o?.resourceType !== "Observation" || !esDePrueba(o) || o.subject?.reference !== sujeto) no();
    const codigo = o.code?.coding?.[0];
    const nombre = codigo?.display;
    if (codigo?.system !== SISTEMA || !/^[a-z0-9-]{1,64}$/.test(codigo.code) || typeof nombre !== "string" || nombre.length > 200) no();

    const fecha = (texto) => {
      const instante = typeof texto === "string" ? Date.parse(texto) : NaN;
      if (Number.isNaN(instante)) no();
      return new Date(instante).toISOString();
    };
    // O un instante o un periodo (lo ocurrido desde el resumen anterior), nunca los dos.
    let cuando;
    if (o.effectivePeriod === undefined) cuando = { effectiveDateTime: fecha(o.effectiveDateTime) };
    else {
      if (o.effectiveDateTime !== undefined) no();
      const periodo = { start: fecha(o.effectivePeriod?.start), end: fecha(o.effectivePeriod?.end) };
      if (periodo.start > periodo.end) no();
      cuando = { effectivePeriod: periodo };
    }

    // El único texto libre es la meta elegida, que es una de las frases cortas de la app.
    let dato;
    if (codigo.code === "meta") {
      if (typeof o.valueString !== "string" || !/^[^\p{C}<>]{1,80}$/u.test(o.valueString)) no();
      dato = { valueString: o.valueString };
    } else if (codigo.code === "primer-registro") {
      dato = { valueDateTime: fecha(o.valueDateTime) };
    } else {
      const valor = o.valueInteger ?? o.valueQuantity?.value;
      if (o.valueString !== undefined || o.valueDateTime !== undefined || !esValor(valor) || (o.valueInteger !== undefined && !Number.isInteger(valor))) no();
      const { unit, system, code } = o.valueQuantity ?? {};
      if ([unit, system, code].some((t) => t !== undefined && (typeof t !== "string" || t.length > 100))) no();
      dato = o.valueInteger !== undefined ? { valueInteger: valor } : { valueQuantity: { value: valor, unit, system, code } };
    }
    return {
      resource: {
        resourceType: "Observation",
        meta: { tag: [PRUEBA] },
        status: "final",
        category: [{ coding: [{ system: "http://terminology.hl7.org/CodeSystem/observation-category", code: "survey", display: "Survey" }] }],
        code: { coding: [{ system: SISTEMA, code: codigo.code, display: nombre }], text: nombre },
        subject: { reference: sujeto },
        ...cuando,
        ...dato,
      },
      request: { method: "POST", url: "Observation" },
    };
  });
  return { paciente: sujeto.slice("Patient/".length), envio: { resourceType: "Bundle", type: "transaction", entry } };
}

async function leerCuerpo(peticion, maximo) {
  const partes = [];
  let total = 0;
  for await (const parte of peticion) {
    total += parte.length;
    if (total > maximo) throw new Rechazo(413, "Demasiado grande.");
    partes.push(parte);
  }
  return Buffer.concat(partes).toString("utf8");
}

export function crearServidor({ fhir, clave, secreto, credencial = identidadDeAzure(fhir), ahora = Date.now }) {
  if (!fhir || !clave || !secreto) throw new Error("Faltan FHIR_URL, CLAVE o SECRETO.");
  const origenFhir = fhir.replace(/\/$/, "");
  const fallos = new Map();

  const firmar = (caduca) => createHmac("sha256", secreto).update(String(caduca)).digest("hex");
  const galleta = (valor, segundos) => `__Host-sesion=${valor}; Path=/; Max-Age=${segundos}; Secure; HttpOnly; SameSite=Lax`;

  function conSesion(peticion) {
    const [, caduca, firma] = /(?:^|;\s*)__Host-sesion=(\d+)\.([0-9a-f]{64})(?:;|$)/.exec(peticion.headers.cookie ?? "") ?? [];
    return Boolean(caduca) && Number(caduca) > ahora() && iguales(firma, firmar(caduca));
  }

  // El último valor lo pone Azure; los anteriores los puede inventar quien llama.
  const quien = (peticion) => (peticion.headers["x-forwarded-for"] ?? "").split(",").at(-1).trim().replace(/:\d+$/, "") || peticion.socket.remoteAddress;

  async function entrar(peticion) {
    const ip = quien(peticion);
    for (const [k, v] of fallos) if (v.hasta <= ahora()) fallos.delete(k);
    const previo = fallos.get(ip) ?? { veces: 0, hasta: ahora() + ESPERA };
    if (previo.veces >= INTENTOS) return { estado: 303, destino: "/entrar#espera" };
    // Se cuenta antes de comprobar: si no, muchos intentos a la vez se colarían.
    fallos.set(ip, { ...previo, veces: previo.veces + 1 });
    const dada = new URLSearchParams(await leerCuerpo(peticion, 4096)).get("clave") ?? "";
    if (!iguales(await resumirClave(dada.trim(), clave.split(":")[0]), clave)) return { estado: 303, destino: "/entrar#no" };
    fallos.delete(ip);
    const caduca = ahora() + SESION * 1000;
    return { estado: 303, destino: "/", galleta: galleta(`${caduca}.${firmar(caduca)}`, SESION) };
  }

  async function pedirFhir(ruta, opciones = {}) {
    const respuesta = await fetch(origenFhir + ruta, {
      ...opciones,
      redirect: "error",
      signal: AbortSignal.timeout(30_000),
      headers: { Accept: "application/fhir+json", ...opciones.headers, Authorization: `Bearer ${await credencial()}` },
    });
    const texto = await respuesta.text();
    if (!respuesta.ok) {
      console.error("FHIR", respuesta.status, texto.slice(0, 500));
      throw new Rechazo(502, "El servidor de datos no ha respondido bien.");
    }
    return texto;
  }

  async function buscar(tipo, consulta) {
    const q = new URLSearchParams({ _tag: "HTEST", _count: "100" });
    if (consulta.has("ct")) q.set("ct", consulta.get("ct"));
    const pagina = JSON.parse(await pedirFhir(`/${tipo}?${q}`));
    const siguiente = pagina.link?.find((l) => l.relation === "next")?.url;
    const ct = siguiente && new URL(siguiente).searchParams.get("ct");
    if (siguiente && !ct) throw new Rechazo(502, "Página siguiente desconocida.");
    pagina.link = ct ? [{ relation: "next", url: `/fhir/${tipo}?${new URLSearchParams({ ct })}` }] : [];
    pagina.entry = (pagina.entry ?? []).filter((e) => esDePrueba(e.resource));
    return JSON.stringify(pagina);
  }

  async function atender(peticion) {
    if (!URL.canParse(peticion.url, "http://panel")) throw new Rechazo(400, "Dirección no válida.");
    const url = new URL(peticion.url, "http://panel");
    const ruta = url.pathname;
    const leer = peticion.method === "GET" || peticion.method === "HEAD";
    const archivo = (nombre) => readFile(new URL(nombre, RAIZ)).then((cuerpo) => ({ estado: 200, tipo: TIPOS[nombre.split(".").at(-1)], cuerpo }));

    if (!leer && peticion.headers.origin && peticion.headers.origin.replace(/^https?:\/\//, "") !== peticion.headers.host) throw new Rechazo(403, "Otro origen.");
    if (ruta === "/entrar" && peticion.method === "POST") return entrar(peticion);
    if (leer && Object.hasOwn(PUBLICOS, ruta)) return archivo(PUBLICOS[ruta]);
    if (!conSesion(peticion)) {
      if (leer && ruta === "/") return { estado: 303, destino: "/entrar" };
      throw new Rechazo(401, "Hace falta entrar.");
    }
    if (ruta === "/salir" && peticion.method === "POST") return { estado: 303, destino: "/entrar", galleta: galleta("", 0) };
    if (leer && Object.hasOwn(PRIVADOS, ruta)) return archivo(PRIVADOS[ruta]);
    if (leer && ruta === "/config.json") return { estado: 200, tipo: TIPOS.json, cuerpo: '{"fhir":"/fhir","salir":"/salir"}' };
    if (leer && (ruta === "/fhir/Patient" || ruta === "/fhir/Observation")) {
      return { estado: 200, tipo: "application/fhir+json", cuerpo: await buscar(ruta.slice(6), url.searchParams) };
    }
    if (ruta === "/fhir/" && peticion.method === "POST") {
      const { paciente, envio } = revisarEnvio(await leerCuerpo(peticion, TAMANO_MAXIMO));
      const encontrado = JSON.parse(await pedirFhir(`/Patient?${new URLSearchParams({ _id: paciente, _tag: "HTEST" })}`));
      if (!encontrado.entry?.length) throw new Rechazo(400, "Ese paciente no existe.");
      await pedirFhir("/", { method: "POST", body: JSON.stringify(envio), headers: { "Content-Type": "application/fhir+json" } });
      return { estado: 200, tipo: TIPOS.json, cuerpo: JSON.stringify({ guardadas: envio.entry.length }) };
    }
    throw new Rechazo(404, "No existe.");
  }

  return createServer(async (peticion, respuesta) => {
    let r;
    try {
      r = await atender(peticion);
    } catch (error) {
      if (!(error instanceof Rechazo)) console.error(error);
      r = { estado: error.estado ?? 500, tipo: TIPOS.json, cuerpo: JSON.stringify({ error: error instanceof Rechazo ? error.message : "Fallo del panel." }) };
    }
    respuesta.writeHead(r.estado, {
      ...CABECERAS,
      ...(r.tipo && { "Content-Type": `${r.tipo}; charset=utf-8` }),
      ...(r.destino && { Location: r.destino }),
      ...(r.galleta && { "Set-Cookie": r.galleta }),
    });
    respuesta.end(peticion.method === "HEAD" ? undefined : r.cuerpo);
  });
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const { FHIR_URL: fhir, CLAVE: clave, SECRETO: secreto, PORT: puerto = 8080 } = process.env;
  crearServidor({ fhir, clave, secreto }).listen(puerto, () => console.log(`Panel en el puerto ${puerto}`));
}
