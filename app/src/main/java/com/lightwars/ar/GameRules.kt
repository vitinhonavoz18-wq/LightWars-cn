package com.lightwars.ar

/** Regras de balanceamento do jogo. */
object GameRules {
    const val MAX_HP = 100
    const val BODY_DAMAGE = 12
    const val HEAD_DAMAGE = 24

    const val FIRE_COOLDOWN_MS = 350L
    const val FLASH_COOLDOWN_MS = 10_000L
    const val BLIND_DURATION_MS = 2_000L
    const val COUNTDOWN_SECONDS = 3

    /** Uma leitura de pose mais antiga que isso não conta como mira travada. */
    const val LOCK_STALE_MS = 400L

    fun damageFor(lock: LockType): Int = when (lock) {
        LockType.HEAD -> HEAD_DAMAGE
        LockType.BODY -> BODY_DAMAGE
        LockType.NONE -> 0
    }
}

/** Vida de um jogador; nunca fica abaixo de zero nem acima do máximo. */
class Health(initial: Int = GameRules.MAX_HP) {
    var hp: Int = initial.coerceIn(0, GameRules.MAX_HP)
        private set

    val isDead: Boolean get() = hp == 0

    fun takeDamage(amount: Int): Int {
        hp = (hp - amount.coerceAtLeast(0)).coerceAtLeast(0)
        return hp
    }

    fun reset() { hp = GameRules.MAX_HP }
}
