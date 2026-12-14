package com.soumit.technovision.ui.screens.students

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soumit.technovision.ui.common.AdaptiveTwoPaneLayout
import com.soumit.technovision.ui.common.LocalDeviceUiConfig
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.TabletAndTvDarkPreviews
import com.soumit.technovision.ui.common.TabletAndTvLightPreviews
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.common.safeDialPhone
import com.soumit.technovision.ui.common.safeOpenWhatsApp
import com.soumit.technovision.ui.common.tvFocusHighlight
import com.soumit.technovision.ui.common.tvTextFieldKeyHandling
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun BirthdayCalendarScreen(
    onBack: () -> Unit,
    onStudentClick: (String) -> Unit,
    viewModel: BirthdayCalendarViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    BirthdayCalendarContent(
        uiState = uiState,
        onBack = onBack,
        onStudentClick = onStudentClick,
        onPreviousMonth = viewModel::onPreviousMonth,
        onNextMonth = viewModel::onNextMonth,
        onJumpToToday = viewModel::onJumpToToday,
        onDateSelected = viewModel::onDateSelected,
        onSearchQueryChange = viewModel::onSearchQueryChanged,
        onClassFilterSelected = viewModel::onClassFilterSelected,
        onTabSelected = viewModel::onTabSelected,
        onCallStudent = { phone -> dialStudent(context, phone) },
        onWhatsAppWish = { phone, name -> sendWhatsAppWish(context, phone, name) }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BirthdayCalendarContent(
    uiState: BirthdayCalendarUiState,
    onBack: () -> Unit,
    onStudentClick: (String) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClassFilterSelected: (String) -> Unit,
    onTabSelected: (Int) -> Unit,
    onCallStudent: (String) -> Unit,
    onWhatsAppWish: (String, String) -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val uiConfig = LocalDeviceUiConfig.current
    val innerHorizontal = if (uiConfig.isMediumOrWider) 0.dp else 16.dp

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Birthday Calendar") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .adaptiveScreenPadding(compactHorizontal = 0.dp, compactVertical = 0.dp)
        ) {
            // 1. Search Bar & Class Filter Chips
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = innerHorizontal, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvTextFieldKeyHandling(moveFocusNextOnEnter = false),
                    shape = MaterialTheme.shapes.medium,
                    placeholder = { Text("Search by name, class, school, phone...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotBlank()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true
                )

                if (uiState.availableClasses.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.availableClasses.forEach { className ->
                            val isSelected = uiState.selectedClassFilter == className
                            FilterChip(
                                selected = isSelected,
                                onClick = { onClassFilterSelected(className) },
                                modifier = Modifier.tvFocusHighlight(),
                                label = { Text(if (className == "All") "All Classes" else "Class $className") },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null
                            )
                        }
                    }
                }
            }

            // 2. Today's Celebrations Highlight Banner
            TodaysCelebrationsBanner(
                todaysBirthdays = uiState.todaysBirthdays,
                nextCelebration = uiState.nextUpcomingCelebration,
                onStudentClick = onStudentClick,
                onCallStudent = onCallStudent,
                onWhatsAppWish = onWhatsAppWish,
                horizontalPadding = innerHorizontal
            )

            // 3. Primary Tab Row (only when Month View is enabled in Settings)
            if (uiState.showMonthView) {
                PrimaryTabRow(
                    selectedTabIndex = uiState.selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Tab(
                        selected = uiState.selectedTab == 0,
                        onClick = { onTabSelected(0) },
                        modifier = Modifier.tvFocusHighlight(),
                        text = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("Month View")
                            }
                        }
                    )
                    Tab(
                        selected = uiState.selectedTab == 1,
                        onClick = { onTabSelected(1) },
                        modifier = Modifier.tvFocusHighlight(),
                        text = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("Upcoming Timeline")
                            }
                        }
                    )
                }
            }

            // 4. Tab Content
            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
            } else if (uiState.errorMessage != null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Error: ${uiState.errorMessage}",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else if (uiState.showMonthView && uiState.selectedTab == 0) {
                MonthCalendarTabView(
                    uiState = uiState,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToToday = onJumpToToday,
                    onDateSelected = onDateSelected,
                    onStudentClick = onStudentClick,
                    onCallStudent = onCallStudent,
                    onWhatsAppWish = onWhatsAppWish
                )
            } else {
                UpcomingTimelineTabView(
                    items = uiState.timelineUpcomingItems,
                    onStudentClick = onStudentClick,
                    onCallStudent = onCallStudent,
                    onWhatsAppWish = onWhatsAppWish
                )
            }
        }
    }
}

