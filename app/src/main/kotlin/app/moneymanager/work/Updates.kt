package app.moneymanager.work

import android.content.Context
import app.moneymanager.domain.Json
import java.math.BigDecimal
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class Release(val version: String, val code: Int, val date: LocalDate, val english: List<String>, val arabic: List<String>)

object Updates {
    const val SOURCE = "https://github.com/Klobay/money-manager"
    const val DOWNLOADS = "$SOURCE/releases/latest/download/MoneyManager.apk"
    private const val FEED = "https://raw.githubusercontent.com/Klobay/money-manager/main/app/src/main/assets/updates.json"
    private const val LIMIT = 200_000

    @Suppress("UNCHECKED_CAST")
    fun parse(text: String): List<Release> = (Json.parse(text) as List<Map<String, Any?>>).map { r ->
        fun lines(key: String) = (r[key] as? List<Any?>).orEmpty().map { it as String }
        Release(r["version"] as String, (r["code"] as BigDecimal).toInt(), LocalDate.parse(r["date"] as String), lines("en"), lines("ar"))
    }.sortedByDescending { it.code }

    suspend fun bundled(context: Context): List<Release> = withContext(Dispatchers.IO) {
        parse(context.assets.open("updates.json").bufferedReader().use { it.readText() })
    }

    fun installed(context: Context): Int = context.packageManager.getPackageInfo(context.packageName, 0).let {
        @Suppress("DEPRECATION")
        it.versionCode
    }

    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL(FEED).openConnection() as HttpURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            try {
                check(connection.responseCode == 200)
                val bytes = connection.inputStream.use { it.readNBytesCompat(LIMIT) }
                parse(String(bytes)).first()
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = read(buffer)
            if (n < 0) return out.toByteArray()
            out.write(buffer, 0, n)
            check(out.size() <= limit)
        }
    }
}
