package com.practicum.golddigger.data.repository

import android.content.ContentResolver
import android.net.Uri
import com.practicum.golddigger.data.backup.BackupCodec
import com.practicum.golddigger.data.error.outcomeOf
import com.practicum.golddigger.domain.dispatcher.IoDispatcher
import com.practicum.golddigger.domain.model.Backup
import com.practicum.golddigger.domain.model.BackupLocation
import com.practicum.golddigger.domain.repository.BackupRepository
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.InputStream
import javax.inject.Inject

/** Reads and writes backup files picked through the Storage Access Framework. */
class BackupRepositoryImpl @Inject constructor(
    private val resolver: ContentResolver,
    @IoDispatcher private val io: CoroutineDispatcher,
) : BackupRepository {

    override suspend fun write(target: BackupLocation, backup: Backup): Outcome<Unit> = withContext(io) {
        val bytes = BackupCodec.encode(backup).toByteArray(Charsets.UTF_8)
        outcomeOf({ DomainError.Storage }) {
            // "wt" truncates, so a shorter backup never leaves the tail of an older one behind.
            val output = resolver.openOutputStream(Uri.parse(target.value), "wt")
                ?: throw FileNotFoundException(target.value)
            output.use { it.write(bytes) }
        }
    }

    override suspend fun read(source: BackupLocation): Outcome<Backup> = withContext(io) {
        val bytes = outcomeOf({ DomainError.UnreadableBackup }) {
            val input = resolver.openInputStream(Uri.parse(source.value))
                ?: throw FileNotFoundException(source.value)
            input.use { it.readAtMost(MAX_BACKUP_BYTES) }
        }
        when (bytes) {
            is Outcome.Failure -> bytes
            is Outcome.Success -> bytes.value
                ?.let { BackupCodec.decode(it.toString(Charsets.UTF_8)) }
                ?: Outcome.Failure(DomainError.InvalidBackup)
        }
    }

    /** Returns the whole stream, or null when it is longer than [limit] bytes. */
    private fun InputStream.readAtMost(limit: Int): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            val read = read(buffer)
            if (read < 0) return output.toByteArray()
            if (output.size() + read > limit) return null
            output.write(buffer, 0, read)
        }
    }

    private companion object {
        const val MAX_BACKUP_BYTES = 5 * 1024 * 1024
        const val BUFFER_BYTES = 8 * 1024
    }
}
