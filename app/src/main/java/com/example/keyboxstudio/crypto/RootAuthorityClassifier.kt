package com.example.keyboxstudio.crypto

import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.PublicKey
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.X509EncodedKeySpec

enum class RootAuthority(val code: String, val displayName: String) {
    GOOGLE("google", "Google Hardware"),
    AOSP("aosp", "AOSP Software"),
    KNOX("knox", "Samsung Knox"),
    UNKNOWN("unknown", "Unknown Root"),
    NONE("none", "Empty Chain")
}

class RootAuthorityClassifier {

    private val googleKeys: List<PublicKey> by lazy {
        listOfNotNull(
            spkiToKey(GOOGLE_ROOT_RSA_SPKI),
            certToKey(GOOGLE_ROOT_EC_PEM)
        )
    }

    private val aospKeys: List<PublicKey> by lazy {
        listOfNotNull(
            spkiToKey(AOSP_ROOT_EC_SPKI),
            spkiToKey(AOSP_ROOT_RSA_SPKI)
        )
    }

    private val knoxKeys: List<PublicKey> by lazy {
        listOfNotNull(
            spkiToKey(KNOX_SAKV1_SPKI),
            spkiToKey(KNOX_SAKV2_SPKI),
            spkiToKey(KNOX_SAKMV1_SPKI)
        )
    }

    fun classify(chain: List<X509Certificate>): RootAuthority {
        val topCert = chain.lastOrNull() ?: return RootAuthority.NONE

        if (matchesAny(topCert, googleKeys)) return RootAuthority.GOOGLE
        if (matchesAny(topCert, aospKeys)) return RootAuthority.AOSP
        if (matchesAny(topCert, knoxKeys)) return RootAuthority.KNOX

        if (signedByAny(topCert, googleKeys)) return RootAuthority.GOOGLE
        if (signedByAny(topCert, aospKeys)) return RootAuthority.AOSP
        if (signedByAny(topCert, knoxKeys)) return RootAuthority.KNOX

        return RootAuthority.UNKNOWN
    }

    private fun matchesAny(cert: X509Certificate, anchors: List<PublicKey>): Boolean {
        val encoded = cert.publicKey.encoded
        return anchors.any { it.encoded.contentEquals(encoded) }
    }

    private fun signedByAny(cert: X509Certificate, anchors: List<PublicKey>): Boolean {
        return anchors.any { key ->
            try {
                cert.verify(key)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun spkiToKey(base64Spki: String): PublicKey? {
        if (base64Spki.isBlank()) return null
        return try {
            val der = Base64.decode(base64Spki.trim(), Base64.DEFAULT)
            val spec = X509EncodedKeySpec(der)
            for (alg in listOf("EC", "RSA")) {
                try {
                    return KeyFactory.getInstance(alg).generatePublic(spec)
                } catch (_: Exception) {
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun certToKey(pemCert: String): PublicKey? {
        if (pemCert.isBlank()) return null
        return try {
            val cf = CertificateFactory.getInstance("X.509")
            pemCert.byteInputStream(StandardCharsets.UTF_8).use { stream ->
                cf.generateCertificate(stream)?.publicKey
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val GOOGLE_ROOT_RSA_SPKI = ""
        private const val GOOGLE_ROOT_EC_PEM = ""
        private const val AOSP_ROOT_EC_SPKI = ""
        private const val AOSP_ROOT_RSA_SPKI =
            "MIGfMA0GCSqGSIb3DH9W9S6mSSBsGeiSstgsGdiREZupQbZf9C/VDoLmt5TRdSMfd5tjkWP/96r/C3JHTsAsQ+wzfNes7UA+jCigZtX3hwszl94OuE4TQKuvpSe/lWmgMdsGUmX4RFlXYfC78hdLt0GAZMAoDo9Sd47b0ke2RekZyOmLw9vCkT/X11DEHTVm+Vfkl5YLCazOkjWFmwIDAQAB"
        private const val KNOX_SAKV1_SPKI = ""
        private const val KNOX_SAKV2_SPKI = ""
        private const val KNOX_SAKMV1_SPKI = ""
    }
}
