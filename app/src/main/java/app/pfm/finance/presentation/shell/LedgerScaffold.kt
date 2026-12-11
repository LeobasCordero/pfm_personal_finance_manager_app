package app.pfm.finance.presentation.shell

import android.app.Activity
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import app.pfm.finance.R
import app.pfm.finance.presentation.theme.LedgerSpacing
import kotlinx.coroutines.launch

private const val EXIT_BACK_WINDOW_MS = 2_000L

@Suppress("LongParameterList")
@Composable
fun LedgerScaffold(
    title: String,
    sections: List<LedgerSection>,
    onSection: (LedgerSection) -> Unit,
    modifier: Modifier = Modifier,
    currentRoute: Any? = null,
    canNavigateBack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    DrawerAndExitBackHandler(
        isDrawerOpen = drawerState.isOpen,
        canNavigateBack = canNavigateBack,
        onCloseDrawer = { scope.launch { drawerState.close() } },
    )
    ModalNavigationDrawer(
        modifier = modifier,
        drawerState = drawerState,
        drawerContent = {
            IndexDrawer(
                sections = sections,
                currentRoute = currentRoute,
                onSection = { section ->
                    scope.launch { drawerState.close() }
                    onSection(section)
                },
            )
        },
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                LedgerTopBar(
                    title = title,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LedgerTopBar(
    title: String,
    onOpenDrawer: () -> Unit,
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        title = {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
        },
        navigationIcon = {
            IconButton(
                onClick = onOpenDrawer,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier.padding(start = LedgerSpacing.s8),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_menu_24),
                    contentDescription = stringResource(R.string.open_index),
                )
            }
        },
    )
}

@Composable
private fun DrawerAndExitBackHandler(
    isDrawerOpen: Boolean,
    canNavigateBack: Boolean,
    onCloseDrawer: () -> Unit,
) {
    val context = LocalContext.current
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    var activeToast by remember { mutableStateOf<Toast?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activeToast?.cancel()
        }
    }

    BackHandler(enabled = isDrawerOpen) {
        onCloseDrawer()
    }

    BackHandler(enabled = !isDrawerOpen && !canNavigateBack) {
        val now = SystemClock.elapsedRealtime()
        if (lastBackPressMs > 0L && now - lastBackPressMs <= EXIT_BACK_WINDOW_MS) {
            activeToast?.cancel()
            activeToast = null
            (context as? Activity)?.finish()
        } else {
            lastBackPressMs = now
            activeToast?.cancel()
            val toast = Toast.makeText(
                context,
                context.getString(R.string.back_press_again_to_exit),
                Toast.LENGTH_SHORT,
            )
            activeToast = toast
            toast.show()
        }
    }
}

@Composable
private fun IndexDrawer(
    sections: List<LedgerSection>,
    currentRoute: Any?,
    onSection: (LedgerSection) -> Unit,
) {
    ModalDrawerSheet(
        drawerShape = RectangleShape,
        drawerContainerColor = MaterialTheme.colorScheme.background,
    ) {
        Text(
            text = stringResource(R.string.index_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(
                horizontal = LedgerSpacing.s16,
                vertical = LedgerSpacing.s24,
            ),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        sections.forEach { section ->
            val selected = currentRoute != null && currentRoute == section.route
            NavigationDrawerItem(
                label = {
                    Text(
                        text = stringResource(section.labelRes),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                },
                selected = selected,
                onClick = { onSection(section) },
                shape = RectangleShape,
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    unselectedContainerColor = MaterialTheme.colorScheme.background,
                    unselectedTextColor = MaterialTheme.colorScheme.onBackground,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = LedgerSpacing.s48),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
fun PendingSection(
    title: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = LedgerSpacing.s16),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = LedgerSpacing.s24),
        )
        Text(
            text = stringResource(R.string.section_pending),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

data class LedgerSection(
    val route: Any,
    @StringRes val labelRes: Int,
)
