package br.edu.ifsp.ifsigard.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 2: Modelos de Dados (Entidades)
 * Arquivo: AppMetadata.kt
 * O que faz: Guarda marcacoes simples do sistema, como saber se os avisos
 * iniciais de exemplo ja foram criados na primeira abertura do app.
 * ============================================================================
 */
@Entity(tableName = "app_metadata")
data class AppMetadata(
    @PrimaryKey
    val chave: String,
    val valor: String
)
