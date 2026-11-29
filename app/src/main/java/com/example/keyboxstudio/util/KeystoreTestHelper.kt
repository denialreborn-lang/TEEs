package com.example.keyboxstudio.util

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import com.example.keyboxstudio.crypto.AttestationExtensionParser
import com.example.keyboxstudio.crypto.CertificateInspector
import com.example.keyboxstudio.model.AttestationExtensionInfo
import com.example.keyboxstudio.model.ChainInspectionResult
import com.example.keyboxstudio.model.KeyEntry
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec

data class DeviceAttestationTestResult(
    val algorithm: String,
    val usedStrongBox: Boolean,
    val chainResult: ChainInspectionResult,
    val attestationInfo: AttestationExtensionInfo?,
    val rawCertificates: List<X509Certificate>
)

class KeystoreTestHelper(
    private val certificateInspector: CertificateInspector = CertificateInspector(),
    private val attestationParser: AttestationExtensionParser = AttestationExtensionParser()
) {
    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TEST_ALIAS_PREFIX = "keybox_studio_test_"
    }

    fun runDeviceAttestationTest(
        useEcdsa: Boolean = true,
        preferStrongBox: Boolean = false
    ): Result<DeviceAttestationTestResult> = runCatching {
        val alias = TEST_ALIAS_PREFIX + System.currentTimeMillis()
        val challenge = ByteArray(32).apply { SecureRandom().nextBytes(this) }
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

        try {
            val actuallyUsedStrongBox = generateAttestedKeyPair(
                alias = alias,
                challenge = challenge,
                useEcdsa = useEcdsa,
                preferStrongBox = preferStrongBox
            )

            val certChain = keyStore.getCertificateChain(alias)
                ?.mapNotNull { it as? X509Certificate }
                ?: throw IllegalStateException("Rantai sertifikat attestation tidak dikembalikan oleh Keystore.")

            val algorithmLabel = if (useEcdsa) "ecdsa" else "rsa"
            val entry = KeyEntry(
                algorithm = algorithmLabel,
                hasPrivateKey = true,
                certificates = certChain
            )

            val chainResult = certificateInspector.inspect(entry)
            val attestationInfo = certChain.firstOrNull()?.let { leaf ->
                attestationParser.parse(leaf)
            }

            DeviceAttestationTestResult(
                algorithm = algorithmLabel,
                usedStrongBox = actuallyUsedStrongBox,
                chainResult = chainResult,
                attestationInfo = attestationInfo,
                rawCertificates = certChain
            )
        } finally {
            if (keyStore.containsAlias(alias)) {
                keyStore.deleteEntry(alias)
            }
        }
    }

    private fun generateAttestedKeyPair(
        alias: String,
        challenge: ByteArray,
        useEcdsa: Boolean,
        preferStrongBox: Boolean
    ): Boolean {
        val algorithm = if (useEcdsa) KeyProperties.KEY_ALGORITHM_EC else KeyProperties.KEY_ALGORITHM_RSA
        val canTryStrongBox = preferStrongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

        if (canTryStrongBox) {
            try {
                buildAndGenerate(alias, algorithm, challenge, useEcdsa, useStrongBox = true)
                return true
            } catch (_: StrongBoxUnavailableException) {
            }
        }

        buildAndGenerate(alias, algorithm, challenge, useEcdsa, useStrongBox = false)
        return false
    }

    private fun buildAndGenerate(
        alias: String,
        algorithm: String,
        challenge: ByteArray,
        useEcdsa: Boolean,
        useStrongBox: Boolean
    ) {
        val specBuilder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
        ).apply {
            setDigests(KeyProperties.DIGEST_SHA256)
            setAttestationChallenge(challenge)

            if (useEcdsa) {
                setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            } else {
                setKeySize(2048)
                setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && useStrongBox) {
                setIsStrongBoxBacked(true)
            }
        }

        val kpg = KeyPairGenerator.getInstance(algorithm, ANDROID_KEYSTORE)
        kpg.initialize(specBuilder.build())
        kpg.generateKeyPair()
    }
}