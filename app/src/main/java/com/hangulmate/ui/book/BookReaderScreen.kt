package com.hangulmate.ui.book

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
 * jump between sections; every page pinch/double-tap zooms in place.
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
    // While a page is zoomed inline, one-finger drag must pan the page,
    // not scroll the chapter — so the list yields until zoom resets.
    var zoomedPageIndex by remember { mutableStateOf<Int?>(null) }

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
        userScrollEnabled = zoomedPageIndex == null,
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
                // One continuous chapter: pages flow in book order under
                // their section headers, no per-page navigation.
                ZoomablePageImage(
                    assetPath = assetPath,
                    onOpenFullscreen = { zoomPage = assetPath },
                    onZoomChanged = { zoomed ->
                        zoomedPageIndex = if (zoomed) {
                            pageIndex
                        } else if (zoomedPageIndex == pageIndex) {
                            null
                        } else {
                            zoomedPageIndex
                        }
                    },
                )
            }
        }
    }

    zoomPage?.let { assetPath ->
        ZoomPageDialog(assetPath = assetPath, onDismiss = { zoomPage = null })
    }
}

/**
 * One book page inside the continuous chapter scroll, zoomable in
 * place: pinch to zoom, drag to pan while zoomed, double-tap to
 * toggle fit <-> 2.5x. A visible zoom button opens the full-screen
 * viewer. Gesture arbitration: the transformable detector sits on the
 * page itself (child of the LazyColumn), so it sees two-finger pinch
 * before the list's scroll detector; once zoomed, the parent list
 * disables its own scrolling (see PageReader) so one-finger drag pans
 * the page instead of scrolling the chapter. At fit scale canPan is
 * false, so normal chapter scrolling is untouched.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ZoomablePageImage(
    assetPath: String,
    onOpenFullscreen: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        assetPath,
    ) {
        value = withContext(Dispatchers.IO) {
            decodePage(context, assetPath)
        }
    }
    var scale by remember(assetPath) { mutableStateOf(1f) }
    var offset by remember(assetPath) { mutableStateOf(Offset.Zero) }
    var frameSize by remember(assetPath) { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(scale) { onZoomChanged(ZoomMath.isZoomed(scale)) }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = ZoomMath.clampScale(scale * zoomChange)
        scale = newScale
        offset = ZoomMath.clampOffset(
            offset = offset + panChange,
            scale = newScale,
            frameWidth = frameSize.width.toFloat(),
            frameHeight = frameSize.height.toFloat(),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1075f / 1521f)
            .zIndex(if (ZoomMath.isZoomed(scale)) 1f else 0f)
            .onSizeChanged { frameSize = it },
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                    )
                    .pointerInput(assetPath) {
                        detectTapGestures(
                            onDoubleTap = {
                                scale = ZoomMath.doubleTapTarget(scale)
                                if (!ZoomMath.isZoomed(scale)) offset = Offset.Zero
                            },
                        )
                    }
                    .transformable(
                        state = transformState,
                        canPan = { ZoomMath.isZoomed(scale) },
                    ),
            )
        } else {
            // Keep the page's place while it decodes (A4 ratio).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }
        IconButton(
            onClick = onOpenFullscreen,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(Spacing.sm)
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
        ) {
            Icon(
                imageVector = Icons.Filled.ZoomIn,
                contentDescription = stringResource(R.string.book_zoom_hint),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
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

/**
 * Full-screen page viewer: pinch to zoom, drag to pan, double-tap to
 * toggle fit <-> 2.5x, plus visible +/- buttons so zoom never depends
 * on a gesture being recognised. No scrolling parent here, so the
 * transform detector has no gesture competitor.
 */
@OptIn(ExperimentalFoundationApi::class)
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
    var frameSize by remember { mutableStateOf(IntSize.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = ZoomMath.clampScale(scale * zoomChange)
        scale = newScale
        offset = ZoomMath.clampOffset(
            offset = offset + panChange,
            scale = newScale,
            frameWidth = frameSize.width.toFloat(),
            frameHeight = frameSize.height.toFloat(),
        )
    }
    fun setScale(newScale: Float) {
        scale = ZoomMath.clampScale(newScale)
        offset = ZoomMath.clampOffset(
            offset = offset,
            scale = scale,
            frameWidth = frameSize.width.toFloat(),
            frameHeight = frameSize.height.toFloat(),
        )
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onSizeChanged { frameSize = it },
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
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    setScale(ZoomMath.doubleTapTarget(scale))
                                },
                            )
                        }
                        .transformable(
                            state = transformState,
                            canPan = { ZoomMath.isZoomed(scale) },
                        ),
                )
            }
            Text(
                text = stringResource(R.string.book_zoom_hint),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(Spacing.md),
            )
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
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(Spacing.lg),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                IconButton(
                    onClick = { setScale(scale / ZoomMath.BUTTON_STEP) },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ZoomOut,
                        contentDescription = stringResource(R.string.book_zoom_out),
                        tint = Color.White,
                    )
                }
                IconButton(
                    onClick = { setScale(scale * ZoomMath.BUTTON_STEP) },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ZoomIn,
                        contentDescription = stringResource(R.string.book_zoom_in),
                        tint = Color.White,
                    )
                }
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
