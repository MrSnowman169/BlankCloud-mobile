package com.mrsnowman.blankcloud.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One format with the desktop player (library.json): playlists move between the two as they are. */
@Serializable
data class Track(
    @SerialName("t") val title: String = "",
    @SerialName("a") val artist: String = "",
    @SerialName("d") val duration: Int = 0,          // seconds
    @SerialName("u") val url: String = "",           // page url (youtube / soundcloud) or file path / content uri
    @SerialName("q") val query: String = "",         // search fallback (spotify imports)
    @SerialName("c") val cover: String = "",
    @SerialName("s") val source: String = "",        // yt | sc | sp | local
    @SerialName("ai") val artistId: String = "",
    @SerialName("k") val kind: String = "",          // "" track · artist · album · playlist (rows that open a page) · head (section title)
    @SerialName("i") val info: String = "",          // extra text of such rows: year, "EP · 2025", followers
) {
    val key: String get() = "$url|$query|$title"
    val isLocal: Boolean get() = source == "local"
    val display: String get() = if (artist.isNotBlank()) "$artist — $title" else title
}

@Serializable
data class Playlist(
    val name: String = "",
    val origin: String = "",
    val tracks: List<Track> = emptyList(),
)

@Serializable
data class Library(val playlists: List<Playlist> = listOf(Playlist(name = "♥ Liked")))

/** A paired computer. The phone keeps as many as you like. */
@Serializable
data class Device(
    val id: String,                 // public id of the computer
    val name: String,
    val token: String,              // secret from the QR code
    val hosts: List<String>,        // addresses it was seen at, the newest first
    val port: Int,
)

@Serializable
data class EqPreset(val enabled: Boolean = false, val bands: List<Int> = emptyList(), val bass: Int = 0, val preset: String = "flat")

@Serializable
data class Settings(
    val lang: String = "",                  // ru | uk | en ; "" = not chosen yet
    val theme: String = "chrome",
    val accent: String = "#9F8CFF",         // custom theme
    val style: String = "legacy",
    val setupDone: Boolean = false,
    val localMode: Boolean = false,         // the switch: online sources ↔ own files
    val searchSrc: String = "ytm",
    val youtubeApiKey: String = "",
    val soundcloudClientId: String = "",
    val deviceId: String = "",              // this phone
    val devices: List<Device> = emptyList(),
    val activeDevice: String = "",
    val eq: EqPreset = EqPreset(),
    val folders: List<String> = emptyList(), // device folders added to the local library (tree uris)
    val karaokeSize: Int = 3,
    val shuffle: Boolean = false,
    val repeat: Int = 0,                    // 0 off · 1 all · 2 one · 3 then similar
    val lastHandoff: Long = 0,
    val quality: String = "high",           // streams: high | medium | low
    val boost: Int = 100,                   // permanent volume, 100…200 %
    val viz: String = "bars",               // bars | mirror | wave | dots | orb | off
    val liveCover: Boolean = false,         // the cover jumps to the beat
    val snow: Boolean = false,
    val widgetStyle: String = "auto",       // the home-screen widgets: auto (as in the app) or a style id
    val widgetTheme: String = "auto",       // the same for their colors
    val seenVersion: String = "",           // the version whose "what's new" window was shown
    val recs: Boolean = true,               // recommendations on the home screen (and the listening history they need)
    val pauseOnUnplug: Boolean = true,      // pause when wired or Bluetooth headphones go away
)

val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true; isLenient = true; explicitNulls = false }
