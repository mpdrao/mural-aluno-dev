package br.edu.ifsp.ifsigard.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.edu.ifsp.ifsigard.data.entity.Aviso
import br.edu.ifsp.ifsigard.data.entity.Turma
import br.edu.ifsp.ifsigard.data.entity.Usuario
import br.edu.ifsp.ifsigard.data.repository.MuralRepository
import br.edu.ifsp.ifsigard.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FiltroData(val label: String) {
    HOJE("Hoje"),
    AMANHA("Amanhã"),
    OUTRA_DATA("Outra data"),
    TODOS("Todos")
}

enum class FiltroHorario(val label: String) {
    TODOS("Todos"),
    MANHA("07:00–12:30"),
    TARDE("13:30–17:10"),
    NOITE("19:00–22:30")
}

// Compatibilidade retroativa
typealias FiltroTurno = FiltroHorario

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 7: Controle da Tela do Mural (ViewModel)
 * Arquivo: MuralViewModel.kt
 * O que faz: Mantem a lista de avisos sincronizada com o banco, aplica os
 * filtros por turma, data e turno (Manha, Tarde e Noite), limpa filtros ao
 * sair do app e controla a confirmacao de exclusao.
 * ============================================================================
 */
class MuralViewModel(private val repository: MuralRepository) : ViewModel() {

    val currentUser = repository.currentUser

    val turmas: StateFlow<List<Turma>> = repository.getTurmas()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todosAvisos: StateFlow<List<Aviso>> = repository.getAvisos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _filtroTurmaId = MutableStateFlow<Long?>(null)
    private val _filtroData = MutableStateFlow(FiltroData.HOJE)
    private val _dataEspecificaIso = MutableStateFlow<String?>(null)
    private val _filtroHorario = MutableStateFlow(FiltroHorario.TODOS)

    var filtroTurmaId by mutableStateOf<Long?>(null)
        private set

    var filtroData by mutableStateOf(FiltroData.HOJE)
        private set

    var dataEspecificaIso by mutableStateOf<String?>(null)
        private set

    var filtroHorario by mutableStateOf(FiltroHorario.TODOS)
        private set

    val filtroTurno: FiltroHorario
        get() = filtroHorario

    var avisoParaExcluir by mutableStateOf<Aviso?>(null)
        private set

    var feedbackMensagem by mutableStateOf<String?>(null)
        private set

