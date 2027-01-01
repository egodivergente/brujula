// node --test panel/pruebas
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { test } from "node:test";
import { calcularPeriodos, comparar, leerArchivo, leerResumenes, motivoParaNoAnadir, SISTEMA } from "../resumen.js";

const lee = (ruta) => readFileSync(new URL(ruta, import.meta.url), "utf8");
const pacientes = JSON.parse(lee("../datos/pacientes.json"));
const verdad = JSON.parse(lee("./verdad.json"));
const delPaciente = (id) =>
  pacientes.entry.map((e) => e.resource).filter((r) => r.subject?.reference === `Patient/${id}`);

const resumen = (dia, valores) => ({ fecha: new Date(Date.UTC(2026, 0, dia)), valores });
const base = (registros, impulso) => ({
  "registros-totales": registros, "impulso-medio": impulso, "margen-medio": 5, "animo-medio": 5,
});

/** Como exportaba la app antes de la 1.7.0: solo acumulados. */
const sinPeriodo = (observaciones) => observaciones.filter((o) => !o.effectivePeriod);

for (const [como, filtro] of [["con las cifras que cuenta la app", (o) => o], ["restando, con archivos antiguos", sinPeriodo]]) test(`cada periodo recupera lo que pasó de verdad, ${como}`, () => {
  let comprobados = 0;
  for (const [id, reales] of Object.entries(verdad)) {
    if (id === "telefono") continue;
    const periodos = calcularPeriodos(leerResumenes(filtro(delPaciente(id))));
    assert.equal(periodos.length, reales.length);
    reales.forEach((real, i) => {
      const p = periodos[i];
      assert.equal(p.registros, real["registros-totales"]);
      assert.equal(p.pausas, real["pausas-de-calma"]);
      assert.equal(p.intensos.total, real.reevaluaciones ?? 0);
      assert.equal(p.intensos.bajo, real["reevaluaciones-con-menos-impulso"] ?? 0);
      assert.equal(p.avisos.total, real["avisos-recibidos"] ?? 0);
      assert.equal(p.avisos.utiles, real["avisos-utiles"] ?? 0);
      for (const [clave, codigo] of [["impulso", "impulso-medio"], ["margen", "margen-medio"], ["animo", "animo-medio"]]) {
        const { valor, error } = p.medias[clave];
        // Media décima más: el valor real también está redondeado.
        assert.ok(Math.abs(valor - real[codigo]) <= error + 0.0501, `${id} ${i} ${clave}: ${valor} frente a ${real[codigo]}`);
        comprobados++;
      }
      if (real.reevaluaciones) {
        const { valor, error } = p.intensos.cambio;
        assert.ok(Math.abs(valor - real["cambio-impulso-tras-momento-intenso"]) <= error + 0.0501);
      }
    });
  }
  assert.ok(comprobados > 40);
});

test("restar descubre un cambio que la media acumulada esconde", () => {
  const periodos = calcularPeriodos([resumen(1, base(40, 6)), resumen(15, base(50, 5.6))]);
  assert.ok(Math.abs(periodos[1].medias.impulso.valor - 4) < 1e-9);
  assert.equal(comparar(periodos, 1)[0].sentido, "baja");
});

test("un cambio menor que el error no se cuenta como cambio", () => {
  const periodos = calcularPeriodos([resumen(1, base(100, 5)), resumen(8, base(104, 5))]);
  assert.ok(periodos[1].medias.impulso.error > 2);
  assert.equal(comparar(periodos, 1)[0].sentido, "igual");
});

test("sin registros nuevos no hay media, ni comparación inventada", () => {
  const periodos = calcularPeriodos([resumen(1, base(10, 5)), resumen(8, base(10, 5))]);
  assert.equal(periodos[1].medias.impulso, null);
  assert.equal(comparar(periodos, 1), null);
});

test("tras un periodo vacío se compara con el último que tuvo registros", () => {
  const periodos = calcularPeriodos([resumen(1, base(10, 5)), resumen(8, base(10, 5)), resumen(15, base(20, 6))]);
  const [impulso] = comparar(periodos, 2);
  assert.equal(impulso.sentido, "sube");
  assert.equal(impulso.antes, 5);
  assert.ok(Math.abs(impulso.ahora - 7) < 1e-9);
});

