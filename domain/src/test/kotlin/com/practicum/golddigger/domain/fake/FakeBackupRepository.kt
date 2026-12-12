package com.practicum.golddigger.domain.fake

import com.practicum.golddigger.domain.model.Backup
import com.practicum.golddigger.domain.model.BackupLocation
import com.practicum.golddigger.domain.repository.BackupRepository
import com.practicum.golddigger.domain.result.Outcome

class FakeBackupRepository(
    var readResult: Outcome<Backup>? = null,
    var writeResult: Outcome<Unit> = Outcome.Success(Unit),
) : BackupRepository {

    val written = mutableListOf<Pair<BackupLocation, Backup>>()

    override suspend fun write(target: BackupLocation, backup: Backup): Outcome<Unit> {
        written += target to backup
        return writeResult
    }

    override suspend fun read(source: BackupLocation): Outcome<Backup> =
        checkNotNull(readResult) { "No backup set up for $source" }
}
