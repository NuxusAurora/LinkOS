package dev.linkos.app.chat

internal enum class IslandConnectionPhase { IDLE, CONNECTING, CONNECTED }

/** Deterministic presentation clock. It never creates or changes a connection. */
internal class IslandBorderMotion {
    var phase = IslandConnectionPhase.IDLE
        private set
    var head = 0f
        private set
    private var successElapsed = 0f
    private var successHead = 0f
    val length get() = if (phase == IslandConnectionPhase.CONNECTED)
        (TRAIL + successElapsed / FAST_LAP_MS).coerceAtMost(1f) else TRAIL
    val opacity get() = if (phase == IslandConnectionPhase.CONNECTED)
        (1f - (successElapsed - FAST_LAP_MS - 150f).coerceAtLeast(0f) / 1800f).coerceIn(0f, 1f) else 1f
    val finished get() = phase == IslandConnectionPhase.CONNECTED && opacity == 0f

    fun setPhase(value: IslandConnectionPhase) {
        if (phase == value) return
        phase = value
        successElapsed = 0f
        successHead = head
    }

    fun advance(milliseconds: Float) {
        val delta = milliseconds.coerceAtLeast(0f)
        if (phase == IslandConnectionPhase.CONNECTED) {
            successElapsed += delta
            head = (successHead + (successElapsed / FAST_LAP_MS).coerceAtMost(1f)) % 1f
        } else {
            head = (head + delta / if (phase == IslandConnectionPhase.CONNECTING) FAST_LAP_MS else 3600f) % 1f
        }
    }

    companion object {
        const val TRAIL = .20f
        const val FAST_LAP_MS = 950f
    }
}
