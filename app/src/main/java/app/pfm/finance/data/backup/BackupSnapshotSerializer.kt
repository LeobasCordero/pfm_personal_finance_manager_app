package app.pfm.finance.data.backup

import app.pfm.finance.domain.model.BACKUP_SCHEMA_VERSION
import app.pfm.finance.domain.model.BackupSnapshot
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

@Singleton
class BackupSnapshotSerializer @Inject constructor(
    private val json: Json,
) {
    fun encode(snapshot: BackupSnapshot): String =
        json.encodeToString(BackupSnapshotDto.serializer(), snapshot.toDto())

    fun decode(payload: String): BackupSnapshot? = runCatching {
        val dto = json.decodeFromString(BackupSnapshotDto.serializer(), payload)
        require(dto.schemaVersion == BACKUP_SCHEMA_VERSION)
        dto.toDomain()
    }.getOrNull()
}
