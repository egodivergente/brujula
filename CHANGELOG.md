# Cambios

Lo relevante de cada versión de BRÚJULA, de la más reciente a la más antigua.

## 1.7.0 (2026-12-31)

El resumen para enfermería dice qué ha pasado desde el anterior.

### Nuevo

- **Desde el resumen anterior.** Registros, días con registro, medias, pausas, momentos intensos y avisos contados desde la última vez que se compartió. Sale en la pantalla, en el texto y en FHIR (con `effectivePeriod`). El corte se guarda al elegir a dónde se manda: cerrar el menú de compartir no cuenta. En Huawei, cuyo menú no avisa, cuenta cuando se abre la app elegida. Compartir dos veces el mismo día no acorta el periodo.
- **El FHIR sale como archivo.** Antes iba escrito en el cuerpo del mensaje; ahora es un `.json` adjunto, que es lo que admite el panel de consulta. En el teléfono solo queda el último y se borra con el resto de los datos.
- La semana del programa y la meta, que ya salían en el texto, salen también en FHIR, con la fecha del primer registro.
- **Panel de consulta** (`panel/`): la otra mitad, lo que vería la enfermera, con pacientes inventados.

## 1.6.0 (2026-12-26)

La app enseña ahora la propuesta de la que nace y cubre lo que esa propuesta pedía y faltaba.

### Nuevo

- **«Diseño y evidencia»**, desde «Acerca de»: las piezas de la intervención, qué parte de la propuesta está hecha y cuál no, el DAFO-CAME, los estudios en que se apoya, los sesgos, la privacidad, el encaje legal y cómo se evaluaría, con sus fuentes.
- **Valorar los avisos.** «Me vino bien», «Mal momento» o «Repetido», en «Por qué» y en Inicio. El recuento sale en el resumen y no cambia ninguna regla por su cuenta.
- **Hitos con calendario.** Los días de consumo se marcan sobre los últimos 30 días y cada persona escribe qué es para ella perder el control. Se guarda cuántos días, no cuáles, y la definición no sale en el resumen.
- **Pedir desbloqueo al entrar**, con la huella, la cara o el PIN del teléfono. Es opcional y viene apagado. El 112 y el 024 siguen a mano con la app bloqueada.
- **Días con registro desde el inicio**, con el objetivo orientativo del 70 %, en el resumen para enfermería.
- **Reiniciar la demostración**, en Ajustes, para volver a tener datos recientes que enseñar.

### Cambiado

- El resumen en texto y en FHIR incluye la valoración de los avisos y los días con registro desde el inicio.
- La base de datos pasa a la versión 3. Al actualizar se conserva todo.

### Corregido

- El teclado ya no tapa «Guardar» en los hitos.
- Los diálogos y los interruptores apagados siguen la paleta de la app; antes salían en lavanda.

## 1.5.0 (2026-12-26)

### Nuevo

- **Apoyo guiado local** en «Calma»: respuestas preparadas en el teléfono, sin texto libre ni IA generativa. No cambia ninguna regla.
- **Recuentos en los hitos** de inicio, semana 6 y semana 12: días de consumo y episodios de pérdida de control de los últimos 30 días.

### Cambiado

- La reevaluación tiene prioridad sobre una franja o una zona que coincida con ella. El recordatorio de la franja ya no se pierde: se aplaza diez minutos, una sola vez y dentro de los límites de siempre.
- La reevaluación y los recordatorios usan avisos separados: uno no tapa al otro.
- La meta inicial es no consumir también al leer las preferencias. Quien ya eligió una meta la conserva.
- La consulta de reducción de riesgos sale de las pantallas hasta su revisión clínica.

### Retirado

- El selector de sustancias de «Sentir» y sus etiquetas en los datos de demostración. Los registros antiguos se siguen leyendo; no hay migración ni borrado.

### Corregido

- Los episodios de un hito se guardaban recortados a 31. Ahora se guardan tal cual y lo que no es válido no se guarda.
- El resumen en inglés del README describía otro objetivo.

### No incluido

- Conversación libre o IA generativa, enfermería conectada, detección de zonas con la app cerrada y seguimiento clínico remoto.
- Fichas y buscador de reducción de riesgos, y registro por sustancia.
- Una zona que coincide con la reevaluación no se aplaza: su contexto ya se ve en la app.

## 1.4.1 (2026-12-25)

- Los datos de demostración ya no llevan nombres propios: el refugio de ejemplo pasa a ser «Casa de un amigo» y el perfil de enfermería, «Tu enfermera referente», hasta que cada persona pone el de su centro.
- La integración continua no falla si no puede guardar los informes o el APK.

