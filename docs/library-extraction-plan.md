# Paint Mixer Library Extraction Plan

This document tracks the extraction of the paint-mixing engine from this app into a dedicated library repository.

## Goals

- Move the extracted mixer into its own standalone repository.
- Publish a JavaScript alpha package first, with a stable runtime API.
- Publish the Kotlin package after the JavaScript alpha has been refined through landing-page use.
- Validate the published packages through real consumers:
  - Kotlin in this app
  - JavaScript in the landing page
- After alpha, focus the next phase on model accuracy:
  - alternative base-model experiments
  - curated data improvements for residual training

## Scope Decisions

- Runtime library first, training workflow second.
- Public v1 surface stays narrow: inference only.
- Training, evaluation, and fine-tuning live in repo tooling, not in the main package API.
- Model artifacts and fixtures should be language-neutral so Kotlin and JavaScript can share them.
- Repository extraction and alpha packaging now take priority over more model-quality tooling expansion.
- JavaScript and Kotlin should both remain first-class runtime targets under the same artifact contract.
- The standalone repository and published packages will use the MIT license.

## Priority Order

1. Finish shaping `spectralnn-paint-mixer/` as a standalone repository candidate.
2. Move it into its own git repository.
3. Publish the JavaScript alpha package and validate it through the landing page.
4. Refine accuracy and ergonomics in the standalone repo through base-model experiments and data curation.
5. Publish the Kotlin package and validate it in this app.
6. Once the library packages are in a good place, shift focus back to the app:
   - swapping or improving the base physical model
   - curating better residual-training data
   - comparing candidate artifacts before promotion

## Success Criteria

- A standalone `spectralnn-paint-mixer` repository can replace the current staged directory.
- Published alpha packages can be consumed by real consumers without source inclusion.
- A published JavaScript package can back the landing page demo.
- The standalone repo can iterate on model accuracy safely while the landing page serves as the main JS validation surface.
- A published Kotlin package can later replace the app's internal mixer implementation.
- Shared fixture tests pass against the published Kotlin and JavaScript packages.
- Model artifacts are versioned and portable across language runtimes.
- Adding new ground-truth samples does not require changing the public runtime API.
- The post-alpha accuracy track can iterate on base models and residual training without destabilizing the public API.

## Current Status

- [x] Stop model tuning and freeze the current trained baseline for extraction work.
- [x] Decide on Kotlin and JavaScript as first-class runtime targets.
- [x] Decide on validation strategy for Kotlin and JavaScript.
- [x] Decide to keep training and fine-tuning as tooling rather than public runtime API.
- [x] Seed this tracker with an initial extraction design based on the current app code.
- [x] Define the first public Kotlin API.
- [x] Define the first language-neutral model artifact format.
- [x] Decide what remains in this app after extraction.
- [x] Create the new repository scaffold.
- [x] Port the core Kotlin mixing runtime into the staged repository.
- [x] Replace the temporary embedded weights bridge with canonical artifact-backed loading.
- [x] Add shared baseline fixture tests in the staged repository.
- [x] Add app-side source integration adapters around the extracted Kotlin mixer.
- [x] Add local publish wiring for Kotlin package validation.
- [x] Publish and validate the Kotlin package in this app.
- [x] Split the extracted Kotlin runtime into explicit base-engine and residual-correction pipeline stages.
- [x] Start the JavaScript runtime port with shared artifact loading, residual-stage inference, and Node parity tests.
- [x] Draft and track the landing-page/demo plan for JavaScript validation.
- [x] Build the local landing page demo on top of the extracted JavaScript runtime.
- [x] Extract the first cut of dataset export, training, and artifact-refresh tooling into the staged repo.
- [x] Replace the remaining app-coupled physical-baseline and compare helpers with staged evaluation tooling.
- [x] Add a stable ground-truth data format.
- [x] Add validation tooling for new samples.
- [x] Add ground-truth merge tooling so approved samples can feed training/evaluation inputs automatically.
- [x] Add candidate-artifact comparison/reporting on top of the standalone evaluation path.
- [x] Expand the bootstrap ground-truth corpus beyond the initial parity seed.
- [ ] Move `spectralnn-paint-mixer/` into its own standalone git repository.
- [ ] Finish JavaScript alpha-release metadata, packaging docs, and public repo/package links.
- [ ] Publish the JavaScript alpha package and validate it through the landing page.
- [ ] Continue model-quality iteration in the standalone repo:
  - evaluate alternative base models behind `BaseMixEngine`
  - curate higher-quality residual-training samples
  - compare candidate artifacts before promoting a new baseline
