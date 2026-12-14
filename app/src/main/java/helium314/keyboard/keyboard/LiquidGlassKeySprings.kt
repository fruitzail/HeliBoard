// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.animation.ValueAnimator
import helium314.keyboard.latin.settings.LiquidGlassConfig
import kotlin.math.abs

/**
 * Per-key underdamped spring animator matching bilalgursen/liquid-glass press physics
 * (`omega = 16`, `zeta = 0.6`). Allocates and ticks only while keys are actively animating.
 */
class LiquidGlassKeySprings {
    private data class SpringState(
        var value: Float = 1f,
        var velocity: Float = 0f,
        var lastTimeNs: Long = 0L,
    )

    private val active = HashMap<Key, SpringState>(8)
    private val finishedKeys = ArrayList<Key>(4)

    fun isEnabled(): Boolean = LiquidGlassConfig.springsEnabled && ValueAnimator.areAnimatorsEnabled()

    fun onKeyStateChanged(key: Key, nowNs: Long) {
        if (!isEnabled() || key.isSpacer) return
        val state = active[key]
        if (state == null) {
            if (key.isPressed) {
                active[key] = SpringState(value = 1f, velocity = 0f, lastTimeNs = nowNs)
            }
        } else if (state.lastTimeNs == 0L) {
            state.lastTimeNs = nowNs
        }
    }

    fun isActive(key: Key): Boolean = key in active || key.isPressed

    fun hasActiveSprings(): Boolean = active.isNotEmpty()

    fun addActiveKeysTo(outKeys: MutableSet<Key>) {
        outKeys.addAll(active.keys)
    }

    fun scaleForKey(key: Key, nowNs: Long): Float {
        if (!isEnabled() || key.isSpacer) return 1f
        var state = active[key]
        if (state == null) {
            if (!key.isPressed) return 1f
            state = SpringState(value = 1f, velocity = 0f, lastTimeNs = nowNs)
            active[key] = state
        }
        val target = if (key.isPressed) PRESSED_SCALE else 1f
        val rawDt = ((nowNs - state.lastTimeNs) / 1_000_000_000f).coerceIn(0f, MAX_DT_SEC)
        state.lastTimeNs = nowNs
        if (rawDt > 0f) {
            var remaining = rawDt
            while (remaining > 0f) {
                val dt = minOf(remaining, SUBSTEP_DT_SEC)
                val displacement = state.value - target
                val accel = -OMEGA * OMEGA * displacement - 2f * ZETA * OMEGA * state.velocity
                state.velocity += accel * dt
                state.value += state.velocity * dt
                remaining -= dt
            }
        }
        if (!key.isPressed && abs(state.value - 1f) < EPSILON_VALUE && abs(state.velocity) < EPSILON_VELOCITY) {
            finishedKeys.add(key)
            return 1f
        }
        return state.value
    }

    fun finishFrame() {
        if (finishedKeys.isNotEmpty()) {
            for (i in finishedKeys.indices) {
                active.remove(finishedKeys[i])
            }
            finishedKeys.clear()
        }
    }

    fun clear() {
        active.clear()
        finishedKeys.clear()
    }

    companion object {
        private const val OMEGA = 16f
        private const val ZETA = 0.6f
        private const val PRESSED_SCALE = 1.07f
        private const val MAX_DT_SEC = 0.032f
        private const val SUBSTEP_DT_SEC = 0.008f
        private const val EPSILON_VALUE = 0.001f
        private const val EPSILON_VELOCITY = 0.01f
    }
}
