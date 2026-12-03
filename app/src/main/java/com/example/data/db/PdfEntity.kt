package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.PdfDocumentItem

@Entity(
    tableName = "pdf_documents",
    indices = [
        Index(value = ["uriString"], unique = true),
        Index(value = ["isFavorite"]),
        Index(value = ["lastOpenedTimestamp"])
    ]
)
data class PdfEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val uriString: String,
    val filePath: String = "",
    val fileName: String,
    val fileSize: Long = 0L,
    val dateModified: Long = 0L,
    val pageCount: Int = 0,
    val lastOpenedTimestamp: Long = 0L,
    val isFavorite: Boolean = false,
    val lastReadPage: Int = 0,
    val folderName: String = "",
    val isCorrupted: Boolean = false
) {
    fun toModel(): PdfDocumentItem = PdfDocumentItem(
        id = id,
        uriString = uriString,
        filePath = filePath,
        fileName = fileName,
        fileSize = fileSize,
        dateModified = dateModified,
        pageCount = pageCount,
        lastOpenedTimestamp = lastOpenedTimestamp,
        isFavorite = isFavorite,
        lastReadPage = lastReadPage,
        folderName = folderName,
        isCorrupted = isCorrupted
    )

    companion object {
        fun fromModel(model: PdfDocumentItem): PdfEntity = PdfEntity(
            id = model.id,
            uriString = model.uriString,
            filePath = model.filePath,
            fileName = model.fileName,
            fileSize = model.fileSize,
            dateModified = model.dateModified,
            pageCount = model.pageCount,
            lastOpenedTimestamp = model.lastOpenedTimestamp,
            isFavorite = model.isFavorite,
            lastReadPage = model.lastReadPage,
            folderName = model.folderName,
            isCorrupted = model.isCorrupted
        )
    }
}
