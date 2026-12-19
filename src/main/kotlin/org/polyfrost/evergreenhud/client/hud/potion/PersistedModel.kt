package org.polyfrost.evergreenhud.client.hud.potion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Editor state stored as one string config property. [sync] loads it when the property changes, and every
 * edit calls [changed], which encodes the state and passes it to [persist].
 */
abstract class PersistedModel<T>(private val encode: (T) -> String, private val decode: (String) -> T) {
    var revision by mutableStateOf(0)
        private set

    var persist: (String) -> Unit = {}

    private var encoded = ""

    protected abstract fun snapshot(): T

    protected abstract fun load(value: T)

    fun sync(data: String) {
        if (data == encoded) return
        load(decode(data))
        encoded = data
        revision++
    }

    fun changed() {
        encoded = encode(snapshot())
        revision++
        persist(encoded)
    }

    protected fun <M : PersistedModel<T>> copyInto(copy: M): M = copy.also { it.sync(encode(snapshot())) }
}
