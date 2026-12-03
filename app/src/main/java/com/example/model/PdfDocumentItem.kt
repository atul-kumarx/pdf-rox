package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PdfDocumentItem(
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
    val formattedFileSize: String
        get() {
            if (fileSize <= 0) return "0 B"
            val units = arrayOf("B", "KB", "MB", "GB", "TB")
            val digitGroups = (Math.log10(fileSize.toDouble()) / Math.log10(1024.0)).toInt()
            val adjustedGroup = digitGroups.coerceIn(0, units.size - 1)
            val sizeInUnit = fileSize / Math.pow(1024.0, adjustedGroup.toDouble())
            return String.format(Locale.getDefault(), "%.1f %s", sizeInUnit, units[adjustedGroup])
        }

    val formattedDateModified: String
        get() {
            if (dateModified <= 0) return "Unknown"
            val sdf = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault())
            return sdf.format(Date(dateModified))
        }

    val formattedLastOpened: String
        get() {
            if (lastOpenedTimestamp <= 0) return "Never opened"
            val diff = System.currentTimeMillis() - lastOpenedTimestamp
            return when {
                diff < 60_000 -> "Just now"
                diff < 3600_000 -> "${diff / 60_000}m ago"
                diff < 86400_000 -> "${diff / 3600_000}h ago"
                else -> {
                    val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                    sdf.format(Date(lastOpenedTimestamp))
                }
            }
        }

    val cleanNameWithoutExtension: String
        get() = fileName.removeSuffix(".pdf").removeSuffix(".PDF")
}
