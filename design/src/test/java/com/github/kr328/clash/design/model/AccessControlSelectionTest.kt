package com.github.kr328.clash.design.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccessControlSelectionTest {
    @Test
    fun batchActionsIgnoreSearchFilterAndAffectAllLoadedPackages() {
        val selected = mutableSetOf("matching.a", "loaded.hidden")
        val loaded = listOf("matching.a", "loaded.hidden", "matching.c")
        applyLoadedPackageSelection(selected, loaded, AccessControlBatchAction.Clear)
        assertEquals(emptySet<String>(), selected)

        applyLoadedPackageSelection(selected, loaded, AccessControlBatchAction.Invert)
        assertEquals(loaded.toSet(), selected)

        applyLoadedPackageSelection(selected, loaded, AccessControlBatchAction.Select)
        assertEquals(loaded.toSet(), selected)
    }

    @Test
    fun emptyVisibleActionDoesNotChangeHiddenSelection() {
        val selected = mutableSetOf("hidden.b")
        applyLoadedPackageSelection(selected, emptyList(), AccessControlBatchAction.Clear)
        applyLoadedPackageSelection(selected, emptyList(), AccessControlBatchAction.Invert)
        applyLoadedPackageSelection(selected, emptyList(), AccessControlBatchAction.Select)
        assertEquals(setOf("hidden.b"), selected)
    }

    @Test
    fun importReplacesOnlyLoadedPackagesAndPreservesHiddenOnNoMatch() {
        val selected = mutableSetOf("user.old", "hidden.system", "unavailable.old")
        val matched = replaceLoadedPackageSelection(
            selected,
            loadedPackages = listOf("user.old", "user.new"),
            requestedPackages = listOf("user.new", "unknown.app"),
        )
        assertEquals(setOf("user.new"), matched)
        assertEquals(setOf("hidden.system", "unavailable.old", "user.new"), selected)

        val before = selected.toSet()
        assertEquals(emptySet<String>(), replaceLoadedPackageSelection(selected, listOf("user.new"), listOf("unknown.app")))
        assertEquals(before, selected)
    }

    @Test
    fun parsingAcceptsOnlyBoundedPackageNameLines() {
        assertEquals(
            linkedSetOf("example.browser", "example.video"),
            parseAccessControlPackageNames("example.browser\r\nhttps://unknown.invalid\n example.video "),
        )
        assertEquals(emptySet<String>(), parseAccessControlPackageNames("not a package"))
        assertNull(parseAccessControlPackageNames(null))
        assertNull(parseAccessControlPackageNames("x".repeat(MAX_PACKAGE_LIST_CHARS + 1)))
    }

    @Test
    fun exportIncludesOnlySelectedLoadedPackages() {
        assertEquals(
            listOf("visible.a", "visible.c"),
            selectedLoadedPackages(
                setOf("visible.a", "hidden.b", "visible.c", "not.installed"),
                listOf("visible.a", "visible.c", "visible.c"),
            ),
        )
    }
}
