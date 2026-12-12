package com.gamut.settings

internal data class ExistingUserValue(
    val since: Int,
    val file: String,
    val key: String,
    val value: Any,
)

internal interface DefaultsStore {
    fun contains(
        file: String,
        key: String,
    ): Boolean

    fun put(
        file: String,
        key: String,
        value: Any,
    )
}

internal object DefaultsPlan {
    fun run(
        existingInstall: Boolean,
        appliedVersion: Int,
        currentVersion: Int,
        entries: List<ExistingUserValue>,
        store: DefaultsStore,
    ): Int {
        if (appliedVersion >= currentVersion) return appliedVersion
        if (existingInstall) {
            for (e in entries) {
                if (e.since <= appliedVersion || e.since > currentVersion) continue
                if (!store.contains(e.file, e.key)) store.put(e.file, e.key, e.value)
            }
        }
        return currentVersion
    }
}
