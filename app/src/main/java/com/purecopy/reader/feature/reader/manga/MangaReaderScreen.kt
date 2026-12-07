package com.purecopy.reader.feature.reader.manga

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.SingletonImageLoader
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import com.purecopy.reader.core.datastore.AppPreferencesRepository
import com.purecopy.reader.core.datastore.AppSettings
import com.purecopy.reader.core.datastore.MangaReadMode
import com.purecopy.reader.core.ui.components.ErrorRetryView
import com.purecopy.reader.core.ui.components.LoadingBox
import com.purecopy.reader.data.repository.LibraryRepository
import com.purecopy.reader.domain.model.ChapterItem
import com.purecopy.reader.domain.model.ContentType
import com.purecopy.reader.domain.model.MangaChapterContent
import com.purecopy.reader.domain.model.MangaPage
import com.purecopy.reader.domain.source.ContentSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

sealed interface WebtoonRow {
    val rowKey: String

    data class ChapterBanner(
        val chapterId: String,
        val chapterName: String,
        val pageCount: Int,
    ) : WebtoonRow {
        override val rowKey: String = "banner_$chapterId"
    }

    data class PageItem(
        val chapterId: String,
        val chapterName: String,
        val chapterTotalPages: Int,
        val page: MangaPage,
    ) : WebtoonRow {
        override val rowKey: String = "page_${chapterId}_${page.index}"
    }
}

data class MangaReaderUiState(
    val isLoading: Boolean = true,
    val isAppendingNext: Boolean = false,
    val appendError: String? = null,
    val catalog: List<ChapterItem> = emptyList(),
    val loadedChapters: List<MangaChapterContent> = emptyList(),
    val activeChapterId: String = "",
    val currentPage: Int = 0,
    val error: String? = null,
    val jumpNonce: Int = 0,
) {
    val activeChapter: MangaChapterContent?
        get() = loadedChapters.firstOrNull { it.chapterId == activeChapterId } ?: loadedChapters.firstOrNull()

    val lastLoadedChapter: MangaChapterContent?
        get() = loadedChapters.lastOrNull()

    fun resolvePrevId(chapter: MangaChapterContent?): String? {
        if (chapter == null) return null
        if (!chapter.prevChapterId.isNullOrBlank()) return chapter.prevChapterId
        val idx = catalog.indexOfFirst { it.id == chapter.chapterId }
        return if (idx > 0) catalog[idx - 1].id else null
    }

    fun resolveNextId(chapter: MangaChapterContent?): String? {
        if (chapter == null) return null
        if (!chapter.nextChapterId.isNullOrBlank()) return chapter.nextChapterId
        val idx = catalog.indexOfFirst { it.id == chapter.chapterId }
        return if (idx >= 0 && idx + 1 < catalog.size) catalog[idx + 1].id else null
    }

    val hasPrev: Boolean get() = resolvePrevId(activeChapter) != null
    val hasNext: Boolean get() = resolveNextId(activeChapter) != null
    val hasNextAfterTail: Boolean get() = resolveNextId(lastLoadedChapter) != null
}

