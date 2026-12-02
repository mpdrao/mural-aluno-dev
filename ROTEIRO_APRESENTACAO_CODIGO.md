# Roteiro Técnico de Apresentação — IFSIGARD (Mural da Turma)

Documento de apoio para a apresentação do código-fonte e da arquitetura do aplicativo Android **IFSIGARD - Mural da Turma**.

---

## 1. Visão Geral da Arquitetura

O projeto utiliza a arquitetura **MVVM (Model-View-ViewModel)** com **injeção de dependências manual** e fluxo unidirecional de dados:

```text
Composables (Screens / Components)
        │  observam estado (collectAsState / State) e disparam eventos
        ▼
ViewModels (AuthViewModel, MuralViewModel, AvisoFormViewModel)
        │  validam formulário, gerenciam filtros e estado da UI
        ▼
MuralRepository (camada única de regras de negócio e sessão)
        │  centraliza RN01–RN09, Result<T> e tratamento de exceções
        ▼
Room DAOs (UsuarioDao, CursoDao, TurmaDao, AvisoDao, AppMetadataDao)
        │  expõem Flow reativo e queries suspend
        ▼
AppDatabase (SQLite local: ifsigard_mural.db, versão 3)
```

### Stack e Configuração (`gradle/libs.versions.toml` e `app/build.gradle.kts`)
- **Linguagem**: Kotlin `2.0.0` (JVM target `17`)
- **Android Gradle Plugin**: `8.4.2` (`compileSdk = 34`, `targetSdk = 34`, `minSdk = 24`)
- **UI**: Jetpack Compose (BOM `2024.06.00`) com Material Design 3 e Navigation Compose `2.7.7`
- **Persistência**: Room `2.6.1` com KSP (`2.0.0-1.0.21`)
- **Testes**: JUnit `4.13.2` + `kotlinx-coroutines-test` `1.7.3`

---

## 2. Ponto de Entrada, Navegação e Tema

### `MainActivity.kt`
- Ponto de entrada definido no `AndroidManifest.xml`.
- Inicializa o singleton `AppDatabase.getDatabase(applicationContext, lifecycleScope)`, instancia o `MuralRepository(database)` e renderiza o tema `IFSIGARDTheme` envolvendo o `AppNavGraph`.

### `ui/navigation/NavGraph.kt`
- Define as 3 rotas do aplicativo na sealed class `Screen`:
  - `login`
  - `mural`
  - `aviso_form?avisoId={avisoId}` (usada tanto para publicar `0L` quanto para editar `id > 0`)
- Observa a sessão ativa via `repository.currentUser.collectAsState()`. Se `currentUser == null`, redireciona para a tela de login.
- Instancia `AuthViewModel` e `MuralViewModel` com `rememberViewModel` e cria um `AvisoFormViewModel` por chave (`"aviso_form_$avisoId"`), isolando cada formulário aberto.
- No callback `onLogout`, executa `muralViewModel.resetFiltros()` e encerra a sessão limpando a pilha (`popUpTo(0)`).

### `ui/theme/` (`Color.kt`, `Theme.kt`, `Type.kt`)
- Centraliza a paleta institucional do IFSP:
  - `IfGreen` (`#2F9E41`) e `IfGreenDark` (`#1E6B2C`) para identidade principal e ações primárias.
  - `IfRed` (`#C8191E`) para `Aula cancelada`, selo `Aviso tardio`, erros e exclusão.
  - `IfAmber` (`#E65100`) para `Troca de aula`.
  - `IfGray` (`#757575`) para `Outro aviso`.
- `IFSIGARDTheme` configura o `lightColorScheme` do Material 3 com `Typography`.

---

## 3. Camada de Dados (`data/`)

### Entidades (`data/entity/`)
- **`Usuario.kt`**: Entidade `usuarios` com `id`, `nome`, `email`, `senha` e `perfil: PerfilUsuario` (`ALUNO`, `PROFESSOR`, `CAE`, `COORDENACAO`). O método `isServidor()` retorna `perfil != PerfilUsuario.ALUNO`, controlando permissões de publicação (`RN02`).
- **`Curso.kt`**: Entidade `cursos` (`id`, `nome`, `sigla`).
- **`Turma.kt`**: Entidade `turmas` vinculada a `Curso` via `ForeignKey` (`cursoId`, `onDelete = CASCADE`) e índice em `cursoId`.
- **`Aviso.kt`**: Entidade `avisos` com `tipo: TipoAviso` (`AULA_CANCELADA`, `TROCA_DE_AULA`, `OUTRO`), `turmaId`, `turmaNome`, `data` (`yyyy-MM-dd`), `horaInicio` e `horaFim` (`HH:mm`), `mensagem` (máximo 200 caracteres), `substituto`, `reposicaoData`, `reposicaoHora`, `autorId`, `autorNome`, `publicadoEm` e `isTardio`.
- **`AppMetadata.kt`**: Tabela chave-valor `app_metadata` usada para registrar que a carga inicial de avisos já foi realizada.

