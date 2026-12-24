package com.locospanish.ai.voice

import android.content.Context
import com.locospanish.ai.R
import com.locospanish.ai.model.Settings
import com.locospanish.ai.realtime.SpokenRoastPolicy

/** Verified mistakes get the original complete laugh before the teacher replies. */
class RiposteLaughter(load:()->ByteArray) {
 constructor(context:Context):this({ context.resources.openRawResource(R.raw.mocking_laugh).use { it.readBytes() }.drop(44).toByteArray() })
 private val clip by lazy(load)
 private val errorOwners=mutableSetOf<String>()
 fun error(settings:Settings,owner:String?,verdict:String,help:Boolean):ByteArray? {
  if(owner.isNullOrBlank() || verdict!="ERROR" || help || !SpokenRoastPolicy.enabled(settings) || settings.personality.roast<80 || !errorOwners.add(owner)) return null
  return clip.copyOf()
 }
 fun reset() { errorOwners.clear() }
}
