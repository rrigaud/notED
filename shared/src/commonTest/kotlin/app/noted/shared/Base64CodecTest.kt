package app.noted.shared

import app.noted.shared.domain.Base64Codec
import kotlin.test.Test
import kotlin.test.assertEquals

class Base64CodecTest {
    @Test
    fun roundTripsFrenchAccentedText() {
        val question = "Quelle est l'année de naissance de l'élève ?"
        val encoded = Base64Codec.encodeUtf8(question)
        assertEquals(question, Base64Codec.decodeUtf8(encoded))
    }

    @Test
    fun handlesEmptyInput() {
        assertEquals("", Base64Codec.decodeUtf8("  "))
    }
}
