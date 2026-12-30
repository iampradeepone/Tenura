package com.tenura.app.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.ui.components.UndoCenter
import com.tenura.app.ui.components.UndoSnackbarHost
import com.tenura.app.ui.theme.TenuraTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

/** 3.11: deleting happens at once and the bar offers Undo, instead of "Are you sure?" first. */
@RunWith(AndroidJUnit4::class)
class UndoUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun undoPutsItBackAndSaysSo() {
        val undone = AtomicInteger()
        val finalised = AtomicInteger()
        compose.setContent { TenuraTheme(sceneMotion = false) { UndoSnackbarHost() } }
        compose.runOnUiThread {
            UndoCenter.offer("Expense deleted", "Expense restored", finalise = { finalised.incrementAndGet() }) { undone.incrementAndGet() }
        }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Expense deleted")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Expense restored")).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, undone.get())
        assertEquals("an undone change is never finalised", 0, finalised.get())
    }

    @Test fun aNewDeleteFinalisesThePreviousOne() {
        val finalised = AtomicInteger()
        compose.setContent { TenuraTheme(sceneMotion = false) { UndoSnackbarHost() } }
        compose.runOnUiThread {
            UndoCenter.offer("Document deleted", "Document restored", finalise = { finalised.incrementAndGet() }) { }
            UndoCenter.offer("Unit 101 deleted", "Unit 101 restored") { }
        }
        compose.waitUntil(5_000) { finalised.get() == 1 }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Unit 101 deleted")).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(compose.onAllNodes(hasText("Document deleted")).fetchSemanticsNodes().isEmpty())
    }

    @Test fun finishingAnUndoDoesNotReplaceTheNextDelete() {
        val finishRestore = CompletableDeferred<Unit>()
        val finalised = AtomicInteger()
        compose.setContent { TenuraTheme(sceneMotion = false) { UndoSnackbarHost() } }
        compose.runOnUiThread {
            UndoCenter.offer("Expense deleted", "Expense restored") { finishRestore.await() }
            UndoCenter.undo(checkNotNull(UndoCenter.current.value).id)
            UndoCenter.offer("Document deleted", "Document restored", finalise = { finalised.incrementAndGet() }) { }
            finishRestore.complete(Unit)
        }
        compose.runOnIdle {
            assertEquals("Document deleted", UndoCenter.current.value?.message)
            assertEquals(0, finalised.get())
        }
    }
}
