package br.edu.ifsp.ifsigard.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import br.edu.ifsp.ifsigard.data.entity.AppMetadata

@Dao
interface AppMetadataDao {
    @Query("SELECT valor FROM app_metadata WHERE chave = :chave LIMIT 1")
    suspend fun getValue(chave: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setValue(metadata: AppMetadata)
}
