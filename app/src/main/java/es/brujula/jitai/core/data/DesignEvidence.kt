package es.brujula.jitai.core.data

import es.brujula.jitai.core.model.JitaiExperimentalSettings

/** Fuentes citadas en «Diseño y evidencia». El número de cada una es su puesto en la lista. */
enum class EvidenceSource(val label: String, val title: String, val url: String) {
    NAHUM_SHANI_2018(
        "Nahum-Shani et al., 2018",
        "Las piezas de una intervención adaptativa justo a tiempo. Ann Behav Med",
        "https://doi.org/10.1007/s12160-016-9830-8"
    ),
    PERSKI_2022(
        "Perski et al., 2022",
        "Revisión sistemática de JITAI y consumo de sustancias. Addiction",
        "https://doi.org/10.1111/add.15687"
    ),
    CHOI_2023(
        "Choi et al., 2023",
        "Ensayo de una intervención web sobre chemsex. JMIR Public Health Surveill",
        "https://doi.org/10.2196/42902"
    ),
    HERRIJGERS_2024(
        "Herrijgers et al., 2024",
        "Evaluación de la app Budd. JMIR Form Res",
        "https://doi.org/10.2196/56606"
    ),
    STRONG_2025(
        "Strong et al., 2025",
        "Viabilidad de una app de reducción de daños en Taiwán. Harm Reduct J",
        "https://doi.org/10.1186/s12954-025-01338-1"
    ),
    SANIDAD_2025(
        "Ministerio de Sanidad, 2025",
        "El papel de la sexología en la respuesta al chemsex",
        "https://www.sanidad.gob.es/areas/DCVIHT/vihSida/CHEMSEX/profesionales/docs/Sexologia_y_Chemsex.pdf"
    ),
    RGPD(
        "Reglamento (UE) 2016/679",
        "Protección de datos: salud y vida sexual, artículo 9",
        "https://eur-lex.europa.eu/eli/reg/2016/679/oj/spa"
    ),
    MDR(
        "Reglamento (UE) 2017/745",
        "Productos sanitarios: definición y regla 11",
        "https://eur-lex.europa.eu/legal-content/ES/TXT/HTML/?uri=CELEX:32017R0745"
    ),
    MDCG_2019_11(
        "MDCG 2019-11 rev. 1, 2025",
        "Cuándo un programa es producto sanitario y de qué clase",
        "https://health.ec.europa.eu/document/download/b45335c5-1679-4c71-a91c-fc7a4d37f12b_en"
    ),
    AI_ACT(
        "Reglamento (UE) 2024/1689",
        "Inteligencia artificial: qué se considera un sistema de IA",
        "https://eur-lex.europa.eu/legal-content/ES/TXT/HTML/?uri=CELEX:32024R1689"
    );

    val number: Int get() = ordinal + 1
}

/** Un apartado breve con las fuentes en las que se apoya. */
data class EvidenceNote(
    val title: String,
    val body: String,
    val sources: List<EvidenceSource> = emptyList()
)

enum class BuildStatus(val label: String) {
    IN_APP("En la app"),
    PARTIAL("A medias"),
    PROPOSED("Solo en la propuesta")
}

/** Un elemento de la propuesta y qué hay de él en el teléfono, sin adornarlo. */
data class ProposalTrace(val element: String, val inApp: String, val status: BuildStatus)

enum class SwotQuadrant(val title: String, val response: String) {
    WEAKNESSES("Debilidades", "Corregir"),
    THREATS("Amenazas", "Afrontar"),
    STRENGTHS("Fortalezas", "Mantener"),
    OPPORTUNITIES("Oportunidades", "Explotar")
}

/** Un punto del DAFO, lo que se hace con él (CAME) y cómo se sabría si funciona. */
data class SwotPoint(
    val quadrant: SwotQuadrant,
    val title: String,
    val detail: String,
    val response: String,
    val indicator: String,
    /** Lo que ya se puede ver en esta app; nulo si depende de un centro o de un estudio. */
    val inApp: String? = null,
    val sources: List<EvidenceSource> = emptyList()
)

