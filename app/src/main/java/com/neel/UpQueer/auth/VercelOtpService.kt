package com.neel.UpQueer.auth

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object VercelOtpService {
    private const val TAG = "VercelOtpService"
    const val DEFAULT_BASE_URL = "https://queerup.vercel.app"
    private val pendingTokens = mutableMapOf<String, String>()

    data class SendOtpResult(
        val success: Boolean,
        val message: String,
        val cooldownSeconds: Int = 45,
        val isProtectedDeployment: Boolean = false,
        val error: String? = null
    )

    data class VerifyOtpResult(
        val success: Boolean,
        val message: String,
        val isProtectedDeployment: Boolean = false,
        val error: String? = null
    )

    private fun getBypassToken(): String? {
        return try {
            val field = com.neel.UpQueer.BuildConfig::class.java.getField("VERCEL_PROTECTION_BYPASS")
            (field.get(null) as? String)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) { null }
    }

    suspend fun sendOtp(
        baseUrl: String = DEFAULT_BASE_URL,
        email: String
    ): SendOtpResult = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = baseUrl.trimEnd('/') + "/api/send-otp"
            val url = URL(cleanUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 10000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                getBypassToken()?.let { token ->
                    setRequestProperty("x-vercel-protection-bypass", token)
                }
            }

            val jsonParam = JSONObject().apply {
                put("email", email)
            }

            connection.outputStream.use { os ->
                os.write(jsonParam.toString().toByteArray(Charsets.UTF_8))
            }

            val responseCode = connection.responseCode
            val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader()?.use { it.readText() } ?: ""
            Log.d(TAG, "sendOtp response ($responseCode): $responseText")

            if (responseCode in 200..299) {
                val json = if (responseText.isNotBlank()) JSONObject(responseText) else JSONObject()
                val success = json.optBoolean("success", true)
                val msg = json.optString("message", "OTP code sent to $email")
                val cooldown = json.optInt("cooldownSeconds", 45)
                val token = json.optString("token", "")
                if (token.isNotBlank()) {
                    pendingTokens[email.trim().lowercase()] = token
                }
                SendOtpResult(success = success, message = msg, cooldownSeconds = cooldown)
            } else if (responseCode == 401) {
                val isProtected = responseText.contains("Protected deployment") || responseText.contains("Vercel Authentication")
                val msg = if (isProtected) {
                    "Vercel Deployment Protection is active (HTTP 401). Disable 'Vercel Authentication' in Vercel Project Settings."
                } else {
                    "Unauthorized (HTTP 401). Check Vercel API authorization."
                }
                SendOtpResult(success = false, message = msg, isProtectedDeployment = isProtected, error = "HTTP 401 Unauthorized")
            } else {
                val json = try { JSONObject(responseText) } catch (_: Exception) { null }
                val err = json?.optString("error") ?: json?.optString("message") ?: "Server error $responseCode"
                SendOtpResult(success = false, message = err, error = err)
            }
        } catch (e: Exception) {
            Log.e(TAG, "sendOtp failed", e)
            SendOtpResult(success = false, message = e.localizedMessage ?: "Network request failed", error = e.localizedMessage)
        }
    }

    suspend fun verifyOtp(
        baseUrl: String = DEFAULT_BASE_URL,
        email: String,
        otp: String
    ): VerifyOtpResult = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = baseUrl.trimEnd('/') + "/api/verify-otp"
            val url = URL(cleanUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 10000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                getBypassToken()?.let { token ->
                    setRequestProperty("x-vercel-protection-bypass", token)
                }
            }

            val jsonParam = JSONObject().apply {
                put("email", email)
                put("otp", otp)
                pendingTokens[email.trim().lowercase()]?.let { put("token", it) }
            }

            connection.outputStream.use { os ->
                os.write(jsonParam.toString().toByteArray(Charsets.UTF_8))
            }

            val responseCode = connection.responseCode
            val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader()?.use { it.readText() } ?: ""
            Log.d(TAG, "verifyOtp response ($responseCode): $responseText")

            if (responseCode in 200..299) {
                val json = if (responseText.isNotBlank()) JSONObject(responseText) else JSONObject()
                val success = json.optBoolean("success", true)
                val msg = json.optString("message", "OTP verified successfully")
                VerifyOtpResult(success = success, message = msg)
            } else if (responseCode == 401) {
                val isProtected = responseText.contains("Protected deployment") || responseText.contains("Vercel Authentication")
                val msg = if (isProtected) {
                    "Vercel Deployment Protection is active (HTTP 401)."
                } else {
                    "Unauthorized (HTTP 401)."
                }
                VerifyOtpResult(success = false, message = msg, isProtectedDeployment = isProtected, error = "HTTP 401 Unauthorized")
            } else {
                val json = try { JSONObject(responseText) } catch (_: Exception) { null }
                val err = json?.optString("error") ?: json?.optString("message") ?: "Invalid OTP code"
                VerifyOtpResult(success = false, message = err, error = err)
            }
        } catch (e: Exception) {
            Log.e(TAG, "verifyOtp failed", e)
            VerifyOtpResult(success = false, message = e.localizedMessage ?: "Network request failed", error = e.localizedMessage)
        }
    }

    suspend fun checkProfileAvatar(
        imageBase64: String,
        baseUrl: String = DEFAULT_BASE_URL
    ): Pair<Boolean, String?> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = baseUrl.trimEnd('/') + "/api/check-avatar"
            val url = URL(cleanUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }
            val payload = JSONObject().apply {
                put("imageBase64", imageBase64)
            }.toString()
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            if (connection.responseCode in 200..299) {
                val resp = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(resp)
                val safe = json.optBoolean("safe", false)
                val reason = if (safe) null else json.optString("reason", "Nude or explicit photos (including genitalia) are strictly prohibited. Please upload a proper profile photo.")
                safe to reason
            } else {
                false to "Server safety verification failed (HTTP ${connection.responseCode}). Please try again."
            }
        } catch (e: Exception) {
            Log.e(TAG, "checkProfileAvatar error", e)
            false to "Could not connect to photo verification server. Please check internet connection."
        }
    }

    suspend fun sendReportAlert(
        reportId: String,
        reportedUserId: String,
        reportedDisplayName: String,
        reportedUserTag: String,
        reportReason: String,
        optionalDescription: String,
        baseUrl: String = DEFAULT_BASE_URL
    ) = withContext(Dispatchers.IO) {
        try {
            val cleanBase = baseUrl.trimEnd('/')
            val url = URL("$cleanBase/api/report-alert")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }

            val payload = JSONObject().apply {
                put("reportId", reportId)
                put("reportedUserId", reportedUserId)
                put("reportedDisplayName", reportedDisplayName)
                put("reportedUserTag", reportedUserTag)
                put("reportReason", reportReason)
                put("optionalDescription", optionalDescription)
            }.toString()
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            Log.d(TAG, "sendReportAlert HTTP $code")
        } catch (e: Exception) {
            Log.w(TAG, "sendReportAlert failed (non-fatal)", e)
        }
    }

    suspend fun sendPushNotification(
        idToken: String,
        recipientUid: String,
        type: String,
        title: String,
        body: String,
        peerUid: String,
        route: String,
        baseUrl: String = DEFAULT_BASE_URL
    ) = withContext(Dispatchers.IO) {
        if (idToken.isBlank() || recipientUid.isBlank()) return@withContext
        try {
            val cleanBase = baseUrl.trimEnd('/')
            val url = URL("$cleanBase/api/send-push")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8_000
                readTimeout = 8_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $idToken")
                getBypassToken()?.let { token ->
                    setRequestProperty("x-vercel-protection-bypass", token)
                }
            }

            val payload = JSONObject().apply {
                put("recipientUid", recipientUid)
                put("type", type)
                put("title", title)
                put("body", body)
                put("peerUid", peerUid)
                put("route", route)
            }.toString()
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            Log.d(TAG, "sendPushNotification HTTP $code")
        } catch (e: Exception) {
            Log.w(TAG, "sendPushNotification failed (non-fatal)", e)
        }
    }
}
