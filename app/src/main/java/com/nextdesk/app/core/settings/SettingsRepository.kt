package com.nextdesk.app.core.settings

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "nextdesk_settings")

enum class ThemeMode { LIGHT, DARK, SYSTEM }

/** Menu principal quando a tela não comporta o menu fixo (tablet em retrato e telas pequenas). */
enum class MenuStyle { RAIL, DRAWER, BOTTOM }

enum class AccentColor { NEXUS, TURQUESA, VIOLETA, VERDE, LARANJA, AURORA, OCEANO, SUNSET, ROSA }

enum class DateFormatOption(val pattern: String) {
    BR("dd/MM/yyyy"), US("MM/dd/yyyy"), ISO("yyyy-MM-dd"),
}

/** Todas as preferências do app, com os valores de fábrica. */
data class AppPrefs(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentColor = AccentColor.NEXUS,
    val fontScale: Float = 1f,
    val menuStyle: MenuStyle = MenuStyle.RAIL,
    /** Valor de java.time.DayOfWeek: 1 = segunda ... 7 = domingo. */
    val firstDay: Int = 7,
    val dateFormat: DateFormatOption = DateFormatOption.BR,
    val penWidth: Float = 2.5f,
    val penOnly: Boolean = false,
    val penBrush: String = "BALLPOINT",
    val penColor: Int = 0xFF111827.toInt(),
    val recentColors: String = "",
    val penPresets: String = "",
    val stabilizer: Float = 0.2f,
    val eraserPartial: Boolean = false,
    val eraserRadius: Float = 14f,
    val rulerSnap: Int = 15,
    val autoShape: Boolean = false,
    val spenEraser: Boolean = true,
    val defPaper: String = "A4",
    val defOrientation: String = "PORTRAIT",
    val defBackground: String = "BLANK",
    val splash: Boolean = true,
    val toolbarBottom: Boolean = false,
    val autoBackup: Boolean = false,
    val autoBackupDays: Int = 7,
    val autoBackupKeep: Int = 5,
    val lastAutoBackupAt: Long = 0,
    val pinHash: String = "",
    val pinSalt: String = "",
    val biometric: Boolean = false,
    val relockSeconds: Int = 30,
    val secureScreen: Boolean = false,
    val updateAuto: String = "MANUAL",
    val updateHour: Int = 9,
    val updateMinute: Int = 0,
    val updateLastCheck: Long = 0,
    val updateFoundCode: Long = 0,
    val updateFoundName: String = "",
    val updateFoundAt: Long = 0,
    val updateFoundSize: Long = 0,
    val updateFoundNotes: String = "",
    val updateFoundUrl: String = "",
    val updateIgnoredCode: Long = 0,
) {
    val lockEnabled: Boolean get() = pinHash.isNotEmpty() && pinSalt.isNotEmpty()
}

/** Preferências simples do app (DataStore). Dados estruturados ficam no Room. */
class SettingsRepository(private val context: Context) {
    private object K {
        val theme = stringPreferencesKey("theme_mode")
        val accent = stringPreferencesKey("accent")
        val fontScale = floatPreferencesKey("font_scale")
        val menuStyle = stringPreferencesKey("menu_style")
        val firstDay = intPreferencesKey("first_day")
        val dateFormat = stringPreferencesKey("date_format")
        val penWidth = floatPreferencesKey("pen_width")
        val penOnly = booleanPreferencesKey("pen_only")
        val penBrush = stringPreferencesKey("pen_brush")
        val penColor = intPreferencesKey("pen_color")
        val recentColors = stringPreferencesKey("recent_colors")
        val penPresets = stringPreferencesKey("pen_presets")
        val stabilizer = floatPreferencesKey("stabilizer")
        val eraserPartial = booleanPreferencesKey("eraser_partial")
        val eraserRadius = floatPreferencesKey("eraser_radius")
        val rulerSnap = intPreferencesKey("ruler_snap")
        val autoShape = booleanPreferencesKey("auto_shape")
        val spenEraser = booleanPreferencesKey("spen_eraser")
        val defPaper = stringPreferencesKey("def_paper")
        val defOrientation = stringPreferencesKey("def_orientation")
        val defBackground = stringPreferencesKey("def_background")
        val splash = booleanPreferencesKey("splash")
        val toolbarBottom = booleanPreferencesKey("toolbar_bottom")
        val autoBackup = booleanPreferencesKey("auto_backup")
        val autoBackupDays = intPreferencesKey("auto_backup_days")
        val autoBackupKeep = intPreferencesKey("auto_backup_keep")
        val lastAutoBackupAt = longPreferencesKey("last_auto_backup_at")
        val updateAuto = stringPreferencesKey("update_auto")
        val updateHour = intPreferencesKey("update_hour")
        val updateMinute = intPreferencesKey("update_minute")
        val updateLastCheck = longPreferencesKey("update_last_check")
        val updateFoundCode = longPreferencesKey("update_found_code")
        val updateFoundName = stringPreferencesKey("update_found_name")
        val updateFoundAt = longPreferencesKey("update_found_at")
        val updateFoundSize = longPreferencesKey("update_found_size")
        val updateFoundNotes = stringPreferencesKey("update_found_notes")
        val updateFoundUrl = stringPreferencesKey("update_found_url")
        val updateIgnoredCode = longPreferencesKey("update_ignored_code")
        val pinHash = stringPreferencesKey("pin_hash")
        val pinSalt = stringPreferencesKey("pin_salt")
        val biometric = booleanPreferencesKey("biometric")
        val relockSeconds = intPreferencesKey("relock_seconds")
        val secureScreen = booleanPreferencesKey("secure_screen")
    }