data class StudySummary(
    val name: String,
    val design: String,
    val found: String,
    val limit: String,
    val source: EvidenceSource
)

/** Un riesgo de sesgo o de privacidad, qué hace la app y qué falta. */
data class Safeguard(val risk: String, val measure: String, val pending: String)

/**
 * La propuesta de la que nace Brújula, contada para quien la evalúa: qué se diseñó, qué está
 * construido, en qué se apoya y qué no se sabe. Es texto fijo, escrito y revisado a mano.
 */
object DesignEvidence {

    private val rules = JitaiExperimentalSettings()

    val jitaiPieces: List<EvidenceNote> = listOf(
        EvidenceNote(
            "Meta a largo plazo",
            "La que elige la persona. En las semanas 0, 6 y 12 se miran los días de consumo, los " +
                "episodios que ella define como pérdida de control, el bienestar y lo cerca que se ve."
        ),
        EvidenceNote(
            "Resultado inmediato",
            "Si el impulso baja y el margen sube a los 20 minutos de un momento intenso."
        ),
        EvidenceNote(
            "Cuándo decide",
            "Al terminar un registro, a los 20 minutos de un momento intenso, al empezar una franja " +
                "sensible del día y al estar en una zona propia."
        ),
        EvidenceNote(
            "Qué tiene en cuenta",
            "Impulso, margen, ánimo, si está disponible, si conduce y la hora. El deseo sexual se " +
                "anota aparte y nunca activa nada."
        ),
        EvidenceNote(
            "Qué puede ofrecer",
            "Una pausa guiada, la alternativa que dejó preparada, hablar con enfermería, el 112 y el " +
                "024. No hacer nada también es una opción."
        ),
        EvidenceNote(
            "Con qué regla",
            "Impulso de ${rules.cravingThreshold} o más, o margen de ${rules.controlThreshold} o menos, " +
                "si está disponible y no conduce. ${rules.maxDailyNotifications} avisos al día como " +
                "máximo, silencio de ${rules.quietHoursStartHour}:00 a ${rules.quietHoursEndHour}:00 y " +
                "${rules.rejectionPauseHours} horas de pausa tras un «Ahora no»."
        )
    )

    val trace: List<ProposalTrace> = listOf(
        ProposalTrace(
            "Registro diario breve",
            "«Sentir» pregunta por impulso, margen, ánimo, deseo, disponibilidad y conducción.",
            BuildStatus.IN_APP
        ),
        ProposalTrace(
            "Decisiones explicables",
            "El motor decide en el teléfono y «Por qué» enseña la regla de cada decisión.",
            BuildStatus.IN_APP
        ),
        ProposalTrace(
            "Volver a preguntar a los 20 minutos",
            "Si sigue intenso, no se repite la pausa: se pone delante a una persona.",
            BuildStatus.IN_APP
        ),
        ProposalTrace(
            "Planificar los momentos difíciles",
            "«Mi día» guarda la alternativa y la recuerda a su hora.",
            BuildStatus.IN_APP
        ),
        ProposalTrace(
            "Saber qué avisos sirven",
            "Cada aviso se puede marcar como acertado, a destiempo o repetido.",
            BuildStatus.IN_APP
        ),
        ProposalTrace(
            "Seguimiento en las semanas 0, 6 y 12",
            "Con un calendario de 30 días, episodios, bienestar y meta.",
            BuildStatus.IN_APP
        ),
        ProposalTrace(
            "Logros sin castigo",
            "Reconocen habilidades. No hay rachas, puntos ni comparación con nadie.",
            BuildStatus.IN_APP
        ),
        ProposalTrace(
            "Compartir solo lo acordado",
            "Un resumen en texto o en FHIR, sin nombre, notas ni lugares, y solo si la persona lo envía.",
            BuildStatus.IN_APP
        ),
        ProposalTrace(
            "Zonas con ubicación",
            "La posición se mira al pedirlo y con la app abierta. No hay seguimiento en segundo plano.",
            BuildStatus.PARTIAL
        ),
        ProposalTrace(
            "Protección de los datos",
            "Sin permiso de Internet, con bloqueo opcional y capturas tapadas. Falta cifrado propio.",
            BuildStatus.PARTIAL
        ),
        ProposalTrace(
            "Apoyo conversacional",
            "«Calma» ofrece respuestas ya escritas. El asistente con IA de la propuesta no está.",
            BuildStatus.PARTIAL
        ),
        ProposalTrace(
            "Enfermera navegadora",
            "Se guardan su contacto y su horario. No hay un equipo conectado al otro lado.",
            BuildStatus.PARTIAL
        ),
        ProposalTrace(
            "Revisión semanal y coordinación",
            "Con adicciones, salud mental y salud sexual. Necesita un centro.",
            BuildStatus.PROPOSED
        ),
        ProposalTrace(
            "Información de reducción de riesgos",
            "Fuera de la app hasta que la revise un equipo clínico.",
            BuildStatus.PROPOSED
        ),
        ProposalTrace(
            "Piloto de 12 semanas",
            "Con codiseño, comité de ética y evaluación de impacto en privacidad.",
            BuildStatus.PROPOSED
        )
    )

