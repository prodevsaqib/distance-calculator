package com.saqib.distancetracker

import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection

class RouteInfo(val meters: Int, val seconds: Int, val delaySeconds: Int) {
    val busy get() = delaySeconds >= BUSY_S

    companion object {
        const val BUSY_S = 300
    }
}

/** Asks TomTom for one route. Call it off the main thread. */
object RouteClient {
    fun fetch(key: String, from: String, to: String, type: String): RouteInfo {
        val url = URL(
            "https://api.tomtom.com/routing/1/calculateRoute/$from:$to/json" +
                "?routeType=$type&traffic=true&travelMode=motorcycle&key=" + URLEncoder.encode(key, "UTF-8")
        )
        val connection = url.openConnection() as HttpsURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        try {
            check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
            return parse(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    fun parse(json: String): RouteInfo {
        val s = JSONObject(json).getJSONArray("routes").getJSONObject(0).getJSONObject("summary")
        return RouteInfo(s.getInt("lengthInMeters"), s.getInt("travelTimeInSeconds"), s.optInt("trafficDelayInSeconds"))
    }
}
