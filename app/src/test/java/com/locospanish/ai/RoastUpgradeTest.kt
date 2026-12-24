package com.locospanish.ai

import com.locospanish.ai.data.LocalRepository
import com.locospanish.ai.model.*
import com.locospanish.ai.personality.PersonalityEngine
import com.locospanish.ai.realtime.*
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.core.okio.OkioStorage
import kotlinx.coroutines.*
import okio.FileSystem
import okio.Path.Companion.toPath
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class RoastUpgradeTest {
    @Test fun upgradeSnapshotsOldCharacterAndDoesNotResetAgain() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val repo = LocalRepository(PreferenceDataStoreFactory.create(
                storage = OkioStorage(FileSystem.SYSTEM, PreferencesSerializer,
                    producePath = { Files.createTempFile("roast-upgrade", ".pb").toString().toPath() }), scope = scope))
            val old = Settings(level = Level.B2, voice = "Puck", speed = 1.1f, autoCorrection = false,
                personality = PersonalityEngine.preset(Preset.FRIEND), legacyBehavior = true,
                onboardingDone = true, freeTierConfirmed = true)
            val raw = repo.encodeSettings(old).replace(",\"roastStyleRevision\":6", "")
            val fresh = repo.decodeSettings(raw)
            assertEquals(PreviousBehavior(old.personality, false, true), fresh.previousBehavior)
            assertEquals(old.personality.copy(sarcasm=100,cheek=100,roast=100,profanity=Profanity.STRONG,roastMode=true), fresh.personality)
            assertFalse(fresh.legacyBehavior)
            assertEquals(old.level, fresh.level)
            assertEquals(old.voice, fresh.voice)
            assertTrue(fresh.onboardingDone); assertTrue(fresh.freeTierConfirmed)
            val changed = fresh.copy(personality = PersonalityEngine.preset(Preset.TEACHER), previousVersionMode = true)
            assertEquals(changed, repo.decodeSettings(repo.encodeSettings(changed)))
        } finally { scope.cancel() }
    }
    @Test fun settingsFrom26SurviveTheUpdate() {
        val repo = LocalRepository(PreferenceDataStoreFactory.create(storage = OkioStorage(FileSystem.SYSTEM, PreferencesSerializer,
            producePath = { Files.createTempFile("from26", ".pb").toString().toPath() }), scope = CoroutineScope(Dispatchers.IO)))
        val mine = Settings(level = Level.A2, personality = PersonalityEngine.preset(Preset.FRIEND), tiktokStyle = false, roastStyleRevision = 5, onboardingDone = true)
        assertEquals(mine, repo.decodeSettings(repo.encodeSettings(mine)))
    }
}
