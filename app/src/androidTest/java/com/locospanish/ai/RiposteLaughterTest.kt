package com.locospanish.ai
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.locospanish.ai.model.Settings
import com.locospanish.ai.voice.RiposteLaughter
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RiposteLaughterTest {
 @Test fun everyVerifiedMistakeGetsTheCompleteOriginalLaughOnceBeforeAnyReply() {
  val laughter=RiposteLaughter(InstrumentationRegistry.getInstrumentation().targetContext)
  val first=laughter.error(Settings(),"first","ERROR",false)!!
  assertEquals(96000,first.size);assertTrue(first.any { it.toInt()!=0 })
  assertNull(laughter.error(Settings(),"first","ERROR",false))
  assertTrue(first.contentEquals(laughter.error(Settings(),"second","ERROR",false)!!))
  assertNull(laughter.error(Settings(),"good","CORRECT",false))
  assertNull(laughter.error(Settings(),"uncertain","UNCERTAIN",false))
  assertNull(laughter.error(Settings(),"help","ERROR",true))
  assertNull(laughter.error(Settings(personality=Settings().personality.copy(roastMode=false)),"off","ERROR",false))
  laughter.reset();assertNotNull(laughter.error(Settings(),"first","ERROR",false))
 }
}
