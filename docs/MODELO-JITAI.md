# El modelo JITAI de BRÚJULA

Qué decide BRÚJULA, cuándo, con qué datos y qué no hace nunca. Está pensado para revisar el diseño clínico sin leer el código, y cada pieza enlaza con el archivo que la implementa.

BRÚJULA es un prototipo académico. Los umbrales y los tiempos que aparecen aquí son hipótesis de diseño razonadas, no valores validados.

## Los seis componentes

Un JITAI se describe con seis piezas [1]. Así queda cada una:

| Componente | En BRÚJULA | Dónde |
| --- | --- | --- |
| Resultado distal | El objetivo que la persona elige y revisa con su enfermera: pasar hoy sin consumir, tomarse una pausa o caminar sin consumo, que es el de partida. En las semanas 0, 6 y 12 anota los días de consumo de los últimos 30, los episodios que ella define como perder el control, el bienestar y la cercanía a su meta. Es lo que cuenta la persona: el motor no lo usa para decidir. | `ProgramGoalType`, `MilestoneCounts.kt`, `LookbackCalendar` |
| Resultado proximal | Cómo cambian el impulso de consumir y el margen percibido entre un momento intenso y la reevaluación de unos 20 minutos después. | `ProximalOutcomes.kt` |
| Puntos de decisión | Al terminar un check-in, 20 minutos después de un impulso alto, al empezar una franja sensible de «Mi día» y al registrar la entrada en una zona. | `JitaiSchedulePlanner.kt`, `BrujulaRepository.kt` |
| Variables de ajuste | Impulso, margen percibido y ánimo (de 0 a 10), si la persona conduce, si está disponible para recibir apoyo, la categoría de la zona y si el registro es una reevaluación. | `EmaCheckIn`, `PersonalZone` |
| Opciones de intervención | Una pausa guiada, la alternativa que la persona dejó preparada, hablar con enfermería, una invitación neutra a un check-in, o nada. | `JitaiActionKind` |
| Reglas de decisión | Deterministas, ordenadas y con traza. | `JitaiEngine.kt` |

El deseo sexual se registra porque forma parte de cómo está la persona, pero no es una variable de ajuste: no cambia qué se ofrece, ni si se avisa, ni si se programa una reevaluación. Solo cambia dos cosas que no son decisiones: la frase de acompañamiento cuando no hay nada que ofrecer y el estado visual de la brújula en Inicio. Una prueba recorre las 58.564 combinaciones posibles de un check-in para vigilarlo (`JitaiEngineTest.kt`).

## Cuándo se despierta

Hasta la 1.2 el motor solo se ejecutaba con la app abierta. Desde la 1.3 hay dos disparos que ocurren aunque esté cerrada:

- **Reevaluación.** Veinte minutos después de un check-in con impulso alto o poco margen.
- **Franja sensible.** A la hora que la persona puso a cada ancla sensible de «Mi día», todos los días.

```mermaid
flowchart TD
    A["Check-in"] --> B{"Impulso ≥ 7 o margen ≤ 3"}
    B -- no --> C{"Impulso ≥ 4 o ánimo ≤ 4"}
    C -- sí --> D["Recuerda la alternativa preparada"]
    C -- no --> E["Solo lo registra"]
    B -- sí --> F{"Conduce o no está disponible"}
    F -- sí --> G["Lo guarda en silencio"]
    F -- no --> H["Pausa guiada o enfermería"]
    H --> I(["Alarma a los 20 minutos"])
    I --> J["Invitación a volver a sentir"]
    J --> K{"Sigue alto"}
    K -- no --> L["Anota el cambio y aplica las reglas de siempre"]
    K -- sí --> M["Primero apoyo humano, sin otra reevaluación"]
```

Cómo está hecho:

