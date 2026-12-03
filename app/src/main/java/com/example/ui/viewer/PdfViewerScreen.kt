package com.example.ui.viewer

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NavigateBefore
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material.icons.filled.Pageview
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PageViewMode
import com.example.model.PdfDocumentItem
import com.example.model.ReadingMode
import com.example.ui.components.JumpToPageDialog
import com.example.ui.viewmodel.ActiveDialog
import com.example.ui.viewmodel.PdfViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    pdf: PdfDocumentItem,
    viewModel: PdfViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val currentPage by viewModel.viewerPage.collectAsState()
    val totalPages by viewModel.viewerPageCount.collectAsState()
    val isFullScreen by viewModel.isViewerFullScreen.collectAsState()
    val readingMode by viewModel.readingMode.collectAsState()
    val zoomScale by viewModel.viewerZoomScale.collectAsState()
    val isSearchActive by viewModel.isViewerSearchActive.collectAsState()
    val searchQuery by viewModel.viewerSearchQuery.collectAsState()
    val searchResults by viewModel.viewerSearchResults.collectAsState()
    val activeResultIdx by viewModel.activeSearchResultIndex.collectAsState()
    val isSearching by viewModel.isViewerSearching.collectAsState()
    val viewerError by viewModel.viewerError.collectAsState()

    var showJumpDialog by remember { mutableStateOf(false) }
    var viewerMenuExpanded by remember { mutableStateOf(false) }
    var readingModeMenuExpanded by remember { mutableStateOf(false) }

    // Pinch-to-zoom offset & scale state
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage)

    BackHandler {
        viewModel.closePdfViewer()
    }

    // Sync lazy list scroll with current page indicator
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .collect { firstIndex ->
                if (firstIndex != currentPage && firstIndex < totalPages) {
                    viewModel.setViewerPage(firstIndex)
                }
            }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                when (readingMode) {
                    ReadingMode.DARK_INVERT -> Color(0xFF0F172A)
                    ReadingMode.SEPIA -> Color(0xFFFBF0D9)
                    else -> MaterialTheme.colorScheme.background
                }
            )
    ) {
        // 1. Error Display (if failed to open)
        if (viewerError != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Unable to Open PDF",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = viewerError ?: "The file may be corrupted or unsupported.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { viewModel.openPdf(pdf) }) {
                        Text("Retry")
                    }
                    OutlinedButton(onClick = { viewModel.closePdfViewer() }) {
                        Text("Back to Library")
                    }
                }
            }
        } else if (totalPages == 0) {
            // Loading Spinner
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Loading PDF pages...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // 2. Interactive Zoomable Page Viewer (Continuous Vertical LazyColumn)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(0.8f, 3.5f)
                            if (scale > 1f) {
                                offset += pan
                            } else {
                                offset = Offset.Zero
                            }
                        }
                    }
                    .graphicsLayer {
                        scaleX = scale * zoomScale
                        scaleY = scale * zoomScale
                        translationX = offset.x
                        translationY = offset.y
                    }
            ) {
                val screenWidthPx = (maxWidth.value * 2.5f).toInt()

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = if (isFullScreen) 8.dp else 70.dp,
                            bottom = if (isFullScreen) 8.dp else 80.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    items(totalPages) { pageIndex ->
                        PdfPageView(
                            pageIndex = pageIndex,
                            totalPages = totalPages,
                            targetWidthPx = screenWidthPx,
                            readingMode = readingMode,
                            renderPage = { idx, width, mode ->
                                viewModel.getPageBitmap(idx, width, mode)
                            },
                            onPageTap = {
                                viewModel.toggleFullScreen()
                            }
                        )
                    }
                }
            }
        }

        // 3. Top Action Bar (Animated visibility on fullscreen)
        AnimatedVisibility(
            visible = !isFullScreen && viewerError == null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = 4.dp
            ) {
                Column {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = pdf.cleanNameWithoutExtension,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (totalPages > 0) "Page ${currentPage + 1} of $totalPages" else "Loading...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = { viewModel.closePdfViewer() },
                                modifier = Modifier.testTag("viewer_back_btn")
                            ) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                            }
                        },
                        actions = {
                            // Search in PDF Button
                            IconButton(
                                onClick = { viewModel.toggleViewerSearch() },
                                modifier = Modifier.testTag("viewer_search_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search text in PDF",
                                    tint = if (isSearchActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }

                            // Reading Mode Switcher Button
                            Box {
                                IconButton(
                                    onClick = { readingModeMenuExpanded = true },
                                    modifier = Modifier.testTag("viewer_reading_mode_btn")
                                ) {
                                    Icon(
                                        imageVector = when (readingMode) {
                                            ReadingMode.DARK_INVERT -> Icons.Default.DarkMode
                                            ReadingMode.SEPIA -> Icons.Default.Contrast
                                            else -> Icons.Default.MenuBook
                                        },
                                        contentDescription = "Reading Mode",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }

                                DropdownMenu(
                                    expanded = readingModeMenuExpanded,
                                    onDismissRequest = { readingModeMenuExpanded = false }
                                ) {
                                    ReadingMode.values().forEach { mode ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = mode.displayName,
                                                    fontWeight = if (mode == readingMode) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (mode == readingMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            onClick = {
                                                viewModel.setReadingMode(mode)
                                                readingModeMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Share PDF Button
                            IconButton(
                                onClick = {
                                    val shareIntent = viewModel.sharePdf(pdf)
                                    context.startActivity(Intent.createChooser(shareIntent, "Share ${pdf.fileName}"))
                                },
                                modifier = Modifier.testTag("viewer_share_btn")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share PDF")
                            }

                            // More Options
                            Box {
                                IconButton(onClick = { viewerMenuExpanded = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "More")
                                }

                                DropdownMenu(
                                    expanded = viewerMenuExpanded,
                                    onDismissRequest = { viewerMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Jump to Page") },
                                        leadingIcon = { Icon(Icons.Default.MenuBook, contentDescription = null) },
                                        onClick = {
                                            viewerMenuExpanded = false
                                            showJumpDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Fit Width / Reset Zoom") },
                                        leadingIcon = { Icon(Icons.Default.FitScreen, contentDescription = null) },
                                        onClick = {
                                            scale = 1f
                                            offset = Offset.Zero
                                            viewModel.resetZoom()
                                            viewerMenuExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("File Details") },
                                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                        onClick = {
                                            viewerMenuExpanded = false
                                            viewModel.showDialog(ActiveDialog.Details(pdf))
                                        }
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent
                        )
                    )

                    // In-Viewer Search Bar & Navigation Banner
                    AnimatedVisibility(visible = isSearchActive) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { viewModel.setViewerSearchQuery(it) },
                                        placeholder = { Text("Search text inside PDF...") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("in_pdf_search_input"),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        trailingIcon = {
                                            if (searchQuery.isNotEmpty()) {
                                                IconButton(onClick = { viewModel.setViewerSearchQuery("") }) {
                                                    Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    )

                                    Spacer(modifier = Modifier.width(6.dp))

                                    // Next Match Button
                                    IconButton(
                                        onClick = {
                                            viewModel.nextSearchResult()
                                            if (searchResults.isNotEmpty()) {
                                                scope.launch {
                                                    listState.animateScrollToItem(searchResults[activeResultIdx].pageIndex)
                                                }
                                            }
                                        },
                                        enabled = searchResults.isNotEmpty()
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next result")
                                    }

                                    // Prev Match Button
                                    IconButton(
                                        onClick = {
                                            viewModel.prevSearchResult()
                                            if (searchResults.isNotEmpty()) {
                                                scope.launch {
                                                    listState.animateScrollToItem(searchResults[activeResultIdx].pageIndex)
                                                }
                                            }
                                        },
                                        enabled = searchResults.isNotEmpty()
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous result")
                                    }

                                    // Close Search Bar
                                    IconButton(onClick = { viewModel.toggleViewerSearch() }) {
                                        Icon(Icons.Default.Close, contentDescription = "Close Search")
                                    }
                                }

                                if (isSearching) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Searching PDF text...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else if (searchQuery.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    if (searchResults.isEmpty()) {
                                        Text(
                                            text = "No text matches found for '$searchQuery' (or scanned document)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        val active = searchResults.getOrNull(activeResultIdx)
                                        Text(
                                            text = "Match ${activeResultIdx + 1} of ${searchResults.size} • Page ${if (active != null) active.pageIndex + 1 else 1}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Bottom Floating Controls (Page jump, Zoom, Fullscreen)
        AnimatedVisibility(
            visible = !isFullScreen && totalPages > 0 && viewerError == null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = 8.dp,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                ),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Previous Page Button
                    IconButton(
                        onClick = {
                            if (currentPage > 0) {
                                viewModel.previousPage()
                                scope.launch { listState.animateScrollToItem(currentPage - 1) }
                            }
                        },
                        enabled = currentPage > 0,
                        modifier = Modifier.size(36.dp).testTag("prev_page_btn")
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Page")
                    }

                    // Page Indicator Pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showJumpDialog = true }
                            .testTag("page_indicator_btn")
                    ) {
                        Text(
                            text = "${currentPage + 1} / $totalPages",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }

                    // Next Page Button
                    IconButton(
                        onClick = {
                            if (currentPage < totalPages - 1) {
                                viewModel.nextPage()
                                scope.launch { listState.animateScrollToItem(currentPage + 1) }
                            }
                        },
                        enabled = currentPage < totalPages - 1,
                        modifier = Modifier.size(36.dp).testTag("next_page_btn")
                    ) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next Page")
                    }

                    // Zoom Out
                    IconButton(
                        onClick = { viewModel.zoomOut() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", modifier = Modifier.size(20.dp))
                    }

                    // Zoom In
                    IconButton(
                        onClick = { viewModel.zoomIn() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", modifier = Modifier.size(20.dp))
                    }

                    // Full Screen Toggle
                    IconButton(
                        onClick = { viewModel.toggleFullScreen() },
                        modifier = Modifier.size(36.dp).testTag("fullscreen_toggle_btn")
                    ) {
                        Icon(Icons.Default.Fullscreen, contentDescription = "Fullscreen", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // 5. Exit Fullscreen floating pill if in fullscreen
        if (isFullScreen) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .clip(CircleShape)
                    .clickable { viewModel.toggleFullScreen() }
            ) {
                Icon(
                    imageVector = Icons.Default.FullscreenExit,
                    contentDescription = "Exit Fullscreen",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(12.dp).size(24.dp)
                )
            }
        }

        // Jump To Page Dialog
        if (showJumpDialog && totalPages > 0) {
            JumpToPageDialog(
                currentPage = currentPage,
                totalPages = totalPages,
                onDismiss = { showJumpDialog = false },
                onJumpToPage = { targetIndex ->
                    viewModel.setViewerPage(targetIndex)
                    scope.launch { listState.scrollToItem(targetIndex) }
                    showJumpDialog = false
                }
            )
        }
    }
}

@Composable
private fun PdfPageView(
    pageIndex: Int,
    totalPages: Int,
    targetWidthPx: Int,
    readingMode: ReadingMode,
    renderPage: suspend (Int, Int, ReadingMode) -> Result<Bitmap>,
    onPageTap: () -> Unit
) {
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pageIndex, targetWidthPx, readingMode) {
        isLoading = true
        error = null
        val result = renderPage(pageIndex, targetWidthPx, readingMode)
        if (result.isSuccess) {
            pageBitmap = result.getOrNull()
        } else {
            error = result.exceptionOrNull()?.message
        }
        isLoading = false
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onPageTap() },
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = when (readingMode) {
                ReadingMode.DARK_INVERT -> Color(0xFF1E293B)
                ReadingMode.SEPIA -> Color(0xFFF4EAD2)
                else -> Color.White
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (pageBitmap != null) (pageBitmap!!.width.toFloat() / pageBitmap!!.height.toFloat()) else (1f / 1.414f)),
            contentAlignment = Alignment.Center
        ) {
            if (pageBitmap != null) {
                Image(
                    bitmap = pageBitmap!!.asImageBitmap(),
                    contentDescription = "Page ${pageIndex + 1}",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            } else if (isLoading) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 3.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Rendering page ${pageIndex + 1}...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (error != null) {
                Text(
                    text = "Failed to render page ${pageIndex + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
