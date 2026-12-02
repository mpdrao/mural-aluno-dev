package br.edu.ifsp.ifsigard.data.local

import br.edu.ifsp.ifsigard.data.dao.AppMetadataDao
import br.edu.ifsp.ifsigard.data.dao.AvisoDao
import br.edu.ifsp.ifsigard.data.dao.CursoDao
import br.edu.ifsp.ifsigard.data.dao.TurmaDao
import br.edu.ifsp.ifsigard.data.dao.UsuarioDao
import br.edu.ifsp.ifsigard.data.entity.AppMetadata
import br.edu.ifsp.ifsigard.data.entity.Aviso
import br.edu.ifsp.ifsigard.data.entity.Curso
import br.edu.ifsp.ifsigard.data.entity.PerfilUsuario
import br.edu.ifsp.ifsigard.data.entity.TipoAviso
import br.edu.ifsp.ifsigard.data.entity.Turma
import br.edu.ifsp.ifsigard.data.entity.Usuario
import br.edu.ifsp.ifsigard.util.DateUtils
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 4: Banco de Dados Local (Carga Inicial)
 * Arquivo: SeedManager.kt
 * O que faz: Preenche o banco na primeira vez que o app e aberto com usuarios,
 * cursos, turmas e 4 avisos de exemplo. Garante que isso rode uma unica vez
 * e sem duplicar dados, mesmo se o usuario apagar avisos depois.
 * ============================================================================
 */
object SeedManager {

    const val KEY_AVISOS_SEED_DONE = "initial_avisos_seeded"
    private val seedMutex = Mutex()

