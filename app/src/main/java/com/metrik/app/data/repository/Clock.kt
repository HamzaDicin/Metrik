package com.metrik.app.data.repository

import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Time and id source, replaceable in tests. */
interface IdClock {
    fun now(): Long
    fun newUuid(): String
}

@Singleton
class SystemIdClock @Inject constructor() : IdClock {
    override fun now(): Long = System.currentTimeMillis()
    override fun newUuid(): String = UUID.randomUUID().toString()
}
