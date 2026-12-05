package net.kd2yfy.hamradiobanner.core

import java.net.HttpURLConnection
import java.net.URL

/** A downloaded page or feed. */
class Response(val url: String, val code: Int, val body: ByteArray) {
    val text: String get() = String(body, Charsets.UTF_8)
    val ok: Boolean get() = code in 200..299
}

/** How the data code downloads things; tests swap in fake responses. */
fun interface Fetcher {
    fun get(url: String, headers: Map<String, String>): Response
}

object Http : Fetcher {
    var userAgent = "HamRadioBanner-Android (+https://github.com/KD2YFY/HamRadioBanner)"
    private const val LIMIT = 3_000_000  // feeds and reports are small; never read huge pages

    override fun get(url: String, headers: Map<String, String>): Response {
        var current = url
        repeat(5) {  // follow a few redirects (http -> https, moved feeds)
            val conn = URL(current).openConnection() as HttpURLConnection
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", userAgent)
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            val code = conn.responseCode
            if (code in 300..399) {
                val next = conn.getHeaderField("Location") ?: return Response(current, code, ByteArray(0))
                current = URL(URL(current), next).toString()
                conn.disconnect()
                return@repeat
            }
            val stream = if (code >= 400) conn.errorStream else conn.inputStream
            val bytes = stream?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(64 * 1024)
                while (out.size() < LIMIT) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } ?: ByteArray(0)
            conn.disconnect()
            return Response(current, code, bytes)
        }
        throw java.io.IOException("too many redirects for $url")
    }
}

internal fun Fetcher.text(url: String, headers: Map<String, String> = emptyMap()): String {
    val r = get(url, headers)
    if (!r.ok) throw java.io.IOException("HTTP ${r.code} from $url")
    return r.text
}

internal fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")