test("no se compara con lo que había antes de borrar los datos", () => {
  const periodos = calcularPeriodos([resumen(1, base(40, 6)), resumen(8, base(0, 0)), resumen(15, base(10, 3))]);
  assert.equal(comparar(periodos, 2), null);
});

test("si la persona borró sus datos, el periodo empieza de cero", () => {
  const periodos = calcularPeriodos([resumen(1, base(40, 6)), resumen(15, base(8, 3))]);
  assert.equal(periodos[1].reinicio, true);
  assert.equal(periodos[1].registros, 8);
  assert.equal(periodos[1].medias.impulso.valor, 3);
  assert.equal(comparar(periodos, 1), null);
});

test("los primeros momentos intensos no se restan de una media que no existía", () => {
  const con = { ...base(20, 6), reevaluaciones: 2, "reevaluaciones-con-menos-impulso": 1, "cambio-impulso-tras-momento-intenso": -1.5 };
  const periodos = calcularPeriodos([resumen(1, base(10, 5)), resumen(8, con)]);
  assert.equal(periodos[1].intensos.cambio.valor, -1.5);
});

test("el archivo del teléfono se lee sin paciente y un duplicado se rechaza", () => {
  const { resumen: r, observaciones } = leerArchivo(lee("../datos/ejemplo-del-telefono.json"));
  assert.ok(r.valores["registros-totales"] > 0);
  assert.ok(observaciones.every((o) => o.subject === undefined));
  assert.equal(motivoParaNoAnadir(r, []), null);
  assert.match(motivoParaNoAnadir(r, [r]), /ya está/);
});

test("añadir el archivo del teléfono da el periodo real, sin restar", () => {
  const { observaciones } = leerArchivo(lee("../datos/ejemplo-del-telefono.json"));
  const anteriores = leerResumenes(delPaciente("brj-demo-4"));
  const periodos = calcularPeriodos(leerResumenes([...delPaciente("brj-demo-4"), ...observaciones]));
  const [real] = verdad.telefono;
  assert.equal(periodos.length, 2);
  assert.equal(+periodos[1].desde, +anteriores[0].fecha);
  assert.equal(periodos[1].registros, real["registros-totales"]);
  assert.equal(periodos[1].intensos.total, real.reevaluaciones ?? 0);
  assert.ok(Math.abs(periodos[1].medias.impulso.valor - real["impulso-medio"]) < 1e-9);
  assert.equal(periodos[1].diasPeriodo, real["dias-con-registro-desde-inicio"]);
  assert.equal(periodos[1].meta, "Tomarme una pausa");
  assert.equal(periodos[1].semana, 4);
});

test("sin resumen anterior en la ficha, el archivo dice desde cuándo cuenta", () => {
  const { resumen: r, observaciones } = leerArchivo(lee("../datos/ejemplo-del-telefono.json"));
  const [periodo] = calcularPeriodos(leerResumenes(observaciones));
  assert.equal(+periodo.desde, +r.periodo.desde);
  assert.equal(periodo.registros, verdad.telefono[0]["registros-totales"]);
});

test("si falta un resumen por medio, se resta en vez de creer las cifras de la app", () => {
  const todos = leerResumenes(delPaciente("brj-demo-1"));
  const periodos = calcularPeriodos(todos.filter((_, i) => i !== 1));
  const reales = verdad["brj-demo-1"];
  assert.equal(periodos[1].registros, reales[1]["registros-totales"] + reales[2]["registros-totales"]);
  assert.equal(+periodos[1].desde, +todos[0].fecha);
  assert.equal(periodos[1].diasPeriodo, null);
});

test("un archivo de la 1.6.0, sin cifras del periodo ni meta, se sigue leyendo", () => {
  const bundle = JSON.parse(lee("../datos/ejemplo-del-telefono.json"));
  bundle.entry = bundle.entry.filter((e) => !e.resource.effectivePeriod && !["meta", "semana-programa"].includes(e.resource.code.coding[0].code));
  const { resumen: r } = leerArchivo(JSON.stringify(bundle));
  assert.equal(r.periodo, undefined);
  assert.equal(r.meta, undefined);
  assert.ok(r.valores["registros-totales"] > 0);
});

