package com.example.keyboxstudio.crypto

import android.util.Xml
import com.example.keyboxstudio.model.KeyEntry
import com.example.keyboxstudio.model.ParsedKeybox
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

class KeyboxXmlParser {

    private val certFactory: CertificateFactory = CertificateFactory.getInstance("X.509")

    fun parse(inputStream: InputStream): ParsedKeybox {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(inputStream, StandardCharsets.UTF_8.name())
        }

        var deviceId: String? = null
        val keyEntries = mutableListOf<KeyEntry>()

        var currentAlgorithm: String? = null
        var hasPrivateKey = false
        var currentCerts = mutableListOf<X509Certificate>()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "Keybox" -> deviceId = parser.getAttributeValue(null, "DeviceID")
                        "Key" -> {
                            currentAlgorithm = parser.getAttributeValue(null, "algorithm") ?: "unknown"
                            hasPrivateKey = false
                            currentCerts = mutableListOf()
                        }
                        "PrivateKey" -> {
                            hasPrivateKey = parser.nextText().trim().isNotEmpty()
                        }
                        "Certificate" -> {
                            val format = parser.getAttributeValue(null, "format") ?: "pem"
                            val rawPem = parser.nextText().trim()
                            if (format.equals("pem", ignoreCase = true) && rawPem.isNotEmpty()) {
                                parsePemCertificate(rawPem)?.let { currentCerts.add(it) }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "Key" && currentAlgorithm != null) {
                        keyEntries.add(
                            KeyEntry(
                                algorithm = currentAlgorithm,
                                hasPrivateKey = hasPrivateKey,
                                certificates = currentCerts.toList()
                            )
                        )
                        currentAlgorithm = null
                    }
                }
            }
            eventType = parser.next()
        }

        return ParsedKeybox(deviceId = deviceId, keys = keyEntries)
    }

    private fun parsePemCertificate(pemBlock: String): X509Certificate? {
        return try {
            val normalizedPem = if (pemBlock.contains("BEGIN CERTIFICATE")) {
                pemBlock
            } else {
                "-----BEGIN CERTIFICATE-----\n$pemBlock\n-----END CERTIFICATE-----"
            }
            normalizedPem.byteInputStream(StandardCharsets.UTF_8).use { stream ->
                certFactory.generateCertificate(stream) as? X509Certificate
            }
        } catch (_: Exception) {
            null
        }
    }
}