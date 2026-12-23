// The app's texts as the tests see them: read straight from a strings.xml file (the English values/ or the Italian
// values-it/), so the tests check the real sentences in both languages. Also used by TranslationsTest to compare the two.
// Gradle runs the unit tests from the module folder (android/app), hence the relative path.
package it.marcopreti.fontivago;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

final class TestTexts implements Texts {

    private final Locale locale;
    private final Map<Integer, String> byId = new HashMap<>();

    static TestTexts english() {
        return new TestTexts("values", Locale.UK);
    }

    static TestTexts italian() {
        return new TestTexts("values-it", Locale.ITALY);
    }

    private TestTexts(String folder, Locale locale) {
        this.locale = locale;
        Map<String, String> byName = strings(folder);
        for (Field f : R.string.class.getFields()) {
            String text = byName.get(f.getName());
            if (text != null) {
                try {
                    byId.put(f.getInt(null), text);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
    }

    // Like Context.getString: without arguments the text is returned as it is, otherwise it is formatted.
    @Override
    public String get(int id, Object... args) {
        String text = byId.get(id);
        if (text == null) {
            throw new IllegalArgumentException("no text for resource " + id + " in " + locale);
        }
        return args.length == 0 ? text : String.format(locale, text, args);
    }

    // Every <string> of a strings.xml file, name to text, with Android's escapes undone. Plurals and arrays are left out.
    static Map<String, String> strings(String folder) {
        Map<String, String> result = new LinkedHashMap<>();
        NodeList nodes = elements(folder, "string");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element e = (Element) nodes.item(i);
            result.put(e.getAttribute("name"), unescape(e.getTextContent()));
        }
        return result;
    }

    // The elements with that tag name ("string", "plurals", "string-array") in a strings.xml file.
    static NodeList elements(String folder, String tag) {
        try {
            File file = new File("src/main/res/" + folder + "/strings.xml");
            return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName(tag);
        } catch (Exception e) {
            throw new IllegalStateException("cannot read " + folder + "/strings.xml", e);
        }
    }

    private static String unescape(String s) {
        return s.replace("\\'", "'").replace("\\\"", "\"").replace("\\n", "\n").replace("\\u0020", " ").replace("\\\\", "\\");
    }
}
