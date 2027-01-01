package com.example.word_impostor_mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.word_impostor_mobile.ui.theme.WordimpostormobileTheme
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.delay

private val ink = Color(0xFF253047)
private val categories = listOf(
    "Professions", "Animals", "Everyday Objects", "Foods & Drinks", "Famous Places",
    "Famous Filipino Artists", "Brands", "Hobbies & Activities", "Movies", "Science & Technology",
    "Famous Superheroes", "Famous Games", "Colors", "Filipino Food & Street Food",
    "Transportation & Vehicles", "Mythical Creatures & Horrors", "School & Office Supplies"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { WordimpostormobileTheme { WordImpostorApp() } }
    }
}

private fun readList(value: String?, fallback: List<String>): List<String> = try {
    if (value == null) fallback else JSONArray(value).let { array ->
        List(array.length()) { array.getString(it) }
    }
} catch (_: Exception) { fallback }

private fun encodeGame(game: GameSession): String = JSONObject()
    .put("players", JSONArray(game.playerNames)).put("word", game.secretWord)
    .put("hint", game.wordHint).put("impostor", game.impostorIndex)
    .put("hintsEnabled", game.hintsEnabled).toString()

private fun decodeGame(value: String): GameSession? = try {
    if (value.isEmpty()) null else JSONObject(value).let { json ->
        val names = json.getJSONArray("players")
        GameSession(List(names.length()) { names.getString(it) }, json.getString("word"),
            json.getString("hint"), json.getInt("impostor"), json.getBoolean("hintsEnabled"))
    }
} catch (_: Exception) { null }

