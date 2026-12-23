package com.neel.UpQueer.call

import android.util.Base64
import com.neel.UpQueer.BuildConfig
import org.json.JSONObject
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object LiveKitTokenGenerator {
    fun createToken(
        roomName: String,
        identity: String,
        participantName: String = identity,
        ttlSeconds: Long = 3600L
    ): String {
        val apiKey = BuildConfig.LIVEKIT_API_KEY
        val apiSecret = BuildConfig.LIVEKIT_API_SECRET
        val nowSeconds = System.currentTimeMillis() / 1000L

        val headerJson = JSONObject().apply {
            put("alg", "HS256")
            put("typ", "JWT")
        }

        val videoGrant = JSONObject().apply {
            put("room", roomName)
            put("roomJoin", true)
            put("canPublish", true)
            put("canSubscribe", true)
            put("canPublishData", true)
        }

        val payloadJson = JSONObject().apply {
            put("exp", nowSeconds + ttlSeconds)
            put("iss", apiKey)
            put("nbf", nowSeconds - 10L)
            put("sub", identity)
            put("name", participantName)
            put("video", videoGrant)
        }

        val flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        val headerB64 = Base64.encodeToString(headerJson.toString().toByteArray(Charsets.UTF_8), flags)
        val payloadB64 = Base64.encodeToString(payloadJson.toString().toByteArray(Charsets.UTF_8), flags)
        val signingInput = "$headerB64.$payloadB64"

        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(apiSecret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val signatureB64 = Base64.encodeToString(mac.doFinal(signingInput.toByteArray(Charsets.UTF_8)), flags)

        return "$signingInput.$signatureB64"
    }
}
