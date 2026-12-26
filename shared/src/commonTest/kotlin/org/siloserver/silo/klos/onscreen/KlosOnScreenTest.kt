package org.siloserver.silo.klos.onscreen

import kotlin.test.Test
import kotlin.test.assertEquals

class KlosOnScreenTest {
    private val people = listOf(KlosOnScreenPerson(name = "Cary"), KlosOnScreenPerson(name = "Rosalind"))
    private val data = KlosOnScreen(
        people = people,
        segments = listOf(
            KlosOnScreenSegment(10.0, 20.0, listOf(1)),
            KlosOnScreenSegment(20.0, 30.0, listOf(0, 1, 7)),
        ),
    )

    @Test
    fun namesThePeopleOfTheMoment() {
        assertEquals(emptyList(), data.at(9.9))
        assertEquals(listOf(people[1]), data.at(10.0))
        assertEquals(people, data.at(20.0))
        assertEquals(emptyList(), data.at(30.0))
    }
}
