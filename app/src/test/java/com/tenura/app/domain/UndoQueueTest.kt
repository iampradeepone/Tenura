package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class UndoQueueTest {
    @Test fun offerShowsTheEntry() {
        val q = UndoQueue<String>()
        val (e, prev) = q.offer("Expense deleted", "restore-7")
        assertNull(prev)
        assertSame(e, q.current)
        assertEquals("restore-7", e.payload)
    }

    @Test fun aNewOfferHandsBackThePreviousOneToFinalise() {
        val q = UndoQueue<String>()
        val (first, _) = q.offer("Unit deleted", "a")
        val (second, prev) = q.offer("Property deleted", "b")
        assertSame(first, prev)
        assertSame(second, q.current)
        assertNull("the replaced entry can't be undone any more", q.take(first.id))
    }

    @Test fun takeRemovesExactlyOnce() {
        val q = UndoQueue<String>()
        val (e, _) = q.offer("Payment reversed", "x")
        assertSame(e, q.take(e.id))
        assertNull(q.current)
        assertNull("undo and timeout can't both run", q.take(e.id))
    }

    @Test fun plainMessagesHaveNoPayload() {
        val q = UndoQueue<String>()
        val (e, _) = q.offer("Expense restored", null)
        assertNull(e.payload)
    }

    @Test fun idsKeepIncreasing() {
        val q = UndoQueue<Int>()
        val a = q.offer("a", 1).first.id
        val b = q.offer("b", 2).first.id
        assert(b > a)
    }
}
