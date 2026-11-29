package com.example.keyboxstudio.model

import org.json.JSONArray
import org.json.JSONObject

data class ConfigProfile(
    val id: String,
    val name: String,
    val osPatchLevel: String,
    val vendorPatchLevel: String,
    val targetPackages: List<String>,
    val isActive: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("osPatchLevel", osPatchLevel)
        put("vendorPatchLevel", vendorPatchLevel)
        put("isActive", isActive)
        put("targetPackages", JSONArray(targetPackages))
    }

    companion object {
        fun fromJson(obj: JSONObject): ConfigProfile {
            val pkgArray = obj.optJSONArray("targetPackages") ?: JSONArray()
            val packages = buildList {
                for (i in 0 until pkgArray.length()) {
                    add(pkgArray.getString(i))
                }
            }
            return ConfigProfile(
                id = obj.getString("id"),
                name = obj.getString("name"),
                osPatchLevel = obj.optString("osPatchLevel", ""),
                vendorPatchLevel = obj.optString("vendorPatchLevel", ""),
                targetPackages = packages,
                isActive = obj.optBoolean("isActive", false)
            )
        }
    }
}