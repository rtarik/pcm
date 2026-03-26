# Learned Mixer Loop

This is the manual training loop for the learned mixer experiment.

The current model predicts a residual correction on top of the physical mixer,
not a full replacement color from scratch.

The current training schedule is:
- short synthetic warmup
- balanced synthetic+curated mixed stage
- curated-heavy tail stage
- explicit curated guardrail ramps for yellow+blue, yellow+magenta, white tinting, black shading, and white+black neutrals
- a tiny whitelist of exact manual opponent exceptions for a few known bad pairs
- iterative white/black chain samples so repeated tinting and shading stay stable

The pipeline now warm-starts automatically when a previous learned checkpoint exists.
It first prefers `tools/ml-training/out/latest_checkpoint.npz`, and if that is not
available it can reuse the current generated Kotlin weights file.
When a reusable warm-start model exists, the pipeline also shortens the default
schedule to `0 / 64 / 50` epochs for warmup / mixed / tail unless you override
those flags explicitly.

Model selection now tracks a curated holdout split plus synthetic validation, and
the trainer writes a per-epoch CSV history so we can tell whether longer training
is still helping. The exported curated dataset also includes corrected guardrail
targets for yellow+blue greens, white/black tint-shade ramps, recursive
white/black chains, and a small exact-pair opponent whitelist, rather than
learning those areas from the current mixer.

## 1. Export training data

The exporter uses `spectral.js` to generate:
- `curated.jsonl`: the artist-adjusted ground-truth style dataset
- `synthetic.jsonl`: a larger pretraining set from raw `spectral.js`

The easiest path is the one-command pipeline:

```bash
python3 tools/ml-training/run_training_pipeline.py
```

That command runs every stage below in order, including the compare test unless
you pass `--skip-compare`.

If you want to tune the loop manually, the individual stages are:

## 1a. Export training data

Run:

```bash
node tools/dataset-generator/export-training-data.js --synthetic-count 50000 --seed 42
```

Outputs land in `tools/ml-training/out/data/`.

The exact-pair manual opponent whitelist lives in:

```text
tools/ml-training/manual_opponent_pairs.json
```

## 2. Export physical mixer baselines

After the JSONL export, augment each sample with the current mixer's physical
prediction:

```bash
./gradlew composeApp:testDebugUnitTest --rerun-tasks --tests io.github.rtarik.pcm.mixing.LearnedMixerTrainingDataExport.exportPhysicalBaselines
```

This writes:
- `tools/ml-training/out/data/curated_with_physical.jsonl`
- `tools/ml-training/out/data/synthetic_with_physical.jsonl`

## 3. Install Python dependency

```bash
python3 -m pip install -r tools/ml-training/requirements.txt
```

## 4. Train the exportable model

Run:

```bash
python3 tools/ml-training/train_mixer_model.py
```

Useful knobs:

```bash
python3 tools/ml-training/train_mixer_model.py \
  --epochs-warmup 10 \
  --epochs-mixed 80 \
  --epochs-tail 80 \
  --batch-size 256 \
  --lr-warmup 0.003 \
  --lr-mixed 0.001 \
  --lr-tail 0.00035 \
  --curated-holdout-ratio 0.12 \
  --seed 42
```

Warm-start knobs:

```bash
python3 tools/ml-training/train_mixer_model.py --cold-start
python3 tools/ml-training/train_mixer_model.py --warm-start-from tools/ml-training/out/latest_checkpoint.npz
```

This overwrites:
- `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/LearnedMixerModelWeights.kt`
- `tools/ml-training/out/latest_checkpoint.npz`

And writes:
- `tools/ml-training/out/latest_report.txt`
- `tools/ml-training/out/latest_history.csv`

The report includes:
- physical baseline metrics
- synthetic validation metrics
- curated holdout metrics
- curated full metrics
- guardrail subset metrics
- key mixes
- guardrail mixes
- top curated failures

The history CSV includes one row per epoch with:
- stage name
- train loss
- curated holdout mean/p95/max ΔE
- curated full mean/p95/max ΔE
- synthetic validation mean ΔE
- checkpoint selection score

## 5. Compare learned vs physical in tests

Run:

```bash
./gradlew composeApp:testDebugUnitTest --tests io.github.rtarik.pcm.mixing.LearnedMixerModelComparison.compare
```

This prints:
- physical-only metrics
- learned-only metrics
- current runtime blend metrics
- key curated mixes
- top failures

The detailed output is captured in:
- `composeApp/build/test-results/testDebugUnitTest/TEST-io.github.rtarik.pcm.mixing.LearnedMixerModelComparison.xml`

## 6. Test in the app

The runtime keeps the physical mixer as the baseline and blends toward the learned prediction with:

- `learnedMixerBlend` in `composeApp/src/commonMain/kotlin/io/github/rtarik/pcm/mixing/MixingParameters.kt`

Suggested manual flow:

1. Start at `learnedMixerBlend = 1.0`
2. Test red+blue, oils crimson+phthaloBlue, and primary blue+yellow
3. If the learned result helps but feels less stable overall, reduce toward `0.5`

## Notes

- The learned model currently only activates for mixes with up to 3 active colors.
- Before the first training run, the checked-in weights file is a disabled stub, so app behavior stays unchanged.
- After trainer changes, rerun the physical-baseline export and retrain before judging app behavior.
- The pipeline script is the recommended command because it avoids missing intermediate files like `curated_with_physical.jsonl`.
- Use `python3 tools/ml-training/run_training_pipeline.py --cold-start` if you want to ignore the previous learned model and retrain from scratch.
