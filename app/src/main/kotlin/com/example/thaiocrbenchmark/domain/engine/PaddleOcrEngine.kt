package com.example.thaiocrbenchmark.domain.engine

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.example.thaiocrbenchmark.domain.evaluator.ImagePreprocessor
import com.example.thaiocrbenchmark.domain.evaluator.PreprocessingMode
import com.example.thaiocrbenchmark.domain.evaluator.ThaiSlipFieldExtractor
import com.example.thaiocrbenchmark.domain.model.OcrEngineType
import com.example.thaiocrbenchmark.domain.model.OcrResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.FloatBuffer
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.max
import kotlin.math.sqrt

/**
 * PaddleOCR PP-OCRv5 Thai OCR Engine using ONNX Runtime Android.
 *
 * Pipeline:
 *   1. Detection: PP-OCRv5 mobile DBNet — finds text bounding polygons.
 *   2. Recognition: th_PP-OCRv5_mobile_rec — CRNN/SVTR CTC decodes Thai text.
 *
 * Models loaded from app assets:
 *   - assets/models/PP-OCRv5_mobile_det.onnx
 *   - assets/models/th_PP-OCRv5_mobile_rec.onnx
 *   - assets/models/th_dict.txt (524 chars + blank + space = 526 classes)
 *
 * Pre-processing exactly matches PaddleOCR defaults:
 *   Detection:   resize long-side ≤960, pad to multiple-of-32, normalize with
 *                mean=[0.485,0.456,0.406] std=[0.229,0.224,0.225] (BGR).
 *   Recognition: crop each box, resize to height=48 preserving ratio (max width=320),
 *                normalize with mean=[0.5,0.5,0.5] std=[0.5,0.5,0.5] (BGR).
 *
 * Post-processing:
 *   Detection:   threshold=0.3, box_score threshold=0.6, unclip_ratio=1.5.
 *   Recognition: CTC greedy decode with duplicate-removal.
 */