### DAOs (`data/dao/`)
- **`AvisoDao.kt`**: Expõe `getAllFlow(): Flow<List<Aviso>>` ordenado por `data ASC, horaInicio ASC` (`RN08`), além de `getAllList()`, `findById()`, `insert()`, `insertAll()`, `update()`, `delete()` e `count()`.
- **`UsuarioDao.kt`**: Consultas por `email` (`findByEmail`) e `id` (`findById`), inserções e contagem.
- **`CursoDao.kt` e `TurmaDao.kt`**: Consultas reativas (`Flow`) e pontuais (`suspend`) ordenadas por `nome ASC`.
- **`AppMetadataDao.kt`**: Leitura e gravação de metadados (`getValue`, `setValue`).

### Banco Local, Conversores e Carga Inicial (`data/local/`)
- **`Converters.kt`**: `@TypeConverter` para serializar e desserializar os enums `PerfilUsuario` e `TipoAviso` no SQLite.
- **`AppDatabase.kt`**: Configura o `RoomDatabase` (`ifsigard_mural.db`, versão `3`, `fallbackToDestructiveMigration()`) e encapsula a chamada de `SeedManager.ensureSeeded` dentro de `database.withTransaction`.
- **`SeedManager.kt`**:
  - Protegido por `Mutex` (`seedMutex.withLock`) para impedir execuções paralelas na abertura do aplicativo.
  - Popula inicialmente: 6 usuários (`@aluno.ifsp.edu.br` e `@ifsp.edu.br`), 3 cursos (`BCC`, `ADS`, `TII`), 7 turmas e 4 avisos de demonstração (3 de hoje e 1 de amanhã).
  - Calcula `isTardio` dinamicamente para todos os 4 avisos via `DateUtils.isAvisoTardio(...)` usando o mesmo timestamp `agora` em `publicadoEm`.
  - Grava `initial_avisos_seeded = "true"` em `app_metadata`. Mesmo que o autor exclua todos os avisos do dia, o seed **não** recria os avisos ao reabrir o app (`RN07`).

### Repositório (`data/repository/MuralRepository.kt`)
- Centraliza as regras de negócio (`RN01` a `RN09`) e mantém o usuário autenticado em `_currentUser: MutableStateFlow<Usuario?>`.
- Recebe os DAOs no construtor primário (e `AppDatabase` no construtor secundário), facilitando a injeção de DAOs falsos nos testes unitários.
- **`login(email, senha)`**: Valida campos obrigatórios, delega a validação de formato e domínio institucional (`@aluno.ifsp.edu.br` / `@ifsp.edu.br`) para `InputValidators`, aguarda o seed e verifica e-mail/senha no banco.
- **`salvarAviso(...)`**:
  - Verifica `autor.isServidor()` (`RN02`), campos obrigatórios e limite de 200 caracteres + substituto em trocas de aula (`RN03`).
  - Valida datas estritamente via `DateUtils.parseToIsoOrNull` e checa `RN04` (não no passado).
  - Valida formato de hora e ordem numérica via `DateUtils.isHoraFimValida` (`RN05`).
  - Valida reposição opcional: data posterior à do aviso e até `18/12/2026` (`RN09`).
  - Na criação, calcula `isTardio` com o instante atual; na edição, verifica autoria (`RN07`) e recalcula `isTardio` preservando `avisoExistente.publicadoEm` (`RN06`).
- **`excluirAviso(aviso, solicitante)`**: Garante `aviso.autorId == solicitante.id` (`RN07`) e remove do banco.
- **Tratamento de falhas (`UC03` fluxo 5a)**: Todas as operações de banco usam `try/catch` (relançando `CancellationException`) para retornar `Result.failure` com mensagens amigáveis (`"Não foi possível salvar. Tente novamente."` e `"Não foi possível excluir. Tente novamente."`) sem fechar o aplicativo.

---

## 4. Utilitários (`util/`)

### `InputValidators.kt`
- `validarEmailInstitucional(email)`: Regra única compartilhada por `AuthViewModel` e `MuralRepository`. Exige `@` único, parte local e domínio válidos e sufixo `@aluno.ifsp.edu.br` ou `@ifsp.edu.br` (`RN01`).

### `DateUtils.kt`
- Instancia `SimpleDateFormat` por chamada com `Locale.ROOT` e `isLenient = false`, evitando tanto condições de corrida entre threads quanto o rollover silencioso de datas inválidas (como `"35/12/2026"`).
- `parseToIsoOrNull()` e `isValidDate()`: Aceitam estritamente `dd/MM/yyyy` ou `yyyy-MM-dd` válidos no calendário.
- `formatBr()` e `formatForDisplay()`: Convertem datas ISO para `dd/MM/yyyy` ou rótulos amigáveis (`"Hoje"`, `"Amanhã"`).
- `timeToMinutes()` e `isHoraFimValida()`: Comparam horários numericamente em minutos (`RN05`).
- `isAvisoTardio()`: Verifica se a antecedência até o início da aula é menor que 24 horas (`RN06`).

