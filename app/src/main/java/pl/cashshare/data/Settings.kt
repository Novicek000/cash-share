package pl.cashshare.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class AppSettings(
    val onboarded: Boolean,
    val country: String,
    val currency: String,
    val remindersEnabled: Boolean,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    /** 0 = follow system, 1 = light, 2 = dark. */
    val themeMode: Int = 0,
    val lockEnabled: Boolean = false,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    val current: AppSettings get() = _state.value

    private fun read(): AppSettings {
        val defaultCountry = Locale.getDefault().country.ifEmpty { "PL" }
        return AppSettings(
            onboarded = prefs.getBoolean(KEY_ONBOARDED, false),
            country = prefs.getString(KEY_COUNTRY, null) ?: defaultCountry,
            currency = prefs.getString(KEY_CURRENCY, null) ?: Money.currencyForCountry(defaultCountry) ?: "PLN",
            remindersEnabled = prefs.getBoolean(KEY_REMINDERS, true),
            reminderHour = prefs.getInt(KEY_REMINDER_HOUR, 9),
            reminderMinute = prefs.getInt(KEY_REMINDER_MINUTE, 0),
            themeMode = prefs.getInt(KEY_THEME, 0),
            lockEnabled = prefs.getBoolean(KEY_LOCK, false),
        )
    }

    fun completeOnboarding(country: String, currency: String) {
        prefs.edit().putString(KEY_COUNTRY, country).putString(KEY_CURRENCY, currency)
            .putBoolean(KEY_ONBOARDED, true).apply()
        _state.value = read()
    }

    fun setCountry(country: String) {
        prefs.edit().putString(KEY_COUNTRY, country).apply()
        _state.value = read()
    }

    fun setCurrency(currency: String) {
        prefs.edit().putString(KEY_CURRENCY, currency).apply()
        _state.value = read()
    }

    fun setReminders(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDERS, enabled).apply()
        _state.value = read()
    }

    fun setReminderTime(hour: Int, minute: Int) {
        prefs.edit().putInt(KEY_REMINDER_HOUR, hour).putInt(KEY_REMINDER_MINUTE, minute).apply()
        _state.value = read()
    }

    fun setThemeMode(mode: Int) {
        prefs.edit().putInt(KEY_THEME, mode).apply()
        _state.value = read()
    }

    fun setLock(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCK, enabled).apply()
        _state.value = read()
    }

    /** Returns true if this key was not marked before (and marks it). Used to avoid duplicate notifications. */
    fun markNotified(key: String): Boolean {
        val set = prefs.getStringSet(KEY_NOTIFIED, emptySet()).orEmpty()
        if (key in set) return false
        val trimmed = (set + key).toList().takeLast(300).toSet()
        prefs.edit().putStringSet(KEY_NOTIFIED, trimmed).apply()
        return true
    }

    companion object {
        private const val KEY_ONBOARDED = "onboarded"
        private const val KEY_COUNTRY = "country"
        private const val KEY_CURRENCY = "currency"
        private const val KEY_REMINDERS = "reminders"
        private const val KEY_NOTIFIED = "notified"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_REMINDER_MINUTE = "reminder_minute"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_LOCK = "app_lock"
    }
}
