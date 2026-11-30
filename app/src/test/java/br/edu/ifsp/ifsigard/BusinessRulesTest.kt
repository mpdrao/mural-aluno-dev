package br.edu.ifsp.ifsigard

import br.edu.ifsp.ifsigard.data.entity.Aviso
import br.edu.ifsp.ifsigard.data.entity.PerfilUsuario
import br.edu.ifsp.ifsigard.data.entity.TipoAviso
import br.edu.ifsp.ifsigard.data.entity.Usuario
import br.edu.ifsp.ifsigard.data.local.SeedManager
import br.edu.ifsp.ifsigard.data.repository.MuralRepository
import br.edu.ifsp.ifsigard.ui.viewmodel.AuthViewModel
import br.edu.ifsp.ifsigard.ui.viewmodel.AvisoFormViewModel
import br.edu.ifsp.ifsigard.ui.viewmodel.FiltroData
import br.edu.ifsp.ifsigard.ui.viewmodel.FiltroHorario
import br.edu.ifsp.ifsigard.ui.viewmodel.MuralViewModel
import br.edu.ifsp.ifsigard.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class BusinessRulesTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var usuarioDao: FakeUsuarioDao
    private lateinit var cursoDao: FakeCursoDao
    private lateinit var turmaDao: FakeTurmaDao
    private lateinit var avisoDao: FakeAvisoDao
    private lateinit var metadataDao: FakeAppMetadataDao
    private lateinit var repository: MuralRepository

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        usuarioDao = FakeUsuarioDao()
        cursoDao = FakeCursoDao()
        turmaDao = FakeTurmaDao()
        avisoDao = FakeAvisoDao()
        metadataDao = FakeAppMetadataDao()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createSeededRepository(scope: TestScope, nowProvider: () -> Long = { System.currentTimeMillis() }): MuralRepository {
        return MuralRepository(
            usuarioDao = usuarioDao,
            turmaDao = turmaDao,
            avisoDao = avisoDao,
            ensureSeededBlock = {
                SeedManager.ensureSeeded(
                    usuarioDao = usuarioDao,
                    cursoDao = cursoDao,
                    turmaDao = turmaDao,
                    avisoDao = avisoDao,
                    appMetadataDao = metadataDao,
                    nowProvider = nowProvider
                )
            },
            coroutineScope = scope
        )
    }

    // =========================================================================
    // Ponto 2 & HU01 / RN01: Login com dominio institucional @aluno.ifsp.edu.br / @ifsp.edu.br
    // =========================================================================
    @Test
    fun testHU01_loginRealRejeitaDominioNaoInstitucionalEAceitaIfspEduBr() = runTest(testDispatcher) {
        repository = createSeededRepository(this)
        advanceUntilIdle()

        val authVm = AuthViewModel(repository)

        // Dominio nao institucional deve ser rejeitado pelo app real
        authVm.preencherCredenciais("maria@gmail.com", "123")
        var logou = false
        authVm.login { logou = true }
        advanceUntilIdle()
        assertFalse(logou)
        assertEquals("Use seu e-mail institucional", authVm.erroEmail)

        authVm.preencherCredenciais("ana@outro.edu.br", "123")
        authVm.login { logou = true }
        advanceUntilIdle()
        assertFalse(logou)
        assertEquals("Use seu e-mail institucional", authVm.erroEmail)

        // Formato invalido e campos vazios
        authVm.preencherCredenciais("", "")
        authVm.login {}
        assertEquals("Informe o e-mail", authVm.erroEmail)
        assertEquals("Informe a senha", authVm.erroSenha)

        authVm.preencherCredenciais("maria.aluno.ifsp.edu.br", "123")
        authVm.login {}
        assertEquals("E-mail inválido", authVm.erroEmail)

        // Senha incorreta
        authVm.preencherCredenciais("maria@aluno.ifsp.edu.br", "errada")
        authVm.login {}
        advanceUntilIdle()
        assertEquals("E-mail ou senha incorretos", authVm.erroEmail)

        // Login valido de aluno (@aluno.ifsp.edu.br)
        var userLogado: Usuario? = null
        authVm.preencherCredenciais("maria@aluno.ifsp.edu.br", "123")
        authVm.login { userLogado = it }
        advanceUntilIdle()
        assertNotNull(userLogado)
        assertEquals(PerfilUsuario.ALUNO, userLogado?.perfil)
        assertFalse(userLogado!!.isServidor())

        // Login valido de servidor (@ifsp.edu.br)
        authVm.logout {}
        authVm.preencherCredenciais("ana@ifsp.edu.br", "123")
        authVm.login { userLogado = it }
        advanceUntilIdle()
        assertNotNull(userLogado)
        assertEquals(PerfilUsuario.PROFESSOR, userLogado?.perfil)
        assertTrue(userLogado!!.isServidor())
    }

    // =========================================================================
    // Ponto 1: MuralViewModel deve emitir avisos reativamente ao coletar StateFlow
    // =========================================================================
    @Test
    fun testPonto01_muralViewModelEscutaBancoReativamente() = runTest(testDispatcher) {
        repository = createSeededRepository(this)
        val muralVm = MuralViewModel(repository)

        val collected = mutableListOf<List<Aviso>>()
        val job = backgroundScope.launch {
            muralVm.avisos.collect { collected.add(it) }
        }

        advanceUntilIdle()

        // Deve conter os 3 avisos de hoje ordenados por horaInicio (13:30, 19:00, 20:50)
        val avisosHoje = muralVm.avisos.value
        assertEquals("Mural deve carregar os 3 avisos de hoje", 3, avisosHoje.size)
        assertEquals("13:30", avisosHoje[0].horaInicio)
        assertEquals("19:00", avisosHoje[1].horaInicio)
        assertEquals("20:50", avisosHoje[2].horaInicio)

        // Publica novo aviso para hoje e verifica atualizacao reativa imediata
        val profAna = usuarioDao.findByEmail("ana@ifsp.edu.br")!!
        val res = repository.salvarAviso(
            tipo = TipoAviso.OUTRO,
            turmaId = 6L,
            turmaNome = "Técnico 1º ano",
            data = DateUtils.todayBr(),
            horaInicio = "08:00",
            horaFim = "09:40",
            mensagem = "Aviso matutino de teste",
            substituto = null,
            reposicaoData = null,
            reposicaoHora = null,
            autor = profAna
        )
        assertTrue(res.isSuccess)
        advanceUntilIdle()

        val atualizados = muralVm.avisos.value
        assertEquals(4, atualizados.size)
        assertEquals("08:00", atualizados[0].horaInicio)

        job.cancel()
    }

    // =========================================================================
    // Ponto 3, 4 & 7: Seed concorrente nao duplica, nao corrompe datas, calcula tardio e nao ressuscita excluidos
    // =========================================================================
    @Test
    fun testPontos03_04_07_seedUnicoThreadSafeTardioENaoRecriaExcluidos() = runTest(testDispatcher) {
        // Executa 5 chamadas concorrentes ao SeedManager
        val jobs = (1..5).map {
            async(Dispatchers.Default) {
                SeedManager.ensureSeeded(usuarioDao, cursoDao, turmaDao, avisoDao, metadataDao)
            }
        }
        jobs.awaitAll()

        val todos = avisoDao.getAllList()
        assertEquals("Carga inicial deve gerar exatamente 4 avisos", 4, todos.size)

        val hoje = DateUtils.todayIso()
        val amanha = DateUtils.tomorrowIso()
        val deHoje = todos.filter { it.data == hoje }
        val deAmanha = todos.filter { it.data == amanha }
        assertEquals("Devem existir exatamente 3 avisos para hoje", 3, deHoje.size)
        assertEquals("Deve existir exatamente 1 aviso para amanha", 1, deAmanha.size)

        // Ponto 7: Se rodado antes das 13:30 de hoje, ou no proprio dia (<24h), avisos de hoje sao tardios dinamicamente
        val calMeiaNoite = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 5)
            set(Calendar.SECOND, 0)
        }
        val avisosFreshDao = FakeAvisoDao()
        val metaFreshDao = FakeAppMetadataDao()
        SeedManager.ensureSeeded(
            usuarioDao,
            cursoDao,
            turmaDao,
            avisosFreshDao,
            metaFreshDao,
            nowProvider = { calMeiaNoite.timeInMillis }
        )
        val seededFresh = avisosFreshDao.getAllList()
        val deHojeFresh = seededFresh.filter { it.data == hoje }
        assertEquals(3, deHojeFresh.size)
        assertTrue("Todos os 3 avisos de hoje (<24h) devem ter selo tardio", deHojeFresh.all { it.isTardio })
        val deAmanhaFresh = seededFresh.first { it.data == amanha }
        assertFalse("Aviso de amanha 19:00 com >24h nao deve ser tardio", deAmanhaFresh.isTardio)

        // Ponto 3: Excluir todos os 3 avisos de hoje pelos seus respectivos autores e reexecutar seed
        val repo = MuralRepository(usuarioDao, turmaDao, avisoDao, {
            SeedManager.ensureSeeded(usuarioDao, cursoDao, turmaDao, avisoDao, metadataDao)
        }, this)

        for (aviso in deHoje) {
            val autor = usuarioDao.findById(aviso.autorId)!!
            val del = repo.excluirAviso(aviso, autor)
            assertTrue(del.isSuccess)
        }
        assertEquals(1, avisoDao.count()) // resta apenas o de amanha

        // Simula reabertura do app chamando SeedManager novamente
        SeedManager.ensureSeeded(usuarioDao, cursoDao, turmaDao, avisoDao, metadataDao)
        val aposReabrir = avisoDao.getAllList()
        assertEquals("Avisos excluidos nao devem voltar e nem duplicar amanha", 1, aposReabrir.size)
        assertEquals(amanha, aposReabrir[0].data)
    }

    // =========================================================================
    // Ponto 5: Data do aviso e reposicao rejeitam texto invalido ("abc", "35/12/2026")
    // =========================================================================
    @Test
    fun testPonto05_datasInvalidasSaoRejeitadasNoFormERepositorio() = runTest(testDispatcher) {
        repository = createSeededRepository(this)
        advanceUntilIdle()
        val profAna = usuarioDao.findByEmail("ana@ifsp.edu.br")!!
        val formVm = AvisoFormViewModel(repository)

        assertFalse(DateUtils.isValidDate("abc"))
        assertFalse(DateUtils.isValidDate("35/12/2026"))
        assertFalse(DateUtils.isValidDate("29/02/2026"))
        assertTrue(DateUtils.isValidDate("07/12/2026"))
        assertTrue(DateUtils.isValidDate("2026-12-07"))

        // Testa no ViewModel com "abc"
        formVm.onTurmaSelected(turmaDao.findById(2L)!!)
        formVm.onDataChange("abc")
        formVm.onMensagemChange("Teste de data invalida")
        assertFalse(formVm.validar())
        assertEquals("Data inválida. Use o formato dd/MM/aaaa", formVm.erroData)

        // Testa no ViewModel com "35/12/2026"
        formVm.onDataChange("35/12/2026")
        assertFalse(formVm.validar())
        assertEquals("Data inválida. Use o formato dd/MM/aaaa", formVm.erroData)

        // Testa no ViewModel com reposicao invalida
        formVm.onDataChange(DateUtils.todayBr())
        formVm.onTemReposicaoChange(true)
        formVm.onReposicaoDataChange("35/12/2026")
        assertFalse(formVm.validar())
        assertEquals("Data de reposição inválida. Use o formato dd/MM/aaaa", formVm.erroReposicao)

        // Testa diretamente no MuralRepository
        val resAbc = repository.salvarAviso(
            tipo = TipoAviso.AULA_CANCELADA,
            turmaId = 2L,
            turmaNome = "BCC 3º sem",
            data = "abc",
            horaInicio = "19:00",
            horaFim = "20:40",
            mensagem = "Teste",
            substituto = null,
            reposicaoData = null,
            reposicaoHora = null,
            autor = profAna
        )
        assertTrue(resAbc.isFailure)

        val res35 = repository.salvarAviso(
            tipo = TipoAviso.AULA_CANCELADA,
            turmaId = 2L,
            turmaNome = "BCC 3º sem",
            data = "35/12/2026",
            horaInicio = "19:00",
            horaFim = "20:40",
            mensagem = "Teste",
            substituto = null,
            reposicaoData = null,
            reposicaoHora = null,
            autor = profAna
        )
        assertTrue(res35.isFailure)
    }

    // =========================================================================
    // Ponto 6: Falha ao gravar/excluir no banco tratada (UC03 fluxo 5a)
    // =========================================================================
    @Test
    fun testPonto06_falhaDeBancoRetornaMensagemAmigavelSemCrash() = runTest(testDispatcher) {
        repository = createSeededRepository(this)
        advanceUntilIdle()
        val profAna = usuarioDao.findByEmail("ana@ifsp.edu.br")!!

        // Falha ao inserir
        avisoDao.throwOnInsert = true
        val formVm = AvisoFormViewModel(repository)
        formVm.onTurmaSelected(turmaDao.findById(2L)!!)
        formVm.onDataChange(DateUtils.todayBr())
        formVm.onMensagemChange("Mensagem valida")

        var saved = false
        formVm.salvar(profAna) { saved = true }
        advanceUntilIdle()

        assertFalse(saved)
        assertEquals("Não foi possível salvar. Tente novamente.", formVm.erroGeral)
        avisoDao.throwOnInsert = false

        // Falha ao excluir
        val muralVm = MuralViewModel(repository)
        val avisoAna = avisoDao.getAllList().first { it.autorId == profAna.id }
        avisoDao.throwOnDelete = true
        muralVm.solicitarExclusao(avisoAna)
        muralVm.confirmarExclusao(profAna)
        advanceUntilIdle()

        assertEquals("Não foi possível excluir. Tente novamente.", muralVm.feedbackMensagem)
        avisoDao.throwOnDelete = false
    }

    // =========================================================================
    // Ponto 8: Filtros do mural resetam ao sair / trocar de usuario (RN08)
    // =========================================================================
    @Test
    fun testPonto08_filtrosResetamAoFazerLogoutETrocarUsuario() = runTest(testDispatcher) {
        repository = createSeededRepository(this)
        advanceUntilIdle()

        val muralVm = MuralViewModel(repository)
        val job = backgroundScope.launch { muralVm.avisos.collect {} }

        // Maria faz login e aplica filtros
        assertTrue(repository.login("maria@aluno.ifsp.edu.br", "123").isSuccess)
        advanceUntilIdle()

        muralVm.setTurmaFiltro(6L) // Tecnico 1o ano
        muralVm.setDataFiltro(FiltroData.AMANHA)
        muralVm.setHorarioFiltro(FiltroHorario.NOITE)
        assertEquals(6L, muralVm.filtroTurmaId)
        assertEquals(FiltroData.AMANHA, muralVm.filtroData)
        assertEquals(FiltroHorario.NOITE, muralVm.filtroHorario)

        // Maria sai
        repository.logout()
        advanceUntilIdle()

        assertNull(muralVm.filtroTurmaId)
        assertEquals(FiltroData.HOJE, muralVm.filtroData)
        assertEquals(FiltroHorario.TODOS, muralVm.filtroHorario)

        // Ana entra -> deve abrir nos avisos de Hoje, todas as turmas e todos os horarios
        assertTrue(repository.login("ana@ifsp.edu.br", "123").isSuccess)
        advanceUntilIdle()

        assertNull(muralVm.filtroTurmaId)
        assertEquals(FiltroData.HOJE, muralVm.filtroData)
        assertEquals(FiltroHorario.TODOS, muralVm.filtroHorario)
        assertEquals(3, muralVm.avisos.value.size)

        job.cancel()
    }

    // =========================================================================
    // Ponto 9a & 9b: Filtro de Manha/Tarde/Noite no MuralViewModel + formatacao de data
    // =========================================================================
    @Test
    fun testPonto09_filtroManhaTardeNoiteEFormatacaoDataReposicao() = runTest(testDispatcher) {
        repository = createSeededRepository(this)
        advanceUntilIdle()
        val profAna = usuarioDao.findByEmail("ana@ifsp.edu.br")!!

        // Publica aviso de manha para hoje (08:00-09:40)
        val res = repository.salvarAviso(
            tipo = TipoAviso.AULA_CANCELADA,
            turmaId = 6L,
            turmaNome = "Técnico 1º ano",
            data = DateUtils.todayBr(),
            horaInicio = "08:00",
            horaFim = "09:40",
            mensagem = "Aula da manha cancelada",
            substituto = null,
            reposicaoData = "2026-12-07",
            reposicaoHora = "10:00",
            autor = profAna
        )
        assertTrue(res.isSuccess)

        val muralVm = MuralViewModel(repository)
        val job = backgroundScope.launch { muralVm.avisos.collect {} }
        advanceUntilIdle()

        // Filtro Manha (07:00-12:30)
        muralVm.setHorarioFiltro(FiltroHorario.MANHA)
        advanceUntilIdle()
        val manha = muralVm.avisos.value
        assertEquals(1, manha.size)
        assertEquals("08:00", manha[0].horaInicio)

        // Filtro Tarde (13:30-17:10)
        muralVm.setHorarioFiltro(FiltroHorario.TARDE)
        advanceUntilIdle()
        val tarde = muralVm.avisos.value
        assertEquals(1, tarde.size)
        assertEquals("13:30", tarde[0].horaInicio)

        // Filtro Noite (19:00-22:30)
        muralVm.setHorarioFiltro(FiltroHorario.NOITE)
        advanceUntilIdle()
        val noite = muralVm.avisos.value
        assertEquals(2, noite.size)
        assertTrue(noite.all { it.horaInicio in listOf("19:00", "20:50") })

        // Ponto 9b: Data de reposicao deve ser formatada em dd/MM/yyyy (nunca 2026-12-07 cru)
        assertEquals("07/12/2026", DateUtils.formatForDisplay("2026-12-07"))

        job.cancel()
    }

    // =========================================================================
    // RN02, RN03, RN05, RN06 (edicao), RN07 (autoria), RN09 via codigo real do app
    // =========================================================================
    @Test
    fun testRegrasNegocioCompletasViaRepositorioEViewModel() = runTest(testDispatcher) {
        repository = createSeededRepository(this)
        advanceUntilIdle()

        val alunoMaria = usuarioDao.findByEmail("maria@aluno.ifsp.edu.br")!!
        val profAna = usuarioDao.findByEmail("ana@ifsp.edu.br")!!
        val cae = usuarioDao.findByEmail("cae@ifsp.edu.br")!!

        // RN02: Aluno nao pode publicar
        val resAluno = repository.salvarAviso(
            tipo = TipoAviso.OUTRO,
            turmaId = 1L,
            turmaNome = "BCC 1º sem",
            data = DateUtils.tomorrowBr(),
            horaInicio = "19:00",
            horaFim = "20:40",
            mensagem = "Tentativa de aluno",
            substituto = null,
            reposicaoData = null,
            reposicaoHora = null,
            autor = alunoMaria
        )
        assertTrue(resAluno.isFailure)

        // RN03: Troca sem substituto e mensagem > 200 caracteres
        val formVm = AvisoFormViewModel(repository)
        formVm.onTipoChange(TipoAviso.TROCA_DE_AULA)
        formVm.onTurmaSelected(turmaDao.findById(4L)!!)
        formVm.onDataChange(DateUtils.tomorrowBr())
        formVm.onMensagemChange("A".repeat(200))
        assertEquals(200, formVm.mensagem.length)
        formVm.onMensagemChange("A".repeat(201)) // bloqueia acima de 200
        assertEquals(200, formVm.mensagem.length)
        assertFalse(formVm.validar())
        assertEquals("Informe a disciplina ou o professor substituto", formVm.erroSubstituto)

        // RN05: Comparacao numerica ("9:00" -> "10:00" valido; "20:40" -> "19:00" invalido)
        formVm.onSubstitutoChange("Banco de Dados - Prof. Carlos")
        formVm.onHoraInicioChange("20:40")
        formVm.onHoraFimChange("19:00")
        assertFalse(formVm.validar())
        assertEquals("A hora de fim deve ser maior que a de início", formVm.erroHoraFim)

        formVm.onHoraInicioChange("9:00")
        formVm.onHoraFimChange("10:00")
        assertTrue(formVm.validar())

        // RN09: Reposicao fora do periodo letivo (> 18/12/2026)
        formVm.onTemReposicaoChange(true)
        formVm.onReposicaoDataChange("20/12/2026")
        assertFalse(formVm.validar())
        assertEquals("A reposição deve ser até 18/12/2026", formVm.erroReposicao)

        // RN07: CAE nao pode editar nem excluir aviso da Prof. Ana
        val avisoAna = avisoDao.getAllList().first { it.autorId == profAna.id }
        val editOutro = repository.salvarAviso(
            id = avisoAna.id,
            tipo = avisoAna.tipo,
            turmaId = avisoAna.turmaId,
            turmaNome = avisoAna.turmaNome,
            data = avisoAna.data,
            horaInicio = "13:30",
            horaFim = "15:10",
            mensagem = "Editado por outro",
            substituto = null,
            reposicaoData = null,
            reposicaoHora = null,
            autor = cae
        )
        assertTrue(editOutro.isFailure)

        val delOutro = repository.excluirAviso(avisoAna, cae)
        assertTrue(delOutro.isFailure)

        // RN06 na edicao: preserva publicadoEm original (nao vira tardio se publicado > 24h antes)
        val calAula = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 3) }
        val dataAulaIso = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(calAula.time)
        val avisoFuturo = Aviso(
            tipo = TipoAviso.AULA_CANCELADA,
            turmaId = 2L,
            turmaNome = "BCC 3º sem",
            data = dataAulaIso,
            horaInicio = "19:00",
            horaFim = "20:40",
            mensagem = "Original",
            autorId = profAna.id,
            autorNome = profAna.nome,
            publicadoEm = System.currentTimeMillis(),
            isTardio = false
        )
        val futuroId = avisoDao.insert(avisoFuturo)
        val editProprio = repository.salvarAviso(
            id = futuroId,
            tipo = TipoAviso.AULA_CANCELADA,
            turmaId = 2L,
            turmaNome = "BCC 3º sem",
            data = dataAulaIso,
            horaInicio = "19:00",
            horaFim = "21:30",
            mensagem = "Atualizado",
            substituto = null,
            reposicaoData = null,
            reposicaoHora = null,
            autor = profAna
        )
        assertTrue(editProprio.isSuccess)
        val atualizado = avisoDao.findById(futuroId)!!
        assertEquals("21:30", atualizado.horaFim)
        assertFalse(atualizado.isTardio)
    }
}
