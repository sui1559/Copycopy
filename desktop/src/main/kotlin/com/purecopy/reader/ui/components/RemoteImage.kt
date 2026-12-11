package com.purecopy.reader.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jetbrains.skia.Image

/**
 * Minimal OkHttp + Skia image loader used in place of Coil on the desktop.
 * Strips credentials by relying on the shared content client configured in [AppContainer].
 */
object Images {

    @Volatile
    var clientProvider: () -> OkHttpClient = { OkHttpClient() }

    private val cache = object : LinkedHashMap<String, ImageBitmap>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean =
            size > 220
    }

    @Synchronized
    private fun memory(url: String): ImageBitmap? = cache[url]

    @Synchronized
    private fun store(url: String, bmp: ImageBitmap) {
        val it = cache.entries.iterator()
        if (cache.size >= 220 && it.hasNext()) {
            it.next()
            it.remove()
        }
        cache[url] = bmp
    }

    suspend fun load(url: String): ImageBitmap? {
        if (url.isBlank()) return null
        memory(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val resp = clientProvider().newCall(Request.Builder().url(url).get().build()).execute()
                val bytes = resp.use { it.body?.bytes() } ?: return@withContext null
                val img = Image.makeFromEncoded(bytes) ?: return@withContext null
                val bmp = img.toComposeImageBitmap()
                store(url, bmp)
                bmp
            } catch (e: Throwable) {
                null
            }
        }
    }
}

@Composable
fun RemoteImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.TopCenter,
    loading: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh))
    },
    error: @Composable () -> Unit = {
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.BrokenImage, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    },
) {
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    var settled by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url) {
        bitmap = Images.load(url)
        settled = true
    }

    when {
        bitmap != null -> Image(
            bitmap = bitmap!!,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
            alignment = alignment,
        )
        settled -> Box(modifier, contentAlignment = Alignment.Center) { error() }
        else -> Box(modifier) { loading() }
    }
}