@Composable
private fun WordImpostorApp() {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("game_setup", 0)
    var players by remember { mutableStateOf(readList(prefs.getString("players", null), listOf("", "", "")).ifEmpty { listOf("", "", "") }) }
    var selected by remember { mutableStateOf(readList(prefs.getString("categories", null), emptyList()).toSet().intersect(categories.toSet())) }
    var hint by remember { mutableStateOf(prefs.getBoolean("hint", false)) }
    var dark by remember { mutableStateOf(prefs.getBoolean("dark", false)) }
    var page by rememberSaveable { mutableStateOf("Home") }
    var error by rememberSaveable { mutableStateOf("") }
    var gameData by rememberSaveable { mutableStateOf("") }
    val game = remember(gameData) { decodeGame(gameData) }
    var revealIndex by rememberSaveable { mutableIntStateOf(0) }
    var viewing by remember { mutableStateOf(false) }
    var phase by rememberSaveable { mutableStateOf("reveal") }
    var eliminatedData by rememberSaveable { mutableStateOf("") }
    val eliminated = remember(eliminatedData) { eliminatedData.split(',').mapNotNull { it.toIntOrNull() }.toSet() }
    var starterIndex by rememberSaveable { mutableIntStateOf(-1) }
    var voteIndex by rememberSaveable { mutableIntStateOf(-1) }
    var lastEliminated by rememberSaveable { mutableIntStateOf(-1) }
    val scrollState = rememberScrollState()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewing) {
        if (viewing) {
            delay(2_000)
            viewing = false
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) viewing = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SideEffect {
        (context as? ComponentActivity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !dark
        }
    }

    LaunchedEffect(page, game != null, revealIndex, phase) {
        if (page != "Home" && page != "How") page = "Home"
        viewing = false
        scrollState.scrollTo(0)
    }

    LaunchedEffect(players, selected, hint, dark) {
        prefs.edit().putString("players", JSONArray(players).toString())
            .putString("categories", JSONArray(selected.toList()).toString())
            .putBoolean("hint", hint).putBoolean("dark", dark).apply()
    }
    BackHandler(enabled = page != "Home") { page = "Home" }

    Box(Modifier.fillMaxSize()) {
        Image(painterResource(if (dark) R.drawable.game_background_dark else R.drawable.game_background), null,
            Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(scrollState)
            .padding(horizontal = 16.dp).widthIn(max = 720.dp).align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(12.dp))
            Image(painterResource(R.drawable.title_logo), "Word Impostor", Modifier.fillMaxWidth().height(64.dp), contentScale = ContentScale.Fit)
            Spacer(Modifier.height(12.dp))
            Spacer(Modifier.height(22.dp))
            if (page == "Home" && game != null) {
                val alive = game.playerNames.indices.filter { it !in eliminated }
                when (phase) {
                    "voting" -> VotingScreen(game, alive, starterIndex, voteIndex,
                        onSelect = { voteIndex = it }, onConfirm = {
                            if (voteIndex in alive) {
                                val result = resolveVote(game, alive, voteIndex)
                                lastEliminated = result.eliminatedIndex
                                eliminatedData = (eliminated + result.eliminatedIndex).sorted().joinToString(",")
                                phase = "result"
                            }
                        }, onNewGame = {
                            gameData = ""; phase = "reveal"; eliminatedData = ""; voteIndex = -1
                            lastEliminated = -1; starterIndex = -1; revealIndex = 0
                        })
                    "result" -> {
                        val previousAlive = game.playerNames.indices.filter { it !in eliminated || it == lastEliminated }
                        val result = resolveVote(game, previousAlive, lastEliminated)
                        ResultScreen(game, result, onNext = {
                            if (result.outcome == RoundOutcome.CONTINUE) {
                                starterIndex = result.remainingPlayers.random()
                                voteIndex = -1
                                phase = "voting"
                            } else {
                                gameData = ""; phase = "reveal"; eliminatedData = ""; voteIndex = -1
                                lastEliminated = -1; starterIndex = -1; revealIndex = 0
                            }
                        })
                    }
                    else -> RevealScreen(game = game, index = revealIndex, viewing = viewing,
                        onView = { viewing = true }, onPass = {
                            viewing = false
                            if (revealIndex < game.playerNames.lastIndex) revealIndex++
                            else {
                                starterIndex = alive.random()
                                voteIndex = -1
                                phase = "voting"
                            }
                        })
                }
            } else if (page == "Home") {
                Text("Game Setup", color = Color.White, fontSize = 44.sp, lineHeight = 48.sp,
                    fontFamily = FontFamily(Font(R.font.game_title)), textAlign = TextAlign.Center)
                Spacer(Modifier.height(18.dp))
                if (error.isNotEmpty()) {
                    Surface(color = Color(0xFFFFEDF0), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(error, color = Color(0xFF9B2034), fontWeight = FontWeight.Bold, modifier = Modifier.padding(14.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                }
                SetupCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        SectionTitle("MINIMUM 3", "Players")
                        Text("${players.size}", color = ink, fontWeight = FontWeight.Black, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = .55f)).padding(horizontal = 15.dp, vertical = 10.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    players.forEachIndexed { index, name ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${index + 1}", color = ink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(32.dp))
                            OutlinedTextField(value = name, onValueChange = { value -> players = players.toMutableList().also { it[index] = value }; error = "" },
                                placeholder = { Text("Player ${index + 1} Name") }, singleLine = true, modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp), colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color.White.copy(alpha = .5f), focusedContainerColor = Color.White.copy(alpha = .7f)))
                            TextButton(onClick = {
                                if (players.size <= 3) error = "You need at least 3 players to play."
                                else players = players.toMutableList().also { it.removeAt(index) }
                            }, modifier = Modifier.size(48.dp), contentPadding = PaddingValues(0.dp)) {
                                Text("×", fontSize = 24.sp, color = ink, modifier = Modifier.semantics { contentDescription = "Remove player ${index + 1}" })
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    GlassPanel(shape = RoundedCornerShape(50), opacity = .78f, tint = Color(0xFF63D492),
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button) { players = players + "" }) {
                        Text("+ Add Player", color = ink, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                SetupCard {
                    SectionTitle("CHOOSE WORD POOLS", "Word Categories")
                    val allSelected = selected.size == categories.size
                    Spacer(Modifier.height(12.dp))
                    GlassPanel(shape = RoundedCornerShape(50), opacity = .76f,
                        tint = if (allSelected) Color(0xFF54CD83) else null,
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button) {
                            selected = if (allSelected) emptySet() else categories.toSet()
                        }) {
                        Text(if (allSelected) "Deselect All" else "Select All", color = ink,
                            fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    categories.forEach { category ->
                        val checked = category in selected
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(15.dp))
                            .background(if (checked) Color(0xFF9FE5BC).copy(alpha = .85f) else Color.White.copy(alpha = .35f))
                            .clickable { selected = if (checked) selected - category else selected + category; error = "" }
                            .padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Text(category, color = ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 8.dp))
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                SetupCard {
                    SectionTitle("OPTIONAL CLUE", "Hint")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = hint, onCheckedChange = { hint = it })
                        Text("Give the Impostor a category hint", color = ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
                    }
                }
                Spacer(Modifier.height(20.dp))
                Button(onClick = {
                    error = when {
                        players.any { it.isBlank() } -> "Please fill in all player names."
                        selected.isEmpty() -> "Please select at least one category."
                        else -> ""
                    }
                    if (error.isEmpty()) {
                        val result = runCatching { initializeGame(players, selected, loadWordCategories(context), hint) }
                        result.onSuccess {
                            gameData = encodeGame(it); revealIndex = 0; viewing = false; phase = "reveal"
                            eliminatedData = ""; voteIndex = -1; lastEliminated = -1; starterIndex = -1
                        }
                            .onFailure { error = "Could not start the game. Please try again." }
                    }
                }, modifier = Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = .85f), contentColor = ink)) {
                    Text("Start Game", fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
            } else {
                HowToPlayPage()
            }
            Spacer(Modifier.height(110.dp))
        }
        if (WindowInsets.ime.getBottom(LocalDensity.current) == 0) {
            GlassPanel(shape = RoundedCornerShape(50),
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp).widthIn(max = 380.dp).fillMaxWidth(),
                opacity = .96f,
                tint = if (dark) Color(0xFF704328) else Color(0xFFFF9225)) {
                Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf("Home", "How").forEach { item ->
                        TextButton(onClick = { page = item }, modifier = Modifier.weight(1f).semantics { this.selected = page == item },
                            colors = ButtonDefaults.textButtonColors(contentColor = if (dark && page != item) Color.White else ink, containerColor = if (page == item) Color.White.copy(alpha = .75f) else Color.Transparent)) {
                            Icon(painterResource(if (item == "Home") R.drawable.ic_home else R.drawable.ic_help),
                                contentDescription = if (item == "Home") "Home" else "How to play", modifier = Modifier.size(24.dp))
                        }
                    }
                    ThemeSwitch(dark = dark, onCheckedChange = { dark = it })
                }
            }
        }
    }
}

@Composable
private fun ThemeSwitch(dark: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val thumbOffset by animateDpAsState(if (dark) 22.dp else 0.dp, label = "theme thumb")
    Box(Modifier.size(width = 68.dp, height = 48.dp)
        .toggleable(value = dark, role = Role.Switch, onValueChange = onCheckedChange)
        .semantics { contentDescription = "Dark mode" }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(width = 52.dp, height = 30.dp).clip(CircleShape)
            .background(if (dark) Color(0xC75600CF) else Color(0xC7FFEA00))) {
            Box(Modifier.padding(4.dp).offset(x = thumbOffset).size(22.dp).clip(CircleShape)
                .background(if (dark) Color(0xFF272727) else Color(0xFFFFFAF8)), contentAlignment = Alignment.Center) {
                Text(if (dark) "🌙" else "☀️", fontSize = 13.sp, lineHeight = 15.sp)
            }
        }
    }
}