---

## 5. Camada de Apresentação (`ui/`)

### Login — `AuthViewModel.kt` + `LoginScreen.kt` (T1)
- `AuthViewModel` mantém `email`, `senha`, `isLoading` e erros individuais (`erroEmail`, `erroSenha`, `erroGeral`).
- Valida o e-mail via `InputValidators` e a senha antes de disparar a coroutine de login.
- `LoginScreen` exibe os erros logo abaixo de cada `OutlinedTextField` e inclui o bloco **"Usuários para demonstração (Seed)"** para preencher rapidamente os perfis de teste.

### Mural — `MuralViewModel.kt` + `MuralScreen.kt` + `AvisoCard.kt` (T2)
- `MuralViewModel` mantém `turmas` e `todosAvisos` como `StateFlow` e combina `todosAvisos` com 4 `MutableStateFlow` de filtro (`_filtroTurmaId`, `_filtroData`, `_dataEspecificaIso`, `_filtroHorario`) usando `combine(...)` para expor `avisos: StateFlow<List<Aviso>>`.
- `FiltroData`: `HOJE` (padrão), `AMANHA`, `OUTRA_DATA` (via `DatePickerDialog`), `TODOS`.
- `FiltroHorario`: `TODOS`, `MANHA` (`07:00–12:30`), `TARDE` (`13:30–17:10`), `NOITE` (`19:00–22:30`).
- No `init`, observa `repository.currentUser` e executa `resetFiltros()` automaticamente sempre que o usuário sai ou troca de conta (`RN08`).
- `MuralScreen` coleta `viewModel.avisos.collectAsState()`, garantindo atualização automática do mural quando avisos são publicados, editados ou excluídos.
- Exibe o FAB `+ Novo aviso` apenas se `usuarioLogado.isServidor()` (`RN02`), confirma exclusões com `AlertDialog` formatando a data com `DateUtils.formatForDisplay` e exibe feedbacks via `SnackbarHost`.
- `AvisoCard` renderiza chip do tipo, data/horário/autor, mensagem, bloco de substituto (em trocas), badge vermelho `Aviso tardio` (`RN06`), `BadgeReposicao` formatado em `dd/MM/yyyy` (`RN09`) e os botões `Editar` e `Excluir` visíveis apenas para `isAutor` (`RN07`).

### Formulário de Aviso — `AvisoFormViewModel.kt` + `AvisoFormScreen.kt` (T3)
- Atende tanto à criação (`avisoId == 0L`) quanto à edição (`avisoId > 0L` via `carregarAviso(id)`, preenchendo datas com `DateUtils.formatBr`).
- `AvisoFormViewModel.validar()` verifica cada campo individualmente (`erroTurma`, `erroData`, `erroHoraInicio`, `erroHoraFim`, `erroMensagem`, `erroSubstituto`, `erroReposicao`) antes de chamar `repository.salvarAviso`.
- `AvisoFormScreen` usa `ExposedDropdownMenuBox` com `Modifier.menuAnchor()` para abrir a lista de turmas ao tocar em qualquer parte do campo, além de `DatePickerDialog` (formato `dd/MM/yyyy`), `TimePickerDialog` (formato `HH:mm`) e contador `0/200` caracteres.

---

## 6. Testes Automatizados (`app/src/test/`)

- **`FakeDaos.kt`**: Implementações em memória de `UsuarioDao`, `CursoDao`, `TurmaDao`, `AvisoDao` (com `MutableStateFlow` reativo e flags `throwOnInsert`, `throwOnUpdate`, `throwOnDelete`) e `AppMetadataDao`.
- **`BusinessRulesTest.kt`**: Suíte com 8 testes que exercitam diretamente as classes reais do aplicativo (`AuthViewModel`, `MuralViewModel`, `AvisoFormViewModel`, `MuralRepository`, `SeedManager` e `DateUtils`), cobrindo `RN01` a `RN09`, concorrência no seed, não recriação de avisos excluídos, reatividade do mural, reset de filtros no logout, datas inválidas e tratamento de falha de banco.

---

## 7. Ponto Mais Complexo para Explicar à Banca

O trecho tecnicamente mais sofisticado é o **fluxo reativo do Mural combinado com o controle único e thread-safe do seed**:

> *"O mural usa um fluxo reativo contínuo do SQLite até a tela (`Room → StateFlow → Compose`): quando alguém publica ou exclui um aviso, a lista atualiza sozinha sem recarregar a tela. Para evitar duplicações na abertura do app, a carga inicial roda uma única vez dentro de uma transação protegida por trava (`Mutex`) e registra uma marca no banco, garantindo que um aviso excluído pelo autor nunca volte. Além disso, o cálculo do selo de aviso tardio (`RN06`) usa sempre a data original da publicação (`publicadoEm`), para que uma simples edição perto da aula não altere indevidamente o status do aviso."*
