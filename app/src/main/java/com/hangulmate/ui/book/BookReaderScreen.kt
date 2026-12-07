package com.hangulmate.ui.book

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hangulmate.R
import com.hangulmate.data.repository.BookCatalog
import com.hangulmate.domain.model.BookChapterContent
import com.hangulmate.domain.model.BookItem
import com.hangulmate.domain.model.BookSection
import com.hangulmate.ui.components.EmptyState
import com.hangulmate.ui.components.LoadingState
import com.hangulmate.ui.components.SectionHeader
import com.hangulmate.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One textbook chapter, read like the printed Nepali edition: the
 * chapter's actual pages (bundled page images) split into the book's
 * sections — 어휘, 문법, 대화, 문화와 정보, 읽기, 듣기 — with chips to
 * jump between sections and tap-to-zoom on any page.
 *
 * When a chapter's page images are not bundled yet, the reader falls
 * back to the chapter's text content (Korean + Nepali items) so the
 * chapter is never a dead end. A chapter with neither shows an honest
 * unavailable state. Nothing on screen is invented: pages and text
 * come from the bundled book files, titles from the catalog.
 */
@Composable
fun BookReaderScreen(
    chapter: Int,
    onBack: () -> Unit,
    viewModel: BookViewModel = hiltViewModel(),
) {
    val state by viewModel.chapterState(chapter).collectAsStateWithLifecycle()

    LaunchedEffect(chapter) {
        viewModel.loadChapter(chapter)
    }

    when (val current = state) {
        BookChapterState.Loading -> ReaderScaffold(onBack) {
            item { LoadingState(message = stringResource(R.string.book_loading)) }
        }
        BookChapterState.Unavailable -> ReaderScaffold(onBack) {
            item { EmptyState(message = stringResource(R.string.book_not_available)) }
        }
        is BookChapterState.Ready -> {
            if (current.pages.isNotEmpty()) {
                PageReader(content = current.content, pages = current.pages, onBack = onBack)
            } else {
                ReaderScaffold(onBack) { chapterItems(current.content) }
            }
        }
    }
}

@Composable
private fun ReaderScaffold(
    onBack: () -> Unit,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { ReaderTopBar(onBack) }
        content()
    }
}

@Composable
private fun ReaderTopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.Filled.ArrowBack,
                contentDescription = stringResource(R.string.quiz_back),
            )
        }
        Text(
            text = stringResource(R.string.book_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ChapterHeader(content: BookChapterContent) {
    val meta = BookCatalog.meta(content.chapter)
    // Catalog titles win: they are the textbook's verified unit titles,
    // while a chapter file's title_ko can carry PDF-extraction damage.
    val titleKo = meta?.titleKo ?: content.titleKo
    val titleNe = meta?.titleNe ?: content.titleNe
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.book_chapter_label, content.chapter),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (titleKo.isNotBlank()) {
            Text(text = titleKo, style = MaterialTheme.typography.headlineMedium)
        }
        if (titleNe.isNotBlank()) {
            Text(
                text = titleNe,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The textbook's fixed 10-page chapter layout, verified against the
 * Nepali edition: opener, 어휘, 문법, 대화, 어휘, 문법, 대화,
 * 문화와 정보, 읽기, 듣기. Chapters bundled with any other page count
 * get plain page labels instead of assumed sections.
 */
private val PAGE_SECTIONS: List<Pair<String, String>> = listOf(
    "" to "अध्याय परिचय",
    "어휘" to "शब्दावली",
    "문법" to "व्याकरण",
    "대화" to "संवाद",
    "어휘" to "शब्दावली",
    "문법" to "व्याकरण",
    "대화" to "संवाद",
    "문화와 정보" to "संस्कृति र जानकारी",
    "읽기" to "पढाइ",
    "듣기" to "सुनाइ",
)

private fun pageSectionTitle(pageIndex: Int, pageCount: Int): String? {
    if (pageCount != PAGE_SECTIONS.size) return null
    val (ko, ne) = PAGE_SECTIONS[pageIndex]
    return if (ko.isBlank()) ne else "$ko · $ne"
}

@Composable
private fun PageReader(
    content: BookChapterContent,
    pages: List<String>,
    onBack: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var zoomPage by remember { mutableStateOf<String?>(null) }

    // LazyColumn item layout: 0 top bar, 1 header, 2 chips, then for
    // each page an optional section header item + the page item.
    // itemIndexOfPage[i] = LazyColumn index of page i's image item.
    val itemIndexOfPage = remember(pages) {
        val indices = mutableListOf<Int>()
        var next = 3
        pages.indices.forEach { i ->
            val title = pageSectionTitle(i, pages.size)
            val prevTitle = if (i == 0) null else pageSectionTitle(i - 1, pages.size)
            if (title != null && title != prevTitle) next++ // section header
            indices += next
            next++
        }
        indices
    }
    // One chip per distinct section, in book order.
    val chips = remember(pages) {
        pages.indices
            .mapNotNull { i -> pageSectionTitle(i, pages.size)?.let { it to i } }
            .distinctBy { it.first }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item(key = "top-bar") { ReaderTopBar(onBack) }
        item(key = "chapter-header") { ChapterHeader(content) }
        item(key = "section-chips") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (chips.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        chips.forEach { (title, pageIndex) ->
                            AssistChip(
                                onClick = {
                                    scope.launch {
                                        listState.animateScrollToItem(
                                            itemIndexOfPage[pageIndex],
                                        )
                                    }
                                },
                                label = { Text(title) },
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.book_zoom_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        pages.forEachIndexed { pageIndex, assetPath ->
            val title = pageSectionTitle(pageIndex, pages.size)
            val prevTitle =
                if (pageIndex == 0) null else pageSectionTitle(pageIndex - 1, pages.size)
            if (title != null && title != prevTitle) {
                item(key = "page-section-$pageIndex") {
                    SectionHeader(
                        title = title,
                        modifier = Modifier.padding(top = Spacing.sm),
                    )
                }
            }
            item(key = "page-$pageIndex") {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        text = stringResource(R.string.book_page_label, pageIndex + 1),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PageImage(
                        assetPath = assetPath,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { zoomPage = assetPath },
                    )
                }
            }
        }
    }

    zoomPage?.let { assetPath ->
        ZoomPageDialog(assetPath = assetPath, onDismiss = { zoomPage = null })
    }
}

@Composable
private fun PageImage(assetPath: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        assetPath,
    ) {
        value = withContext(Dispatchers.IO) {
            decodePage(context, assetPath)
        }
    }
    val image = bitmap
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = modifier,
        )
    } else {
        // Keep the page's place while it decodes (A4 ratio).
        Box(
            modifier = modifier
                .aspectRatio(0.707f)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
    }
}


/**
 * Decodes one page image. [path] is either a bundled asset path or an
 * absolute file path in the download cache (see BookRepositoryImpl).
 */
private fun decodePage(
    context: android.content.Context,
    path: String,
): androidx.compose.ui.graphics.ImageBitmap? = try {
    val input = if (path.startsWith("/")) {
        java.io.FileInputStream(path)
    } else {
        context.assets.open(path)
    }
    input.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
} catch (e: Exception) {
    null
}

/** Full-screen pinch-to-zoom + pan + double-tap-zoom view of one page. */
@Composable
private fun ZoomPageDialog(assetPath: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        assetPath,
    ) {
        value = withContext(Dispatchers.IO) {
            decodePage(context, assetPath)
        }
    }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 5f)
        offset = if (scale <= 1f) Offset.Zero else offset + panChange
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            bitmap?.let { image ->
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y,
                        )
                        .transformable(state = transformState)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    // Toggle fit <-> 2.5x; pan resets with it.
                                    if (scale > 1f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                },
                            )
                        },
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(Spacing.md),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.quiz_back),
                    tint = Color.White,
                )
            }
        }
    }
}