- [ ] Finish Kotlin publish metadata and docs after the JavaScript alpha stabilizes.
- [ ] Publish the Kotlin package and validate it in this app.

## Recommended Repo Shape

Use a monorepo with clear runtime/artifact/tooling boundaries:

- `packages/kotlin`
- `packages/js`
- `artifacts/model`
- `artifacts/fixtures`
- `tools/training`
- `tools/eval`
- `docs`

Current staged scaffold location:

- `spectralnn-paint-mixer/`

Staging note:

- The scaffold currently lives inside the `pcm` repo because the active workspace only allows writes here.
- It is intended to be moved into its own standalone repository once the extraction shape is stable.

## Extraction Inventory

### Strong extraction candidates

These are the main Kotlin runtime files that already contain reusable engine logic:

- `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/SubtractiveMixer.kt`
- `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/SpectralData.kt`
- `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/LearnedMixerModel.kt`
- `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/LearnedMixerModelWeights.kt`
- `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/MixingParameters.kt`

### App-coupled pieces that should not become the public library surface

These are useful references, but should be replaced or redesigned during extraction:

- `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/model/PaletteColor.kt`
- `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/ColorExt.kt`

### Main coupling to remove

The current runtime depends on:

- `androidx.compose.ui.graphics.Color`
- app model type `PaletteColor`

The new library should use a library-native color value type instead of Compose UI types.

### Move / replace / stay matrix

| Current file | Action | Notes |
| --- | --- | --- |
| `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/SubtractiveMixer.kt` | Move | Likely becomes the main runtime entry point after decoupling from Compose `Color` and `PaletteColor`. |
| `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/SpectralData.kt` | Move | Core physical-mixing engine. Keep public surface small and this implementation mostly internal. |
| `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/LearnedMixerModel.kt` | Move | Core learned correction layer. Keep internal in the extracted library. |
| `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/LearnedMixerModelWeights.kt` | Replace | Use it as the frozen baseline source, but move toward a versioned artifact instead of generated Kotlin source as the long-term model format. |
| `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/MixingParameters.kt` | Move | Good candidate for internal config defaults plus artifact metadata. |
| `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/model/PaletteColor.kt` | Replace | App model only. Replace with a library-native color/input type. |
| `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/ColorExt.kt` | Replace | Recreate only the useful color-format helpers on top of the new library color type. |

### Existing validation assets

These are good starting points for extraction parity tests:

- `composeApp/src/commonTest/kotlin/io/github/rtarik/pcm/mixing/SubtractiveMixerTest.kt`
- `composeApp/src/commonTest/kotlin/io/github/rtarik/pcm/mixing/ParameterComparison.kt`

## Proposed Runtime Boundaries

### Public runtime package

Should expose only:

- a library-native color type
- a small mix request/input type
- a single runtime entry point such as `mix(...)`
- optional configuration only if it is truly stable and necessary

### Internal/runtime implementation

Should contain:

- spectral mixing logic
- learned-model inference logic
- model loading / weight application
- color-space conversion helpers

### Tooling only

Should contain:

- dataset export
- baseline generation
- training
- evaluation
- fine-tuning from checkpoints
- ground-truth ingestion and validation

## App Boundary Decision

Step 3 is now considered complete.

### Moves to the new library repo

These do not belong to the app long-term:

- core mixing runtime:
  - `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/SubtractiveMixer.kt`
  - `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/SpectralData.kt`
  - `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/LearnedMixerModel.kt`
  - `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/MixingParameters.kt`
- model artifact loading, replacing:
  - `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/LearnedMixerModelWeights.kt`
- training and evaluation tooling:
  - `tools/dataset-generator/**`
  - `tools/ml-training/**`
- fixture and model-quality datasets:
  - `composeApp/src/commonTest/kotlin/io/github/rtarik/pcm/mixing/GroundTruthDataset.kt`
