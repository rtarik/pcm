package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import io.github.rtarik.pcm.model.PaletteColor
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.test.Test
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class LearnedMixerModelComparison {

    private data class Metrics(
        val mean: Double,
        val p95: Double,
        val max: Double,
        val worstLabel: String,
    )

    private data class MixSample(
        val inputs: List<Color>,
        val parts: List<Int>,
        val target: Color,
        val palette: String,
        val label: String,
    )

    private data class ScoredSample(
        val deltaE: Double,
        val predicted: Color,
        val sample: MixSample,
    )

    @Test
    fun compare() {
        val originalParams = SpectralData.params
        val samples = loadSamples()
        try {
            val physicalParams = originalParams.copy(learnedMixerBlend = 0.0)
            val learnedOnlyParams = originalParams.copy(learnedMixerBlend = 1.0)
            val activeParams = originalParams

            println("Learned weights enabled: ${LearnedMixerModel.isAvailable}")
            println("Active learnedMixerBlend: ${fmt4(activeParams.learnedMixerBlend)}")
            println("Dataset samples: ${samples.size}")
            println()

            val physicalScores = scoreDataset(samples, physicalParams)
            printMetrics("Physical only", metricsOf(physicalScores))

            val learnedScores = scoreDataset(samples, learnedOnlyParams)
            printMetrics("Learned only", metricsOf(learnedScores))

            val activeScores = scoreDataset(samples, activeParams)
            printMetrics("Current blend", metricsOf(activeScores))

            println()
            println("Key curated mixes:")
            for (key in KEY_MIXES) {
                val sample = samples.firstOrNull { "${it.palette}/${it.label}" == key } ?: continue
                val physical = mixSample(sample, physicalParams)
                val learned = mixSample(sample, learnedOnlyParams)
                val active = mixSample(sample, activeParams)
                println(
                    "  ${key.padEnd(32)} " +
                        "physical=${physical.toHexString()} " +
                        "learned=${learned.toHexString()} " +
                        "active=${active.toHexString()} " +
                        "target=${sample.target.toHexString()} " +
                        "activeΔE=${fmt4(deltaE(active, sample.target))}"
                )
            }

            println()
            println("Top 12 current-blend failures:")
            for (row in activeScores.sortedByDescending { it.deltaE }.take(12)) {
                println(
                    "  ΔE=${fmt4(row.deltaE).padStart(7)}  " +
                        "${row.predicted.toHexString()} vs ${row.sample.target.toHexString()}  " +
                        "${row.sample.palette}/${row.sample.label}"
                )
            }
        } finally {
            SpectralData.params = originalParams
        }
    }

    private fun loadSamples(): List<MixSample> {
        val dataDir = resolveDataDir()
        val preferred = dataDir.resolve("curated_with_physical.jsonl")
        val fallback = dataDir.resolve("curated.jsonl")
        return when {
            Files.exists(preferred) -> loadJsonlSamples(preferred)
            Files.exists(fallback) -> loadJsonlSamples(fallback)
            else -> {
                println("Generated curated JSONL not found, falling back to GroundTruthDataset.")
                GroundTruthDataset.samples.map { sample ->
                    MixSample(
                        inputs = sample.inputs,
                        parts = List(sample.inputs.size) { 1 },
                        target = sample.target,
                        palette = sample.palette,
                        label = sample.label,
                    )
                }
            }
        }
    }

    private fun loadJsonlSamples(path: Path): List<MixSample> {
        return Files.newBufferedReader(path).use { reader ->
            reader.lineSequence()
                .filter { it.isNotBlank() }
                .map { json.decodeFromString<TrainingSample>(it) }
                .map { sample ->
                    MixSample(
                        inputs = sample.inputs.map(::hexToColor),
                        parts = sample.parts,
                        target = hexToColor(sample.target),
                        palette = sample.palette,
                        label = sample.label,
                    )
                }
                .toList()
        }
    }

    private fun resolveDataDir(): Path {
        val override = System.getenv("PCM_ML_DATA_DIR")
            ?: System.getProperty("pcm.ml.dataDir")
        if (override != null) {
            return Paths.get(override).toAbsolutePath().normalize()
        }

        val cwd = Paths.get("").toAbsolutePath().normalize()
        var current: Path? = cwd
        while (current != null) {
            val candidate = current.resolve("tools/ml-training/out/data").normalize()
            if (Files.exists(candidate.resolve("curated_with_physical.jsonl")) || Files.exists(candidate.resolve("curated.jsonl"))) {
                return candidate
            }
            current = current.parent
        }

        return cwd.resolve("tools/ml-training/out/data").normalize()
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

    private fun printMetrics(label: String, metrics: Metrics) {
        println(label)
        println("  mean ΔE: ${fmt4(metrics.mean)}")
        println("  p95  ΔE: ${fmt4(metrics.p95)}")
        println("  max  ΔE: ${fmt4(metrics.max)}")
        println("  worst  : ${metrics.worstLabel}")
        println()
    }

    private fun scoreDataset(samples: List<MixSample>, params: MixingParameters): List<ScoredSample> =
        samples.map { sample ->
            val predicted = mixSample(sample, params)
            ScoredSample(
                deltaE = deltaE(predicted, sample.target),
                predicted = predicted,
                sample = sample,
            )
        }

    private fun mixSample(sample: MixSample, params: MixingParameters): Color {
        SpectralData.params = params
        return SubtractiveMixer.mix(
            colors = sample.inputs.map(::PaletteColor),
            parts = sample.parts,
        ) ?: error("Failed to mix ${sample.palette}/${sample.label}")
    }

    private fun metricsOf(scores: List<ScoredSample>): Metrics {
        val deltas = scores.map { it.deltaE }.sorted()
        val worst = scores.maxByOrNull { it.deltaE }
        return Metrics(
            mean = deltas.average(),
            p95 = percentile(deltas, 0.95),
            max = deltas.lastOrNull() ?: 0.0,
            worstLabel = worst?.let { "${it.sample.palette}/${it.sample.label}" } ?: "NONE",
        )
    }

    private fun percentile(sortedValues: List<Double>, fraction: Double): Double {
        if (sortedValues.isEmpty()) return 0.0
        val index = (sortedValues.lastIndex * fraction.coerceIn(0.0, 1.0)).roundToInt()
        return sortedValues[index.coerceIn(0, sortedValues.lastIndex)]
    }

    private fun fmt4(v: Double): String {
        val scaled = (v * 10000).roundToInt()
        val intPart = scaled / 10000
        val fracPart = (scaled % 10000).let { if (it < 0) -it else it }
        return "$intPart.${fracPart.toString().padStart(4, '0')}"
    }

    private fun srgbToLinear(v: Float): Double {
        val d = v.toDouble()
        return if (d <= 0.04045) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
    }

    private fun colorToXyz(c: Color): DoubleArray {
        val r = srgbToLinear(c.red)
        val g = srgbToLinear(c.green)
        val b = srgbToLinear(c.blue)
        return doubleArrayOf(
            0.4123907992659593 * r + 0.3575843393838777 * g + 0.1804807884018343 * b,
            0.21263900587151033 * r + 0.7151686787677553 * g + 0.07219231536073373 * b,
            0.019330818715591832 * r + 0.11919477979462595 * g + 0.9505321522496605 * b,
        )
    }

    private fun xyzToLab(xyz: DoubleArray): DoubleArray {
        fun f(t: Double): Double = if (t > 0.008856) cbrt(t) else 7.787 * t + 16.0 / 116.0
        val fx = f(xyz[0] / 0.95047)
        val fy = f(xyz[1] / 1.00000)
        val fz = f(xyz[2] / 1.08883)
        return doubleArrayOf(
            116.0 * fy - 16.0,
            500.0 * (fx - fy),
            200.0 * (fy - fz),
        )
    }

    private fun deltaE(a: Color, b: Color): Double {
        val labA = xyzToLab(colorToXyz(a))
        val labB = xyzToLab(colorToXyz(b))
        val dL = labA[0] - labB[0]
        val da = labA[1] - labB[1]
        val db = labA[2] - labB[2]
        return sqrt(dL * dL + da * da + db * db)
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
        private val KEY_MIXES = listOf(
            "primary/red+blue",
            "extra/pureRed+pureBlue",
            "extra/pureYellow+pureMagenta",
            "primary/yellow+blue",
            "primary/yellow+blue@1:2",
            "primary/blue+white",
            "primary/blue+black@1:2",
            "modern/cyan+magenta",
            "oils/crimson+phthaloBlue",
            "oils/crimson+prussianBlue",
            "oils/yellow+phthaloBlue",
            "industrial/yellow+anthracite",
        )

        private val json = Json {
            ignoreUnknownKeys = true
        }
    }
}
