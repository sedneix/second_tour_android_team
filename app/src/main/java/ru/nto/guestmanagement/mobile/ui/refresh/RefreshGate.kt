package ru.nto.guestmanagement.mobile.ui.refresh

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch

/**
 * Защита от повторных обновлений.
 */
class RefreshGate {
    private var currentJob: Job? = null

    fun launch(scope: CoroutineScope, block: suspend () -> Unit): Job? {
        if (currentJob?.isActive == true) return null

        val newJob = scope.launch(start = CoroutineStart.LAZY) {
            try {
                block()
            } finally {
                if (currentJob === currentCoroutineContext()[Job]) {
                    currentJob = null
                }
            }
        }

        currentJob = newJob
        newJob.start()

        return newJob
    }

    fun cancel() {
        currentJob?.cancel()
        currentJob = null
    }
}
