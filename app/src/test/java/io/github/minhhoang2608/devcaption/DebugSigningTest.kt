package io.github.minhhoang2608.devcaption

import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.X509Certificate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DebugSigningTest {
  private fun keyStore(): KeyStore {
    val path = checkNotNull(System.getProperty("debug.keystore")) { "debug.keystore not set" }
    return KeyStore.getInstance("PKCS12").apply {
      File(path).inputStream().use { load(it, "android".toCharArray()) }
    }
  }

  @Test
  fun committedKeystoreHasPinnedCertificate() {
    val cert = keyStore().getCertificate("androiddebugkey") as X509Certificate
    val sha256 =
      MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString("") {
        "%02X".format(it)
      }
    assertEquals(PINNED_SHA256, sha256)
  }

  @Test
  fun keystoreHasOnlyDebugEntry() {
    val store = keyStore()
    assertEquals(listOf("androiddebugkey"), store.aliases().toList())
    val cert = store.getCertificate("androiddebugkey") as X509Certificate
    assertTrue(cert.subjectX500Principal.name.contains("CN=Android Debug"))
  }

  private companion object {
    const val PINNED_SHA256 = "FF44010685ECFF4611ABB6253622BC78E50A28BE2076AD61A4966EF3EF3F4271"
  }
}
