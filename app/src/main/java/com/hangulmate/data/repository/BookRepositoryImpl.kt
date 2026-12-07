package com.hangulmate.data.repository

import android.content.Context
import android.util.Log
import com.hangulmate.domain.model.BookChapterContent
import com.hangulmate.domain.repository.BookRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Serves bundled EPS-TOPIK chapters from `assets/book/chapter-NN.json`.
 *
 * - Availability is discovered from the asset listing, so adding a
 *   chapter is a pure content drop-in: put `chapter-NN.json` in
 *   `app/src/main/assets/book/` and ship an update. No code change.
 * - A missing directory, missing file, or malformed JSON means
 *   "unavailable" — never a crash and never invented content.
 * - Parsed chapters are cached in memory for the process lifetime.
 */
class BookRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : BookRepository {

    private var availableCache: Set<Int>? = null
    private val chapterCache = mutableMapOf<Int, BookChapterContent?>()

    override suspend fun availableChapters(): Set<Int> {
        availableCache?.let { return it }
        val found = withContext(Dispatchers.IO) {
            try {
                context.assets.list(ASSET_DIR).orEmpty()
                    .mapNotNull { name ->
                        CHAPTER_FILE.matchEntire(name)
                            ?.groupValues?.get(1)?.toIntOrNull()
                    }
                    .filter { it in 1..60 }
                    .toSet()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to list book assets", e)
                emptySet()
            }
        }
        availableCache = found
        return found
    }

    override suspend fun loadChapter(number: Int): BookChapterContent? {
        if (chapterCache.containsKey(number)) return chapterCache[number]
        val content = withContext(Dispatchers.IO) {
            try {
                val json = context.assets.open(assetPath(number))
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
                BookJsonParser.parse(json, fallbackChapter = number)
            } catch (e: Exception) {
                // Missing file is the normal "not bundled yet" case.
                Log.i(TAG, "Chapter $number not available: ${e.message}")
                null
            }
        }
        chapterCache[number] = content
        return content
    }

    override suspend fun chapterPages(number: Int): List<String> {
        val dir = pagesDir(number)
        return withContext(Dispatchers.IO) {
            try {
                context.assets.list(dir).orEmpty()
                    .filter { PAGE_FILE.matches(it) }
                    .sorted()
                    .map { "$dir/$it" }
            } catch (e: Exception) {
                Log.i(TAG, "No pages for chapter $number: ${e.message}")
                emptyList()
            }
        }
    }

    companion object {
        private const val TAG = "BookRepository"
        private const val ASSET_DIR = "book"
        private val CHAPTER_FILE = Regex("""chapter-(\d{1,2})\.json""")

        fun assetPath(number: Int): String =
            "$ASSET_DIR/chapter-%02d.json".format(number)

        private val PAGE_FILE = Regex("""page-\\d{1,2}\\.webp""")

        fun pagesDir(number: Int): String =
            "$ASSET_DIR/pages/chapter-%02d".format(number)
    }
}
