package com.companion.bluecat

import android.content.Context

object PetPreferences {
    private const val PREF = "bluecat_prefs"
    private const val KEY_SCALE = "scale_percent"
    private const val KEY_BATTERY_PET = "battery_pet_enabled"
    private const val KEY_BUBBLES = "bubbles_enabled"
    private const val KEY_RUNNING = "service_running"
    private const val KEY_LAST_STATE = "last_state"

    fun getScale(ctx: Context): Float {
        val pct = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt(KEY_SCALE, 100)
        return pct.coerceIn(70, 140) / 100f
    }

    fun setScalePercent(ctx: Context, pct: Int) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putInt(KEY_SCALE, pct.coerceIn(70, 140)).apply()
    }

    fun isBatteryPetEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY_BATTERY_PET, true)

    fun setBatteryPetEnabled(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_BATTERY_PET, enabled).apply()
    }

    fun isBubblesEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY_BUBBLES, true)

    fun setBubblesEnabled(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_BUBBLES, enabled).apply()
    }

    fun isRunning(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY_RUNNING, false)

    fun setRunning(ctx: Context, running: Boolean) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_RUNNING, running).apply()
    }

    fun saveLastState(ctx: Context, state: PetState) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_STATE, state.name).apply()
    }

    fun getLastState(ctx: Context): PetState {
        val name = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_LAST_STATE, PetState.SLEEPING_ON_BED.name)
        return runCatching { PetState.valueOf(name ?: "") }.getOrDefault(PetState.SLEEPING_ON_BED)
    }
}