## 1.4.0 (2026-12-25)

BRÚJULA se enseña sola. Hasta la 1.3 el motor funcionaba, pero quien abría la app un minuto no lo veía: llegaba a una pantalla con cuatro datos, sin saber qué era aquello ni por qué decidía lo que decidía. Esta versión está pensada para quien llega de visita.

### Nuevo

- **Bienvenida y recorrido de un minuto.** Ocho escenas cuentan un momento intenso de principio a fin: el registro, la decisión y su regla, la pausa, el aviso a los 20 minutos, la reevaluación, el segundo escalón, lo que ayuda y lo que ve la enfermera. No es un vídeo: cada decisión que aparece sale de pasar el registro de la escena por el motor real (`core/demo/TourScript.kt`). Se vuelve a ver desde Ajustes y «Acerca de», y desde Inicio mientras sigan los datos de demostración. Avanza con el reloj y no con una animación, así que se ve igual con las animaciones del sistema desactivadas.
- **Tres semanas de datos de demostración.** Una instalación nueva trae la historia de una persona inventada: 27 registros, siete momentos intensos con su reevaluación y 36 decisiones. Los registros, y lo que la persona respondió a cada sugerencia, están escritos a mano; las decisiones las genera el motor con las reglas de fábrica (`core/database/DemoSeed.kt`). La app lo avisa en Inicio, en el resumen y en Ajustes, y «Borrar todos mis datos» la deja vacía.
- **«Por qué»**, el diario de decisiones: las reglas en vigor y, de cada decisión, qué hizo, por qué canal, qué respondió la persona y la regla que la produjo.
- **«Para enfermería»**: el resumen deja de ser un JSON dentro de un diálogo. Es una página legible que se comparte como texto o como `Bundle` de FHIR R4, sin paciente y con códigos propios de ejemplo. El `Bundle` lleva entre seis y diez `Observation`: las tres medias, los días con registro, los registros y las pausas, y, si hubo reevaluaciones, cuántas fueron, en cuántas bajó el impulso y el cambio medio del impulso y del margen. La semana del proceso, la meta, las reglas en vigor y el detalle por recurso van solo en el texto.
- **La brújula significa algo.** La aguja se inclina hacia lo que pesaba más en el último registro, margen o impulso, y el bisel enseña cuánto había de cada uno. Antes giraba sin relación con los datos.
- **«Acerca de»**: qué es, qué no es (no es un producto sanitario ni se ha evaluado en un ensayo) y qué hace con los datos.

### Cambiado

- Inicio: la tarjeta de Calma nombra el recurso que mejor ha funcionado y la de Espacios cuenta refugios y zonas sensibles. La última decisión lleva a «Por qué».
- «Mi camino» enlaza con «Por qué» y con «Para enfermería».
- Ajustes: «Generar resumen para compartir» pasa a ser «Resumen para enfermería» y hay un apartado «Sobre Brújula».
- La pausa de respiración se anuncia con lo que dura, un minuto. Antes la app decía dos minutos en la sugerencia y tres en el botón de Inicio.
- «Por qué» dice de dónde salió cada decisión con palabras corrientes («Tras un registro», «A los 20 minutos», «Zona cercana», «Franja sensible», «A petición»).

### Documentación

- **`docs/PRODUCTO.md`**: BRÚJULA como producto de salud digital. El problema, a quién va dirigida, la propuesta, la evidencia que hay y la que no, el encaje regulatorio en la Unión Europea y en España, las vías de evaluación y lo que no está hecho, con 19 fuentes.
- README reescrito como presentación del producto.
- `tools/capturas.py` cubre las pantallas nuevas, la bienvenida y las ocho escenas del recorrido (`--es open_destination tour:3` lo abre parado en la tercera). Una pantalla pedida al arrancar ya no queda tapada por la bienvenida.

### Pruebas

- Semilla de demostración: la historia es la misma se instale a la hora que se instale (medianoche y cambios de hora incluidos), nada queda en el futuro, ningún aviso cae en horas de silencio y las cifras que cita la documentación están fijadas.
- Recorrido: qué decide el motor en cada escena, en cualquier zona horaria.
- Resumen: ni el texto, ni el JSON ni el FHIR llevan notas, lugares o coordenadas; el FHIR no identifica a nadie.
- Lectura de la brújula: el deseo no mueve la aguja.

## Anteriores

De la 1.0 a la 1.3 (noviembre y diciembre de 2026) fueron prototipos internos. El código público empieza en la 1.7.0.