    val swot: List<SwotPoint> = listOf(
        SwotPoint(
            SwotQuadrant.WEAKNESSES,
            "Umbrales sin validar",
            "Un aviso puede llegar a destiempo y una necesidad puede pasar sin detectar.",
            "Revisar cada semana qué avisos sirven y calibrar los umbrales con esos datos.",
            "Avisos útiles, a destiempo y repetidos",
            inApp = "Valoración de cada aviso y recuento en el resumen."
        ),
        SwotPoint(
            SwotQuadrant.WEAKNESSES,
            "Carga y dependencia del móvil",
            "Preguntar demasiado cansa, y no todo el mundo quiere sensores.",
            "Preguntas cortas, horarios pactados, tope de avisos y modo sin ubicación.",
            "Registros contestados y abandono",
            inApp = "Dos avisos al día como máximo. Todo funciona sin ubicación."
        ),
        SwotPoint(
            SwotQuadrant.WEAKNESSES,
            "Capacidad asistencial limitada",
            "La enfermera no está de guardia las 24 horas.",
            "Definir suplencias, enseñar horario y plazo de respuesta y derivar urgencias al 112.",
            "Demoras e incidencias",
            inApp = "Horario a la vista, y el 112 y el 024 a un toque."
        ),
        SwotPoint(
            SwotQuadrant.THREATS,
            "Estigma y exposición",
            "Que alguien vea la app o sus datos puede hacer mucho daño.",
            "Evaluación de impacto, avisos neutros y permisos que se pueden retirar.",
            "Incidentes y accesos revisados",
            inApp = "Textos neutros, modo discreto, bloqueo y capturas tapadas.",
            sources = listOf(EvidenceSource.RGPD)
        ),
        SwotPoint(
            SwotQuadrant.THREATS,
            "Desigualdad de acceso",
            "Idioma, discapacidad, conexión o no tener un móvil adecuado.",
            "Aprendizaje acompañado, texto legible y seguimiento por teléfono para quien lo prefiera.",
            "Barreras resueltas y continuidad",
            inApp = "Texto grande, lector de pantalla y uso sin conexión. Solo en español."
        ),
        SwotPoint(
            SwotQuadrant.THREATS,
            "Barreras de implantación",
            "Financiación, límites de los propios móviles y regulación.",
            "Presupuestar, probar en móviles distintos y aclarar la calificación antes del piloto.",
            "Coste por usuario y requisitos resueltos",
            sources = listOf(EvidenceSource.MDCG_2019_11)
        ),
        SwotPoint(
            SwotQuadrant.STRENGTHS,
            "Decisiones explicables",
            "La persona y su enfermera pueden leer por qué se propuso algo.",
            "Numerar las versiones de las reglas y acordar cada cambio.",
            "Cambios que se pueden rastrear",
            inApp = "Cada decisión guarda su regla y su versión.",
            sources = listOf(EvidenceSource.NAHUM_SHANI_2018)
        ),
        SwotPoint(
            SwotQuadrant.STRENGTHS,
            "Apoyo personal, no solo digital",
            "La meta es de la persona, y un tropiezo no se castiga.",
            "Metas y alternativas elegidas por ella, sin rachas ni penalizaciones.",
            "Logro de metas y aceptabilidad",
            inApp = "Tres metas a elegir y logros privados."
        ),
        SwotPoint(
            SwotQuadrant.STRENGTHS,
            "Pocos datos por diseño",
            "Lo que no se recoge no se puede filtrar.",
            "Dejar las coordenadas en el dispositivo y compartir solo el resumen acordado.",
            "Datos compartidos y borrados comprobados",
            inApp = "Sin permiso de Internet, sin cuenta y con borrado completo.",
            sources = listOf(EvidenceSource.RGPD)
        ),
        SwotPoint(
            SwotQuadrant.OPPORTUNITIES,
            "Red asistencial y comunitaria",
            "Ya hay profesionales y entidades que trabajan en esto.",
            "Acordar circuitos con adicciones, salud mental y salud sexual.",
            "Derivaciones completadas",
            sources = listOf(EvidenceSource.SANIDAD_2025)
        ),
        SwotPoint(
            SwotQuadrant.OPPORTUNITIES,
            "Lo que saben quienes la usarían",
            "En Taiwán pidieron planificar su tiempo y metas de vida más amplias.",
            "Codiseño con usuarios diversos y pruebas de comprensión y accesibilidad.",
            "Cambios incorporados",
            inApp = "De ahí salen «Mi día» y las metas propias.",
            sources = listOf(EvidenceSource.STRONG_2025)
        ),
        SwotPoint(
            SwotQuadrant.OPPORTUNITIES,
            "Investigación digital en marcha",
            "Hay estudios de los que partir, aunque sean pocos y pequeños.",
            "Medir primero la viabilidad y después comparar con otro grupo.",
            "Retención, resultados y limitaciones",
            sources = listOf(
                EvidenceSource.PERSKI_2022,
                EvidenceSource.CHOI_2023,
                EvidenceSource.HERRIJGERS_2024
            )
        )
    )

