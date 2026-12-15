package pl.cashshare.ui

import pl.cashshare.ui.theme.Motion
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import pl.cashshare.R
import pl.cashshare.repository
import pl.cashshare.ui.screens.ArchiveScreen
import pl.cashshare.ui.screens.DebtScreen
import pl.cashshare.ui.screens.EditDebtScreen
import pl.cashshare.ui.screens.GroupScreen
import pl.cashshare.ui.screens.HomeScreen
import pl.cashshare.ui.screens.OnboardingScreen
import pl.cashshare.ui.screens.PersonScreen
import pl.cashshare.ui.screens.SettingsScreen
import pl.cashshare.ui.screens.StatsScreen
import pl.cashshare.ui.screens.SummaryScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val SUMMARY = "summary"
    const val SETTINGS = "settings"
    const val ARCHIVE = "archive"
    const val STATS = "stats"
    const val PERSON = "person/{id}"
    const val DEBT = "debt/{id}"
    const val GROUP = "group/{gid}"
    const val EDIT = "edit?debtId={debtId}&personId={personId}&direction={direction}&groupId={groupId}"

    fun person(id: Long) = "person/$id"
    fun debt(id: Long) = "debt/$id"
    fun group(gid: String) = "group/$gid"
    fun edit(debtId: Long = 0, personId: Long = 0, direction: Int = -1, groupId: String? = null) =
        "edit?debtId=$debtId&personId=$personId&direction=$direction" + (groupId?.let { "&groupId=$it" } ?: "")
}

private data class TopLevel(val route: String, val label: Int, val icon: ImageVector, val selectedIcon: ImageVector)

private val topLevel = listOf(
    TopLevel(Routes.HOME, R.string.nav_debts, Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    TopLevel(Routes.SUMMARY, R.string.nav_summary, Icons.Outlined.Insights, Icons.Filled.Insights),
    TopLevel(Routes.SETTINGS, R.string.nav_settings, Icons.Outlined.Settings, Icons.Filled.Settings),
)

@Composable
fun AppRoot(
    openDebtId: Long,
    onDebtOpened: () -> Unit,
    openAddDirection: Int = -2,
    onAddOpened: () -> Unit = {},
) {
    val context = LocalContext.current
    val repo = context.repository
    val settings by repo.settings.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val start = androidx.compose.runtime.remember { if (settings.onboarded) Routes.HOME else Routes.ONBOARDING }

    LaunchedEffect(Unit) {
        val updates = pl.cashshare.util.Updates
        updates.load(context)
        val info = updates.check(context) ?: return@LaunchedEffect
        // Show the full-screen "new version" page (at most once a day per version).
        if (settings.onboarded && updates.shouldAutoOpen(context, info.version)) updates.openScreen()
    }

    LaunchedEffect(openDebtId, settings.onboarded) {
        if (openDebtId > 0 && settings.onboarded) {
            nav.navigate(Routes.debt(openDebtId))
            onDebtOpened()
        }
    }

    LaunchedEffect(openAddDirection, settings.onboarded) {
        if (openAddDirection >= 0 && settings.onboarded) {
            nav.navigate(Routes.edit(direction = openAddDirection))
            onAddOpened()
        }
    }

    androidx.compose.material3.Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (route in topLevel.map { it.route }) {
                NavigationBar {
                    topLevel.forEach { item ->
                        val selected = route == item.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { nav.navigateTopLevel(item.route) },
                            icon = { Icon(if (selected) item.selectedIcon else item.icon, null) },
                            label = { Text(stringResource(item.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(bottom = padding.calculateBottomPadding()).consumeWindowInsets(padding)) {
            NavHost(
                navController = nav,
                startDestination = start,
                enterTransition = { Motion.enter },
                exitTransition = { Motion.exit },
                popEnterTransition = { Motion.popEnter },
                popExitTransition = { Motion.popExit },
            ) {
                composable(Routes.ONBOARDING) {
                    OnboardingScreen(onDone = {
                        nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    })
                }
                composable(Routes.HOME, enterTransition = { Motion.tabEnter }, exitTransition = { Motion.tabExit }) {
                    HomeScreen(
                        onOpenPerson = { nav.navigate(Routes.person(it)) },
                        onOpenGroup = { nav.navigate(Routes.group(it)) },
                        onAddDebt = { dir -> nav.navigate(Routes.edit(direction = dir)) },
                        onEditDebt = { nav.navigate(Routes.edit(debtId = it)) },
                        onEditGroup = { nav.navigate(Routes.edit(groupId = it)) },
                        onOpenArchive = { nav.navigate(Routes.ARCHIVE) },
                    )
                }
                composable(Routes.SUMMARY, enterTransition = { Motion.tabEnter }, exitTransition = { Motion.tabExit }) {
                    SummaryScreen(
                        onOpenDebt = { nav.navigate(Routes.debt(it)) },
                        onOpenStats = { nav.navigate(Routes.STATS) },
                    )
                }
                composable(Routes.SETTINGS, enterTransition = { Motion.tabEnter }, exitTransition = { Motion.tabExit }) {
                    SettingsScreen()
                }
                composable(Routes.STATS) {
                    StatsScreen(onBack = { nav.popBackStack() })
                }
                composable(Routes.ARCHIVE) {
                    ArchiveScreen(onBack = { nav.popBackStack() }, onOpenDebt = { nav.navigate(Routes.debt(it)) })
                }
                composable(Routes.GROUP, arguments = listOf(navArgument("gid") { type = NavType.StringType })) { entry ->
                    GroupScreen(
                        groupId = entry.arguments?.getString("gid").orEmpty(),
                        onEdit = { nav.navigate(Routes.edit(groupId = it)) },
                        onBack = { nav.popBackStack() },
                        onOpenDebt = { nav.navigate(Routes.debt(it)) },
                        onOpenPerson = { nav.navigate(Routes.person(it)) },
                    )
                }
                composable(Routes.PERSON, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                    val id = entry.arguments?.getLong("id") ?: 0L
                    PersonScreen(
                        personId = id,
                        onBack = { nav.popBackStack() },
                        onOpenDebt = { nav.navigate(Routes.debt(it)) },
                        onAddDebt = { dir -> nav.navigate(Routes.edit(personId = id, direction = dir)) },
                    )
                }
                composable(Routes.DEBT, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                    val id = entry.arguments?.getLong("id") ?: 0L
                    DebtScreen(
                        debtId = id,
                        onBack = { nav.popBackStack() },
                        onEdit = { nav.navigate(Routes.edit(debtId = id)) },
                        onOpenPerson = { nav.navigate(Routes.person(it)) },
                    )
                }
                composable(
                    Routes.EDIT,
                    arguments = listOf(
                        navArgument("debtId") { type = NavType.LongType; defaultValue = 0L },
                        navArgument("personId") { type = NavType.LongType; defaultValue = 0L },
                        navArgument("direction") { type = NavType.IntType; defaultValue = -1 },
                        navArgument("groupId") { type = NavType.StringType; nullable = true; defaultValue = null },
                    ),
                ) { entry ->
                    val args = entry.arguments
                    EditDebtScreen(
                        debtId = args?.getLong("debtId") ?: 0L,
                        initialPersonId = args?.getLong("personId") ?: 0L,
                        initialDirection = args?.getInt("direction") ?: -1,
                        onBack = { nav.popBackStack() },
                        groupId = args?.getString("groupId"),
                    )
                }
            }
        }
    }
}

private fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
