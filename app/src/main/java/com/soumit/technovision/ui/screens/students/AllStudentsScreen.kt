package com.soumit.technovision.ui.screens.students

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.soumit.technovision.R
import com.soumit.technovision.data.model.StudentModel
import com.soumit.technovision.ui.common.LocalDeviceUiConfig
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.PreviewNavTab
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.screens.students.components.StudentCard
import com.soumit.technovision.ui.theme.TechnoVisionTheme

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Sort
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun AllStudentsScreen(
    onBack: () -> Unit,
    onNavigateToUpdateDelete: (String) -> Unit,
    onNavigateToViewer: (String) -> Unit,
    onNavigateToSessionEnd: () -> Unit = {},
    viewModel: AllStudentsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AllStudentsContent(
        uiState = uiState,
        onSearchQueryChange = viewModel::onSearchQueryChanged,
        onClassFilterSelected = viewModel::onClassFilterSelected,
        onStatusFilterSelected = viewModel::onStatusFilterSelected,
        onDuesOnlyToggled = viewModel::onDuesOnlyToggled,
        onSortOptionSelected = viewModel::onSortOptionSelected,
        onNavigateToSessionEnd = onNavigateToSessionEnd,
        onRefresh = viewModel::refresh,
        onBack = onBack,
        onNavigateToUpdateDelete = onNavigateToUpdateDelete,
        onNavigateToViewer = onNavigateToViewer
    )
}

