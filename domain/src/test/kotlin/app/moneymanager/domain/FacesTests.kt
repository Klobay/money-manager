package app.moneymanager.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FacesTests {
    private fun pick(name: String, label: String? = null, used: List<String> = emptyList()) = Faces.guess(name, label, used)

    @Test fun womenAndMen() {
        listOf("Lina", "Fatima", "Meriem", "Amel", "مريم", "فاطمة", "Mama").forEach { assertTrue(it, pick(it) in Faces.women) }
        listOf("Yacine", "Walid", "Moussa", "Hamza", "Mustapha", "محمد", "حمزة").forEach { assertTrue(it, pick(it) in Faces.men) }
    }

    @Test fun family() {
        assertEquals("grandpa", pick("Papa"))
        assertEquals("grandpa", pick("Ahmed", "Father"))
        assertEquals("grandma", pick("Zohra", "Grandmother"))
        assertEquals("boy", pick("Adam", "Son"))
        assertTrue(pick("Sam", "Sister") in Faces.women)
    }

    @Test fun peopleGetDifferentFaces() {
        val used = ArrayList<String>()
        listOf("Ahmed", "Amine", "Ali", "Anis", "Adel", "Omar", "Karim").forEach { used += pick(it, null, used) }
        assertEquals(used.size, used.toSet().size)
    }

    @Test fun sameNameSameFace() = assertEquals(pick("Walid"), pick("Walid"))

    @Test fun everyFaceIsListedOnce() {
        assertEquals(24, Faces.all.size)
        assertEquals(24, Faces.all.toSet().size)
        assertTrue(Faces.all.containsAll(Faces.men + Faces.women))
    }
}
