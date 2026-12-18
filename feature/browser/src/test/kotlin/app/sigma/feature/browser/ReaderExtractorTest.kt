package app.sigma.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reader mode refuses more often than it accepts, and that is the point: showing
 * a page of menu labels as an "article" is worse than showing nothing.
 */
class ReaderExtractorTest {

    @Test
    fun `empty transport means no article`() {
        assertNull(ReaderExtractor.parse(null))
        assertNull(ReaderExtractor.parse(""))
        assertNull(ReaderExtractor.parse("   \n  "))
    }

    @Test
    fun `a title with a single paragraph is not an article`() {
        assertNull(ReaderExtractor.parse("عنوان\n\nفقرة واحدة فقط طويلة بما يكفي لتكون نصًا."))
    }

    @Test
    fun `title and two paragraphs are accepted`() {
        val raw = "كيف يعمل المتصفح\n\nالفقرة الأولى تشرح المحرك.\n\nالفقرة الثانية تشرح التخطيط."

        val article = ReaderExtractor.parse(raw)

        assertNotNull(article)
        assertEquals("كيف يعمل المتصفح", article!!.title)
        assertEquals(2, article.paragraphs.size)
        assertEquals("الفقرة الأولى تشرح المحرك.", article.paragraphs.first())
    }

    @Test
    fun `blank lines inside the transport are dropped`() {
        val raw = "عنوان\n\n\n\nالفقرة الأولى.\n\n   \n\nالفقرة الثانية."

        val article = ReaderExtractor.parse(raw)!!

        assertEquals(listOf("الفقرة الأولى.", "الفقرة الثانية."), article.paragraphs)
    }

    @Test
    fun `word count follows the paragraphs`() {
        val article = ReaderExtractor.parse("عنوان\n\nكلمة كلمة كلمة\n\nأخرى")!!

        // "كلمة كلمة كلمة" = 3, "أخرى" = 1
        assertEquals(4, article.wordCount)
    }

    @Test
    fun `content beyond the cap is never returned`() {
        val raw = "عنوان\n\n" + (1..500).joinToString("\n\n") { "ب".repeat(500) }

        val article = ReaderExtractor.parse(raw)

        // Either it is rejected, or it is truncated — never the whole payload.
        if (article != null) {
            val kept = article.paragraphs.joinToString("\n\n").length
            assertTrue(kept <= ReaderExtractor.MAX_CHARS)
        }
    }

    @Test
    fun `single newline transport is accepted`() {
        val article = ReaderExtractor.parse("عنوان\nالفقرة الأولى هنا.\nالفقرة الثانية هنا.")

        assertNotNull(article)
        assertEquals("عنوان", article!!.title)
        assertEquals(listOf("الفقرة الأولى هنا.", "الفقرة الثانية هنا."), article.paragraphs)
    }

    @Test
    fun `markdown noise is stripped`() {
        val article = ReaderExtractor.parse("# عنوان\n\n**نص** مؤكد\n\nفقرة أخرى")

        assertEquals("عنوان", article!!.title)
        assertEquals("نص مؤكد", article.paragraphs.first())
    }
}
