@file:JvmName("LocoAppKt")
package com.locospanish.ai.ui
import androidx.compose.runtime.Composable
class LocoViewModel : androidx.lifecycle.ViewModel() { fun retry() {}; fun mute() {}; fun editPersonality() {}; fun help(text: String) {} }
@Composable fun LocoApp(vm: LocoViewModel) {}
