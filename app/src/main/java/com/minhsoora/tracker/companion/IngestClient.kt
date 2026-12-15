package com.minhsoora.tracker.companion

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Tiny HTTP client that POSTs JSON to the Node.js Agent's local ingest
 * server (src/services/ingest.js in the android-agent project). No HTTP
 * library dependency needed for something this small - plain
 * HttpURLConnection, run off the main thread via coroutines.
 */
class IngestClient(private val prefs: Prefs) {

    private val tag = "IngestClient"

    suspend fun postScreenEvent(type: String, tsMillis: Long): Boolean =
        post("/ingest/screen", JSONObject().apply {
            put("type", type)
            put("ts", tsMillis)
        })

    suspend fun postHealthSample(sample: JSONObject): Boolean =
        post("/ingest/health/sample", sample)

    suspend fun postGrantedPermissions(metrics: List<String>): Boolean =
        post("/ingest/health/permissions", JSONObject().apply {
            put("grantedMetrics", metrics)
        })

    private suspend fun post(path: String, body: JSONObject): Boolean = withContext(Dispatchers.IO) {
        if (prefs.token.isBlank()) {
            Log.w(tag, "Chua cau hinh token, bo qua gui $path")
            return@withContext false
        }
        var connection: HttpURLConnection? = null
        try {
            val url = URL(prefs.baseUrl() + path)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 8000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("X-Companion-Token", prefs.token)
            }
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
            val code = connection.responseCode
            if (code !in 200..299) {
                Log.w(tag, "$path tra ve HTTP $code")
                return@withContext false
            }
            true
        } catch (e: Exception) {
            // The Agent may simply not be running right now (Termux killed,
            // phone rebooted and Termux:Boot hasn't fired yet, etc). This is
            // expected and not fatal - we just drop the event; the Agent's
            // own collectors never assume continuity across a gap like this.
            Log.w(tag, "Khong gui duoc toi Agent ($path): ${e.message}")
            false
        } finally {
            connection?.disconnect()
        }
    }
}
