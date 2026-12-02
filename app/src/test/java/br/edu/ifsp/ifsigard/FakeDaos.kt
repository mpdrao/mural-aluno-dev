package br.edu.ifsp.ifsigard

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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeUsuarioDao : UsuarioDao {
    private val items = mutableListOf<Usuario>()
    private var nextId = 1L

    override suspend fun findByEmail(email: String): Usuario? =
        items.find { it.email == email }

    override suspend fun findById(id: Long): Usuario? =
        items.find { it.id == id }

    override suspend fun insert(usuario: Usuario): Long {
        val assigned = if (usuario.id == 0L) usuario.copy(id = nextId++) else usuario
        items.removeAll { it.id == assigned.id }
        items.add(assigned)
        return assigned.id
    }

    override suspend fun insertAll(usuarios: List<Usuario>) {
        usuarios.forEach { insert(it) }
    }

    override suspend fun count(): Int = items.size
}

class FakeCursoDao : CursoDao {
    private val flow = MutableStateFlow<List<Curso>>(emptyList())

    override fun getAll(): Flow<List<Curso>> = flow.map { it.sortedBy { c -> c.nome } }

    override suspend fun insertAll(cursos: List<Curso>) {
        val map = flow.value.associateBy { it.id }.toMutableMap()
        cursos.forEach { map[it.id] = it }
        flow.value = map.values.toList()
    }

    override suspend fun count(): Int = flow.value.size
}

class FakeTurmaDao : TurmaDao {
    private val flow = MutableStateFlow<List<Turma>>(emptyList())

    override fun getAll(): Flow<List<Turma>> = flow.map { it.sortedBy { t -> t.nome } }

    override suspend fun getAllList(): List<Turma> = flow.value.sortedBy { it.nome }

    override suspend fun findById(id: Long): Turma? = flow.value.find { it.id == id }

    override suspend fun insertAll(turmas: List<Turma>) {
        val map = flow.value.associateBy { it.id }.toMutableMap()
        turmas.forEach { map[it.id] = it }
        flow.value = map.values.toList()
    }

    override suspend fun count(): Int = flow.value.size
}

class FakeAvisoDao : AvisoDao {
    private val flow = MutableStateFlow<List<Aviso>>(emptyList())
    private var nextId = 1L

    var throwOnInsert = false
    var throwOnUpdate = false
    var throwOnDelete = false

    override fun getAllFlow(): Flow<List<Aviso>> =
        flow.map { it.sortedWith(compareBy({ a -> a.data }, { a -> a.horaInicio })) }

    override suspend fun getAllList(): List<Aviso> =
        flow.value.sortedWith(compareBy({ it.data }, { it.horaInicio }))

    override suspend fun findById(id: Long): Aviso? = flow.value.find { it.id == id }

    override suspend fun insert(aviso: Aviso): Long {
        if (throwOnInsert) throw RuntimeException("Simulated SQLite insert failure")
        val assigned = if (aviso.id == 0L) aviso.copy(id = nextId++) else aviso
        flow.value = flow.value.filterNot { it.id == assigned.id } + assigned
        return assigned.id
    }

    override suspend fun insertAll(avisos: List<Aviso>) {
        avisos.forEach { insert(it) }
    }

    override suspend fun update(aviso: Aviso) {
        if (throwOnUpdate) throw RuntimeException("Simulated SQLite update failure")
        flow.value = flow.value.map { if (it.id == aviso.id) aviso else it }
    }

    override suspend fun delete(aviso: Aviso) {
        if (throwOnDelete) throw RuntimeException("Simulated SQLite delete failure")
        flow.value = flow.value.filterNot { it.id == aviso.id }
    }

    override suspend fun count(): Int = flow.value.size
}

class FakeAppMetadataDao : AppMetadataDao {
    private val store = mutableMapOf<String, String>()

    override suspend fun getValue(chave: String): String? = store[chave]

    override suspend fun setValue(metadata: AppMetadata) {
        store[metadata.chave] = metadata.valor
    }
}
