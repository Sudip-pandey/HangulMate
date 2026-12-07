package com.hangulmate.domain.model

/**
 * EPS-TOPIK textbook chapter models for the Book tab.
 *
 * [BookChapterMeta] is the catalog entry shown in the chapter list
 * (all 60 chapters, whether or not content is bundled yet).
 * [BookChapterContent] is one chapter's bundled content, parsed from
 * `assets/book/chapter-NN.json` — Korean text with its Nepali
 * translation, section by section, mirroring the printed book.
 */
data class BookChapterMeta(
    val number: Int,
    val titleKo: String,
    val titleNe: String,
    val titleEn: String,
) {
    /** 1 for chapters 1–30, 2 for chapters 31–60. */
    val book: Int get() = if (number <= 30) 1 else 2
}

data class BookItem(
    val korean: String,
    val nepali: String,
)

data class BookSection(
    /** e.g. "vocabulary", "grammar", "dialogue", "culture". */
    val type: String,
    val titleKo: String,
    val titleNe: String,
    val items: List<BookItem>,
)

data class BookChapterContent(
    val chapter: Int,
    val titleKo: String,
    val titleNe: String,
    val sections: List<BookSection>,
)