    val studies: List<StudySummary> = listOf(
        StudySummary(
            "JITAI y consumo de sustancias",
            "Revisión de 14 estudios, dos de ellos ensayos aleatorizados.",
            "Se usan bastante. Los resultados son dispares.",
            "Tratan sobre todo de alcohol, tabaco y cannabis; no de chemsex.",
            EvidenceSource.PERSKI_2022
        ),
        StudySummary(
            "Intervención web en Hong Kong",
            "Ensayo aleatorizado con 316 hombres, seguidos 3 meses.",
            "Más confianza para cuidarse, más pruebas del VIH y menos chemsex en esos 3 meses.",
            "Es lo que cuentan ellos mismos, y no era una app que avisa en el momento.",
            EvidenceSource.CHOI_2023
        ),
        StudySummary(
            "Budd, la app de Amberes",
            "Diez personas de una consulta, antes y después.",
            "Sabían más al terminar: 20,59\u00A0% de mejora.",
            "La intención y la confianza cambiaron de forma desigual. Muestra muy pequeña.",
            EvidenceSource.HERRIJGERS_2024
        ),
        StudySummary(
            "App de reducción de daños en Taiwán",
            "Viabilidad con 20 personas durante un mes.",
            "La vieron fácil de usar: 2,14 en una escala de 1 a 7 en la que menos es mejor.",
            "No mide si funciona.",
            EvidenceSource.STRONG_2025
        )
    )