- mixer correctness and parity tests:
  - `composeApp/src/commonTest/kotlin/io/github/rtarik/pcm/mixing/SubtractiveMixerTest.kt`
  - `composeApp/src/commonTest/kotlin/io/github/rtarik/pcm/mixing/ParameterComparison.kt`
  - `composeApp/src/androidUnitTest/kotlin/io/github/rtarik/pcm/mixing/LearnedMixerModelComparison.kt`
  - `composeApp/src/androidUnitTest/kotlin/io/github/rtarik/pcm/mixing/LearnedMixerTrainingDataExport.kt`

### Stays in this app

These remain app-owned:

- palette domain models and persistence:
  - `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/model/Palette.kt`
  - `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/model/PaletteColor.kt`
  - `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/data/PaletteRepository.kt`
- app-curated palette catalogs and resources:
  - `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/data/DefaultPalettes.kt`
  - `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/data/PresetPalettes.kt`
- decomposition and its current tests, to be revisited separately from library extraction:
  - `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/ColorDecomposer.kt`
  - its `DecompositionSolution` and `DecompositionResult` types currently defined in the same file
  - `composeApp/src/commonTest/kotlin/io/github/rtarik/pcm/mixing/ColorDecomposerTest.kt`
- UI and app flow:
  - `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/ui/**`
  - purchase/pro gating and other app product logic such as `TubeRepository`
- app-side adapters between Compose/app models and the library API

### Decomposer status during extraction

`ColorDecomposer` is explicitly out of scope for the library extraction.

- the library should stay focused on the mixing engine only
- decomposition needs its own revisit because it is currently out of sync with the mixer and not producing acceptable results
- if decomposition slows or complicates the extraction, it is acceptable to temporarily mute the feature in the app until we return to app-focused work

### App adapters that should exist after extraction

The app should own small conversion helpers such as:

- `PaletteColor` -> `SrgbColor`
- `List<PaletteColor> + List<Int>` -> `List<MixPortion>`
- `SrgbColor` -> Compose `Color`

This keeps the published library free of Compose and app models.

### Test split after extraction

After extraction, tests should be split intentionally:

- library repo:
  - runtime correctness tests
  - artifact loader tests
  - fixture parity tests
  - training/evaluation regression tests
- app repo:
  - integration smoke tests proving the published Kotlin package works inside the app
  - app-specific UI and flow tests

### End-state for this app repo

After the Kotlin extraction is complete, this app should no longer be the source of truth for:

- model weights
- training scripts
- dataset generation
- mixer correctness fixtures

Instead, it should depend on the published library package and keep only the app-specific integration code around it.

Decomposition remains an app concern until it is deliberately redesigned.

## JavaScript Port Status

The JavaScript port has now started, but it is intentionally landing in honest slices rather than pretending the full Kotlin runtime is already mirrored.

### Done in the first JS slice

- package scaffold in `spectralnn-paint-mixer/packages/js`
- shared runtime value types:
  - `SrgbColor`
  - `MixPortion`
- explicit pipeline runtime:
  - `PipelinePaintMixer`
  - `ResidualCorrectionModel`
  - `BaseMixEngine`
- canonical artifact parsing into a compact runtime shape
- bundled baseline artifact copy for package-local loading
- learned residual correction inference ported from Kotlin
- Node-based parity tests for:
  - artifact shape
  - pipeline behavior
  - residual correction against frozen report fixtures
- JavaScript port of the `spectral_ks_v1` base engine
- end-to-end curated fixture parity for the bundled default mixer

### Done after the initial JS slice

- browser-safe bundled artifact loading for the default model
- end-to-end JavaScript demo validation against the in-repo landing page
- GitHub Pages-oriented site build/deploy scaffolding in `apps/site`

### Intentionally still pending

- publishing the JavaScript package
- validating the landing page against the published package rather than in-repo source consumption

### Why the current JS slice stops here

The current baseline artifact is tagged for `spectral_ks_v1`, and the JavaScript runtime now matches that contract. The remaining work is no longer model/runtime parity. It is release polish: package publishing, validating the demo against the published package, and tightening the browser/demo experience.

Landing-page planning is now tracked separately in:

- `spectralnn-paint-mixer/docs/landing-page-plan.md`

## Kotlin V1 API Decision

Step 1 is now considered complete. The Kotlin v1 API should stay intentionally small and avoid app/UI types.