- `JitaiSchedulePlanner` calcula la próxima alarma de cada disparo. Es lógica pura, sin Android, y por eso se prueba entera. La próxima vez que toca una hora se calcula sobre la fecha local, no sumando 24 horas, para que los cambios de hora no desplacen el aviso.
- `JitaiAlarmScheduler` pone las alarmas con `AlarmManager.setAndAllowWhileIdle`. Llegan con el teléfono en reposo y no necesitan el permiso de alarmas exactas. A cambio, el sistema puede retrasarlas unos minutos.
- Al sonar la alarma se vuelve a mirar el estado. Si la persona ya respondió, completó el ancla o la borró, no pasa nada.
- Ningún disparo avisa dos veces. Cada franja avisa como mucho una vez al día y cada reevaluación una sola vez, aunque su alarma vuelva a sonar (por ejemplo, si se atrasa el reloj). Lo lleva `PromptLedger`, también lógica pura.
- Si una franja coincide con la reevaluación (dos minutos arriba o abajo), la reevaluación va primero. El recordatorio de la franja se aplaza una sola vez, diez minutos, con la misma alarma y sin gastar el aviso de esa franja. No se aplaza hacia las horas de silencio ni hacia el día siguiente, y se descarta si la persona completa, cambia o borra el ancla, abre su plan B o pasan más de 30 minutos. A su hora vuelve a pasar por todos los límites (`WindowDeferral`).
- Que haya alarma no significa que haya aviso. Al llegar la hora, el motor aplica los mismos límites que a cualquier otro aviso. Si no se puede avisar, la invitación aparece dentro de la app y la traza dice por qué.
- Las alarmas se vuelven a calcular al reiniciar el teléfono, al actualizar la app y cuando cambia la hora o la zona horaria (`JitaiRescheduleReceiver`).
- Sin avisos activados no se programa nada: el teléfono no se despierta para nada.

Las zonas siguen sin detectarse solas. Entrar en una zona se registra con una lectura de GPS que la persona pide con la app abierta. Vigilar la ubicación en segundo plano es el permiso más delicado que puede pedir una app así, y se ha dejado fuera a propósito.

## Las reglas, en orden

Con los valores por defecto (impulso ≥ 7, margen ≤ 3):

| Situación | Qué hace | `JitaiActionKind` |
| --- | --- | --- |
| Impulso alto o poco margen, **conduciendo o no disponible** | Lo guarda en silencio. No ofrece ni programa nada. | `SUPPRESSED_BY_RULE` |
| Impulso alto o poco margen **en una reevaluación** | Segundo escalón: pone por delante hablar con enfermería, muestra el 112 y el 024, y no programa otra reevaluación. | `PRIORITIZE_HUMAN_SUPPORT` |
| Impulso alto o poco margen, disponible | Ofrece una pausa guiada o hablar con enfermería y programa una reevaluación a los 20 minutos. | `CHOOSE_COPING_OR_HUMAN` |
| Impulso ≥ 4 o ánimo ≤ 4 | Recuerda la alternativa que la persona dejó preparada. | `OFFER_PLANNED_ALTERNATIVE` |
| Lo demás | Solo lo registra. | `NONE` |

Tres disparos no dependen de un check-in. Los dos primeros llegan con la app cerrada; el tercero, solo con la app abierta:

| Disparo | Qué hace | `JitaiActionKind` |
| --- | --- | --- |
| Vencen los 20 minutos | Invita a volver a sentir, una sola vez. | `INVITE_CRAVING_REEVALUATION` |
| Empieza una franja sensible | Recuerda la alternativa preparada para esa hora, una vez al día por franja. | `OFFER_PLANNED_ALTERNATIVE` |
| Entrada en una zona de atención o sensible | Invita a un check-in neutro. Nunca da por hecho un consumo. | `INVITE_NEUTRAL_CHECKIN` |

«Preparar plan B», en «Mi día», enseña esa misma alternativa cuando la persona la pide. Como ya la tiene delante, no envía aviso ni gasta uno de los del día.

Por qué hay un segundo escalón: repetir la misma oferta cuando no ha funcionado enseña a ignorarla. Si la ola no afloja en 20 minutos, lo que cambia la situación es otra persona, no otro ejercicio.

