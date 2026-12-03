package com.example.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.model.PageViewMode
import com.example.model.ReadingMode
import com.example.model.SortOption
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class UserPreferencesRepository(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("pdfrox_prefs", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _sortOption = MutableStateFlow(loadSortOption())
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _readingMode = MutableStateFlow(loadReadingMode())
    val readingMode: StateFlow<ReadingMode> = _readingMode.asStateFlow()

    private val _pageViewMode = MutableStateFlow(loadPageViewMode())
    val pageViewMode: StateFlow<PageViewMode> = _pageViewMode.asStateFlow()

    private val _animationsEnabled = MutableStateFlow(prefs.getBoolean(KEY_ANIMATIONS, true))
    val animationsEnabled: StateFlow<Boolean> = _animationsEnabled.asStateFlow()

    private val _rememberLastPage = MutableStateFlow(prefs.getBoolean(KEY_REMEMBER_LAST_PAGE, true))
    val rememberLastPage: StateFlow<Boolean> = _rememberLastPage.asStateFlow()

    private val _firstLaunchCompleted = MutableStateFlow(prefs.getBoolean(KEY_FIRST_LAUNCH, false))
    val firstLaunchCompleted: StateFlow<Boolean> = _firstLaunchCompleted.asStateFlow()

    private fun loadThemeMode(): AppThemeMode {
        val name = prefs.getString(KEY_THEME, AppThemeMode.DARK.name) ?: AppThemeMode.DARK.name
        return try {
            AppThemeMode.valueOf(name)
        } catch (e: Exception) {
            AppThemeMode.DARK
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
    }

    private fun loadSortOption(): SortOption {
        val name = prefs.getString(KEY_SORT, SortOption.DATE_DESC.name) ?: SortOption.DATE_DESC.name
        return try {
            SortOption.valueOf(name)
        } catch (e: Exception) {
            SortOption.DATE_DESC
        }
    }

    fun setSortOption(option: SortOption) {
        prefs.edit().putString(KEY_SORT, option.name).apply()
        _sortOption.value = option
    }

    private fun loadReadingMode(): ReadingMode {
        val name = prefs.getString(KEY_READING_MODE, ReadingMode.NORMAL.name) ?: ReadingMode.NORMAL.name
        return try {
            ReadingMode.valueOf(name)
        } catch (e: Exception) {
            ReadingMode.NORMAL
        }
    }

    fun setReadingMode(mode: ReadingMode) {
        prefs.edit().putString(KEY_READING_MODE, mode.name).apply()
        _readingMode.value = mode
    }

    private fun loadPageViewMode(): PageViewMode {
        val name = prefs.getString(KEY_PAGE_VIEW_MODE, PageViewMode.CONTINUOUS_VERTICAL.name) ?: PageViewMode.CONTINUOUS_VERTICAL.name
        return try {
            PageViewMode.valueOf(name)
        } catch (e: Exception) {
            PageViewMode.CONTINUOUS_VERTICAL
        }
    }

    fun setPageViewMode(mode: PageViewMode) {
        prefs.edit().putString(KEY_PAGE_VIEW_MODE, mode.name).apply()
        _pageViewMode.value = mode
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ANIMATIONS, enabled).apply()
        _animationsEnabled.value = enabled
    }

    fun setRememberLastPage(remember: Boolean) {
        prefs.edit().putBoolean(KEY_REMEMBER_LAST_PAGE, remember).apply()
        _rememberLastPage.value = remember
    }

    fun setFirstLaunchCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_FIRST_LAUNCH, completed).apply()
        _firstLaunchCompleted.value = completed
    }

    fun isBuiltInManualSeeded(): Boolean {
        return prefs.getBoolean(KEY_BUILTIN_MANUAL_SEEDED, false)
    }

    fun setBuiltInManualSeeded(seeded: Boolean) {
        prefs.edit().putBoolean(KEY_BUILTIN_MANUAL_SEEDED, seeded).apply()
    }

    companion object {
        private const val KEY_THEME = "key_theme_mode"
        private const val KEY_SORT = "key_sort_option"
        private const val KEY_READING_MODE = "key_reading_mode"
        private const val KEY_PAGE_VIEW_MODE = "key_page_view_mode"
        private const val KEY_ANIMATIONS = "key_animations_enabled"
        private const val KEY_REMEMBER_LAST_PAGE = "key_remember_last_page"
        private const val KEY_FIRST_LAUNCH = "key_first_launch_done"
        private const val KEY_BUILTIN_MANUAL_SEEDED = "key_builtin_manual_seeded"
    }
}
