// How the classes without a user interface (FountainInfo, Report) read the app's texts. On the phone it is
// Context.getString, so the sentence comes in the phone's language; in the tests it reads the strings.xml files directly,
// so the tests check the real sentences of each language.
package it.marcopreti.fontivago;

@FunctionalInterface
interface Texts {

    // The text with that resource id, with the placeholders filled in like Context.getString does.
    String get(int id, Object... args);
}
