package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ai.GeminiExplanationService
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.AppThemeMode
import com.example.data.FirestoreProgressRepository
import com.example.data.MaterialsCorpus
import com.example.data.ProgressRepository
import com.example.data.QuestionBankRepository
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.QuizScreen
import com.example.ui.screens.ResultScreen
import com.example.ui.screens.ReviewScreen
import com.example.ui.theme.IosEasing
import com.example.ui.theme.LocalTgpColors
import com.example.ui.theme.TgpBackground
import com.example.ui.theme.TgpTheme
import com.example.ui.theme.iosPressable
import com.example.ui.theme.iosPushTransition
import com.example.ui.theme.iosTabTransition
import com.example.viewmodel.AppScreen
import com.example.viewmodel.TgpViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class NavTab(
    val screen: AppScreen,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_TABS = listOf(
    NavTab(
        screen = AppScreen.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.School,
        unselectedIcon = Icons.Outlined.School,
        testTag = "nav_tab_home"
    ),
    NavTab(
        screen = AppScreen.REVIEW,
        labelRes = R.string.nav_review,
        selectedIcon = Icons.Filled.Replay,
        unselectedIcon = Icons.Outlined.Replay,
        testTag = "nav_tab_review"
    ),
    NavTab(
        screen = AppScreen.PROGRESS,
        labelRes = R.string.nav_progress,
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_tab_progress"
    )
)

private fun AppScreen.tabOrder(): Int = when (this) {
    AppScreen.HOME -> 0
    AppScreen.REVIEW -> 1
    AppScreen.PROGRESS -> 2
    AppScreen.QUIZ -> 3
    AppScreen.RESULT -> 4
}

private fun AppScreen.isModalFocus(): Boolean = this == AppScreen.QUIZ || this == AppScreen.RESULT

@Composable
fun TgpApp(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    AnimatedContent(
        targetState = currentUser?.uid,
        transitionSpec = {
            (fadeIn(tween(340, easing = IosEasing)) + scaleIn(
                initialScale = 0.97f,
                animationSpec = tween(340, easing = IosEasing)
            )) togetherWith (fadeOut(tween(220)) + scaleOut(
                targetScale = 1.02f,
                animationSpec = tween(220)
            ))
        },
        label = "root_auth_transition"
    ) { uid ->
        val user = currentUser
        if (uid == null || user == null) {
            TgpTheme(themeMode = AppThemeMode.SYSTEM) {
                TgpBackground {
                    AuthScreen(onAuthSuccess = {})
                }
            }
        } else {
            key(uid) {
                AuthenticatedTgpApp(user = user)
            }
        }
    }
}

@Composable
private fun AuthenticatedTgpApp(user: FirebaseUser) {
    val uid = user.uid
    val displayName = user.displayName
    val viewModel: TgpViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TgpViewModel(
                    bankRepo = QuestionBankRepository(app),
                    progressRepo = ProgressRepository(app),
                    firestoreRepo = FirestoreProgressRepository(db),
                    geminiService = GeminiExplanationService(MaterialsCorpus(app)),
                    currentUserId = uid,
                    currentUserDisplayName = displayName
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val exportedNotice = stringResource(R.string.notice_progress_exported)
    val exportErrorNotice = stringResource(R.string.notice_progress_export_error)
    val importErrorNotice = stringResource(R.string.notice_progress_import_error)
    val importedNotice = stringResource(R.string.notice_progress_imported)

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(viewModel.exportProgressJson().toByteArray(Charsets.UTF_8))
            } ?: error("Output stream unavailable")
        }.isSuccess
        viewModel.showNotice(if (ok) exportedNotice else exportErrorNotice)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            }
        }.getOrNull()
        if (raw == null) {
            viewModel.showNotice(importErrorNotice)
        } else {
            viewModel.stageImportJson(raw, importErrorNotice)
        }
    }

    LaunchedEffect(uiState.noticeMessage) {
        val message = uiState.noticeMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearNotice()
    }

    TgpTheme(themeMode = uiState.themeMode) {
        TgpBackground {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isExpanded = maxWidth >= 840.dp
                val associatedTab = when (uiState.screen) {
                    AppScreen.QUIZ, AppScreen.RESULT -> AppScreen.HOME
                    else -> uiState.screen
                }
                val showFloatingNav = !isExpanded && !uiState.screen.isModalFocus()
                val showTopBar = uiState.screen != AppScreen.QUIZ
                val ext = LocalTgpColors.current

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .navigationBarsPadding()
                                .padding(bottom = if (showFloatingNav) 84.dp else 16.dp)
                        ) { data ->
                            Snackbar(
                                snackbarData = data,
                                shape = RoundedCornerShape(16.dp),
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            AnimatedVisibility(
                                visible = showTopBar,
                                enter = slideInVertically(
                                    animationSpec = tween(260, easing = IosEasing),
                                    initialOffsetY = { -it }
                                ) + fadeIn(tween(200)),
                                exit = slideOutVertically(
                                    animationSpec = tween(220, easing = IosEasing),
                                    targetOffsetY = { -it }
                                ) + fadeOut(tween(150))
                            ) {
                                TgpFloatingHeader(
                                    currentTheme = uiState.themeMode,
                                    userName = user.displayName ?: user.email,
                                    onSelectTheme = { viewModel.setTheme(it) },
                                    onSignOut = {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope
                                        )
                                    }
                                )
                            }

                            uiState.syncError?.let { errorText ->
                                Surface(
                                    color = ext.badBg,
                                    border = BorderStroke(0.8.dp, ext.bad.copy(alpha = 0.25f)),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = stringResource(R.string.sync_error_prefix) + errorText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.bad,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = { viewModel.dismissSyncError() }) {
                                            Text(text = "OK", color = ext.bad)
                                        }
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxSize()) {
                                if (isExpanded && !uiState.screen.isModalFocus()) {
                                    NavigationRail(
                                        containerColor = ext.navChrome
                                    ) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        NAV_TABS.forEach { tab ->
                                            val selected = associatedTab == tab.screen
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { viewModel.navigateTo(tab.screen) },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = stringResource(tab.labelRes)
                                                    )
                                                },
                                                label = { Text(text = stringResource(tab.labelRes)) },
                                                modifier = Modifier.testTag(tab.testTag)
                                            )
                                        }
                                    }
                                }

                                if (uiState.isLoading) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = ext.accent,
                                            strokeWidth = 2.5.dp
                                        )
                                    }
                                } else {
                                    AnimatedContent(
                                        targetState = uiState.screen,
                                        transitionSpec = {
                                            val from = initialState
                                            val to = targetState
                                            when {
                                                !from.isModalFocus() && to.isModalFocus() -> iosPushTransition(isPush = true)
                                                from.isModalFocus() && !to.isModalFocus() -> iosPushTransition(isPush = false)
                                                from == AppScreen.QUIZ && to == AppScreen.RESULT -> iosPushTransition(isPush = true)
                                                from == AppScreen.RESULT && to == AppScreen.QUIZ -> iosPushTransition(isPush = false)
                                                else -> iosTabTransition(isForward = to.tabOrder() >= from.tabOrder())
                                            }
                                        },
                                        label = "ios_screen_transition",
                                        modifier = Modifier.fillMaxSize()
                                    ) { currentScreen ->
                                        when (currentScreen) {
                                            AppScreen.HOME -> HomeScreen(
                                                uiState = uiState,
                                                viewModel = viewModel,
                                                isExpanded = isExpanded
                                            )

                                            AppScreen.QUIZ -> QuizScreen(
                                                uiState = uiState,
                                                viewModel = viewModel
                                            )

                                            AppScreen.RESULT -> ResultScreen(
                                                uiState = uiState,
                                                viewModel = viewModel
                                            )

                                            AppScreen.REVIEW -> ReviewScreen(
                                                uiState = uiState,
                                                viewModel = viewModel,
                                                isExpanded = isExpanded
                                            )

                                            AppScreen.PROGRESS -> ProgressScreen(
                                                uiState = uiState,
                                                viewModel = viewModel,
                                                isExpanded = isExpanded,
                                                onExportClick = { exportLauncher.launch("TGP-progress.json") },
                                                onImportClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Floating iOS Glass Capsule Navigation Bar
                        AnimatedVisibility(
                            visible = showFloatingNav,
                            enter = slideInVertically(
                                animationSpec = tween(300, easing = IosEasing),
                                initialOffsetY = { it }
                            ) + fadeIn(tween(220)),
                            exit = slideOutVertically(
                                animationSpec = tween(240, easing = IosEasing),
                                targetOffsetY = { it }
                            ) + fadeOut(tween(160)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            IosFloatingTabBar(
                                selectedTab = associatedTab,
                                onSelectTab = { viewModel.navigateTo(it) }
                            )
                        }
                    }
                }

                uiState.confirmDialog?.let { dialog ->
                    ConfirmActionDialog(
                        dialog = dialog,
                        onConfirm = { viewModel.confirmPendingDialog(importedNotice) },
                        onDismiss = { viewModel.dismissConfirmDialog() }
                    )
                }
            }
        }
    }
}

