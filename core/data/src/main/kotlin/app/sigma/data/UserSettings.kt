package app.sigma.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Search engines are proper nouns, so they are not translated. The template is
 * a plain prefix; the query is percent-encoded by UrlParser.
 */
enum class SearchEngine(
    val id: String,
    val displayName: String,
    val queryTemplate: String,
) {
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q="),
    GOOGLE("google", "Google", "https://www.google.com/search?q="),
    BING("bing", "Bing", "https://www.bing.com/search?q="),
    STARTPAGE("startpage", "Startpage", "https://www.startpage.com/sp/search?query="),
    BRAVE("brave", "Brave Search", "https://search.brave.com/search?q="),
    ECOSIA("ecosia", "Ecosia", "https://www.ecosia.org/search?q="),
    ;

    companion object {
        val DEFAULT = DUCKDUCKGO

        fun fromId(id: String?): SearchEngine =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

enum class ThemeMode(val id: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    ;

    companion object {
        val DEFAULT = SYSTEM

        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/**
 * Data-saver rules, kept pure so the decisions are testable on the JVM.
 *
 * Honest scope: GeckoView 150 has no API to stop image loads, so "images off"
 * applies to the system WebView engine (lite). Favicon fetching is ours, so it
 * is switched off on both engines — a tab sheet full of icons is a surprising
 * amount of traffic on a metered connection.
 */
object DataSaver {

    const val DEFAULT_ENABLED = false

    fun fromStored(stored: Boolean?): Boolean = stored ?: DEFAULT_ENABLED

    /** WebView-level image blocking. */
    fun imagesEnabled(enabled: Boolean): Boolean = !enabled

    /** Whether we may open sockets to fetch site icons. */
    fun faviconsEnabled(enabled: Boolean): Boolean = !enabled
}

/**
 * The bundled ad blocker is on by default, and the user can turn it off for a
 * site that breaks. Pure helpers so the rules are testable without a Context.
 */
object AdBlocking {

    const val DEFAULT_ENABLED = true

    fun fromStored(stored: Boolean?): Boolean = stored ?: DEFAULT_ENABLED

    /** What the engine should actually do right now. */
    fun isActive(supported: Boolean, stored: Boolean): Boolean = supported && stored
}

/** Preferences backed by SharedPreferences, exposed as flows for Compose. */
class UserSettings(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _searchEngine = MutableStateFlow(SearchEngine.fromId(prefs.getString(KEY_SEARCH_ENGINE, null)))
    val searchEngine: StateFlow<SearchEngine> = _searchEngine.asStateFlow()

    fun setSearchEngine(engine: SearchEngine) {
        prefs.edit().putString(KEY_SEARCH_ENGINE, engine.id).apply()
        _searchEngine.value = engine
    }

    private val _theme = MutableStateFlow(ThemeMode.fromId(prefs.getString(KEY_THEME, null)))
    val theme: StateFlow<ThemeMode> = _theme.asStateFlow()

    fun setTheme(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.id).apply()
        _theme.value = mode
    }

    private val _dataSaver = MutableStateFlow(
        DataSaver.fromStored(
            if (prefs.contains(KEY_DATA_SAVER)) prefs.getBoolean(KEY_DATA_SAVER, false) else null,
        ),
    )
    val dataSaver: StateFlow<Boolean> = _dataSaver.asStateFlow()

    fun setDataSaver(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DATA_SAVER, enabled).apply()
        _dataSaver.value = enabled
    }

    private val _adBlocking = MutableStateFlow(
        AdBlocking.fromStored(
            if (prefs.contains(KEY_AD_BLOCKING)) prefs.getBoolean(KEY_AD_BLOCKING, true) else null,
        ),
    )
    val adBlocking: StateFlow<Boolean> = _adBlocking.asStateFlow()

    fun setAdBlocking(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AD_BLOCKING, enabled).apply()
        _adBlocking.value = enabled
    }

    private companion object {
        const val PREFS_NAME = "sigma_settings"
        const val KEY_SEARCH_ENGINE = "search_engine"
        const val KEY_THEME = "theme"
        const val KEY_DATA_SAVER = "data_saver"
        const val KEY_AD_BLOCKING = "ad_blocking"
    }
}
