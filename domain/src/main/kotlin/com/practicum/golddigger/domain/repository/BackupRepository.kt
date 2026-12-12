package com.practicum.golddigger.domain.repository

import com.practicum.golddigger.domain.model.Backup
import com.practicum.golddigger.domain.model.BackupLocation
import com.practicum.golddigger.domain.result.Outcome

interface BackupRepository {
    suspend fun write(target: BackupLocation, backup: Backup): Outcome<Unit>
    suspend fun read(source: BackupLocation): Outcome<Backup>
}
