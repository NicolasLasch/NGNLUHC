package be.thespattt.ngnl.minigame;

import be.thespattt.ngnl.util.WordDictionary;
import org.junit.jupiter.api.Test;

import java.io.FileInputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

/** The bundled French dictionary of Word Chain Battle. */
class WordDictionaryTest {

    private static WordDictionary load() throws IOException {
        return new WordDictionary(new FileInputStream("src/main/resources/words_fr.txt.gz"));
    }

    @Test
    void realWordsAreAcceptedWithOrWithoutAccents() throws IOException {
        WordDictionary dictionary = load();
        assertTrue(dictionary.size() > 100_000);
        for (String word : new String[]{"chat", "table", "éléphant", "elephant", "Château", "VICTOIRE", "maisons"}) {
            assertTrue(dictionary.contains(word), word + " should be accepted");
        }
    }

    @Test
    void madeUpWordsAreRefused() throws IOException {
        WordDictionary dictionary = load();
        for (String word : new String[]{"zzzzqx", "qsdfgh", "azertyuiop", "abcabc", "xxxx"}) {
            assertFalse(dictionary.contains(word), word + " should be refused");
        }
    }

    @Test
    void normalizeRemovesAccentsAndCase() {
        assertEquals("elephant", WordDictionary.normalize("  ÉLÉPHANT "));
        assertEquals("coeur", WordDictionary.normalize("cœur"));
        assertEquals(0, WordDictionary.empty().size());
    }
}
