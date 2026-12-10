package io.github.minhhoang2608.devcaption.data.secure

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

/** Software AES-GCM replacing the Android Keystore on the JVM. */
class SoftwareAesGcmCipher : KeyCipher {
  private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

  override fun encrypt(plain: ByteArray): Sealed {
    val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
    val c = Cipher.getInstance("AES/GCM/NoPadding")
    c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
    return Sealed(iv, c.doFinal(plain))
  }

  override fun decrypt(sealed: Sealed): ByteArray {
    val c = Cipher.getInstance("AES/GCM/NoPadding")
    c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed.iv))
    return c.doFinal(sealed.ciphertext)
  }
}
