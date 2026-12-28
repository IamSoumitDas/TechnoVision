package com.soumit.technovision.ui.screens.dashboard

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.soumit.technovision.R
import com.soumit.technovision.data.model.PortalAction
import com.soumit.technovision.data.model.PortalRoleSections
import com.soumit.technovision.data.model.PortalSectionModel
import com.soumit.technovision.ui.common.LocalDeviceUiConfig
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.PreviewData
import com.soumit.technovision.ui.common.PreviewNavTab
import com.soumit.technovision.ui.common.TechnoVisionLogo
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.theme.TechnoVisionTheme

@Composable
fun PortalDashboardScreen(
    portalTitle: String,
    roleSubtitle: String = "",
    sections: List<PortalSectionModel>,
    viewModel: PortalDashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.loadUserName()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    PortalDashboardContent(
        portalTitle = portalTitle,
        roleSubtitle = roleSubtitle,
        sections = sections,
        userName = uiState.userName,
        userEmail = uiState.userEmail,
        showEmailSubtitle = uiState.showEmailSubtitle
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalDashboardContent(
    portalTitle: String,
    roleSubtitle: String = "",
    sections: List<PortalSectionModel>,
    userName: String,
    userEmail: String = "",
    showEmailSubtitle: Boolean = true
) {
    val defaultSubtitle = stringResource(R.string.common_portal_subtitle)
    val subtitleText = if (showEmailSubtitle && userEmail.isNotBlank()) {
        userEmail
    } else {
        roleSubtitle.ifBlank { defaultSubtitle }
    }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    val uiConfig = LocalDeviceUiConfig.current
    val firstActionFocusRequester = remember { FocusRequester() }
    LaunchedEffect(uiConfig.isTv, sections.size) {
        if (uiConfig.isTv && sections.any { it.actions.isNotEmpty() }) {
            runCatching { firstActionFocusRequester.requestFocus() }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (uiConfig.isTv) 32.dp else 0.dp)
                    ) {
                        TechnoVisionLogo(
                            modifier = Modifier.size(40.dp),
                            badgeShape = CircleShape,
                            contentDescription = stringResource(R.string.app_name)
                        )

                        Column(verticalArrangement = Arrangement.Center) {
                            Text(
                                text = userName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (uiConfig.isMediumOrWider) 20.dp else 16.dp)
        ) {
            sections.forEachIndexed { sectionIndex, section ->
                PortalDashboardSection(
                    section = section,
                    columns = uiConfig.dashboardColumns,
                    firstCardFocusRequester = if (sectionIndex == 0) firstActionFocusRequester else null
                )
            }
        }
    }
}

@Composable
fun PortalDashboardSection(
    section: PortalSectionModel,
    columns: Int = LocalDeviceUiConfig.current.dashboardColumns,
    firstCardFocusRequester: FocusRequester? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = section.title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 6.dp, start = 4.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        val safeColumns = columns.coerceAtLeast(1)
        section.actions.chunked(safeColumns).forEachIndexed { rowIndex, rowActions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowActions.forEachIndexed { colIndex, action ->
                    val cardModifier = if (firstCardFocusRequester != null && rowIndex == 0 && colIndex == 0) {
                        Modifier.focusRequester(firstCardFocusRequester)
                    } else {
                        Modifier
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        PortalActionCard(
                            action = action,
                            modifier = cardModifier
                        )
                    }
                }
                repeat(safeColumns - rowActions.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun PortalActionCard(
    action: PortalAction,
    modifier: Modifier = Modifier
) {
    val uiConfig = LocalDeviceUiConfig.current
    val cardHeight = if (uiConfig.isExpanded) 124.dp else 104.dp

    Card(
        onClick = action.onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(cardHeight),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = action.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2
            )

            if (uiConfig.isExpanded && action.subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = action.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PortalDashboardPreviewContainer(role: String) {
    val normalizedRole = role.lowercase()
    val sections = PortalRoleSections.getSectionsForRole(role)
    val portalTitle = when (normalizedRole) {
        "faculty" -> "Faculty Portal"
        "receptionist" -> "Receptionist Portal"
        else -> "Owner Portal"
    }
    val staff = when (normalizedRole) {
        "faculty" -> PreviewData.facultyStaff1
        "receptionist" -> PreviewData.receptionistStaff
        else -> PreviewData.ownerStaff
    }

    PreviewAdaptiveNavScaffold(
        selectedTab = PreviewNavTab.HOME,
        role = normalizedRole
    ) {
        PortalDashboardContent(
            portalTitle = portalTitle,
            roleSubtitle = "Techno Vision Portal",
            sections = sections,
            userName = staff.fullName,
            userEmail = staff.email,
            showEmailSubtitle = true
        )
    }
}

@Preview(name = "Phone - Light", showBackground = true)
@Preview(name = "Phone - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun PortalDashboardPreview() {
    TechnoVisionTheme {
        PortalDashboardPreviewContainer(role = "Owner")
    }
}

@Preview(name = "Interactive Role Switcher Preview", showBackground = true)
@Composable
fun PortalDashboardInteractivePreview() {
    TechnoVisionTheme {
        var selectedRole by remember { mutableStateOf("Owner") }

        Box(modifier = Modifier.fillMaxSize()) {
            PortalDashboardPreviewContainer(role = selectedRole)

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("Owner", "Faculty", "Receptionist").forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(role) }
                        )
                    }
                }
            }
        }
    }
}
