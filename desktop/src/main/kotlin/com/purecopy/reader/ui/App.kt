package com.purecopy.reader.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.purecopy.reader.di.AppContainer
import com.purecopy.reader.domain.model.ContentType
import com.purecopy.reader.feature.bookshelf.BookshelfScreen
import com.purecopy.reader.feature.category.CategoryScreen
import com.purecopy.reader.feature.detail.DetailScreen
import com.purecopy.reader.feature.home.HomeScreen
import com.purecopy.reader.feature.home.HomeSectionMoreScreen
import com.purecopy.reader.feature.rank.RankScreen
import com.purecopy.reader.feature.reader.manga.MangaReaderScreen
import com.purecopy.reader.feature.reader.novel.NovelReaderScreen
import com.purecopy.reader.feature.search.SearchScreen

sealed interface Screen {
    data object Home : Screen
    data object Category : Screen
    data object Rank : Screen
    data object Bookshelf : Screen
    data object Settings : Screen
    data class Search(val initialType: ContentType) : Screen
    data class SectionMore(val sectionKey: String, val sectionTitle: String) : Screen
    data class Detail(val contentType: ContentType, val pathWord: String) : Screen
    data class MangaReader(val pathWord: String, val chapterId: String, val workTitle: String, val workCover: String) : Screen
    data class NovelReader(val pathWord: String, val volumeId: String, val workTitle: String, val workCover: String) : Screen
}

class AppNavigator {
    private val stack = mutableStateListOf<Screen>(Screen.Home)

    val current: Screen get() = stack.last()

    fun push(screen: Screen) = stack.add(screen)

    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun toTab(screen: Screen) {
        stack.clear()
        stack.add(screen)
    }
}

private data class RailTab(val screen: Screen, val label: String, val icon: ImageVector)

private val RailTabs = listOf(
    RailTab(Screen.Home, "首页", Icons.Rounded.Home),
    RailTab(Screen.Category, "分类", Icons.Rounded.Category),
    RailTab(Screen.Rank, "排行", Icons.Rounded.Leaderboard),
    RailTab(Screen.Bookshelf, "书架", Icons.Rounded.AutoStories),
)

@Composable
fun AppRoot(container: AppContainer, navigator: AppNavigator) {
    val screen = navigator.current
    val isRootTab = screen is Screen.Home ||
        screen is Screen.Category ||
        screen is Screen.Rank ||
        screen is Screen.Bookshelf ||
        screen is Screen.Settings

    if (isRootTab) {
        Row(Modifier.fillMaxSize()) {
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                RailTabs.forEach { tab ->
                    NavigationRailItem(
                        selected = screen == tab.screen,
                        onClick = { navigator.toTab(tab.screen) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        alwaysShowLabel = true,
                    )
                }
                NavigationRailItem(
                    selected = screen == Screen.Settings,
                    onClick = { navigator.toTab(Screen.Settings) },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = "设置") },
                    label = { Text("设置") },
                    alwaysShowLabel = true,
                )
            }
            Box(Modifier.weight(1f)) {
                ScreenHost(screen, container, navigator)
            }
        }
    } else {
        ScreenHost(screen, container, navigator)
    }
}

@Composable
private fun ScreenHost(screen: Screen, container: AppContainer, navigator: AppNavigator) {
    val openDetail: (ContentType, String) -> Unit = { type, pathWord ->
        navigator.push(Screen.Detail(type, pathWord))
    }
    val openReader: (ContentType, String, String, String, String) -> Unit = { type, pathWord, chapterId, title, cover ->
        navigator.push(
            when (type) {
                ContentType.MANGA -> Screen.MangaReader(pathWord, chapterId, title, cover)
                ContentType.NOVEL -> Screen.NovelReader(pathWord, chapterId, title, cover)
            }
        )
    }

    when (screen) {
        Screen.Home -> HomeScreen(
            container = container,
            onOpenSearch = { navigator.push(Screen.Search(it)) },
            onOpenDetail = openDetail,
            onOpenSectionMore = { key, title -> navigator.push(Screen.SectionMore(key, title)) },
        )
        Screen.Category -> CategoryScreen(container = container, onOpenDetail = openDetail)
        Screen.Rank -> RankScreen(container = container, onOpenDetail = openDetail)
        Screen.Bookshelf -> BookshelfScreen(container = container, onOpenDetail = openDetail)
        Screen.Settings -> SettingsScreen(container = container, onBack = { navigator.back() })
        is Screen.Search -> SearchScreen(
            container = container,
            initialType = screen.initialType,
            onBack = { navigator.back() },
            onOpenDetail = openDetail,
        )
        is Screen.SectionMore -> HomeSectionMoreScreen(
            container = container,
            sectionKey = screen.sectionKey,
            sectionTitle = screen.sectionTitle,
            onBack = { navigator.back() },
            onOpenDetail = openDetail,
        )
        is Screen.Detail -> DetailScreen(
            container = container,
            contentType = screen.contentType,
            pathWord = screen.pathWord,
            onBack = { navigator.back() },
            onOpenReader = openReader,
        )
        is Screen.MangaReader -> MangaReaderScreen(
            container = container,
            pathWord = screen.pathWord,
            chapterId = screen.chapterId,
            workTitle = screen.workTitle,
            workCover = screen.workCover,
            onBack = { navigator.back() },
        )
        is Screen.NovelReader -> NovelReaderScreen(
            container = container,
            pathWord = screen.pathWord,
            volumeId = screen.volumeId,
            workTitle = screen.workTitle,
            workCover = screen.workCover,
            onBack = { navigator.back() },
        )
    }
}