@Composable
private fun ShimmerStudentCard(brushProvider: () -> Brush) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .drawBehind { drawRect(brushProvider()) }
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .drawBehind { drawRect(brushProvider()) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.4f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .drawBehind { drawRect(brushProvider()) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllStudentsContent(
    uiState: AllStudentsUiState,
    onSearchQueryChange: (String) -> Unit,
    onClassFilterSelected: (String) -> Unit = {},
    onStatusFilterSelected: (com.soumit.technovision.data.model.StudentStatus) -> Unit = {},
    onDuesOnlyToggled: (Boolean) -> Unit = {},
    onSortOptionSelected: (StudentSortOption) -> Unit = {},
    onRefresh: () -> Unit = {},
    onBack: () -> Unit,
    onNavigateToUpdateDelete: (String) -> Unit,
    onNavigateToViewer: (String) -> Unit,
    onNavigateToSessionEnd: () -> Unit = {}
) {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val uiConfig = LocalDeviceUiConfig.current
    val gridState = rememberLazyGridState()
    var sortMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var isSearchActive by rememberSaveable { mutableStateOf(uiState.searchQuery.isNotBlank()) }
    val classOptions = remember {
        listOf("All", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII")
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    com.soumit.technovision.ui.common.TopBarSearchTitle(
                        title = stringResource(R.string.title_student_directory),
                        isSearchActive = isSearchActive,
                        query = uiState.searchQuery,
                        onQueryChange = onSearchQueryChange,
                        placeholder = stringResource(R.string.student_search_hint)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (isSearchActive) {
                            onSearchQueryChange("")
                            isSearchActive = false
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    com.soumit.technovision.ui.common.TopBarSearchAction(
                        isSearchActive = isSearchActive,
                        query = uiState.searchQuery,
                        onQueryChange = onSearchQueryChange,
                        onSearchActiveChange = { isSearchActive = it }
                    )
                    IconButton(onClick = { sortMenuExpanded = true }) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort & Filter")
                    }
                    if (uiConfig.isTv) {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        val density = LocalDensity.current
        var headerHeightPx by remember { mutableIntStateOf(0) }
        var headerOffsetPx by remember { mutableFloatStateOf(0f) }

        val floatingHeaderNestedScroll = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    val delta = available.y
                    val newOffset = (headerOffsetPx + delta).coerceIn(-headerHeightPx.toFloat(), 0f)
                    headerOffsetPx = newOffset
                    return Offset.Zero
                }
            }
        }

        val headerHeightDp = with(density) { headerHeightPx.toDp() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .nestedScroll(floatingHeaderNestedScroll)
        ) {
                // Content area (behind floating header)
                val listContentModifier = Modifier
                    .fillMaxSize()
                    .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 0.dp)

                if (uiState.isLoading) {
                    val transition = rememberInfiniteTransition(label = "ShimmerTransition")
                    val translateAnim = transition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1000f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1200),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "ShimmerTranslate"
                    )
                    val baseVariant = MaterialTheme.colorScheme.surfaceVariant
                    val shimmerColors = remember(baseVariant) {
                        listOf(
                            baseVariant.copy(alpha = 0.6f),
                            baseVariant.copy(alpha = 0.2f),
                            baseVariant.copy(alpha = 0.6f)
                        )
                    }
                    val brushProvider = {
                        Brush.linearGradient(
                            colors = shimmerColors,
                            start = Offset.Zero,
                            end = Offset(x = translateAnim.value, y = translateAnim.value)
                        )
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = listContentModifier.padding(top = headerHeightDp + 10.dp, bottom = 12.dp)
                    ) {
                        repeat(5) {
                            ShimmerStudentCard(brushProvider = brushProvider)
                        }
                    }
                } else if (uiState.filteredStudents.isEmpty()) {
                    Box(
                        modifier = listContentModifier.padding(top = headerHeightDp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (uiState.errorMessage != null) stringResource(R.string.common_error_prefix, uiState.errorMessage) else stringResource(R.string.student_empty_list),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = if (uiConfig.isMediumOrWider) {
                            GridCells.Adaptive(uiConfig.gridMinCellWidth)
                        } else {
                            GridCells.Fixed(1)
                        },
                        state = gridState,
                        contentPadding = PaddingValues(top = headerHeightDp + 10.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = listContentModifier
                    ) {
                        items(uiState.filteredStudents, key = { it.id }, contentType = { "student_item" }) { student ->
                            val outstandingDue = uiState.outstandingBalances[student.id] ?: 0L
                            StudentCard(
                                student = student,
                                outstandingDue = outstandingDue,
                                userRole = uiState.userRole,
                                onCardClicked = { onNavigateToViewer(student.id) },
                                onEditSelected = { onNavigateToUpdateDelete(student.id) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }

                // Floating Search & Filter Chips Header (transparent so cards visibly pass behind)
                Surface(
                    color = androidx.compose.ui.graphics.Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .onSizeChanged { headerHeightPx = it.height }
                        .graphicsLayer { translationY = headerOffsetPx }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                // Active Filters Summary
                val activeFiltersCount = (if (uiState.selectedClassFilter != "All") 1 else 0) +
                        (if (uiState.duesOnlyFilter) 1 else 0) +
                        (if (uiState.selectedStatus != com.soumit.technovision.data.model.StudentStatus.ACTIVE) 1 else 0) +
                        (if (uiState.sortOption != StudentSortOption.NAME_ASC) 1 else 0) +
                        (if (uiState.searchQuery.isNotBlank()) 1 else 0)

                if (activeFiltersCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Showing ${uiState.filteredStudents.size} student${if (uiState.filteredStudents.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                        TextButton(
                            onClick = {
                                onSearchQueryChange("")
                                onClassFilterSelected("All")
                                onDuesOnlyToggled(false)
                                onStatusFilterSelected(com.soumit.technovision.data.model.StudentStatus.ACTIVE)
                                onSortOptionSelected(StudentSortOption.NAME_ASC)
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Reset Filters", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    if (sortMenuExpanded) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { sortMenuExpanded = false }
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp
            ) {
                SortAndFilterSheetContent(
                    uiState = uiState,
                    classOptions = classOptions,
                    onSortOptionSelected = onSortOptionSelected,
                    onDuesOnlyToggled = onDuesOnlyToggled,
                    onStatusFilterSelected = onStatusFilterSelected,
                    onClassFilterSelected = onClassFilterSelected,
                    onResetSearch = { onSearchQueryChange("") },
                    onDone = { sortMenuExpanded = false }
                )
            }
        }
    }
    }
}

@Composable
private fun SortAndFilterSheetContent(
    uiState: AllStudentsUiState,
    classOptions: List<String>,
    onSortOptionSelected: (StudentSortOption) -> Unit,
    onDuesOnlyToggled: (Boolean) -> Unit,
    onStatusFilterSelected: (com.soumit.technovision.data.model.StudentStatus) -> Unit,
    onClassFilterSelected: (String) -> Unit,
    onResetSearch: () -> Unit = {},
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Sort & Filter",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            TextButton(
                onClick = {
                    onResetSearch()
                    onSortOptionSelected(StudentSortOption.NAME_ASC)
                    onDuesOnlyToggled(false)
                    onStatusFilterSelected(com.soumit.technovision.data.model.StudentStatus.ACTIVE)
                    onClassFilterSelected("All")
                }
            ) {
                Text("Reset")
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Sort By", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            com.soumit.technovision.ui.common.AppFilterChipRow(
                items = StudentSortOption.entries,
                selectedItem = uiState.sortOption,
                onItemSelected = onSortOptionSelected,
                label = { it.displayName }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Dues Pending Only", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text("Show only students with unpaid fees", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = uiState.duesOnlyFilter,
                onCheckedChange = onDuesOnlyToggled
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Status", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            com.soumit.technovision.ui.common.AppFilterChipRow(
                items = com.soumit.technovision.data.model.StudentStatus.entries,
                selectedItem = uiState.selectedStatus,
                onItemSelected = onStatusFilterSelected,
                label = { it.label }
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Class", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            com.soumit.technovision.ui.common.AppFilterChipRow(
                items = classOptions,
                selectedItem = uiState.selectedClassFilter,
                onItemSelected = onClassFilterSelected,
                label = { className -> if (className == "All") "All Classes" else "Class $className" }
            )
        }

        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Done")
        }
    }
}


private val previewScrollStudents: List<StudentModel> by lazy {
    val base = com.soumit.technovision.ui.common.PreviewData.students
    val demoNames = listOf(
        "Aarav Sharma", "Diya Banerjee", "Rohan Das", "Ananya Roy", "Kabir Sen",
        "Ishita Ghosh", "Arjun Mukherjee", "Meera Nair", "Vikram Bose", "Sneha Chatterjee",
        "Aditya Dutta", "Priya Mitra", "Siddharth Pal", "Kavya Chakraborty", "Nikhil Dey"
    )
    demoNames.mapIndexed { index, name ->
        val template = base[index % base.size]
        template.copy(id = "preview_student_$index", fullName = name)
    }
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun AllStudentsScreenPreviewLight() {
    val previewState = AllStudentsUiState(
        students = previewScrollStudents,
        filteredStudents = previewScrollStudents,
        outstandingBalances = com.soumit.technovision.ui.common.PreviewData.outstandingBalances,
        isLoading = false,
        userRole = "owner"
    )
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.STUDENTS) {
            AllStudentsContent(
                uiState = previewState,
                onSearchQueryChange = {},
                onBack = {},
                onNavigateToUpdateDelete = {},
                onNavigateToViewer = {}
            )
        }
    }
}

@Preview(name = "Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun AllStudentsScreenPreviewDark() {
    val previewState = AllStudentsUiState(
        students = previewScrollStudents,
        filteredStudents = previewScrollStudents,
        outstandingBalances = com.soumit.technovision.ui.common.PreviewData.outstandingBalances,
        isLoading = false,
        userRole = "owner"
    )
    TechnoVisionTheme(darkTheme = true) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.STUDENTS) {
            AllStudentsContent(
                uiState = previewState,
                onSearchQueryChange = {},
                onBack = {},
                onNavigateToViewer = {},
                onNavigateToUpdateDelete = {}
            )
        }
    }
}

@Preview(name = "Sort & Filter Sheet - Light", showBackground = true)
@Composable
fun SortAndFilterSheetPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        Surface {
            SortAndFilterSheetContent(
                uiState = AllStudentsUiState(duesOnlyFilter = true),
                classOptions = listOf("All", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"),
                onSortOptionSelected = {},
                onDuesOnlyToggled = {},
                onStatusFilterSelected = {},
                onClassFilterSelected = {},
                onDone = {}
            )
        }
    }
}

@Preview(name = "Sort & Filter Sheet - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun SortAndFilterSheetPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        Surface {
            SortAndFilterSheetContent(
                uiState = AllStudentsUiState(duesOnlyFilter = true),
                classOptions = listOf("All", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"),
                onSortOptionSelected = {},
                onDuesOnlyToggled = {},
                onStatusFilterSelected = {},
                onClassFilterSelected = {},
                onDone = {}
            )
        }
    }
}