@HiltViewModel
class MangaReaderViewModel @Inject constructor(
    private val source: ContentSource,
    private val libraryRepository: LibraryRepository,
    private val prefs: AppPreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MangaReaderUiState())
    val uiState: StateFlow<MangaReaderUiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = prefs.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private var pathWord: String = ""
    private var workTitle: String = ""
    private var workCover: String = ""

    fun openChapter(pathWord: String, chapterId: String, title: String, cover: String) {
        this.pathWord = pathWord
        this.workTitle = title
        this.workCover = cover

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    isAppendingNext = false,
                    appendError = null,
                    error = null,
                )
            }

            // Load chapter list (for guaranteed prev/next + chapter drawer) alongside chapter content
            val catalogDeferred = async {
                if (_uiState.value.catalog.any { it.id == chapterId }) {
                    _uiState.value.catalog
                } else {
                    loadFullCatalog(pathWord, chapterId)
                }
            }
            val history = libraryRepository.getHistoryItem(ContentType.MANGA, pathWord)
            val resumePage = if (history?.chapterId == chapterId) history.position else 0

            val chapterResult = runCatching {
                libraryRepository.loadMangaChapterOfflineFirst(pathWord, chapterId)
            }
            val catalog = catalogDeferred.await()

            chapterResult
                .onSuccess { rawChapter ->
                    val enriched = enrichNeighbors(rawChapter, catalog)
                    val safePage = resumePage.coerceIn(0, (enriched.pages.size - 1).coerceAtLeast(0))
                    _uiState.update { cur ->
                        cur.copy(
                            isLoading = false,
                            catalog = catalog,
                            loadedChapters = listOf(enriched),
                            activeChapterId = enriched.chapterId,
                            currentPage = safePage,
                            error = null,
                            jumpNonce = cur.jumpNonce + 1,
                        )
                    }
                    persistProgress(enriched, safePage)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            catalog = catalog,
                            error = err.localizedMessage ?: "加载漫画章节失败",
                        )
                    }
                }
        }
    }

    private suspend fun loadFullCatalog(pathWord: String, targetChapterId: String): List<ChapterItem> {
        val defaultChapters = runCatching { source.getChapters(ContentType.MANGA, pathWord, "default") }
            .getOrDefault(emptyList())
        if (defaultChapters.any { it.id == targetChapterId }) return defaultChapters
        val detail = runCatching { source.getWorkDetail(ContentType.MANGA, pathWord) }.getOrNull()
        val otherGroups = detail?.groups?.map { it.pathWord }?.filter { it != "default" }.orEmpty()
        for (g in otherGroups) {
            val list = runCatching { source.getChapters(ContentType.MANGA, pathWord, g) }.getOrDefault(emptyList())
            if (list.any { it.id == targetChapterId }) return list
        }
        return defaultChapters
    }

    private fun enrichNeighbors(
        chapter: MangaChapterContent,
        catalog: List<ChapterItem>,
    ): MangaChapterContent {
        val idx = catalog.indexOfFirst { it.id == chapter.chapterId }
        if (idx < 0) return chapter
        val matched = catalog[idx]
        val prevId = chapter.prevChapterId?.takeIf { it.isNotBlank() } ?: catalog.getOrNull(idx - 1)?.id
        val nextId = chapter.nextChapterId?.takeIf { it.isNotBlank() } ?: catalog.getOrNull(idx + 1)?.id
        val niceName = if (chapter.chapterName.isBlank() || chapter.chapterName == chapter.chapterId) {
            matched.name
        } else {
            chapter.chapterName
        }
        return chapter.copy(
            chapterName = niceName,
            prevChapterId = prevId,
            nextChapterId = nextId,
        )
    }

    /**
     * Seamlessly appends the next chapter to the bottom of the continuous webtoon stream.
     */
    fun loadNextChapterSeamless() {
        val cur = _uiState.value
        if (cur.isLoading || cur.isAppendingNext) return
        val nextId = cur.resolveNextId(cur.lastLoadedChapter) ?: return
        if (cur.loadedChapters.any { it.chapterId == nextId }) return

        viewModelScope.launch {
            _uiState.update { it.copy(isAppendingNext = true, appendError = null) }
            runCatching { libraryRepository.loadMangaChapterOfflineFirst(pathWord, nextId) }
                .onSuccess { rawNext ->
                    val enriched = enrichNeighbors(rawNext, _uiState.value.catalog)
                    _uiState.update { s ->
                        if (s.loadedChapters.any { it.chapterId == enriched.chapterId }) {
                            s.copy(isAppendingNext = false)
                        } else {
                            s.copy(
                                isAppendingNext = false,
                                appendError = null,
                                loadedChapters = s.loadedChapters + enriched,
                            )
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAppendingNext = false,
                            appendError = err.localizedMessage ?: "无缝加载下一话失败",
                        )
                    }
                }
        }
    }

    fun onVisiblePositionChanged(chapterId: String, page: Int) {
        val chapter = _uiState.value.loadedChapters.firstOrNull { it.chapterId == chapterId } ?: return
        val safe = page.coerceIn(0, (chapter.pages.size - 1).coerceAtLeast(0))
        val prevState = _uiState.value
        if (prevState.activeChapterId == chapterId && prevState.currentPage == safe) return
        _uiState.update {
            it.copy(
                activeChapterId = chapterId,
                currentPage = safe,
            )
        }
        persistProgress(chapter, safe)
    }

    fun goPrevChapter() {
        val prevId = _uiState.value.resolvePrevId(_uiState.value.activeChapter) ?: return
        openChapter(pathWord, prevId, workTitle, workCover)
    }

    fun goNextChapter() {
        val nextId = _uiState.value.resolveNextId(_uiState.value.activeChapter) ?: return
        openChapter(pathWord, nextId, workTitle, workCover)
    }

    fun jumpToChapter(chapterId: String) {
        openChapter(pathWord, chapterId, workTitle, workCover)
    }

    fun updateSettings(
        mode: MangaReadMode = settings.value.mangaReadMode,
        volumeKeyTurn: Boolean = settings.value.mangaVolumeKeyTurn,
        keepScreenOn: Boolean = settings.value.mangaKeepScreenOn,
        showStatusBar: Boolean = settings.value.mangaShowStatusBar,
    ) {
        viewModelScope.launch {
            prefs.updateMangaReader(mode, volumeKeyTurn, keepScreenOn, showStatusBar)
        }
    }

    private fun persistProgress(chapter: MangaChapterContent, page: Int) {
        viewModelScope.launch {
            libraryRepository.recordReadProgress(
                type = ContentType.MANGA,
                pathWord = pathWord,
                title = workTitle,
                cover = workCover,
                chapterId = chapter.chapterId,
                chapterName = chapter.chapterName,
                position = page,
            )
        }
    }
}

