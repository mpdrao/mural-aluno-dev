package br.edu.ifsp.ifsigard.util

import java.util.Locale

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 6: Validadores de Entrada
 * Arquivo: InputValidators.kt
 * O que faz: Centraliza a conferencia do e-mail institucional para que tanto
 * a tela de login quanto o banco usem exatamente a mesma regra.
 * ============================================================================
 */
object InputValidators {

    private val DOMINIOS_INSTITUCIONAIS = listOf("@aluno.ifsp.edu.br", "@ifsp.edu.br")

    /*
     * Funcao: validarEmailInstitucional
     * O que faz: Verifica se o e-mail foi digitado, se tem formato valido e se
     * termina com @aluno.ifsp.edu.br ou @ifsp.edu.br. Devolve a mensagem de erro
     * ou null quando esta tudo certo.
     */
    fun validarEmailInstitucional(email: String): String? {
        val emailTrimmed = email.trim().lowercase(Locale.ROOT)
        if (emailTrimmed.isBlank()) {
            return "Informe o e-mail"
        }

        val hasSingleAt = emailTrimmed.count { it == '@' } == 1
        val localPart = emailTrimmed.substringBefore("@", "")
        val domainPart = emailTrimmed.substringAfter("@", "")

        if (!hasSingleAt ||
            localPart.isBlank() ||
            domainPart.isBlank() ||
            emailTrimmed.contains(" ") ||
            !domainPart.contains(".")
        ) {
            return "E-mail inválido"
        }

        val isInstitucional = DOMINIOS_INSTITUCIONAIS.any { emailTrimmed.endsWith(it) }
        if (!isInstitucional) {
            return "Use seu e-mail institucional"
        }

        return null
    }
}
