package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.PdfRepository
import com.example.engine.PdfEngine
import com.example.model.PageViewMode
import com.example.model.PdfDocumentItem
import com.example.model.ReadingMode
import com.example.model.SortOption
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ActiveDialog {
    data class Rename(val pdf: PdfDocumentItem) : ActiveDialog
    data class Delete(val pdf: PdfDocumentItem) : ActiveDialog
    data class Details(val pdf: PdfDocumentItem) : ActiveDialog
    data object JumpToPage : ActiveDialog
    data object PermissionExplainer : ActiveDialog
}

enum class NavigationTab {
    HOME,
    LIBRARY,
    FAVORITES,
    SETTINGS
}

class PdfViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    val preferencesRepository = UserPreferencesRepository(application)
    val repository = PdfRepository(application, db.pdfDao(), preferencesRepository)
    val pdfEngine = PdfEngine(application)

    // Navigation & Screen states
    private val _currentTab = MutableStateFlow(NavigationTab.HOME)
    val currentTab: StateFlow<NavigationTab> = _currentTab.asStateFlow()

    private val _activeDialog = MutableStateFlow<ActiveDialog?>(null)
    val activeDialog: StateFlow<ActiveDialog?> = _activeDialog.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    // Preferences flows
    val themeMode: StateFlow<AppThemeMode> = preferencesRepository.themeMode
    val sortOption: StateFlow<SortOption> = preferencesRepository.sortOption
    val readingMode: StateFlow<ReadingMode> = preferencesRepository.readingMode
    val pageViewMode: StateFlow<PageViewMode> = preferencesRepository.pageViewMode
    val animationsEnabled: StateFlow<Boolean> = preferencesRepository.animationsEnabled
    val rememberLastPage: StateFlow<Boolean> = preferencesRepository.rememberLastPage

    // Search query for library & home
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Scanner state
    val isScanning: StateFlow<Boolean> = repository.isScanning
    val scanProgressMessage: StateFlow<String> = repository.scanProgressMessage

    // Stats
    val totalPdfCount: StateFlow<Int> = repository.totalPdfCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val favoriteCount: StateFlow<Int> = repository.favoriteCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val recentCount: StateFlow<Int> = repository.recentCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // Filtered & Sorted PDF lists
    val allPdfs: StateFlow<List<PdfDocumentItem>> = combine(
        repository.allPdfs,
        _searchQuery,
        sortOption
    ) { list, query, sort ->
        repository.filterAndSort(list, query, sort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoritePdfs: StateFlow<List<PdfDocumentItem>> = combine(
        repository.favoritePdfs,
        _searchQuery,
        sortOption
    ) { list, query, sort ->
        repository.filterAndSort(list, query, sort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentPdfs: StateFlow<List<PdfDocumentItem>> = repository.recentPdfs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active PDF Viewer State
    private val _currentViewingPdf = MutableStateFlow<PdfDocumentItem?>(null)
    val currentViewingPdf: StateFlow<PdfDocumentItem?> = _currentViewingPdf.asStateFlow()

    private val _viewerPage = MutableStateFlow(0)
    val viewerPage: StateFlow<Int> = _viewerPage.asStateFlow()

    private val _viewerPageCount = MutableStateFlow(0)
    val viewerPageCount: StateFlow<Int> = _viewerPageCount.asStateFlow()

    private val _isViewerFullScreen = MutableStateFlow(false)
    val isViewerFullScreen: StateFlow<Boolean> = _isViewerFullScreen.asStateFlow()

    private val _viewerZoomScale = MutableStateFlow(1.0f)
    val viewerZoomScale: StateFlow<Float> = _viewerZoomScale.asStateFlow()

    private val _isViewerSearchActive = MutableStateFlow(false)
    val isViewerSearchActive: StateFlow<Boolean> = _isViewerSearchActive.asStateFlow()

    private val _viewerSearchQuery = MutableStateFlow("")
    val viewerSearchQuery: StateFlow<String> = _viewerSearchQuery.asStateFlow()

    private val _viewerSearchResults = MutableStateFlow<List<PdfEngine.SearchResult>>(emptyList())
    val viewerSearchResults: StateFlow<List<PdfEngine.SearchResult>> = _viewerSearchResults.asStateFlow()

    private val _activeSearchResultIndex = MutableStateFlow(0)
    val activeSearchResultIndex: StateFlow<Int> = _activeSearchResultIndex.asStateFlow()

    private val _isViewerSearching = MutableStateFlow(false)
    val isViewerSearching: StateFlow<Boolean> = _isViewerSearching.asStateFlow()

    private val _viewerError = MutableStateFlow<String?>(null)
    val viewerError: StateFlow<String?> = _viewerError.asStateFlow()

    private var searchJob: Job? = null

    init {
        // Initial scan for sample files and device PDFs
        viewModelScope.launch {
            repository.scanAndSyncDevice()
        }
    }

    fun setTab(tab: NavigationTab) {
        _currentTab.value = tab
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearSearchQuery() {
        _searchQuery.value = ""
    }

    fun setSortOption(option: SortOption) {
        preferencesRepository.setSortOption(option)
    }

    fun setThemeMode(mode: AppThemeMode) {
        preferencesRepository.setThemeMode(mode)
    }

    fun setReadingMode(mode: ReadingMode) {
        preferencesRepository.setReadingMode(mode)
    }

    fun setPageViewMode(mode: PageViewMode) {
        preferencesRepository.setPageViewMode(mode)
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        preferencesRepository.setAnimationsEnabled(enabled)
    }

    fun setRememberLastPage(remember: Boolean) {
        preferencesRepository.setRememberLastPage(remember)
    }

    fun showDialog(dialog: ActiveDialog?) {
        _activeDialog.value = dialog
    }

    fun dismissDialog() {
        _activeDialog.value = null
    }

    fun showSnackbar(message: String) {
        _snackbarMessage.value = message
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun scanDevice() {
        viewModelScope.launch {
            repository.scanAndSyncDevice()
            showSnackbar("PDF Library updated")
        }
    }

    fun toggleFavorite(pdf: PdfDocumentItem) {
        viewModelScope.launch {
            repository.toggleFavorite(pdf)
            val updated = !pdf.isFavorite
            showSnackbar(if (updated) "Added to Favorites" else "Removed from Favorites")
        }
    }

    fun renamePdf(pdf: PdfDocumentItem, newName: String) {
        viewModelScope.launch {
            val result = repository.renamePdf(pdf, newName)
            if (result.isSuccess) {
                showSnackbar("Renamed to ${result.getOrNull()}")
                dismissDialog()
            } else {
                showSnackbar("Rename failed: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun deletePdf(pdf: PdfDocumentItem) {
        viewModelScope.launch {
            val result = repository.deletePdf(pdf)
            if (result.isSuccess) {
                showSnackbar("Deleted ${pdf.fileName}")
                if (_currentViewingPdf.value?.id == pdf.id) {
                    closePdfViewer()
                }
                dismissDialog()
            } else {
                showSnackbar("Failed to delete PDF")
            }
        }
    }

    fun clearRecentHistory() {
        viewModelScope.launch {
            repository.clearRecentHistory()
            showSnackbar("Recent history cleared")
        }
    }

    fun openPdf(pdf: PdfDocumentItem) {
        viewModelScope.launch {
            _viewerError.value = null
            _currentViewingPdf.value = pdf
            val initialPage = if (preferencesRepository.rememberLastPage.value && pdf.lastReadPage > 0) {
                pdf.lastReadPage
            } else {
                0
            }
            _viewerPage.value = initialPage
            _viewerZoomScale.value = 1.0f
            _isViewerFullScreen.value = false
            _isViewerSearchActive.value = false
            _viewerSearchQuery.value = ""
            _viewerSearchResults.value = emptyList()

            val pageCount = pdfEngine.getPageCount(pdf.uriString)
            if (pageCount == 0 && pdf.fileSize > 0) {
                _viewerError.value = "Unable to open this PDF. The file may be corrupted or password-protected."
            } else {
                _viewerPageCount.value = pageCount
            }

            repository.markOpened(pdf, initialPage)
        }
    }

    fun openExternalUri(uri: Uri) {
        viewModelScope.launch {
            val item = repository.addOrUpdateUri(uri)
            openPdf(item)
        }
    }

    fun openUserManual() {
        viewModelScope.launch {
            val manualItem = repository.getOrCreateUserManual()
            openPdf(manualItem)
        }
    }

    fun closePdfViewer() {
        val current = _currentViewingPdf.value
        if (current != null && preferencesRepository.rememberLastPage.value) {
            viewModelScope.launch {
                repository.updateLastReadPage(current.id, _viewerPage.value)
            }
        }
        _currentViewingPdf.value = null
        _viewerError.value = null
        _viewerSearchResults.value = emptyList()
        _isViewerSearchActive.value = false
    }

    fun setViewerPage(page: Int) {
        val maxPage = (_viewerPageCount.value - 1).coerceAtLeast(0)
        val clamped = page.coerceIn(0, maxPage)
        _viewerPage.value = clamped
        val current = _currentViewingPdf.value
        if (current != null) {
            viewModelScope.launch {
                repository.updateLastReadPage(current.id, clamped)
            }
        }
    }

    fun nextPage() {
        setViewerPage(_viewerPage.value + 1)
    }

    fun previousPage() {
        setViewerPage(_viewerPage.value - 1)
    }

    fun toggleFullScreen() {
        _isViewerFullScreen.value = !_isViewerFullScreen.value
    }

    fun setZoomScale(scale: Float) {
        _viewerZoomScale.value = scale.coerceIn(0.5f, 4.0f)
    }

    fun zoomIn() {
        setZoomScale(_viewerZoomScale.value + 0.25f)
    }

    fun zoomOut() {
        setZoomScale(_viewerZoomScale.value - 0.25f)
    }

    fun resetZoom() {
        _viewerZoomScale.value = 1.0f
    }

    fun toggleViewerSearch() {
        val active = !_isViewerSearchActive.value
        _isViewerSearchActive.value = active
        if (!active) {
            _viewerSearchQuery.value = ""
            _viewerSearchResults.value = emptyList()
        }
    }

    fun setViewerSearchQuery(query: String) {
        _viewerSearchQuery.value = query
        searchJob?.cancel()
        if (query.isBlank()) {
            _viewerSearchResults.value = emptyList()
            _isViewerSearching.value = false
            return
        }

        searchJob = viewModelScope.launch {
            _isViewerSearching.value = true
            delay(300) // Debounce
            val current = _currentViewingPdf.value ?: return@launch
            val results = pdfEngine.searchPdfText(current.uriString, query)
            _viewerSearchResults.value = results
            _activeSearchResultIndex.value = 0
            _isViewerSearching.value = false

            if (results.isNotEmpty()) {
                setViewerPage(results[0].pageIndex)
            }
        }
    }

    fun nextSearchResult() {
        val results = _viewerSearchResults.value
        if (results.isEmpty()) return
        val nextIdx = (_activeSearchResultIndex.value + 1) % results.size
        _activeSearchResultIndex.value = nextIdx
        setViewerPage(results[nextIdx].pageIndex)
    }

    fun prevSearchResult() {
        val results = _viewerSearchResults.value
        if (results.isEmpty()) return
        val prevIdx = if (_activeSearchResultIndex.value - 1 < 0) results.size - 1 else _activeSearchResultIndex.value - 1
        _activeSearchResultIndex.value = prevIdx
        setViewerPage(results[prevIdx].pageIndex)
    }

    fun sharePdf(pdf: PdfDocumentItem): Intent {
        return repository.sharePdf(pdf)
    }

    suspend fun getPageBitmap(pageIndex: Int, targetWidth: Int, readingMode: ReadingMode): Result<Bitmap> {
        val current = _currentViewingPdf.value ?: return Result.failure(IllegalStateException("No PDF loaded"))
        return pdfEngine.renderPage(current.uriString, pageIndex, targetWidth, readingMode)
    }

    suspend fun getThumbnailBitmap(uriString: String): Bitmap? {
        return pdfEngine.getThumbnail(uriString)
    }
}
