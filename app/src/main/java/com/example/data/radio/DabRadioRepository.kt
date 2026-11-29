package com.example.data.radio

import com.example.data.DabStation
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

class DabRadioRepository {

    fun defaultStations(): List<DabStation> = listOf(
        DabStation(
            id = "dab_rp_main",
            name = "Radio Paradise Main",
            ensemble = "Digital DAB+ Global",
            frequencyChannel = "11D • 222.064 MHz",
            genre = "Eclectic / Indie",
            bitrateLabel = "320 kbps AAC",
            streamUrl = "https://stream.radioparadise.com/aac-320",
            artworkKey = "sunset_acoustic",
        ),
        DabStation(
            id = "dab_rp_mellow",
            name = "Radio Paradise Mellow",
            ensemble = "Digital DAB+ Global",
            frequencyChannel = "11D • 222.064 MHz",
            genre = "Chill / Acoustic",
            bitrateLabel = "128 kbps AAC",
            streamUrl = "https://stream.radioparadise.com/mellow-128",
            artworkKey = "chill_beats",
        ),
        DabStation(
            id = "dab_rp_rock",
            name = "Radio Paradise Rock",
            ensemble = "Digital DAB+ Global",
            frequencyChannel = "11D • 222.064 MHz",
            genre = "Classic & Alt Rock",
            bitrateLabel = "128 kbps AAC",
            streamUrl = "https://stream.radioparadise.com/rock-128",
            artworkKey = "velvet_jazz",
        ),
        DabStation(
            id = "dab_soma_groove",
            name = "Groove Salad DAB",
            ensemble = "SomaFM Digital Mux",
            frequencyChannel = "12B • 225.648 MHz",
            genre = "Ambient / Downtempo",
            bitrateLabel = "128 kbps MP3",
            streamUrl = "https://ice1.somafm.com/groovesalad-128-mp3",
            artworkKey = "chill_beats",
        ),
        DabStation(
            id = "dab_soma_defcon",
            name = "DEF CON Radio",
            ensemble = "SomaFM Digital Mux",
            frequencyChannel = "12B • 225.648 MHz",
            genre = "Electronic / Synth",
            bitrateLabel = "128 kbps MP3",
            streamUrl = "https://ice1.somafm.com/defcon-128-mp3",
            artworkKey = "midnight_synth",
        ),
        DabStation(
            id = "dab_soma_beat",
            name = "Beat Blender",
            ensemble = "SomaFM Digital Mux",
            frequencyChannel = "12B • 225.648 MHz",
            genre = "Deep House / Beats",
            bitrateLabel = "128 kbps MP3",
            streamUrl = "https://ice1.somafm.com/beatblender-128-mp3",
            artworkKey = "midnight_synth",
        ),
        DabStation(
            id = "dab_soma_lush",
            name = "Lush Vocal Chill",
            ensemble = "SomaFM Digital Mux",
            frequencyChannel = "12C • 227.360 MHz",
            genre = "Dream Pop / Vocals",
            bitrateLabel = "128 kbps MP3",
            streamUrl = "https://ice1.somafm.com/lush-128-mp3",
            artworkKey = "sunset_acoustic",
        ),
        DabStation(
            id = "dab_soma_secret",
            name = "Secret Agent Lounge",
            ensemble = "SomaFM Digital Mux",
            frequencyChannel = "12C • 227.360 MHz",
            genre = "Nu-Jazz / Lounge",
            bitrateLabel = "128 kbps MP3",
            streamUrl = "https://ice1.somafm.com/secretagent-128-mp3",
            artworkKey = "velvet_jazz",
        ),
        DabStation(
            id = "dab_soma_deepspace",
            name = "Deep Space One",
            ensemble = "SomaFM Digital Mux",
            frequencyChannel = "12C • 227.360 MHz",
            genre = "Space Ambient",
            bitrateLabel = "128 kbps MP3",
            streamUrl = "https://ice1.somafm.com/deepspaceone-128-mp3",
            artworkKey = "midnight_synth",
        ),
        DabStation(
            id = "dab_nightride",
            name = "Nightride FM Synthwave",
            ensemble = "UK / EU Digital Mux",
            frequencyChannel = "11A • 216.928 MHz",
            genre = "Synthwave / Outrun",
            bitrateLabel = "192 kbps MP3",
            streamUrl = "https://stream.nightride.fm/nightride.m4a",
            artworkKey = "midnight_synth",
        ),
        DabStation(
            id = "dab_jazz24",
            name = "Jazz24 Digital",
            ensemble = "World Jazz DAB+",
            frequencyChannel = "11B • 218.640 MHz",
            genre = "Modern & Classic Jazz",
            bitrateLabel = "128 kbps MP3",
            streamUrl = "https://live.amperwave.net/direct/ppm-jazz24mp3-ibc1",
            artworkKey = "velvet_jazz",
        ),
        DabStation(
            id = "dab_bbc_world",
            name = "BBC World Service",
            ensemble = "BBC National DAB",
            frequencyChannel = "12B • 225.648 MHz",
            genre = "UK News & Talk",
            bitrateLabel = "128 kbps MP3",
            streamUrl = "https://stream.live.vc.bbcmedia.co.uk/bbc_world_service",
            artworkKey = "sunset_acoustic",
        ),
    )