@Composable
private fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(26.dp),
    opacity: Float = .78f,
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.clip(shape)
        .background(Brush.linearGradient(listOf(
            (tint?.let { lerp(it, Color.White, .18f) } ?: Color.White).copy(alpha = opacity),
            (tint ?: Color(0xFFD7EDFF)).copy(alpha = opacity * if (tint != null) .96f else .85f),
            (tint?.let { lerp(it, Color.White, .08f) } ?: Color.White).copy(alpha = opacity * if (tint != null) .90f else .72f)
        )))
        .border(1.dp, Brush.verticalGradient(listOf(
            Color.White.copy(alpha = .95f), Color.White.copy(alpha = .38f), Color.White.copy(alpha = .65f)
        )), shape)) {
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
            Color.White.copy(alpha = .28f), Color.Transparent, Color(0xFF97CBED).copy(alpha = .08f)
        ))))
        content()
    }
}

@Composable
private fun SetupCard(content: @Composable ColumnScope.() -> Unit) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), content = content)
    }
}

@Composable
private fun SectionTitle(eyebrow: String, title: String) {
    Column {
        Text(eyebrow, fontSize = 11.sp, letterSpacing = 1.sp, color = ink.copy(alpha = .7f), fontWeight = FontWeight.ExtraBold)
        Text(title, fontSize = 23.sp, color = ink, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun InformationPage(eyebrow: String, title: String, content: @Composable ColumnScope.() -> Unit) {
    GlassPanel(
        shape = RoundedCornerShape(28.dp),
        opacity = .86f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 26.dp)) {
            Text(eyebrow, color = ink.copy(alpha = .7f), fontSize = 12.sp,
                letterSpacing = 1.2.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            Text(title, color = ink, fontSize = 34.sp, lineHeight = 39.sp,
                fontWeight = FontWeight.Black, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(18.dp))
            content()
        }
    }
}

@Composable
private fun HowToPlayPage() {
    InformationPage("GUIDE", "How To Play") {
        InformationText("Set your players, choose word categories, reveal roles privately, then discuss and vote.")
        Spacer(Modifier.height(20.dp))
        listOf(
            "Civilians try to identify the Impostor.",
            "The Impostor tries to blend in without knowing the secret word.",
            "The game ends when the Impostor is caught or survives to the final players."
        ).forEach { rule ->
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.Top) {
                Text("•", color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 12.dp))
                InformationText(rule)
            }
        }
    }
}

