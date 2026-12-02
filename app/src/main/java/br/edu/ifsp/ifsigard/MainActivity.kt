package br.edu.ifsp.ifsigard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import br.edu.ifsp.ifsigard.data.local.AppDatabase
import br.edu.ifsp.ifsigard.data.repository.MuralRepository
import br.edu.ifsp.ifsigard.ui.navigation.AppNavGraph
import br.edu.ifsp.ifsigard.ui.theme.IFSIGARDTheme

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 1: Entrada do Aplicativo
 * Arquivo: MainActivity.kt
 * O que faz: E a primeira tela aberta pelo Android quando o usuario toca no
 * icone do app. Ela prepara o banco de dados local e exibe a navegacao inicial.
 * ============================================================================
 */
class MainActivity : ComponentActivity() {

    private lateinit var repository: MuralRepository

    /*
     * Funcao: onCreate
     * O que faz: Abre o banco de dados no celular, cria o repositorio de dados e
     * desenha a tela inicial usando o tema visual do IFSP.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val database = AppDatabase.getDatabase(applicationContext, lifecycleScope)
        repository = MuralRepository(database)

        setContent {
            IFSIGARDTheme {
                AppNavGraph(repository = repository)
            }
        }
    }
}
