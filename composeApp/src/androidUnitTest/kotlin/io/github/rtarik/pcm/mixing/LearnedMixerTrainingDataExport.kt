package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import io.github.rtarik.pcm.model.PaletteColor
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class LearnedMixerTrainingDataExport {

    @Test
    fun exportPhysicalBaselines() {
        val dataDir = resolveDataDir()
        val originalParams = SpectralData.params
        try {
            SpectralData.params = originalParams.copy(learnedMixerBlend = 0.0)
            augmentFile(dataDir, "curated.jsonl", "curated_with_physical.jsonl")
            augmentFile(dataDir, "synthetic.jsonl", "synthetic_with_physical.jsonl")
        } finally {
            SpectralData.params = originalParams
        }
    }

    private fun augmentFile(
        dataDir: Path,
        inputFileName: String,
        outputFileName: String,
    ) {
        val inputPath = dataDir.resolve(inputFileName)
        require(Files.exists(inputPath)) {
            "Missing $inputPath. Run the spectral.js export first."
        }
        val outputPath = dataDir.resolve(outputFileName)
        Files.createDirectories(outputPath.parent)

        Files.newBufferedReader(inputPath).use { reader ->
            Files.newBufferedWriter(outputPath).use { writer ->
                var lineCount = 0
                reader.forEachLine { line ->
                    if (line.isBlank()) return@forEachLine
                    val sample = json.decodeFromString<TrainingSample>(line)
                    val augmented = sample.copy(physical = physicalMixHex(sample))
                    writer.write(json.encodeToString(augmented))
                    writer.newLine()
                    lineCount += 1
                    if (lineCount % 1000 == 0) {
                        println("Processed $lineCount samples from $inputFileName")
                    }
                }
                println("Wrote $lineCount samples to $outputPath")
            }
        }
    }

    private fun physicalMixHex(sample: TrainingSample): String {
        val colors = sample.inputs.map { PaletteColor(hexToColor(it)) }
        val result = SubtractiveMixer.mix(colors, sample.parts)
            ?: error("Failed to mix ${sample.palette}/${sample.label}")
        return result.toHexString()
    }

    private fun hexToColor(hex: String): Color {
        val raw = hex.removePrefix("#")
        val value = when (raw.length) {
            6 -> "FF$raw"
            8 -> raw
            else -> error("Unsupported hex color: $hex")
        }
        return Color(value.toULong(16).toLong())
    }

    private fun resolveDataDir(): Path {
        val override = System.getenv("PCM_ML_DATA_DIR")
            ?: System.getProperty("pcm.ml.dataDir")
        val relative = override ?: "tools/ml-training/out/data"
        return Paths.get(relative).toAbsolutePath().normalize()
    }

    @Serializable
    private data class TrainingSample(
        val inputs: List<String>,
        val parts: List<Int>,
        val target: String,
        val source: String,
        val teacher: String,
        val category: String,
        val palette: String,
        val label: String,
        val physical: String? = null,
    )

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
