package app.noted.shared

import app.noted.shared.api.EcoleDirecteApi
import app.noted.shared.domain.Base64Codec
import app.noted.shared.model.LoginResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class EcoleDirecteApiTest {
    @Test
    fun loginOmitsNullFaAndHandlesStudentAccount() = runTest {
        var capturedLoginBody = ""
        val engine = MockEngine { request ->
            val url = request.url.toString()
            when {
                url.contains("gtk=1") -> respond(
                    content = "{}",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.SetCookie, "gtk=test-gtk-123; Path=/"),
                )

                url.contains("login.awp") -> {
                    capturedLoginBody = request.body.toByteArray().decodeToString()
                    respond(
                        content = """
                            {
                              "code": 200,
                              "token": "tok-abc",
                              "data": {
                                "accounts": [
                                  {
                                    "id": 42,
                                    "typeCompte": "E",
                                    "prenom": "Camille",
                                    "nom": "Martin",
                                    "nomEtablissement": "Collège Test",
                                    "profile": {
                                      "classe": { "id": 1, "code": "4B", "libelle": "4ème B" }
                                    }
                                  }
                                ]
                              }
                            }
                        """.trimIndent(),
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }

                else -> respond("{}", HttpStatusCode.NotFound)
            }
        }

        val api = EcoleDirecteApi(httpClient = HttpClient(engine))
        val result = api.login("camille.martin", "secret")

        val auth = assertIs<LoginResult.Authenticated>(result)
        assertEquals("tok-abc", auth.token)
        assertEquals(1, auth.students.size)
        assertEquals("Camille", auth.students.first().firstName)
        assertFalse(capturedLoginBody.contains("%22fa%22%3Anull"), "fa:null should not be sent")
    }

    @Test
    fun loginHandlesParentAccountWithMultipleChildren() = runTest {
        val engine = MockEngine { request ->
            if (request.url.toString().contains("gtk=1")) {
                respond("{}", headers = headersOf(HttpHeaders.SetCookie, "gtk=abc; Path=/"))
            } else {
                respond(
                    content = """
                        {
                          "code": 200,
                          "token": "tok-parent",
                          "data": {
                            "accounts": [
                              {
                                "id": 100,
                                "typeCompte": "1",
                                "nomEtablissement": "Collège Jules Verne",
                                "profile": {
                                  "eleves": [
                                    { "id": 1, "prenom": "Camille", "nom": "Martin", "classe": { "libelle": "4ème B" } },
                                    { "id": 2, "prenom": "Lucas", "nom": "Martin", "classe": { "libelle": "6ème A" } }
                                  ]
                                }
                              }
                            ]
                          }
                        }
                    """.trimIndent(),
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }

        val api = EcoleDirecteApi(httpClient = HttpClient(engine))
        val result = api.login("parent.martin", "secret")

        val auth = assertIs<LoginResult.Authenticated>(result)
        assertEquals(2, auth.students.size)
        assertEquals("Lucas", auth.students[1].firstName)
    }

    @Test
    fun loginHandlesDoubleAuthChallengeAndSubmission() = runTest {
        val questionEncoded = Base64Codec.encodeUtf8("Quelle est l'année de naissance ?")
        val p1 = Base64Codec.encodeUtf8("2011")
        val p2 = Base64Codec.encodeUtf8("2012")
        val engine = MockEngine { request ->
            val url = request.url.toString()
            when {
                url.contains("gtk=1") -> respond("{}", headers = headersOf(HttpHeaders.SetCookie, "gtk=xyz; Path=/"))
                url.contains("login.awp") -> respond(
                    content = """{"code":250,"token":"temp-tok","data":{}}""",
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                url.contains("doubleauth.awp?verbe=get") -> respond(
                    content = """{"code":200,"token":"temp-tok","data":{"question":"$questionEncoded","propositions":["$p1","$p2"]}}""",
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                url.contains("doubleauth.awp?verbe=post") -> respond(
                    content = """{"code":200,"token":"temp-tok","data":{"cn":"cn-ok","cv":"cv-ok"}}""",
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                else -> respond("{}", HttpStatusCode.NotFound)
            }
        }

        val api = EcoleDirecteApi(httpClient = HttpClient(engine))
        val loginRes = api.login("eleve", "mdp")
        val challenge = assertIs<LoginResult.RequiresDoubleAuth>(loginRes)
        assertEquals("temp-tok", challenge.sessionToken)
        assertEquals("Quelle est l'année de naissance ?", challenge.challenge.question)
        assertEquals(listOf("2011", "2012"), challenge.challenge.propositions)

        val tokens = api.submitDoubleAuthAnswer("temp-tok", "2012")
        assertEquals("cn-ok", tokens.cn)
        assertEquals("cv-ok", tokens.cv)
    }

    @Test
    fun loginMaps505And517ErrorMessages() = runTest {
        val engine = MockEngine { request ->
            val url = request.url.toString()
            when {
                url.contains("gtk=1") -> respond("{}", headers = headersOf(HttpHeaders.SetCookie, "GTK=xyz; Path=/"))
                else -> respond(
                    content = """{"code":517,"message":"","data":[]}""",
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }
        val api = EcoleDirecteApi(httpClient = HttpClient(engine))
        val res = api.login("x", "y")
        val fail = assertIs<LoginResult.Failure>(res)
        assertEquals(517, fail.code)
        assertTrue(fail.message.contains("517"))
    }
}
