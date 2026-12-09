package com.gorisse.thomas.willitfit.ui

import com.gorisse.thomas.willitfit.data.Thing
import com.gorisse.thomas.willitfit.fit.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class MyHomeVerdictsTest {
    @Test fun changingTheDoorHidesTheOldAnswerUntilTheNewOneIsReady() = runBlocking {
        val box = Dimensions(80f, 80f, 80f)
        val old = Home(Door(90f, 200f), Hall.TYPICAL, Boot.ESTATE)
        val current = old.copy(door = Door(70f, 200f))
        val answers = MyHomeVerdicts()
        answers.refresh(old, setOf(box)) { mapOf(box to movingDay(box, old)) }
        assertEquals(10f, answers.rowsFor(old).getValue(box).door.marginCm, 0f)
        val resume = CompletableDeferred<Unit>()
        val pending = launch(start = CoroutineStart.UNDISPATCHED) {
            answers.refresh(current, setOf(box)) {
                resume.await()
                mapOf(box to movingDay(box, current))
            }
        }
        val item = Thing("Cube", box)
        assertEquals(listOf(item to null), answers.cardsFor(current, listOf(item), false))
        resume.complete(Unit)
        pending.join()
        assertEquals(-10f, answers.rowsFor(current).getValue(box).door.marginCm, 0f)
    }
}
