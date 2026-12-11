package com.purecopy.reader.di

import com.purecopy.reader.core.datastore.AppPreferencesRepository
import com.purecopy.reader.core.network.HostHealthManager
import com.purecopy.reader.core.network.NetworkClientManager
import com.purecopy.reader.data.repository.LibraryRepository
import com.purecopy.reader.domain.source.ContentSource
import com.purecopy.reader.source.copymanga.CopyMangaSource
import com.purecopy.reader.ui.components.Images
import java.io.File

/**
 * Manual dependency container for the desktop app.
 * Mirrors the Android Hilt graph without the annotation processor.
 */
class AppContainer {

    val dataDir: File = run {
        val base = System.getenv("APPDATA")
            ?.takeIf { it.isNotBlank() }
            ?: System.getProperty("user.home")
        File(base, "CopyCopy").apply { mkdirs() }
    }

    val prefs = AppPreferencesRepository(File(dataDir, "settings.json"))
    val hostHealth = HostHealthManager()
    val network = NetworkClientManager(dataDir, prefs, hostHealth)
    val source: ContentSource = CopyMangaSource(network, hostHealth, prefs)
    val library = LibraryRepository(File(dataDir, "library.json"), source)

    init {
        Images.clientProvider = { network.imageClient }
    }
}