class PaddleOcrEngine(
    private val preprocessingMode: PreprocessingMode = PreprocessingMode.ORIGINAL
) : OcrEngine {

    override val type: OcrEngineType = when (preprocessingMode) {
        PreprocessingMode.ORIGINAL -> OcrEngineType.PADDLE_OCR
        PreprocessingMode.PREPROCESSED -> OcrEngineType.PADDLE_OCR_PREPROCESSED
    }

    private var ortEnv: OrtEnvironment? = null
    private var detSession: OrtSession? = null
    private var recSession: OrtSession? = null
    private var characterList: List<String> = emptyList()
    private var isInitialized = false
    private var initError: String? = null

    override val isAvailable: Boolean get() = isInitialized
    override val unavailableReason: String? get() = initError

    // ─── Preprocessing constants ───────────────────────────────────────────────

    // Detection normalization (ImageNet, BGR order)
    private val DET_MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val DET_STD  = floatArrayOf(0.229f, 0.224f, 0.225f)

    // Recognition normalization (mean=0.5 std=0.5, BGR)
    private val REC_MEAN = floatArrayOf(0.5f, 0.5f, 0.5f)
    private val REC_STD  = floatArrayOf(0.5f, 0.5f, 0.5f)

    private val DET_MAX_SIDE = 960
    private val REC_HEIGHT   = 48
    private val REC_MAX_WIDTH = 320

    // DB post-process thresholds (from det_inference.yml)
    private val DB_THRESH      = 0.3f
    private val DB_BOX_THRESH  = 0.6f
    private val DB_UNCLIP_RATIO = 1.5f
    private val DB_MIN_SIZE    = 3

    // ─── Initialization ────────────────────────────────────────────────────────

    override suspend fun initialize(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val env = OrtEnvironment.getEnvironment()
            ortEnv = env

            // Extract models from assets to filesDir (ONNX Runtime needs file paths)
            val detFile = extractAsset(context, "models/PP-OCRv5_mobile_det.onnx", "PP-OCRv5_mobile_det.onnx")
            val recFile = extractAsset(context, "models/th_PP-OCRv5_mobile_rec.onnx", "th_PP-OCRv5_mobile_rec.onnx")
            val dictFile = extractAsset(context, "models/th_dict.txt", "th_dict.txt")

            if (!detFile.exists() || detFile.length() < 100_000L) {
                initError = "Detection model missing or too small: ${detFile.absolutePath}"
                return@withContext Result.failure(IllegalStateException(initError))
            }
            if (!recFile.exists() || recFile.length() < 100_000L) {
                initError = "Recognition model missing or too small: ${recFile.absolutePath}"
                return@withContext Result.failure(IllegalStateException(initError))
            }

            val sessOpts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(4)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }

            detSession = env.createSession(detFile.absolutePath, sessOpts)
            recSession = env.createSession(recFile.absolutePath, sessOpts)

            // Load character dictionary: ["blank", "!", '"', ..., " "]
            // The model output has 526 classes:
            //   index 0 = CTC blank, index 1..524 = th_dict chars, index 525 = space
            characterList = buildCharacterList(dictFile)

            if (characterList.size != 526) {
                initError = "th_dict.txt produced ${characterList.size} chars, expected 526"
                return@withContext Result.failure(IllegalStateException(initError))
            }

            isInitialized = true
            initError = null
            Result.success(Unit)
        } catch (e: Exception) {
            initError = "PaddleOCR init failed: ${e.message}"
            isInitialized = false
            Result.failure(e)
        }
    }

    private fun buildCharacterList(dictFile: File): List<String> {
        val chars = dictFile.readLines(Charsets.UTF_8).map { it.trimEnd('\r', '\n') }
        // PaddleOCR CTC: index 0 = "blank" special token, then each dict char, then " "
        val result = mutableListOf("blank")
        result.addAll(chars)
        if (!chars.contains(" ")) result.add(" ")
        return result
    }

    private fun extractAsset(context: Context, assetPath: String, fileName: String): File {
        val dest = File(context.filesDir, "paddle_models/$fileName")
        if (dest.exists() && dest.length() > 0L) return dest
        dest.parentFile?.mkdirs()
        context.assets.open(assetPath).use { input ->
            FileOutputStream(dest).use { out ->
                val buf = ByteArray(64 * 1024)
                var n: Int
                while (input.read(buf).also { n = it } != -1) out.write(buf, 0, n)
            }
        }
        return dest
    }

    // ─── Main recognition entry point ─────────────────────────────────────────

    override suspend fun recognize(bitmap: Bitmap): OcrResult = withContext(Dispatchers.Default) {
        if (!isInitialized || detSession == null || recSession == null) {
            return@withContext OcrResult.failure(
                engineType = type,
                errorMessage = unavailableReason ?: "PaddleOCR not initialized",
                processingTimeMs = 0L
            )
        }

        val runtime = Runtime.getRuntime()
        runtime.gc()
        val memBefore = runtime.totalMemory() - runtime.freeMemory()
        val totalStart = SystemClock.elapsedRealtime()

        try {
            // ── Optionally preprocess ────────────────────────────────────────
            val inputBitmap = ImagePreprocessor.preprocess(bitmap, preprocessingMode)

            // ── 1. Detection ─────────────────────────────────────────────────
            val detStart = SystemClock.elapsedRealtime()
            val detBoxes = detectTextBoxes(inputBitmap)
            val detTimeMs = SystemClock.elapsedRealtime() - detStart

            // ── 2. Recognition ───────────────────────────────────────────────
            val recStart = SystemClock.elapsedRealtime()
            val recognitions = recognizeBoxes(inputBitmap, detBoxes)
            val recTimeMs = SystemClock.elapsedRealtime() - recStart

            val totalTimeMs = SystemClock.elapsedRealtime() - totalStart
            val memAfter = runtime.totalMemory() - runtime.freeMemory()
            val memDeltaKb = if (memAfter > memBefore) (memAfter - memBefore) / 1024 else null

            if (inputBitmap != bitmap) inputBitmap.recycle()

            // Compose raw text from all recognized boxes (top-to-bottom order)
            val rawText = recognitions.joinToString("\n") { it.text }

            val avgConf = if (recognitions.isNotEmpty()) {
                recognitions.map { it.confidence }.average().toFloat()
            } else null

            val extracted = ThaiSlipFieldExtractor.extract(rawText)

            OcrResult(
                engineType = type,
                rawText = rawText,
                confidence = avgConf,
                processingTimeMs = totalTimeMs,
                peakMemoryKb = memDeltaKb,
                isSuccess = true,
                errorMessage = null,
                extractedFields = extracted,
                detectionTimeMs = detTimeMs,
                recognitionTimeMs = recTimeMs
            )
        } catch (e: Exception) {
            val elapsed = SystemClock.elapsedRealtime() - totalStart
            OcrResult.failure(
                engineType = type,
                errorMessage = "PaddleOCR inference failed: ${e.message}",
                processingTimeMs = elapsed
            )
        }
    }

    // ─── Detection Stage ──────────────────────────────────────────────────────

    /**
     * Runs DBNet detection.
     * Returns list of bounding quadrilaterals in original image pixel coordinates.
     * Each box is [topLeft, topRight, bottomRight, bottomLeft] as (Float, Float) pairs.
     */
    private fun detectTextBoxes(src: Bitmap): List<FloatArray> {
        val env = ortEnv ?: return emptyList()
        val session = detSession ?: return emptyList()

        val srcW = src.width
        val srcH = src.height

        // 1. Resize: long side ≤ DET_MAX_SIDE, keep aspect ratio, make both dims multiples of 32
        val scale = min(DET_MAX_SIDE.toFloat() / max(srcW, srcH), 1.0f)
        val resW = makeMultipleOf32((srcW * scale).toInt().coerceAtLeast(32))
        val resH = makeMultipleOf32((srcH * scale).toInt().coerceAtLeast(32))

        val resized = Bitmap.createScaledBitmap(src, resW, resH, true)

        // 2. Build float tensor [1, 3, H, W] in BGR order, normalized
        val floatBuf = FloatBuffer.allocate(1 * 3 * resH * resW)
        val pixels = IntArray(resW * resH)
        resized.getPixels(pixels, 0, resW, 0, 0, resW, resH)
        if (resized != src) resized.recycle()

        val channelSize = resW * resH
        val rBuf = FloatArray(channelSize)
        val gBuf = FloatArray(channelSize)
        val bBuf = FloatArray(channelSize)

        for (i in 0 until channelSize) {
            val p = pixels[i]
            val r = ((p shr 16) and 0xFF) / 255f
            val g = ((p shr 8)  and 0xFF) / 255f
            val b = (p and 0xFF)           / 255f
            rBuf[i] = (r - DET_MEAN[0]) / DET_STD[0]
            gBuf[i] = (g - DET_MEAN[1]) / DET_STD[1]
            bBuf[i] = (b - DET_MEAN[2]) / DET_STD[2]
        }

        // Order: CHW, BGR → put B channel first (index 0), G (1), R (2)
        floatBuf.put(bBuf)
        floatBuf.put(gBuf)
        floatBuf.put(rBuf)
        floatBuf.rewind()

        val shape = longArrayOf(1L, 3L, resH.toLong(), resW.toLong())
        val tensor = OnnxTensor.createTensor(env, floatBuf, shape)

        val inputs = mapOf(session.inputNames.first() to tensor)
        val output = session.run(inputs)

        // Output: [1, 1, H, W] probability map
        val probMap = output.get(0).value as Array<Array<Array<FloatArray>>>
        val prob = probMap[0][0] // shape [H, W]

        tensor.close()
        output.close()

        // 3. Threshold the probability map
        val binary = Array(resH) { y -> BooleanArray(resW) { x -> prob[y][x] >= DB_THRESH } }

        // 4. Find contours and extract bounding boxes
        return extractBoxes(prob, binary, resW, resH, srcW, srcH)
    }

    private fun makeMultipleOf32(v: Int): Int = ((v + 31) / 32) * 32

    /**
     * Extracts quad bounding boxes from the DB probability map using connected component labeling
     * and min-area rectangle approach (without OpenCV: uses row-scan bounding boxes).
     * Returns coordinates in ORIGINAL image space.
     */
    private fun extractBoxes(
        prob: Array<FloatArray>,
        binary: Array<BooleanArray>,
        resW: Int, resH: Int,
        srcW: Int, srcH: Int
    ): List<FloatArray> {
        val scaleX = srcW.toFloat() / resW
        val scaleY = srcH.toFloat() / resH

        // Label connected components via union-find
        val labels = Array(resH) { IntArray(resW) { -1 } }
        val parent = IntArray(resW * resH)
        var nextLabel = 0

        fun find(x: Int): Int {
            var r = x
            while (parent[r] != r) r = parent[r]
            var c = x
            while (parent[c] != c) { val t = parent[c]; parent[c] = r; c = t }
            return r
        }
        fun union(a: Int, b: Int) { parent[find(a)] = find(b) }

        // Initialize union-find
        for (i in parent.indices) parent[i] = i

        // Two-pass connected components
        for (y in 0 until resH) {
            for (x in 0 until resW) {
                if (!binary[y][x]) continue
                val idx = y * resW + x
                val left  = if (x > 0 && binary[y][x-1])      y * resW + (x-1) else -1
                val above = if (y > 0 && binary[y-1][x])  (y-1) * resW + x     else -1
                when {
                    left == -1 && above == -1 -> { labels[y][x] = nextLabel++; parent[idx] = idx }
                    left != -1 && above == -1 -> { labels[y][x] = labels[y][x-1]; parent[idx] = find(left) }
                    left == -1 && above != -1 -> { labels[y][x] = labels[y-1][x]; parent[idx] = find(above) }
                    else                      -> { union(left, above); labels[y][x] = labels[y][x-1]; parent[idx] = find(left) }
                }
            }
        }

        // Collect pixel groups per root
        data class ComponentInfo(
            var xMin: Int = Int.MAX_VALUE, var yMin: Int = Int.MAX_VALUE,
            var xMax: Int = Int.MIN_VALUE, var yMax: Int = Int.MIN_VALUE,
            var pixelCount: Int = 0, var probSum: Float = 0f
        )

        val compMap = HashMap<Int, ComponentInfo>()
        for (y in 0 until resH) {
            for (x in 0 until resW) {
                if (!binary[y][x]) continue
                val root = find(y * resW + x)
                val info = compMap.getOrPut(root) { ComponentInfo() }
                info.xMin = min(info.xMin, x)
                info.yMin = min(info.yMin, y)
                info.xMax = max(info.xMax, x)
                info.yMax = max(info.yMax, y)
                info.pixelCount++
                info.probSum += prob[y][x]
            }
        }

        val boxes = mutableListOf<FloatArray>()
        for ((_, info) in compMap) {
            val w = info.xMax - info.xMin + 1
            val h = info.yMax - info.yMin + 1
            if (w < DB_MIN_SIZE || h < DB_MIN_SIZE) continue

            // Box score = average probability within bounding box region
            val boxArea = w * h
            val score = info.probSum / boxArea
            if (score < DB_BOX_THRESH) continue

            // Apply unclip (expand bbox by unclip_ratio)
            val area = (w * h).toFloat()
            val perimeter = (2 * (w + h)).toFloat()
            val distance = area * DB_UNCLIP_RATIO / perimeter

            val x0 = max(0, (info.xMin - distance).toInt())
            val y0 = max(0, (info.yMin - distance).toInt())
            val x1 = min(resW - 1, (info.xMax + distance).toInt())
            val y1 = min(resH - 1, (info.yMax + distance).toInt())

            val uw = x1 - x0 + 1
            val uh = y1 - y0 + 1
            if (uw < DB_MIN_SIZE + 2 || uh < DB_MIN_SIZE + 2) continue

            // Map back to original image coordinates
            val ox0 = (x0 * scaleX).coerceIn(0f, srcW.toFloat() - 1)
            val oy0 = (y0 * scaleY).coerceIn(0f, srcH.toFloat() - 1)
            val ox1 = (x1 * scaleX).coerceIn(0f, srcW.toFloat() - 1)
            val oy1 = (y1 * scaleY).coerceIn(0f, srcH.toFloat() - 1)

            // Store as [x0,y0, x1,y0, x1,y1, x0,y1] (quad, clockwise from top-left)
            boxes.add(floatArrayOf(ox0, oy0, ox1, oy0, ox1, oy1, ox0, oy1))
        }

        // Sort boxes top-to-bottom, left-to-right
        boxes.sortWith(Comparator { a, b ->
            val dy = a[1].compareTo(b[1])
            if (dy != 0) dy else a[0].compareTo(b[0])
        })

        return boxes
    }

    // ─── Recognition Stage ────────────────────────────────────────────────────

    data class RecognitionResult(val text: String, val confidence: Float)

    /**
     * Crops and recognizes each detected bounding box.
     * boxes: each is [x0,y0, x1,y0, x1,y1, x0,y1]
     */
    private fun recognizeBoxes(src: Bitmap, boxes: List<FloatArray>): List<RecognitionResult> {
        if (boxes.isEmpty()) {
            // No detections: run recognition on full image as one "box"
            val fullBox = floatArrayOf(
                0f, 0f,
                src.width.toFloat(), 0f,
                src.width.toFloat(), src.height.toFloat(),
                0f, src.height.toFloat()
            )
            return listOf(recognizeSingleBox(src, fullBox))
                .filterNot { it.text.isBlank() }
        }

        return boxes.map { box -> recognizeSingleBox(src, box) }
            .filterNot { it.text.isBlank() }
    }

    private fun recognizeSingleBox(src: Bitmap, box: FloatArray): RecognitionResult {
        val env = ortEnv ?: return RecognitionResult("", 0f)
        val session = recSession ?: return RecognitionResult("", 0f)

        // Crop the bounding box from the original image
        val x0 = box[0].toInt().coerceIn(0, src.width - 1)
        val y0 = box[1].toInt().coerceIn(0, src.height - 1)
        val x1 = box[4].toInt().coerceIn(0, src.width - 1)
        val y1 = box[5].toInt().coerceIn(0, src.height - 1)

        val cropW = (x1 - x0).coerceAtLeast(1)
        val cropH = (y1 - y0).coerceAtLeast(1)

        val cropped = Bitmap.createBitmap(src, x0, y0, cropW, cropH)

        // Resize: height=48, maintain aspect ratio, max width=320, then pad width to actual resW
        val ratio = cropW.toFloat() / cropH.toFloat()
        var targetW = ceil(REC_HEIGHT * ratio).toInt()
        if (targetW > REC_MAX_WIDTH) targetW = REC_MAX_WIDTH
        targetW = targetW.coerceAtLeast(1)

        val resized = Bitmap.createScaledBitmap(cropped, targetW, REC_HEIGHT, true)
        if (cropped != src) cropped.recycle()

        // Build float tensor [1, 3, 48, targetW] in BGR, normalized
        val pixels = IntArray(targetW * REC_HEIGHT)
        resized.getPixels(pixels, 0, targetW, 0, 0, targetW, REC_HEIGHT)
        if (resized != cropped) resized.recycle()

        val channelSize = targetW * REC_HEIGHT
        val floatBuf = FloatBuffer.allocate(3 * channelSize)
        val rBuf = FloatArray(channelSize)
        val gBuf = FloatArray(channelSize)
        val bBuf = FloatArray(channelSize)

        for (i in 0 until channelSize) {
            val p = pixels[i]
            val r = ((p shr 16) and 0xFF) / 255f
            val g = ((p shr 8)  and 0xFF) / 255f
            val b = (p and 0xFF)           / 255f
            rBuf[i] = (r - REC_MEAN[0]) / REC_STD[0]
            gBuf[i] = (g - REC_MEAN[1]) / REC_STD[1]
            bBuf[i] = (b - REC_MEAN[2]) / REC_STD[2]
        }

        // BGR order for ONNX model (channel-first)
        floatBuf.put(bBuf)
        floatBuf.put(gBuf)
        floatBuf.put(rBuf)
        floatBuf.rewind()

        val shape = longArrayOf(1L, 3L, REC_HEIGHT.toLong(), targetW.toLong())
        val tensor = OnnxTensor.createTensor(env, floatBuf, shape)
        val inputs = mapOf(session.inputNames.first() to tensor)
        val output = session.run(inputs)

        // Output shape: [1, T, 526] — CTC logits
        val logits = output.get(0).value as Array<Array<FloatArray>>
        tensor.close()
        output.close()

        // CTC greedy decode
        return ctcGreedyDecode(logits[0])
    }

    /**
     * CTC greedy decode with duplicate-removal (blank index = 0).
     * Input: [T, numClasses] softmax logits
     * Returns decoded text and average max-probability confidence.
     */
    private fun ctcGreedyDecode(logits: Array<FloatArray>): RecognitionResult {
        val sb = StringBuilder()
        var prevIdx = -1
        var confSum = 0.0
        var confCount = 0

        for (t in logits.indices) {
            val probs = logits[t]
            var maxIdx = 0
            var maxProb = probs[0]
            for (i in 1 until probs.size) {
                if (probs[i] > maxProb) { maxProb = probs[i]; maxIdx = i }
            }

            confSum += maxProb
            confCount++

            if (maxIdx != 0 && maxIdx != prevIdx) { // 0 = blank
                val ch = characterList.getOrNull(maxIdx) ?: ""
                sb.append(ch)
            }
            prevIdx = maxIdx
        }

        val conf = if (confCount > 0) (confSum / confCount).toFloat() else 0f
        return RecognitionResult(sb.toString(), conf)
    }

    // ─── Cleanup ──────────────────────────────────────────────────────────────

    override fun close() {
        try { detSession?.close() } catch (_: Exception) {}
        try { recSession?.close() } catch (_: Exception) {}
        try { ortEnv?.close() } catch (_: Exception) {}
        detSession = null
        recSession = null
        ortEnv = null
        isInitialized = false
    }
}
