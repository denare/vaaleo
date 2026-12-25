package tz.vaaleo

import androidx.core.content.edit
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

data class Weather(
    val city: String,
    val temp: Double,
    val time: Long,
    val minTemp: Double = temp,
    val maxTemp: Double = temp,
    val humidity: Int = -1,
    val windKmh: Double = -1.0,
    val rainProb: Int = -1,
) {
    fun fresh(now: Long = System.currentTimeMillis()) = now - time in -300000L..3600000L

    val hot
        get() = if (temp >= 26 || maxTemp >= 28) true else if (temp < 20) false else null

    val rainy
        get() = rainProb >= 40

    val humid
        get() = humidity >= 70

    val windy
        get() = windKmh >= 20.0

    val coolEvening
        get() = minTemp < 19.0 && maxTemp - minTemp >= 7.0

    val summary
        get() =
            buildList {
                    add("${temp.toInt()} °C")
                    if (rainProb >= 30) add("$rainProb% rain")
                    else if (humidity >= 70) add("$humidity% hum")
                }
                .joinToString(" · ")

    val label
        get() =
            "$summary · Open-Meteo · " +
                java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT)
                    .format(java.util.Date(time))
}

data class TagSuggestion(
    val kind: Int,
    val name: String = "",
    val subcategory: String = "",
    val color: String = "",
    val secondaryColors: String = "",
    val pattern: Int = 0,
    val material: String = "",
    val warmth: Int = 0,
    val dress: Int = 0,
    val style: String = "",
    val coverage: Int = 0,
    val weatherFit: String = "",
    val occasions: String = "",
)

data class RemoteAssistantPlan(
    val tool: String,
    val kind: Int = -1,
    val occasion: Int = -1,
    val dress: Int = -1,
    val anchorId: String = "",
    val excludeIds: List<String> = emptyList(),
    val excludeColor: String = "",
    val color: String = "",
    val query: String = "",
    val reply: String = "",
)

private suspend fun request(
    route: String,
    body: String,
    token: String = "",
    installation: String = "",
    installationKey: String = "",
    contentType: String = "text/plain;charset=UTF-8",
    consent: android.content.SharedPreferences? = null,
) =
    withContext(Dispatchers.IO) {
        require(
            BuildConfig.API.startsWith("https://") ||
                (BuildConfig.DEBUG && BuildConfig.API == "http://127.0.0.1:18647")
        )
        val con = URI(BuildConfig.API + route).toURL().openConnection() as HttpURLConnection
        try {
            con.connectTimeout = 5000
            con.readTimeout = 18000
            con.instanceFollowRedirects = false
            con.doOutput = true
            con.setRequestProperty("Content-Type", contentType)
            if (installation.isNotEmpty())
                con.setRequestProperty("X-Installation", installation)
            if (route == "/session" && installationKey.isNotEmpty())
                con.setRequestProperty("X-Installation-Key", installationKey)
            if (token.isNotEmpty()) con.setRequestProperty("Authorization", "Bearer " + token)
            ensureActive()
            if (token.isNotEmpty()) {
                check(consent != null && consent.getBoolean("online", false) &&
                    consent.getString("installation", "") == installation)
            }
            con.outputStream.use { it.write(body.toByteArray()) }
            check(con.responseCode == 200)
            JSONObject(con.inputStream.bufferedReader().use { it.readText() })
        } finally {
            con.disconnect()
        }
    }

suspend fun forecast(city: String): Weather {
    val data = request("/weather", city)
    val temp = data.getDouble("temp")
    return Weather(
            city = data.optString("city", city).ifBlank { city },
            temp = temp,
            time = data.getLong("time"),
            minTemp = data.optDouble("minTemp", temp),
            maxTemp = data.optDouble("maxTemp", temp),
            humidity = data.optInt("humidity", -1),
            windKmh = data.optDouble("windKmh", -1.0),
            rainProb = data.optInt("rainProb", -1),
        )
        .also { require(it.fresh() && it.temp in -30.0..60.0) }
}

private val exportKeys = setOf("lang", "city", "budget", "favorite", "covered", "dark", "hour", "online", "autoPhoto")

