package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PdfDao {
    @Query("SELECT * FROM pdf_documents ORDER BY dateModified DESC")
    fun getAllPdfs(): Flow<List<PdfEntity>>

    @Query("SELECT * FROM pdf_documents WHERE isFavorite = 1 ORDER BY dateModified DESC")
    fun getFavoritePdfs(): Flow<List<PdfEntity>>

    @Query("SELECT * FROM pdf_documents WHERE lastOpenedTimestamp > 0 ORDER BY lastOpenedTimestamp DESC LIMIT 20")
    fun getRecentPdfs(): Flow<List<PdfEntity>>

    @Query("SELECT * FROM pdf_documents WHERE id = :id LIMIT 1")
    suspend fun getPdfById(id: Long): PdfEntity?

    @Query("SELECT * FROM pdf_documents WHERE uriString = :uriString LIMIT 1")
    suspend fun getPdfByUri(uriString: String): PdfEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPdfs(pdfs: List<PdfEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(pdf: PdfEntity): Long

    @Update
    suspend fun updatePdf(pdf: PdfEntity)

    @Query("UPDATE pdf_documents SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE pdf_documents SET fileName = :newName WHERE id = :id")
    suspend fun renamePdf(id: Long, newName: String)

    @Query("UPDATE pdf_documents SET lastOpenedTimestamp = :timestamp, lastReadPage = :page WHERE id = :id")
    suspend fun updateLastOpened(id: Long, timestamp: Long, page: Int)

    @Query("UPDATE pdf_documents SET lastReadPage = :page WHERE id = :id")
    suspend fun updateLastReadPage(id: Long, page: Int)

    @Query("DELETE FROM pdf_documents WHERE id = :id")
    suspend fun deletePdfById(id: Long)

    @Query("DELETE FROM pdf_documents WHERE uriString = :uriString")
    suspend fun deletePdfByUri(uriString: String)

    @Query("UPDATE pdf_documents SET lastOpenedTimestamp = 0")
    suspend fun clearRecentHistory()

    @Query("DELETE FROM pdf_documents WHERE uriString NOT IN (:existingUris)")
    suspend fun removeDeletedUris(existingUris: List<String>)

    @Query("SELECT COUNT(*) FROM pdf_documents")
    fun getPdfCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM pdf_documents WHERE isFavorite = 1")
    fun getFavoriteCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM pdf_documents WHERE lastOpenedTimestamp > 0")
    fun getRecentCount(): Flow<Int>
}
