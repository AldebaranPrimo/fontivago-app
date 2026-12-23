// Tests for added fountains: from the page's choices to the tags, the texts sent to the service, saving and reading back.
package it.marcopreti.fontivago;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import java.time.LocalDate;
import java.util.Map;

public class AddedFountainTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    private static AddedFountain with(AddedFountain.Kind kind, AddedFountain.Answer openInWinter, AddedFountain.Answer bottleFits) {
        return AddedFountain.create(45.8, 11.8, kind, openInWinter, bottleFits, TODAY, 42);
    }

    // "Don't know" must write nothing on the map.
    @Test
    public void withoutAnswersOnlyTheKindRemains() {
        assertEquals(Map.of("amenity", "drinking_water"),
                with(AddedFountain.Kind.DRINKING_FOUNTAIN, AddedFountain.Answer.DONT_KNOW, AddedFountain.Answer.DONT_KNOW).tags());
    }

    // Open in winter means not seasonal: the question and the tag point in opposite directions.
    @Test
    public void answersBecomeTags() {
        assertEquals(Map.of("amenity", "drinking_water", "man_made", "water_tap", "seasonal", "no", "bottle", "yes"),
                with(AddedFountain.Kind.TAP, AddedFountain.Answer.YES, AddedFountain.Answer.YES).tags());
        assertEquals(Map.of("natural", "spring", "drinking_water", "yes", "seasonal", "yes", "bottle", "no"),
                with(AddedFountain.Kind.SPRING, AddedFountain.Answer.NO, AddedFountain.Answer.NO).tags());
    }

    // Every kind must then reappear in the app: checked by reading it back as if it came from the map.
    @Test
    public void everyKindHasItsNameOnThePage() {
        for (AddedFountain.Kind k : AddedFountain.Kind.values()) {
            Texts en = TestTexts.english();
            assertEquals(en.get(k.label), FountainInfo.title(with(k, AddedFountain.Answer.DONT_KNOW, AddedFountain.Answer.DONT_KNOW).tags(), en));
        }
    }

    @Test
    public void theTextForTheMap() {
        assertEquals("<osm><node changeset=\"7\" lat=\"45.8000000\" lon=\"11.8000000\"><tag k=\"amenity\" v=\"drinking_water\"/>"
                        + "<tag k=\"seasonal\" v=\"no\"/></node></osm>",
                with(AddedFountain.Kind.DRINKING_FOUNTAIN, AddedFountain.Answer.YES, AddedFountain.Answer.DONT_KNOW).nodeXml("7"));
        assertTrue(AddedFountain.changesetXml("Prova/1").contains("<tag k=\"created_by\" v=\"Prova/1\"/>"));
    }

    @Test
    public void savesAndReadsBack() throws JSONException {
        AddedFountain a = with(AddedFountain.Kind.FOUNTAIN, AddedFountain.Answer.NO, AddedFountain.Answer.YES).withAttempted();
        assertEquals(a, AddedFountain.fromJson(new JSONObject(a.toJson().toString())));
        assertFalse(a.isSent());
        assertTrue(a.withOsmId("node/9").isSent());
    }

    // aggiunte.json written by the versions before the code moved to English must still load.
    @Test
    public void readsAFileFromEarlierVersions() throws JSONException {
        AddedFountain a = AddedFountain.fromJson(new JSONObject("{\"elemento\":\"nuova/1765800000000\",\"lat\":45.8,\"lon\":11.8,"
                + "\"etichette\":{\"amenity\":\"drinking_water\"},\"giorno\":\"2026-12-15\",\"tentata\":false}"));
        assertEquals(new AddedFountain("nuova/1765800000000", 45.8, 11.8, Map.of("amenity", "drinking_water"), TODAY, false), a);
        assertFalse(a.isSent());
    }
}
