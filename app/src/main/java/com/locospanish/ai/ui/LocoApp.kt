package com.locospanish.ai.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.net.toUri
import android.provider.Settings as AndroidSettings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.locospanish.ai.MainActivity
import com.locospanish.ai.model.*
import com.locospanish.ai.personality.PersonalityEngine
import com.locospanish.ai.realtime.GeminiProtocol
import com.locospanish.ai.repository.ProgressCalculator
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Accent = Color(0xFFFF4A38)
private val Soft = Color(0xFFFFA090)
private val Amber = Color(0xFFFFC46B)
private val Ink = Color(0xFF080202)
private val Muted = Color(0xFFD6BAB4)
private val Panel = Color(0xE61C0A09)
private val PanelStrong = Color(0xFF160808)
private val Hairline = Color(0x55FF5A48)

@Composable fun LocoApp(vm: LocoViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val library by vm.library.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val editingPersonality by vm.editingPersonality.collectAsStateWithLifecycle()
    val ready by vm.loaded.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val seconds by vm.seconds.collectAsStateWithLifecycle()
    val scenario by vm.selected.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf("Start") }
    val pageScroll = rememberScrollState()
    LaunchedEffect(page, active, editingPersonality, settings.onboardingDone) { pageScroll.scrollTo(0) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var endDialog by remember { mutableStateOf(false) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val granted = result.values.all { it }
        permissionDenied = !granted
        if (granted) vm.start()
    }
    fun begin() {
        val required = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && settings.audioRoute == AudioRoutePreference.BLUETOOTH) add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        val missing = required.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) vm.start() else permissions.launch(missing.toTypedArray())
    }
    BackHandler(active) { if (editingPersonality) vm.resumeAfterPersonality() else endDialog = true }
    DisposableEffect(active) {
        val window = (context as? MainActivity)?.window
        if (active) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    LocoTheme(colorScheme = darkColorScheme(primary = Accent, onPrimary = Ink, background = Ink,
        onBackground = Color(0xFFFFF4F0), surface = PanelStrong, surfaceVariant = Panel, onSurface = Color(0xFFFFF4F0), secondary = Amber,
        outline = Hairline, error = Color(0xFFFF746C))) {
        Box(Modifier.fillMaxSize().background(Ink)) {
        Backdrop()
        Scaffold(containerColor = Color.Transparent, contentColor = Color(0xFFFFF4F0), bottomBar = {
            if (!active && settings.onboardingDone) NavigationBar(containerColor = PanelStrong.copy(alpha = .96f), tonalElevation = 0.dp) {
                listOf("Start" to "◉", "Scenariusze" to "▤", "Osobowość" to "✦", "Postępy" to "↗", "Ustawienia" to "⚙").forEach { (name, icon) ->
                    NavigationBarItem(selected = page == name, onClick = { page = name }, icon = { Text(icon, fontSize = 22.sp) },
                        label = { Text(name, fontSize = 10.sp, maxLines = 1) })
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(pageScroll).padding(horizontal = 22.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)) {
                if (!ready) { CircularProgressIndicator(); Text(notice.ifBlank { "Wczytuję Twoje ustawienia…" }); return@Column }
                if (!settings.onboardingDone) {
                    Header("¡HOLA!", "Zacznij od rozmowy.")
                    UltronOrb(VoicePhase.LISTENING, 230.dp)
                    Text("Hiszpański od zera. Po Twojemu.", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("Możesz mówić po polsku. LOCO podpowie zdanie po hiszpańsku i pomoże Ci je przećwiczyć.", color = Muted)
                    InfoCard("Głos generowany przez AI", "Rozmawiasz przez internet z Gemini. Użyj klucza z projektu Free Tier bez płatnych rozliczeń. Darmowy limit ustala Google. Audio i krótkie notatki z nauki trafiają do Google; historia zapisuje się na telefonie. Bez komputera i bez abonamentu API.")
                    Text("Rozmowa działa na otwartym ekranie aplikacji. Wyjście do innej aplikacji kończy sesję. Roast jest opcjonalny i możesz go wyłączyć.", color = Muted)
                    Button(onClick = { vm.update(settings.copy(onboardingDone = true)); page = "Ustawienia" }, modifier = Modifier.fillMaxWidth()) { Text("SKONFIGURUJ I ZACZNIJ") }
                } else {
                    if (notice.isNotBlank()) InfoCard("Informacja", notice)
                    if (permissionDenied) {
                        InfoCard("Potrzebny mikrofon", "Bez zgody na mikrofon rozmowa nie wystartuje. Włącz uprawnienie w ustawieniach telefonu.")
                        OutlinedButton(onClick = { context.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())) }) { Text("Uprawnienia aplikacji") }
                    }
                    if (active && editingPersonality) {
                        Button(onClick = vm::resumeAfterPersonality, modifier = Modifier.fillMaxWidth()) { Text("ZASTOSUJ I WRÓĆ DO ROZMOWY") }
                        Text("Rozmowa i mikrofon są wstrzymane. Zmiany zapisują się automatycznie. Po powrocie połączymy się ponownie z nowym charakterem i zachowamy historię.", color = Muted)
                        PersonalityScreen(settings, vm)
                        Button(onClick = vm::resumeAfterPersonality, modifier = Modifier.fillMaxWidth()) { Text("ZASTOSUJ I WRÓĆ DO ROZMOWY") }
                    }
                    else if (active) LiveScreen(vm, seconds, Scenarios.get(scenario).title) { endDialog = true }
                    else when (page) {
                        "Start" -> HomeScreen(settings, library, vm, scenario, { vm.selected.value = it }, { begin() }, { page = "Osobowość" })
                        "Scenariusze" -> ScenarioScreen(scenario) { vm.selected.value = it; page = "Start" }
                        "Osobowość" -> PersonalityScreen(settings, vm)
                        "Postępy" -> ProgressScreen(library,vm)
                        else -> SettingsScreen(settings, vm)
                    }
                }
            }
        }
        if (endDialog) AlertDialog(onDismissRequest = { endDialog = false }, title = { Text("Zakończyć rozmowę?") },
            text = { Text("Uciekasz? Dobra. Zapiszemy czas, transkrypcję i obserwacje nauczyciela.") },
            confirmButton = { TextButton(onClick = { endDialog = false; vm.finish() }) { Text("Zakończ") } },
            dismissButton = { TextButton(onClick = { endDialog = false }) { Text("Rozmawiaj dalej") } })
        }
    }
}
@Composable private fun Backdrop() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF070101), Color(0xFF160605), Color(0xFF080202))))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x33E03020), Color(0x14901810), Color.Transparent),
                center = Offset(size.width * .5f, size.height * .28f),
                radius = size.width * .85f
            ),
            center = Offset(size.width * .5f, size.height * .28f), radius = size.width * .85f
        )
        drawLine(Amber.copy(alpha = .55f), Offset(1f, 0f), Offset(1f, size.height), 2f)
        drawLine(Amber.copy(alpha = .55f), Offset(size.width - 1f, 0f), Offset(size.width - 1f, size.height), 2f)
    }
}
@Composable private fun Header(kicker: String, title: String) {
    Text(kicker, color = Accent, letterSpacing = 3.5.sp, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Text(title, style = MaterialTheme.typography.headlineLarge, color = Color(0xFFFFF4F0), fontWeight = FontWeight.Bold)
}
@Composable private fun InfoCard(title: String, body: String) {
    Surface(color = Panel, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, Hairline), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, color = Soft, fontWeight = FontWeight.SemiBold); Text(body, color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
private fun duration(seconds: Long) = "%02d:%02d".format(seconds / 60, seconds % 60)
@Composable private fun HomeScreen(settings: Settings, library: Library, vm:LocoViewModel, selected: String, select: (String) -> Unit, start: () -> Unit, personality: () -> Unit) {
    val progress by vm.progress.collectAsStateWithLifecycle()
    Header("LOCO / SPANISH AI", "Hiszpański bez litości.\nPolski bez cenzury.")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(onClick = {}, label = { Text("${settings.level} • Twój poziom") })
        AssistChip(onClick = {}, label = { Text("${progress.streak} dni z rzędu") })
    }
    PersonalityCard(settings.forDialog().personality, personality)
    if(settings.tiktokStyle && !settings.previousVersionMode) InfoCard("STYL Z FILMIKÓW: WŁĄCZONY", "Szyderczy nauczyciel • roast 100 • mocne przekleństwa")
    Surface(color = Panel, shape = RoundedCornerShape(28.dp), border = BorderStroke(1.dp, Hairline)) {
        Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("TWOJA NASTĘPNA RUNDA", fontSize = 11.sp, letterSpacing = 2.sp, color = Muted)
            Text(Scenarios.get(selected).title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(Scenarios.get(selected).goal, color = Muted)
            Text("Ty próbujesz, LOCO się załamuje, poprawia i każe jeszcze raz. Nie znasz słowa? Zapytaj po polsku. I tak ma z ciebie ubaw.", color = Accent)
            Button(onClick = start, modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp), shape = RoundedCornerShape(16.dp)) { Text("ROZPOCZNIJ ROZMOWĘ", fontWeight = FontWeight.Bold) }
        }
    }
    Text("Dziś: ${duration(progress.todaySeconds)} rozmowy", style = MaterialTheme.typography.titleLarge)
    Text("Wybierz kierunek", fontWeight = FontWeight.Bold)
    Choices(listOf("free" to "Luźna rozmowa", "maintenance" to "Praca", "restaurant" to "Restauracja", "daily" to "Codzienna rozmowa"), selected, select)
    InfoCard("Ostatnia sesja", library.sessions.lastOrNull()?.let { "${Scenarios.get(it.scenarioId).title} • ${duration(it.durationSeconds)}" } ?: "Zero rozmów. Hiszpański sam ci do głowy nie wejdzie.")
    InfoCard("Ostatnio ćwiczone słowa", library.sessions.asReversed().asSequence().flatMap { it.learning.asSequence() }.filter { it.kind == "word" }.map { it.term }.distinct().take(6).joinToString(" • ").ifBlank { "Pusto. Papuga ma na start trzy." })
}
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Choices(items: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (id, label) -> FilterChip(selected = id == selected, onClick = { onSelect(id) }, label = { Text(label) }) }
    }
}
@Composable private fun ScenarioScreen(selected: String, select: (String) -> Unit) {
    Header("18 SYTUACJI", "Hiszpański do życia.")
    Text("Poziom przy scenariuszu to sugerowana trudność. LOCO dopasuje zadania do Twojego poziomu.", color = Muted)
    Scenarios.all.forEach { scenario ->
        Surface(onClick = { select(scenario.id) }, color = if (selected == scenario.id) Color(0xFF43140F) else Panel,
            border = BorderStroke(1.dp, if (selected == scenario.id) Accent.copy(alpha = .65f) else Hairline), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${scenario.title}  /  ${scenario.level}", fontWeight = FontWeight.SemiBold)
                Text(scenario.goal, color = Muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
@Composable private fun PersonalityCard(p: Personality, edit: () -> Unit) {
    Surface(color = Panel, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, Hairline), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("CHARAKTER LOCO • ${p.preset.label}", fontWeight = FontWeight.Bold, color = Accent)
            Text("Roast: ${if(p.roastMode) "${p.roast}/100" else "wyłączony"} • Przekleństwa: ${p.profanity.label}")
            Text("Sarkazm ${p.sarcasm} • Bezczelność ${p.cheek} • Korekta ${p.correction}", color = Muted, fontSize = 12.sp)
            OutlinedButton(onClick = edit, modifier = Modifier.fillMaxWidth()) { Text("ZMIEŃ CHARAKTER I PRZEKLEŃSTWA") }
        }
    }
}
@Composable private fun PersonalityScreen(settings: Settings, vm: LocoViewModel) {
    val p = settings.personality
    val sample by vm.sample.collectAsStateWithLifecycle()
    val sampling by vm.sampling.collectAsStateWithLifecycle()
    fun change(transform: (Personality) -> Personality) = vm.changePersonality(transform)
    Header("TWÓJ NAUCZYCIEL", "Ustaw charakter.")
    Toggle("Styl z filmików: szyderczy roast", settings.tiktokStyle && !settings.previousVersionMode) { vm.setFilmStyle(it) }
    Text("Włączenie ustawia mocne docinki i przekleństwa. Profil, korekta i pozostałe suwaki pozostają niezależne; możesz je potem dostosować bez wyłączania trybu.", color = Muted)
    Text("Każdy poziom wybierasz osobno. Zmiany zapisują się automatycznie. Gotowy profil ustawia wszystkie suwaki; potem możesz je dostosować.", color = Muted)
    Choices(Preset.entries.map { it.name to it.label }, p.preset.name) {
        vm.selectPersonality(Preset.valueOf(it))
    }
    Toggle("Roast: docinki i wyśmiewanie błędów", p.roastMode) { vm.setRoast(it) }

    Text("Przekleństwa", fontWeight = FontWeight.Bold)
    Choices(Profanity.entries.map { it.name to it.label }, p.profanity.name) { val value=Profanity.valueOf(it); change { current -> current.copy(profanity = value) } }
    Text(when(p.profanity) { Profanity.OFF -> "Bez przekleństw, nawet przy mocnym roaście."; Profanity.LIGHT -> "Lekkie przekleństwa, np. cholera."; Profanity.STRONG -> "Mocne słowa bez cenzury, np. kurwa. Nie włączają samego roastu." }, color = Muted)
    IntSlider("Sarkazm", p.sarcasm) { val value=it; change { current -> current.copy(sarcasm = value) } }
    Text("0: bez ironii • 100: cięte riposty i ironiczne porównania", color = Muted, fontSize = 12.sp)
    IntSlider("Bezczelność / złośliwość", p.cheek) { val value=it; change { current -> current.copy(cheek = value) } }
    Text("0: uprzejmie • 100: pyskato, zadziornie i bez owijania", color = Muted, fontSize = 12.sp)
    IntSlider("Intensywność roastowania", p.roast, p.roastMode) { val value=it; change { current -> current.copy(roast = value) } }
    Text(if(p.roastMode) "0: bez docinek • 100: ostry komediowy roast i wyśmiewanie wpadek" else "Roast jest wyłączony. Włącz przełącznik powyżej, aby używać tego suwaka.", color = Muted, fontSize = 12.sp)
    Toggle("Automatyczna korekta", settings.autoCorrection) { vm.setAutoCorrection(it) }
    IntSlider("Intensywność korekty", p.correction) { val value=it; change { current -> current.copy(correction = value) } }
    Text(if(settings.autoCorrection) "0: tylko na prośbę • 100: także drobne błędy, po jednym naraz" else "Automatyczna korekta jest wyłączona w Ustawieniach. LOCO poprawia tylko na prośbę.", color = Muted, fontSize = 12.sp)
    if (p.preset == Preset.CUSTOM) OutlinedTextField(value = p.customPrompt, onValueChange = { val value=it.take(2000); change { current -> current.copy(customPrompt = value) } },
        label = { Text("CUSTOM PROMPT") }, supportingText = { Text("Preferencje stylu • ${p.customPrompt.length}/2000") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
    Text("Humor reaguje na rozmowę. Jeśli utkniesz, LOCO uprości zadanie. Intensywność docinek zmieniasz w ustawieniach charakteru.", color = Muted)
    Button(onClick = vm::preview, enabled = !sampling, modifier = Modifier.fillMaxWidth()) { Text(if(sampling) "GENERUJĘ…" else "TESTUJ OSOBOWOŚĆ") }
    Text("Próbka tekstowa Gemini dla błędu „Yo soy 31 años”, bez mikrofonu i zapisu postępu. Korzysta z darmowego limitu modelu Gemini 3.8 Flash.", color = Muted, fontSize = 12.sp)
    if(sample.isNotBlank()) InfoCard("Próbka reakcji",sample)
}
@Composable private fun IntSlider(label: String, value: Int, enabled: Boolean = true, change: (Int) -> Unit) {
    Column {
        Text("$label  $value/100", fontWeight = FontWeight.SemiBold)
        Text(if(enabled) PersonalityEngine.level(value) else "Nieaktywne", color = Muted, fontSize = 12.sp)
        Slider(value = value.toFloat(), onValueChange = { change(kotlin.math.round(it).toInt()) }, valueRange = 0f..100f, enabled = enabled)
    }
}
@Composable private fun Toggle(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f)); Switch(checked = checked, onCheckedChange = change) }
}
@Composable private fun SettingsScreen(s: Settings, vm: LocoViewModel) {
    var token by remember { mutableStateOf("") }
    val hasToken by vm.hasAccess.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    Header("PO TWOJEMU", "Ustawienia.")
    val versionContext=LocalContext.current
    val installedVersion=remember(versionContext) { versionContext.packageManager.getPackageInfo(versionContext.packageName,0).versionName.orEmpty() }
    Text("Wersja aplikacji: $installedVersion", color = Muted)
    Text("Język interfejsu: polski", color = Muted)
    Text("Poziom hiszpańskiego", fontWeight = FontWeight.Bold)
    Choices(Level.entries.map { it.name to it.name }, s.level.name) { val level = Level.valueOf(it); vm.update(s.copy(level = level, speed = level.pace.toFloat())) }
    Text(s.level.guidance, color = Muted)
    Text("Głos AI", fontWeight = FontWeight.Bold)
    Choices(GeminiProtocol.voices.map { it to it.replaceFirstChar { c -> c.uppercase() } }, s.voice) { vm.update(s.copy(voice = it)) }
    Text("Preferowane tempo głosu: ${"%.2f".format(s.speed)}×")
    Slider(value = s.speed, onValueChange = { vm.update(s.copy(speed = it)) }, valueRange = .6f..1.3f)
    Toggle("Automatyczna korekta", s.autoCorrection) { vm.update(s.copy(autoCorrection = it)) }
    Text("Osobowość: ${s.personality.preset.label}. Zmień ją w zakładce Osobowość.", color = Muted)
    Text("Mikrofon i dźwięk rozmowy", fontWeight = FontWeight.Bold)
    Choices(AudioRoutePreference.entries.map { it.name to it.label }, s.audioRoute.name) { vm.update(s.copy(audioRoute = AudioRoutePreference.valueOf(it))) }
    Text("Automatycznie wybiera podłączone słuchawki. Opcja Bluetooth wymusza mikrofon i dźwięk w słuchawkach; jeśli nie są połączone, aplikacja użyje telefonu.", color = Muted)
    Toggle("Poprzedni styl rozmowy (tryb zgodności)", s.previousVersionMode) { vm.update(s.copy(previousVersionMode = it, tiktokStyle = false)) }
    Text(if (s.previousVersionMode) "Włączony poprzedni styl i zapisany charakter. Wyłącz, aby korzystać z nowych docinków." else "Działa nowy styl docinków. Przełącznik włącza dawny styl rozmowy, bez pytań na ekranie i bez odpytywania.", color = Muted)
    HorizontalDivider()
    Text("Gemini • własna aplikacja", style = MaterialTheme.typography.titleLarge)
    Text("Model: "+GeminiProtocol.MODEL+". Łączy się z Google przez internet. Abonament Gemini Pro nie jest potrzebny.", color = Muted)
    val context = LocalContext.current
    OutlinedButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, "https://aistudio.google.com/api-keys".toUri())) }) { Text("OTWÓRZ GOOGLE AI STUDIO") }
    Text("1. Utwórz klucz w projekcie oznaczonym Free Tier. Nie włączaj rozliczeń.\n2. Wklej klucz poniżej i zapisz.\n3. Potwierdź plan projektu, potem rozpocznij rozmowę.", color = Muted)
    OutlinedTextField(value = token, onValueChange = { token = it.trim() }, label = { Text("Klucz Gemini API") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
    Button(onClick = { vm.saveAccess(token); token = "" }, enabled = token.isNotBlank()) { Text("Zapisz klucz Gemini") }
    Text(if (hasToken) "Klucz zapisany w szyfrowanym magazynie telefonu." else "Klucz nie został jeszcze zapisany.", color = Muted)
    if (hasToken) {
        Toggle("Sprawdziłem: projekt ma Free Tier i wyłączone płatności", s.freeTierConfirmed) { vm.update(s.copy(freeTierConfirmed = it)) }
        TextButton(onClick = { vm.saveAccess("") }) { Text("Usuń klucz") }
    }
    InfoCard("Darmowy limit", "Limit zależy od projektu i dostępności Google. Po jego wyczerpaniu rozmowa zostanie zatrzymana. Aplikacja nie włącza płatności, ale nie potrafi sprawdzić planu Twojego klucza. Klucz projektu z płatnymi rozliczeniami może powodować opłaty.")
    HorizontalDivider()
    InfoCard("Prywatność", "Audio i kontekst rozmowy trafiają do Google. W darmowym API treści mogą być używane do ulepszania usług Google, zgodnie z warunkami właściwymi dla Twojego regionu. Telefon zapisuje transkrypcje i postępy, bez nagrań. Usunięcie historii tutaj nie usuwa danych po stronie Google.")
    OutlinedButton(onClick = { confirmDelete = true }) { Text("Usuń całą lokalną historię") }
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Usunąć historię?") }, text = { Text("Usuniemy sesje, słowa, błędy i statystyki z tego telefonu. Ustawienia pozostaną.") },
        confirmButton = { TextButton(onClick = { vm.deleteHistory(); confirmDelete = false }) { Text("Usuń") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Anuluj") } })
}
@Composable private fun ProgressScreen(library: Library,vm:LocoViewModel) {
    val p by vm.progress.collectAsStateWithLifecycle()
    var visibleSessions by rememberSaveable { mutableIntStateOf(30) }
    var expanded by rememberSaveable { mutableStateOf("") }
    Header("KAŻDA ROZMOWA SIĘ LICZY", "Twoje postępy.")
    if (p.sessions == 0) { InfoCard("Statystyki: rozpacz", "Nie ma czego liczyć. Odbądź choć jedną rozmowę, to zobaczysz tu czas nauki, słowa i pełną listę swoich zbrodni na gramatyce."); return }
    InfoCard("${duration(p.seconds)} rozmowy", "${p.sessions} sesji • ${p.streak} dni z rzędu • ${p.repetitions} powtórek • ${p.practiceTurns} wypowiedzi")
    InfoCard("Poznane / przećwiczone słowa (${p.words.size})", p.words.joinToString(" • ").ifBlank { "Brak słów. Dosłownie." })
    InfoCard("Już znasz, bez ciągłego odpytywania (${p.masteredWords.size})",p.masteredWords.joinToString(" • ").ifBlank { "Słowa pojawią się tutaj po potwierdzonym poprawnym użyciu." })
    Text("Obserwacje AI mogą być niedokładne. Poziom zmieniasz samodzielnie w Ustawieniach.", color = Muted, fontSize = 12.sp)
    InfoCard("Najczęstsze błędy", p.errors.groupingBy { it.term }.eachCount().toList().sortedByDescending { it.second }.take(6)
        .joinToString("\n") { "${it.first}: ${it.second}×" }.ifBlank { "Brak błędów. Albo jesteś geniuszem, albo jeszcze nic nie powiedziałeś." })
    InfoCard("Najtrudniejsze słowa", p.difficult.take(8).joinToString("\n") { "${it.first}: ${it.second}×" }.ifBlank { "Na razie nic cię nie pokonało. Daj temu chwilę." })
    InfoCard("Ukończone scenariusze (${p.completed.size}/18)", p.completed.joinToString(" • ") { Scenarios.get(it).title }.ifBlank { "Zero ukończonych. Nauczyciel czeka i zdążył już osiwieć." })
    Text("Ostatnie błędy", style = MaterialTheme.typography.titleLarge)
    p.errors.takeLast(5).asReversed().forEach { InfoCard("${it.term} → ${it.correction}", "${it.explanation}\nDowód: ${it.evidence}") }
    Text("Historia sesji", style = MaterialTheme.typography.titleLarge)
    library.sessions.asReversed().take(visibleSessions).forEach { session ->
        val date = Instant.ofEpochMilli(session.startedAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
        OutlinedButton(onClick = { expanded = if (expanded == session.id) "" else session.id }, modifier = Modifier.fillMaxWidth()) {
            Text("$date • ${Scenarios.get(session.scenarioId).title}\n${duration(session.durationSeconds)} • ${session.level}")
        }
        if (expanded == session.id) session.transcript.forEach { InfoCard(if (it.role == "user") "Ty" else "LOCO", it.text) }
    }
    if(library.sessions.size > visibleSessions) OutlinedButton(onClick = { visibleSessions += 30 }) { Text("Pokaż wcześniejsze sesje") }
}
