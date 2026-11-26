# Thai Bank Slip Offline OCR Benchmark App

A native Android application built with Kotlin and Jetpack Compose under MVVM architecture to benchmark on-device OCR engines for Thai bank transfer slips (e-Slips).

All OCR inference and metrics evaluation run **100% locally on the device** without requiring internet, cloud APIs, or any backend service.

---

## Key Features

1. **Multi-Slip Selection**: Select multiple bank transfer slips from the device photo gallery.
2. **Dataset Management**: Pre-bundled with verified Thai bank slips (`slip_001.jpg`, `slip_002.jpg`, `slip_003.jpg`) with ground-truth transaction fields.
3. **Single & Batch Testing**: Run OCR on one image at a time or execute batch benchmarking across the entire dataset.
4. **Raw OCR Inspection**: Inspect exact raw text recognized by the engine with one-tap clipboard copy.
5. **Real Performance Measurements**: Measure exact millisecond execution time and peak memory consumption during inference.
6. **Confidence Metrics**: Displays OCR confidence when available from the engine; clearly shows `N/A` when unavailable (no mock values).
7. **Local SQLite Persistence**: Persists all slips, ground-truth annotations, and benchmark execution runs locally.
8. **CSV Export & Share**: Exports full benchmark results with error rates, transaction fields, and raw OCR text via the Android Share sheet.
9. **Multi-Engine Comparison**: Side-by-side comparison table and slip breakdown across engines.

---

## System Architecture

The application follows clean MVVM architecture:

```
app/src/main/kotlin/com/example/thaiocrbenchmark/
├── domain/
│   ├── model/
│   │   ├── OcrEngineType.kt        # Engine definitions (ML Kit, Tesseract, Local ONNX)
│   │   ├── OcrResult.kt            # Raw text, timing, confidence, memory, extracted fields
│   │   ├── SlipFields.kt           # Amount, Date, Time, Recipient, Sender, Bank, Ref No
│   │   ├── GroundTruth.kt          # Verified ground-truth fields
│   │   └── BenchmarkMetrics.kt     # CER, WER, field accuracies
│   ├── engine/
│   │   ├── OcrEngine.kt            # Common OCR interface for independent integration
│   │   ├── MlKitOcrEngine.kt       # On-device Google ML Kit Vision text recognition
│   │   ├── TesseractOcrEngine.kt   # Tesseract4Android adapter with traineddata checks
│   │   ├── LocalOnnxOcrEngine.kt   # Local ONNX / MobileNet OCR adapter
│   │   └── OcrEngineRegistry.kt    # Registry managing all 3 engines
│   └── evaluator/
│       ├── ErrorRateCalculator.kt  # CER & WER calculation with Thai word tokenization
│       ├── ThaiSlipFieldExtractor.kt # Regex & heuristics for Thai bank slip fields
│       └── AccuracyEvaluator.kt    # Ground truth vs hypothesis evaluation
├── data/
│   ├── local/
│   │   └── BenchmarkDatabaseHelper.kt # Thread-safe SQLite persistence for slips & runs
│   ├── repository/
│   │   └── BenchmarkRepository.kt     # Repository with StateFlow for UI state
│   └── export/
│       └── CsvExporter.kt             # Formats and exports results to CSV & Android Share
└── presentation/
    ├── viewmodel/
    │   └── BenchmarkViewModel.kt      # MVVM ViewModel handling state & orchestration
    ├── theme/
    │   └── Theme.kt                   # Material 3 Theme (Light & Dark mode support)
    └── ui/
        ├── MainScreen.kt              # Top-level scaffold with navigation bar
        ├── home/HomeScreen.kt         # Dashboard with KPI cards & engine status
        ├── dataset/DatasetScreen.kt   # Gallery photo picker & ground truth viewer
        ├── testing/TestingScreen.kt   # Engine selector & live benchmark runner
        ├── result/ResultDetailScreen.kt # Full result breakdown & diff viewer
        ├── comparison/ComparisonScreen.kt # Engine comparison matrix & slip breakdown
        ├── export/ExportScreen.kt     # CSV preview & export/share sheet
        └── components/CommonComponents.kt # Reusable UI cards, chips, and badges
```