```kotlin
data class SrgbColor private constructor(
    val red: Float,
    val green: Float,
    val blue: Float,
) {
    companion object {
        fun fromUnitRgb(red: Float, green: Float, blue: Float): SrgbColor
        fun fromRgb8(red: Int, green: Int, blue: Int): SrgbColor
        fun fromHex(hex: String): SrgbColor
    }

    fun toHexString(): String
}

data class MixPortion(
    val color: SrgbColor,
    val parts: Int,
)

interface PaintMixer {
    fun mixOrNull(portions: List<MixPortion>): SrgbColor?
}

object PaintMixers {
    fun default(): PaintMixer
}
```

Notes:

- `SrgbColor` replaces Compose `Color` in the public surface.
- `SrgbColor` is opaque-only. Alpha is intentionally excluded because the library models paint mixtures, not UI compositing.
- `SrgbColor` owns validation so callers cannot construct out-of-range channel values.
- `MixPortion.parts` must be strictly positive.
- `mixOrNull(...)` returns `null` only when the input list is empty after the caller filters out inactive colors.
- We intentionally do not expose the app's current split-list shape `mix(colors, parts)` because it permits length mismatches and zero-weight placeholders.
- `MixingParameters` should stay internal for v1 unless we find a truly stable subset worth exposing.
- `PaintMixers.default()` should return the bundled frozen baseline model.

### App integration note

The app should keep Compose-specific adapters on the app side, for example:

- `PaletteColor` -> `MixPortion`
- Compose `Color` -> `SrgbColor`
- `SrgbColor` -> Compose `Color`

That keeps the library UI-agnostic while still making app integration straightforward.

### Why this API shape

- It removes the current `colors` plus `parts` list mismatch hazard.
- It makes the public surface portable to JavaScript and future languages.
- It keeps the main entry point tiny while leaving room for future artifact-loading factories.
- It matches the actual use case in the app and tests: mix opaque paint colors by weighted portions and get one opaque result back.

## Artifact Direction

Step 2 is now considered complete.

### Decision

Use a canonical JSON artifact as the cross-language source of truth.

- The current `.npz` format remains a training/checkpoint format only.
- The current generated Kotlin file remains a temporary app/runtime embedding format only.
- The new library repo should treat JSON as the canonical published model artifact.

### Why JSON

- Kotlin can read it without NumPy-specific tooling.
- JavaScript can use it directly in Node and the browser.
- The current network is small enough that JSON size is acceptable for v1.
- It makes the runtime contract explicit instead of burying it in trainer code and generated Kotlin source.

### Why not `.npz` as the canonical public artifact

- It is Python/NumPy-centric.
- Browser-side JavaScript support would require extra loader work for little benefit at the current model size.
- Kotlin would need a custom binary reader anyway, so we would still be doing portability work.

### Why not generated Kotlin as the canonical artifact

- It is not language-neutral.
- It hides the model contract inside source code rather than a portable artifact.
- JavaScript would still need a second source of truth.

### Canonical artifact shape

Suggested file:

- `artifacts/model/baseline-v1/model.json`

Suggested top-level fields:

- `artifactVersion`
- `modelId`
- `createdAt`
- `runtimeContract`
- `trainingSummary`
- `mixingParameters`
- `normalization`
- `network`
- `provenance`

### `runtimeContract`

This section makes the implicit runtime assumptions explicit:

- `colorSpace`: `srgb`
- `internalColorSpace`: `linear_srgb`
- `modelOutputSpace`: `oklab_residual`
- `maxColors`: `3`
- `featureSchemaVersion`
- `featureLayout`
- `supportsResidualPhysicalInput`: `true`

Initial `featureLayout` for the current model:

- `slot0_r`
- `slot0_g`
- `slot0_b`
- `slot0_weight`
- `slot1_r`
- `slot1_g`
- `slot1_b`
- `slot1_weight`
- `slot2_r`
- `slot2_g`
- `slot2_b`
- `slot2_weight`
- `active_count_ratio`
- `mean_r`
- `mean_g`
- `mean_b`
- `mean_luminance`
- `violet_stress`
- `yellow_blue_stress`
- `dark_stress`
- `physical_oklab_l`
- `physical_oklab_a`
- `physical_oklab_b`

### `trainingSummary`

This should carry human-meaningful baseline metadata, not just tensor shapes:

- curated train count
- curated holdout count
- synthetic train count
- synthetic val count
- curated full mean/p95/max
- curated holdout mean/p95/max
- warm-start source kind

### `mixingParameters`

This section should serialize the current defaults from:

- `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/MixingParameters.kt`

These are not present in the `.npz` checkpoint today, so the artifact exporter will need to source them explicitly.

### `normalization`

Store:

- `featureMean`
- `featureStd`
- `targetMean`
- `targetStd`

These map directly to the current checkpoint keys:

- `feature_mean`
- `feature_std`
- `target_mean`
- `target_std`

### `network`

Store:

- `architecture`: `mlp`
- `activation`: `tanh`
- `inputDim`
- `hiddenDims`
- `outputDim`
- `weights`

Suggested `weights` payload:

- `w1`
- `b1`
- `w2`
- `b2`
- `w3`
- `b3`

Nested JSON arrays are fine for v1.

### `provenance`

Include enough information to trace where the artifact came from:

- source checkpoint path or id
- source training script version or commit hash when available
- source app/runtime baseline id

Initial source materials in this repo:

- `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/LearnedMixerModelWeights.kt`
- `tools/ml-training/out/latest_checkpoint.npz`

### Packaging rule

- JSON is the canonical source of truth.
- Language runtimes may generate optimized wrappers from it later, but those wrappers must be derived artifacts, not the source of truth.

### Follow-on implementation tasks

- Add an exporter that emits the canonical JSON artifact from the current checkpoint plus `MixingParameters`.
- Add a Kotlin loader for the canonical artifact.
- Add fixture tests that validate artifact-loaded inference against the current frozen baseline.
- Later add a JavaScript loader against the exact same JSON.

## Ground-Truth Direction

Ground-truth additions should be append-only and metadata-rich.

Each example should eventually capture:

- paint identifiers
- mix ratio
- target color
- source or rationale
- optional capture/lighting notes
- optional confidence or review status

This data should feed both:

- evaluation fixtures
- fine-tuning data merges

Current staged format:

- dataset manifest in `artifacts/ground-truth/v1/manifest.json`
- append-only samples in `artifacts/ground-truth/v1/samples.jsonl`
- each sample records:
  - `id`
  - `sourceType`
  - `reviewStatus`
  - `category`
  - `palette`
  - `label`
  - ordered `inputs` with `paintId`, `paintLabel`, `colorHex`, and `parts`
  - `targetHex`
  - metadata-rich `source`
  - optional notes

## Phased Plan

### Phase 1: Extraction design

- [x] Identify the current runtime files that belong in the library.
- [x] Identify app-specific coupling that must be removed.
- [x] Define the library-native color type.
- [x] Define the narrow Kotlin public API.
- [x] Define the first artifact format and loading strategy.
- [x] Decide what remains in this app after extraction.

### Phase 2: New repo scaffold

- [x] Create the new repository.
- [x] Add monorepo layout for `packages`, `artifacts`, `tools`, and `docs`.
- [x] Copy or port the Kotlin runtime implementation.
- [x] Add fixture tests around the frozen baseline artifact.

### Current staged runtime status

What is already ported into `spectralnn-paint-mixer/packages/kotlin`:

- core mixing runtime
- spectral engine
- learned correction layer
- mixing parameter defaults
- a working public `PaintMixer` entry point over `SrgbColor` and `MixPortion`
- canonical artifact generation plus staged artifact-backed loading

What changed in the latest pass:

- canonical artifact now lives at `spectralnn-paint-mixer/artifacts/model/baseline-v1/model.json`
- canonical fixture set now lives at `spectralnn-paint-mixer/artifacts/fixtures/baseline-v1/curated-parity.json`
- staged Kotlin runtime now parses a generated bundled JSON wrapper derived from that artifact
- the old copied weight-array implementation has been replaced by a thin facade over the parsed artifact
- staged JVM tests now validate compact curated fixtures against the frozen baseline envelope and baseline output hexes
- `pcm` now consumes the staged Kotlin module as a source dependency, with app-owned adapters bridging `PaletteColor` and Compose `Color` to the library API
- `pcm` can now switch between source inclusion and published-coordinate validation through a Gradle property
- local publish plus app validation now works end to end using `spectralnn-paint-mixer/out/m2-local` and `-PpaintMixer.usePublished=true`
- the default mixer is now explicitly modeled as `base engine -> residual correction`, with the bundled artifact recording the base engine id it was trained against