// ---- Text fallback (chapters whose pages are not bundled yet) ----

private fun androidx.compose.foundation.lazy.LazyListScope.chapterItems(
    content: BookChapterContent,
) {
    item(key = "chapter-header") { ChapterHeader(content) }

    content.sections.forEachIndexed { sectionIndex, section ->
        item(key = "section-$sectionIndex") {
            SectionHeader(
                title = sectionTitle(section),
                modifier = Modifier.padding(top = Spacing.sm),
            )
        }
        itemsIndexed(
            section.items,
            key = { itemIndex, _ -> "section-$sectionIndex-item-$itemIndex" },
        ) { _, item ->
            BookItemCard(item = item)
        }
    }
}

@Composable
private fun BookItemCard(item: BookItem) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            if (item.korean.isNotBlank()) {
                Text(
                    text = item.korean,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (item.nepali.isNotBlank()) {
                Text(
                    text = item.nepali,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

/**
 * "어휘 · शब्दावली" from the chapter file's own titles; falls back to
 * the book's standard section names when a file leaves them blank.
 */
private fun sectionTitle(section: BookSection): String {
    val fallback = SECTION_TITLES[section.type.lowercase()]
    val ko = section.titleKo.ifBlank { fallback?.first.orEmpty() }
    val ne = section.titleNe.ifBlank { fallback?.second.orEmpty() }
    return when {
        ko.isNotBlank() && ne.isNotBlank() -> "$ko · $ne"
        ko.isNotBlank() -> ko
        ne.isNotBlank() -> ne
        else -> section.type
    }
}

/** The textbook's own section names (Korean · Nepali). */
private val SECTION_TITLES: Map<String, Pair<String, String>> = mapOf(
    "opener" to ("" to "अध्याय परिचय"),
    "vocabulary" to ("어휘" to "शब्दावली"),
    "grammar" to ("문법" to "व्याकरण"),
    "dialogue" to ("대화" to "संवाद"),
    "conversation" to ("대화" to "संवाद"),
    "culture" to ("문화와 정보" to "संस्कृति र जानकारी"),
    "pronunciation" to ("발음" to "उच्चारण"),
    "reading" to ("읽기" to "पढाइ"),
    "listening" to ("듣기" to "सुनाइ"),
    "expression" to ("유용한 표현" to "उपयोगी अभिव्यक्ति"),
)
