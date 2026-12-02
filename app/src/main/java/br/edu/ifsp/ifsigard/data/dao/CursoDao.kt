package br.edu.ifsp.ifsigard.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import br.edu.ifsp.ifsigard.data.entity.Curso
import kotlinx.coroutines.flow.Flow

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 3: Acesso aos Dados (DAOs)
 * Arquivo: CursoDao.kt
 * O que faz: Lista e cadastra os cursos no banco de dados local.
 * ============================================================================
 */
@Dao
interface CursoDao {
    /* Lista todos os cursos em ordem alfabetica. */
    @Query("SELECT * FROM cursos ORDER BY nome ASC")
    fun getAll(): Flow<List<Curso>>

    /* Salva a lista inicial de cursos (BCC, ADS e Tecnico). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(cursos: List<Curso>)

    /* Conta quantos cursos existem no banco. */
    @Query("SELECT COUNT(*) FROM cursos")
    suspend fun count(): Int
}
