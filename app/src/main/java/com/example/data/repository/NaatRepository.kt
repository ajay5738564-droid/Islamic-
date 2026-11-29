package com.example.data.repository

import com.example.data.model.NaatCategory
import com.example.data.model.NaatItem

object NaatRepository {
    // Keep only the eight Quran recitations that the user confirmed are playable.
    // Unverified/blank-audio catalogue entries are intentionally not shown.
    val ALL_NAATS = listOf(
        NaatItem("quran_fatiha", "سورۃ الفاتحہ — قرآنِ پاک کی تلاوت", "Surah Al-Fatiha", "قرآنی تلاوت", "Quran Recitation", NaatCategory.QURAN, "—", "https://server8.mp3quran.net/afs/001.mp3", emptyList(), "قرآنِ پاک کی تلاوت"),
        NaatItem("quran_yasin", "سورۃ یٰسین — قرآنِ پاک کی تلاوت", "Surah Ya-Sin", "قرآنی تلاوت", "Quran Recitation", NaatCategory.QURAN, "—", "https://server8.mp3quran.net/afs/036.mp3", emptyList(), "قرآنِ پاک کی تلاوت"),
        NaatItem("quran_rahman", "سورۃ الرحمٰن — قرآنِ پاک کی تلاوت", "Surah Ar-Rahman", "قرآنی تلاوت", "Quran Recitation", NaatCategory.QURAN, "—", "https://server8.mp3quran.net/afs/055.mp3", emptyList(), "قرآنِ پاک کی تلاوت"),
        NaatItem("quran_mulk", "سورۃ الملک — قرآنِ پاک کی تلاوت", "Surah Al-Mulk", "قرآنی تلاوت", "Quran Recitation", NaatCategory.QURAN, "—", "https://server8.mp3quran.net/afs/067.mp3", emptyList(), "قرآنِ پاک کی تلاوت"),
        NaatItem("quran_ikhlas", "سورۃ الاخلاص — قرآنِ پاک کی تلاوت", "Surah Al-Ikhlas", "قرآنی تلاوت", "Quran Recitation", NaatCategory.QURAN, "—", "https://server8.mp3quran.net/afs/112.mp3", emptyList(), "قرآنِ پاک کی تلاوت"),
        NaatItem("quran_falaq", "سورۃ الفلق — قرآنِ پاک کی تلاوت", "Surah Al-Falaq", "قرآنی تلاوت", "Quran Recitation", NaatCategory.QURAN, "—", "https://server8.mp3quran.net/afs/113.mp3", emptyList(), "قرآنِ پاک کی تلاوت"),
        NaatItem("quran_nas", "سورۃ الناس — قرآنِ پاک کی تلاوت", "Surah An-Nas", "قرآنی تلاوت", "Quran Recitation", NaatCategory.QURAN, "—", "https://server8.mp3quran.net/afs/114.mp3", emptyList(), "قرآنِ پاک کی تلاوت"),
        NaatItem("quran_kawthar", "سورۃ الکوثر — قرآنِ پاک کی تلاوت", "Surah Al-Kawthar", "قرآنی تلاوت", "Quran Recitation", NaatCategory.QURAN, "—", "https://server8.mp3quran.net/afs/108.mp3", emptyList(), "قرآنِ پاک کی تلاوت")
    )

    fun getNaatsByCategory(category: NaatCategory): List<NaatItem> =
        if (category == NaatCategory.ALL) ALL_NAATS else ALL_NAATS.filter { it.category == category }

    fun searchNaats(query: String): List<NaatItem> {
        if (query.isBlank()) return ALL_NAATS
        val q = query.trim().lowercase()
        return ALL_NAATS.filter {
            it.titleUrdu.contains(q, ignoreCase = true) ||
                it.titleEnglish.contains(q, ignoreCase = true) ||
                it.artistUrdu.contains(q, ignoreCase = true) ||
                it.artistEnglish.contains(q, ignoreCase = true)
        }
    }
}
