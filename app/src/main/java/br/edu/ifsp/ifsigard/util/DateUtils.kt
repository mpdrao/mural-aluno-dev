package br.edu.ifsp.ifsigard.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 6: Utilitarios de Data e Horario
 * Arquivo: DateUtils.kt
 * O que faz: Ajuda o aplicativo a ler, validar, comparar e exibir datas e
 * horarios sem erros, alem de calcular quando um aviso deve receber o selo
 * "Aviso tardio" (menos de 24 horas antes da aula).
 * ============================================================================
 */
object DateUtils {

    private val brRegex = Regex("^\\d{2}/\\d{2}/\\d{4}$")
    private val isoRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val timeRegex = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$")

    private fun newIsoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }

    private fun newBrFormat(): SimpleDateFormat =
        SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply { isLenient = false }

    private fun newIsoDateTimeFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).apply { isLenient = false }

    fun todayIso(): String = newIsoFormat().format(Date())

    fun tomorrowIso(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return newIsoFormat().format(cal.time)
    }

    fun daysFromTodayIso(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, days)
        return newIsoFormat().format(cal.time)
    }

    fun todayBr(): String = newBrFormat().format(Date())

    fun tomorrowBr(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return newBrFormat().format(cal.time)
    }

    /**
     * Faz o parse estrito de uma data ("dd/MM/yyyy" ou "yyyy-MM-dd") para o formato ISO "yyyy-MM-dd".
     * Retorna null se o texto nao representar uma data valida no calendario.
     */
    fun parseToIsoOrNull(dateStr: String): String? {
        val trimmed = dateStr.trim()
        if (trimmed.isEmpty()) return null

        return try {
            when {
                brRegex.matches(trimmed) -> {
                    val parsed = newBrFormat().parse(trimmed) ?: return null
                    newIsoFormat().format(parsed)
                }
                isoRegex.matches(trimmed) -> {
                    val parsed = newIsoFormat().parse(trimmed) ?: return null
                    newIsoFormat().format(parsed)
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Retorna true apenas se a string representar uma data valida nos formatos dd/MM/yyyy ou yyyy-MM-dd.
     */
    fun isValidDate(dateStr: String): Boolean = parseToIsoOrNull(dateStr) != null

    /**
     * Normaliza qualquer entrada de data valida (ex: "25/11/2026" ou "2026-11-25") para "yyyy-MM-dd".
     * Retorna a string aparada caso nao seja possivel fazer o parse.
     */
    fun normalizeToIso(dateStr: String): String {
        return parseToIsoOrNull(dateStr) ?: dateStr.trim()
    }

    /**
     * Formata uma data valida para exibicao no padrao brasileiro dd/MM/yyyy.
     */
    fun formatBr(dateStr: String): String {
        val iso = parseToIsoOrNull(dateStr) ?: return dateStr.trim()
        return try {
            val parsed = newIsoFormat().parse(iso) ?: return dateStr.trim()
            newBrFormat().format(parsed)
        } catch (_: Exception) {
            dateStr.trim()
        }
    }

    /**
     * Formata para exibicao amigavel: "Hoje", "Amanhã" ou "dd/MM/yyyy".
     */
    fun formatForDisplay(dateStr: String): String {
        val iso = parseToIsoOrNull(dateStr) ?: return dateStr.trim()
        val hoje = todayIso()
        val amanha = tomorrowIso()

        return when (iso) {
            hoje -> "Hoje"
            amanha -> "Amanhã"
            else -> formatBr(iso)
        }
    }

    /**
     * RN04: Verifica se uma data valida e anterior a data de hoje (no passado).
     * Retorna false para datas invalidas (que devem ser barradas antes por isValidDate).
     */
    fun isPastDate(dateStr: String): Boolean {
        val iso = parseToIsoOrNull(dateStr) ?: return false
        return iso < todayIso()
    }

    /**
     * Valida se a string representa um horario valido no formato HH:mm ou H:mm.
     */
    fun isValidTime(timeStr: String): Boolean {
        return timeRegex.matches(timeStr.trim())
    }

    /**
     * Normaliza horario para HH:mm com 2 digitos (ex: "9:00" vira "09:00").
     */
    fun normalizeTime(timeStr: String): String {
        val trimmed = timeStr.trim()
        val match = timeRegex.matchEntire(trimmed) ?: return trimmed
        val (h, m) = match.destructured
        return String.format(Locale.ROOT, "%02d:%s", h.toInt(), m)
    }

    /**
     * Converte horario HH:mm em total de minutos a partir da meia-noite para comparacao segura.
     * Retorna -1 se invalido.
     */
    fun timeToMinutes(timeStr: String): Int {
        val trimmed = timeStr.trim()
        val match = timeRegex.matchEntire(trimmed) ?: return -1
        val (h, m) = match.destructured
        return h.toInt() * 60 + m.toInt()
    }

    /**
     * RN05: Retorna true se horaFim for estritamente posterior a horaInicio numericamente.
     */
    fun isHoraFimValida(horaInicio: String, horaFim: String): Boolean {
        val minInicio = timeToMinutes(horaInicio)
        val minFim = timeToMinutes(horaFim)
        if (minInicio < 0 || minFim < 0) return false
        return minFim > minInicio
    }

    /**
     * RN06: Calcula se o aviso foi publicado com menos de 24h de antecedencia da aula.
     */
    fun isAvisoTardio(
        dataIso: String,
        horaInicioStr: String,
        agoraTimestamp: Long = System.currentTimeMillis()
    ): Boolean {
        return try {
            val iso = parseToIsoOrNull(dataIso) ?: return false
            if (!isValidTime(horaInicioStr)) return false
            val horaNorm = normalizeTime(horaInicioStr)
            val aulaDate = newIsoDateTimeFormat().parse("$iso $horaNorm") ?: return false
            val diferencaMillis = aulaDate.time - agoraTimestamp
            val vinteQuatroHorasMillis = 24 * 60 * 60 * 1000L
            diferencaMillis < vinteQuatroHorasMillis
        } catch (_: Exception) {
            false
        }
    }
}