## Límites de carga

Lo que protege a la persona de la propia app:

- **Dos avisos al día como máximo.** En Ajustes se puede bajar a uno, no subir. El aviso de prueba de Ajustes no cuenta: lo pide la persona para ver cómo se verá.
- **Horas de silencio**, de 23:00 a 08:00 por defecto. Si una franja sensible cae dentro, «Mi día» lo dice en la tarjeta: aparecerá en la app, sin aviso.
- **Pausa de 4 horas** al decir «Ahora no», dentro de la app o en el propio aviso.
- **Una reevaluación por ola**, nunca en cadena.
- **Las sugerencias caducan.** Sin respuesta dejan de ofrecerse a las 3 horas. La reevaluación se considera en curso hasta 70 minutos después de vencer. Un check-in hecho en ese margen cuenta como esa reevaluación.
- **Avisos neutros.** Nunca nombran sustancias, sexualidad ni lugares.
- **Permiso de avisos con explicación**, solo cuando hace falta, y con un «Ahora no» que los deja apagados.

## Si los avisos sirven

Los umbrales son hipótesis, así que hace falta saber cuándo se equivocan. Cada aviso que llega a la persona se puede valorar como «Me vino bien», «Mal momento» o «Repetido» (`NoticeRating`). Se pregunta en «Por qué» y, si no hay nada más importante que enseñar, en Inicio, entre 30 minutos y 24 horas después. Contestar es opcional, se puede cambiar o quitar, y no tener respuesta cuenta como «sin valorar», nunca como buena ni como mala (`NoticeUtility.kt`).

El recuento sale en el resumen para enfermería. No cambia ninguna regla por su cuenta: sirve para que la persona y su enfermera decidan juntas si mueven un umbral o un horario.

Del mismo modo, el resumen dice en cuántos días hubo registro desde el inicio, con un objetivo orientativo del 70 % (`Adherence.kt`). Es una medida de viabilidad para un piloto, no una nota para la persona.

## El resultado proximal

Un JITAI que no mira qué pasa después de intervenir solo es un sistema de recordatorios. `ProximalOutcomes` empareja cada reevaluación con el check-in que la originó (el último que no sea una reevaluación, hasta 90 minutos antes) y con los recursos de calma usados entre los dos.

Con esos pares:

- La traza de la decisión guarda el cambio, por ejemplo `impulso 8→4, margen 2→6`.
- «Mi camino» enseña «Lo que me ayuda»: una lectura en palabras por recurso (el impulso suele aflojar bastante, un poco, se queda parecido, a veces sube). No enseña cifras.
- El resumen para enfermería incluye cuántas reevaluaciones hubo, en cuántas bajó el impulso y el cambio medio, en total y por recurso. De los hitos salen solo las cifras: la nota personal es texto libre y no se exporta.

Lo que este dato no es:

- **No es causal.** No hay aleatorización. Un impulso que se registra en su punto más alto tiende a bajar solo, se haga lo que se haga. Por eso se enseña también qué pasó las veces que no se usó ningún recurso, pero eso tampoco es un grupo de control.
- **Con pocos registros es una pista.** Por debajo de cinco pares la app lo dice así.
- **No cambia ninguna regla.** Describe; no decide. Estimar el efecto de cada opción pediría un ensayo microaleatorizado [2], que queda fuera de un prototipo.

También se ha quitado un dato inventado: la respiración guiada se guardaba como «útil 5/5» sin preguntarlo. Ahora solo se guarda como útil si la persona lo dice.

## Seguridad clínica

