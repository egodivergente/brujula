# BRÚJULA como producto de salud digital

BRÚJULA es un prototipo. Este documento explica qué problema aborda, qué propone, en qué se apoya y qué le faltaría para ser un producto sanitario digital de verdad. No ha tenido personas usuarias reales, no se ha evaluado en ningún estudio y no tiene marcado CE. Las fuentes se consultaron el 25 y el 26 de diciembre de 2026.

La propuesta y la app son de Vidal Domínguez Rodríguez, en el marco del Máster Universitario en Salud Digital de la UOC. [Más abajo](#de-la-propuesta-a-la-app) está, punto por punto, qué parte de la propuesta funciona, cuál está a medias y cuál sigue siendo una idea.

## En una frase

Un acompañante en el teléfono para personas que quieren evitar consumir en contextos de *chemsex*: pregunta poco, ofrece un apoyo breve en el momento en que la persona dice que lo necesita, comprueba a los veinte minutos si sirvió y, si no sirvió, pone por delante a su enfermera.

## El problema

- **Es frecuente.** Un metaanálisis europeo sitúa la práctica de *chemsex* en el 16 % (IC 95 %: 11–21 %) de los hombres que tienen sexo con hombres [1]. En la cohorte de PrEP del Hospital Clínic de Barcelona (1.986 personas), el 48 % la refería; de quienes la practicaban, el 29 % estaba preocupado por ello y el 9 % sentía que necesitaba apoyo [2]. Es una muestra clínica, no poblacional.
- **La respuesta asistencial va por detrás.** En una encuesta andaluza a 235 profesionales, solo el 40 % había recibido formación específica y el 94 % consideraba insuficiente la coordinación entre disciplinas [3].
- **El momento difícil no coincide con la consulta.** Esta es la premisa de diseño de BRÚJULA, no un dato: el impulso aparece de noche, en fin de semana y en lugares concretos, y la consulta de enfermería es de lunes a viernes por la mañana. Entre una cita y la siguiente no hay nada.

## Para quién

- **Quien la usa.** Una persona adulta que practica *chemsex* y ha pedido ayuda en un centro ambulatorio de adicciones. Elige su propia meta entre tres: «Hoy, sin consumir», «Tomarme una pausa» o «Caminar sin consumo». Un tropiezo no se castiga ni borra lo anterior.
- **Quien acompaña.** Su enfermera de referencia en ese centro, coordinada con salud mental y salud sexual. No ve nada en tiempo real ni está de guardia: la app enseña su horario. Recibe, si la persona quiere, una página de resumen para la consulta.
- **Quien la adoptaría.** Un servicio de salud o una entidad comunitaria, no la persona de su bolsillo. Es una hipótesis de modelo, sin contrastar.

## La propuesta

BRÚJULA es una intervención adaptativa justo a tiempo (JITAI). Sus piezas son las del marco de Nahum-Shani [4]:

| Componente | En BRÚJULA |
| --- | --- |
| Puntos de decisión | Cada registro («Sentir»), veinte minutos después de un momento intenso, el inicio de una franja sensible del día y la entrada en una zona propia |
| Variables de ajuste | Impulso de consumir, margen percibido y ánimo; si conduce o no está disponible; la hora, la pausa de 4 horas y el tope diario. El deseo sexual se registra y nunca entra en una regla |
| Opciones de intervención | Pausa guiada, ejercicio breve, la alternativa que la persona dejó preparada, hablar con enfermería, el 112 y el 024, o no hacer nada |
| Reglas de decisión | Deterministas, escritas por personas, versionadas y a la vista |
| Resultado proximal | Cuánto cambian el impulso y el margen al volver a preguntar |
| Resultado distal | En las semanas 0, 6 y 12: días de consumo en los últimos 30, episodios de lo que la persona define como perder el control, bienestar y cercanía a la meta |

El detalle de las reglas está en [MODELO-JITAI.md](MODELO-JITAI.md).

## Cinco decisiones de diseño

1. **Explicable por construcción.** Cada sugerencia guarda la regla que la produjo y la app la enseña en «Por qué». No hay modelo entrenado ni puntuación de riesgo.
2. **Privada por arquitectura.** La app no pide permiso de Internet, así que no puede enviar nada. Sin cuenta, sin servidor y sin analítica. Lo único que sale del teléfono es el resumen, y solo si la persona lo comparte. Quien quiera puede pedir además su huella o el PIN del teléfono para entrar.
3. **El deseo no es un síntoma.** El deseo sexual se anota aparte y no cambia ninguna decisión. Una prueba recorre las 58.564 combinaciones posibles de un registro para comprobarlo.
4. **Límites contra la fatiga.** Como mucho dos avisos al día, un tope que la persona puede bajar y no subir. Ninguno entre las 23:00 y las 08:00 por defecto; ese horario sí es suyo y puede moverlo o quitarlo. Texto neutro en la pantalla de bloqueo y cuatro horas de silencio al decir «Ahora no». Cada aviso se puede valorar («Me vino bien», «Mal momento», «Repetido») y el recuento llega a la consulta.
5. **Una persona antes que una pantalla.** Si tras la pausa el impulso sigue alto, la app no repite lo mismo: pone delante a la enfermera, con el 112 y el 024 a un toque.

## De la propuesta a la app

La misma tabla está dentro de la app, en «Diseño y evidencia» (se abre desde «Acerca de»), junto con el DAFO-CAME, los estudios, los sesgos y el encaje legal.

| La propuesta | En la app | Estado |
| --- | --- | --- |
| Registro diario breve | «Sentir»: impulso, margen, ánimo, deseo, disponibilidad y conducción | Hecho |
| Decisiones explicables | El motor decide en el teléfono y «Por qué» enseña la regla de cada decisión | Hecho |
| Volver a preguntar a los 20 minutos | Si sigue intenso, no repite la pausa: pone delante a una persona | Hecho |
| Planificar los momentos difíciles | «Mi día» guarda la alternativa y la recuerda a su hora | Hecho |
| Saber qué avisos sirven | Cada aviso se puede valorar y el recuento sale en el resumen | Hecho |
| Seguimiento en las semanas 0, 6 y 12 | Calendario de 30 días, episodios con definición propia, bienestar y meta | Hecho |
| Logros sin castigo | Reconocen habilidades, sin rachas ni puntos | Hecho |
| Compartir solo lo acordado | Resumen en texto o en FHIR, sin nombre, notas ni lugares | Hecho |
| Zonas con ubicación | Se mira la posición al pedirlo y con la app abierta, no en segundo plano | A medias |
| Protección de los datos | Sin Internet, con bloqueo opcional y capturas tapadas; falta cifrado propio | A medias |
| Apoyo conversacional | Respuestas ya escritas; el asistente con IA de la propuesta no está | A medias |
| Enfermera navegadora | Su contacto y su horario; no hay un equipo conectado al otro lado | A medias |
| Revisión semanal y coordinación | Necesita un centro | Solo en la propuesta |
| Información de reducción de riesgos | Fuera hasta que la revise un equipo clínico | Solo en la propuesta |
| Piloto de 12 semanas | Con codiseño, comité de ética y evaluación de impacto en privacidad | Solo en la propuesta |

## Evidencia: qué hay y qué no

- **JITAI y consumo de sustancias.** Una revisión sistemática de 2022 encontró 17 informes de 14 estudios, solo dos de ellos ensayos aleatorizados, sobre alcohol, tabaco, cannabis y, en un caso, alcohol combinado con otras sustancias. La implicación fue de moderada a alta y la efectividad, mixta. La mayoría se apoyaba, como BRÚJULA, en preguntas a la persona y reglas fijas [5].
- **Intervención web.** Un ensayo aleatorizado en Hong Kong, con 316 hombres seguidos tres meses, encontró más confianza para cuidarse, más pruebas del VIH y menos *chemsex* en ese tiempo [20]. Son datos que cuentan los propios participantes, y no era una app que avisara en el momento.
- **Apps para *chemsex*.** Budd, del Instituto de Medicina Tropical de Amberes, se probó con 10 participantes: mejoró el conocimiento, con resultados dispares en intención y autoeficacia [6]. En Taiwán se ha publicado un estudio de viabilidad de una app de reducción de daños integrada en una de PrEP [7].
- **El hueco.** En la búsqueda hecha para este documento, limitada a PubMed, no apareció ningún JITAI evaluado en *chemsex*. Es a la vez la oportunidad y la incertidumbre.
- **BRÚJULA no tiene evidencia propia.** «Lo que me ayuda» describe lo que le pasó a una persona. No demuestra eficacia.

## Encaje regulatorio en la Unión Europea y en España

Lo que sigue es una lectura del autor, no asesoramiento jurídico.

- **¿Producto sanitario?** Depende de la finalidad que declare el fabricante. El Reglamento (UE) 2017/745 considera producto sanitario el programa informático destinado a la prevención, el seguimiento o el tratamiento de una enfermedad [8]. Como herramienta de autocuidado quedaría fuera. Si se presentara como apoyo al tratamiento de un trastorno por consumo, entraría, y por la regla 11 sería de clase IIa como mínimo, porque daría información que se usa para decidir con fines terapéuticos [8]. La guía MDCG 2019-11 (revisión 1, junio de 2025) es la referencia para esa calificación [9]. En España lo desarrolla el Real Decreto 192/2023 [10]. La función que más acerca a BRÚJULA a esa frontera es el resumen para enfermería.
- **Datos.** La salud y la vida sexual son categorías especiales de datos (artículo 9 del RGPD) [11], con la Ley Orgánica 3/2018 en España [12]. Guardarlo todo en el teléfono reduce el riesgo al mínimo, pero quien reciba el resumen pasa a tratar esos datos. Para integrarse con un servicio público habría que mirar además el Esquema Nacional de Seguridad [13].
- **Espacio Europeo de Datos de Salud.** El Reglamento (UE) 2025/327 define la «aplicación de bienestar» y prevé un etiquetado obligatorio para las que declaren interoperabilidad con los sistemas de historia clínica electrónica [14]. Por eso el resumen sale también en FHIR. Hoy es una demostración: usa códigos propios y no lleva paciente.
- **Reglamento de IA.** Define el sistema de IA por su capacidad de inferir, y su considerando 12 deja fuera los sistemas basados en normas definidas únicamente por personas [15]. Un motor de reglas fijas como el de BRÚJULA quedaría fuera. Si algún día aprendiera los umbrales de cada persona, habría que revisarlo.

## Vías de evaluación y adopción

| País | Vía | Qué pide |
| --- | --- | --- |
| Alemania | DiGA (§ 33a SGB V) [16] | Ser producto sanitario con marcado CE; da derecho a prestación |
| Bélgica | mHealthBelgium [17] | Marcado CE; pirámide de validación de tres niveles |
| Reino Unido | Marco de estándares de evidencia de NICE [18] | Evidencia proporcional al riesgo y a la función |
| España | Sin comprobar | No he verificado si existe una vía nacional equivalente |

La entrada realista para un prototipo así no es la financiación, es un piloto evaluado en una unidad concreta.

## Qué haría falta para evaluarla

1. **Codiseño y usabilidad** con personas usuarias, enfermería y entidades comunitarias. El apartado secundario de información sobre reducción de riesgos necesita revisión clínica y comunitaria externa antes de cualquier uso real. No ofrece recomendaciones personalizadas ni interviene en las reglas de apoyo.
2. **Viabilidad y aceptabilidad** durante 12 semanas: días con registro (objetivo orientativo, el 70 %), abandono, avisos útiles y a destiempo, incidencias y derivaciones completadas. La app ya calcula los días con registro y el recuento de avisos.
3. **Ensayo microaleatorizado** para afinar las reglas [19]: en cada punto de decisión se sortea qué se ofrece y se mide el cambio del impulso a los veinte minutos. La app ya guarda esos pares.
4. **Ensayo pragmático** con los resultados distales, si lo anterior lo justifica.

Antes de todo ello: comité de ética, evaluación de impacto en protección de datos y un plan de seguridad clínica.

## Lo que no está hecho

- Ningún estudio con personas.
- La base de datos no lleva más cifrado que el del teléfono. El bloqueo con huella o PIN es opcional, viene apagado y tapa la app, no cifra los datos.
- El FHIR es demostrativo. No hay un código LOINC para una escala genérica de impulso de 0 a 10; SNOMED CT tiene el concepto 228438002 («Craves for drugs»), que serviría de apoyo.
- Solo Android y solo en español.
- El resto, en las [limitaciones conocidas](MODELO-JITAI.md#limitaciones-conocidas).

## Referencias

1. Coronado-Muñoz M, et al. Sexualized Drug Use and Chemsex among Men Who Have Sex with Men in Europe: A Systematic Review and Meta-Analysis. *J Clin Med*. 2024;13(6):1812. [doi:10.3390/jcm13061812](https://doi.org/10.3390/jcm13061812)
2. Montoya F, et al. Chemsex among PrEP users in a large single-centre hospital cohort: Implications for integrated sexual health service. *HIV Med*. 2026. [doi:10.1111/hiv.70378](https://doi.org/10.1111/hiv.70378)
3. Sotomayor C, et al. Sexualized drug use and high-risk behaviors among men who have sex with men, transgender women, and gender-diverse individuals in Andalusia. *Int J STD AIDS*. 2026;37(14):1445-1449. [doi:10.1177/09564624261500769](https://doi.org/10.1177/09564624261500769)
4. Nahum-Shani I, et al. Just-in-Time Adaptive Interventions (JITAIs) in Mobile Health: Key Components and Design Principles for Ongoing Health Behavior Support. *Ann Behav Med*. 2018;52(6):446-462. [doi:10.1007/s12160-016-9830-8](https://doi.org/10.1007/s12160-016-9830-8)
5. Perski O, et al. Technology-mediated just-in-time adaptive interventions (JITAIs) to reduce harmful substance use: a systematic review. *Addiction*. 2022;117(5):1220-1241. [doi:10.1111/add.15687](https://doi.org/10.1111/add.15687)
6. Herrijgers C, et al. Assessing the Effectiveness of an mHealth Intervention to Support Men Who Have Sex With Men Engaging in Chemsex (Budd). *JMIR Form Res*. 2024;8:e56606. [doi:10.2196/56606](https://doi.org/10.2196/56606)
7. Strong C, et al. Developing and testing a digital harm reduction app for GBMSM engaging in chemsex: a feasibility study grounded in users' lived experiences. *Harm Reduct J*. 2025;22(1):189. [doi:10.1186/s12954-025-01338-1](https://doi.org/10.1186/s12954-025-01338-1)
8. Reglamento (UE) 2017/745 sobre los productos sanitarios, artículo 2.1 y anexo VIII, regla 11. <https://eur-lex.europa.eu/legal-content/ES/TXT/HTML/?uri=CELEX:32017R0745>
9. Medical Device Coordination Group. MDCG 2019-11 Rev.1: Guidance on Qualification and Classification of Software. Junio de 2025. <https://health.ec.europa.eu/document/download/b45335c5-1679-4c71-a91c-fc7a4d37f12b_en?filename=mdcg_2019_11_en.pdf>
10. Real Decreto 192/2023, de 21 de marzo, por el que se regulan los productos sanitarios. <https://www.boe.es/eli/es/rd/2023/03/21/192>
11. Reglamento (UE) 2016/679 (RGPD), artículo 9. <https://eur-lex.europa.eu/legal-content/ES/TXT/HTML/?uri=CELEX:32016R0679>
12. Ley Orgánica 3/2018, de 5 de diciembre, de Protección de Datos Personales y garantía de los derechos digitales. <https://www.boe.es/buscar/act.php?id=BOE-A-2018-16673>
13. Real Decreto 311/2022, de 3 de mayo, por el que se regula el Esquema Nacional de Seguridad. <https://www.boe.es/buscar/act.php?id=BOE-A-2022-7191>
14. Reglamento (UE) 2025/327 relativo al Espacio Europeo de Datos de Salud. <https://eur-lex.europa.eu/legal-content/ES/TXT/HTML/?uri=CELEX:32025R0327>
15. Reglamento (UE) 2024/1689 de Inteligencia Artificial, artículo 3.1 y considerando 12. <https://eur-lex.europa.eu/legal-content/ES/TXT/HTML/?uri=CELEX:32024R1689>
16. Sozialgesetzbuch V, § 33a, Digitale Gesundheitsanwendungen. <https://www.gesetze-im-internet.de/sgb_5/__33a.html>
17. mHealthBelgium. <https://mhealthbelgium.be/>
18. National Institute for Health and Care Excellence. Evidence standards framework for digital health technologies (ECD7). Última revisión: 9 de agosto de 2022. <https://www.nice.org.uk/corporate/ecd7>
19. Klasnja P, et al. Microrandomized trials: An experimental design for developing just-in-time adaptive interventions. *Health Psychol*. 2015;34(Suppl):1220-1228. [doi:10.1037/hea0000305](https://doi.org/10.1037/hea0000305)
20. Choi EPH, et al. Web-Based Harm Reduction Intervention for Chemsex in Men Who Have Sex With Men: Randomized Controlled Trial. *JMIR Public Health Surveill*. 2023;9:e42902. [doi:10.2196/42902](https://doi.org/10.2196/42902)