    /**
     * Queries the open public Radio Browser directory for live UK DAB / Digital radio streams.
     */
    suspend fun searchLiveDabStations(query: String): List<DabStation> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val endpoint = if (trimmed.isEmpty()) {
            "https://de1.api.radio-browser.info/json/stations/search?countrycode=GB&order=clickcount&reverse=true&hidebroken=true&limit=25"
        } else {
            "https://de1.api.radio-browser.info/json/stations/search?name=$encoded&order=clickcount&reverse=true&hidebroken=true&limit=25"
        }

        val results = mutableListOf<DabStation>()
        runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", "BoomboxMusicPlayer/1.0")
            }
            if (conn.responseCode == 200) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val array = JSONArray(body)
                val artworks = listOf("midnight_synth", "chill_beats", "velvet_jazz", "sunset_acoustic")
                val channels = listOf("11D • 222.064 MHz", "12B • 225.648 MHz", "11A • 216.928 MHz", "12C • 227.360 MHz")

                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val streamUrl = obj.optString("url_resolved").ifBlank { obj.optString("url") }.trim()
                    val name = obj.optString("name").trim()
                    if (streamUrl.isBlank() || name.isBlank()) continue
                    if (streamUrl.endsWith(".m3u8", ignoreCase = true) || streamUrl.endsWith(".pls", ignoreCase = true)) {
                        // Prefer direct MP3/AAC streams for instant MediaPlayer playback
                        continue
                    }
                    val country = obj.optString("country").ifBlank { "Digital DAB+" }
                    val tags = obj.optString("tags").split(",").firstOrNull { it.isNotBlank() }?.trim()
                        ?.replaceFirstChar { it.uppercase() } ?: "Digital Radio"
                    val bitrate = obj.optInt("bitrate", 128).takeIf { it > 0 } ?: 128
                    val codec = obj.optString("codec").ifBlank { "MP3" }.uppercase()
                    val uuid = obj.optString("stationuuid").ifBlank { "live_${name.hashCode()}_$i" }

                    results.add(
                        DabStation(
                            id = "rb_$uuid",
                            name = name,
                            ensemble = "$country DAB+",
                            frequencyChannel = channels[i % channels.size],
                            genre = tags,
                            bitrateLabel = "$bitrate kbps $codec",
                            streamUrl = streamUrl,
                            artworkKey = artworks[i % artworks.size],
                        ),
                    )
                }
            }
            conn.disconnect()
        }
        results.distinctBy { it.streamUrl }
    }
}
