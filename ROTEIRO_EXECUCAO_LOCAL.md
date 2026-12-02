# Roteiro de Execução Local e Demonstração — IFSIGARD

Guia prático para compilar, testar, subir no emulador/dispositivo e demonstrar o aplicativo **IFSIGARD - Mural da Turma** localmente.

---

## 1. Pré-requisitos

- **Android Studio** (Koala, Ladybug ou superior)
- **Android SDK** configurado em `local.properties`:
  ```properties
  sdk.dir=C\:\\Users\\mario\\AppData\\Local\\Android\\Sdk
  ```
- **JDK 17 ou 21** (o arquivo `gradle.properties` já inclui `-Dfile.encoding=COMPAT` para compatibilidade do wrapper em caminhos com acento no Windows, como `Área de Trabalho`)
- **Emulador Android (API 24+)** ou smartphone Android com Depuração USB ativada
  - AVD disponível localmente nesta máquina: `Medium_Phone_API_37.0`

---

## 2. Opção A — Subir pelo Android Studio (Recomendado para Apresentação)

1. Abra o **Android Studio**.
2. Clique em **Open** e selecione a pasta:
   ```text
   C:\Users\mario\OneDrive\Área de Trabalho\agente-gemini\mural-aluno\3.Implementacao\mural-aluno-dev
   ```
3. Aguarde a sincronização automática do Gradle concluir.
4. Na barra superior, selecione o emulador **`Medium_Phone_API_37.0`** (ou o aparelho físico conectado via USB).
5. Clique em **Run** (`Shift + F10`) para compilar e iniciar o aplicativo.

---

## 3. Opção B — Subir pelo Terminal (PowerShell)

Abra o PowerShell na raiz do projeto Android:

```powershell
cd "C:\Users\mario\OneDrive\Área de Trabalho\agente-gemini\mural-aluno\3.Implementacao\mural-aluno-dev"
```

### 3.1. Rodar os testes unitários e gerar o APK de debug

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

> **Dica**: se estiver sem acesso à internet no local da apresentação, execute em modo offline:
> ```powershell
> .\gradlew.bat testDebugUnitTest assembleDebug --offline
> ```

O APK será gerado em:
`app\build\outputs\apk\debug\app-debug.apk`

### 3.2. Iniciar o emulador local (caso ainda não esteja aberto)

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd Medium_Phone_API_37.0
```

### 3.3. Instalar e abrir o APK no emulador ou celular (em outro terminal)

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb install -r "app\build\outputs\apk\debug\app-debug.apk"
& $adb shell monkey -p br.edu.ifsp.ifsigard -c android.intent.category.LAUNCHER 1
```

### 3.4. Resetar os dados do app antes da apresentação (opcional)

Para iniciar com o banco SQLite limpo e demonstrar a carga inicial (seed) do zero:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" shell pm clear br.edu.ifsp.ifsigard
```

---

## 4. Credenciais do Seed para Demonstração

Todos os usuários de demonstração usam a senha **`123`** (e também possuem atalhos rápidos no quadro *"Usuários para demonstração"* da tela de Login):

| Perfil | E-mail Institucional | Permissões |
|---|---|---|
| Aluna | `maria@aluno.ifsp.edu.br` | Apenas consulta e filtros no mural |
| Aluno | `lucas.silva@aluno.ifsp.edu.br` | Apenas consulta e filtros no mural |
| Professora | `ana@ifsp.edu.br` | Publica avisos; edita e exclui os próprios |
| Professor | `carlos@ifsp.edu.br` | Publica avisos; edita e exclui os próprios |
| CAE | `cae@ifsp.edu.br` | Publica avisos; edita e exclui os próprios |
| Coordenação | `coordenacao@ifsp.edu.br` | Publica avisos; edita e exclui os próprios |

---

## 5. Roteiro Rápido de Demonstração ao Vivo

1. **Validação de e-mail institucional (`RN01` / `UC01`)**
   - Tentar entrar com um e-mail fora dos domínios institucionais (ex.: `maria@gmail.com`) $\rightarrow$ exibe `"Use seu e-mail institucional"`.
   - Entrar com `maria@aluno.ifsp.edu.br` (senha `123`).
2. **Consulta e filtros como Aluna (`RN02` / `RN08` / `UC02`)**
   - Mostrar os 3 avisos de **Hoje** ordenados por horário (`13:30`, `19:00`, `20:50`) e o selo vermelho **Aviso tardio** (`RN06`).
   - Testar os filtros de **Turma** (ex.: `Técnico 1º ano`), **Data** (`Hoje`, `Amanhã`, `Outra data`) e **Horário** (`07:00–12:30`, `13:30–17:10`, `19:00–22:30`).
   - Destacar que a aluna não vê o botão `+ Novo aviso` nem `Editar`/`Excluir`.
3. **Reset de filtros e publicação como Servidora (`RN02` / `RN03` / `RN08` / `UC03`)**
   - Com algum filtro ativo na conta da Maria, clicar em sair no topo e entrar com `ana@ifsp.edu.br`.
   - Mostrar que o mural reabre limpo nos avisos de **Hoje** (`RN08`) e exibe `Editar`/`Excluir` apenas nos avisos publicados pela própria Ana (`RN07`).
   - Tocar em **`+ Novo aviso`**, tocar no campo de **Turma** para abrir a lista, preencher um aviso (opcionalmente com reposição para validar a exibição em `dd/MM/aaaa`) e publicar.
4. **Edição e exclusão definitiva (`RN07` / `UC03`)**
   - Editar ou excluir o aviso criado (mostrando o diálogo de confirmação) e confirmar que ele sai do mural imediatamente e não retorna ao reabrir o app.
