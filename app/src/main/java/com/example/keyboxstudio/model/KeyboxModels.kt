package com.example.keyboxstudio.model

import com.example.keyboxstudio.crypto.RootAuthority
import java.security.cert.X509Certificate
import java.util.Date

data class ParsedKeybox(
    val deviceId: String?,
    val keys: List<KeyEntry>
)

data class KeyEntry(
    val algorithm: String,
    val hasPrivateKey: Boolean,
    val certificates: List<X509Certificate>
)

data class CertificateDetail(
    val index: Int,
    val subject: String,
    val issuer: String,
    val serialNumberHex: String,
    val notBefore: Date,
    val notAfter: Date,
    val isCurrentlyValid: Boolean,
    val publicKeyAlgorithm: String,
    val sha256Fingerprint: String,
    val signatureVerifiedByNext: Boolean?
)

data class ChainInspectionResult(
    val algorithm: String,
    val rootAuthority: RootAuthority,
    val isChainIntact: Boolean,
    val hasExpiredCert: Boolean,
    val certificates: List<CertificateDetail>
)