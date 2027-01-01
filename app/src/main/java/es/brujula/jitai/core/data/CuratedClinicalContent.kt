package es.brujula.jitai.core.data

import es.brujula.jitai.core.model.BreathingPattern
import es.brujula.jitai.core.model.CopingExerciseCard

/** Ejercicios de pausa y apoyo. No ofrece pautas de consumo. */
object CuratedClinicalContent {

    val breathingPatterns = listOf(
        BreathingPattern(
            id = "physiological_sigh",
            title = "Suspiro suave",
            shortTag = "4 · 2 · 6",
            subtitle = "Suelta tensión rápidamente con una exhalación larga.",
            inhaleSec = 4,
            holdAfterInhaleSec = 2,
            exhaleSec = 6,
            holdAfterExhaleSec = 1,
            recommendedCycles = 5
        ),
        BreathingPattern(
            id = "box_breathing",
            title = "Equilibrio",
            shortTag = "4 · 4 · 4 · 4",
            subtitle = "Centra la mente cuando todo va demasiado deprisa.",
            inhaleSec = 4,
            holdAfterInhaleSec = 4,
            exhaleSec = 4,
            holdAfterExhaleSec = 4,
            recommendedCycles = 4
        ),
        BreathingPattern(
            id = "soft_anchor",
            title = "Descanso nocturno",
            shortTag = "4 · 0 · 7",
            subtitle = "Acompaña al cuerpo a bajar revoluciones.",
            inhaleSec = 4,
            holdAfterInhaleSec = 0,
            exhaleSec = 7,
            holdAfterExhaleSec = 1,
            recommendedCycles = 5
        )
    )

    val copingExercises = listOf(
        CopingExerciseCard(
            id = "urge_surfing_3m",
            title = "Dejar pasar la ola",
            durationLabel = "3 min",
            category = "Impulso intenso",
            summary = "Un impulso puede subir y bajar. Puedes darte unos minutos sin decidir si consumes.",
            steps = listOf(
                "Apoya los pies en el suelo y nota dónde sientes el impulso en el cuerpo.",
                "Nómbralo sin pelear: «es una ola pasajera, no tengo que decidir ahora».",
                "Suelta cinco exhalaciones lentas dejando caer los hombros.",
                "Elige solo qué harás los próximos diez minutos: beber agua, cambiar de luz o salir al balcón."
            )
        ),
        CopingExerciseCard(
            id = "grounding_54321",
            title = "Volver al cuerpo · 5 · 4 · 3",
            durationLabel = "2 min",
            category = "Ruido mental",
            summary = "Trae la atención a lo que te rodea cuando la cabeza se acelera.",
            steps = listOf(
                "Mira 5 colores o formas reales a tu alrededor.",
                "Toca 4 texturas cercanas (la ropa, tus manos, una superficie fresca).",
                "Escucha 3 sonidos suaves del ambiente.",
                "Elige 1 gesto de cuidado inmediato para tu cuerpo."
            )
        ),
        CopingExerciseCard(
            id = "safe_exit_plan",
            title = "Retirarse a tiempo",
            durationLabel = "90 s",
            category = "Tus límites",
            summary = "Tener lista una frase sencilla te da libertad para irte cuando algo deja de apetecerte.",
            steps = listOf(
                "Puedes cambiar de idea en cualquier momento sin justificarte.",
                "Frase lista: «Me retiro ya a descansar, gracias por el rato».",
                "Asegura batería, transporte de vuelta y avisa a alguien de confianza si te ayuda.",
                "Al llegar a casa: agua fresca, luz tenue y descanso."
            )
        ),
        CopingExerciseCard(
            id = "gentle_landing",
            title = "Aterrizar sin culpa",
            durationLabel = "3 min",
            category = "Cuidado posterior",
            summary = "Un tropiezo no borra tu camino. Puedes buscar apoyo y elegir qué hacer a continuación.",
            steps = listOf(
                "Si puedes, haz una pausa en un sitio donde te sientas a salvo.",
                "Baja el brillo de las pantallas, ventila la habitación y busca calma.",
                "Si te preocupa cómo te encuentras, pide ayuda.",
                "Puedes hablar con alguien de confianza o con tu enfermera, sin esperar a tenerlo resuelto."
            )
        )
    )
}