- Ante una urgencia, **112**. Ante ideas de hacerse daño, **024**, la línea de atención a la conducta suicida del Ministerio de Sanidad [3]. Los dos están en «Calma», en la guía y en el segundo escalón.
- La guía principal mantiene visibles los contactos de emergencia sin depender de un buscador o del reconocimiento de palabras.
- La guía principal orienta a pausar, alejarse del contexto y buscar apoyo para no consumir. El apartado de consulta queda fuera de las pantallas hasta su revisión. La app no ofrece dosis, instrucciones de consumo ni combinaciones presentadas como seguras.
- La app no infiere consumos, no etiqueta, no diagnostica y no lleva rachas.
- El contacto de enfermería de la app es un ejemplo. En un uso real sería el de la enfermera de referencia de cada persona.

## Umbrales como hipótesis

Los valores por defecto (impulso ≥ 7, margen ≤ 3) vienen del diseño, no de datos. Se ajustan en Ajustes dentro de un rango acotado (impulso de 5 a 9, margen de 1 a 5) y cada cambio queda en un historial versionado. La versión de las reglas aparece en la traza de cada decisión, para poder leer cada registro con las reglas que estaban en vigor.

## Privacidad y permisos

| Permiso | Para qué | Obligatorio |
| --- | --- | --- |
| Notificaciones | Los avisos de reevaluación y de franja sensible | No |
| Ubicación | Saber si se está en una zona propia, con la app abierta | No |
| Ejecutarse al arrancar | Volver a programar los avisos tras reiniciar | Se concede solo; no da acceso a datos |
| Vibración | Respuesta háptica | Se concede solo |
| Huella o cara | Pedir el desbloqueo del teléfono al entrar, si la persona lo activa. La app no ve ni guarda la huella | Se concede solo; el uso es opcional |

No hay permiso de Internet. Las copias en la nube y la transferencia entre dispositivos están desactivadas. Con la protección de pantalla activada (por defecto) no se pueden hacer capturas y la lista de apps recientes no enseña el contenido.

## Limitaciones conocidas

- **Sin validación clínica** ni pruebas con personas usuarias.
- **Datos en reposo.** La base de datos no lleva más cifrado que el del propio teléfono. El bloqueo con huella o PIN tapa la app; no cifra los datos.
- **Valorar un aviso no es medir su efecto.** Es una opinión, y quien contesta puede no parecerse a quien calla.
- **Alarmas inexactas.** Pueden llegar con minutos de retraso, y algunos fabricantes las frenan con sus modos de ahorro de batería.
- **Zonas manuales.** No hay geovallas.
- **Guía breve.** Ofrece pasos para no consumir y buscar apoyo. La información de reducción de riesgos no forma parte del flujo principal.
- **Datos de demostración.** La primera apertura carga tres semanas inventadas. La app lo avisa en Inicio, en «Para enfermería» y en Ajustes hasta que se borran desde Ajustes; mientras sigan ahí, se mezclan con los propios en las medias y en el resumen.
- **Código.** Un solo `ViewModel` para todas las pantallas, textos dentro del código y solo en español, esquema de la base de datos sin exportar, y sin pruebas de repositorio ni de los receptores de alarmas. De la interfaz solo se prueba, en la JVM, la colocación de las etiquetas de zona; no hay pruebas instrumentadas.

## Referencias

1. Nahum-Shani I, Smith SN, Spring BJ, Collins LM, Witkiewitz K, Tewari A, Murphy SA. Just-in-Time Adaptive Interventions (JITAIs) in Mobile Health: Key Components and Design Principles for Ongoing Health Behavior Support. *Annals of Behavioral Medicine*. 2018;52(6):446-462. [doi:10.1007/s12160-016-9830-8](https://doi.org/10.1007/s12160-016-9830-8)
2. Klasnja P, Hekler EB, Shiffman S, Boruvka A, Almirall D, Tewari A, Murphy SA. Microrandomized trials: An experimental design for developing just-in-time adaptive interventions. *Health Psychology*. 2015;34(Suppl):1220-1228. [doi:10.1037/hea0000305](https://doi.org/10.1037/hea0000305)
3. Ministerio de Sanidad. Línea 024 de atención a la conducta suicida. <https://www.sanidad.gob.es/linea024/home.htm>
