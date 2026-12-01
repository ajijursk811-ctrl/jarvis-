package app.shilex.android.tools

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import org.json.JSONObject

/**
 * Whether the phone is locked, and what Masuka may still do while it is. She can turn the screen
 * on and lock it, but she can never unlock the phone: the PIN, pattern, fingerprint and face
 * are Android's alone, and she never asks for or handles them.
 */
object PhoneLock {
    fun locked(context: Context): Boolean = context.getSystemService(KeyguardManager::class.java).isKeyguardLocked

    /** Tools that touch nothing personal, so they still work while the phone is locked. */
    val SAFE_WHEN_LOCKED = setOf(
        "get_current_datetime", "get_weather", "set_alarm", "set_timer", "device_control", "media_control",
        "reminder_set", "screen_on", "lock_phone", "research",
    )

    /** Replaces everything she knows about the user while the phone is locked. */
    const val LOCKED_NOTE =
        "The phone is locked, so right now you don't know anything personal about the user. If they ask about their " +
            "messages, tasks, notes, memories or anything private, say you will help once they unlock the phone. You can " +
            "chat, tell the time and weather, set alarms and timers, and use the torch, volume, music, and the screen. " +
            "You can never unlock the phone, and you never ask for, type or handle a PIN, pattern, password, face or fingerprint."
}

object ScreenWake {
    /** Turns the screen on for a few seconds. It never unlocks the phone. Returns false if it was already on. */
    @Suppress("DEPRECATION")
    fun on(context: Context): Boolean {
        val power = context.getSystemService(PowerManager::class.java)
        if (power.isInteractive) return false
        val lock = power.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "masuka:wake")
        lock.acquire(5_000L)
        return true
    }
}

object ScreenOn : PhoneTool {
    override val name = "screen_on"

    override fun declaration() = Schema.function(
        name,
        "Turns the phone's screen on, like pressing the power button. It can't unlock the phone: if the phone has a lock, " +
            "the user unlocks it themselves.",
    )

    override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
        val turnedOn = ScreenWake.on(host.context)
        return Results.done(
            if (turnedOn) {
                "The screen is on. If the phone has a lock, the user must unlock it themselves; you can't."
            } else {
                "The screen is already on."
            },
        )
    }
}
