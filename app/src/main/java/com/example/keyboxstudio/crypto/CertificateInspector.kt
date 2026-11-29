package com.example.keyboxstudio.crypto

import com.example.keyboxstudio.model.CertificateDetail
import com.example.keyboxstudio.model.ChainInspectionResult
import com.example.keyboxstudio.model.KeyEntry
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.util.Date

class CertificateInspector(
    private val authorityClassifier: RootAuthorityClassifier = RootAuthorityClassifier()
) {

    fun inspect(entry: KeyEntry, referenceDate: Date = Date()): ChainInspectionResult {
        val chain = entry.certificates
        val authority = authorityClassifier.classify(chain)

        if (chain.isEmpty()) {
            return ChainInspectionResult(
                algorithm = entry.algorithm,
                rootAuthority = authority,
                isChainIntact = false,
                hasExpiredCert = false,
                certificates = emptyList()
            )
        }

        var allLinksValid = true
        var anyExpired = false

        val details = chain.mapIndexed { index, cert ->
            val isValidNow = isValidAt(cert, referenceDate)
            if (!isValidNow) anyExpired = true

            val verifiedByIssuer: Boolean? = if (index < chain.lastIndex) {
                val issuerCert = chain[index + 1]
                verifySignature(child = cert, issuer = issuerCert).also { ok ->
                    if (!ok) allLinksValid = false
                }
            } else {
                null
            }

            CertificateDetail(
                index = index,
                subject = cert.subjectX500Principal.name,
                issuer = cert.issuerX500Principal.name,
                serialNumberHex = cert.serialNumber.toString(16).uppercase(),
                notBefore = cert.notBefore,
                notAfter = cert.notAfter,
                isCurrentlyValid = isValidNow,
                publicKeyAlgorithm = cert.publicKey.algorithm,
                sha256Fingerprint = sha256Hex(cert.encoded),
                signatureVerifiedByNext = verifiedByIssuer
            )
        }

        return ChainInspectionResult(
            algorithm = entry.algorithm,
            rootAuthority = authority,
            isChainIntact = allLinksValid,
            hasExpiredCert = anyExpired,
            certificates = details
        )
    }

    private fun isValidAt(cert: X509Certificate, date: Date): Boolean {
        return try {
            cert.checkValidity(date)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun verifySignature(child: X509Certificate, issuer: X509Certificate): Boolean {
        return try {
            if (child.issuerX500Principal != issuer.subjectX500Principal) return false
            child.verify(issuer.publicKey)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString(":") { "%02X".format(it) }
    }
}