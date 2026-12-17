package app.sigma.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CollectionNamesTest {

    @Test
    fun `trims and collapses whitespace`() {
        assertEquals("قراءة لاحقًا", CollectionNames.normalize("  قراءة   لاحقًا  "))
        assertEquals("a b", CollectionNames.normalize("a\tb"))
    }

    @Test
    fun `blank names are rejected and long names truncated`() {
        assertNull(CollectionNames.normalize("   "))
        assertNull(CollectionNames.normalize(""))

        val long = "x".repeat(CollectionNames.MAX_LENGTH + 20)
        assertEquals(CollectionNames.MAX_LENGTH, CollectionNames.normalize(long)?.length)
    }
}
