package com.bchess.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bchess.shared.platform.AppConfig
import kotlinx.coroutines.launch

/**
 * Punto de entrada principal de la app Web (Wasm/JS).
 * Replica la UI móvil: pantalla completa, navegación inferior, panel lateral en horizontal.
 */
@Composable
fun BChessWebApp() {
    val context = LocalContext.current
    val navController = rememberNavController()
    val scaffoldState = rememberScaffoldState()
    val scope = rememberCoroutineScope()
    var landscape by remember { mutableStateOf(false) }
    val windowSize = rememberWindowSize()

    // Detectar orientación
    LaunchedEffect(windowSize) {
        landscape = windowSize.width > windowSize.height
    }

    // Inicializar contexto Android (no-op en web)
    // PlatformAndroidContext.init(context as Context) // Solo en Android

    Scaffold(
        scaffoldState = scaffoldState,
        topBar = { TopAppBar(title = { Text("B-Chess Web", color = Color.White) }, backgroundColor = Color(0xFF0B0D10)) },
        bottomBar = { BottomNavigation(backgroundColor = Color(0xFF0B0D10)) {
            val items = listOf(
                BottomNavItem("Home", "home", Screen.Home),
                BottomNavItem("Práctica", "sports_chess", Screen.Practice),
                BottomNavItem("Jugar", "person_search", Screen.Play),
                BottomNavItem("Perfil", "person", Screen.Profile),
                BottomNavItem("Ajustes", "settings", Screen.Settings)
            )
            val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
            items.forEach { item ->
                BottomNavigationItem(
                    icon = { Icon(Icons.Default.getIcon(item.icon), contentDescription = item.label) },
                    label = { Text(item.label, fontSize = 10.sp) },
                    selected = currentRoute?.startsWith(item.screen.route) == true,
                    onClick = { navController.navigate(item.screen.route) { popUpTo(navController.graph.findStartDestination().id) { saveState = true } launchSingleTop = true } },
                    alwaysShowLabel = true
                )
            }
        }},
        backgroundColor = Color(0xFF0B0D10)
    ) { innerPadding ->
        NavHost(navController, startDestination = Screen.Home.route, modifier = Modifier.padding(innerPadding)) {
            composable(Screen.Home.route) { HomeScreen(onNavigate = { navController.navigate(it) }) }
            composable(Screen.Practice.route) { PracticeScreen(onNavigate = { navController.navigate(it) }) }
            composable(Screen.Play.route) { PlayScreen(onNavigate = { navController.navigate(it) }) }
            composable(Screen.Profile.route) { ProfileScreen(onNavigate = { navController.navigate(it) }) }
            composable(Screen.Settings.route) { SettingsScreen(onNavigate = { navController.navigate(it) }) }
            composable(Screen.Game.route) { GameScreen(onNavigate = { navController.navigate(it) }) }
            composable(Screen.Replay.route) { ReplayScreen(onNavigate = { navController.navigate(it) }) }
        }
    }
}

data class BottomNavItem(val label: String, val icon: String, val screen: Screen)

enum class Screen(val route: String) {
    Home("home"),
    Practice("practice"),
    Play("play"),
    Profile("profile"),
    Settings("settings"),
    Game("game"),
    Replay("replay")
}

/**
 * Pantalla de inicio - estilo móvil.
 */
@Composable
fun HomeScreen(onNavigate: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(Color(0xFF0B0D10)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Header
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("B-Chess", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFC9B15A))
            Text(AppConfig.versionName, fontSize = 12.sp, color = Color(0xFF8B96A5))
        }
        
        // Botones principales
        LazyColumn(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { HomeCard("Práctica vs Stockfish", "Juega contra la IA con niveles ajustables", "sports_chess") { onNavigate(Screen.Practice.route) } }
            item { HomeCard("Jugar en línea (P2P)", "Partidas encriptadas dispositivo a dispositivo", "person_search") { onNavigate(Screen.Play.route) } }
            item { HomeCard("Bluetooth", "Partidas presenciales sin internet", "bluetooth") { onNavigate(Screen.Play.route + "/bluetooth") } }
            item { HomeCard("Torneo", "Múltiples partidas con el mismo rival", "emoji_events") { onNavigate(Screen.Play.route + "/tournament") } }
        }
    }
}

@Composable
fun HomeCard(title: String, subtitle: String, icon: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF12141A)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2F3947))
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).background(Color(0xFF1A1F2E), androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.getIcon(icon), contentDescription = title, tint = Color(0xFFC9B15A), modifier = Modifier.size(24.dp)) }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(subtitle, fontSize = 12.sp, color = Color(0xFF8B96A5))
            }
        }
    }
}

// Placeholders para otras pantallas
@Composable fun PracticeScreen(onNavigate: (String) -> Unit) = CenterText("Práctica vs Stockfish (TODO)")
@Composable fun PlayScreen(onNavigate: (String) -> Unit) = CenterText("Jugar en línea / BT / Torneo (TODO)")
@Composable fun ProfileScreen(onNavigate: (String) -> Unit) = CenterText("Perfil e historial (TODO)")
@Composable fun SettingsScreen(onNavigate: (String) -> Unit) = CenterText("Ajustes (TODO)")
@Composable fun GameScreen(onNavigate: (String) -> Unit) = CenterText("Partida (TODO)")
@Composable fun ReplayScreen(onNavigate: (String) -> Unit) = CenterText("Reproducción (TODO)")

@Composable
fun CenterText(text: String) {
    Box(Modifier.fillMaxSize().background(Color(0xFF0B0D10)), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 18.sp, color = Color(0xFF8B96A5))
    }
}

// Utilidades
@Composable
fun rememberNavController() = androidx.navigation.compose.rememberNavController()

@Composable
fun rememberWindowSize() = androidx.compose.ui.platform.LocalConfiguration.current

// Extensiones para icons
val androidx.compose.material.icons.Icons.Default.getIcon: (String) -> androidx.compose.ui.graphics.vector.ImageVector
    get() = { name -> when (name) {
        "home" -> androidx.compose.material.icons.filled.Home
        "sports_chess" -> androidx.compose.material.icons.filled.SportsEsports
        "person_search" -> androidx.compose.material.icons.filled.PersonSearch
        "person" -> androidx.compose.material.icons.filled.Person
        "settings" -> androidx.compose.material.icons.filled.Settings
        "bluetooth" -> androidx.compose.material.icons.filled.Bluetooth
        "emoji_events" -> androidx.compose.material.icons.filled.EmojiEvents
        else -> androidx.compose.material.icons.filled.Help
    } }