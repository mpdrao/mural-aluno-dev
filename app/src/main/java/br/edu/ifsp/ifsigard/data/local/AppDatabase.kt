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
