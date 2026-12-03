package com.example.data.scanner

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import com.example.model.PdfDocumentItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object PdfScanner {

    suspend fun scanDeviceForPdfs(context: Context): List<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val pdfMap = LinkedHashMap<String, PdfDocumentItem>()

        // 1. Clean up legacy sample files directory if present so fake PDFs are completely removed
        try {
            val sampleDir = File(context.filesDir, "sample_pdfs")
            if (sampleDir.exists()) {
                sampleDir.deleteRecursively()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // 2. Scan public MediaStore for all real device PDFs
        try {
            scanMediaStore(context, pdfMap)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // 3. Scan public external storage folders
        try {
            val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (publicDownloads != null && publicDownloads.exists() && publicDownloads.canRead()) {
                scanDirectoryRecursively(context, publicDownloads, pdfMap, maxDepth = 4)
            }
            val publicDocs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            if (publicDocs != null && publicDocs.exists() && publicDocs.canRead()) {
                scanDirectoryRecursively(context, publicDocs, pdfMap, maxDepth = 4)
            }
            val rootStorage = Environment.getExternalStorageDirectory()
            if (rootStorage != null && rootStorage.exists() && rootStorage.canRead()) {
                scanDirectoryRecursively(context, rootStorage, pdfMap, maxDepth = 3)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // 4. Scan internal app storage and documents folder
        try {
            val appDocDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            if (appDocDir != null && appDocDir.exists()) {
                scanDirectoryRecursively(context, appDocDir, pdfMap, maxDepth = 3)
            }
            val appDownloadDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            if (appDownloadDir != null && appDownloadDir.exists()) {
                scanDirectoryRecursively(context, appDownloadDir, pdfMap, maxDepth = 3)
            }
            val builtInDocsDir = File(context.filesDir, "built_in_docs")
            if (builtInDocsDir.exists() && builtInDocsDir.isDirectory) {
                builtInDocsDir.listFiles()?.forEach { file ->
                    if (file.isFile && file.name.lowercase().endsWith(".pdf")) {
                        val item = inspectPdfFile(context, file)?.copy(folderName = "User Manual")
                        if (item != null) {
                            pdfMap[item.uriString] = item
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        pdfMap.values.filter { it.fileSize > 0 }.sortedByDescending { it.dateModified }
    }

    private fun scanMediaStore(context: Context, pdfMap: MutableMap<String, PdfDocumentItem>) {
        val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }

        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.MIME_TYPE
        )

        val selection = "${MediaStore.Files.FileColumns.MIME_TYPE} = ? OR ${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("application/pdf", "%.pdf")
        val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"

        var cursor: Cursor? = null
        try {
            cursor = context.contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)
            cursor?.let {
                val idColumn = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameColumn = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeColumn = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val dateModifiedColumn = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val dataColumn = it.getColumnIndex(MediaStore.Files.FileColumns.DATA)

                while (it.moveToNext()) {
                    val id = it.getLong(idColumn)
                    val name = it.getString(nameColumn) ?: "Document_$id.pdf"
                    val size = it.getLong(sizeColumn)
                    val dateModifiedSec = it.getLong(dateModifiedColumn)
                    val dateModifiedMs = if (dateModifiedSec > 0) dateModifiedSec * 1000L else System.currentTimeMillis()
                    val dataPath = if (dataColumn >= 0) it.getString(dataColumn) ?: "" else ""

                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val uriString = contentUri.toString()

                    var pageCount = 0
                    var isCorrupted = false
                    try {
                        context.contentResolver.openFileDescriptor(contentUri, "r")?.use { pfd ->
                            val renderer = PdfRenderer(pfd)
                            pageCount = renderer.pageCount
                            renderer.close()
                        }
                    } catch (e: Exception) {
                        if (size > 0) {
                            // might be restricted or corrupted
                            isCorrupted = false
                        }
                    }

                    val folderName = if (dataPath.isNotEmpty()) {
                        File(dataPath).parentFile?.name ?: "Storage"
                    } else "MediaStore"

                    val item = PdfDocumentItem(
                        uriString = uriString,
                        filePath = dataPath,
                        fileName = name,
                        fileSize = size,
                        dateModified = dateModifiedMs,
                        pageCount = pageCount,
                        folderName = folderName,
                        isCorrupted = isCorrupted
                    )
                    pdfMap[uriString] = item
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursor?.close()
        }
    }

    private fun scanDirectoryRecursively(
        context: Context,
        dir: File,
        pdfMap: MutableMap<String, PdfDocumentItem>,
        currentDepth: Int = 0,
        maxDepth: Int = 3
    ) {
        if (currentDepth > maxDepth || !dir.exists() || !dir.isDirectory || !dir.canRead()) return

        val files = dir.listFiles() ?: return
        for (file in files) {
            if (file.isDirectory && !file.name.startsWith(".")) {
                scanDirectoryRecursively(context, file, pdfMap, currentDepth + 1, maxDepth)
            } else if (file.isFile && file.name.lowercase().endsWith(".pdf")) {
                val item = inspectPdfFile(context, file)
                if (item != null) {
                    pdfMap[item.uriString] = item
                }
            }
        }
    }

    fun inspectPdfFile(context: Context, file: File): PdfDocumentItem? {
        if (!file.exists() || !file.isFile) return null
        val uri = Uri.fromFile(file)
        var pageCount = 0
        var isCorrupted = false

        try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                val renderer = PdfRenderer(pfd)
                pageCount = renderer.pageCount
                renderer.close()
            }
        } catch (e: Exception) {
            isCorrupted = file.length() == 0L
        }

        return PdfDocumentItem(
            uriString = uri.toString(),
            filePath = file.absolutePath,
            fileName = file.name,
            fileSize = file.length(),
            dateModified = file.lastModified(),
            pageCount = pageCount,
            folderName = file.parentFile?.name ?: "Storage",
            isCorrupted = isCorrupted
        )
    }

    fun inspectUri(context: Context, uri: Uri): PdfDocumentItem {
        var fileName = "Document.pdf"
        var fileSize = 0L
        var pageCount = 0
        var isCorrupted = false

        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    if (nameIndex != -1) {
                        fileName = cursor.getString(nameIndex) ?: "Document.pdf"
                    }
                    val sizeIndex = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    if (sizeIndex != -1) {
                        fileSize = cursor.getLong(sizeIndex)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                if (fileSize == 0L) {
                    fileSize = pfd.statSize
                }
                val renderer = PdfRenderer(pfd)
                pageCount = renderer.pageCount
                renderer.close()
            }
        } catch (e: Exception) {
            isCorrupted = true
        }

        return PdfDocumentItem(
            uriString = uri.toString(),
            filePath = "",
            fileName = fileName,
            fileSize = fileSize,
            dateModified = System.currentTimeMillis(),
            pageCount = pageCount,
            folderName = "External",
            isCorrupted = isCorrupted
        )
    }
}
