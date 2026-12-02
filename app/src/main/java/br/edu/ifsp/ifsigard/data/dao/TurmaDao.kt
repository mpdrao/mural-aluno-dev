package br.edu.ifsp.ifsigard.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import br.edu.ifsp.ifsigard.data.entity.Turma
import kotlinx.coroutines.flow.Flow

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 3: Acesso aos Dados (DAOs)
 * Arquivo: TurmaDao.kt
 * O que faz: Busca e cadastra as turmas usadas nos filtros e no formulario.
 * ============================================================================
 */
@Dao
interface TurmaDao {
    /* Mantem a lista de turmas sempre atualizada para as telas. */
    @Query("SELECT * FROM turmas ORDER BY nome ASC")
    fun getAll(): Flow<List<Turma>>

    /* Retorna todas as turmas em ordem alfabetica. */
    @Query("SELECT * FROM turmas ORDER BY nome ASC")
    suspend fun getAllList(): List<Turma>

    /* Busca uma turma pelo seu id. */
    @Query("SELECT * FROM turmas WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): Turma?

    /* Insere as turmas iniciais na primeira abertura do aplicativo. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(turmas: List<Turma>)

    /* Conta quantas turmas existem cadastradas. */
    @Query("SELECT COUNT(*) FROM turmas")
    suspend fun count(): Int
}
