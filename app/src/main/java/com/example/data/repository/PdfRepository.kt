package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.db.PdfDao
import com.example.data.db.PdfEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.scanner.PdfScanner
import com.example.model.PdfDocumentItem
import com.example.model.SortOption
import com.example.util.BuiltInManualGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class PdfRepository(
    private val context: Context,
    private val pdfDao: PdfDao,
    private val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(context)
) {
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _scanProgressMessage = MutableStateFlow("Ready")
    val scanProgressMessage: StateFlow<String> = _scanProgressMessage.asStateFlow()

    val allPdfs: Flow<List<PdfDocumentItem>> = pdfDao.getAllPdfs().map { list ->
        list.map { it.toModel() }
    }

    val favoritePdfs: Flow<List<PdfDocumentItem>> = pdfDao.getFavoritePdfs().map { list ->
        list.map { it.toModel() }
    }

    val recentPdfs: Flow<List<PdfDocumentItem>> = pdfDao.getRecentPdfs().map { list ->
        list.map { it.toModel() }
    }

    val totalPdfCount: Flow<Int> = pdfDao.getPdfCount()
    val favoriteCount: Flow<Int> = pdfDao.getFavoriteCount()
    val recentCount: Flow<Int> = pdfDao.getRecentCount()

    suspend fun getPdfById(id: Long): PdfDocumentItem? = withContext(Dispatchers.IO) {
        pdfDao.getPdfById(id)?.toModel()
    }

    suspend fun getPdfByUri(uriString: String): PdfDocumentItem? = withContext(Dispatchers.IO) {
        pdfDao.getPdfByUri(uriString)?.toModel()
    }

    suspend fun scanAndSyncDevice() = withContext(Dispatchers.IO) {
        if (_isScanning.value) return@withContext
        _isScanning.value = true
        _scanProgressMessage.value = "Scanning PDFs on device..."

        try {
            // Seed built-in User Manual PDF on first launch
            if (!preferencesRepository.isBuiltInManualSeeded()) {
                BuiltInManualGenerator.ensureManualExists(context)
                preferencesRepository.setBuiltInManualSeeded(true)
            }

            val scannedItems = PdfScanner.scanDeviceForPdfs(context)
            _scanProgressMessage.value = "Indexing ${scannedItems.size} PDFs..."

            // Remove any items in DB that were generated sample PDFs
            scannedItems.forEach { item ->
                if (item.filePath.contains("sample_pdfs") || item.uriString.contains("sample_pdfs")) {
                    // Skip
                }
            }

            val validScanned = scannedItems.filter {
                !it.filePath.contains("sample_pdfs") && !it.uriString.contains("sample_pdfs")
            }

            val entities = validScanned.map { item ->
                // Preserve favorite & lastOpened states if already present
                val existing = pdfDao.getPdfByUri(item.uriString)
                if (existing != null) {
                    PdfEntity(
                        id = existing.id,
                        uriString = item.uriString,
                        filePath = item.filePath.ifEmpty { existing.filePath },
                        fileName = existing.fileName.ifEmpty { item.fileName },
                        fileSize = item.fileSize,
                        dateModified = item.dateModified,
                        pageCount = if (item.pageCount > 0) item.pageCount else existing.pageCount,
                        lastOpenedTimestamp = existing.lastOpenedTimestamp,
                        isFavorite = existing.isFavorite,
                        lastReadPage = existing.lastReadPage,
                        folderName = item.folderName,
                        isCorrupted = item.isCorrupted
                    )
                } else {
                    PdfEntity.fromModel(item)
                }
            }

            entities.forEach { entity ->
                pdfDao.insertOrUpdate(entity)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            _isScanning.value = false
            _scanProgressMessage.value = "Scan completed"
        }
    }

    suspend fun addOrUpdateUri(uri: Uri): PdfDocumentItem = withContext(Dispatchers.IO) {
        val item = PdfScanner.inspectUri(context, uri)
        val existing = pdfDao.getPdfByUri(uri.toString())
        val entityToSave = if (existing != null) {
            existing.copy(
                fileName = item.fileName,
                fileSize = item.fileSize,
                pageCount = if (item.pageCount > 0) item.pageCount else existing.pageCount
            )
        } else {
            PdfEntity.fromModel(item)
        }
        val id = pdfDao.insertOrUpdate(entityToSave)
        val savedEntity = pdfDao.getPdfById(if (entityToSave.id > 0) entityToSave.id else id)
        savedEntity?.toModel() ?: item
    }

    suspend fun getOrCreateUserManual(): PdfDocumentItem = withContext(Dispatchers.IO) {
        val manualFile = BuiltInManualGenerator.ensureManualExists(context)
        val uriString = Uri.fromFile(manualFile).toString()
        val existing = pdfDao.getPdfByUri(uriString)
        if (existing != null) {
            return@withContext existing.toModel()
        }
        val scanned = PdfScanner.inspectPdfFile(context, manualFile)?.copy(folderName = "User Manual")
            ?: PdfDocumentItem(
                uriString = uriString,
                filePath = manualFile.absolutePath,
                fileName = BuiltInManualGenerator.MANUAL_FILE_NAME,
                fileSize = manualFile.length(),
                dateModified = manualFile.lastModified(),
                pageCount = 3,
                folderName = "User Manual"
            )
        val insertedId = pdfDao.insertOrUpdate(PdfEntity.fromModel(scanned))
        pdfDao.getPdfById(insertedId)?.toModel() ?: scanned
    }

    suspend fun toggleFavorite(pdf: PdfDocumentItem) = withContext(Dispatchers.IO) {
        val newFav = !pdf.isFavorite
        pdfDao.setFavorite(pdf.id, newFav)
    }

    suspend fun markOpened(pdf: PdfDocumentItem, page: Int = 0) = withContext(Dispatchers.IO) {
        pdfDao.updateLastOpened(pdf.id, System.currentTimeMillis(), page)
    }

    suspend fun updateLastReadPage(pdfId: Long, page: Int) = withContext(Dispatchers.IO) {
        pdfDao.updateLastReadPage(pdfId, page)
    }

    suspend fun clearRecentHistory() = withContext(Dispatchers.IO) {
        pdfDao.clearRecentHistory()
    }

    suspend fun renamePdf(pdf: PdfDocumentItem, requestedNewName: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            var sanitizedName = requestedNewName.trim()
            if (!sanitizedName.lowercase().endsWith(".pdf")) {
                sanitizedName += ".pdf"
            }
            if (sanitizedName.length <= 4) {
                return@withContext Result.failure(IllegalArgumentException("Invalid filename"))
            }

            // If it has a real file path on disk
            if (pdf.filePath.isNotEmpty()) {
                val oldFile = File(pdf.filePath)
                if (oldFile.exists()) {
                    val parent = oldFile.parentFile
                    val newFile = File(parent, sanitizedName)
                    if (newFile.exists() && newFile.absolutePath != oldFile.absolutePath) {
                        return@withContext Result.failure(IllegalStateException("A file with this name already exists"))
                    }
                    val renamed = oldFile.renameTo(newFile)
                    if (renamed) {
                        val newUri = Uri.fromFile(newFile).toString()
                        val updatedEntity = PdfEntity(
                            id = pdf.id,
                            uriString = newUri,
                            filePath = newFile.absolutePath,
                            fileName = sanitizedName,
                            fileSize = newFile.length(),
                            dateModified = newFile.lastModified(),
                            pageCount = pdf.pageCount,
                            lastOpenedTimestamp = pdf.lastOpenedTimestamp,
                            isFavorite = pdf.isFavorite,
                            lastReadPage = pdf.lastReadPage,
                            folderName = pdf.folderName,
                            isCorrupted = pdf.isCorrupted
                        )
                        pdfDao.insertOrUpdate(updatedEntity)
                        return@withContext Result.success(sanitizedName)
                    }
                }
            }

            // Fallback for MediaStore / SAF / DB
            pdfDao.renamePdf(pdf.id, sanitizedName)
            Result.success(sanitizedName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePdf(pdf: PdfDocumentItem): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            var physicalDeleted = false

            // Try file deletion if path exists
            if (pdf.filePath.isNotEmpty()) {
                val file = File(pdf.filePath)
                if (file.exists()) {
                    physicalDeleted = file.delete()
                }
            }

            // Try ContentResolver deletion if Uri is content scheme
            val uri = Uri.parse(pdf.uriString)
            if (uri.scheme == "content") {
                try {
                    context.contentResolver.delete(uri, null, null)
                    physicalDeleted = true
                } catch (e: Exception) {
                    // Ignored if system permissions require user prompt
                }
            }

            // Always remove from database
            pdfDao.deletePdfById(pdf.id)
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun sharePdf(pdf: PdfDocumentItem): Intent {
        val uri = Uri.parse(pdf.uriString)
        val shareUri: Uri = if (uri.scheme == "file" || pdf.filePath.isNotEmpty()) {
            val file = if (pdf.filePath.isNotEmpty()) File(pdf.filePath) else File(uri.path ?: "")
            try {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            } catch (e: Exception) {
                uri
            }
        } else {
            uri
        }

        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, pdf.fileName)
            putExtra(Intent.EXTRA_TEXT, "Sharing ${pdf.fileName} via PDFROX")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun filterAndSort(
        list: List<PdfDocumentItem>,
        searchQuery: String,
        sortOption: SortOption
    ): List<PdfDocumentItem> {
        val filtered = if (searchQuery.isBlank()) {
            list
        } else {
            val query = searchQuery.trim().lowercase()
            list.filter {
                it.fileName.lowercase().contains(query) ||
                it.folderName.lowercase().contains(query)
            }
        }

        return when (sortOption) {
            SortOption.DATE_DESC -> filtered.sortedByDescending { it.dateModified }
            SortOption.DATE_ASC -> filtered.sortedBy { it.dateModified }
            SortOption.NAME_ASC -> filtered.sortedBy { it.fileName.lowercase() }
            SortOption.NAME_DESC -> filtered.sortedByDescending { it.fileName.lowercase() }
            SortOption.SIZE_DESC -> filtered.sortedByDescending { it.fileSize }
            SortOption.SIZE_ASC -> filtered.sortedBy { it.fileSize }
            SortOption.RECENT_DESC -> filtered.sortedByDescending { it.lastOpenedTimestamp }
        }
    }
}
