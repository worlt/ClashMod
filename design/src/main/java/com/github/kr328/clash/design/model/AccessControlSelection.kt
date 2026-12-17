package com.github.kr328.clash.design.model

/** Package-name-only helpers keep selection and clipboard operations independent of Android UI. */
enum class AccessControlBatchAction { Select, Clear, Invert }

const val MAX_PACKAGE_LIST_CHARS = 64 * 1024
const val MAX_PACKAGE_LIST_LINES = 2048
private val PACKAGE_NAME = Regex("[A-Za-z_][A-Za-z0-9_]*(?:\\.[A-Za-z_][A-Za-z0-9_]*)+")

/** Returns null for absent or oversized input. Unknown and malformed lines are never retained. */
fun parseAccessControlPackageNames(text: String?): Set<String>? {
    if (text.isNullOrBlank() || text.length > MAX_PACKAGE_LIST_CHARS) return null
    val lines = text.lineSequence().take(MAX_PACKAGE_LIST_LINES + 1).toList()
    if (lines.size > MAX_PACKAGE_LIST_LINES) return null
    return lines.asSequence()
        .map(String::trim)
        .filter { PACKAGE_NAME.matches(it) }
        .toCollection(linkedSetOf())
}

/** Batch controls change all loaded package names, independent of the search filter. */
fun applyLoadedPackageSelection(
    selected: MutableSet<String>,
    visiblePackages: Collection<String>,
    action: AccessControlBatchAction,
) {
    for (packageName in visiblePackages) {
        when (action) {
            AccessControlBatchAction.Select -> selected.add(packageName)
            AccessControlBatchAction.Clear -> selected.remove(packageName)
            AccessControlBatchAction.Invert -> if (!selected.remove(packageName)) selected.add(packageName)
        }
    }
}

/** A successful import replaces only loaded packages; hidden and unavailable selections survive. */
fun replaceLoadedPackageSelection(
    selected: MutableSet<String>,
    loadedPackages: Collection<String>,
    requestedPackages: Collection<String>,
): Set<String> {
    val available = loadedPackages.toSet()
    val matched = requestedPackages.filterTo(linkedSetOf()) { it in available }
    if (matched.isNotEmpty()) {
        selected.removeAll(available)
        selected.addAll(matched)
    }
    return matched
}

fun selectedLoadedPackages(selected: Set<String>, loadedPackages: Collection<String>): List<String> =
    loadedPackages.distinct().filter(selected::contains)
