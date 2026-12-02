package br.edu.ifsp.ifsigard.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import br.edu.ifsp.ifsigard.data.entity.AppMetadata

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 3: Acesso aos Dados (DAOs)
 * Arquivo: AppMetadataDao.kt
 * O que faz: Le e grava chaves de controle do sistema (como saber se o seed
 * de avisos ja foi feito antes).
 * ============================================================================
 */
@Dao
interface AppMetadataDao {
    /* Le o valor salvo para uma configuracao do aplicativo. */
    @Query("SELECT valor FROM app_metadata WHERE chave = :chave LIMIT 1")
    suspend fun getValue(chave: String): String?

    /* Salva ou atualiza uma configuracao do aplicativo. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setValue(metadata: AppMetadata)
}
