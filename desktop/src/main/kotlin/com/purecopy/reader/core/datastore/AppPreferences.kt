package com.purecopy.reader.core.datastore

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
enum class MangaReadMode(val label: String) {
    WEBTOON("条漫竖滑"),
    LEFT_TO_RIGHT("左到右翻页"),
    RIGHT_TO_LEFT("日漫右到左"),
}

@Serializable
enum class NovelPageMode(val label: String) {
    SCROLL("上下滚动"),
    SLIDE("左右平移"),
    COVER("覆盖翻页"),
}

@Serializable
enum class NovelThemePreset(
    val label: String,
    val backgroundHex: Long,
    val textHex: Long,
) {
    PAPER("纯白纸张", 0xFFFFFFFF, 0xFF1F2329),
    PARCHMENT("暖色羊皮", 0xFFF5ECD7, 0xFF3A2E20),
    GREEN("护眼豆沙", 0xFFCDE8D1, 0xFF1E3323),
    DARK("柔和暗夜", 0xFF1C1F24, 0xFFCFD6DF),
    AMOLED("纯黑省电", 0xFF000000, 0xFFB8C0CC),
}

@Serializable
enum class ProxyMode(val label: String) {
    NONE("直连 / 系统代理"),
    HTTP("HTTP 代理"),
    SOCKS5("SOCKS5 代理"),
}

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val convertTraditionalToSimplified: Boolean = true,
    val novelConvertT2S: Boolean = true,
    // Network
    val apiHost: String = "api.copy202601.com",
    val webHost: String = "copy4000.com",
    val cdnRegion: Int = 1,
    val appVersion: String = "3.1.1",
    val versionCode: String = "85",
    val optionalAuthKey: String = "",
    val proxyMode: ProxyMode = ProxyMode.NONE,
    val proxyHost: String = "127.0.0.1",
    val proxyPort: Int = 7890,
    val enableWebViewFallback: Boolean = true,
    val allowInsecureTls: Boolean = false,
    val enableSmartDoh: Boolean = false,
    val deviceId: String = "",
    // Manga reader
    val mangaReadMode: MangaReadMode = MangaReadMode.WEBTOON,
    val mangaVolumeKeyTurn: Boolean = true,
    val mangaKeepScreenOn: Boolean = true,
    val mangaShowStatusBar: Boolean = true,
    // Novel reader
    val novelPageMode: NovelPageMode = NovelPageMode.SLIDE,
    val novelTheme: NovelThemePreset = NovelThemePreset.PARCHMENT,
    val novelFontSizeSp: Float = 18f,
    val novelLineHeightMultiplier: Float = 1.65f,
    val novelParagraphSpacingDp: Float = 12f,
    val novelHorizontalPaddingDp: Float = 20f,
    val novelUseSerifFont: Boolean = false,
    val novelCustomFontPath: String = "",
    val novelVolumeKeyTurn: Boolean = true,
    // Account (optional, unused in MVP)
    val copyToken: String = "",
    val copyUsername: String = "",
    val copyNickname: String = "",
    val copyAvatar: String = "",
    // WebDAV (unused in MVP)
    val webDavUrl: String = "",
    val webDavUsername: String = "",
    val webDavPassword: String = "",
    val webDavRemoteDir: String = "PureCopy",
) {
    val isLoggedIn: Boolean get() = copyToken.isNotBlank()
}

/**
 * JSON-file backed replacement for the Android DataStore preferences.
 * Exposes a [StateFlow] so UI and network clients observe changes reactively.
 */
class AppPreferencesRepository(private val file: File) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings = runCatching {
        if (file.exists()) json.decodeFromString<AppSettings>(file.readText()) else AppSettings()
    }.getOrDefault(AppSettings())

    fun current(): AppSettings = _settings.value

    private suspend fun persist() = mutex.withLock {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(_settings.value))
        }
    }

    private suspend fun mutate(transform: (AppSettings) -> AppSettings) {
        _settings.value = transform(_settings.value)
        persist()
    }

    suspend fun ensureDeviceId(): String {
        val cur = _settings.value.deviceId
        if (cur.isNotBlank()) return cur
        val generated = UUID.randomUUID().toString().replace("-", "").take(16)
        mutate { it.copy(deviceId = generated) }
        return generated
    }

    suspend fun updateActiveApiHost(host: String) {
        val clean = host.trim().removePrefix("https://").removePrefix("http://").trimEnd('/')
        if (clean.isNotBlank()) mutate { it.copy(apiHost = clean) }
    }

    suspend fun updateTheme(mode: ThemeMode, dynamicColor: Boolean = true) {
        mutate { it.copy(themeMode = mode, dynamicColor = dynamicColor) }
    }

    suspend fun updateT2S(global: Boolean, novel: Boolean) {
        mutate { it.copy(convertTraditionalToSimplified = global, novelConvertT2S = novel) }
    }

    suspend fun updateMangaReader(
        mode: MangaReadMode,
        volumeKeyTurn: Boolean,
        keepScreenOn: Boolean,
        showStatusBar: Boolean,
    ) {
        mutate {
            it.copy(
                mangaReadMode = mode,
                mangaVolumeKeyTurn = volumeKeyTurn,
                mangaKeepScreenOn = keepScreenOn,
                mangaShowStatusBar = showStatusBar,
            )
        }
    }

    suspend fun updateNovelReader(
        pageMode: NovelPageMode,
        theme: NovelThemePreset,
        fontSizeSp: Float,
        lineHeight: Float,
        paragraphSpacingDp: Float,
        horizontalPaddingDp: Float,
        useSerifFont: Boolean,
        convertT2S: Boolean,
        customFontPath: String = "",
        volumeKeyTurn: Boolean = true,
    ) {
        mutate {
            it.copy(
                novelPageMode = pageMode,
                novelTheme = theme,
                novelFontSizeSp = fontSizeSp.coerceIn(12f, 32f),
                novelLineHeightMultiplier = lineHeight.coerceIn(1.2f, 2.4f),
                novelParagraphSpacingDp = paragraphSpacingDp.coerceIn(4f, 32f),
                novelHorizontalPaddingDp = horizontalPaddingDp.coerceIn(8f, 40f),
                novelUseSerifFont = useSerifFont,
                novelConvertT2S = convertT2S,
                novelCustomFontPath = customFontPath,
                novelVolumeKeyTurn = volumeKeyTurn,
            )
        }
    }
}
