package com.locospanish.ai.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.locospanish.ai.model.*
import com.locospanish.ai.realtime.GeminiProtocol
import com.locospanish.ai.tutor.*

private val White = Color(0xFFFFF4F0)
private val Soft = Color(0xFFD6BAB4)
private val Red = Color(0xFFFF5A48)
private val Amber = Color(0xFFFFC46B)
private val Card = Color(0xFF1C0A09)
private val Line = Color(0xFF5A221D)

private fun status(state: VoiceState): String = when {
    state.muted -> "Mikrofon wyłączony"
    state.phase == VoicePhase.LISTENING -> "Słucham, mów"
    state.phase == VoicePhase.THINKING -> "Myślę"
    state.phase == VoicePhase.SPEAKING -> "Loco mówi"
    state.phase == VoicePhase.ERROR -> "Brak połączenia"
    state.phase == VoicePhase.IDLE -> "Gotowy"
    else -> "Łączę"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun LiveScreen(vm: LocoViewModel, seconds: Long, title: String, end: () -> Unit) {
    val state by vm.voice.collectAsStateWithLifecycle()
    val board by LessonBoard.state.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("%02d:%02d".format(seconds / 60, seconds % 60), color = Soft, fontSize = 16.sp)
    }
    UltronOrb(state.phase, 190.dp)
    Text(status(state), Modifier.fillMaxWidth(), color = if (state.phase == VoicePhase.ERROR) Amber else White, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    if (state.phase == VoicePhase.ERROR) {
        Text(state.message, Modifier.fillMaxWidth(), color = White, fontSize = 15.sp, textAlign = TextAlign.Center)
        Button(vm::retry, Modifier.fillMaxWidth()) { Text("Spróbuj ponownie") }
    }
    board?.let { BoardCard(it, state.connected) }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Plain(if (state.muted) "Włącz mikrofon" else "Wycisz", true, Modifier.weight(1f), vm::mute)
        Button(end, Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8E1F16), contentColor = White)) { Text("Zakończ", fontSize = 15.sp) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Plain("Nie rozumiem", state.connected) { vm.help("Nie rozumiem. Wyjaśnij mi prosto po polsku, o co teraz pytasz, bez docinki.") }
        Plain("Łatwiej", state.connected) { vm.help(GeminiProtocol.APP + "Uczeń chce łatwiej. Od teraz prostsze i krótsze pytania. Pokaż przez ${GeminiProtocol.BOARD} łatwiejsze pytanie z tej samej sceny.") }
        Plain("Trudniej", state.connected) { vm.help(GeminiProtocol.APP + "Uczeń chce trudniej. Od teraz podnieś poziom o krok. Pokaż przez ${GeminiProtocol.BOARD} trudniejsze pytanie z tej samej sceny.") }
        if (board?.review.isNullOrBlank()) Plain("Odpytaj mnie", state.connected && board != null) { vm.review(true) }
        else Plain("Wróć do lekcji", state.connected) { vm.review(false) }
        Plain("Zmień temat", state.connected) { vm.help(GeminiProtocol.APP + "Uczeń chce zmienić temat. Zapytaj go po polsku, o czym chce rozmawiać, i ucz słów z tego tematu.") }
        Plain("Charakter", true, action = vm::editPersonality)
    }
    if (state.transcript.isNotEmpty()) Text("Rozmowa", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    state.transcript.takeLast(8).asReversed().forEach { t ->
        val me = t.role == "user"
        Column(Modifier.fillMaxWidth().background(if (me) Color(0xFF2B1A08) else Card, RoundedCornerShape(14.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (me) "Ty" else "Loco", color = if (me) Amber else Red, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(t.text.ifBlank { "…" }, color = White, fontSize = 16.sp, lineHeight = 22.sp)
        }
    }
    if (state.phase != VoicePhase.ERROR) Text(state.message, color = Soft, fontSize = 13.sp)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun BoardCard(b: Board, connected: Boolean) {
    var shown by remember(b.question, b.answer) { mutableStateOf(b.answerShown) }
    Column(Modifier.fillMaxWidth().background(Card, RoundedCornerShape(20.dp)).border(1.dp, Line, RoundedCornerShape(20.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (b.question.isNotBlank()) {
            Text(b.review.ifBlank { "Pytanie" }, color = Red, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(b.question, color = White, fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
            if (b.questionPl.isNotBlank()) Text(b.questionPl, color = Soft, fontSize = 16.sp)
            if (b.answer.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(if (b.review.isBlank()) "Możesz powiedzieć" else "Odpowiedź", color = Red, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                if (shown) {
                    Text(b.answer, color = Amber, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                    if (b.answerPl.isNotBlank()) Text(b.answerPl, color = Soft, fontSize = 16.sp)
                } else Plain(if (b.review.isBlank()) "Pokaż podpowiedź" else "Pokaż odpowiedź", true) { shown = true }
            }
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Przy odpytywaniu odsłuch zdradzałby odpowiedź, więc pojawia się dopiero po jej odsłonięciu.
                if (b.review.isBlank() || shown) {
                    Plain("Posłuchaj", connected) { LessonBoard.onListen?.invoke(false) }
                    Plain("Wolniej", connected) { LessonBoard.onListen?.invoke(true) }
                }
                Plain("Pomiń", connected) { LessonBoard.onSkip?.invoke() }
            }
            Spacer(Modifier.height(4.dp))
        }
        if (b.words.isNotEmpty()) Text("Słówka", color = Red, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        b.words.forEach { w ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text((if (w.done) "✓ " else "") + w.es, Modifier.weight(1f), color = if (w.done) Color(0xFF9BE08A) else White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(w.pl, Modifier.weight(1f), color = Soft, fontSize = 16.sp)
            }
        }
    }
}

@Composable private fun Plain(label: String, enabled: Boolean, modifier: Modifier = Modifier, action: () -> Unit) {
    OutlinedButton(action, modifier.heightIn(min = 48.dp), enabled, RoundedCornerShape(14.dp), border = BorderStroke(1.dp, if (enabled) Color(0xFF9A3D33) else Line),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = White, disabledContentColor = Color(0xFF9C837E))) { Text(label, fontSize = 15.sp) }
}

/** Motyw całej aplikacji: zaznaczone przyciski i menu w czerwieni zamiast domyślnej szarości. */
@Composable fun LocoTheme(colorScheme: ColorScheme = MaterialTheme.colorScheme, shapes: Shapes = MaterialTheme.shapes,
    typography: Typography = MaterialTheme.typography, content: @Composable () -> Unit) = MaterialTheme(
    colorScheme.copy(secondaryContainer = Color(0xFF8E1F18), onSecondaryContainer = Color.White, outline = Color(0xFFA8655C),
        outlineVariant = Color(0xFF7A3F38), surfaceVariant = Color(0xFF3A1512), onSurfaceVariant = Color(0xFFE6CBC6),
        surfaceContainerHighest = Color(0xFF3A1512), onSurface = Color(0xFFFFF4F0), onBackground = Color(0xFFFFF4F0)),
    shapes = shapes, typography = typography, content = content)
