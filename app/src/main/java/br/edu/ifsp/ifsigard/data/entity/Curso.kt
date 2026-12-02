package br.edu.ifsp.ifsigard.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 2: Modelos de Dados (Entidades)
 * Arquivo: Curso.kt
 * O que faz: Representa um curso do campus (por exemplo, BCC, ADS ou Tecnico)
 * armazenado no banco local.
 * ============================================================================
 */
@Entity(tableName = "cursos")
data class Curso(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val nome: String,
    val sigla: String
)