test("un periodo mal formado se ignora", () => {
  const bundle = JSON.parse(lee("../datos/ejemplo-del-telefono.json"));
  for (const { resource } of bundle.entry) if (resource.effectivePeriod) resource.effectivePeriod.start = "2027-01-01T00:00:00Z";
  assert.equal(leerArchivo(JSON.stringify(bundle)).resumen.periodo, undefined);
});

const completo = (registros, impulso, primero) => ({ ...base(registros, impulso), "pausas-de-calma": 0, primero });

test("borrar los datos y acumular más que antes no da medias falsas, con o sin fecha del primer registro", () => {
  for (const primero of [undefined, new Date(Date.UTC(2026, 0, 3))]) {
    const nuevo = { ...resumen(15, base(14, 3)), primero };
    const periodos = calcularPeriodos([resumen(1, base(10, 8)), nuevo]);
    assert.equal(periodos[1].reinicio, true);
    assert.equal(periodos[1].registros, 14);
    assert.equal(periodos[1].medias.impulso.valor, 3);
  }
  // Con la fecha se detecta aunque las cifras restadas parezcan posibles.
  const periodos = calcularPeriodos([
    { ...resumen(1, base(10, 5)), primero: new Date(Date.UTC(2025, 11, 20)) },
    { ...resumen(15, base(14, 5)), primero: new Date(Date.UTC(2026, 0, 3)) },
  ]);
  assert.equal(periodos[1].reinicio, true);
});

test("el redondeo de la app no se confunde con un borrado", () => {
  const periodos = calcularPeriodos([resumen(1, base(100, 10)), resumen(8, base(101, 10))]);
  assert.equal(periodos[1].reinicio, false);
});

test("dos archivos del mismo día son la misma consulta: vale el último y sus cifras", () => {
  const { observaciones } = leerArchivo(lee("../datos/ejemplo-del-telefono.json"));
  const antes = observaciones.map((o) => o.effectivePeriod
    ? { ...o, effectivePeriod: { ...o.effectivePeriod, end: "2026-12-30T08:00:00Z" } }
    : { ...o, effectiveDateTime: "2026-12-30T08:00:00Z" });
  const resumenes = leerResumenes([...delPaciente("brj-demo-4"), ...antes, ...observaciones]);
  assert.equal(resumenes.length, 2);
  const periodos = calcularPeriodos(resumenes);
  assert.equal(periodos[1].registros, verdad.telefono[0]["registros-totales"]);
  assert.match(motivoParaNoAnadir(leerResumenes(antes)[0], resumenes), /posterior/);
});

test("un periodo sin medias no rompe la comparación: se resta", () => {
  const { observaciones } = leerArchivo(lee("../datos/ejemplo-del-telefono.json"));
  const sinMedias = observaciones.filter((o) => !(o.effectivePeriod && o.code.coding[0].code.endsWith("-medio")));
  const periodos = calcularPeriodos(leerResumenes([...delPaciente("brj-demo-4"), ...sinMedias]));
  assert.ok(periodos[1].medias.impulso);
  assert.equal(comparar(periodos, 1).length, 3);
});

test("lo que no es un resumen se rechaza con un mensaje, no con un fallo", () => {
  const suelta = { resourceType: "Observation", effectiveDateTime: "2026-01-01T00:00:00Z", valueInteger: 3, code: { coding: [{ system: SISTEMA, code: "registros-totales" }] } };
  const rara = { resourceType: "Observation", effectiveDateTime: "2026-01-01T00:00:00Z", valueInteger: 3, code: { coding: {} } };
  const casos = [JSON.stringify({ resourceType: "Bundle", entry: [{ resource: rara }] }), "hola", "null", "[]", "{}", '{"resourceType":"Bundle"}', '{"resourceType":"Bundle","entry":[null]}',
    JSON.stringify({ resourceType: "Bundle", entry: [{ resource: suelta }] })];
  for (const caso of casos) assert.throws(() => leerArchivo(caso), /no es un resumen/);
});

test("todos los datos de muestra llevan la etiqueta de prueba", () => {
  for (const { resource } of pacientes.entry) assert.equal(resource.meta.tag[0].code, "HTEST");
});