    /*
     * Funcao: ensureSeeded
     * O que faz: Verifica passo a passo se usuarios, cursos, turmas e avisos
     * iniciais ja existem. Se ainda nao existirem, cria tudo de forma segura
     * e marca no banco que os avisos iniciais ja foram carregados.
     */
    suspend fun ensureSeeded(
        usuarioDao: UsuarioDao,
        cursoDao: CursoDao,
        turmaDao: TurmaDao,
        avisoDao: AvisoDao,
        appMetadataDao: AppMetadataDao,
        nowProvider: () -> Long = { System.currentTimeMillis() }
    ) {
        seedMutex.withLock {
            // 1. Usuarios (seed) - Dominios obrigatorios @ifsp.edu.br e @aluno.ifsp.edu.br
            if (usuarioDao.count() == 0) {
                val usuarios = listOf(
                    Usuario(nome = "Maria Oliveira", email = "maria@aluno.ifsp.edu.br", senha = "123", perfil = PerfilUsuario.ALUNO),
                    Usuario(nome = "Lucas Silva", email = "lucas.silva@aluno.ifsp.edu.br", senha = "123", perfil = PerfilUsuario.ALUNO),
                    Usuario(nome = "Profª. Ana Beatriz", email = "ana@ifsp.edu.br", senha = "123", perfil = PerfilUsuario.PROFESSOR),
                    Usuario(nome = "Prof. Carlos Alberto", email = "carlos@ifsp.edu.br", senha = "123", perfil = PerfilUsuario.PROFESSOR),
                    Usuario(nome = "CAE - Apoio ao Estudante", email = "cae@ifsp.edu.br", senha = "123", perfil = PerfilUsuario.CAE),
                    Usuario(nome = "Coordenação BCC", email = "coordenacao@ifsp.edu.br", senha = "123", perfil = PerfilUsuario.COORDENACAO)
                )
                usuarioDao.insertAll(usuarios)
            }

            // 2. Cursos
            if (cursoDao.count() == 0) {
                val cursos = listOf(
                    Curso(id = 1, nome = "Bacharelado em Ciência da Computação", sigla = "BCC"),
                    Curso(id = 2, nome = "Tecnologia em Análise e Desenv. de Sistemas", sigla = "ADS"),
                    Curso(id = 3, nome = "Técnico em Informática Integrado", sigla = "TII")
                )
                cursoDao.insertAll(cursos)
            }

            // 3. Turmas
            if (turmaDao.count() == 0) {
                val turmas = listOf(
                    Turma(id = 1, cursoId = 1, nome = "BCC 1º sem"),
                    Turma(id = 2, cursoId = 1, nome = "BCC 3º sem"),
                    Turma(id = 3, cursoId = 1, nome = "BCC 5º sem"),
                    Turma(id = 4, cursoId = 2, nome = "ADS 1º sem"),
                    Turma(id = 5, cursoId = 2, nome = "ADS 3º sem"),
                    Turma(id = 6, cursoId = 3, nome = "Técnico 1º ano"),
                    Turma(id = 7, cursoId = 3, nome = "Técnico 2º ano")
                )
                turmaDao.insertAll(turmas)
            }

            // 4. Avisos iniciais de demonstracao: executa uma unica vez na historia do banco (RN07)
            val avisosJaSemeados = appMetadataDao.getValue(KEY_AVISOS_SEED_DONE) == "true"
            if (!avisosJaSemeados) {
                if (avisoDao.count() == 0) {
                    val agora = nowProvider()
                    val hoje = DateUtils.todayIso()
                    val amanha = DateUtils.tomorrowIso()
                    val seteDias = DateUtils.daysFromTodayIso(7)

                    val profAna = usuarioDao.findByEmail("ana@ifsp.edu.br")
                    val profCarlos = usuarioDao.findByEmail("carlos@ifsp.edu.br")
                    val caeUser = usuarioDao.findByEmail("cae@ifsp.edu.br")

                    val avisosSeed = listOf(
                        // HU02 Caso 01 - Aviso 1 de hoje (13:30): Aula cancelada BCC 3º sem
                        Aviso(
                            tipo = TipoAviso.AULA_CANCELADA,
                            turmaId = 2,
                            turmaNome = "BCC 3º sem",
                            data = hoje,
                            horaInicio = "13:30",
                            horaFim = "15:10",
                            mensagem = "Não haverá aula de Engenharia de Software devido a reunião pedagógica extraordinária.",
                            reposicaoData = seteDias,
                            reposicaoHora = "13:30",
                            autorId = profAna?.id ?: 3,
                            autorNome = profAna?.nome ?: "Profª. Ana Beatriz",
                            publicadoEm = agora,
                            isTardio = DateUtils.isAvisoTardio(hoje, "13:30", agoraTimestamp = agora)
                        ),
                        // HU02 Caso 01 - Aviso 2 de hoje (19:00): Aula cancelada ADS 1º sem
                        Aviso(
                            tipo = TipoAviso.AULA_CANCELADA,
                            turmaId = 4,
                            turmaNome = "ADS 1º sem",
                            data = hoje,
                            horaInicio = "19:00",
                            horaFim = "20:40",
                            mensagem = "Prof. Carlos em banca de TCC.",
                            autorId = profCarlos?.id ?: 4,
                            autorNome = profCarlos?.nome ?: "Prof. Carlos Alberto",
                            publicadoEm = agora,
                            isTardio = DateUtils.isAvisoTardio(hoje, "19:00", agoraTimestamp = agora)
                        ),
                        // HU02 Caso 01 - Aviso 3 de hoje (20:50): Outro aviso BCC 1º sem
                        Aviso(
                            tipo = TipoAviso.OUTRO,
                            turmaId = 1,
                            turmaNome = "BCC 1º sem",
                            data = hoje,
                            horaInicio = "20:50",
                            horaFim = "22:30",
                            mensagem = "Acolhimento aos ingressantes no auditório com a equipe do CAE.",
                            autorId = caeUser?.id ?: 5,
                            autorNome = caeUser?.nome ?: "CAE - Apoio ao Estudante",
                            publicadoEm = agora,
                            isTardio = DateUtils.isAvisoTardio(hoje, "20:50", agoraTimestamp = agora)
                        ),
                        // HU02 Caso 01 & Caso 04 - Aviso para amanha (19:00): Troca de aula ADS 1º sem
                        Aviso(
                            tipo = TipoAviso.TROCA_DE_AULA,
                            turmaId = 4,
                            turmaNome = "ADS 1º sem",
                            data = amanha,
                            horaInicio = "19:00",
                            horaFim = "20:40",
                            mensagem = "Troca de aula: Banco de Dados no lugar de Algoritmos.",
                            substituto = "Banco de Dados - Prof. Carlos, Lab 2",
                            autorId = profCarlos?.id ?: 4,
                            autorNome = profCarlos?.nome ?: "Prof. Carlos Alberto",
                            publicadoEm = agora,
                            isTardio = DateUtils.isAvisoTardio(amanha, "19:00", agoraTimestamp = agora)
                        )
                    )
                    avisoDao.insertAll(avisosSeed)
                }
                appMetadataDao.setValue(AppMetadata(KEY_AVISOS_SEED_DONE, "true"))
            }
        }
    }
}
