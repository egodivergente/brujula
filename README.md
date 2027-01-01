# BRÚJULA

[![Android](https://github.com/egodivergente/brujula/actions/workflows/android.yml/badge.svg)](https://github.com/egodivergente/brujula/actions/workflows/android.yml)
![Android 9+](https://img.shields.io/badge/Android-9%2B-1B7463)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-1B7463)
![Licencia MIT](https://img.shields.io/badge/licencia-MIT-1B7463)

**Un acompañante de bolsillo para personas que quieren evitar consumir en contextos de *chemsex*.** Pregunta poco, ofrece un apoyo breve en el momento en que la persona dice que lo necesita, comprueba a los veinte minutos si sirvió y, si no sirvió, pone por delante a su enfermera. Enseña siempre por qué ha hecho lo que ha hecho y no envía nada a ningún sitio.

Es una **pieza de demostración**: un concepto de producto de salud digital llevado hasta una app que funciona, para poder enseñarlo y discutirlo. No está pensada para usarse en la vida real, no ha tenido personas usuarias y no se ha evaluado.

> **No es un producto sanitario** ni sustituye la valoración de un profesional. Ante una urgencia, llama al **112**. Si tienes ideas de hacerte daño, al **024**.

<table>
  <tr>
    <td align="center"><img src="docs/capturas/escenario-01-welcome.webp" width="200" alt="Bienvenida"><br><sub>Bienvenida</sub></td>
    <td align="center"><img src="docs/capturas/escenario-03-tour-2.webp" width="200" alt="Recorrido, escena 2: la decisión del motor y su regla"><br><sub>Recorrido: la decisión y su regla</sub></td>
    <td align="center"><img src="docs/capturas/escenario-07-tour-6.webp" width="200" alt="Recorrido, escena 6: si el impulso no afloja, primero una persona"><br><sub>Recorrido: si no afloja</sub></td>
    <td align="center"><img src="docs/capturas/escenario-09-tour-8.webp" width="200" alt="Recorrido, escena 8: lo que llega a la consulta"><br><sub>Recorrido: lo que llega a la consulta</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/capturas/claro-01-home.webp" width="200" alt="Inicio"><br><sub>Inicio</sub></td>
    <td align="center"><img src="docs/capturas/claro-02-checkin.webp" width="200" alt="Sentir"><br><sub>Sentir</sub></td>
    <td align="center"><img src="docs/capturas/claro-08-why.webp" width="200" alt="Por qué: el diario de decisiones"><br><sub>Por qué</sub></td>
    <td align="center"><img src="docs/capturas/claro-09-summary.webp" width="200" alt="Para enfermería: el resumen"><br><sub>Para enfermería</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/capturas/claro-03-zones.webp" width="200" alt="Mis espacios"><br><sub>Mis espacios</sub></td>
    <td align="center"><img src="docs/capturas/claro-12-milestone-6.webp" width="200" alt="Hito de la semana 6: los días de consumo se marcan en un calendario"><br><sub>Hito de la semana 6</sub></td>
    <td align="center"><img src="docs/capturas/claro-11-design.webp" width="200" alt="Diseño y evidencia: qué parte de la propuesta está hecha"><br><sub>Diseño y evidencia</sub></td>
    <td align="center"><img src="docs/capturas/oscuro-05-support.webp" width="200" alt="Calma y apoyo en tema oscuro"><br><sub>Calma y apoyo, tema oscuro</sub></td>
  </tr>
</table>

<sub>Capturas de la versión 1.7.0 en un emulador Pixel 7. Datos de demostración inventados.</sub>

## La otra mitad: un servidor FHIR en Azure

<img src="docs/capturas/panel-consulta.webp" alt="Panel de consulta: evolución de impulso, margen y ánimo de un paciente inventado">

La persona comparte su resumen en FHIR R4 y la enfermera lo añade a su ficha. El [panel](panel/README.md) enseña qué ha pasado desde la consulta anterior. Está desplegado en Azure, con pacientes inventados y detrás de una clave.

```mermaid
flowchart LR
  A["App Android<br>sin Internet"] -. "archivo .json<br>FHIR R4" .-> B["Navegador<br>de la consulta"]
  B -- "clave" --> C["Azure App Service<br>Node 22"]
  C -- "identidad administrada" --> D["Azure Health Data Services<br>servidor FHIR R4"]
```

- **Sin contraseñas guardadas.** La web entra en el servidor FHIR con la identidad administrada de Azure. El navegador nunca ve esa credencial.
- **Una puerta estrecha.** Solo deja leer y añadir datos de prueba, rehace cada observación campo a campo y no puede borrar ni cambiar nada.
- **Sin dependencias.** El panel es HTML, CSS y JavaScript, y el servidor usa solo lo que trae Node.

La app no se conecta con el panel: el archivo sale del teléfono solo si la persona lo comparte.

## Verla en un minuto

La app está hecha para entenderse sin leer nada de esto.

- **Recorrido de un minuto.** Al abrirla por primera vez, una bienvenida ofrece ver un momento intenso contado de principio a fin en ocho escenas: el registro, la decisión del motor, la pausa, el aviso, la reevaluación, qué pasa si no afloja, lo aprendido con las semanas y lo que llega a la consulta. No es un vídeo: cada decisión que enseña sale de pasar ese registro por el motor real. Se vuelve a ver desde Ajustes y desde «Acerca de».
- **Tres semanas ya vividas.** La primera apertura carga tres semanas de datos inventados. Los registros, y lo que la persona respondió a cada sugerencia, están escritos a mano; las decisiones las ha generado el propio motor a partir de esos registros. La app avisa de que son de demostración y se borran desde Ajustes.
- **Por qué.** Una pantalla que cuenta en lenguaje llano cada decisión: qué vio el motor, qué regla aplicó y qué hizo, también cuando decidió callar.
- **Para enfermería.** La página que la persona llevaría a la consulta, tal como la vería su enfermera.
- **Diseño y evidencia.** La propuesta entera sin salir de la app: qué está hecho y qué no, el DAFO-CAME, los estudios, los sesgos y el encaje legal. Se abre desde «Acerca de».

## Qué la hace distinta

1. **Explicable por construcción.** Reglas deterministas escritas por personas, versionadas y a la vista. Sin modelo entrenado ni puntuación de riesgo.
2. **Privada por arquitectura.** Sin permiso de Internet, sin cuenta, sin servidor y sin analítica. Lo único que sale del teléfono es el resumen, y solo si la persona lo comparte.
3. **El deseo no es un síntoma.** El deseo sexual se anota aparte y no cambia ninguna decisión. Una prueba recorre las 58.564 combinaciones posibles de un registro para comprobarlo.
4. **Límites contra la fatiga.** Como mucho dos avisos al día, un tope que se puede bajar y no subir; ninguno entre las 23:00 y las 08:00 mientras la persona no cambie ese horario; texto neutro en la pantalla de bloqueo y cuatro horas de silencio al decir «Ahora no».
5. **Una persona antes que una pantalla.** Si tras la pausa el impulso sigue alto, la app no repite lo mismo: pone delante a la enfermera, con el 112 y el 024 a un toque.

El caso de producto completo (problema, a quién va dirigida, evidencia disponible, encaje regulatorio en la Unión Europea y en España, vías de evaluación y lo que falta) está en **[docs/PRODUCTO.md](docs/PRODUCTO.md)**, con sus fuentes.

## Qué hace

- **Sentir.** Un registro de pocos segundos: ánimo, impulso de consumir, margen percibido y deseo sexual, más si está conduciendo o disponible.
- **La brújula.** La aguja de Inicio se inclina hacia el margen o hacia el impulso según el último registro. Enseña una dirección, no una cifra.
- **Mis espacios.** Lugares propios marcados como refugio, atención o sensibles, con GPS opcional procesado solo en el teléfono. Entrar en uno invita a un registro neutro y nunca da por hecho un consumo.
- **Mi día.** Franjas sensibles de la jornada, cada una con su hora y con una alternativa preparada de antemano. A esa hora llega un aviso discreto aunque la app esté cerrada, dentro de los límites de más abajo.
- **Calma.** Respiración guiada, ejercicios breves (dejar pasar la ola, volver al cuerpo, retirarse a tiempo), una guía para no consumir, el contacto de enfermería y las líneas 112 y 024. La consulta secundaria de reducción de riesgos está en preparación y no se muestra antes de la revisión clínica.
- **Mi camino.** Doce semanas sin rachas ni castigos, tres hitos con un calendario de los últimos 30 días y «Lo que me ayuda»: qué pasó con el impulso después de cada recurso, dicho con palabras.
- **Por qué.** El registro de decisiones del motor, contado para la persona, que puede decir si cada aviso le vino bien, llegó en mal momento o sobraba.
- **Para enfermería.** Una página de resumen con los días de registro, la utilidad de los avisos y lo ocurrido desde el resumen anterior, sin coordenadas, nombres de lugares ni notas personales. Se comparte como texto o como un archivo `.json` con un `Bundle` FHIR R4 de observaciones.

## Cómo decide

Las reglas se evalúan en este orden y gana la primera que se cumple (`core/jitai/JitaiEngine.kt`):

| Situación tras un registro | Qué hace BRÚJULA |
| --- | --- |
| Impulso ≥ 7 o margen ≤ 3, **conduciendo o no disponible** | Lo guarda en silencio y no insiste |
| Impulso ≥ 7 o margen ≤ 3 **en la reevaluación** de los 20 minutos | No repite lo mismo: pone por delante hablar con enfermería, con el 112 y el 024 a la vista, y no programa otra reevaluación |
| Impulso ≥ 7 o margen ≤ 3, disponible | Ofrece una pausa guiada o hablar con enfermería, y programa volver a preguntar a los 20 minutos (una sola vez) |
| Impulso ≥ 4 o ánimo ≤ 4 | Recuerda la alternativa que la persona dejó preparada |
| Lo demás | Nada; solo lo registra |

El deseo sexual no aparece en la tabla porque no decide nada. Con un deseo de 7 o más y todo lo demás en calma, la app tampoco hace nada; solo cambia la frase que acompaña al registro («El deseo es natural y no activa alertas»).

Límites que no dependen del estado:

- Como máximo **2 avisos automáticos al día**. En Ajustes se puede bajar a uno, no subir.
- **Horas de silencio**, de 23:00 a 08:00 por defecto. La persona puede moverlas en Ajustes, y quitarlas si pone la misma hora de inicio y de fin.
- **Pausa de 4 horas** al posponer una sugerencia.
- Notificaciones neutras: nunca muestran sustancias, sexualidad ni lugares en la pantalla de bloqueo, y hay un modo discreto que cambia también los nombres de la interfaz.
- Los umbrales se ajustan en Ajustes dentro de un rango acotado (impulso 5–9, margen 1–5) y cada cambio queda en un historial versionado.

**Justo a tiempo, también con la app cerrada.** La reevaluación a los 20 minutos y el inicio de cada franja sensible se programan con alarmas locales (`core/jitai/schedule`). Al sonar, el motor vuelve a mirar el estado de ese momento: si la persona ya respondió no pasa nada, y si no se puede avisar (silencio, pausa o tope diario) la invitación espera dentro de la app. Si una franja coincide con la reevaluación, la reevaluación va primero y el recordatorio de la franja se aplaza unos minutos, una sola vez.

**Saber si sirvió.** Cada reevaluación queda enlazada con el registro que la originó. Con esos pares, «Mi camino» cuenta qué pasó con el impulso después de cada recurso. Es una descripción, no una prueba de eficacia: con menos de cinco pares la app lo presenta como pista, y no cambia ninguna regla por su cuenta.

El diseño completo, con sus límites, está en [docs/MODELO-JITAI.md](docs/MODELO-JITAI.md).

## Privacidad

- Datos solo en el dispositivo, con Room (SQLite) y DataStore.
- Sin permiso de Internet: la app no puede enviar nada.
- Copias de seguridad en la nube y transferencia entre dispositivos desactivadas.
- Ubicación opcional, en primer plano y revocable; las coordenadas no salen del teléfono ni entran en el resumen.
- Protección de pantalla activada por defecto: sin capturas ni vista previa en la lista de apps recientes.
- Bloqueo opcional con la huella, la cara o el PIN del teléfono. El 112 y el 024 siguen a mano.
- Avisos opcionales, pedidos con una explicación y solo cuando hacen falta.
- Borrado completo desde Ajustes.

## Lo que no está hecho

- Ningún estudio ni prueba con personas usuarias. El contenido de la guía de cuidado no ha pasado una revisión clínica externa.
- La base de datos no lleva más cifrado que el del propio teléfono.
- El FHIR es demostrativo: usa un sistema de códigos de ejemplo y no lleva paciente.
- De la propuesta original faltan el asistente con IA, la enfermera conectada y el piloto. [Punto por punto](docs/PRODUCTO.md#de-la-propuesta-a-la-app).
- Solo Android y solo en español.

El resto, en las [limitaciones conocidas](docs/MODELO-JITAI.md#limitaciones-conocidas).

## Arquitectura

Kotlin, Jetpack Compose y Material 3, con una sola actividad y un `ViewModel`.

```text
app/src/main/java/es/brujula/jitai/
├── BrujulaApp.kt, MainActivity.kt
├── core/
│   ├── data/          BrujulaRepository, contenidos de cuidado, resumen pactado y FHIR
│   ├── database/      Room: entidades, DAO y datos de demostración
│   ├── datastore/     Preferencias, umbrales e historial de reglas
│   ├── demo/          Guion del recorrido de un minuto
│   ├── designsystem/  Colores, tipografía, háptica y componentes
│   ├── jitai/         JitaiEngine (reglas), resultado proximal, relato de decisiones y avisos
│   │   └── schedule/  Cuándo despertarse: planificador puro y alarmas
│   ├── location/      Zonas por GPS, en el dispositivo
│   ├── model/         Modelos de dominio
│   └── privacy/       Bloqueo opcional con el desbloqueo del teléfono
└── ui/
    ├── BrujulaViewModel.kt   El único, para todas las pantallas
    ├── components/    Brújula animada (Canvas), líneas de crisis, permiso de avisos
    │                  y filas de enlace
    ├── navigation/    BrujulaAppShell: barra superior, navegación inferior y cuándo
    │                  se ven la bienvenida y el recorrido
    └── screens/       Inicio, Sentir, Mis espacios, Mi día, Calma, Mi camino, Ajustes,
                       Por qué, Para enfermería, Diseño y evidencia, hitos, Acerca de,
                       bienvenida y recorrido
```

## Compilar y probar

Requisitos: JDK 17 y Android SDK 35. La app funciona desde Android 9.

```bash
./gradlew assembleDebug        # APK en app/build/outputs/apk/debug/
./gradlew test                 # pruebas unitarias
./gradlew build                # compilación, pruebas y lint
```

Para abrir directamente el recorrido, o cualquier pantalla, desde un ordenador:

```bash
adb shell am start -n es.brujula.jitai/.MainActivity --es open_destination tour
```

`tools/capturas.py` instala el APK en un emulador o en un teléfono y saca una captura de cada pantalla en tema claro y oscuro, de la bienvenida y de las ocho escenas del recorrido; `tools/capturas_readme.py` prepara con ellas las de este README.

Los cambios de cada versión están en [CHANGELOG.md](CHANGELOG.md).

## Contexto

Diseñada y desarrollada por **Vidal Domínguez Rodríguez**, enfermero, en el marco del Máster Universitario en Salud Digital de la Universitat Oberta de Catalunya (2026). Los nombres, centros y lugares que aparecen en la app son inventados.

## English summary

BRÚJULA is a showcase Android app: a digital health product concept that supports people in chemsex contexts who want to get through the day without using, built far enough to be demonstrated and discussed. It is not intended for real-world use, has had no users and has not been evaluated. It is a just-in-time adaptive intervention (JITAI): a short check-in (mood, craving, perceived control and, separately, sexual desire) feeds a local, deterministic rule engine that offers a breathing pause, a planned alternative or contact with a nurse, with at most two neutral notifications a day, quiet hours and a four-hour pause on dismissal. Twenty minutes after a high-craving moment it asks again, links both check-ins to see whether the craving eased, and puts human support first if it did not. Sexual desire never changes a decision. A one-minute guided tour, three weeks of fictional data, a plain-language log of every decision, an in-app "Design and evidence" section and a one-page summary for the nurse (also as a demonstrative FHIR R4 bundle) make it understandable in a minute. Everything stays on the device: no accounts, no servers, no analytics and no Internet permission. The product case, with evidence and EU regulatory fit, is in [docs/PRODUCTO.md](docs/PRODUCTO.md) (in Spanish). Built with Kotlin, Jetpack Compose, Room and DataStore. A companion nurse dashboard runs on Azure App Service and reads from a FHIR R4 server in Azure Health Data Services through a managed identity, with fictional patients only; the app never connects to it. Not a medical device.

## Licencia

[MIT](LICENSE) © 2026 Vidal Domínguez Rodríguez
