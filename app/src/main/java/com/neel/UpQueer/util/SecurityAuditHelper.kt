package com.neel.UpQueer.util

import android.os.Build
import com.neel.UpQueer.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.TimeZone

/**
 * Collects safe, Google-Play-compliant device metadata and public IP address
 * strictly for security auditing, abuse prevention, and lawful compliance.
 *
 * Intentionally avoids restricted hardware identifiers (IMEI, MAC, Serial, SSAID).
 */
object SecurityAuditHelper {

    data class DeviceAuditSnapshot(
        val ipAddress: String,
        val manufacturer: String,
        val brand: String,
        val model: String,
        val device: String,
        val androidVersion: String,
        val sdkInt: Int,
        val appVersion: String,
        val timezone: String
    )

    suspend fun collectSnapshot(): DeviceAuditSnapshot = withContext(Dispatchers.IO) {
        val ip = fetchPublicIp() ?: "unknown"
        DeviceAuditSnapshot(
            ipAddress = ip.take(64),
            manufacturer = Build.MANUFACTURER.orEmpty().take(64),
            brand = Build.BRAND.orEmpty().take(64),
            model = Build.MODEL.orEmpty().take(80),
            device = Build.DEVICE.orEmpty().take(64),
            androidVersion = Build.VERSION.RELEASE.orEmpty().take(24),
            sdkInt = Build.VERSION.SDK_INT,
            appVersion = BuildConfig.VERSION_NAME.take(32),
            timezone = TimeZone.getDefault().id.orEmpty().take(64)
        )
    }

    private fun fetchPublicIp(): String? {
        val endpoints = listOf(
            "https://api.ipify.org?format=json",
            "https://api64.ipify.org?format=json"
        )
        for (endpoint in endpoints) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 3500
                    readTimeout = 3500
                    useCaches = false
                }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val ip = JSONObject(body).optString("ip").trim()
                    if (ip.isNotBlank()) return ip
                }
            } catch (_: Exception) {
                // Try fallback endpoint
            } finally {
                conn?.disconnect()
            }
        }
        return null
    }
}