    /** Lo primero que tiene que leer quien busque pruebas de que esto funciona. */
    val ownEvidence = EvidenceNote(
        "Brújula no tiene estudios propios",
        "Nada de lo que enseña la app demuestra que funcione. Los estudios de abajo justifican " +
            "probarla con cuidado, no usarla ya en una consulta."
    )

    val evaluation: List<EvidenceNote> = listOf(
        EvidenceNote(
            "1. Codiseño",
            "Con personas usuarias, enfermería y entidades. Se mira si se entiende y si es accesible."
        ),
        EvidenceNote(
            "2. Viabilidad, 12 semanas",
            "Días con registro (objetivo orientativo: ${Adherence.EXPLORATORY_TARGET_PERCENT}\u00A0%), abandono, " +
                "avisos útiles y a destiempo, incidencias y derivaciones completadas."
        ),
        EvidenceNote(
            "3. Comparación con otro grupo",
            "Días de consumo, episodios, bienestar y logro de metas. Un antes y después no basta: " +
                "quien pide ayuda suele estar en su peor momento y mejora en parte por sí solo."
        )
    )

    val biases: List<Safeguard> = listOf(
        Safeguard(
            "Recordar mal",
            "Se pregunta en el momento, y los 30 días se repasan sobre un calendario.",
            "Sigue siendo lo que cuenta la persona. No hay medida objetiva."
        ),
        Safeguard(
            "Mejorar sin ayuda",
            "Un impulso en su punto más alto tiende a bajar solo. La app enseña también qué pasó " +
                "sin usar ningún recurso y no atribuye el cambio a la pausa.",
            "Hace falta un grupo con el que comparar."
        ),
        Safeguard(
            "Silencios que engañan",
            "No contestar no cuenta como recaída ni como cero.",
            "Quien peor está puede registrar menos. Habría que analizar los abandonos."
        ),
        Safeguard(
            "Dejar gente fuera",
            "No da por hechos ni el género ni la orientación, y no trata el deseo como un problema.",
            "Falta probarla con personas diversas y traducirla."
        )
    )

    val privacy: List<Safeguard> = listOf(
        Safeguard(
            "Que los datos salgan",
            "Todo se guarda y se calcula en el teléfono. La app no tiene permiso de Internet.",
            "Cifrado propio de la base de datos, además del que lleva el teléfono."
        ),
        Safeguard(
            "Que alguien mire el móvil",
            "Bloqueo opcional con huella o PIN, avisos neutros y capturas tapadas.",
            "Probarlo con quienes comparten casa o teléfono."
        ),
        Safeguard(
            "Que se comparta de más",
            "El resumen no lleva nombre, notas ni lugares. Lo envía la persona, no la app.",
            "Con un centro harían falta seudónimos, permisos por rol y registro de accesos."
        )
    )

    val regulation: List<EvidenceNote> = listOf(
        EvidenceNote(
            "Protección de datos",
            "La salud y la vida sexual son datos especialmente protegidos. Antes de un piloto hacen " +
                "falta una base legal clara y una evaluación de impacto.",
            listOf(EvidenceSource.RGPD)
        ),
        EvidenceNote(
            "Producto sanitario",
            "Hoy es un prototipo académico sin marcado CE. Si se ofreciera como apoyo a un " +
                "tratamiento podría ser producto sanitario y, por la regla 11, de clase IIa o superior. " +
                "Hay que aclararlo antes del piloto.",
            listOf(EvidenceSource.MDR, EvidenceSource.MDCG_2019_11)
        ),
        EvidenceNote(
            "Inteligencia artificial",
            "Las reglas las han escrito personas y no aprenden solas: esta app no lleva IA. El " +
                "asistente de la propuesta sí la llevaría, y tendría que decirlo.",
            listOf(EvidenceSource.AI_ACT)
        )
    )
}
