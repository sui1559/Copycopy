package com.purecopy.reader.data.repository

import com.purecopy.reader.domain.model.ContentType
import com.purecopy.reader.domain.model.MangaChapterContent
import com.purecopy.reader.domain.model.NovelChapterContent
import com.purecopy.reader.domain.model.WorkDetail
import com.purecopy.reader.domain.source.ContentSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class BookshelfEntity(
    val sourceId: String = "copymanga",
    val contentType: String, // "MANGA" or "NOVEL"
    val pathWord: String,
    val uuid: String = "",
    val title: String,
    val cover: String,
    val authors: String = "",
    val lastReadChapterId: String = "",
    val lastReadChapterName: String = "",
    val lastReadPosition: Int = 0,
    val remoteLatestChapterId: String = "",
    val remoteLatestChapterName: String = "",
    val hasUpdate: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
data class ReadingHistoryEntity(
    val sourceId: String = "copymanga",
    val contentType: String,
    val pathWord: String,
    val title: String,
    val cover: String,
    val chapterId: String,
    val chapterName: String,
    val position: Int = 0,
    val readAt: Long = System.currentTimeMillis(),
)

@Serializable
private data class LibraryData(
    val bookshelf: List<BookshelfEntity> = emptyList(),
    val history: List<ReadingHistoryEntity> = emptyList(),
)

data class UpdateCheckSummary(
    val checkedCount: Int,
    val updatedCount: Int,
    val failedCount: Int,
)

/**
 * JSON-file backed replacement for the Android Room database.
 * Persists the local bookshelf and reading history, and delegates
 * chapter loading to the [ContentSource].
 */
class LibraryRepository(
    private val file: File,
    private val source: ContentSource,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()

    private val _data = MutableStateFlow(load())
    private val data: StateFlow<LibraryData> = _data.asStateFlow()

    private fun load(): LibraryData = runCatching {
        if (file.exists()) json.decodeFromString<LibraryData>(file.readText()) else LibraryData()
    }.getOrDefault(LibraryData())

    private suspend fun persist() = mutex.withLock {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(_data.value))
        }
    }

    private suspend fun mutate(transform: (LibraryData) -> LibraryData) {
        _data.value = transform(_data.value)
        persist()
    }

    fun observeBookshelf(type: ContentType?): Flow<List<BookshelfEntity>> = data
        .map { d ->
            val list = if (type == null) d.bookshelf else d.bookshelf.filter { it.contentType == type.name }
            list.sortedWith(compareByDescending<BookshelfEntity> { it.hasUpdate }.thenByDescending { it.updatedAt })
        }
        .distinctUntilChanged()

    fun observeIsCollected(type: ContentType, pathWord: String): Flow<Boolean> = data
        .map { d -> d.bookshelf.any { it.sourceId == source.sourceId && it.contentType == type.name && it.pathWord == pathWord } }
        .distinctUntilChanged()

    suspend fun getBookshelfItem(type: ContentType, pathWord: String): BookshelfEntity? =
        _data.value.bookshelf.firstOrNull {
            it.sourceId == source.sourceId && it.contentType == type.name && it.pathWord == pathWord
        }

    suspend fun getHistoryItem(type: ContentType, pathWord: String): ReadingHistoryEntity? =
        _data.value.history.firstOrNull {
            it.sourceId == source.sourceId && it.contentType == type.name && it.pathWord == pathWord
        }

    suspend fun toggleBookshelf(detail: WorkDetail): Boolean {
        val existing = getBookshelfItem(detail.contentType, detail.pathWord)
        return if (existing != null) {
            mutate { d ->
                d.copy(
                    bookshelf = d.bookshelf.filterNot {
                        it.sourceId == existing.sourceId && it.contentType == existing.contentType && it.pathWord == existing.pathWord
                    }
                )
            }
            false
        } else {
            val history = getHistoryItem(detail.contentType, detail.pathWord)
            val item = BookshelfEntity(
                sourceId = detail.sourceId,
                contentType = detail.contentType.name,
                pathWord = detail.pathWord,
                uuid = detail.uuid,
                title = detail.title,
                cover = detail.cover,
                authors = detail.authors.joinToString(" / ") { it.name },
                lastReadChapterId = history?.chapterId.orEmpty(),
                lastReadChapterName = history?.chapterName.orEmpty(),
                lastReadPosition = history?.position ?: 0,
                remoteLatestChapterId = detail.lastChapterId.orEmpty(),
                remoteLatestChapterName = detail.lastChapterName.orEmpty(),
                hasUpdate = false,
            )
            mutate { d -> d.copy(bookshelf = d.bookshelf + item) }
            true
        }
    }

    suspend fun recordReadProgress(
        type: ContentType,
        pathWord: String,
        title: String,
        cover: String,
        chapterId: String,
        chapterName: String,
        position: Int,
    ) {
        val now = System.currentTimeMillis()
        val hist = ReadingHistoryEntity(
            sourceId = source.sourceId,
            contentType = type.name,
            pathWord = pathWord,
            title = title,
            cover = cover,
            chapterId = chapterId,
            chapterName = chapterName,
            position = position,
            readAt = now,
        )
        mutate { d ->
            val history = listOf(hist) + d.history.filterNot {
                it.sourceId == source.sourceId && it.contentType == type.name && it.pathWord == pathWord
            }
            val bookshelf = d.bookshelf.map { b ->
                if (b.sourceId == source.sourceId && b.contentType == type.name && b.pathWord == pathWord) {
                    b.copy(
                        lastReadChapterId = chapterId,
                        lastReadChapterName = chapterName,
                        lastReadPosition = position,
                        hasUpdate = false,
                        updatedAt = now,
                    )
                } else {
                    b
                }
            }
            d.copy(history = history.take(200), bookshelf = bookshelf)
        }
    }

    suspend fun clearHistory() = mutate { it.copy(history = emptyList()) }

    suspend fun checkBookshelfUpdates(type: ContentType? = null): UpdateCheckSummary {
        val items = _data.value.bookshelf.filter { type == null || it.contentType == type.name }
        var updated = 0
        var failed = 0
        for ((index, item) in items.withIndex()) {
            if (index > 0) delay(300L)
            val itemType = runCatching { ContentType.valueOf(item.contentType) }.getOrDefault(ContentType.MANGA)
            runCatching {
                val detail = source.getWorkDetail(itemType, item.pathWord)
                val remoteId = detail.lastChapterId.orEmpty()
                val remoteName = detail.lastChapterName.orEmpty()
                val hasNew = remoteId.isNotBlank() &&
                    remoteId != item.remoteLatestChapterId &&
                    remoteId != item.lastReadChapterId
                if (hasNew) updated++
                mutate { d ->
                    d.copy(bookshelf = d.bookshelf.map { b ->
                        if (b.sourceId == item.sourceId && b.contentType == item.contentType && b.pathWord == item.pathWord) {
                            b.copy(
                                remoteLatestChapterId = remoteId.ifBlank { b.remoteLatestChapterId },
                                remoteLatestChapterName = remoteName.ifBlank { b.remoteLatestChapterName },
                                hasUpdate = hasNew || b.hasUpdate,
                                updatedAt = System.currentTimeMillis(),
                            )
                        } else {
                            b
                        }
                    })
                }
            }.onFailure { failed++ }
        }
        return UpdateCheckSummary(items.size, updated, failed)
    }

    suspend fun loadMangaChapterOfflineFirst(pathWord: String, chapterId: String): MangaChapterContent =
        source.getMangaChapterContent(pathWord, chapterId)

    suspend fun loadNovelVolumeOfflineFirst(pathWord: String, volumeId: String): NovelChapterContent =
        source.getNovelChapterContent(pathWord, volumeId)
}
