package org.siloserver.silo.klos.photos

/**
 * Kłos photo strings. Silo's catalog is generated from silo-translations, so
 * Kłos keeps its own small Polish/English dictionary, picked by language.
 */
object KlosPhotoText {
    private val pl = mapOf(
        "photos" to "Zdjęcia",
        "albums" to "Albumy",
        "all" to "Wszystko",
        "onlyPhotos" to "Zdjęcia",
        "onlyVideos" to "Wideo",
        "onlyMotion" to "Ruchome",
        "empty" to "Brak zdjęć",
        "emptyBody" to "Dodaj pliki do folderów biblioteki i uruchom skanowanie.",
        "noAlbums" to "Brak albumów",
        "error" to "Nie udało się wczytać zdjęć",
        "retry" to "Spróbuj ponownie",
        "info" to "Informacje",
        "download" to "Pobierz",
        "share" to "Udostępnij",
        "close" to "Zamknij",
        "live" to "LIVE",
        "camera" to "Aparat",
        "taken" to "Data",
        "file" to "Plik",
        "size" to "Rozmiar",
        "location" to "Miejsce",
        "album" to "Album",
        "items" to "elem.",
        "holdToPlay" to "Przytrzymaj, aby odtworzyć ruch",
        "noLibraries" to "Brak bibliotek zdjęć",
    )
    private val en = mapOf(
        "photos" to "Photos",
        "albums" to "Albums",
        "all" to "All",
        "onlyPhotos" to "Photos",
        "onlyVideos" to "Videos",
        "onlyMotion" to "Motion",
        "empty" to "No photos",
        "emptyBody" to "Add files to the library folders and run a scan.",
        "noAlbums" to "No albums",
        "error" to "Couldn't load photos",
        "retry" to "Try again",
        "info" to "Info",
        "download" to "Download",
        "share" to "Share",
        "close" to "Close",
        "live" to "LIVE",
        "camera" to "Camera",
        "taken" to "Taken",
        "file" to "File",
        "size" to "Size",
        "location" to "Location",
        "album" to "Album",
        "items" to "items",
        "holdToPlay" to "Hold to play the motion",
        "noLibraries" to "No photo libraries",
    )

    fun get(key: String, languageCode: String): String =
        (if (languageCode.lowercase().startsWith("pl")) pl else en)[key] ?: en[key] ?: key

    fun filterLabel(filter: KlosPhotoFilter, languageCode: String): String = get(
        when (filter) {
            KlosPhotoFilter.All -> "all"
            KlosPhotoFilter.Photos -> "onlyPhotos"
            KlosPhotoFilter.Videos -> "onlyVideos"
            KlosPhotoFilter.Motion -> "onlyMotion"
        },
        languageCode,
    )

    private val monthsPl = listOf("stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca", "lipca", "sierpnia", "września", "października", "listopada", "grudnia")
    private val monthsEn = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

    /** "14 lipca 2024" / "July 14, 2024" from a `yyyy-MM-dd` day. */
    fun dayTitle(day: String, languageCode: String): String {
        val parts = day.split("-")
        val year = parts.getOrNull(0) ?: return day
        val month = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 } ?: return day
        val date = parts.getOrNull(2)?.toIntOrNull() ?: return day
        return if (languageCode.lowercase().startsWith("pl")) "$date ${monthsPl[month - 1]} $year" else "${monthsEn[month - 1]} $date, $year"
    }

    /** "2024-07-14T18:32:05" → "14 lipca 2024, 18:32". */
    fun dateTime(takenAt: String, languageCode: String): String {
        val time = takenAt.substringAfter('T', "").take(5)
        val day = dayTitle(takenAt.take(10), languageCode)
        return if (time.isEmpty()) day else "$day, $time"
    }

    fun duration(ms: Int): String {
        val total = (ms + 500) / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        val ss = s.toString().padStart(2, '0')
        return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$ss" else "$m:$ss"
    }

    fun fileSize(bytes: Long): String = when {
        bytes >= 1_000_000_000 -> "${(bytes / 100_000_000) / 10.0} GB"
        bytes >= 1_000_000 -> "${(bytes / 100_000) / 10.0} MB"
        bytes >= 1_000 -> "${bytes / 1_000} kB"
        else -> "$bytes B"
    }
}
