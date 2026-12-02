package br.edu.ifsp.ifsigard.data.repository

import br.edu.ifsp.ifsigard.data.dao.AvisoDao
import br.edu.ifsp.ifsigard.data.dao.TurmaDao
import br.edu.ifsp.ifsigard.data.dao.UsuarioDao
import br.edu.ifsp.ifsigard.data.entity.Aviso
import br.edu.ifsp.ifsigard.data.entity.TipoAviso
import br.edu.ifsp.ifsigard.data.entity.Turma
import br.edu.ifsp.ifsigard.data.entity.Usuario
import br.edu.ifsp.ifsigard.data.local.AppDatabase
import br.edu.ifsp.ifsigard.util.DateUtils
import br.edu.ifsp.ifsigard.util.InputValidators
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 5: Regras de Negocio e Repositorio Central
 * Arquivo: MuralRepository.kt
 * O que faz: Faz a ponte entre as telas e o banco de dados, aplicando as
 * regras do sistema (quem pode entrar, quem pode publicar, validacao de
 * datas, horarios, aviso tardio e controle de autoria).
 * ============================================================================
 */
class MuralRepository(
    private val usuarioDao: UsuarioDao,
    private val turmaDao: TurmaDao,
    private val avisoDao: AvisoDao,
    private val ensureSeededBlock: suspend () -> Unit = {},
    coroutineScope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {

    constructor(
        database: AppDatabase,
        coroutineScope: CoroutineScope = CoroutineScope(Dispatchers.IO)
    ) : this(
        usuarioDao = database.usuarioDao(),
        turmaDao = database.turmaDao(),
        avisoDao = database.avisoDao(),
        ensureSeededBlock = { AppDatabase.ensureSeeded(database) },
        coroutineScope = coroutineScope
    )

    private val _currentUser = MutableStateFlow<Usuario?>(null)
    val currentUser: StateFlow<Usuario?> = _currentUser.asStateFlow()

    init {
        coroutineScope.launch {
            ensureSeededBlock()
        }
    }

    /*
     * Funcao: login
     * O que faz: Confere se o e-mail e valido e institucional (@aluno.ifsp.edu.br
     * ou @ifsp.edu.br), busca o usuario no banco e valida a senha.
     */
    suspend fun login(email: String, senha: String): Result<Usuario> {
        val emailTrimmed = email.trim().lowercase(Locale.ROOT)

        // HU01 Caso 03: Campos vazios
        if (emailTrimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Informe o e-mail"))
        }
        if (senha.isBlank()) {
            return Result.failure(IllegalArgumentException("Informe a senha"))
        }

        // HU01 Caso 04 & 05 / RN01: Formato e dominio institucional (@aluno.ifsp.edu.br e @ifsp.edu.br)
        val erroEmail = InputValidators.validarEmailInstitucional(emailTrimmed)
        if (erroEmail != null) {
            return Result.failure(IllegalArgumentException(erroEmail))
        }

        return try {
            // Aguarda o seed unico (no-op rapido caso ja tenha sido concluido)
            ensureSeededBlock()

            // HU01 Caso 06 & RN01: Senha incorreta ou email nao cadastrado
            val usuario = usuarioDao.findByEmail(emailTrimmed)
            if (usuario == null || usuario.senha != senha) {
                Result.failure(IllegalArgumentException("E-mail ou senha incorretos"))
            } else {
                _currentUser.value = usuario
                Result.success(usuario)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Não foi possível autenticar. Tente novamente.", e))
        }
    }

    /*
     * Funcao: logout
     * O que faz: Encerra a sessao do usuario atual limpando quem esta logado.
     */
    fun logout() {
        _currentUser.value = null
    }

    /* Retorna todas as turmas com atualizacao automatica para os filtros. */
    fun getTurmas(): Flow<List<Turma>> = turmaDao.getAll()

    /* Retorna a lista simples de turmas cadastradas. */
    suspend fun getTurmasList(): List<Turma> = turmaDao.getAllList()

    /* Retorna todos os avisos com atualizacao automatica quando o banco muda. */
    fun getAvisos(): Flow<List<Aviso>> = avisoDao.getAllFlow()

    /* Busca um aviso especifico para abrir preenchido na tela de edicao. */
    suspend fun getAvisoById(id: Long): Aviso? {
        return try {
            avisoDao.findById(id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /*
     * Funcao: salvarAviso
     * O que faz: Valida todas as regras de publicacao (perfil servidor, campos
     * obrigatorios, data valida e nao passada, hora de fim maior que inicio,
     * reposicao e autoria) e salva ou atualiza o aviso tratando possiveis falhas.
     */
    suspend fun salvarAviso(
        id: Long = 0,
        tipo: TipoAviso,
        turmaId: Long,
        turmaNome: String,
        data: String,
        horaInicio: String,
        horaFim: String,
        mensagem: String,
        substituto: String?,
        reposicaoData: String?,
        reposicaoHora: String?,
        autor: Usuario
    ): Result<Long> {
        // RN02: Apenas servidores podem publicar
        if (!autor.isServidor()) {
            return Result.failure(IllegalStateException("Apenas servidores (Professores, CAE, Coordenação) podem publicar avisos."))
        }

        // RN03: Campos obrigatorios
        if (turmaId <= 0 || turmaNome.isBlank()) {
            return Result.failure(IllegalArgumentException("Selecione a turma"))
        }
        if (data.isBlank()) {
            return Result.failure(IllegalArgumentException("Informe a data"))
        }
        if (horaInicio.isBlank()) {
            return Result.failure(IllegalArgumentException("Informe o horário de início"))
        }
        if (horaFim.isBlank()) {
            return Result.failure(IllegalArgumentException("Informe o horário de fim"))
        }
        if (mensagem.isBlank()) {
            return Result.failure(IllegalArgumentException("Informe a mensagem"))
        }
        if (mensagem.length > 200) {
            return Result.failure(IllegalArgumentException("A mensagem deve ter no máximo 200 caracteres"))
        }
        if (tipo == TipoAviso.TROCA_DE_AULA && substituto.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Informe a disciplina ou o professor substituto"))
        }

        // Validacao estrita de data (Ponto 5) + RN04
        val dataIso = DateUtils.parseToIsoOrNull(data)
            ?: return Result.failure(IllegalArgumentException("Data inválida. Use o formato dd/MM/aaaa"))

        if (DateUtils.isPastDate(dataIso)) {
            return Result.failure(IllegalArgumentException("A data não pode estar no passado"))
        }

        // Validacao de formato de horario
        if (!DateUtils.isValidTime(horaInicio)) {
            return Result.failure(IllegalArgumentException("Horário de início inválido. Use o formato HH:mm"))
        }
        if (!DateUtils.isValidTime(horaFim)) {
            return Result.failure(IllegalArgumentException("Horário de fim inválido. Use o formato HH:mm"))
        }

        val horaInicioNorm = DateUtils.normalizeTime(horaInicio)
        val horaFimNorm = DateUtils.normalizeTime(horaFim)

        // RN05: Hora de fim deve ser estritamente maior que inicio numericamente
        if (!DateUtils.isHoraFimValida(horaInicioNorm, horaFimNorm)) {
            return Result.failure(IllegalArgumentException("A hora de fim deve ser maior que a de início"))
        }

        // RN09: Reposicao opcional com validacao estrita de data
        var reposicaoIso: String? = null
        var reposicaoHoraNorm: String? = null
        if (!reposicaoData.isNullOrBlank()) {
            reposicaoIso = DateUtils.parseToIsoOrNull(reposicaoData)
                ?: return Result.failure(IllegalArgumentException("Data de reposição inválida. Use o formato dd/MM/aaaa"))

            if (reposicaoIso <= dataIso) {
                return Result.failure(IllegalArgumentException("A reposição deve ser posterior à data do aviso"))
            }
            if (reposicaoIso > "2026-12-18") {
                return Result.failure(IllegalArgumentException("A reposição deve ser até 18/12/2026"))
            }
            if (!reposicaoHora.isNullOrBlank()) {
                if (!DateUtils.isValidTime(reposicaoHora)) {
                    return Result.failure(IllegalArgumentException("Horário de reposição inválido. Use o formato HH:mm"))
                }
                reposicaoHoraNorm = DateUtils.normalizeTime(reposicaoHora)
            }
        }

        // UC03 fluxo 5a: Falha ao gravar no banco deve ser tratada com mensagem amigavel
        return try {
            if (id == 0L) {
                val agora = System.currentTimeMillis()
                // RN06: Calculo de aviso tardio (< 24h de antecedencia) na publicacao
                val isTardio = DateUtils.isAvisoTardio(dataIso, horaInicioNorm, agoraTimestamp = agora)
                val novoAviso = Aviso(
                    tipo = tipo,
                    turmaId = turmaId,
                    turmaNome = turmaNome,
                    data = dataIso,
                    horaInicio = horaInicioNorm,
                    horaFim = horaFimNorm,
                    mensagem = mensagem.trim(),
                    substituto = substituto?.trim()?.ifBlank { null },
                    reposicaoData = reposicaoIso,
                    reposicaoHora = reposicaoHoraNorm,
                    autorId = autor.id,
                    autorNome = autor.nome,
                    publicadoEm = agora,
                    isTardio = isTardio
                )
                val insertedId = avisoDao.insert(novoAviso)
                Result.success(insertedId)
            } else {
                val avisoExistente = avisoDao.findById(id)
                    ?: return Result.failure(IllegalArgumentException("Aviso não encontrado."))

                // RN07: Apenas autor pode editar
                if (avisoExistente.autorId != autor.id) {
                    return Result.failure(IllegalStateException("Apenas o autor do aviso pode editá-lo."))
                }

                // RN06: Na edicao, o calculo de aviso tardio considera a hora original de publicacao (publicadoEm)
                val isTardio = DateUtils.isAvisoTardio(dataIso, horaInicioNorm, agoraTimestamp = avisoExistente.publicadoEm)

                val avisoAtualizado = avisoExistente.copy(
                    tipo = tipo,
                    turmaId = turmaId,
                    turmaNome = turmaNome,
                    data = dataIso,
                    horaInicio = horaInicioNorm,
                    horaFim = horaFimNorm,
                    mensagem = mensagem.trim(),
                    substituto = substituto?.trim()?.ifBlank { null },
                    reposicaoData = reposicaoIso,
                    reposicaoHora = reposicaoHoraNorm,
                    isTardio = isTardio
                )
                avisoDao.update(avisoAtualizado)
                Result.success(id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Não foi possível salvar. Tente novamente.", e))
        }
    }

    /*
     * Funcao: excluirAviso
     * O que faz: Confere se quem pediu a exclusao e o proprio autor do aviso e
     * remove o registro do banco de forma segura.
     */
    suspend fun excluirAviso(aviso: Aviso, solicitante: Usuario): Result<Unit> {
        // RN07: Apenas o autor do aviso pode excluir
        if (aviso.autorId != solicitante.id) {
            return Result.failure(IllegalStateException("Apenas o autor pode excluir este aviso."))
        }
        return try {
            avisoDao.delete(aviso)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Não foi possível excluir. Tente novamente.", e))
        }
    }
}
