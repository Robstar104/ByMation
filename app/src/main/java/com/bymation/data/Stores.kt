package com.bymation.data

import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

val AppJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    classDiscriminator = "type"
    prettyPrint = false
}

/**
 * Kleiner, robuster Speicher: hält den Zustand als [StateFlow] im Speicher und
 * schreibt jede Änderung atomar als JSON-Datei (Daten bleiben auf dem Gerät).
 */
class JsonStore<T>(
    file: File,
    private val serializer: KSerializer<T>,
    default: () -> T,
) {
    private val atomicFile = AtomicFile(file)
    private val lock = Any()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val writer = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    private val _state = MutableStateFlow(load() ?: default())
    val state: StateFlow<T> = _state.asStateFlow()
    val value: T get() = _state.value

    private fun load(): T? = try {
        if (!atomicFile.baseFile.exists()) null
        else AppJson.decodeFromString(serializer, String(atomicFile.readFully(), Charsets.UTF_8))
    } catch (e: Exception) {
        Log.w("ByMation", "Konnte ${atomicFile.baseFile.name} nicht lesen", e)
        null
    }

    fun update(transform: (T) -> T): T = synchronized(lock) {
        val next = transform(_state.value)
        if (next != _state.value) {
            _state.value = next
            writer.launch { persist(next) }
        }
        next
    }

    private fun persist(value: T) {
        val stream = try {
            atomicFile.startWrite()
        } catch (e: Exception) {
            Log.w("ByMation", "Schreiben fehlgeschlagen", e)
            return
        }
        try {
            stream.write(AppJson.encodeToString(serializer, value).toByteArray(Charsets.UTF_8))
            atomicFile.finishWrite(stream)
        } catch (e: Exception) {
            atomicFile.failWrite(stream)
            Log.w("ByMation", "Schreiben fehlgeschlagen", e)
        }
    }
}

class AutomationRepository(dir: File, private val onChanged: (List<Automation>) -> Unit) {
    private val store = JsonStore(
        File(dir, "automations.json"),
        ListSerializer(Automation.serializer()),
    ) { emptyList() }

    val automations: StateFlow<List<Automation>> = store.state
    val all: List<Automation> get() = store.value

    fun get(id: String): Automation? = store.value.firstOrNull { it.id == id }

    fun upsert(automation: Automation) = mutate { list ->
        val index = list.indexOfFirst { it.id == automation.id }
        if (index >= 0) list.toMutableList().apply { this[index] = automation } else list + automation
    }

    fun delete(id: String) = mutate { list -> list.filterNot { it.id == id } }

    fun setEnabled(id: String, enabled: Boolean) = mutate { list ->
        list.map { if (it.id == id) it.copy(enabled = enabled) else it }
    }

    fun duplicate(id: String): Automation? {
        val source = get(id) ?: return null
        val copy = source.copy(
            id = newId(),
            name = "${source.name} (Kopie)",
            createdAt = System.currentTimeMillis(),
            lastRunAt = null,
            runCount = 0,
        )
        mutate { list ->
            val index = list.indexOfFirst { it.id == id }
            list.toMutableList().apply { add(index + 1, copy) }
        }
        return copy
    }

    fun move(id: String, delta: Int) = mutate { list ->
        val from = list.indexOfFirst { it.id == id }
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (from < 0 || from == to) list else list.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun markRun(id: String) {
        store.update { list ->
            list.map {
                if (it.id == id) it.copy(lastRunAt = System.currentTimeMillis(), runCount = it.runCount + 1) else it
            }
        }
    }

    private fun mutate(transform: (List<Automation>) -> List<Automation>) {
        val next = store.update(transform)
        onChanged(next)
    }
}

class LogRepository(dir: File) {
    private val store = JsonStore(
        File(dir, "log.json"),
        ListSerializer(LogEntry.serializer()),
    ) { emptyList() }

    val entries: StateFlow<List<LogEntry>> = store.state

    fun add(entry: LogEntry) {
        store.update { (listOf(entry) + it).take(MAX_ENTRIES) }
    }

    fun clear() {
        store.update { emptyList() }
    }

    private companion object {
        const val MAX_ENTRIES = 300
    }
}

class SettingsRepository(dir: File, private val onChanged: (AppSettings) -> Unit) {
    private val store = JsonStore(File(dir, "settings.json"), AppSettings.serializer()) { AppSettings() }

    val settings: StateFlow<AppSettings> = store.state
    val value: AppSettings get() = store.value

    fun update(transform: (AppSettings) -> AppSettings) {
        onChanged(store.update(transform))
    }
}