internal fun android.content.SharedPreferences.exportSettings() = all.filterKeys { it in exportKeys }

internal fun android.content.SharedPreferences.setCloudConsent(enabled: Boolean) = synchronized(this) {
    edit {
        putBoolean("online", enabled)
        if (!enabled) {
            remove("installation")
            remove("installation_key")
            remove("autoPhoto")
        }
    }
}

private val enrollment = kotlinx.coroutines.sync.Mutex()

private suspend fun acquireToken(prefs: android.content.SharedPreferences): Pair<String, String> = enrollment.withLock {
    require(prefs.getBoolean("online", false))
    val session =
        request(
            "/session",
            "start",
            installation = prefs.getString("installation", "").orEmpty(),
            installationKey = prefs.getString("installation_key", "").orEmpty(),
        )
    val installation = session.getString("installation")
    val secret = session.optString("secret", "")
    synchronized(prefs) {
        check(prefs.getBoolean("online", false))
        prefs.edit {
            putString("installation", installation)
            if (secret.isNotEmpty()) putString("installation_key", secret)
        }
    }
    session.getString("token") to installation
}

suspend fun recognizeGarment(
    base64Jpeg: String,
    prefs: android.content.SharedPreferences,
): TagSuggestion {
    require(base64Jpeg.isNotBlank())
    val (token, installation) = acquireToken(prefs)
    val data = request("/tag", base64Jpeg, token, installation = installation, consent = prefs)
    return TagSuggestion(
        kind = data.optInt("kind", 9),
        name = data.optString("name", ""),
        subcategory = data.optString("subcategory", ""),
        color = data.optString("color", ""),
        secondaryColors = data.optString("secondaryColors", ""),
        pattern = data.optInt("pattern", 0),
        material = data.optString("material", ""),
        warmth = data.optInt("warmth", 0),
        dress = data.optInt("dress", 0),
        style = data.optString("style", ""),
        coverage = data.optInt("coverage", 0),
        weatherFit = data.optString("weatherFit", ""),
        occasions = data.optString("occasions", ""),
    )
}

suspend fun askAssistantRemote(
    message: String,
    language: String,
    items: List<Piece>,
    occasion: Int,
    weatherSummary: String,
    prefs: android.content.SharedPreferences,
): RemoteAssistantPlan {
    require(message.isNotBlank())
    val (token, installation) = acquireToken(prefs)
    val wardrobe = JSONArray()
    items.filter { it.status == 0 }.take(80).forEach { p ->
        wardrobe.put(
            JSONObject()
                .put("id", p.id)
                .put("name", p.name)
                .put("kind", p.kind)
                .put("color", p.color)
                .put("dress", p.dress)
                .put("warmth", p.warmth)
        )
    }
    val payload =
        JSONObject()
            .put("message", message)
            .put("language", language)
            .put("occasion", occasion)
            .put("weather", weatherSummary)
            .put("wardrobe", wardrobe)
            .toString()
    val data =
        request(
            "/assistant",
            payload,
            token,
            installation = installation,
            contentType = "application/json;charset=UTF-8",
            consent = prefs,
        )
    val args = data.optJSONObject("args") ?: JSONObject()
    val excludes = mutableListOf<String>()
    val arr = args.optJSONArray("excludeIds")
    if (arr != null) for (i in 0 until arr.length()) excludes.add(arr.optString(i))
    return RemoteAssistantPlan(
        tool = data.optString("tool", "none"),
        kind = args.optInt("kind", -1),
        occasion = args.optInt("occasion", -1),
        dress = args.optInt("dress", -1),
        anchorId = args.optString("anchorId", ""),
        excludeIds = excludes,
        excludeColor = args.optString("excludeColor", ""),
        color = args.optString("color", ""),
        query = args.optString("query", ""),
        reply = data.optString("reply", ""),
    )
}

suspend fun infer(input: String, image: Boolean, prefs: android.content.SharedPreferences): Int {
    return if (image) recognizeGarment(input, prefs).kind
    else {
        require(input.isNotBlank())
        val (token, installation) = acquireToken(prefs)
        request("/intent", input, token, installation = installation, consent = prefs).getInt("kind")
    }
}
