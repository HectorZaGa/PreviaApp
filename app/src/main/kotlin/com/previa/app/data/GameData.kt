package com.previa.app.data

import androidx.compose.ui.graphics.Color
import com.previa.app.ui.theme.PreviaColors
import kotlin.math.min

enum class DiceType(
    val id: String,
    val sides: Int,
    val isPips: Boolean = false,
    val isPercentilePair: Boolean = false
) {
    D6_PIPS("d6_pips", sides = 6, isPips = true),
    D4("d4", sides = 4),
    D6_NUM("d6_num", sides = 6, isPips = false),
    D8("d8", sides = 8),
    D10("d10", sides = 10),
    D12("d12", sides = 12),
    D20("d20", sides = 20),
    D100("d100", sides = 100, isPercentilePair = true);

    companion object {
        fun fromId(id: String?): DiceType =
            entries.firstOrNull { it.id == id } ?: D6_PIPS

        fun fromSides(sides: Int): DiceType = when (sides) {
            4 -> D4
            6 -> D6_PIPS
            8 -> D8
            10 -> D10
            12 -> D12
            20 -> D20
            100 -> D100
            else -> D6_PIPS
        }
    }
}

enum class PreviaScreen(val displayName: String) {
    Menu("Menú"),
    MultiplayerLobby("Salas Multiplayer"),
    Dice("Dados de Tragos"),
    GuessWho("Adivina Quién"),
    NeverHaveIEver("Yo Nunca Nunca"),
    TruthOrDare("Verdad, Reto o Shot"),
    SpinBottle("La Botella Giratoria"),
    KingsCup("Copa de Reyes");

    companion object {
        fun linkableGames(exclude: PreviaScreen? = null): List<PreviaScreen> = listOf(
            Dice,
            GuessWho,
            NeverHaveIEver,
            TruthOrDare,
            SpinBottle,
            KingsCup
        ).filter { it != exclude }

        fun fromNameOrNull(name: String?): PreviaScreen? {
            if (name.isNullOrBlank()) return null
            return entries.firstOrNull { it.name == name }
        }
    }
}

data class DiceOutcome(
    val tag: String,
    val title: String,
    val description: String,
    val accentColor: Color
)

object GameData {
    val DICE_SIDES = listOf(4, 6, 8, 10, 12, 20, 100)

    val D6_PIPS: Map<Int, Set<Int>> = mapOf(
        1 to setOf(4),
        2 to setOf(2, 6),
        3 to setOf(2, 4, 6),
        4 to setOf(0, 2, 6, 8),
        5 to setOf(0, 2, 4, 6, 8),
        6 to setOf(0, 2, 3, 5, 6, 8)
    )

    fun evaluateDiceOutcome(val1: Int, val2: Int, diceCount: Int, sides: Int): DiceOutcome {
        val total = val1 + if (diceCount == 2) val2 else 0
        val minVal = diceCount
        val maxVal = sides * diceCount
        val ratio = if (maxVal == minVal) 1f else (total - minVal).toFloat() / (maxVal - minVal)

        if (diceCount == 2 && val1 == val2) {
            return DiceOutcome(
                tag = "¡DOBLES DE $val1!",
                title = "¡Doble o Nada! Reparte tragos",
                description = "Sacaste par de $val1. Elige a alguien para que tome ${min(val1, 5)} tragos o repártelos entre el grupo.",
                accentColor = PreviaColors.Amber
            )
        }

        return when {
            total == minVal -> DiceOutcome(
                tag = "Resultado: $total — ¡PIFIA CRÍTICA!",
                title = "¡Mala suerte! Fondo blanco o Shot",
                description = "Sacaste el número más bajo posible. Te toca tomarte un shot o terminar lo que queda en tu vaso.",
                accentColor = PreviaColors.Rose
            )
            total == maxVal -> DiceOutcome(
                tag = "Resultado: $total — ¡CRÍTICO MÁXIMO!",
                title = "¡Eres el Rey! Todos toman menos tú",
                description = "Has sacado el máximo del dado. Todo el grupo brinda y toma 2 tragos en tu honor.",
                accentColor = PreviaColors.Emerald
            )
            ratio < 0.35f -> DiceOutcome(
                tag = "Resultado: $total (Tiro Bajo)",
                title = "Tomas 2 tragos directos",
                description = "El dado no estuvo de tu lado esta ronda. Bebe 2 tragos sin hacer gestos.",
                accentColor = PreviaColors.Orange
            )
            ratio < 0.70f -> DiceOutcome(
                tag = "Resultado: $total (Tiro Medio)",
                title = "Toma la persona a tu derecha",
                description = "Te salvaste por poco. El jugador sentado a tu derecha toma 1 trago largo.",
                accentColor = PreviaColors.Cyan
            )
            else -> DiceOutcome(
                tag = "Resultado: $total (Tiro Alto)",
                title = "¡Regalas 3 tragos!",
                description = "Excelente tirada. Puedes darle los 3 tragos a una sola persona o repartirlos como quieras.",
                accentColor = PreviaColors.Fuchsia
            )
        }
    }

