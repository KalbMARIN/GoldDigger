package com.practicum.golddigger.domain.usecase

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

val testClock: Clock = Clock.fixed(Instant.parse("2026-12-04T10:00:00Z"), ZoneOffset.UTC)