@Composable
private fun InformationText(text: String) {
    Text(text, color = ink, fontSize = 17.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium)
}

@Composable
private fun RevealScreen(
    game: GameSession,
    index: Int,
    viewing: Boolean,
    onView: () -> Unit,
    onPass: () -> Unit
) {
    GlassPanel(modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp), opacity = .86f) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("PHASE 1", color = ink.copy(alpha = .7f), fontSize = 12.sp,
                letterSpacing = 1.2.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text("Role Reveal", color = ink, fontSize = 34.sp, lineHeight = 39.sp,
                fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(10.dp))
            Text("Player ${index + 1} of ${game.playerNames.size}", color = ink,
                fontWeight = FontWeight.Bold, modifier = Modifier.clip(CircleShape)
                    .background(Color.White.copy(alpha = .55f)).padding(horizontal = 16.dp, vertical = 8.dp))
            Spacer(Modifier.height(20.dp))
            Column(Modifier.fillMaxWidth().heightIn(min = 230.dp).clip(RoundedCornerShape(26.dp))
                .background(Color.White.copy(alpha = .38f)).border(1.dp, Color.White.copy(alpha = .6f), RoundedCornerShape(26.dp))
                .padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(if (viewing) "YOUR ROLE" else "PHONE GOES TO", color = ink.copy(alpha = .68f),
                    fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                Spacer(Modifier.height(12.dp))
                val impostor = index == game.impostorIndex
                Text(if (!viewing) game.playerNames[index] else if (impostor) "Impostor" else "Civilian",
                    color = if (!viewing) ink else if (impostor) Color(0xFFB52336) else Color(0xFF13753F),
                    fontSize = 36.sp, lineHeight = 41.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                if (!viewing) {
                    Text("Tap View to see your role for 2 seconds.", color = ink, lineHeight = 23.sp,
                        fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                } else if (!impostor || game.hintsEnabled) {
                    Text(if (impostor) "Hint: ${game.wordHint}" else game.secretWord, color = ink,
                        fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .75f))
                            .padding(horizontal = 18.dp, vertical = 10.dp))
                }
            }
            Spacer(Modifier.height(20.dp))
            Button(onClick = onView, enabled = !viewing, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = .9f), contentColor = ink)) {
                Text(if (viewing) "Viewing..." else "View", fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = onPass, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ink, contentColor = Color.White)) {
                Text(if (index < game.playerNames.lastIndex) "Pass to Next Player" else "Finish & Start Voting",
                    fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun VotingScreen(
    game: GameSession,
    alive: List<Int>,
    starterIndex: Int,
    voteIndex: Int,
    onSelect: (Int) -> Unit,
    onConfirm: () -> Unit,
    onNewGame: () -> Unit
) {
    GlassPanel(modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp), opacity = .74f) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("PHASE 2", color = ink.copy(alpha = .7f), fontSize = 12.sp,
                letterSpacing = 1.2.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text("Voting Time", color = ink, fontSize = 34.sp, lineHeight = 39.sp,
                fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(20.dp))
            Column(Modifier.clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = .55f))
                .padding(horizontal = 22.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Starts discussion", color = ink.copy(alpha = .75f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(game.playerNames.getOrElse(starterIndex) { "" }, color = ink, fontSize = 19.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(20.dp))
            Text("Goal: Vote out the player that is acting suspicious.", color = ink,
                lineHeight = 23.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(18.dp))
            alive.forEach { playerIndex ->
                val chosen = voteIndex == playerIndex
                Button(onClick = { onSelect(playerIndex) }, modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 54.dp).semantics { selected = chosen },
                    colors = ButtonDefaults.buttonColors(containerColor = if (chosen) Color(0xFFC92A3D) else Color.White.copy(alpha = .6f),
                        contentColor = if (chosen) Color.White else ink)) {
                    Text(game.playerNames[playerIndex], fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = onConfirm, enabled = voteIndex in alive, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF18834D), contentColor = Color.White)) {
                Text(if (voteIndex in alive) "Confirm Elimination" else "Select a player to vote", fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = onNewGame, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB53A4A), contentColor = Color.White)) {
                Text("New Game", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ResultScreen(game: GameSession, result: RoundResult, onNext: () -> Unit) {
    val gameOver = result.outcome != RoundOutcome.CONTINUE
    val eliminatedName = game.playerNames[result.eliminatedIndex]
    val status = when (result.outcome) {
        RoundOutcome.CIVILIANS_WIN -> "Civilians win"
        RoundOutcome.IMPOSTOR_WINS -> "Impostor wins"
        RoundOutcome.CONTINUE -> "Wrong choice"
    }
    val title = when (result.outcome) {
        RoundOutcome.CIVILIANS_WIN -> "Caught the Impostor"
        RoundOutcome.IMPOSTOR_WINS -> "The Impostor Escapes"
        RoundOutcome.CONTINUE -> "The Game Continues"
    }
    val detail = when (result.outcome) {
        RoundOutcome.CIVILIANS_WIN -> "Great job. You caught $eliminatedName, the Impostor."
        RoundOutcome.IMPOSTOR_WINS -> "You voted out an innocent civilian. With only ${result.remainingPlayers.size} players left, the real Impostor was ${game.playerNames[game.impostorIndex]}."
        RoundOutcome.CONTINUE -> "$eliminatedName was an innocent civilian. The Impostor is still out there."
    }
    GlassPanel(modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp), opacity = .86f) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (gameOver) "FINAL RESULT" else "ROUND RESULT", color = ink.copy(alpha = .7f),
                fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text(if (gameOver) "Game Over" else "Round Over", color = ink, fontSize = 34.sp,
                lineHeight = 39.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(20.dp))
            Text("The group voted to eliminate $eliminatedName.", color = ink, lineHeight = 23.sp,
                textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(18.dp))
            GlassPanel(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), opacity = .8f,
                tint = if (result.outcome == RoundOutcome.CIVILIANS_WIN) Color(0xFF86DFA8) else Color(0xFFF69C9F)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(status.uppercase(), color = ink.copy(alpha = .7f), fontSize = 12.sp,
                        letterSpacing = 1.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(8.dp))
                    Text(title, color = ink, fontSize = 26.sp, lineHeight = 30.sp,
                        fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(detail, color = ink, lineHeight = 23.sp, textAlign = TextAlign.Center)
                }
            }
            if (gameOver) {
                Spacer(Modifier.height(18.dp))
                Text("The secret word was", color = ink, fontWeight = FontWeight.Medium)
                Text(game.secretWord, color = ink, fontSize = 21.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(20.dp))
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ink, contentColor = Color.White)) {
                Text(if (gameOver) "Play Again" else "Start Next Round of Voting", fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center)
            }
        }
    }
}

