package io.github.minhhoang2608.devcaption.data.secure

/** AES-GCM ciphertext with its IV. [toString] never prints bytes. */
class Sealed(val iv: ByteArray, val ciphertext: ByteArray) {
  override fun toString(): String = "Sealed"
}

/** Small wrapper over the Android Keystore so tests can swap in software AES-GCM. */
interface KeyCipher {
  fun encrypt(plain: ByteArray): Sealed

  /** @throws java.security.GeneralSecurityException when the data or the key is invalid. */
  fun decrypt(sealed: Sealed): ByteArray
}
