// Checks that every translation stays in step with English: the same keys in values/ and in each values-xx/ (except those
// marked translatable="false"), the same placeholders in each pair of texts, and the same number of items in each list. A
// text added in one language only fails here, instead of showing up on a phone in the fallback language.
package it.marcopreti.fontivago;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TranslationsTest {

    private static final Pattern PLACEHOLDER = Pattern.compile("%\\d+\\$[sd]");

    // Every translation: the values-* folders that have a strings.xml (values-night, with the dark colours, has none).
    private static List<String> translations() {
        File[] folders = new File("src/main/res").listFiles(f -> f.getName().startsWith("values-")
                && new File(f, "strings.xml").isFile());
        List<String> result = new ArrayList<>();
        for (File f : folders) {
            result.add(f.getName());
        }
        assertTrue("no translation found", result.contains("values-it"));
        return result;
    }

    @Test
    public void everyLanguageHasTheSameStrings() {
        for (String folder : translations()) {
            assertEquals(folder, translatable("values"), keys(folder, "string"));
        }
    }

    @Test
    public void everyLanguageHasTheSamePluralsAndLists() {
        for (String folder : translations()) {
            assertEquals(folder, keys("values", "plurals"), keys(folder, "plurals"));
            assertEquals(folder, arraySizes("values"), arraySizes(folder));
        }
    }

    @Test
    public void eachTranslationHasTheSamePlaceholders() {
        Map<String, String> english = TestTexts.strings("values");
        for (String folder : translations()) {
            for (Map.Entry<String, String> e : TestTexts.strings(folder).entrySet()) {
                assertEquals(folder + "/" + e.getKey(), placeholders(english.get(e.getKey())), placeholders(e.getValue()));
            }
        }
    }

    private static Set<String> translatable(String folder) {
        Set<String> result = new TreeSet<>();
        NodeList nodes = TestTexts.elements(folder, "string");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element e = (Element) nodes.item(i);
            if (!"false".equals(e.getAttribute("translatable"))) {
                result.add(e.getAttribute("name"));
            }
        }
        return result;
    }

    private static Set<String> keys(String folder, String tag) {
        Set<String> result = new TreeSet<>();
        NodeList nodes = TestTexts.elements(folder, tag);
        for (int i = 0; i < nodes.getLength(); i++) {
            result.add(((Element) nodes.item(i)).getAttribute("name"));
        }
        return result;
    }

    private static Map<String, Integer> arraySizes(String folder) {
        Map<String, Integer> result = new TreeMap<>();
        NodeList nodes = TestTexts.elements(folder, "string-array");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element e = (Element) nodes.item(i);
            result.put(e.getAttribute("name"), e.getElementsByTagName("item").getLength());
        }
        return result;
    }

    private static List<String> placeholders(String text) {
        List<String> result = new ArrayList<>();
        Matcher m = PLACEHOLDER.matcher(text);
        while (m.find()) {
            result.add(m.group());
        }
        result.sort(null);
        return result;
    }
}
