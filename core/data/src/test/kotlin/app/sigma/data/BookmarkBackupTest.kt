package app.sigma.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkBackupTest {

    private fun entry(url: String, title: String) = BookmarkEntry(
        id = url,
        url = url,
        title = title,
        createdAt = 1_700_000_000_000L,
    )

    @Test
    fun roundTripsEscapedBookmarks() {
        val original = entry("https://example.com/?a=1&b=2", "Example & co \"quoted\"")

        val parsed = BookmarkBackup.parse(BookmarkBackup.toHtml(listOf(original)))

        assertEquals(listOf("https://example.com/?a=1&b=2" to "Example & co \"quoted\""), parsed)
    }

    @Test
    fun keepsArabicTitles() {
        val parsed = BookmarkBackup.parse(
            BookmarkBackup.toHtml(listOf(entry("https://ar.wikipedia.org", "ويكيبيديا العربية"))),
        )

        assertEquals("ويكيبيديا العربية", parsed.single().second)
    }

    @Test
    fun ignoresNonHttpLinksAndDuplicates() {
        val html = """
            <DL><p>
            <DT><A HREF="javascript:alert(1)">bad</A>
            <DT><A HREF="https://a.example">A</A>
            <DT><A HREF="https://a.example">A again</A>
            <DT><A HREF="place:sort=8">internal</A>
            </DL><p>
        """.trimIndent()

        val parsed = BookmarkBackup.parse(html)

        assertEquals(listOf("https://a.example" to "A"), parsed)
        assertTrue(parsed.none { it.first.startsWith("javascript:") })
    }
}
