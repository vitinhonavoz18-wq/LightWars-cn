package com.lightwars.ar

/**
 * Mensagens trocadas entre os dois celulares.
 * Formato texto simples: TIPO|campo|campo
 *
 * Regra de autoridade: cada celular é dono da PRÓPRIA vida. Quem atira envia [Hit];
 * quem recebe aplica o dano e responde com [HealthUpdate] (e [Defeated] ao chegar a zero).
 */
sealed class Message {
    data class Hello(val name: String) : Message()
    data class Hit(val damage: Int, val headshot: Boolean) : Message()
    object Flash : Message()
    data class HealthUpdate(val hp: Int) : Message()
    object Defeated : Message()
    object Rematch : Message()

    fun encode(): String = when (this) {
        is Hello -> "HELLO|${sanitize(name)}"
        is Hit -> "HIT|$damage|${if (headshot) 1 else 0}"
        Flash -> "FLASH"
        is HealthUpdate -> "HP|$hp"
        Defeated -> "DEAD"
        Rematch -> "REMATCH"
    }

    companion object {
        const val MAX_NAME = 20

        fun sanitize(name: String): String =
            name.replace("|", "").replace("\n", " ").trim().take(MAX_NAME).ifEmpty { "Jogador" }

        /** Retorna null para qualquer mensagem inválida ou desconhecida. */
        fun decode(raw: String): Message? {
            val parts = raw.split("|")
            return when (parts.firstOrNull()) {
                "HELLO" -> parts.getOrNull(1)?.let { Hello(sanitize(it)) }
                "HIT" -> {
                    val dmg = parts.getOrNull(1)?.toIntOrNull() ?: return null
                    val head = parts.getOrNull(2) == "1"
                    // Limita o dano ao máximo previsto nas regras (proteção contra valores absurdos).
                    if (dmg !in 1..GameRules.HEAD_DAMAGE) return null
                    Hit(dmg, head)
                }
                "FLASH" -> Flash
                "HP" -> parts.getOrNull(1)?.toIntOrNull()
                    ?.takeIf { it in 0..GameRules.MAX_HP }?.let { HealthUpdate(it) }
                "DEAD" -> Defeated
                "REMATCH" -> Rematch
                else -> null
            }
        }
    }
}
