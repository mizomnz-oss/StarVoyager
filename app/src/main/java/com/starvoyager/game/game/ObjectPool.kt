package com.starvoyager.game.game

/**
 * Fixed-capacity, zero-GC object pool for 60fps Canvas gameplay.
 */
interface Poolable {
    var active: Boolean
}

class ObjectPool<T : Poolable>(
    capacity: Int,
    factory: () -> T
) {
    val items: ArrayList<T> = ArrayList<T>(capacity).apply {
        for (i in 0 until capacity) {
            add(factory())
        }
    }

    private var searchIndex = 0

    fun acquire(): T? {
        val size = items.size
        for (i in 0 until size) {
            val idx = (searchIndex + i) % size
            val item = items[idx]
            if (!item.active) {
                item.active = true
                searchIndex = (idx + 1) % size
                return item
            }
        }
        return null
    }

    fun clearAll() {
        for (i in 0 until items.size) {
            items[i].active = false
        }
        searchIndex = 0
    }
}
