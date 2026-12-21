package com.vectorfall.game.engine

/**
 * Zero-GC fixed-capacity object pool for hot-path entities (particles, bullets, enemies).
 */
class ObjectPool<T>(
    val capacity: Int,
    factory: () -> T
) {
    @PublishedApi internal val items: MutableList<T> = ArrayList(capacity)
    @PublishedApi internal val activeFlags = BooleanArray(capacity)
    var activeCount: Int = 0
        private set

    init {
        for (i in 0 until capacity) {
            items.add(factory())
        }
    }

    fun obtain(): T? {
        if (activeCount >= capacity) return null
        for (i in 0 until capacity) {
            if (!activeFlags[i]) {
                activeFlags[i] = true
                activeCount++
                return items[i]
            }
        }
        return null
    }

    fun releaseAt(index: Int) {
        if (index in 0 until capacity && activeFlags[index]) {
            activeFlags[index] = false
            activeCount--
        }
    }

    fun clear() {
        for (i in 0 until capacity) {
            activeFlags[i] = false
        }
        activeCount = 0
    }

    inline fun forEachActive(action: (index: Int, item: T) -> Unit) {
        for (i in 0 until capacity) {
            if (activeFlags[i]) {
                action(i, items[i])
            }
        }
    }

    fun isActive(index: Int): Boolean = index in 0 until capacity && activeFlags[index]

    fun getUnchecked(index: Int): T = items[index]
}
