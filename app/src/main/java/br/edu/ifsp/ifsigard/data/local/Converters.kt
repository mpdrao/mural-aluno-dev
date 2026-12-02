package br.edu.ifsp.ifsigard.data.local

import androidx.room.TypeConverter
import br.edu.ifsp.ifsigard.data.entity.PerfilUsuario
import br.edu.ifsp.ifsigard.data.entity.TipoAviso

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 4: Banco de Dados Local
 * Arquivo: Converters.kt
 * O que faz: Traduz os tipos de perfil e de aviso entre o formato do codigo
 * (Enum) e texto simples para poder guardar no banco SQLite.
 * ============================================================================
 */
class Converters {
    /* Converte o perfil do usuario em texto para salvar no banco. */
    @TypeConverter
    fun fromPerfilUsuario(perfil: PerfilUsuario?): String? = perfil?.name

    /* Converte o texto lido do banco de volta para o perfil do usuario. */
    @TypeConverter
    fun toPerfilUsuario(value: String?): PerfilUsuario? =
        value?.let { enumValueOf<PerfilUsuario>(it) }

    /* Converte o tipo do aviso em texto para salvar no banco. */
    @TypeConverter
    fun fromTipoAviso(tipo: TipoAviso?): String? = tipo?.name

    /* Converte o texto lido do banco de volta para o tipo do aviso. */
    @TypeConverter
    fun toTipoAviso(value: String?): TipoAviso? =
        value?.let { enumValueOf<TipoAviso>(it) }
}
