package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

enum class ReadinessKind {
  MIC,
  SPEECH,
  TRANSLATE,
}

/** Why a row is not ready. The UI maps it to a short Vietnamese text. */
enum class ReadinessReason {
  MIC_PERMISSION_MISSING,
  KEY_MISSING,
  DAILY_CAP_REACHED,
  OUT_OF_CREDIT,
}

/** Where tapping a row that is not ready leads. */
sealed interface ReadinessFix {
  data object MicPermission : ReadinessFix

  /** The key of [service] in Cài đặt, where the daily cap is edited too. */
  data class KeyScreen(val service: KeyService) : ReadinessFix
}

/** One row on Trực tiếp before listening. [reason] and [fixTarget] are null when [ready]. */
data class ReadinessRow(
  val kind: ReadinessKind,
  val ready: Boolean,
  val reason: ReadinessReason?,
  val fixTarget: ReadinessFix?,
  /** The service the row stands for (it names the speech row); null for the microphone. */
  val service: KeyService?,
)

/** Says whether a live session can start, from local data only: it never calls the network. */
interface ReadinessChecker {
  /** Always the three kinds, in the order of [ReadinessKind]. */
  val rows: Flow<List<ReadinessRow>>

  /**
   * Reads everything again. The microphone permission, the saved keys and the usage have no change
   * signal, so call this when the screen comes back to the front.
   */
  fun refresh()
}

/** Everything the rows depend on. */
data class ReadinessInput(
  val micGranted: Boolean = true,
  val speechSource: SpeechSource = SpeechSource.AUTO,
  val savedKeys: Set<KeyService> = KeyService.entries.toSet(),
  /** LLM calls left today under the daily cap. */
  val remainingCalls: Int = AppSettings().dailyCap,
)

/** The pure rule shared by every [ReadinessChecker]. */
fun readinessRows(input: ReadinessInput): List<ReadinessRow> {
  val speech =
    if (input.speechSource == SpeechSource.SONIOX) KeyService.SONIOX else KeyService.DEEPGRAM
  return listOf(
    row(
      ReadinessKind.MIC,
      ReadinessReason.MIC_PERMISSION_MISSING.takeUnless { input.micGranted },
      ReadinessFix.MicPermission,
      service = null,
    ),
    row(
      ReadinessKind.SPEECH,
      ReadinessReason.KEY_MISSING.takeUnless { speech in input.savedKeys },
      ReadinessFix.KeyScreen(speech),
      speech,
    ),
    row(
      ReadinessKind.TRANSLATE,
      when {
        KeyService.OPENROUTER !in input.savedKeys -> ReadinessReason.KEY_MISSING
        input.remainingCalls <= 0 -> ReadinessReason.DAILY_CAP_REACHED
        else -> null
      },
      ReadinessFix.KeyScreen(KeyService.OPENROUTER),
      KeyService.OPENROUTER,
    ),
  )
}

private fun row(
  kind: ReadinessKind,
  reason: ReadinessReason?,
  fix: ReadinessFix,
  service: KeyService?,
) = ReadinessRow(kind, reason == null, reason, fix.takeIf { reason != null }, service)

/** Tells whether the app may record audio. */
fun interface MicPermission {
  fun isGranted(): Boolean
}

/** Reads the permission, the presence of the saved keys, the settings and the usage counter. */
class RealReadinessChecker(
  private val micPermission: MicPermission,
  private val keyStore: KeyStore,
  private val settings: SettingsRepository,
  private val usageCounter: UsageCounter,
  private val clock: Clock,
) : ReadinessChecker {
  private val refreshes = MutableStateFlow(0)

  override val rows: Flow<List<ReadinessRow>> =
    combine(settings.settings, refreshes) { s, _ -> s }
      .map { s ->
        readinessRows(
          ReadinessInput(
            micGranted = micPermission.isGranted(),
            speechSource = s.speechSource,
            savedKeys = KeyService.entries.filter { keyStore.hasKey(it) }.toSet(),
            remainingCalls = usageCounter.usage(clock.instant()).remaining,
          )
        )
      }
      .distinctUntilChanged()

  override fun refresh() = refreshes.update { it + 1 }
}

/**
 * Marks the speech row "Hết credit" while [error] says the engine of that row ran out of credit.
 * Rows that are already not ready, other causes and a null [error] stay as they are.
 */
fun List<ReadinessRow>.withSpeechError(error: SpeechUnavailable?): List<ReadinessRow> {
  if (error == null || error.cause != SpeechUnavailableCause.OutOfCredit) return this
  val service =
    when (error.engine) {
      ActiveSpeechEngine.DEEPGRAM -> KeyService.DEEPGRAM
      ActiveSpeechEngine.SONIOX -> KeyService.SONIOX
    }
  return map {
    if (it.kind == ReadinessKind.SPEECH && it.ready && it.service == service) {
      it.copy(
        ready = false,
        reason = ReadinessReason.OUT_OF_CREDIT,
        fixTarget = ReadinessFix.KeyScreen(service),
      )
    } else it
  }
}