@Composable
private fun IosFloatingTabBar(
    selectedTab: AppScreen,
    onSelectTab: (AppScreen) -> Unit
) {
    val ext = LocalTgpColors.current
    val selectedIndex = NAV_TABS.indexOfFirst { it.screen == selectedTab }.coerceAtLeast(0)

    Surface(
        shape = RoundedCornerShape(30.dp),
        color = ext.navChrome,
        border = BorderStroke(0.8.dp, ext.border),
        shadowElevation = if (ext.isDark) 8.dp else 12.dp,
        modifier = Modifier
            .widthIn(max = 380.dp)
            .fillMaxWidth()
            .height(62.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
        ) {
            val tabWidth = maxWidth / NAV_TABS.size
            val pillOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 440f
                ),
                label = "floating_tab_pill"
            )

            // Sliding active pill
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(25.dp))
                    .background(if (ext.isDark) ext.soft else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
            )

            Row(modifier = Modifier.fillMaxSize()) {
                NAV_TABS.forEach { tab ->
                    val selected = tab.screen == selectedTab
                    val tint by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(180),
                        label = "tab_icon_tint"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(25.dp))
                            .iosPressable(
                                pressedScale = 0.94f,
                                enableHaptic = true,
                                onClick = { onSelectTab(tab.screen) }
                            )
                            .testTag(tab.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = stringResource(tab.labelRes),
                            tint = tint,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TgpFloatingHeader(
    currentTheme: AppThemeMode,
    userName: String?,
    onSelectTheme: (AppThemeMode) -> Unit,
    onSignOut: () -> Unit
) {
    val ext = LocalTgpColors.current
    var themeMenuOpen by remember { mutableStateOf(false) }
    var accountMenuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ext.navChrome)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.brand_badge),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.brand_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box {
                    HeaderCircleAction(
                        icon = Icons.Outlined.Contrast,
                        contentDescription = stringResource(R.string.theme_label),
                        testTag = "theme_selector_button",
                        onClick = { themeMenuOpen = true }
                    )
                    DropdownMenu(
                        expanded = themeMenuOpen,
                        onDismissRequest = { themeMenuOpen = false },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = ext.panel
                    ) {
                        val options = listOf(
                            AppThemeMode.SYSTEM to R.string.theme_system,
                            AppThemeMode.LIGHT to R.string.theme_light,
                            AppThemeMode.DARK to R.string.theme_dark,
                            AppThemeMode.GLASS to R.string.theme_glass
                        )
                        options.forEach { (mode, labelRes) ->
                            val selected = mode == currentTheme
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(labelRes),
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) ext.accent else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                trailingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = ext.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    onSelectTheme(mode)
                                    themeMenuOpen = false
                                }
                            )
                        }
                    }
                }

                Box {
                    HeaderCircleAction(
                        icon = Icons.Filled.Person,
                        contentDescription = stringResource(R.string.auth_account_label),
                        testTag = "account_menu_button",
                        onClick = { accountMenuOpen = true }
                    )
                    DropdownMenu(
                        expanded = accountMenuOpen,
                        onDismissRequest = { accountMenuOpen = false },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = ext.panel
                    ) {
                        if (!userName.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = userName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                enabled = false,
                                onClick = {}
                            )
                            HorizontalDivider(color = ext.hairline)
                        }
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = null,
                                    tint = ext.bad,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = stringResource(R.string.auth_sign_out),
                                    color = ext.bad
                                )
                            },
                            onClick = {
                                accountMenuOpen = false
                                onSignOut()
                            },
                            modifier = Modifier.testTag("sign_out_menu_item")
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.6.dp, color = ext.hairline)
    }
}

@Composable
private fun HeaderCircleAction(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    val ext = LocalTgpColors.current
    Surface(
        shape = CircleShape,
        color = ext.soft,
        border = BorderStroke(0.8.dp, ext.border),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(38.dp)
            .clip(CircleShape)
            .iosPressable(
                pressedScale = 0.90f,
                enableHaptic = true,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