private data class StripZoomSnapshot(
    val scale: Float,
    val offsetX: Float,
    val firstVisibleIndex: Int,
    val firstVisibleOffset: Int,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MangaReaderScreen(
    pathWord: String,
    chapterId: String,
    workTitle: String,
    workCover: String,
    onBack: () -> Unit,
    viewModel: MangaReaderViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showControls by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showCatalogSheet by remember { mutableStateOf(false) }

    LaunchedEffect(pathWord, chapterId) {
        viewModel.openChapter(pathWord, chapterId, workTitle, workCover)
    }

    DisposableEffect(settings.mangaKeepScreenOn) {
        val activity = context as? ComponentActivity
        if (settings.mangaKeepScreenOn) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val activeChapter = state.activeChapter
    val activePageCount = activeChapter?.pages?.size ?: 0

    // Flatten loaded chapters into continuous rows for seamless webtoon mode
    val webtoonRows = remember(state.loadedChapters) {
        buildList<WebtoonRow> {
            state.loadedChapters.forEachIndexed { chapterIndex, chap ->
                if (chapterIndex > 0) {
                    add(WebtoonRow.ChapterBanner(chap.chapterId, chap.chapterName, chap.pages.size))
                }
                chap.pages.forEach { page ->
                    add(WebtoonRow.PageItem(chap.chapterId, chap.chapterName, chap.pages.size, page))
                }
            }
        }
    }

    // Smart N+3 Coil image preloader
    LaunchedEffect(state.activeChapterId, state.currentPage, state.loadedChapters.size) {
        val pages = activeChapter?.pages ?: return@LaunchedEffect
        val loader = SingletonImageLoader.get(context)
        val start = (state.currentPage + 1).coerceAtLeast(0)
        val end = (state.currentPage + 3).coerceAtMost(pages.lastIndex)
        for (i in start..end) {
            val page = pages[i]
            val data: Any = page.localPath?.let { File(it) } ?: page.imageUrl
            loader.enqueue(ImageRequest.Builder(context).data(data).build())
        }
    }

    val pagerState = rememberPagerState(
        initialPage = state.currentPage.coerceAtLeast(0),
        pageCount = { activePageCount.coerceAtLeast(1) },
    )
    val listState = rememberLazyListState()

    // Scroll to initial/jumped chapter page when explicitly switching chapters
    LaunchedEffect(state.jumpNonce) {
        if (activeChapter != null && activeChapter.pages.isNotEmpty()) {
            val targetPage = state.currentPage.coerceIn(0, activeChapter.pages.lastIndex)
            if (settings.mangaReadMode == MangaReadMode.WEBTOON) {
                val targetRow = webtoonRows.indexOfFirst {
                    it is WebtoonRow.PageItem && it.chapterId == activeChapter.chapterId && it.page.index == targetPage
                }.coerceAtLeast(0)
                listState.scrollToItem(targetRow)
            } else {
                pagerState.scrollToPage(targetPage)
            }
        }
    }

    // Track active chapter/page & auto-append next chapter seamlessly in WEBTOON mode
    LaunchedEffect(listState, settings.mangaReadMode, webtoonRows) {
        if (settings.mangaReadMode != MangaReadMode.WEBTOON || webtoonRows.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            val firstIdx = listState.firstVisibleItemIndex
            val lastIdx = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            firstIdx to lastIdx
        }
            .distinctUntilChanged()
            .collect { (firstIdx, lastIdx) ->
                val row = webtoonRows.getOrNull(firstIdx)
                if (row is WebtoonRow.PageItem) {
                    viewModel.onVisiblePositionChanged(row.chapterId, row.page.index)
                }
                if (lastIdx >= webtoonRows.lastIndex - 2) {
                    viewModel.loadNextChapterSeamless()
                }
            }
    }

    // Track pager page in L2R / R2L mode
    LaunchedEffect(pagerState, settings.mangaReadMode, state.activeChapterId) {
        if (settings.mangaReadMode == MangaReadMode.WEBTOON) return@LaunchedEffect
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { idx ->
                val chapId = state.activeChapterId
                if (chapId.isNotBlank()) viewModel.onVisiblePositionChanged(chapId, idx)
            }
    }

    fun stepPage(delta: Int) {
        if (activeChapter == null || activePageCount == 0) return
        if (settings.mangaReadMode == MangaReadMode.WEBTOON) {
            val targetRow = (listState.firstVisibleItemIndex + delta).coerceIn(0, (webtoonRows.size - 1).coerceAtLeast(0))
            scope.launch { listState.animateScrollToItem(targetRow) }
            return
        }
        val next = state.currentPage + delta
        when {
            next < 0 -> viewModel.goPrevChapter()
            next >= activePageCount -> viewModel.goNextChapter()
            else -> scope.launch { pagerState.animateScrollToPage(next) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onKeyEvent { event ->
                if (settings.mangaVolumeKeyTurn && event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.VolumeUp -> {
                            stepPage(-1)
                            true
                        }
                        Key.VolumeDown -> {
                            stepPage(1)
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
    ) {
        when {
            state.isLoading -> LoadingBox()
            state.error != null && activeChapter == null -> {
                ErrorRetryView(
                    message = state.error!!,
                    onRetry = { viewModel.openChapter(pathWord, chapterId, workTitle, workCover) },
                )
            }
            activeChapter != null -> {
                if (settings.mangaReadMode == MangaReadMode.WEBTOON) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val viewportWidthPx = constraints.maxWidth.toFloat()
                        val viewportWidth = maxWidth
                        val viewportHeight = maxHeight
                        var stripScale by remember { mutableFloatStateOf(1f) }
                        var stripOffsetX by remember { mutableFloatStateOf(0f) }
                        var zoomSnapshot by remember { mutableStateOf<StripZoomSnapshot?>(null) }
                        val currentRows by rememberUpdatedState(webtoonRows)

                        LaunchedEffect(state.activeChapterId) {
                            zoomSnapshot = null
                        }

                        LaunchedEffect(viewportWidthPx) {
                            if (stripScale > 1.001f) {
                                val maxOffset = viewportWidthPx * (stripScale - 1f) / 2f
                                stripOffsetX = stripOffsetX.coerceIn(-maxOffset, maxOffset)
                            }
                        }

                        fun applyStripZoom(
                            requestedScale: Float,
                            previousCentroid: Offset,
                            pan: Offset,
                        ) {
                            val oldScale = stripScale
                            val newScale = requestedScale.coerceIn(1f, 4f)
                            val ratio = newScale / oldScale
                            val newOffsetX = stripOffsetAfterZoom(
                                oldOffsetX = stripOffsetX,
                                oldScale = oldScale,
                                newScale = newScale,
                                centroidX = previousCentroid.x,
                                panX = pan.x,
                                viewportWidth = viewportWidthPx,
                            )

                            val anchor = listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                previousCentroid.y >= item.offset &&
                                    previousCentroid.y < item.offset + item.size
                            }
                            if (anchor != null) {
                                val isPage = currentRows.getOrNull(anchor.index) is WebtoonRow.PageItem
                                val itemRatio = if (isPage) ratio else 1f
                                listState.requestScrollToItem(
                                    anchor.index,
                                    stripScrollOffsetAfterZoom(
                                        deltaInItem = previousCentroid.y - anchor.offset,
                                        itemScaleRatio = itemRatio,
                                        targetY = previousCentroid.y + pan.y,
                                    ),
                                )
                            }

                            stripScale = newScale
                            stripOffsetX = newOffsetX
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clipToBounds()
                                .pointerInput(viewportWidthPx) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        var hadMultiplePointers = false
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val pressed = event.changes.count { it.pressed }
                                            if (pressed == 0) break

                                            if (pressed >= 2) {
                                                hadMultiplePointers = true
                                                val zoom = event.calculateZoom()
                                                val pan = event.calculatePan()
                                                val centroid = event.calculateCentroid(useCurrent = false)
                                                if (zoom != 1f || pan != Offset.Zero) {
                                                    zoomSnapshot = null
                                                    applyStripZoom(stripScale * zoom, centroid, pan)
                                                    event.changes.forEach { change ->
                                                        if (change.positionChanged()) change.consume()
                                                    }
                                                }
                                            } else if (hadMultiplePointers || stripScale > 1.001f) {
                                                val change = event.changes.firstOrNull { it.pressed } ?: break
                                                val pan = change.positionChange()
                                                if (pan != Offset.Zero) {
                                                    val maxOffset = viewportWidthPx * (stripScale - 1f) / 2f
                                                    stripOffsetX = (stripOffsetX + pan.x).coerceIn(-maxOffset, maxOffset)
                                                    if (pan.y != 0f) {
                                                        listState.dispatchRawDelta(-pan.y)
                                                    }
                                                    change.consume()
                                                }
                                            }
                                        }
                                    }
                                }
                                .pointerInput(viewportWidthPx) {
                                    detectTapGestures(
                                        onTap = { showControls = !showControls },
                                        onDoubleTap = { tap ->
                                            if (stripScale > 1.2f) {
                                                val snapshot = zoomSnapshot
                                                if (snapshot != null) {
                                                    stripScale = snapshot.scale
                                                    stripOffsetX = snapshot.offsetX
                                                    listState.requestScrollToItem(
                                                        snapshot.firstVisibleIndex,
                                                        snapshot.firstVisibleOffset,
                                                    )
                                                    zoomSnapshot = null
                                                } else {
                                                    applyStripZoom(1f, tap, Offset.Zero)
                                                }
                                            } else {
                                                zoomSnapshot = StripZoomSnapshot(
                                                    scale = stripScale,
                                                    offsetX = stripOffsetX,
                                                    firstVisibleIndex = listState.firstVisibleItemIndex,
                                                    firstVisibleOffset = listState.firstVisibleItemScrollOffset,
                                                )
                                                applyStripZoom(2.5f, tap, Offset.Zero)
                                            }
                                        },
                                    )
                                },
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            LazyColumn(
                                state = listState,
                                userScrollEnabled = stripScale <= 1.001f,
                                modifier = Modifier
                                    .offset { IntOffset(stripOffsetX.roundToInt(), 0) }
                                    .requiredWidth(viewportWidth * stripScale)
                                    .requiredHeight(viewportHeight),
                            ) {
                                items(webtoonRows, key = { it.rowKey }) { row ->
                                    when (row) {
                                        is WebtoonRow.ChapterBanner -> {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Color(0xFF16181D))
                                                    .padding(horizontal = 16.dp, vertical = 22.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "——  下一话：${row.chapterName}（共 ${row.pageCount} 页）  ——",
                                                    color = Color.White.copy(alpha = 0.85f),
                                                    style = MaterialTheme.typography.labelLarge,
                                                )
                                            }
                                        }
                                        is WebtoonRow.PageItem -> {
                                            StripZoomedPage(
                                                page = row.page,
                                                scale = stripScale,
                                                viewportWidth = viewportWidth,
                                            )
                                        }
                                    }
                                }

                                // Seamless bottom loading / end indicator
                                item(key = "seamless_tail") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 28.dp, horizontal = 20.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        when {
                                            state.isAppendingNext -> {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    CircularProgressIndicator(
                                                        color = Color.White,
                                                        modifier = Modifier.size(20.dp),
                                                        strokeWidth = 2.dp,
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                    Text("正在无缝加载下一话...", color = Color.White.copy(alpha = 0.85f))
                                                }
                                            }
                                            state.appendError != null -> {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(state.appendError!!, color = Color.White.copy(alpha = 0.7f))
                                                    Spacer(Modifier.height(8.dp))
                                                    OutlinedButton(onClick = viewModel::loadNextChapterSeamless) {
                                                        Text("重试加载下一话", color = Color.White)
                                                    }
                                                }
                                            }
                                            state.hasNextAfterTail -> {
                                                OutlinedButton(onClick = viewModel::loadNextChapterSeamless) {
                                                    Text("继续下滑或点击无缝加载下一话", color = Color.White)
                                                }
                                            }
                                            else -> {
                                                Text("已经看到最新一话了", color = Color.White.copy(alpha = 0.6f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val isRtl = settings.mangaReadMode == MangaReadMode.RIGHT_TO_LEFT
                    var pagerZoomed by remember(activeChapter.chapterId) { mutableStateOf(false) }
                    HorizontalPager(
                        state = pagerState,
                        reverseLayout = isRtl,
                        userScrollEnabled = !pagerZoomed,
                        modifier = Modifier.fillMaxSize(),
                    ) { pageIndex ->
                        val page = activeChapter.pages.getOrNull(pageIndex)
                        if (page != null) {
                            ZoomableMangaContent(
                                page = page,
                                fillWidth = false,
                                resetKey = activeChapter.chapterId + ":" + page.index,
                                modifier = Modifier.fillMaxSize(),
                                isActive = pageIndex == pagerState.currentPage,
                                onTapLeft = { stepPage(if (isRtl) 1 else -1) },
                                onTapCenter = { showControls = !showControls },
                                onTapRight = { stepPage(if (isRtl) -1 else 1) },
                                onZoomChanged = { pagerZoomed = it },
                            )
                        }
                    }
                }

                if (settings.mangaShowStatusBar && !showControls) {
                    ReaderStatusPill(
                        chapterName = activeChapter.chapterName,
                        pageText = "${(state.currentPage + 1).coerceAtMost(activePageCount)}/$activePageCount",
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Top HUD overlay
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.80f))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = workTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = activeChapter?.chapterName.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (state.catalog.isNotEmpty()) {
                    IconButton(onClick = { showCatalogSheet = true }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.FormatListBulleted,
                            contentDescription = "章节目录",
                            tint = Color.White,
                        )
                    }
                }
                IconButton(onClick = { showSettingsSheet = true }) {
                    Icon(Icons.Rounded.Settings, contentDescription = "阅读设置", tint = Color.White)
                }
            }
        }

        // Bottom HUD overlay
        AnimatedVisibility(
            visible = showControls && activeChapter != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.84f))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                if (activePageCount > 1) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${state.currentPage + 1}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Slider(
                            value = state.currentPage.toFloat().coerceIn(0f, (activePageCount - 1).toFloat()),
                            onValueChange = { v ->
                                val target = v.toInt().coerceIn(0, activePageCount - 1)
                                viewModel.onVisiblePositionChanged(activeChapter!!.chapterId, target)
                                scope.launch {
                                    if (settings.mangaReadMode == MangaReadMode.WEBTOON) {
                                        val rowIdx = webtoonRows.indexOfFirst {
                                            it is WebtoonRow.PageItem && it.chapterId == activeChapter.chapterId && it.page.index == target
                                        }
                                        if (rowIdx >= 0) listState.scrollToItem(rowIdx)
                                    } else {
                                        pagerState.scrollToPage(target)
                                    }
                                }
                            },
                            valueRange = 0f..(activePageCount - 1).toFloat(),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp),
                        )
                        Text(
                            text = "$activePageCount",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = viewModel::goPrevChapter,
                        enabled = state.hasPrev,
                    ) {
                        Icon(
                            Icons.Rounded.ChevronLeft,
                            contentDescription = null,
                            tint = if (state.hasPrev) Color.White else Color.Gray,
                        )
                        Text("上一话", color = if (state.hasPrev) Color.White else Color.Gray)
                    }
                    TextButton(onClick = { showSettingsSheet = true }) {
                        Text(settings.mangaReadMode.label, color = Color.White)
                    }
                    TextButton(
                        onClick = viewModel::goNextChapter,
                        enabled = state.hasNext,
                    ) {
                        Text("下一话", color = if (state.hasNext) Color.White else Color.Gray)
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = if (state.hasNext) Color.White else Color.Gray,
                        )
                    }
                }
            }
        }
    }

    if (showCatalogSheet) {
        ModalBottomSheet(onDismissRequest = { showCatalogSheet = false }) {
            Text(
                text = "章节目录（${state.catalog.size}）",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(modifier = Modifier.fillMaxWidth().height(420.dp)) {
                items(state.catalog, key = { it.id }) { chap ->
                    val current = chap.id == state.activeChapterId
                    ListItem(
                        headlineContent = {
                            Text(
                                text = chap.name,
                                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        trailingContent = if (current) {
                            { Text("当前", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
                        } else null,
                        modifier = Modifier.clickable {
                            showCatalogSheet = false
                            showControls = false
                            viewModel.jumpToChapter(chap.id)
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(onDismissRequest = { showSettingsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("漫画阅读设置", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MangaReadMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.mangaReadMode == mode,
                            onClick = { viewModel.updateSettings(mode = mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }
                SettingSwitchRow(
                    label = "音量键翻页",
                    checked = settings.mangaVolumeKeyTurn,
                    onCheckedChange = { viewModel.updateSettings(volumeKeyTurn = it) },
                )
                SettingSwitchRow(
                    label = "阅读时保持屏幕常亮",
                    checked = settings.mangaKeepScreenOn,
                    onCheckedChange = { viewModel.updateSettings(keepScreenOn = it) },
                )
                SettingSwitchRow(
                    label = "显示底部状态角标",
                    checked = settings.mangaShowStatusBar,
                    onCheckedChange = { viewModel.updateSettings(showStatusBar = it) },
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ZoomableMangaContent(
    page: MangaPage,
    fillWidth: Boolean,
    resetKey: Any,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    onTapLeft: (() -> Unit)? = null,
    onTapCenter: (() -> Unit)? = null,
    onTapRight: (() -> Unit)? = null,
    onZoomChanged: ((Boolean) -> Unit)? = null,
) {
    var scale by remember(resetKey) { mutableFloatStateOf(1f) }
    var offset by remember(resetKey) { mutableStateOf(Offset.Zero) }
    var imageSize by remember(resetKey) { mutableStateOf(Size.Zero) }
    var viewportSize by remember(resetKey) { mutableStateOf(IntSize.Zero) }

    val currentOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val currentOnTapLeft by rememberUpdatedState(onTapLeft)
    val currentOnTapCenter by rememberUpdatedState(onTapCenter)
    val currentOnTapRight by rememberUpdatedState(onTapRight)

    val viewport = Size(
        viewportSize.width.toFloat().coerceAtLeast(1f),
        viewportSize.height.toFloat().coerceAtLeast(1f),
    )
    val contentSize = remember(viewport, imageSize, fillWidth) {
        if (fillWidth) fillWidthImageSize(viewport, imageSize)
        else fittedImageSize(viewport, imageSize)
    }

    fun notifyZoom(oldScale: Float, newScale: Float) {
        if (oldScale <= 1.001f && newScale > 1.001f) currentOnZoomChanged?.invoke(true)
        if (oldScale > 1.001f && newScale <= 1.001f) currentOnZoomChanged?.invoke(false)
    }

    fun applyZoom(newScale: Float, centroid: Offset, pan: Offset = Offset.Zero) {
        val oldScale = scale
        val (clampedScale, newOffset) = zoomMangaOffset(
            oldOffset = offset,
            oldScale = oldScale,
            newScale = newScale,
            centroid = centroid,
            viewport = viewport,
            content = contentSize,
            pan = pan,
        )
        scale = clampedScale
        offset = newOffset
        notifyZoom(oldScale, clampedScale)
    }

    fun applyPan(pan: Offset) {
        offset = clampMangaPan(offset + pan, viewport, contentSize, scale)
    }

    fun toggleDoubleTap(tap: Offset) {
        val newScale = if (scale > 1.2f) 1f else 2.4f
        applyZoom(newScale, tap)
    }

    LaunchedEffect(isActive) {
        if (!isActive && scale > 1.001f) {
            val oldScale = scale
            scale = 1f
            offset = Offset.Zero
            notifyZoom(oldScale, 1f)
        }
    }

    LaunchedEffect(contentSize, viewportSize) {
        if (scale > 1.001f) {
            offset = clampMangaPan(offset, viewport, contentSize, scale)
        }
    }

    DisposableEffect(resetKey) {
        onDispose {
            if (scale > 1.001f) currentOnZoomChanged?.invoke(false)
        }
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            .pointerInput(resetKey, contentSize, viewportSize) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var hadMultiplePointers = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed == 0) break

                        if (pressed >= 2) {
                            hadMultiplePointers = true
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            if (zoom != 1f || pan != Offset.Zero) {
                                applyZoom(scale * zoom, centroid, pan)
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } else if (hadMultiplePointers || scale > 1.001f) {
                            // One-finger panning only while zoomed (or right after a pinch),
                            // so ordinary single-finger drags still scroll the reader.
                            val change = event.changes.firstOrNull { it.pressed } ?: break
                            val pan = change.positionChange()
                            if (pan != Offset.Zero) {
                                applyPan(pan)
                                change.consume()
                            }
                        }
                    }
                }
            }
            .pointerInput(resetKey, contentSize, viewportSize) {
                detectTapGestures(
                    onDoubleTap = { tap -> toggleDoubleTap(tap) },
                    onTap = { tap ->
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val ratio = tap.x / width
                        when {
                            ratio < 0.30f && currentOnTapLeft != null -> currentOnTapLeft?.invoke()
                            ratio > 0.70f && currentOnTapRight != null -> currentOnTapRight?.invoke()
                            else -> currentOnTapCenter?.invoke()
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        MangaPageImage(
            page = page,
            contentScale = if (fillWidth) ContentScale.FillWidth else ContentScale.Fit,
            onImageSize = { imageSize = it },
            modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y,
                ),
        )
    }
}

@Composable
private fun StripZoomedPage(
    page: MangaPage,
    scale: Float,
    viewportWidth: Dp,
) {
    var imageSize by remember(page.index, page.imageUrl) { mutableStateOf(Size.Zero) }
    val aspect = if (imageSize.width > 0f && imageSize.height > 0f) {
        imageSize.height / imageSize.width
    } else {
        0f
    }
    val pageHeight = if (aspect > 0f) viewportWidth * aspect else 360.dp

    Box(
        modifier = Modifier
            .requiredWidth(viewportWidth * scale)
            .height(pageHeight * scale)
            .clipToBounds(),
        contentAlignment = Alignment.TopStart,
    ) {
        MangaPageImage(
            page = page,
            contentScale = ContentScale.FillWidth,
            onImageSize = { imageSize = it },
            modifier = Modifier
                .width(viewportWidth)
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    transformOrigin = TransformOrigin(0f, 0f),
                ),
        )
    }
}

@Composable
private fun MangaPageImage(
    page: MangaPage,
    contentScale: ContentScale,
    modifier: Modifier = Modifier,
    onImageSize: ((Size) -> Unit)? = null,
) {
    val model: Any = remember(page.localPath, page.imageUrl) {
        page.localPath?.let { File(it) } ?: page.imageUrl
    }
    SubcomposeAsyncImage(
        model = model,
        contentDescription = "第 ${page.index + 1} 页",
        contentScale = contentScale,
        modifier = modifier,
        onSuccess = { state ->
            val intrinsic = state.painter.intrinsicSize
            if (intrinsic.width > 0f && intrinsic.height > 0f) {
                onImageSize?.invoke(intrinsic)
            }
        },
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White.copy(alpha = 0.7f))
                    Spacer(Modifier.height(8.dp))
                    Text("${page.index + 1}", color = Color.White.copy(alpha = 0.7f))
                }
            }
        },
        error = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("第 ${page.index + 1} 页加载失败", color = Color.White.copy(alpha = 0.7f))
            }
        },
    )
}

@Composable
private fun ReaderStatusPill(
    chapterName: String,
    pageText: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var batteryPct by remember { mutableIntStateOf(100) }
    LaunchedEffect(Unit) {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level >= 0 && scale > 0) batteryPct = (level * 100) / scale
    }
    val timeStr = remember(pageText) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    Row(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.58f), shape = MaterialTheme.shapes.small)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = chapterName,
            color = Color.White.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(text = pageText, color = Color.White, style = MaterialTheme.typography.labelSmall)
        Text(text = timeStr, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
        Text(text = "$batteryPct%", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
