package br.edu.ifsp.ifsigard.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.withTransaction
import br.edu.ifsp.ifsigard.data.dao.AppMetadataDao
import br.edu.ifsp.ifsigard.data.dao.AvisoDao
import br.edu.ifsp.ifsigard.data.dao.CursoDao
import br.edu.ifsp.ifsigard.data.dao.TurmaDao
import br.edu.ifsp.ifsigard.data.dao.UsuarioDao
import br.edu.ifsp.ifsigard.data.entity.AppMetadata
import br.edu.ifsp.ifsigard.data.entity.Aviso
import br.edu.ifsp.ifsigard.data.entity.Curso
import br.edu.ifsp.ifsigard.data.entity.Turma
import br.edu.ifsp.ifsigard.data.entity.Usuario
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * ============================================================================
 * RELATORIO DE CODIGO - ETAPA 4: Banco de Dados Local
 * Arquivo: AppDatabase.kt
 * O que faz: Cria e abre o arquivo do banco de dados SQLite no aparelho
 * ("ifsigard_mural.db") e dispara o carregamento inicial de dados.
 * ============================================================================
 */
@Database(
    entities = [Usuario::class, Curso::class, Turma::class, Aviso::class, AppMetadata::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun usuarioDao(): UsuarioDao
    abstract fun cursoDao(): CursoDao
    abstract fun turmaDao(): TurmaDao
    abstract fun avisoDao(): AvisoDao
    abstract fun appMetadataDao(): AppMetadataDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /*
         * Funcao: getDatabase
         * O que faz: Garante que exista apenas uma conexao aberta com o banco no
         * aplicativo inteiro e pede para carregar os dados iniciais.
         */
        fun getDatabase(context: Context, scope: CoroutineScope = CoroutineScope(Dispatchers.IO)): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ifsigard_mural.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance ->
                        INSTANCE = instance
                        scope.launch {
                            ensureSeeded(instance)
                        }
                    }
            }
        }

        /*
         * Funcao: ensureSeeded
         * O que faz: Executa a carga inicial dentro de uma transacao segura para
         * evitar falhas ou dados pela metade no banco.
         */
        suspend fun ensureSeeded(database: AppDatabase) = withContext(Dispatchers.IO) {
            try {
                database.withTransaction {
                    SeedManager.ensureSeeded(
                        usuarioDao = database.usuarioDao(),
                        cursoDao = database.cursoDao(),
                        turmaDao = database.turmaDao(),
                        avisoDao = database.avisoDao(),
                        appMetadataDao = database.appMetadataDao()
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
