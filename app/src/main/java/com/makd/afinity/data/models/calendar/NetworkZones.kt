package com.makd.afinity.data.models.calendar

import java.time.ZoneId
import java.util.Locale

private val UsEastern: ZoneId = ZoneId.of("America/New_York")
private val India: ZoneId = ZoneId.of("Asia/Kolkata")
private val UnitedKingdom: ZoneId = ZoneId.of("Europe/London")
private val Ireland: ZoneId = ZoneId.of("Europe/Dublin")
private val Canada: ZoneId = ZoneId.of("America/Toronto")
private val Australia: ZoneId = ZoneId.of("Australia/Sydney")
private val NewZealand: ZoneId = ZoneId.of("Pacific/Auckland")
private val Japan: ZoneId = ZoneId.of("Asia/Tokyo")
private val Korea: ZoneId = ZoneId.of("Asia/Seoul")
private val Germany: ZoneId = ZoneId.of("Europe/Berlin")
private val France: ZoneId = ZoneId.of("Europe/Paris")
private val Spain: ZoneId = ZoneId.of("Europe/Madrid")
private val Italy: ZoneId = ZoneId.of("Europe/Rome")
private val Sweden: ZoneId = ZoneId.of("Europe/Stockholm")
private val Norway: ZoneId = ZoneId.of("Europe/Oslo")
private val Denmark: ZoneId = ZoneId.of("Europe/Copenhagen")
private val Netherlands: ZoneId = ZoneId.of("Europe/Amsterdam")

private val CountryZones: Map<String, ZoneId> =
    mapOf(
        "us" to UsEastern,
        "in" to India,
        "uk" to UnitedKingdom,
        "gb" to UnitedKingdom,
        "ie" to Ireland,
        "ca" to Canada,
        "au" to Australia,
        "nz" to NewZealand,
        "jp" to Japan,
        "kr" to Korea,
        "de" to Germany,
        "fr" to France,
        "es" to Spain,
        "it" to Italy,
        "se" to Sweden,
        "no" to Norway,
        "dk" to Denmark,
        "nl" to Netherlands,
    )

private val NetworkZones: Map<String, ZoneId> = buildMap {
    fun put(zone: ZoneId, vararg networks: String) {
        networks.forEach { put(networkKey(it), zone) }
    }
    put(
        UsEastern,
        "Adult Swim",
        "AMC",
        "AMC+",
        "Bravo",
        "Cartoon Network",
        "CBS",
        "CBS All Access",
        "Comedy Central",
        "Disney Channel",
        "Disney XD",
        "Food Network",
        "FOX",
        "Freeform",
        "FX",
        "FXX",
        "Hallmark Channel",
        "Hallmark+",
        "HBO",
        "HGTV",
        "Hulu",
        "MGM+",
        "NBC",
        "Nickelodeon",
        "Paramount+ with Showtime",
        "PBS",
        "Peacock",
        "Showtime",
        "STARZ",
        "SYFY",
        "The CW",
        "The WB",
        "USA Network",
    )
    put(
        India,
        "Addatimes",
        "aha",
        "ALT Balaji",
        "ALTT",
        "Amazon MX Player",
        "Colors TV",
        "DD National",
        "Disney+ Hotstar",
        "Eros Now",
        "ETV Win",
        "Hoichoi",
        "Hotstar",
        "JioCinema",
        "JioHotstar",
        "Klikk",
        "ManoramaMAX",
        "MX Player",
        "Planet Marathi",
        "Sony LIV",
        "Sony SAB",
        "Star Bharat",
        "Star Plus",
        "Sun NXT",
        "TVF Play",
        "Voot",
        "ZEE5",
        "Zee TV",
    )
    put(
        UnitedKingdom,
        "Alibi",
        "BBC One",
        "BBC Two",
        "BBC Three",
        "BBC Four",
        "BBC iPlayer",
        "CBBC",
        "CBeebies",
        "Channel 4",
        "Channel 5",
        "Dave",
        "E4",
        "ITV",
        "ITV1",
        "ITV2",
        "ITVX",
        "More4",
        "Sky Atlantic",
        "Sky Comedy",
        "Sky Max",
        "Sky One",
        "Sky Showcase",
    )
    put(Ireland, "RTÉ One", "RTE One", "RTÉ2")
    put(Canada, "CBC", "CBC Gem", "CBC Television", "Citytv", "Crave", "CTV")
    put(Australia, "ABC iview", "ABC TV", "Binge", "Network 10", "Nine Network", "Seven Network")
    put(Australia, "Stan")
    put(NewZealand, "TVNZ 1", "TVNZ 2", "TVNZ+")
    put(Japan, "ABEMA", "AT-X", "Fuji TV", "MBS", "NHK", "NHK G", "Nippon TV", "Tokyo MX")
    put(Japan, "TV Asahi", "TV Tokyo", "WOWOW")
    put(Korea, "ENA", "JTBC", "KBS1", "KBS2", "OCN", "TVING", "tvN", "Wavve")
    put(Germany, "ARD", "Das Erste", "ProSieben", "RTL", "ZDF")
    put(France, "Canal+", "France 2", "France 3", "France 5", "M6", "TF1")
    put(Spain, "Antena 3", "La 1", "Movistar+", "Telecinco")
    put(Italy, "Canale 5", "Rai 1", "Rai 2")
    put(Sweden, "SVT", "SVT1", "SVT Play")
    put(Norway, "NRK", "NRK1")
    put(Denmark, "DR1")
}

private val WorldwideStreamers: Set<String> =
    listOf(
            "Amazon Prime Video",
            "Apple TV",
            "Apple TV+",
            "discovery+",
            "Disney+",
            "HBO Max",
            "Max",
            "Netflix",
            "Paramount+",
            "Prime Video",
            "YouTube",
        )
        .mapTo(HashSet()) { networkKey(it) }

private val IndianLanguages: Set<String> =
    setOf(
        "as",
        "asm",
        "assamese",
        "bn",
        "ben",
        "bengali",
        "gu",
        "guj",
        "gujarati",
        "hi",
        "hin",
        "hindi",
        "kn",
        "kan",
        "kannada",
        "ml",
        "mal",
        "malayalam",
        "mr",
        "mar",
        "marathi",
        "or",
        "ori",
        "odia",
        "pa",
        "pan",
        "punjabi",
        "ta",
        "tam",
        "tamil",
        "te",
        "tel",
        "telugu",
    )

private val CountrySuffix = Regex("""\(([A-Za-z]{2})\)\s*$""")

private fun networkKey(name: String): String =
    name.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() || it == '+' }

fun networkZone(network: String?): ZoneId? {
    if (network.isNullOrBlank()) return null
    val country = CountrySuffix.find(network)?.groupValues?.get(1)?.lowercase(Locale.ROOT)
    return country?.let { CountryZones[it] } ?: NetworkZones[networkKey(network)]
}

fun languageZone(language: String?): ZoneId {
    val code = language?.trim()?.lowercase(Locale.ROOT)?.substringBefore('-')
    return if (code in IndianLanguages) India else UsEastern
}

fun knownZone(network: String?, language: String?): ZoneId? {
    networkZone(network)?.let {
        return it
    }
    if (network == null || language.isNullOrBlank()) return null
    return if (networkKey(network) in WorldwideStreamers) languageZone(language) else null
}