    val prefs: Flow<AppPrefs> = context.settingsDataStore.data.map { read(it) }
    val themeMode: Flow<ThemeMode> = prefs.map { it.theme }

    suspend fun current(): AppPrefs = read(context.settingsDataStore.data.first())

    suspend fun update(transform: (AppPrefs) -> AppPrefs) {
        context.settingsDataStore.edit { write(transform(read(it)), it) }
    }

    suspend fun setThemeMode(mode: ThemeMode) = update { it.copy(theme = mode) }

    private fun read(p: Preferences): AppPrefs {
        val d = AppPrefs()
        return AppPrefs(
            theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.theme,
            accent = p[K.accent]?.let { runCatching { AccentColor.valueOf(it) }.getOrNull() } ?: d.accent,
            fontScale = (p[K.fontScale] ?: d.fontScale).coerceIn(0.8f, 1.5f),
            menuStyle = p[K.menuStyle]?.let { runCatching { MenuStyle.valueOf(it) }.getOrNull() } ?: d.menuStyle,
            firstDay = (p[K.firstDay] ?: d.firstDay).let { if (it in 1..7) it else d.firstDay },
            dateFormat = p[K.dateFormat]?.let { runCatching { DateFormatOption.valueOf(it) }.getOrNull() } ?: d.dateFormat,
            penWidth = (p[K.penWidth] ?: d.penWidth).coerceIn(0.5f, 12f),
            penOnly = p[K.penOnly] ?: d.penOnly,
            penBrush = p[K.penBrush] ?: d.penBrush,
            penColor = p[K.penColor] ?: d.penColor,
            recentColors = p[K.recentColors] ?: d.recentColors,
            penPresets = p[K.penPresets] ?: d.penPresets,
            stabilizer = (p[K.stabilizer] ?: d.stabilizer).coerceIn(0f, 1f),
            eraserPartial = p[K.eraserPartial] ?: d.eraserPartial,
            eraserRadius = (p[K.eraserRadius] ?: d.eraserRadius).coerceIn(6f, 40f),
            rulerSnap = (p[K.rulerSnap] ?: d.rulerSnap).let { if (it in listOf(5, 15, 45)) it else d.rulerSnap },
            autoShape = p[K.autoShape] ?: d.autoShape,
            spenEraser = p[K.spenEraser] ?: d.spenEraser,
            defPaper = p[K.defPaper]?.takeIf { it in listOf("A4", "A3", "A5", "LETTER") } ?: d.defPaper,
            defOrientation = p[K.defOrientation]?.takeIf { it in listOf("PORTRAIT", "LANDSCAPE") } ?: d.defOrientation,
            defBackground = p[K.defBackground]?.takeIf { it in listOf("BLANK", "RULED", "GRID", "DOTTED") } ?: d.defBackground,
            splash = p[K.splash] ?: d.splash,
            toolbarBottom = p[K.toolbarBottom] ?: d.toolbarBottom,
            autoBackup = p[K.autoBackup] ?: d.autoBackup,
            autoBackupDays = (p[K.autoBackupDays] ?: d.autoBackupDays).coerceIn(1, 30),
            autoBackupKeep = (p[K.autoBackupKeep] ?: d.autoBackupKeep).coerceIn(1, 30),
            lastAutoBackupAt = p[K.lastAutoBackupAt] ?: d.lastAutoBackupAt,
            pinHash = p[K.pinHash] ?: d.pinHash,
            pinSalt = p[K.pinSalt] ?: d.pinSalt,
            biometric = p[K.biometric] ?: d.biometric,
            relockSeconds = (p[K.relockSeconds] ?: d.relockSeconds).coerceIn(5, 3600),
            secureScreen = p[K.secureScreen] ?: d.secureScreen,
            updateAuto = p[K.updateAuto]?.takeIf { it in listOf("MANUAL", "OPEN", "DAILY", "WEEKLY") } ?: d.updateAuto,
            updateHour = (p[K.updateHour] ?: d.updateHour).coerceIn(0, 23),
            updateMinute = (p[K.updateMinute] ?: d.updateMinute).coerceIn(0, 59),
            updateLastCheck = p[K.updateLastCheck] ?: d.updateLastCheck,
            updateFoundCode = p[K.updateFoundCode] ?: d.updateFoundCode,
            updateFoundName = p[K.updateFoundName] ?: d.updateFoundName,
            updateFoundAt = p[K.updateFoundAt] ?: d.updateFoundAt,
            updateFoundSize = p[K.updateFoundSize] ?: d.updateFoundSize,
            updateFoundNotes = p[K.updateFoundNotes] ?: d.updateFoundNotes,
            updateFoundUrl = p[K.updateFoundUrl] ?: d.updateFoundUrl,
            updateIgnoredCode = p[K.updateIgnoredCode] ?: d.updateIgnoredCode,
        )
    }

