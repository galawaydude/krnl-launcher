package com.krnl.launcher.util

import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArrayList

class StateHolder<T>(initial: T) {
    @Volatile
    private var current: T = initial
    private val listeners = CopyOnWriteArrayList<(T) -> Unit>()
    private val main = Handler(Looper.getMainLooper())

    var value: T
        get() = current
        set(next) {
            if (current == next) return
            current = next
            dispatch(next)
        }

    fun update(transform: (T) -> T) {
        val next = synchronized(this) {
            val updated = transform(current)
            if (updated == current) return
            current = updated
            updated
        }
        dispatch(next)
    }

    fun observe(listener: (T) -> Unit): () -> Unit {
        listeners.add(listener)
        listener(current)
        return { listeners.remove(listener) }
    }

    private fun dispatch(v: T) {
        if (listeners.isEmpty()) return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            for (l in listeners) l(v)
        } else {
            main.post {
                val latest = current
                for (l in listeners) l(latest)
            }
        }
    }
}
