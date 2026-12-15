package com.maketicket.logistics.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ManifestDao {
    @Query("SELECT * FROM manifests ORDER BY fechaSalida DESC, numeroManifiesto DESC")
    fun observeAll(): Flow<List<ManifestEntity>>

    @Query("SELECT * FROM manifests ORDER BY fechaSalida DESC, numeroManifiesto DESC")
    suspend fun getAll(): List<ManifestEntity>

    @Query("SELECT COUNT(*) FROM manifests")
    suspend fun count(): Int

    @Query("SELECT * FROM manifests WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ManifestEntity?

    @Query("SELECT * FROM manifest_items WHERE manifestId = :manifestId")
    suspend fun getItemsForManifest(manifestId: String): List<ManifestItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertManifests(manifests: List<ManifestEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertManifest(manifest: ManifestEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertManifestItems(items: List<ManifestItemEntity>)

    @Query("DELETE FROM manifest_items WHERE manifestId = :manifestId")
    suspend fun deleteItemsForManifest(manifestId: String)

    @Query("DELETE FROM manifest_items")
    suspend fun deleteAllItems()

    @Query("DELETE FROM manifests WHERE pendingSync = 0")
    suspend fun deleteSyncedManifests()

    @Query("DELETE FROM manifests")
    suspend fun deleteAllManifests()

    @Query("DELETE FROM manifests WHERE id = :id")
    suspend fun deleteManifestById(id: String)

    @Transaction
    suspend fun saveManifestWithItems(manifest: ManifestEntity, items: List<ManifestItemEntity>) {
        upsertManifest(manifest)
        deleteItemsForManifest(manifest.id)
        if (items.isNotEmpty()) {
            upsertManifestItems(items)
        }
    }
}

@Dao
interface InventoryDao {
    @Query("SELECT * FROM inventory_items ORDER BY tipo DESC, descripcion ASC")
    fun observeAll(): Flow<List<InventoryItemEntity>>

    @Query("SELECT * FROM inventory_items ORDER BY tipo DESC, descripcion ASC")
    suspend fun getAll(): List<InventoryItemEntity>

    @Query("SELECT COUNT(*) FROM inventory_items")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<InventoryItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: InventoryItemEntity)

    @Query("DELETE FROM inventory_items")
    suspend fun deleteAll()

    @Query(
        """
        SELECT * FROM inventory_items
        WHERE UPPER(serial) = UPPER(:code)
           OR UPPER(idSerial) = UPPER(:code)
           OR UPPER(id) = UPPER(:code)
        LIMIT 1
        """
    )
    suspend fun findByCode(code: String): InventoryItemEntity?

    @Query(
        """
        SELECT * FROM inventory_items
        WHERE (:tipo IS NULL OR tipo = :tipo)
          AND (
              idSerial LIKE '%' || :query || '%'
              OR serial LIKE '%' || :query || '%'
              OR descripcion LIKE '%' || :query || '%'
              OR material LIKE '%' || :query || '%'
          )
        ORDER BY descripcion ASC
        """
    )
    suspend fun search(query: String, tipo: String?): List<InventoryItemEntity>
}

@Dao
interface JornadaDao {
    @Query("SELECT * FROM jornadas ORDER BY fecha DESC, nombre ASC")
    fun observeAll(): Flow<List<JornadaEntity>>

    @Query("SELECT * FROM jornadas ORDER BY fecha DESC, nombre ASC")
    suspend fun getAll(): List<JornadaEntity>

    @Query("SELECT COUNT(*) FROM jornadas")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(jornadas: List<JornadaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(jornada: JornadaEntity)

    @Query("DELETE FROM jornadas WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM jornadas")
    suspend fun deleteAll()
}

@Dao
interface EmailHistoryDao {
    @Query("SELECT * FROM email_history ORDER BY lastUsedAt DESC LIMIT 15")
    fun observeRecentEmails(): Flow<List<EmailHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: EmailHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<EmailHistoryEntity>)

    @Query("SELECT COUNT(*) FROM email_history")
    suspend fun count(): Int
}

@Dao
interface PendingSyncDao {
    @Query("SELECT COUNT(*) FROM pending_sync_actions")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM pending_sync_actions ORDER BY createdAt ASC")
    suspend fun getAll(): List<PendingSyncActionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(action: PendingSyncActionEntity)

    @Query("DELETE FROM pending_sync_actions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM pending_sync_actions")
    suspend fun deleteAll()
}