    private fun write(v: AppPrefs, p: MutablePreferences) {
        p[K.theme] = v.theme.name
        p[K.accent] = v.accent.name
        p[K.fontScale] = v.fontScale
        p[K.menuStyle] = v.menuStyle.name
        p[K.firstDay] = v.firstDay
        p[K.dateFormat] = v.dateFormat.name
        p[K.penWidth] = v.penWidth
        p[K.penOnly] = v.penOnly
        p[K.penBrush] = v.penBrush
        p[K.penColor] = v.penColor
        p[K.recentColors] = v.recentColors
        p[K.penPresets] = v.penPresets
        p[K.stabilizer] = v.stabilizer
        p[K.eraserPartial] = v.eraserPartial
        p[K.eraserRadius] = v.eraserRadius
        p[K.rulerSnap] = v.rulerSnap
        p[K.autoShape] = v.autoShape
        p[K.spenEraser] = v.spenEraser
        p[K.defPaper] = v.defPaper
        p[K.defOrientation] = v.defOrientation
        p[K.defBackground] = v.defBackground
        p[K.splash] = v.splash
        p[K.toolbarBottom] = v.toolbarBottom
        p[K.autoBackup] = v.autoBackup
        p[K.autoBackupDays] = v.autoBackupDays
        p[K.autoBackupKeep] = v.autoBackupKeep
        p[K.lastAutoBackupAt] = v.lastAutoBackupAt
        p[K.pinHash] = v.pinHash
        p[K.pinSalt] = v.pinSalt
        p[K.biometric] = v.biometric
        p[K.relockSeconds] = v.relockSeconds
        p[K.secureScreen] = v.secureScreen
        p[K.updateAuto] = v.updateAuto
        p[K.updateHour] = v.updateHour
        p[K.updateMinute] = v.updateMinute
        p[K.updateLastCheck] = v.updateLastCheck
        p[K.updateFoundCode] = v.updateFoundCode
        p[K.updateFoundName] = v.updateFoundName
        p[K.updateFoundAt] = v.updateFoundAt
        p[K.updateFoundSize] = v.updateFoundSize
        p[K.updateFoundNotes] = v.updateFoundNotes
        p[K.updateFoundUrl] = v.updateFoundUrl
        p[K.updateIgnoredCode] = v.updateIgnoredCode
    }
}
