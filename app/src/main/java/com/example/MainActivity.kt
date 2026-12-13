package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.repository.PersonaRepository
import com.example.ui.affinity.AffinityScreen
import com.example.ui.chat.ChatScreen
import com.example.ui.chat.ChatViewModel
import com.example.ui.editor.CharacterEditorScreen
import com.example.ui.editor.CharacterEditorViewModel
import com.example.ui.gacha.GachaScreen
import com.example.ui.gacha.GachaViewModel
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.memory.CharacterMemoryScreen
import com.example.ui.memory.CharacterMemoryViewModel
import com.example.ui.phone.CharacterPhoneScreen
import com.example.ui.phone.CharacterPhoneViewModel
import com.example.ui.players.FindPlayersScreen
import com.example.ui.players.FindPlayersViewModel
import com.example.ui.players.PlayerDetailScreen
import com.example.ui.players.PlayerDetailViewModel
import com.example.ui.profile.CharacterProfileScreen
import com.example.ui.profile.CharacterProfileViewModel
import com.example.ui.profile.UserProfileScreen
import com.example.ui.profile.UserProfileViewModel
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.shop.DiamondShopScreen
import com.example.ui.shop.DiamondShopViewModel
import com.example.ui.theme.PersonaAITheme

object AppRoutes {
    const val HOME = "home"
    const val FIND_PLAYERS = "find_players"
    const val PLAYER_DETAIL = "player_detail?userId={userId}&username={username}&displayName={displayName}"
    const val USER_PROFILE = "user_profile"
    const val SETTINGS = "settings"
    const val DIAMOND_SHOP = "diamond_shop"
    const val CHAT = "chat/{characterId}"
    const val EDITOR = "editor?characterId={characterId}"
    const val PROFILE = "profile/{characterId}"
    const val AFFINITY = "affinity/{characterId}"
    const val GACHA = "gacha/{characterId}"
    const val PHONE = "phone/{characterId}"
    const val MEMORY = "memory/{characterId}"

    fun playerDetail(
        userId: String = "",
        username: String = "",
        displayName: String = ""
    ): String {
        val uId = Uri.encode(userId.trim())
        val uName = Uri.encode(username.trim().removePrefix("@"))
        val dName = Uri.encode(displayName.trim())
        return "player_detail?userId=$uId&username=$uName&displayName=$dName"
    }

    fun chat(characterId: String): String = "chat/$characterId"
    fun editor(characterId: String? = null): String =
        if (characterId.isNullOrBlank()) "editor" else "editor?characterId=$characterId"
    fun profile(characterId: String): String = "profile/$characterId"
    fun affinity(characterId: String): String = "affinity/$characterId"
    fun gacha(characterId: String): String = "gacha/$characterId"
    fun phone(characterId: String): String = "phone/$characterId"
    fun memory(characterId: String): String = "memory/$characterId"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as PersonaApplication).repository
        setContent {
            PersonaAITheme {
                PersonaAppRoot(repository = repository)
            }
        }
    }
}

