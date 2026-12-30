package dev.tlong.biodex.ui.photoviewer

import dev.tlong.biodex.data.usage.Action
import org.junit.Assert.*
import org.junit.Test

class PendingRemovalsTest {
    @Test fun independentUndoWindows() {
        val pending = PendingRemovals()
        val actions = mutableListOf<Action>()
        pending.enqueue("one", Removal.DELETE)
        val first = requireNotNull(pending.current)
        pending.enqueue("one", Removal.DELETE)
        pending.enqueue("two", Removal.UNLINK)
        pending.undo(first) { actions.add(it) }
        pending.undo(first) { fail() }
        assertEquals("two", pending.current?.id)
        pending.open("other", { fail() }) {}
        assertEquals("two", pending.current?.id)
        pending.open("two", { actions.add(it) }) { assertNull(pending.current) }
        assertEquals(listOf(Action.UNDO_DELETE, Action.UNDO_UNLINK), actions)
    }
}