Current limitation:

- the runtime still uses a generated Kotlin JSON wrapper as the packaging bridge instead of loading the artifact directly from multiplatform resources
- that is acceptable for now because the JSON artifact is already the source of truth and the Kotlin wrapper is derived from it
- the shared fixture harness is currently exercised through JVM tests first; JavaScript parity will reuse the same fixture file later

### Phase 3: Kotlin MVP

- [x] Publish a Kotlin package locally.
- [x] Replace the app's source dependency / wrapper validation path with the published dependency.
- [x] Verify parity against the app's current behavior.
- [ ] Prepare first public release documentation.

### Phase 4: Fine-tuning workflow

- [x] Add a stable ground-truth data format.
- [x] Add validation tooling for new samples.
- [x] Add fine-tune-from-checkpoint tooling in the new repo.
- [x] Add ground-truth merge tooling for approved samples.
- [x] Add comparison tooling for candidate artifacts versus the frozen baseline.

### Phase 5: JavaScript port

- [x] Port the runtime to JavaScript using the same artifact.
- [x] Reuse the shared fixture corpus for parity tests.
- [x] Build the landing page demo on top of the JavaScript package in-repo.
- [ ] Publish the JavaScript package.
- [ ] Validate the landing page against the published package.

### Current staged tooling status

What is now extracted into `spectralnn-paint-mixer/tools`:

- `tools/dataset-generator/export-training-data.js`
- `tools/eval/export-physical-baselines.mjs`
- `tools/eval/compare-mixer.mjs`
- `tools/eval/validate-ground-truth.mjs`
- `tools/eval/score-ground-truth.mjs`
- `tools/eval/compare-artifacts.mjs`
- `tools/training/merge-ground-truth-into-data.mjs`
- `tools/training/train_mixer_model.py`
- `tools/training/run_training_pipeline.py`
- `tools/training/manual_opponent_pairs.json`
- `tools/training/export_artifact.py`
- supporting Python and npm manifests for those tools

What works from the staged repo today:

- dataset export targets `tools/training/out/data`
- physical baseline export now runs through the staged JavaScript base engine
- learned-vs-physical compare now runs through the staged JavaScript runtime and writes:
  - `tools/eval/out/latest_compare.txt`
  - `tools/eval/out/latest_compare.xml`
- ground-truth validation now runs against `artifacts/ground-truth/v1`
- ground-truth scoring now runs against either the bundled artifact or a custom artifact JSON
- candidate-artifact comparison now runs against the same ground-truth corpus and reports broad deltas plus the biggest per-sample improvements and regressions
- approved ground-truth samples now merge into derived curated training data automatically, replacing matching `palette/label` rows or appending new rows as needed
- the bootstrap ground-truth corpus now contains 50 internal samples total, with 42 approved samples in the default scoring/merge path and 8 reviewed anchor samples kept out of automatic training merge
- warm-start training prefers staged checkpoints and can still fall back to the legacy app-era checkpoint/weights during the transition
- artifact refresh now regenerates:
  - `artifacts/model/baseline-v1/model.json`
  - Kotlin bundled artifact wrapper
  - JavaScript bundled artifact JSON/module

Current limitation:

- the staged pipeline is now standalone for dataset export, physical baseline export, training, artifact refresh, and learned-vs-physical compare
- the next missing contributor-facing piece is richer measured-sample ingestion beyond the current curated bootstrap

## Immediate Next Steps

1. Decide whether to keep the generated Kotlin JSON wrapper or replace it with a direct multiplatform resource-loading path before the first public release.
2. Prepare first release documentation and package metadata cleanup for Kotlin and JS.
3. Define the next measured-sample intake/review workflow for additions that are not bootstrapped from the curated internal corpus.

## Scaffold Verification

- Kotlin scaffold verified with `./gradlew -p spectralnn-paint-mixer :kotlin:jvmTest`
- Android-specific Gradle tasks are not part of scaffold verification yet because they require SDK-local setup

## Notes For Future Sessions

- Keep the runtime contract stable and let the training internals evolve separately.
- Do not publish the trainer as part of v1.
- Prefer shared fixtures over language-specific expected outputs.
- Treat the current model as the frozen baseline until a deliberate re-training cycle is introduced in the new repo.
