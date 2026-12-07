package com.hangulmate.domain.repository

import com.hangulmate.domain.model.BookChapterContent

/**
 * Read-only access to the bundled EPS-TOPIK textbook chapters
 * (`assets/book/chapter-NN.json`).
 *
 * Like grammar, this is deliberately NOT a Room table: chapter content
 * is static reference data with no user state attached, so a database
 * migration would add regression risk for no benefit. Chapters are
 * added by dropping a new JSON file into assets and shipping an update;
 * a chapter with no bundled file is simply unavailable.
 */
interface BookRepository {

    /** Chapter numbers (1–60) whose content file is bundled. */
    suspend fun availableChapters(): Set<Int>

    /**
     * Parsed content for [number], or null when the chapter is not
     * bundled or its file is malformed. Never throws.
     */
    suspend fun loadChapter(number: Int): BookChapterContent?

    /**
     * Bundled Nepali-edition page images for [number]
     * (`assets/book/pages/chapter-NN/page-XX.webp`), in page order.
     * Empty when the chapter's pages are not bundled yet — the reader
     * then falls back to the text content. Never throws.
     */
    suspend fun chapterPages(number: Int): List<String>
}