@Composable
fun PersonaAppRoot(repository: PersonaRepository) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val context = LocalContext.current

    val cameFromChat = currentDestination?.route == AppRoutes.SETTINGS &&
        navController.previousBackStackEntry?.destination?.route == AppRoutes.CHAT
    val showTopLevelNav = (currentDestination?.route in setOf(
        AppRoutes.HOME,
        AppRoutes.FIND_PLAYERS,
        AppRoutes.USER_PROFILE,
        AppRoutes.SETTINGS
    )) && !cameFromChat

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        val navigateTopLevel: (String) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp
                    ) {
                        val isHomeSelected = currentDestination?.hierarchy?.any {
                            it.route == AppRoutes.HOME
                        } == true
                        val isFindPlayersSelected = currentDestination?.hierarchy?.any {
                            it.route == AppRoutes.FIND_PLAYERS
                        } == true
                        val isUserProfileSelected = currentDestination?.hierarchy?.any {
                            it.route == AppRoutes.USER_PROFILE
                        } == true
                        val isSettingsSelected = currentDestination?.hierarchy?.any {
                            it.route == AppRoutes.SETTINGS
                        } == true

                        NavigationBarItem(
                            selected = isHomeSelected,
                            onClick = { navigateTopLevel(AppRoutes.HOME) },
                            icon = {
                                Icon(
                                    imageVector = if (isHomeSelected) {
                                        Icons.Rounded.Group
                                    } else {
                                        Icons.Outlined.Group
                                    },
                                    contentDescription = "Karakter"
                                )
                            },
                            label = { Text("Karakter") },
                            colors = navBarItemColors(),
                            modifier = Modifier.testTag("nav_characters_tab")
                        )

                        NavigationBarItem(
                            selected = isFindPlayersSelected,
                            onClick = { navigateTopLevel(AppRoutes.FIND_PLAYERS) },
                            icon = {
                                Icon(
                                    imageVector = if (isFindPlayersSelected) {
                                        Icons.Rounded.PersonSearch
                                    } else {
                                        Icons.Outlined.PersonSearch
                                    },
                                    contentDescription = "Cari Pemain"
                                )
                            },
                            label = { Text("Cari Pemain") },
                            colors = navBarItemColors(),
                            modifier = Modifier.testTag("nav_find_players_tab")
                        )

                        NavigationBarItem(
                            selected = isUserProfileSelected,
                            onClick = { navigateTopLevel(AppRoutes.USER_PROFILE) },
                            icon = {
                                Icon(
                                    imageVector = if (isUserProfileSelected) {
                                        Icons.Rounded.Person
                                    } else {
                                        Icons.Outlined.Person
                                    },
                                    contentDescription = "Profil"
                                )
                            },
                            label = { Text("Profil") },
                            colors = navBarItemColors(),
                            modifier = Modifier.testTag("nav_profile_tab")
                        )

                        NavigationBarItem(
                            selected = isSettingsSelected,
                            onClick = { navigateTopLevel(AppRoutes.SETTINGS) },
                            icon = {
                                Icon(
                                    imageVector = if (isSettingsSelected) {
                                        Icons.Rounded.Settings
                                    } else {
                                        Icons.Outlined.Settings
                                    },
                                    contentDescription = "Pengaturan"
                                )
                            },
                            label = { Text("Pengaturan") },
                            colors = navBarItemColors(),
                            modifier = Modifier.testTag("nav_settings_tab")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        val isHomeSelected = currentDestination?.hierarchy?.any {
                            it.route == AppRoutes.HOME
                        } == true
                        val isFindPlayersSelected = currentDestination?.hierarchy?.any {
                            it.route == AppRoutes.FIND_PLAYERS
                        } == true
                        val isUserProfileSelected = currentDestination?.hierarchy?.any {
                            it.route == AppRoutes.USER_PROFILE
                        } == true
                        val isSettingsSelected = currentDestination?.hierarchy?.any {
                            it.route == AppRoutes.SETTINGS
                        } == true

                        NavigationRailItem(
                            selected = isHomeSelected,
                            onClick = { navigateTopLevel(AppRoutes.HOME) },
                            icon = {
                                Icon(
                                    imageVector = if (isHomeSelected) {
                                        Icons.Rounded.Group
                                    } else {
                                        Icons.Outlined.Group
                                    },
                                    contentDescription = "Karakter"
                                )
                            },
                            label = { Text("Karakter") },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("rail_characters_tab")
                        )

                        NavigationRailItem(
                            selected = isFindPlayersSelected,
                            onClick = { navigateTopLevel(AppRoutes.FIND_PLAYERS) },
                            icon = {
                                Icon(
                                    imageVector = if (isFindPlayersSelected) {
                                        Icons.Rounded.PersonSearch
                                    } else {
                                        Icons.Outlined.PersonSearch
                                    },
                                    contentDescription = "Cari Pemain"
                                )
                            },
                            label = { Text("Cari Pemain") },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("rail_find_players_tab")
                        )

                        NavigationRailItem(
                            selected = isUserProfileSelected,
                            onClick = { navigateTopLevel(AppRoutes.USER_PROFILE) },
                            icon = {
                                Icon(
                                    imageVector = if (isUserProfileSelected) {
                                        Icons.Rounded.Person
                                    } else {
                                        Icons.Outlined.Person
                                    },
                                    contentDescription = "Profil"
                                )
                            },
                            label = { Text("Profil") },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("rail_profile_tab")
                        )

                        NavigationRailItem(
                            selected = isSettingsSelected,
                            onClick = { navigateTopLevel(AppRoutes.SETTINGS) },
                            icon = {
                                Icon(
                                    imageVector = if (isSettingsSelected) {
                                        Icons.Rounded.Settings
                                    } else {
                                        Icons.Outlined.Settings
                                    },
                                    contentDescription = "Pengaturan"
                                )
                            },
                            label = { Text("Pengaturan") },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("rail_settings_tab")
                        )
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AppRoutes.HOME) {
                        val homeVm: HomeViewModel = viewModel(
                            factory = HomeViewModel.Factory(repository)
                        )
                        HomeScreen(
                            viewModel = homeVm,
                            onCreateCharacter = {
                                navController.navigate(AppRoutes.editor())
                            },
                            onEditCharacter = { charId ->
                                navController.navigate(AppRoutes.editor(charId))
                            },
                            onOpenChat = { charId ->
                                navController.navigate(AppRoutes.chat(charId))
                            },
                            onOpenSettings = {
                                navigateTopLevel(AppRoutes.SETTINGS)
                            },
                            onOpenDiamondShop = {
                                navController.navigate(AppRoutes.DIAMOND_SHOP)
                            },
                            onShareJsonUri = { uri, name ->
                                launchJsonShareChooser(context, uri, name)
                            },
                            onOpenCreator = { creatorId, creatorName ->
                                navController.navigate(
                                    AppRoutes.playerDetail(
                                        userId = creatorId,
                                        username = creatorName
                                    )
                                )
                            }
                        )
                    }

                    composable(AppRoutes.FIND_PLAYERS) {
                        val findPlayersVm: FindPlayersViewModel = viewModel(
                            factory = FindPlayersViewModel.Factory(repository)
                        )
                        FindPlayersScreen(
                            viewModel = findPlayersVm,
                            onSelectPlayer = { player ->
                                navController.navigate(
                                    AppRoutes.playerDetail(
                                        userId = player.userId,
                                        username = player.username,
                                        displayName = player.namaTampilan
                                    )
                                )
                            },
                            onOpenProfileAuth = {
                                navigateTopLevel(AppRoutes.USER_PROFILE)
                            }
                        )
                    }

                    composable(
                        route = AppRoutes.PLAYER_DETAIL,
                        arguments = listOf(
                            navArgument("userId") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument("username") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument("displayName") {
                                type = NavType.StringType
                                defaultValue = ""
                            }
                        )
                    ) { entry ->
                        val userId = entry.arguments?.getString("userId").orEmpty()
                        val username = entry.arguments?.getString("username").orEmpty()
                        val displayName = entry.arguments?.getString("displayName").orEmpty()
                        val playerDetailVm: PlayerDetailViewModel = viewModel(
                            key = "player_detail_${userId}_${username}",
                            factory = PlayerDetailViewModel.Factory(
                                repository = repository,
                                userId = userId,
                                username = username,
                                displayName = displayName
                            )
                        )
                        PlayerDetailScreen(
                            viewModel = playerDetailVm,
                            onNavigateBack = { navController.popBackStack() },
                            onOpenChat = { charId ->
                                navController.navigate(AppRoutes.chat(charId))
                            },
                            onOpenProfileAuth = {
                                navigateTopLevel(AppRoutes.USER_PROFILE)
                            }
                        )
                    }

                    composable(AppRoutes.USER_PROFILE) {
                        val userProfileVm: UserProfileViewModel = viewModel(
                            factory = UserProfileViewModel.Factory(repository)
                        )
                        UserProfileScreen(
                            viewModel = userProfileVm,
                            onOpenSettings = {
                                navigateTopLevel(AppRoutes.SETTINGS)
                            },
                            onOpenDiamondShop = {
                                navController.navigate(AppRoutes.DIAMOND_SHOP)
                            },
                            onOpenChat = { charId ->
                                navController.navigate(AppRoutes.chat(charId))
                            },
                            onCreateCharacter = {
                                navController.navigate(AppRoutes.editor())
                            },
                            onEditCharacter = { charId ->
                                navController.navigate(AppRoutes.editor(charId))
                            }
                        )
                    }

                    composable(AppRoutes.SETTINGS) {
                        val settingsVm: SettingsViewModel = viewModel(
                            factory = SettingsViewModel.Factory(repository)
                        )
                        val fromChat = navController.previousBackStackEntry?.destination?.route == AppRoutes.CHAT
                        SettingsScreen(
                            viewModel = settingsVm,
                            onNavigateBack = if (fromChat) {
                                { navController.popBackStack() }
                            } else {
                                null
                            },
                            onOpenDiamondShop = {
                                navController.navigate(AppRoutes.DIAMOND_SHOP)
                            }
                        )
                    }

                    composable(AppRoutes.DIAMOND_SHOP) {
                        val shopVm: DiamondShopViewModel = viewModel(
                            factory = DiamondShopViewModel.Factory(repository)
                        )
                        DiamondShopScreen(
                            viewModel = shopVm,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = AppRoutes.EDITOR,
                        arguments = listOf(
                            navArgument("characterId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        )
                    ) { entry ->
                        val characterId = entry.arguments?.getString("characterId")
                        val editorVm: CharacterEditorViewModel = viewModel(
                            factory = CharacterEditorViewModel.Factory(repository, characterId)
                        )
                        CharacterEditorScreen(
                            viewModel = editorVm,
                            onNavigateBack = { navController.popBackStack() },
                            onCharacterSaved = { savedId ->
                                navController.navigate(AppRoutes.chat(savedId)) {
                                    popUpTo(AppRoutes.HOME)
                                }
                            }
                        )
                    }

                    composable(
                        route = AppRoutes.CHAT,
                        arguments = listOf(
                            navArgument("characterId") {
                                type = NavType.StringType
                            }
                        )
                    ) { entry ->
                        val characterId = entry.arguments?.getString("characterId") ?: return@composable
                        val chatVm: ChatViewModel = viewModel(
                            factory = ChatViewModel.Factory(repository, characterId)
                        )
                        ChatScreen(
                            viewModel = chatVm,
                            onNavigateBack = { navController.popBackStack() },
                            onOpenProfile = { id ->
                                navController.navigate(AppRoutes.profile(id))
                            },
                            onOpenPhone = { id ->
                                navController.navigate(AppRoutes.phone(id))
                            },
                            onOpenMemory = { id ->
                                navController.navigate(AppRoutes.memory(id))
                            },
                            onEditCharacter = { id ->
                                navController.navigate(AppRoutes.editor(id))
                            },
                            onOpenSettings = {
                                navController.navigate(AppRoutes.SETTINGS)
                            },
                            onOpenDiamondShop = {
                                navController.navigate(AppRoutes.DIAMOND_SHOP)
                            },
                            onShareJsonUri = { uri, name ->
                                launchJsonShareChooser(context, uri, name)
                            }
                        )
                    }

                    composable(
                        route = AppRoutes.PROFILE,
                        arguments = listOf(
                            navArgument("characterId") {
                                type = NavType.StringType
                            }
                        )
                    ) { entry ->
                        val characterId = entry.arguments?.getString("characterId") ?: return@composable
                        val profileVm: CharacterProfileViewModel = viewModel(
                            factory = CharacterProfileViewModel.Factory(repository, characterId)
                        )
                        CharacterProfileScreen(
                            viewModel = profileVm,
                            onNavigateBack = { navController.popBackStack() },
                            onEditCharacter = { id ->
                                navController.navigate(AppRoutes.editor(id))
                            },
                            onOpenAffinity = { id ->
                                navController.navigate(AppRoutes.affinity(id))
                            },
                            onOpenGacha = { id ->
                                navController.navigate(AppRoutes.gacha(id))
                            },
                            onOpenMemory = { id ->
                                navController.navigate(AppRoutes.memory(id))
                            },
                            onOpenDiamondShop = {
                                navController.navigate(AppRoutes.DIAMOND_SHOP)
                            },
                            onOpenCreator = { creatorId, creatorName ->
                                navController.navigate(
                                    AppRoutes.playerDetail(
                                        userId = creatorId,
                                        username = creatorName
                                    )
                                )
                            }
                        )
                    }

                    composable(
                        route = AppRoutes.AFFINITY,
                        arguments = listOf(
                            navArgument("characterId") {
                                type = NavType.StringType
                            }
                        )
                    ) { entry ->
                        val characterId = entry.arguments?.getString("characterId") ?: return@composable
                        val profileVm: CharacterProfileViewModel = viewModel(
                            factory = CharacterProfileViewModel.Factory(repository, characterId)
                        )
                        AffinityScreen(
                            viewModel = profileVm,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = AppRoutes.GACHA,
                        arguments = listOf(
                            navArgument("characterId") {
                                type = NavType.StringType
                            }
                        )
                    ) { entry ->
                        val characterId = entry.arguments?.getString("characterId") ?: return@composable
                        val gachaVm: GachaViewModel = viewModel(
                            factory = GachaViewModel.Factory(repository, characterId)
                        )
                        GachaScreen(
                            viewModel = gachaVm,
                            onNavigateBack = { navController.popBackStack() },
                            onEditCharacter = { id ->
                                navController.navigate(AppRoutes.editor(id))
                            },
                            onOpenDiamondShop = {
                                navController.navigate(AppRoutes.DIAMOND_SHOP)
                            }
                        )
                    }

                    composable(
                        route = AppRoutes.PHONE,
                        arguments = listOf(
                            navArgument("characterId") {
                                type = NavType.StringType
                            }
                        )
                    ) { entry ->
                        val characterId = entry.arguments?.getString("characterId") ?: return@composable
                        val phoneVm: CharacterPhoneViewModel = viewModel(
                            factory = CharacterPhoneViewModel.Factory(repository, characterId)
                        )
                        CharacterPhoneScreen(
                            viewModel = phoneVm,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = AppRoutes.MEMORY,
                        arguments = listOf(
                            navArgument("characterId") {
                                type = NavType.StringType
                            }
                        )
                    ) { entry ->
                        val characterId = entry.arguments?.getString("characterId") ?: return@composable
                        val memoryVm: CharacterMemoryViewModel = viewModel(
                            factory = CharacterMemoryViewModel.Factory(repository, characterId)
                        )
                        CharacterMemoryScreen(
                            viewModel = memoryVm,
                            onNavigateBack = { navController.popBackStack() },
                            onOpenDiamondShop = {
                                navController.navigate(AppRoutes.DIAMOND_SHOP)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun navBarItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedTextColor = MaterialTheme.colorScheme.primary,
    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
)

private fun launchJsonShareChooser(context: Context, uri: Uri, characterName: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/octet-stream"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Karakter VelvetChat: $characterName")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(shareIntent, "Bagikan Karakter $characterName (.velvet)")
    )
}
