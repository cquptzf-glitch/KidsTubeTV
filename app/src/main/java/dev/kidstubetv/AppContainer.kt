package dev.kidstubetv

import android.content.Context
import dev.kidstubetv.data.SettingsStore
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Lightweight process-wide service container replacing scattered naked Threads
 * and repeated SettingsStore instantiations across Activities and Services.
 */
object AppContainer {
    private val threadCounter = AtomicInteger(1)

    val ioExecutor: ExecutorService = Executors.newFixedThreadPool(4) { runnable ->
        Thread(runnable, "kidstubetv-io-${threadCounter.getAndIncrement()}").apply {
            isDaemon = true
        }
    }

    @Volatile
    private var sharedStore: SettingsStore? = null

    fun settings(context: Context): SettingsStore {
        return sharedStore ?: synchronized(this) {
            sharedStore ?: SettingsStore(context.applicationContext).also { sharedStore = it }
        }
    }
}
