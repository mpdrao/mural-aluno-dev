package br.edu.ifsp.ifsigard.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 2: Modelos de Dados (Entidades)
 * Arquivo: Usuario.kt
 * O que faz: Define como um usuario (Aluno, Professor, CAE ou Coordenacao)
 * e guardado no banco de dados do aparelho.
 * ============================================================================
 */
enum class PerfilUsuario {
    ALUNO,
    PROFESSOR,
    CAE,
    COORDENACAO
}

@Entity(tableName = "usuarios")
data class Usuario(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val nome: String,
    val email: String,
    val senha: String,
    val perfil: PerfilUsuario
) {
    /*
     * Funcao: isServidor
     * O que faz: Verifica se o usuario e um servidor (Professor, CAE ou
     * Coordenacao). Apenas servidores podem publicar avisos no mural.
     */
    fun isServidor(): Boolean = perfil != PerfilUsuario.ALUNO
}
