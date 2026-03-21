package io.github.rtarik.pcm.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Color
import io.github.rtarik.pcm.model.Palette
import io.github.rtarik.pcm.model.PaletteColor
import io.github.rtarik.pcm.platform.appStoragePath
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Single source of truth for all palettes (default + user-created).
 * User palettes are persisted as JSON to the app's file storage.
 */
object PaletteRepository {

    /** Maximum number of colours allowed in a palette. */
    const val MAX_PALETTE_SIZE = 16

    private const val FILE_NAME = "user_palettes.json"

    private val json = Json { prettyPrint = true }

    private val _palettes = mutableStateListOf<Palette>()

    /** All palettes, defaults first then user-created. */
    val palettes: List<Palette> get() = _palettes

    /** White and Black colours that every user palette starts with. */
    val mandatoryColors = listOf(
        PaletteColor(Color(0xFFFFFFFF)), // White
        PaletteColor(Color(0xFF101010)), // Black
    )

    private var initialised = false

    /** Must be called once at app startup, after platform context is available. */
    fun init() {
        if (initialised) return
        initialised = true
        _palettes.addAll(defaultPalettes)
        _palettes.addAll(loadUserPalettes())
    }

    /** Create a new user palette with mandatory White and Black. */
    fun createPalette(name: String): Palette {
        val palette = Palette(
            id = Palette.generateId(),
            name = name,
            colors = mandatoryColors.toList(),
            isDefault = false,
        )
        _palettes.add(palette)
        persist()
        return palette
    }

    /** Delete a user palette. Default palettes cannot be deleted. */
    fun deletePalette(paletteId: String) {
        _palettes.removeAll { it.id == paletteId && !it.isDefault }
        persist()
    }

    /** Restore a previously deleted palette (for undo). */
    fun restorePalette(palette: Palette, colors: List<PaletteColor>) {
        _palettes.add(palette.copy(colors = colors))
        persist()
    }

    /** Replace the colour list of a user palette. Default palettes cannot be modified. */
    fun updatePaletteColors(paletteId: String, colors: List<PaletteColor>) {
        val index = _palettes.indexOfFirst { it.id == paletteId }
        if (index < 0) return
        val palette = _palettes[index]
        if (palette.isDefault) return
        _palettes[index] = palette.copy(colors = colors)
        persist()
    }

    // ── Persistence ──────────────────────────────────────────────────────────

    private fun filePath(): String = "${appStoragePath()}/$FILE_NAME"

    private fun persist() {
        try {
            val userPalettes = _palettes.filter { !it.isDefault }
            val data = json.encodeToString(userPalettes)
            writeFile(filePath(), data)
        } catch (_: Exception) {
            // Best-effort persistence; swallow errors.
        }
    }

    private fun loadUserPalettes(): List<Palette> {
        return try {
            val data = readFile(filePath()) ?: return emptyList()
            json.decodeFromString<List<Palette>>(data)
        } catch (_: Exception) {
            emptyList()
        }
    }
}

// Simple file I/O via expect/actual would work, but since we only need
// two operations, we use platform-agnostic Kotlin I/O where possible.
// For KMP, we write minimal helpers.

internal expect fun writeFile(path: String, content: String)
internal expect fun readFile(path: String): String?
