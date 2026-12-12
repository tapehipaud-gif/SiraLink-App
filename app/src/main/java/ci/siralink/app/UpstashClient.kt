package ci.siralink.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object UpstashClient {
    private const val UPSTASH_URL = "https://upstash.io"
    private const val UPSTASH_TOKEN = "gQAAAAAAAfyDAAIgcDFjOGI3MjliNDI0OTU0OGZjODVmYTdiYWMxMzE5MzAzZg"

    suspend fun setPinSession(pin: String, hostIp: String, port: Int, source: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("name", "SiraLink Android")
                put("ip", hostIp)
                put("port", port)
                put("source", source)
                put("app", "SiraLink Native APK")
            }.toString()

            val cmd = JSONArray().apply {
                put("SET")
                put("siralink:pin:$pin")
                put(payload)
                put("EX")
                put("86400")
            }
            executeCommand(cmd) != null
        } catch (e: Exception) {
            false
        }
    }

    suspend fun getPinSession(pin: String): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val cmd = JSONArray().apply {
                put("GET")
                put("siralink:pin:$pin")
            }
            val res = executeCommand(cmd) ?: return@withContext null
            val resultStr = JSONObject(res).optString("result", "")
            if (resultStr.isEmpty() || resultStr == "null") null else JSONObject(resultStr)
        } catch (e: Exception) {
            null
        }
    }

    private fun executeCommand(command: JSONArray): String? {
        val url = URL(UPSTASH_URL)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Authorization", "Bearer $UPSTASH_TOKEN")
            setRequestProperty("Content-Type", "application/json")
            doOutput = true
            connectTimeout = 8000
            readTimeout = 8000
        }
        conn.outputStream.use { it.write(command.toString().toByteArray(Charsets.UTF_8)) }
        return if (conn.responseCode in 200..299) {
            conn.inputStream.bufferedReader().use { it.readText() }
        } else null
    }
}
