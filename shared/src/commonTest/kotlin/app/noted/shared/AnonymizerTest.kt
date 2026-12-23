package app.noted.shared

import app.noted.shared.domain.Anonymizer
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnonymizerTest {
    @Test
    fun masksPersonalInformationWhileKeepingGrades() {
        val raw = """
            {
              "code": 200,
              "token": "secret-session-token",
              "data": {
                "idEleve": 123456,
                "nom": "Dupont",
                "prenom": "Léa",
                "notes": [
                  {
                    "valeur": "15,5",
                    "noteSur": "20",
                    "commentaire": "Très bien Léa !"
                  }
                ]
              }
            }
        """.trimIndent()

        val anonymized = Anonymizer.anonymizeNotesJson(
            rawJson = raw,
            studentIdToMask = 123456L,
            knownNames = listOf("Dupont", "Léa"),
        )

        assertFalse(anonymized.contains("secret-session-token"))
        assertFalse(anonymized.contains("123456"))
        assertFalse(anonymized.contains("Dupont"))
        assertFalse(anonymized.contains("Léa"))
        assertTrue(anonymized.contains("15,5"))
    }
}
