package com.example.keyboxstudio.model

enum class SecurityLevel(val code: Int, val label: String) {
    SOFTWARE(0, "Software"),
    TRUSTED_ENVIRONMENT(1, "Trusted Environment (TEE)"),
    STRONG_BOX(2, "StrongBox"),
    UNKNOWN(-1, "Unknown");

    companion object {
        fun fromCode(code: Int): SecurityLevel =
            entries.find { it.code == code } ?: UNKNOWN
    }
}

enum class VerifiedBootState(val code: Int, val label: String) {
    VERIFIED(0, "Verified (Green)"),
    SELF_SIGNED(1, "Self-Signed (Yellow)"),
    UNVERIFIED(2, "Unverified (Orange)"),
    FAILED(3, "Failed (Red)"),
    UNKNOWN(-1, "Unknown");

    companion object {
        fun fromCode(code: Int): VerifiedBootState =
            entries.find { it.code == code } ?: UNKNOWN
    }
}

data class AttestationExtensionInfo(
    val attestationVersion: Int,
    val attestationSecurityLevel: SecurityLevel,
    val keymasterVersion: Int,
    val keymasterSecurityLevel: SecurityLevel,
    val deviceLocked: Boolean?,
    val verifiedBootState: VerifiedBootState,
    val osVersion: Int?,
    val osPatchLevel: Int?,
    val bootPatchLevel: Int?,
    val vendorPatchLevel: Int?
)