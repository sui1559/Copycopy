package com.purecopy.reader.feature.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.purecopy.reader.core.ui.components.ErrorRetryView
import com.purecopy.reader.core.ui.components.LoadingBox
import com.purecopy.reader.data.repository.LibraryRepository
import com.purecopy.reader.di.AppContainer
import com.purecopy.reader.domain.model.ChapterItem
import com.purecopy.reader.domain.model.ContentType
import com.purecopy.reader.domain.model.WorkDetail
import com.purecopy.reader.domain.source.ContentSource
import com.purecopy.reader.ui.components.RemoteImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val isLoading: Boolean = true,
    val detail: WorkDetail? = null,
    val selectedGroup: String = "default",
    val chapters: List<ChapterItem> = emptyList(),
    val isLoadingChapters: Boolean = false,
    val reverseOrder: Boolean = false,
    val isCollected: Boolean = false,
    val lastReadChapterId: String? = null,
    val lastReadChapterName: String? = null,
    val error: String? = null,
    val message: String? = null,
)

class DetailPresenter(
    private val source: ContentSource,
    private val libraryRepository: LibraryRepository,
    private val scope: CoroutineScope,
) {
    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private var initializedKey: String = ""
    private var collectJob: Job? = null

    fun load(type: ContentType, pathWord: String, force: Boolean = false) {
        val key = "${type.name}:$pathWord"
        if (!force && initializedKey == key && _uiState.value.detail != null) return
        initializedKey = key

        collectJob?.cancel()
        collectJob = scope.launch {
            libraryRepository.observeIsCollected(type, pathWord).collect { collected ->
                _uiState.update { it.copy(isCollected = collected) }
            }
        }

        scope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val history = libraryRepository.getHistoryItem(type, pathWord)
            val shelf = libraryRepository.getBookshelfItem(type, pathWord)
            val lastId = shelf?.lastReadChapterId?.ifBlank { null } ?: history?.chapterId
            val lastName = shelf?.lastReadChapterName?.ifBlank { null } ?: history?.chapterName

            runCatching { source.getWorkDetail(type, pathWord) }
                .onSuccess { detail ->
                    val firstGroup = detail.groups.firstOrNull()?.pathWord ?: "default"
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            detail = detail,
                            selectedGroup = firstGroup,
                            lastReadChapterId = lastId,
                            lastReadChapterName = lastName,
                        )
                    }
                    loadChapters(detail.contentType, detail.pathWord, firstGroup)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = err.localizedMessage ?: "加载作品详情失败",
                        )
                    }
                }
        }
    }

    fun selectGroup(groupPathWord: String) {
        val detail = _uiState.value.detail ?: return
        if (_uiState.value.selectedGroup == groupPathWord) return
        _uiState.update { it.copy(selectedGroup = groupPathWord) }
        loadChapters(detail.contentType, detail.pathWord, groupPathWord)
    }

    private fun loadChapters(type: ContentType, pathWord: String, group: String) {
        scope.launch {
            _uiState.update { it.copy(isLoadingChapters = true) }
            runCatching { source.getChapters(type, pathWord, group) }
                .onSuccess { list ->
                    _uiState.update { it.copy(chapters = list, isLoadingChapters = false) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingChapters = false,
                            message = err.localizedMessage ?: "加载目录失败",
                        )
                    }
                }
        }
    }

    fun toggleOrder() {
        _uiState.update { it.copy(reverseOrder = !it.reverseOrder) }
    }

    fun toggleCollect() {
        val detail = _uiState.value.detail ?: return
        scope.launch {
            val added = libraryRepository.toggleBookshelf(detail)
            _uiState.update {
                it.copy(message = if (added) "已加入本地书架" else "已从书架移除")
            }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    container: AppContainer,
    contentType: ContentType,
    pathWord: String,
    onBack: () -> Unit,
    onOpenReader: (ContentType, String, String, String, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val presenter = remember { DetailPresenter(container.source, container.library, scope) }
    val state by presenter.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var briefExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(contentType, pathWord) {
        presenter.load(contentType, pathWord)
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            presenter.consumeMessage()
        }
    }

    val displayedChapters = remember(state.chapters, state.reverseOrder) {
        if (state.reverseOrder) state.chapters.reversed() else state.chapters
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    Text(
                        text = state.detail?.title.orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { innerPadding ->
        when {
            state.isLoading -> LoadingBox(Modifier.padding(innerPadding))
            state.error != null && state.detail == null -> {
                ErrorRetryView(
                    message = state.error!!,
                    onRetry = { presenter.load(contentType, pathWord, force = true) },
                    modifier = Modifier.padding(innerPadding),
                )
            }
            state.detail != null -> {
                val detail = state.detail!!
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 170.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                RemoteImage(
                                    url = detail.cover,
                                    contentDescription = detail.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(140.dp)
                                        .aspectRatio(0.72f)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = detail.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (detail.authors.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "作者：${detail.authors.joinToString(" / ") { it.name }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    val meta = listOf(detail.statusDisplay, detail.regionDisplay)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · ")
                                    if (meta.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    if (detail.updatedAt.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "更新：${detail.updatedAt.take(10)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                FilledTonalButton(
                                    onClick = presenter::toggleCollect,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = if (state.isCollected) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (state.isCollected) "已在书架" else "加入书架")
                                }

                                val resumeId = state.lastReadChapterId ?: state.chapters.firstOrNull()?.id
                                Button(
                                    onClick = {
                                        if (resumeId != null) {
                                            onOpenReader(detail.contentType, detail.pathWord, resumeId, detail.title, detail.cover)
                                        }
                                    },
                                    enabled = resumeId != null,
                                    modifier = Modifier.weight(1.3f),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (state.lastReadChapterName != null) "续读 ${state.lastReadChapterName}" else "开始阅读",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            if (detail.brief.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = detail.brief,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = if (briefExpanded) Int.MAX_VALUE else 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { briefExpanded = !briefExpanded },
                                )
                            }

                            if (detail.themes.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    detail.themes.take(10).forEach { tag ->
                                        AssistChip(onClick = {}, label = { Text(tag.name) })
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (detail.contentType == ContentType.MANGA) {
                                        "章节目录（${state.chapters.size}）"
                                    } else {
                                        "分卷目录（${state.chapters.size}）"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                TextButton(onClick = presenter::toggleOrder) {
                                    Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (state.reverseOrder) "倒序" else "正序")
                                }
                            }

                            if (detail.groups.size > 1) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(detail.groups, key = { it.pathWord }) { g ->
                                        FilterChip(
                                            selected = state.selectedGroup == g.pathWord,
                                            onClick = { presenter.selectGroup(g.pathWord) },
                                            label = { Text(g.name) },
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }

                    if (state.isLoadingChapters) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                                LoadingBox()
                            }
                        }
                    } else {
                        items(displayedChapters, key = { it.id }) { chapter ->
                            val isLastRead = chapter.id == state.lastReadChapterId
                            OutlinedCard(
                                onClick = {
                                    onOpenReader(detail.contentType, detail.pathWord, chapter.id, detail.title, detail.cover)
                                },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = chapter.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                        color = if (isLastRead) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (isLastRead) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
