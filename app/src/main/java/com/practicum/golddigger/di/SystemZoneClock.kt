package com.practicum.golddigger.di

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class SystemZoneClock : Clock() {

    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now()
}