    // Ponto 1: Fluxo reativo combinado para que a UI colete via collectAsState() e ative o Flow do Room
    val avisos: StateFlow<List<Aviso>> = combine(
        todosAvisos,
        _filtroTurmaId,
        _filtroData,
        _dataEspecificaIso,
        _filtroHorario
    ) { lista, turmaId, dataFiltro, dataEsp, horarioFiltro ->
        filtrarAvisos(lista, turmaId, dataFiltro, dataEsp, horarioFiltro)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var ultimoUsuarioId: Long? = null

    init {
        // Ponto 8: Sempre que houver logout ou troca de usuario, restaura os filtros padrao (RN08)
        viewModelScope.launch {
            repository.currentUser.collect { user ->
                val novoId = user?.id
                if (novoId == null || (ultimoUsuarioId != null && ultimoUsuarioId != novoId)) {
                    resetFiltros()
                }
                ultimoUsuarioId = novoId
            }
        }
    }

    fun setTurmaFiltro(turmaId: Long?) {
        filtroTurmaId = turmaId
        _filtroTurmaId.value = turmaId
    }

    fun setDataFiltro(filtro: FiltroData, dataIso: String? = null) {
        filtroData = filtro
        _filtroData.value = filtro
        val novaDataEsp = if (filtro == FiltroData.OUTRA_DATA && dataIso != null) {
            DateUtils.normalizeToIso(dataIso)
        } else if (filtro != FiltroData.OUTRA_DATA) {
            null
        } else {
            dataEspecificaIso
        }
        dataEspecificaIso = novaDataEsp
        _dataEspecificaIso.value = novaDataEsp
    }

    fun setHorarioFiltro(filtro: FiltroHorario) {
        filtroHorario = filtro
        _filtroHorario.value = filtro
    }

    fun setTurnoFiltro(filtro: FiltroHorario) {
        setHorarioFiltro(filtro)
    }

    /* Reinicia todos os filtros para o padrao do dia (Hoje, todas as turmas e horarios). */
    fun resetFiltros() {
        filtroTurmaId = null
        _filtroTurmaId.value = null
        filtroData = FiltroData.HOJE
        _filtroData.value = FiltroData.HOJE
        dataEspecificaIso = null
        _dataEspecificaIso.value = null
        filtroHorario = FiltroHorario.TODOS
        _filtroHorario.value = FiltroHorario.TODOS
        avisoParaExcluir = null
        feedbackMensagem = null
    }

    fun avisosFiltrados(): List<Aviso> {
        return filtrarAvisos(
            lista = todosAvisos.value,
            turmaId = filtroTurmaId,
            dataFiltro = filtroData,
            dataEspIso = dataEspecificaIso,
            horarioFiltro = filtroHorario
        )
    }

    /*
     * Funcao: filtrarAvisos
     * O que faz: Filtra a lista completa de avisos conforme a turma, data e
     * turno escolhidos na tela e ordena pelo horario de inicio.
     */
    private fun filtrarAvisos(
        lista: List<Aviso>,
        turmaId: Long?,
        dataFiltro: FiltroData,
        dataEspIso: String?,
        horarioFiltro: FiltroHorario
    ): List<Aviso> {
        val hoje = DateUtils.todayIso()
        val amanha = DateUtils.tomorrowIso()

        return lista.filter { aviso ->
            val dataIso = DateUtils.normalizeToIso(aviso.data)

            // Filtro por turma (HU02 Caso 03)
            val matchTurma = turmaId == null || aviso.turmaId == turmaId

            // Filtro por data (HU02 Caso 01 & Caso 04 & Data personalizada)
            val matchData = when (dataFiltro) {
                FiltroData.HOJE -> dataIso == hoje
                FiltroData.AMANHA -> dataIso == amanha
                FiltroData.OUTRA_DATA -> dataEspIso != null && dataIso == dataEspIso
                FiltroData.TODOS -> true
            }

            // Filtro por intervalo de horario (Manha, Tarde e Noite - HU02 Caso 05 / Ponto 9a)
            val matchHorario = when (horarioFiltro) {
                FiltroHorario.TODOS -> true
                FiltroHorario.MANHA -> {
                    val minInicio = DateUtils.timeToMinutes(aviso.horaInicio)
                    minInicio in DateUtils.timeToMinutes("07:00")..DateUtils.timeToMinutes("12:30")
                }
                FiltroHorario.TARDE -> {
                    val minInicio = DateUtils.timeToMinutes(aviso.horaInicio)
                    minInicio in DateUtils.timeToMinutes("13:30")..DateUtils.timeToMinutes("17:10")
                }
                FiltroHorario.NOITE -> {
                    val minInicio = DateUtils.timeToMinutes(aviso.horaInicio)
                    minInicio in DateUtils.timeToMinutes("19:00")..DateUtils.timeToMinutes("22:30")
                }
            }

            matchTurma && matchData && matchHorario
        }.sortedWith(compareBy({ it.data }, { it.horaInicio }))
    }

    fun solicitarExclusao(aviso: Aviso) {
        avisoParaExcluir = aviso
    }

    fun cancelarExclusao() {
        avisoParaExcluir = null
    }

    /* Pede ao repositorio para apagar o aviso selecionado e mostra o resultado na tela. */
    fun confirmarExclusao(usuario: Usuario) {
        val aviso = avisoParaExcluir ?: return
        viewModelScope.launch {
            val result = repository.excluirAviso(aviso, usuario)
            avisoParaExcluir = null
            result.onSuccess {
                feedbackMensagem = "Aviso excluído"
            }.onFailure { ex ->
                feedbackMensagem = ex.message ?: "Não foi possível excluir. Tente novamente."
            }
        }
    }

    fun definirFeedback(msg: String) {
        feedbackMensagem = msg
    }

    fun limparFeedback() {
        feedbackMensagem = null
    }
}
