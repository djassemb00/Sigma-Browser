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

    private companion object {
        const val PREFS_NAME = "sigma_settings"
        const val KEY_SEARCH_ENGINE = "search_engine"
        const val KEY_THEME = "theme"
    }
}
