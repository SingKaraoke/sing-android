package io.github.yohann69.sing

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.File

class WordsTest {
    @Before fun load() = Tr.loadWords(File("src/main/assets/words.json").readText())

    @Test fun theMacSpeaksFrench() {
        fun fr(s: String) = Tr.ofHost(s, french = true)
        assertEquals("Justesse parfaite", fr("Pitch perfect"))
        assertEquals("Belle performance. Seul point à travailler pour atteindre le sommet : le rythme.", fr("Great run. Only rhythm kept it from the top."))
        assertEquals("Rhythm Nation est maintenant dans la bibliothèque et dans la file", fr("Rhythm Nation is now in the library and queued"))
        assertEquals("Léa a chanté 3 chansons", fr("Léa sang 3 songs"))
        assertEquals("42 notes chantées sur 60", fr("Sang 42 of 60 notes"))
        assertEquals("Une phrase inconnue", fr("Une phrase inconnue"))
    }

    @Test fun theQuizSpeaksEnglish() {
        fun en(s: String) = Tr.ofQuiz(s)
        assertEquals("Léa takes the lead!", en("Léa passe devant !"))
        assertEquals("Hugo defends the title · 2 wins · jackpot 5 000 pts", en("Hugo défend le titre · 2 victoires · cagnotte 5 000 pts"))
        assertEquals("Léa sings what comes next", en("Léa chante la suite"))
        assertEquals("Hold\nto lock", en("Maintenez\npour valider"))
        // A song title in a message is not a quiz sentence.
        assertEquals("Peace ou Love", Tr.ofHost("Peace ou Love", french = false))
        assertEquals("Not enough songs for La Suite !: it takes at least 5, ready (voice separated), with word-synced lyrics and over 2 minutes long.",
            Tr.ofHost("Pas assez de chansons pour La Suite ! : il en faut 5 au moins, prêtes (voix séparée), avec des paroles synchronisées mot à mot et de plus de 2 minutes.", french = false))
    }
}