    val NEVER_SOFT = listOf(
        "...he mandado un mensaje borracho del que me arrepentí al día siguiente.",
        "...he fingido estar en una llamada para evitar saludar a alguien en la calle.",
        "...he stalkeado a mi ex o al ex de mi pareja hasta fotos de hace 4 años.",
        "...he dicho 'ya voy en camino' cuando todavía ni me metía a bañar.",
        "...me he quedado dormido en una fiesta o en el transporte público.",
        "...he revisado el celular de otra persona sin permiso.",
        "...he culpado a otra persona (o a una mascota) por algo que rompí o hice yo.",
        "...he llorado viendo una película infantil o un comercial.",
        "...he vuelto a usar ropa sucia porque me dio flojera lavar.",
        "...he inventado una excusa médica para faltar al trabajo o a clases."
    )

    val NEVER_SPICY = listOf(
        "...he besado a alguien en esta misma habitación.",
        "...he tenido algo con alguien cuyo nombre ni siquiera recordaba al día siguiente.",
        "...he enviado una foto subida de tono a la persona equivocada.",
        "...me he escapado de casa o de una fiesta sin avisarle a nadie con quién estaba.",
        "...he tenido un crush secreto con la pareja de un amigo o amiga.",
        "...he mentido sobre mi historial amoroso para quedar bien.",
        "...he usado una app de citas estando en una relación.",
        "...me han atrapado en un momento íntimo.",
        "...he besado a dos personas diferentes en menos de 24 horas.",
        "...he tenido un sueño subido de tono con alguien presente aquí."
    )

    val TRUTHS = listOf(
        "¿Cuál es la mentira más grande que le has dicho a tus padres?",
        "De las personas que están aquí, ¿a quién elegirías para sobrevivir en una isla desierta y por qué?",
        "¿Qué es lo más vergonzoso que has hecho estando tomado?",
        "¿Cuál es tu mayor 'red flag' en una relación?",
        "¿A quién de este grupo le tienes más confianza y a quién menos?",
        "¿Qué es lo más raro que has buscado en internet recientemente?",
        "Si tuvieras que besar a alguien de esta mesa, ¿quién sería?"
    )

    val DARES = listOf(
        "Deja que el grupo envíe un emoji aleatorio a la tercera persona de tu chat de WhatsApp.",
        "Haz 15 sentadillas mientras todos cuentan en voz alta, o toma 2 tragos.",
        "Muestra la última foto de tu galería sin hacer trampa.",
        "Habla con acento extranjero hasta que vuelva a ser tu turno.",
        "Publica una historia en Instagram con una selfie haciendo tu peor cara por 10 minutos.",
        "Intercambia una prenda de ropa o accesorio con la persona de tu izquierda.",
        "Tómate un trago sin usar las manos."
    )

    val BOTTLE_ACTIONS = listOf(
        "¡El señalado toma 2 tragos!",
        "¡El señalado reparte 3 tragos!",
        "El señalado y quien giró brindan y toman juntos.",
        "¡El señalado cuenta un chiste o toma 1 shot!",
        "¡El señalado elige a alguien para que tome por él!",
        "¡Todos toman excepto el señalado!"
    )

    data class PlayingCard(
        val value: String,
        val suit: String,
        val isRed: Boolean
    )

    data class CardRule(
        val title: String,
        val description: String
    )

    val CARD_RULES: Map<String, CardRule> = mapOf(
        "A" to CardRule("Cascada", "Todos empiezan a tomar al mismo tiempo. Nadie puede parar hasta que pare el de su derecha."),
        "2" to CardRule("Tú eliges", "Señala a alguien para que tome 2 tragos."),
        "3" to CardRule("Yo tomo", "Te tocó a ti. Bebe 2 tragos."),
        "4" to CardRule("Suelo", "El último en tocar el suelo con la mano toma 2 tragos."),
        "5" to CardRule("Chicos", "Todos los hombres de la mesa brindan y toman."),
        "6" to CardRule("Chicas", "Todas las mujeres de la mesa brindan y toman."),
        "7" to CardRule("Cielo", "El último en levantar las manos al cielo toma 2 tragos."),
        "8" to CardRule("Compañero", "Elige un compañero: cada vez que tú tomes, él o ella también toma."),
        "9" to CardRule("Rima", "Di una palabra; por turnos deben decir rimas sin repetir. Quien falle bebe."),
        "10" to CardRule("Categorías", "Elige un tema (ej. marcas de autos). Quien se quede sin ideas toma."),
        "J" to CardRule("Nueva Regla", "Inventa una regla (ej. prohibido decir \"sí\"). Quien la rompa bebe."),
        "Q" to CardRule("Preguntas", "Solo puedes hablar haciendo preguntas. Quien te responda normal toma."),
        "K" to CardRule("¡Copa del Rey!", "Sirve un poco de tu bebida en el vaso central. ¡Quien saque el 4to Rey se lo bebe!")
    )

    fun createShuffledDeck(): List<PlayingCard> {
        val suits = listOf("♥" to true, "♦" to true, "♠" to false, "♣" to false)
        val values = CARD_RULES.keys.toList()
        return buildList {
            for ((suit, isRed) in suits) {
                for (value in values) {
                    add(PlayingCard(value = value, suit = suit, isRed = isRed))
                }
            }
        }.shuffled()
    }
}
