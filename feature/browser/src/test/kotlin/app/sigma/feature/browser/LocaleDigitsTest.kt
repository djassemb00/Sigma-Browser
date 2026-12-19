package app.sigma.feature.browser

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Why every count in the app is formatted with `%s` and not `%d`.
 *
 * `String.format` honours the locale of the resource bundle, and an Arabic
 * locale picks the `arab` numbering system: `%d` would print ١٥ where the rest
 * of the UI (URLs, versions, the keyboard) shows 15. Passing the number as a
 * string sidesteps the numbering system entirely, in every locale, not just
 * Arabic — so the gate in tools/a11y_audit.py (I18N-03) rejects `%d`.
 */
class LocaleDigitsTest {

    @Test
    fun `numbers formatted as strings stay latin in every locale`() {
        val locales = listOf("ar", "ar-DZ", "ar-EG", "fa-IR", "hi-IN-u-nu-deva", "fr-DZ", "en")
        locales.forEach { tag ->
            assertEquals(
                "locale $tag changed the digits",
                "15",
                String.format(Locale.forLanguageTag(tag), "%s", 15),
            )
        }
    }

    @Test
    fun `a two argument count keeps its order under arabic`() {
        val text = String.format(Locale.forLanguageTag("ar"), "%s · %s كلمة", "عنوان", 12)
        assertEquals("عنوان · 12 كلمة", text)
    }
}