@Composable
fun TodaysCelebrationsBanner(
    todaysBirthdays: List<StudentBirthdayItem>,
    nextCelebration: StudentBirthdayItem?,
    onStudentClick: (String) -> Unit,
    onCallStudent: (String) -> Unit,
    onWhatsAppWish: (String, String) -> Unit,
    horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp
) {
    if (todaysBirthdays.isNotEmpty()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = 6.dp),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Celebration,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = if (todaysBirthdays.size == 1) "Today's Birthday" else "${todaysBirthdays.size} Birthdays Today",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                    }
                }

                todaysBirthdays.forEach { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusHighlight()
                            .clickable { onStudentClick(item.student.id) },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.student.fullName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Class ${item.student.studentClass} • ${item.turningAge?.let { "Turning $it" } ?: "Birthday"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            val phone = item.student.phone.ifBlank { item.student.altPhone }
                            if (phone.isNotBlank()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilledTonalIconButton(
                                    onClick = { onWhatsAppWish(phone, item.student.fullName) },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .tvFocusHighlight(shape = CircleShape),
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Chat,
                                        contentDescription = "WhatsApp",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                FilledTonalIconButton(
                                    onClick = { onCallStudent(phone) },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .tvFocusHighlight(shape = CircleShape),
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Call,
                                        contentDescription = "Call",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            }
                        }
                    }
                }
            }
        }
    } else if (nextCelebration != null) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = 4.dp),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Cake,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "No birthdays today • Next is ${nextCelebration.student.fullName} (${nextCelebration.daysUntilNextBirthday} days away)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MonthCalendarTabView(
    uiState: BirthdayCalendarUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    onStudentClick: (String) -> Unit,
    onCallStudent: (String) -> Unit,
    onWhatsAppWish: (String, String) -> Unit
) {
    val uiConfig = LocalDeviceUiConfig.current

    val calendarGridCard: @Composable () -> Unit = {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPreviousMonth) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Month")
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val monthTitle = uiState.currentYearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US))
                        Text(
                            text = monthTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        TextButton(
                            onClick = onJumpToToday,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Today", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    IconButton(onClick = onNextMonth) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next Month")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { dayLabel ->
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            modifier = Modifier.width(38.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val currentYm = uiState.currentYearMonth
                val daysInMonth = currentYm.lengthOfMonth()
                val firstDayOfWeek = currentYm.atDay(1).dayOfWeek
                val emptyDaysAtStart = firstDayOfWeek.value % 7
                val totalCells = emptyDaysAtStart + daysInMonth
                val rows = (totalCells + 6) / 7
                val today = LocalDate.now()

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            for (c in 0 until 7) {
                                val cellIndex = r * 7 + c
                                val dayNum = cellIndex - emptyDaysAtStart + 1
                                if (dayNum in 1..daysInMonth) {
                                    val date = currentYm.atDay(dayNum)
                                    val isToday = date == today
                                    val isSelected = date == uiState.selectedDate
                                    val birthdaysOnDay = uiState.birthdaysByDayInCurrentMonth[dayNum] ?: emptyList()
                                    val hasBirthday = birthdaysOnDay.isNotEmpty()

                                    CalendarDayCell(
                                        dayNumber = dayNum,
                                        isToday = isToday,
                                        isSelected = isSelected,
                                        hasBirthday = hasBirthday,
                                        birthdayCount = birthdaysOnDay.size,
                                        onClick = { onDateSelected(date) }
                                    )
                                } else {
                                    Spacer(modifier = Modifier.size(38.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val selectedDate = uiState.selectedDate
    val isCurrentMonthSelected = selectedDate != null &&
            selectedDate.year == uiState.currentYearMonth.year &&
            selectedDate.monthValue == uiState.currentYearMonth.monthValue

    val selectedHeader: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectedDate != null && isCurrentMonthSelected) {
                val formattedSelected = selectedDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.US))
                Text(
                    text = "Birthdays on $formattedSelected (${uiState.birthdaysOnSelectedDate.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                val monthName = uiState.currentYearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)
                Text(
                    text = "Birthdays in $monthName (${uiState.birthdaysInCurrentMonth.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    val displayItems = if (isCurrentMonthSelected) {
        uiState.birthdaysOnSelectedDate
    } else {
        uiState.birthdaysInCurrentMonth
    }

    if (uiConfig.isExpanded) {
        AdaptiveTwoPaneLayout(
            modifier = Modifier.padding(top = 12.dp),
            primaryWeight = 0.45f,
            secondaryWeight = 0.55f,
            primaryPane = {
                Box(modifier = Modifier.fillMaxSize()) {
                    calendarGridCard()
                }
            },
            secondaryPane = {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { selectedHeader() }
                    if (displayItems.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.EventBusy,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = if (uiState.selectedDate != null) "No birthdays on this day" else "No birthdays this month",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (uiState.selectedDate != null) {
                                        TextButton(onClick = { onDateSelected(uiState.selectedDate) }) {
                                            Text("View all in this month")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(displayItems, key = { it.student.id }, contentType = { "birthday_card" }) { item ->
                            BirthdayStudentCard(
                                item = item,
                                onClick = { onStudentClick(item.student.id) },
                                onCall = { onCallStudent(item.student.phone.ifBlank { item.student.altPhone }) },
                                onWhatsApp = { onWhatsAppWish(item.student.phone.ifBlank { item.student.altPhone }, item.student.fullName) },
                                modifier = Modifier
                                    .animateItem()
                                    .tvFocusHighlight()
                            )
                        }
                    }
                }
            }
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = if (uiConfig.isMediumOrWider) 0.dp else 16.dp,
                vertical = 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { calendarGridCard() }
            item { selectedHeader() }
            if (displayItems.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EventBusy,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = if (uiState.selectedDate != null) "No birthdays on this day" else "No birthdays this month",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (uiState.selectedDate != null) {
                                TextButton(onClick = { onDateSelected(uiState.selectedDate) }) {
                                    Text("View all in this month")
                                }
                            }
                        }
                    }
                }
            } else {
                items(displayItems, key = { it.student.id }, contentType = { "birthday_card" }) { item ->
                    BirthdayStudentCard(
                        item = item,
                        onClick = { onStudentClick(item.student.id) },
                        onCall = { onCallStudent(item.student.phone.ifBlank { item.student.altPhone }) },
                        onWhatsApp = { onWhatsAppWish(item.student.phone.ifBlank { item.student.altPhone }, item.student.fullName) },
                        modifier = Modifier
                            .animateItem()
                            .tvFocusHighlight()
                    )
                }
            }
        }
    }
}

@Composable
fun CalendarDayCell(
    dayNumber: Int,
    isToday: Boolean,
    isSelected: Boolean,
    hasBirthday: Boolean,
    birthdayCount: Int,
    onClick: () -> Unit
) {
    val backgroundColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        hasBirthday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        else -> MaterialTheme.colorScheme.surface
    }

    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isToday -> MaterialTheme.colorScheme.primary
        hasBirthday -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = Modifier
            .size(38.dp)
            .tvFocusHighlight(shape = MaterialTheme.shapes.small)
            .clip(MaterialTheme.shapes.small)
            .background(backgroundColor)
            .then(
                if (isToday && !isSelected) {
                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small)
                } else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = dayNumber.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected || isToday || hasBirthday) FontWeight.Bold else FontWeight.Normal,
                color = textColor
            )

            if (hasBirthday) {
                Box(
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(if (birthdayCount > 1) 6.dp else 4.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
fun UpcomingTimelineTabView(
    items: List<StudentBirthdayItem>,
    onStudentClick: (String) -> Unit,
    onCallStudent: (String) -> Unit,
    onWhatsAppWish: (String, String) -> Unit
) {
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "No birthdays found.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.outline
            )
        }
        return
    }

    val (todayItems, tomorrowItems, thisWeekItems, thisMonthItems, laterItems) = remember(items) {
        val today = mutableListOf<StudentBirthdayItem>()
        val tomorrow = mutableListOf<StudentBirthdayItem>()
        val thisWeek = mutableListOf<StudentBirthdayItem>()
        val thisMonth = mutableListOf<StudentBirthdayItem>()
        val later = mutableListOf<StudentBirthdayItem>()
        for (item in items) {
            when {
                item.isToday -> today.add(item)
                item.daysUntilNextBirthday == 1L -> tomorrow.add(item)
                item.daysUntilNextBirthday in 2L..7L -> thisWeek.add(item)
                item.daysUntilNextBirthday in 8L..30L -> thisMonth.add(item)
                else -> later.add(item)
            }
        }
        listOf(today, tomorrow, thisWeek, thisMonth, later)
    }

    val uiConfig = LocalDeviceUiConfig.current
    val gridState = rememberLazyGridState()

    LazyVerticalGrid(
        columns = if (uiConfig.isMediumOrWider) {
            GridCells.Adaptive(uiConfig.gridMinCellWidth)
        } else {
            GridCells.Fixed(1)
        },
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = if (uiConfig.isMediumOrWider) 0.dp else 16.dp,
            vertical = 12.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (todayItems.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                TimelineSectionHeader(title = "Today", count = todayItems.size)
            }
            items(todayItems, key = { it.student.id }, contentType = { "birthday_card" }) { item ->
                BirthdayStudentCard(
                    item = item,
                    onClick = { onStudentClick(item.student.id) },
                    onCall = { onCallStudent(item.student.phone.ifBlank { item.student.altPhone }) },
                    onWhatsApp = { onWhatsAppWish(item.student.phone.ifBlank { item.student.altPhone }, item.student.fullName) },
                    modifier = Modifier
                        .animateItem()
                        .tvFocusHighlight()
                )
            }
        }

        if (tomorrowItems.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                TimelineSectionHeader(title = "Tomorrow", count = tomorrowItems.size)
            }
            items(tomorrowItems, key = { it.student.id }, contentType = { "birthday_card" }) { item ->
                BirthdayStudentCard(
                    item = item,
                    onClick = { onStudentClick(item.student.id) },
                    onCall = { onCallStudent(item.student.phone.ifBlank { item.student.altPhone }) },
                    onWhatsApp = { onWhatsAppWish(item.student.phone.ifBlank { item.student.altPhone }, item.student.fullName) },
                    modifier = Modifier
                        .animateItem()
                        .tvFocusHighlight()
                )
            }
        }

        if (thisWeekItems.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                TimelineSectionHeader(title = "This Week (Next 7 Days)", count = thisWeekItems.size)
            }
            items(thisWeekItems, key = { it.student.id }, contentType = { "birthday_card" }) { item ->
                BirthdayStudentCard(
                    item = item,
                    onClick = { onStudentClick(item.student.id) },
                    onCall = { onCallStudent(item.student.phone.ifBlank { item.student.altPhone }) },
                    onWhatsApp = { onWhatsAppWish(item.student.phone.ifBlank { item.student.altPhone }, item.student.fullName) },
                    modifier = Modifier
                        .animateItem()
                        .tvFocusHighlight()
                )
            }
        }

        if (thisMonthItems.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                TimelineSectionHeader(title = "Upcoming This Month", count = thisMonthItems.size)
            }
            items(thisMonthItems, key = { it.student.id }, contentType = { "birthday_card" }) { item ->
                BirthdayStudentCard(
                    item = item,
                    onClick = { onStudentClick(item.student.id) },
                    onCall = { onCallStudent(item.student.phone.ifBlank { item.student.altPhone }) },
                    onWhatsApp = { onWhatsAppWish(item.student.phone.ifBlank { item.student.altPhone }, item.student.fullName) },
                    modifier = Modifier
                        .animateItem()
                        .tvFocusHighlight()
                )
            }
        }

        if (laterItems.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                TimelineSectionHeader(title = "Later This Year", count = laterItems.size)
            }
            items(laterItems, key = { it.student.id }, contentType = { "birthday_card" }) { item ->
                BirthdayStudentCard(
                    item = item,
                    onClick = { onStudentClick(item.student.id) },
                    onCall = { onCallStudent(item.student.phone.ifBlank { item.student.altPhone }) },
                    onWhatsApp = { onWhatsAppWish(item.student.phone.ifBlank { item.student.altPhone }, item.student.fullName) },
                    modifier = Modifier
                        .animateItem()
                        .tvFocusHighlight()
                )
            }
        }
    }
}

