package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.model.CalendarViewMode
import com.example.data.local.model.ThemeMode
import com.example.data.local.model.WeekStartDay
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dayoraPreferencesStore: DataStore<Preferences> by preferencesDataStore(
    name = "dayora_user_preferences"
)

/**
 * Repository managing persistent appearance, notification, and calendar preferences.
 */
class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DEFAULT_SNOOZE_MINUTES = intPreferencesKey("default_snooze_minutes")
        val WEEK_START_DAY = stringPreferencesKey("week_start_day")
        val DEFAULT_CALENDAR_VIEW = stringPreferencesKey("default_calendar_view")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dayoraPreferencesStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                themeMode = prefs[Keys.THEME_MODE]?.let {
                    runCatching { ThemeMode.valueOf(it) }.getOrNull()
                } ?: ThemeMode.SYSTEM,
                useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: true,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                defaultSnoozeMinutes = prefs[Keys.DEFAULT_SNOOZE_MINUTES] ?: 10,
                weekStartDay = prefs[Keys.WEEK_START_DAY]?.let {
                    runCatching { WeekStartDay.valueOf(it) }.getOrNull()
                } ?: WeekStartDay.MONDAY,
                defaultCalendarView = prefs[Keys.DEFAULT_CALENDAR_VIEW]?.let {
                    runCatching { CalendarViewMode.valueOf(it) }.getOrNull()
                } ?: CalendarViewMode.MONTHLY
            )
        }

    suspend fun getPreferencesSync(): UserPreferences = preferencesFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dayoraPreferencesStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.dayoraPreferencesStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dayoraPreferencesStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setDefaultSnoozeMinutes(minutes: Int) {
        context.dayoraPreferencesStore.edit {
            it[Keys.DEFAULT_SNOOZE_MINUTES] = minutes.coerceIn(1, 120)
        }
    }

    suspend fun setWeekStartDay(day: WeekStartDay) {
        context.dayoraPreferencesStore.edit { it[Keys.WEEK_START_DAY] = day.name }
    }

    suspend fun setDefaultCalendarView(mode: CalendarViewMode) {
        context.dayoraPreferencesStore.edit { it[Keys.DEFAULT_CALENDAR_VIEW] = mode.name }
    }

    suspend fun restorePreferences(prefs: UserPreferences) {
        context.dayoraPreferencesStore.edit { store ->
            store[Keys.THEME_MODE] = prefs.themeMode.name
            store[Keys.USE_DYNAMIC_COLOR] = prefs.useDynamicColor
            store[Keys.NOTIFICATIONS_ENABLED] = prefs.notificationsEnabled
            store[Keys.DEFAULT_SNOOZE_MINUTES] = prefs.defaultSnoozeMinutes
            store[Keys.WEEK_START_DAY] = prefs.weekStartDay.name
            store[Keys.DEFAULT_CALENDAR_VIEW] = prefs.defaultCalendarView.name
        }
    }
}
