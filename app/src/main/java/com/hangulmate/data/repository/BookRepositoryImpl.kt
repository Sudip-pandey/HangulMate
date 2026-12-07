package com.hangulmate.data.repository

import android.content.Context
import android.util.Base64
import android.util.Log
import com.hangulmate.domain.model.BookChapterContent
import com.hangulmate.domain.repository.BookRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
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

    /**
     * Page images, in order, from the first source that has them:
     * 1. bundled assets (`assets/book/pages/chapter-NN/`),
     * 2. the on-device cache from an earlier download,
     * 3. a one-time download of the chapter's page pack
     *    (`book-pages-v2/chapter-NN.json` in the public HangulMate repo,
     *    base64 WebP pages), cached for offline reading afterwards.
     *
     * The page images are binary and cannot ride the text-only push
     * route into the APK, so they ship as downloadable packs instead.
     * Any failure (offline, no pack for the chapter yet) returns an
     * empty list and the reader falls back to the text content —
     * never a blank or broken chapter.
     */
    override suspend fun chapterPages(number: Int): List<String> {
        val dir = pagesDir(number)
        return withContext(Dispatchers.IO) {
            val bundled = try {
                context.assets.list(dir).orEmpty()
                    .filter { PAGE_FILE.matches(it) }
                    .sorted()
                    .map { "$dir/$it" }
            } catch (e: Exception) {
                Log.i(TAG, "No bundled pages for chapter $number: ${e.message}")
                emptyList()
            }
            if (bundled.isNotEmpty()) return@withContext bundled

            val cacheDir = File(context.filesDir, "book/pages-v2/chapter-%02d".format(number))
            cachedPages(cacheDir)?.let { return@withContext it }

            try {
                downloadPagePack(number, cacheDir)
                cachedPages(cacheDir) ?: emptyList()
            } catch (e: Exception) {
                Log.i(TAG, "No page pack for chapter $number: ${e.message}")
                emptyList()
            }
        }
    }

    /** Cached page files in order, or null unless the set is complete. */
    private fun cachedPages(cacheDir: File): List<String>? {
        val files = cacheDir.listFiles()
            ?.filter { PAGE_FILE.matches(it.name) && it.length() > 0 }
            ?.sortedBy { it.name }
            .orEmpty()
        return if (files.size == PAGES_PER_CHAPTER) {
            files.map { it.absolutePath }
        } else {
            null
        }
    }

    private fun downloadPagePack(number: Int, cacheDir: File) {
        val url = URL("$PAGE_PACK_BASE_URL/chapter-%02d.json".format(number))
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
        }
        try {
            check(connection.responseCode == HttpURLConnection.HTTP_OK) {
                "HTTP ${connection.responseCode}"
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            val pages = JSONObject(body).getJSONArray("pages")
            check(pages.length() == PAGES_PER_CHAPTER) {
                "pack has ${pages.length()} pages"
            }
            cacheDir.mkdirs()
            for (i in 0 until pages.length()) {
                val bytes = Base64.decode(pages.getString(i), Base64.DEFAULT)
                check(bytes.isNotEmpty()) { "empty page ${i + 1}" }
                File(cacheDir, "page-%02d.webp".format(i + 1))
                    .writeBytes(bytes)
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val TAG = "BookRepository"
        private const val ASSET_DIR = "book"
        private val CHAPTER_FILE = Regex("""chapter-(\d{1,2})\.json""")

        fun assetPath(number: Int): String =
            "$ASSET_DIR/chapter-%02d.json".format(number)

        private val PAGE_FILE = Regex("""page-\d{1,2}\.webp""")

        private const val PAGES_PER_CHAPTER = 10

        private const val PAGE_PACK_BASE_URL =
            "https://raw.githubusercontent.com/Sudip-pandey/HangulMate/main/book-pages-v2"

        fun pagesDir(number: Int): String =
            "$ASSET_DIR/pages/chapter-%02d".format(number)
    }
}
