package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.data.openrouter.OpenRouterTranslateEngine
import io.github.minhhoang2608.devcaption.data.openrouter.openRouterClient
import java.io.File
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** End to end: settings + glossary → TextPromptInputs → OpenRouter request body. */
class TextPromptPipelineTest {
  private lateinit var server: MockWebServer
  private val settings = FakeSettingsRepository()
  private val glossary = FakeGlossaryRepository()
  private lateinit var engine: TranslateEngine

  @BeforeEach
  fun setUp() = runTest {
    server =
      MockWebServer().also {
        // Echo the masked user text so every placeholder survives the round trip.
        it.dispatcher =
          object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
              val body = Json.parseToJsonElement(request.body.clone().readUtf8()).jsonObject
              val user =
                body["messages"]!!.jsonArray[1].jsonObject["content"]!!.jsonPrimitive.content
              val reply = buildJsonObject { put("content", user) }
              return MockResponse().setBody("""{"choices":[{"message":$reply}]}""")
            }
          }
        it.start()
      }
    for (e in glossary.all()) glossary.delete(e)
    val inputs = TextPromptInputs(settings, glossary)
    engine =
      ProtectedTranslateEngine(
        OpenRouterTranslateEngine(
          openRouterClient(),
          InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "sk-test-key")),
          settings,
          baseUrl = server.url("/"),
          keepTerms = inputs::keepTerms,
          glossaryLines = inputs::glossaryLines,
        )
      )
  }

  @AfterEach fun tearDown() = server.shutdown()

  private suspend fun translate(
    text: String,
    direction: Direction = Direction.EN_VI,
  ): List<String> {
    engine.translate(text, direction)
    val body = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
    return body["messages"]!!.jsonArray.map { it.jsonObject["content"]!!.jsonPrimitive.content }
  }

  private fun golden(name: String) =
    Json.parseToJsonElement(File("../tests/golden/prompt/$name").readText())
      .jsonObject["expected"]!!
      .jsonObject

  @Test
  fun keepTermsGoldenMatchesRequest() = runTest {
    glossary.add(GlossaryEntry(term = "deploy", translation = "", keepEnglish = true))
    glossary.add(GlossaryEntry(term = "requirement", translation = "yêu cầu"))
    val (system, user) = translate("Please deploy `x` and update the requirement.")
    val expected = golden("text-en-vi-keep-terms.json")
    assertEquals(expected["system"]!!.jsonPrimitive.content, system)
    assertEquals(expected["user"]!!.jsonPrimitive.content, user)
  }

  @Test
  fun keepTermsOnUsesKeepEnglishRuleAndKeepLine() = runTest {
    glossary.add(GlossaryEntry(term = "deploy", translation = "", keepEnglish = true))
    val (system) = translate("We need to rollback the deploy before the merge.")
    assertTrue(
      system.contains(
        "2. Giữ tiếng Anh các thuật ngữ IT phổ biến (deploy, merge, pull request...)."
      )
    )
    assertTrue(system.contains("- deploy → giữ nguyên"))
  }

  @Test
  fun keepTermsOffChangesRuleButKeepsGlossaryLine() = runTest {
    settings.setKeepTerms(false)
    glossary.add(GlossaryEntry(term = "deploy", translation = "", keepEnglish = true))
    val (system) = translate("We need to rollback the deploy.")
    assertFalse(system.contains("2. Giữ tiếng Anh các thuật ngữ IT phổ biến"))
    assertTrue(system.contains("2. Dịch các thuật ngữ IT phổ biến"))
    assertTrue(system.contains("- deploy → giữ nguyên"))
  }

  @Test
  fun settingIsReadPerCall() = runTest {
    assertTrue(translate("Hello there.")[0].contains("2. Giữ tiếng Anh"))
    settings.setKeepTerms(false)
    assertTrue(translate("Hello there.")[0].contains("2. Dịch các thuật ngữ"))
    settings.setKeepTerms(true)
    assertTrue(translate("Hello there.")[0].contains("2. Giữ tiếng Anh"))
  }

  @Test
  fun viEnWithEmptyGlossaryMatchesGolden() = runTest {
    settings.setKeepTerms(false)
    val expected = golden("text-vi-en-translate-terms-no-glossary.json")
    val (system, user) = translate("Triển khai `x` lên staging.", Direction.VI_EN)
    assertEquals(expected["system"]!!.jsonPrimitive.content, system)
    assertEquals(expected["user"]!!.jsonPrimitive.content, user)
  }

  @Test
  fun repeatedTermListedOnce() = runTest {
    glossary.add(GlossaryEntry(term = "deploy", translation = "triển khai"))
    val system = translate("deploy, deploy and deploy again")[0]
    assertEquals(1, system.lines().count { it.startsWith("- deploy") })
  }

  @Test
  fun longestTermWinsAndComesFirst() = runTest {
    glossary.add(GlossaryEntry(term = "pull", translation = "kéo"))
    glossary.add(GlossaryEntry(term = "pull request", translation = "yêu cầu hợp nhất"))
    val lines = translate("Open a pull request now.")[0].lines().filter { it.startsWith("- ") }
    assertEquals(listOf("- pull request → yêu cầu hợp nhất"), lines)
  }

  @Test
  fun termsOnlyInsideProtectedSegmentsAreNotListed() = runTest {
    glossary.add(GlossaryEntry(term = "deploy", translation = "triển khai"))
    val text = "Run `deploy.sh`, see https://example.com/deploy or:\n```\ndeploy now\n```\nThanks."
    val system = translate(text)[0]
    assertFalse(system.lines().any { it.startsWith("- deploy") })
  }
}