---

## Benchmark Dataset Structure

```
benchmark/
├── images/
│   ├── slip_001.jpg      # Kasikornbank (KBank) e-Slip (1,500.00 THB)
│   ├── slip_002.jpg      # Siam Commercial Bank (SCB) e-Slip (2,850.75 THB)
│   └── slip_003.jpg      # Krungthai Bank (KTB) PromptPay e-Slip (420.00 THB)
└── ground_truth/
    └── ground_truth.csv  # Verified ground-truth metadata and transaction fields
```

The dataset is also bundled in `app/src/main/assets/benchmark/` so the app automatically bootstraps the sample dataset on first launch.

### Verified Ground Truth Fields

| Image | Bank | Amount | Date | Time | Recipient | Ref No |
|---|---|---|---|---|---|---|
| `slip_001.jpg` | ธนาคารกสิกรไทย | 1,500.00 | 2024-11-25 | 14:32 | นาย วิชัย มั่นคง | `014329143209876543` |
| `slip_002.jpg` | ธนาคารไทยพาณิชย์ | 2,850.75 | 2024-11-26 | 09:15 | บจก. สยามเทรดดิ้ง | `202411269876543210` |
| `slip_003.jpg` | ธนาคารกรุงไทย | 420.00 | 2024-11-26 | 18:40 | น.ส. กานดา สดใส | `KTB2024112618400012` |

---

## Metrics Calculation

1. **Character Error Rate (CER)**:
   $$\text{CER} = \frac{\text{LevenshteinDistance}(\text{groundTruth}, \text{ocrText})}{\text{length}(\text{groundTruth})}$$
2. **Word Error Rate (WER)**:
   $$\text{WER} = \frac{\text{WordLevenshtein}(\text{words}_{\text{GT}}, \text{words}_{\text{OCR}})}{N_{\text{words}}}$$
   Thai text is tokenized into word units using Android's native `java.text.BreakIterator.getWordInstance(Locale("th", "TH"))`.
3. **Transaction Field Accuracies**:
   - **Amount Accuracy**: Exact match against ground-truth decimal value (tolerance < 0.01).
   - **Date Accuracy**: Normalized comparison (`YYYY-MM-DD`).
   - **Time Accuracy**: Normalized comparison (`HH:mm`).
   - **Recipient Name Accuracy**: Match threshold (similarity $\ge$ 80% or exact match).
4. **Latency & Memory**:
   - Processing time in milliseconds measured with `SystemClock.elapsedRealtime()`.
   - Peak memory delta measured via `Runtime.getRuntime()`.

---

## OCR Engines

The app defines a common `OcrEngine` interface:

```kotlin
interface OcrEngine {
    val type: OcrEngineType
    val isAvailable: Boolean
    val unavailableReason: String?

    suspend fun initialize(context: Context): Result<Unit>
    suspend fun recognize(bitmap: Bitmap): OcrResult
    fun close()
}
```

- **Google ML Kit**: Fully integrated and runs real on-device local recognition without network dependencies.
- **Tesseract OCR**: Adapter ready; cleanly reports `isAvailable = false` with explanation until `tessdata/tha.traineddata` is bound.
- **Local ONNX / MobileNet**: Adapter ready; cleanly reports `isAvailable = false` until ONNX model weights are bound.
- **No Mock Results**: Clearly distinguishes unavailable metrics (`N/A`) from actual measurements.

---

## Building and Running

```bash
# Build Debug APK
./gradlew assembleDebug

# Run Unit Tests
./gradlew testDebugUnitTest
```

Output APK will be generated at:
`app/build/outputs/apk/debug/app-debug.apk`
