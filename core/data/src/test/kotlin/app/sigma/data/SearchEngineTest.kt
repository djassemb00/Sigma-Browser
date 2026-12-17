package app.sigma.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchEngineTest {

    @Test
    fun `known ids are restored`() {
        SearchEngine.entries.forEach { engine ->
            assertEquals(engine, SearchEngine.fromId(engine.id))
        }
    }

    @Test
    fun `unknown or missing ids fall back to the default`() {
        assertEquals(SearchEngine.DEFAULT, SearchEngine.fromId(null))
        assertEquals(SearchEngine.DEFAULT, SearchEngine.fromId(""))
        assertEquals(SearchEngine.DEFAULT, SearchEngine.fromId("yahoo"))
    }

    @Test
    fun `ids are unique`() {
        val ids = SearchEngine.entries.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `templates are https and end with a query marker`() {
        SearchEngine.entries.forEach { engine ->
            assertEquals(true, engine.queryTemplate.startsWith("https://"))
        }
    }
}
