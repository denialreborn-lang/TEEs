package com.example.keyboxstudio.crypto

import com.example.keyboxstudio.model.AttestationExtensionInfo
import com.example.keyboxstudio.model.SecurityLevel
import com.example.keyboxstudio.model.VerifiedBootState
import java.math.BigInteger
import java.security.cert.X509Certificate

class AttestationExtensionParser {

    companion object {
        const val KEY_ATTESTATION_OID = "1.3.6.1.4.1.11129.2.1.17"
    }

    fun parse(leafCert: X509Certificate): AttestationExtensionInfo? {
        val rawExt = leafCert.getExtensionValue(KEY_ATTESTATION_OID) ?: return null
        return try {
            val outerOctet = DerReader(rawExt).readElement()
            val keyDescriptionSeq = DerReader(outerOctet.value).readElement()
            val fields = DerReader(keyDescriptionSeq.value).readAllElements()

            if (fields.size < 8) return null

            val attestationVersion = fields[0].asInt()
            val attestationSecLevel = SecurityLevel.fromCode(fields[1].asInt())
            val keymasterVersion = fields[2].asInt()
            val keymasterSecLevel = SecurityLevel.fromCode(fields[3].asInt())

            val swTags = parseAuthorizationList(fields[6].value)
            val teeTags = parseAuthorizationList(fields[7].value)
            val allTags = swTags + teeTags

            var deviceLocked: Boolean? = null
            var bootState = VerifiedBootState.UNKNOWN
            allTags[704]?.let { rotBytes ->
                val rotElements = DerReader(rotBytes).readAllElements()
                if (rotElements.size >= 3) {
                    deviceLocked = rotElements[1].asBoolean()
                    bootState = VerifiedBootState.fromCode(rotElements[2].asInt())
                }
            }

            AttestationExtensionInfo(
                attestationVersion = attestationVersion,
                attestationSecurityLevel = attestationSecLevel,
                keymasterVersion = keymasterVersion,
                keymasterSecurityLevel = keymasterSecLevel,
                deviceLocked = deviceLocked,
                verifiedBootState = bootState,
                osVersion = allTags[705]?.let { DerReader(it).readElement().asInt() },
                osPatchLevel = allTags[706]?.let { DerReader(it).readElement().asInt() },
                vendorPatchLevel = allTags[718]?.let { DerReader(it).readElement().asInt() },
                bootPatchLevel = allTags[719]?.let { DerReader(it).readElement().asInt() }
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseAuthorizationList(seqBytes: ByteArray): Map<Int, ByteArray> {
        val map = mutableMapOf<Int, ByteArray>()
        val reader = DerReader(seqBytes)
        while (reader.hasRemaining()) {
            val elem = reader.readElement()
            if (elem.isContextSpecific) {
                map[elem.tagNumber] = elem.value
            }
        }
        return map
    }

    private data class DerElement(
        val tagClass: Int,
        val isConstructed: Boolean,
        val tagNumber: Int,
        val value: ByteArray
    ) {
        val isContextSpecific: Boolean get() = tagClass == 2
        fun asInt(): Int = BigInteger(value).toInt()
        fun asBoolean(): Boolean = value.isNotEmpty() && value[0].toInt() != 0
    }

    private class DerReader(private val data: ByteArray) {
        private var pos = 0

        fun hasRemaining(): Boolean = pos < data.size

        fun readAllElements(): List<DerElement> {
            val list = mutableListOf<DerElement>()
            while (hasRemaining()) {
                list.add(readElement())
            }
            return list
        }

        fun readElement(): DerElement {
            val firstByte = readByte()
            val tagClass = (firstByte ushr 6) and 0x03
            val isConstructed = (firstByte and 0x20) != 0
            var tagNumber = firstByte and 0x1F

            if (tagNumber == 0x1F) {
                tagNumber = 0
                var b: Int
                do {
                    b = readByte()
                    tagNumber = (tagNumber shl 7) or (b and 0x7F)
                } while ((b and 0x80) != 0)
            }

            val length = readLength()
            val value = data.copyOfRange(pos, pos + length)
            pos += length

            return DerElement(tagClass, isConstructed, tagNumber, value)
        }

        private fun readLength(): Int {
            val first = readByte()
            if ((first and 0x80) == 0) return first
            val numBytes = first and 0x7F
            var len = 0
            repeat(numBytes) {
                len = (len shl 8) or readByte()
            }
            return len
        }

        private fun readByte(): Int {
            if (pos >= data.size) throw IndexOutOfBoundsException("Unexpected end of DER stream")
            return data[pos++].toInt() and 0xFF
        }
    }
}