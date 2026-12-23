// Tests for the lines on a fountain's page, with tags as they really appear in OpenStreetMap, in English (the fallback
// language) and in Italian.
package it.marcopreti.fontivago;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.List;
import java.util.Map;

public class FountainInfoTest {

    private static final Texts EN = TestTexts.english();
    private static final Texts IT = TestTexts.italian();

    @Test
    public void theTitleIsTheNameOrTheKind() {
        assertEquals("Fontana di Trevi", FountainInfo.title(Map.of("amenity", "fountain", "name", "Fontana di Trevi"), EN));
        assertEquals("Drinking fountain", FountainInfo.title(Map.of("amenity", "drinking_water"), EN));
        assertEquals("Spring", FountainInfo.title(Map.of("natural", "spring", "amenity", "drinking_water"), EN));
        assertEquals("Tap", FountainInfo.title(Map.of("amenity", "drinking_water", "man_made", "water_tap"), EN));
        assertEquals("Fontanella", FountainInfo.title(Map.of("amenity", "drinking_water"), IT));
        assertEquals("Rubinetto", FountainInfo.title(Map.of("amenity", "drinking_water", "man_made", "water_tap"), IT));
    }

    @Test
    public void ifNothingElseIsKnownItSaysSo() {
        assertEquals(List.of("Drinking water", "OpenStreetMap has no other details"),
                FountainInfo.lines(Map.of("amenity", "drinking_water", "fee", "no"), EN));
        assertEquals(List.of("Acqua potabile", "OpenStreetMap non dice altro"),
                FountainInfo.lines(Map.of("amenity", "drinking_water", "fee", "no"), IT));
    }

    @Test
    public void translatesWhatMattersOnTheWay() {
        Map<String, String> tags = Map.of("drinking_water:legal", "yes", "seasonal", "spring;summer;autumn",
                "opening_hours", "24/7", "bottle", "yes", "note", "Attualmente chiusa", "check_date", "2024-04-28");
        assertEquals(List.of("Drinking water, officially tested", "Open in spring, summer and autumn", "Open 24 hours a day",
                        "Easy to fill a bottle", "“Attualmente chiusa”", "Last checked on site: 28/04/2024"),
                FountainInfo.lines(tags, EN));
        assertEquals(List.of("Acqua potabile e controllata", "Aperta in primavera, estate e autunno", "Accessibile a ogni ora",
                        "La borraccia si riempie bene", "«Attualmente chiusa»", "Controllata sul posto: 28/04/2024"),
                FountainInfo.lines(tags, IT));
    }

    @Test
    public void anIncompleteDateStaysAsItIs() {
        assertEquals(List.of("Water may be drinkable: at your own risk", "Last checked on site: 2024-05"),
                FountainInfo.lines(Map.of("drinking_water", "conditional", "check_date", "2024-05"), EN));
        assertEquals(List.of("Acqua forse potabile: a tuo rischio", "Controllata sul posto: 2024-05"),
                FountainInfo.lines(Map.of("drinking_water", "conditional", "check_date", "2024-05"), IT));
    }

    // A season OpenStreetMap writes in a way the app does not know is shown as written, not dropped.
    @Test
    public void anUnknownSeasonIsShownAsWritten() {
        assertEquals(List.of("Drinking water", "Open in summer and dry_season"),
                FountainInfo.lines(Map.of("seasonal", "summer;dry_season"), EN));
    }

    @Test
    public void aSingleSeasonHasNoAnd() {
        assertEquals(List.of("Acqua potabile", "Aperta in estate"), FountainInfo.lines(Map.of("seasonal", "summer"), IT));
    }
}