@Composable
fun TimelineSectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "$count students",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun BirthdayStudentCard(
    item: StudentBirthdayItem,
    onClick: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (item.isToday) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (item.isToday) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Student Initials Avatar - exactly matching StudentDirectoryScreen style
            val initials = item.student.fullName.trim().split("\\s+".toRegex()).let { parts ->
                if (parts.size > 1) "${parts.first().take(1)}${parts.last().take(1)}".uppercase()
                else parts.first().take(2).uppercase()
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Student Info
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.student.fullName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    // Countdown badge
                    val countdownBadge = when {
                        item.isToday -> "Today"
                        item.daysUntilNextBirthday == 1L -> "Tomorrow"
                        item.daysUntilNextBirthday < 7L -> "In ${item.daysUntilNextBirthday}d"
                        else -> null
                    }
                    if (countdownBadge != null) {
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = if (item.isToday) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = countdownBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (item.isToday) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }



                // Birthday Date & Turning Age Badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Cake,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    val dateFormatted = item.nextBirthdayDate.format(DateTimeFormatter.ofPattern("d MMM", Locale.US))
                    Text(
                        text = dateFormatted,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (item.turningAge != null) {
                        Text(
                            text = "• Turning ${item.turningAge}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "• Class ${item.student.studentClass}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Quick Actions: Themed WhatsApp & Call buttons
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalIconButton(
                    onClick = onWhatsApp,
                    modifier = Modifier
                        .size(36.dp)
                        .tvFocusHighlight(shape = CircleShape),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = "Send WhatsApp Wish",
                        modifier = Modifier.size(18.dp)
                    )
                }

                FilledTonalIconButton(
                    onClick = onCall,
                    modifier = Modifier
                        .size(36.dp)
                        .tvFocusHighlight(shape = CircleShape),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "Call Student",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun dialStudent(context: Context, phone: String) {
    safeDialPhone(context, phone)
}

private fun sendWhatsAppWish(context: Context, phone: String, studentName: String) {
    val message = "Dear $studentName, Happy Birthday! Wishing you a wonderful year ahead filled with happiness, health, and academic excellence! Warm wishes from Techno Vision."
    safeOpenWhatsApp(context = context, rawPhone = phone, message = message)
}

private fun buildPreviewBirthdayUiState(
    showMonthView: Boolean,
    selectedTab: Int = 0
): BirthdayCalendarUiState {
    val today = LocalDate.now()
    val ym = YearMonth.from(today)
    val dobFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US)
    val monthDayA = ym.atDay(if (today.dayOfMonth != 15) 15 else 20)
    val monthDayB = ym.atDay(if (today.dayOfMonth != 25) 25 else 10)

    val previewDates = listOf(
        today.minusYears(16),
        today.plusDays(1).minusYears(18),
        today.plusDays(4).minusYears(17),
        today.plusDays(12).minusYears(15),
        monthDayA.minusYears(16),
        monthDayB.minusYears(15),
        today.plusMonths(2).minusYears(14),
        today.plusMonths(4).minusYears(17)
    )

    val students = com.soumit.technovision.ui.common.PreviewData.students.mapIndexed { index, student ->
        val overrideDob = previewDates.getOrNull(index)?.format(dobFormatter)
        if (overrideDob != null) student.copy(dob = overrideDob) else student
    }

    val items = students.mapNotNull { BirthdayUtils.calculateBirthdayItem(it, today) }
    val classes = listOf("All") + students.map { it.studentClass.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .sorted()
    val todays = items.filter { it.isToday }
    val nextUpcoming = items.filter { !it.isToday }.minByOrNull { it.daysUntilNextBirthday }
    val inCurrentMonth = items.filter { it.birthMonth == ym.monthValue }.sortedBy { it.birthDay }
    val byDay = inCurrentMonth.groupBy { it.birthDay }
    val onSelected = byDay[today.dayOfMonth] ?: emptyList()
    val timelineItems = items.sortedBy { it.daysUntilNextBirthday }

    return BirthdayCalendarUiState(
        allItems = items,
        currentYearMonth = ym,
        selectedDate = today,
        availableClasses = classes,
        selectedTab = selectedTab,
        showMonthView = showMonthView,
        isLoading = false,
        todaysBirthdays = todays,
        nextUpcomingCelebration = nextUpcoming,
        filteredItems = items,
        birthdaysInCurrentMonth = inCurrentMonth,
        birthdaysByDayInCurrentMonth = byDay,
        birthdaysOnSelectedDate = onSelected,
        timelineUpcomingItems = timelineItems
    )
}

@Preview(name = "Birthday Calendar Preview", showBackground = true)
@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
fun BirthdayCalendarPreview() {
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold {
            BirthdayCalendarContent(
                uiState = buildPreviewBirthdayUiState(showMonthView = false),
                onBack = {},
                onStudentClick = {},
                onPreviousMonth = {},
                onNextMonth = {},
                onJumpToToday = {},
                onDateSelected = {},
                onSearchQueryChange = {},
                onClassFilterSelected = {},
                onTabSelected = {},
                onCallStudent = {},
                onWhatsAppWish = { _, _ -> }
            )
        }
    }
}

@Preview(name = "Birthday Calendar Month View Preview", showBackground = true)
@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
fun BirthdayCalendarMonthViewPreview() {
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold {
            BirthdayCalendarContent(
                uiState = buildPreviewBirthdayUiState(showMonthView = true, selectedTab = 0),
                onBack = {},
                onStudentClick = {},
                onPreviousMonth = {},
                onNextMonth = {},
                onJumpToToday = {},
                onDateSelected = {},
                onSearchQueryChange = {},
                onClassFilterSelected = {},
                onTabSelected = {},
                onCallStudent = {},
                onWhatsAppWish = { _, _ -> }
            )
        }
    }
}
