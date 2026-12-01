package be.thespattt.ngnl.util;

import be.thespattt.ngnl.NoGameNoLife;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * French word list used by the Word Chain Battle mini-game.
 * The list (about 318 000 words with their inflections, accents removed) is bundled in the plugin jar as
 * {@code words_fr.txt.gz}: no internet access is needed and the check is instant.
 */
public final class WordDictionary {

    private static final String RESOURCE = "words_fr.txt.gz";

    private final Set<String> words = new HashSet<>();

    /**
     * Load the dictionary from an input stream (one normalised word per line, gzip compressed).
     *
     * @param stream Gzip stream of the word list
     * @throws IOException If the stream cannot be read
     */
    public WordDictionary(InputStream stream) throws IOException {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new GZIPInputStream(stream), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) {
                    words.add(line.trim());
                }
            }
        }
    }

    /**
     * Load the dictionary bundled in the plugin.
     *
     * @param plugin Plugin owning the resource
     * @return The dictionary, or an empty one (every word is then refused) if it cannot be read
     */
    public static WordDictionary load(NoGameNoLife plugin) {
        try (InputStream stream = plugin.getResource(RESOURCE)) {
            if (stream != null) {
                return new WordDictionary(stream);
            }
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not read " + RESOURCE + ": " + exception.getMessage());
        }
        plugin.getLogger().warning(RESOURCE + " is missing: Word Chain Battle will refuse every word.");
        return empty();
    }

    /**
     * A dictionary without any word.
     *
     * @return Empty dictionary
     */
    public static WordDictionary empty() {
        try {
            return new WordDictionary(new java.io.ByteArrayInputStream(new byte[]{
                    0x1f, (byte) 0x8b, 8, 0, 0, 0, 0, 0, 0, (byte) 0xff, 3, 0, 0, 0, 0, 0, 0, 0, 0, 0}));
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * Lower-case a word and remove its accents ("Éléphant" gives "elephant").
     *
     * @param word Word typed by the player
     * @return Normalised word
     */
    public static String normalize(String word) {
        String decomposed = Normalizer.normalize(word.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "").replace("œ", "oe").replace("æ", "ae");
    }

    /**
     * Whether a word exists (accents and case are ignored).
     *
     * @param word Word to look up
     * @return True if the word is in the dictionary
     */
    public boolean contains(String word) {
        return words.contains(normalize(word));
    }

    /**
     * Number of words in the dictionary.
     *
     * @return Word count
     */
    public int size() {
        return words.size();
    }
}
