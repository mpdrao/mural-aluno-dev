package br.edu.ifsp.ifsigard.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import br.edu.ifsp.ifsigard.data.entity.Usuario

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 3: Acesso aos Dados (DAOs)
 * Arquivo: UsuarioDao.kt
 * O que faz: Realiza a busca e o cadastro de usuarios para conferir o login.
 * ============================================================================
 */
@Dao
interface UsuarioDao {
    /* Procura um usuario pelo e-mail institucional informado no login. */
    @Query("SELECT * FROM usuarios WHERE email = :email LIMIT 1")
    suspend fun findByEmail(email: String): Usuario?

    /* Procura um usuario pelo seu codigo identificador (id). */
    @Query("SELECT * FROM usuarios WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): Usuario?

    /* Cadastra um usuario no banco. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(usuario: Usuario): Long

    /* Cadastra a lista inicial de usuarios de demonstracao. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(usuarios: List<Usuario>)

    /* Conta quantos usuarios estao salvos no banco. */
    @Query("SELECT COUNT(*) FROM usuarios")
    suspend fun count(): Int
}
