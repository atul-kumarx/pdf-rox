package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import com.example.model.ReadingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.regex.Pattern

class PdfEngine(private val context: Context) {

    // Cache rendered pages: key = "uri_pageIndex_scale_readingMode"
    private val memoryCache: LruCache<String, Bitmap>

    // Thumbnail cache: key = "uri"
    private val thumbnailCache: LruCache<String, Bitmap>

    init {
        val maxMemory = (Runtime.getRuntime().maxMemory() / 1024).toInt()
        val cacheSize = maxMemory / 8 // 1/8th of available memory for bitmap cache
        memoryCache = object : LruCache<String, Bitmap>(cacheSize) {
            override fun sizeOf(key: String, bitmap: Bitmap): Int {
                return bitmap.byteCount / 1024
            }
        }
        thumbnailCache = object : LruCache<String, Bitmap>(20 * 1024) {
            override fun sizeOf(key: String, bitmap: Bitmap): Int {
                return bitmap.byteCount / 1024
            }
        }
    }

    suspend fun renderPage(
        uriString: String,
        pageIndex: Int,
        targetWidth: Int = 1080,
        readingMode: ReadingMode = ReadingMode.NORMAL
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        val cacheKey = "${uriString}_${pageIndex}_${targetWidth}_${readingMode.name}"
        val cached = memoryCache.get(cacheKey)
        if (cached != null && !cached.isRecycled) {
            return@withContext Result.success(cached)
        }

        try {
            val pfd = openParcelFileDescriptor(uriString)
                ?: return@withContext Result.failure(IllegalStateException("Cannot open file descriptor"))

            pfd.use { descriptor ->
                val renderer = PdfRenderer(descriptor)
                renderer.use { pdfRenderer ->
                    if (pageIndex < 0 || pageIndex >= pdfRenderer.pageCount) {
                        return@withContext Result.failure(IndexOutOfBoundsException("Page $pageIndex out of bounds (count: ${pdfRenderer.pageCount})"))
                    }

                    val page = pdfRenderer.openPage(pageIndex)
                    page.use { pdfPage ->
                        val originalWidth = pdfPage.width
                        val originalHeight = pdfPage.height

                        val renderWidth = if (targetWidth > 0) targetWidth else originalWidth * 2
                        val scale = renderWidth.toFloat() / originalWidth.toFloat()
                        val renderHeight = (originalHeight * scale).toInt()

                        val rawBitmap = Bitmap.createBitmap(renderWidth, renderHeight, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(rawBitmap)
                        canvas.drawColor(Color.WHITE) // Default white PDF canvas

                        val matrix = Matrix().apply {
                            setScale(scale, scale)
                        }

                        pdfPage.render(rawBitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        val finalBitmap = applyReadingMode(rawBitmap, readingMode)
                        memoryCache.put(cacheKey, finalBitmap)
                        Result.success(finalBitmap)
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getThumbnail(uriString: String): Bitmap? = withContext(Dispatchers.IO) {
        val cached = thumbnailCache.get(uriString)
        if (cached != null && !cached.isRecycled) {
            return@withContext cached
        }

        try {
            val pfd = openParcelFileDescriptor(uriString) ?: return@withContext null
            pfd.use { descriptor ->
                val renderer = PdfRenderer(descriptor)
                renderer.use { pdfRenderer ->
                    if (pdfRenderer.pageCount > 0) {
                        val page = pdfRenderer.openPage(0)
                        page.use { pdfPage ->
                            val thumbWidth = 240
                            val scale = thumbWidth.toFloat() / pdfPage.width.toFloat()
                            val thumbHeight = (pdfPage.height * scale).toInt()

                            val thumb = Bitmap.createBitmap(thumbWidth, thumbHeight, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(thumb)
                            canvas.drawColor(Color.WHITE)
                            val matrix = Matrix().apply { setScale(scale, scale) }
                            pdfPage.render(thumb, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            thumbnailCache.put(uriString, thumb)
                            return@withContext thumb
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Return null so fallback vector icon is displayed
        }
        null
    }

    suspend fun getPageCount(uriString: String): Int = withContext(Dispatchers.IO) {
        try {
            val pfd = openParcelFileDescriptor(uriString) ?: return@withContext 0
            pfd.use { descriptor ->
                val renderer = PdfRenderer(descriptor)
                renderer.use { it.pageCount }
            }
        } catch (e: Exception) {
            0
        }
    }

    /**
     * Search text inside the PDF file by scanning text streams and text tokens.
     * Returns a list of page indices (0-indexed) where matches were detected.
     */
    suspend fun searchPdfText(uriString: String, query: String): List<SearchResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val results = mutableListOf<SearchResult>()

        try {
            val inputStream = openInputStream(uriString) ?: return@withContext emptyList()
            val textContentByPage = extractPdfTextByPages(inputStream)

            val cleanQuery = query.trim().lowercase()
            textContentByPage.forEachIndexed { pageIndex, pageText ->
                if (pageText.lowercase().contains(cleanQuery)) {
                    // Count occurrences
                    var count = 0
                    var lastIndex = 0
                    val lower = pageText.lowercase()
                    while (lastIndex != -1) {
                        lastIndex = lower.indexOf(cleanQuery, lastIndex)
                        if (lastIndex != -1) {
                            count++
                            lastIndex += cleanQuery.length
                        }
                    }
                    val snippet = extractSnippet(pageText, cleanQuery)
                    results.add(SearchResult(pageIndex = pageIndex, count = count, snippet = snippet))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        results
    }

    private fun extractSnippet(fullText: String, query: String): String {
        val idx = fullText.lowercase().indexOf(query.lowercase())
        if (idx == -1) return fullText.take(80)
        val start = (idx - 30).coerceAtLeast(0)
        val end = (idx + query.length + 30).coerceAtMost(fullText.length)
        val prefix = if (start > 0) "..." else ""
        val suffix = if (end < fullText.length) "..." else ""
        return prefix + fullText.substring(start, end).replace("\n", " ").trim() + suffix
    }

    private fun extractPdfTextByPages(inputStream: InputStream): List<String> {
        val pageTexts = mutableListOf<String>()
        try {
            val bytes = inputStream.readBytes()
            val content = String(bytes, Charsets.ISO_8859_1)

            // PDF text streams are typically enclosed in BT ... ET blocks
            val pageDelimiters = content.split(Pattern.compile("/Type\\s*/Page\\b"))
            if (pageDelimiters.size > 1) {
                for (i in 1 until pageDelimiters.size) {
                    val pageContent = pageDelimiters[i]
                    val extracted = extractTextFromStream(pageContent)
                    pageTexts.add(extracted)
                }
            } else {
                // Fallback: extract all text
                val extracted = extractTextFromStream(content)
                pageTexts.add(extracted)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return pageTexts
    }

    private fun extractTextFromStream(rawChunk: String): String {
        val sb = StringBuilder()
        val textObjectPattern = Pattern.compile("BT(.*?)ET", Pattern.DOTALL)
        val matcher = textObjectPattern.matcher(rawChunk)

        while (matcher.find()) {
            val block = matcher.group(1) ?: continue
            // Match (string) Tj or [(array)] TJ
            val tjPattern = Pattern.compile("\\((.*?)\\)\\s*Tj")
            val tjMatcher = tjPattern.matcher(block)
            while (tjMatcher.find()) {
                val str = tjMatcher.group(1)
                if (str != null) {
                    sb.append(cleanPdfString(str)).append(" ")
                }
            }

            val arrayPattern = Pattern.compile("\\[(.*?)\\]\\s*TJ", Pattern.DOTALL)
            val arrayMatcher = arrayPattern.matcher(block)
            while (arrayMatcher.find()) {
                val arr = arrayMatcher.group(1) ?: continue
                val strPattern = Pattern.compile("\\((.*?)\\)")
                val strMatcher = strPattern.matcher(arr)
                while (strMatcher.find()) {
                    val str = strMatcher.group(1)
                    if (str != null) {
                        sb.append(cleanPdfString(str))
                    }
                }
                sb.append(" ")
            }
        }

        // If no standard BT/ET found, extract plain readable words
        if (sb.isEmpty()) {
            val words = rawChunk.split(Regex("[^a-zA-Z0-9_-]+"))
                .filter { it.length > 3 && it.all { c -> c.isLetterOrDigit() || c == '_' || c == '-' } }
            sb.append(words.joinToString(" "))
        }

        return sb.toString()
    }

    private fun cleanPdfString(raw: String): String {
        return raw.replace("\\(", "(")
            .replace("\\)", ")")
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
            .replace("\\\\", "\\")
    }

    private fun applyReadingMode(source: Bitmap, mode: ReadingMode): Bitmap {
        if (mode == ReadingMode.NORMAL) return source

        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        when (mode) {
            ReadingMode.DARK_INVERT -> {
                // Invert RGB: R' = 255 - R, G' = 255 - G, B' = 255 - B, darkened slightly for eye comfort
                val invertMatrix = ColorMatrix(
                    floatArrayOf(
                        -0.85f, 0f, 0f, 0f, 220f,
                        0f, -0.85f, 0f, 0f, 220f,
                        0f, 0f, -0.85f, 0f, 220f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                paint.colorFilter = ColorMatrixColorFilter(invertMatrix)
            }
            ReadingMode.SEPIA -> {
                // Warm parchment / sepia tone
                val sepiaMatrix = ColorMatrix().apply {
                    set(
                        floatArrayOf(
                            0.393f, 0.769f, 0.189f, 0f, 20f,
                            0.349f, 0.686f, 0.168f, 0f, 10f,
                            0.272f, 0.534f, 0.131f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                }
                paint.colorFilter = ColorMatrixColorFilter(sepiaMatrix)
            }
            ReadingMode.HIGH_CONTRAST -> {
                val contrast = 1.3f
                val scale = contrast
                val translate = (-0.5f * scale + 0.5f) * 255f
                val contrastMatrix = ColorMatrix(
                    floatArrayOf(
                        scale, 0f, 0f, 0f, translate,
                        0f, scale, 0f, 0f, translate,
                        0f, 0f, scale, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                paint.colorFilter = ColorMatrixColorFilter(contrastMatrix)
            }
            ReadingMode.NORMAL -> {}
        }

        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    private fun openParcelFileDescriptor(uriString: String): ParcelFileDescriptor? {
        val uri = Uri.parse(uriString)
        return try {
            if (uri.scheme == "content") {
                context.contentResolver.openFileDescriptor(uri, "r")
            } else {
                val path = if (uri.scheme == "file") uri.path ?: "" else uriString
                val file = File(path)
                if (file.exists()) {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun openInputStream(uriString: String): InputStream? {
        val uri = Uri.parse(uriString)
        return try {
            if (uri.scheme == "content") {
                context.contentResolver.openInputStream(uri)
            } else {
                val path = if (uri.scheme == "file") uri.path ?: "" else uriString
                val file = File(path)
                if (file.exists()) file.inputStream() else null
            }
        } catch (e: Exception) {
            null
        }
    }

    fun clearCache() {
        memoryCache.evictAll()
        thumbnailCache.evictAll()
    }

    data class SearchResult(
        val pageIndex: Int,
        val count: Int,
        val snippet: String
    )
}
