# Panel de consulta

La otra mitad de BRÚJULA: lo que vería la enfermera. La persona comparte su resumen en FHIR desde el teléfono, la enfermera lo añade a su ficha y el panel enseña qué ha pasado desde la consulta anterior.

Es una demostración con **pacientes inventados**. No es un producto sanitario y no debe recibir datos de nadie real.

## Verlo

```bash
python panel/herramientas/servidor_local.py
```

Abre <http://127.0.0.1:8765>. Para probar «Añadir resumen», usa `panel/datos/ejemplo-del-telefono.json` con Óscar. No hay nada que instalar: es HTML, CSS y JavaScript sin dependencias.

## Qué hace, y qué no

- **El servidor de datos no está a la vista.** El navegador habla con `nube/servidor.mjs`, que pide la clave y solo deja leer y añadir datos con la etiqueta de prueba. Rehace cada observación campo a campo, y no puede borrar ni cambiar nada.
- **La app sigue sin Internet.** El archivo sale del teléfono solo si la persona lo comparte. El panel no se conecta con ella.
- **No llegan** notas, lugares ni deseo sexual, porque el resumen no los lleva.
- **Sin alarmas ni puntuación de riesgo.** Describe; no ordena a las personas ni decide nada.
- **Solo habla de cambio cuando lo hay.** Por debajo de medio punto, o del margen de error del cálculo, dice «como antes».

## Cómo separa cada periodo

Desde la 1.7.0 la app cuenta ella misma lo ocurrido desde el último resumen compartido y lo manda con su periodo (`effectivePeriod`). El panel usa esas cifras cuando empiezan en el resumen que tiene justo antes.

El resto de cifras van acumuladas desde el primer día, y compararlas tal cual esconde lo reciente. Con un archivo de una versión anterior, o si falta un resumen por medio, el panel resta:

```text
media del periodo = (media₂ × registros₂ − media₁ × registros₁) ÷ (registros₂ − registros₁)
```

Como la app redondea sus medias a una décima, el resultado de restar arrastra un error que crece con los registros acumulados. Cuando pasa de medio punto, el dibujo lo marca con un punto hueco y la cifra lleva un «≈».

Las pruebas comparan el cálculo con lo que ocurrió de verdad en cada periodo de los pacientes simulados:

```bash
node --test panel/pruebas/resumen.test.mjs panel/pruebas/servidor.test.mjs
```

## En Azure

```text
navegador ── clave ──> App Service (nube/servidor.mjs) ── identidad de Azure ──> servidor FHIR R4
```

| Recurso | Dónde | Plan |
| --- | --- | --- |
| Azure Health Data Services, espacio `brujulavidal`, servicio FHIR `panel` | Germany West Central | Pago por uso, con tramo gratuito |
| App Service `brujula-panel-vidal`, Node 22 | Belgium Central | Gratuito (se duerme sin visitas y tarda en despertar) |

Los dos están en el grupo `rg-brujula-panel`; al borrarlo desaparece todo. No hay ninguna contraseña del servidor FHIR: la web entra con su identidad administrada y el rol «FHIR Data Contributor».

El arranque es `node nube/servidor.mjs`, con tres ajustes: `FHIR_URL`, `SECRETO` (firma las sesiones; al cambiarlo, se cierran todas) y `CLAVE`, que no es la clave sino su resumen:

```bash
node --input-type=module -e "import { resumirClave } from './panel/nube/servidor.mjs'; console.log(await resumirClave(process.argv[1]))" 'la clave'
```

La sesión dura doce horas. Tras ocho claves equivocadas seguidas, esa dirección espera diez minutos.

## Archivos

| Archivo | Qué es |
| --- | --- |
| `resumen.js` | Lee el FHIR y calcula los periodos. Sin pantalla ni red |
| `fuente.js` | De dónde salen los datos: un servidor FHIR o el archivo de muestra |
| `app.js`, `estilo.css` | La pantalla |
| `tema.js` | Fondo claro u oscuro, recordado en el navegador |
| `datos/` | Los pacientes inventados y un archivo como el que sale del teléfono |
| `nube/` | La puerta con clave que se ejecuta en Azure, y su pantalla de entrada |
| `herramientas/generar_pacientes.py` | Crea esos datos. Con la misma semilla, siempre los mismos |
| `herramientas/servidor_local.py` | Sirve el panel e imita un servidor FHIR para desarrollar |
| `herramientas/cargar.py` | Sube los pacientes inventados a un servidor FHIR |

## Lo que no está hecho

- **Una cuenta por persona.** La clave es una sola para toda la consulta, así que no queda constancia de quién miró o añadió qué. Con pacientes reales haría falta.
- El FHIR usa los códigos propios de la app; no hay LOINC ni SNOMED CT validados para estas escalas.
