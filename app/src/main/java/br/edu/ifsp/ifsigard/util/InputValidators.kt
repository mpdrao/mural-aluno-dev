package br.edu.ifsp.ifsigard.util

import java.util.Locale

/**
 * Validadores compartilhados entre camada de apresentacao (ViewModel) e repositorio.
 */
object InputValidators {

    private val DOMINIOS_INSTITUCIONAIS = listOf("@aluno.ifsp.edu.br", "@ifsp.edu.br")

    /**
     * RN01 / HU01: Valida formato e dominio institucional do e-mail (@aluno.ifsp.edu.br ou @ifsp.edu.br).
     * Retorna a mensagem de erro ou null se o e-mail for valido.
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
