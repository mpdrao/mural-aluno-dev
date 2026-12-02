package br.edu.ifsp.ifsigard.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import br.edu.ifsp.ifsigard.data.entity.Aviso
import kotlinx.coroutines.flow.Flow

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 3: Acesso aos Dados (DAOs)
 * Arquivo: AvisoDao.kt
 * O que faz: Contem os comandos para listar, buscar, cadastrar, atualizar e
 * apagar avisos no banco de dados local.
 * ============================================================================
 */
@Dao
interface AvisoDao {
    /* Retorna a lista de avisos sempre atualizada, ordenada por data e hora. */
    @Query("SELECT * FROM avisos ORDER BY data ASC, horaInicio ASC")
    fun getAllFlow(): Flow<List<Aviso>>

    /* Retorna todos os avisos salvos em uma lista simples. */
    @Query("SELECT * FROM avisos ORDER BY data ASC, horaInicio ASC")
    suspend fun getAllList(): List<Aviso>

    /* Busca um unico aviso pelo seu numero de identificacao (id). */
    @Query("SELECT * FROM avisos WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): Aviso?

    /* Salva um novo aviso no banco e devolve o id gerado. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(aviso: Aviso): Long

    /* Salva varios avisos de uma vez (usado na carga inicial de exemplo). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(avisos: List<Aviso>)

    /* Atualiza os dados de um aviso ja existente. */
    @Update
    suspend fun update(aviso: Aviso)

    /* Remove um aviso do banco de dados. */
    @Delete
    suspend fun delete(aviso: Aviso)

    /* Conta quantos avisos existem cadastrados no banco. */
    @Query("SELECT COUNT(*) FROM avisos")
    suspend fun count(): Int
}
