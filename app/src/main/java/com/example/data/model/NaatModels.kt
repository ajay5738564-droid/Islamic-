package com.example.data.model

enum class NaatCategory(val displayNameUrdu: String, val displayNameEnglish: String) {
    ALL("تمام کلام", "All"),
    QURAN("قرآنِ پاک", "Quran"),

}

data class NaatItem(
    val id: String,
    val titleUrdu: String,
    val titleEnglish: String,
    val artistUrdu: String,
    val artistEnglish: String,
    val category: NaatCategory,
    val duration: String,
    val audioUrl: String,
    val lyricsUrdu: List<String>,
    val descriptionUrdu: String = "",
    val isFeatured: Boolean = false
)
