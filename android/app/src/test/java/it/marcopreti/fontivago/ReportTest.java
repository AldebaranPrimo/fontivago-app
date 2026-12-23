// Tests for reports: when they take a fountain out of the nearest ones, what goes in the note, saving and reading back,
// including the files written before the code moved to English.
package it.marcopreti.fontivago;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ReportTest {

    private static final LocalDate DECEMBER = LocalDate.of(2026, 12, 15);

    private static Report with(Report.Problem problem) {
        return new Report("node/1", 45.1, 12.1, problem, "testo «con» accenti àèì\n\ne righe", DECEMBER, false, false);
    }

    @Test
    public void unusableOnesLeaveTheNearest() {
        assertTrue(with(Report.Problem.NO_WATER).excludes(DECEMBER));
        assertTrue(with(Report.Problem.DOES_NOT_EXIST).excludes(DECEMBER));
        assertFalse(with(Report.Problem.MOVED).excludes(DECEMBER));
        assertFalse(with(Report.Problem.OTHER).excludes(DECEMBER));
    }

    @Test
    public void oneClosedInWinterComesBackInSpring() {
        Report r = with(Report.Problem.CLOSED_IN_WINTER);
        assertTrue(r.excludes(LocalDate.of(2026, 11, 1)));
        assertTrue(r.excludes(LocalDate.of(2027, 3, 31)));
        assertFalse(r.excludes(LocalDate.of(2027, 4, 1)));
        assertFalse(r.excludes(LocalDate.of(2027, 10, 31)));
    }

    @Test
    public void theFooterSaysWhichAndWhen() {
        assertEquals("\n\nSeen in person on 15/12/2026. Element: https://www.openstreetmap.org/node/1\nSent with Fontivago",
                Report.footer("node/1", DECEMBER, TestTexts.english()));
        assertEquals("\n\nVisto sul posto il 15/12/2026. Elemento: https://www.openstreetmap.org/node/1\nInviata con Fontivago",
                Report.footer("node/1", DECEMBER, TestTexts.italian()));
    }

    @Test
    public void theSummarySaysWhetherTheNoteHasGone() {
        assertEquals("You reported this on 15/12/2026: no water (note not sent yet)",
                with(Report.Problem.NO_WATER).summary(TestTexts.english()));
        assertEquals("You reported this on 15/12/2026: a note of your own",
                with(Report.Problem.OTHER).withSent().summary(TestTexts.english()));
        assertEquals("Segnalata da te il 15/12/2026: non esce acqua (nota ancora da inviare)",
                with(Report.Problem.NO_WATER).summary(TestTexts.italian()));
        assertEquals("Segnalata da te il 15/12/2026: nota libera",
                with(Report.Problem.OTHER).withSent().summary(TestTexts.italian()));
    }

    @Test
    public void savesAndReadsBack() throws JSONException {
        Report r = with(Report.Problem.MOVED).withAttempted();
        assertEquals(r, Report.fromJson(new JSONObject(r.toJson().toString())));
    }

    // segnalazioni.json written by the versions before the code moved to English must still load: the problem is stored
    // under its old Italian code.
    @Test
    public void readsAFileFromEarlierVersions() throws JSONException {
        Report r = Report.fromJson(new JSONObject("{\"elemento\":\"node/1\",\"lat\":45.1,\"lon\":12.1,\"caso\":\"NON_ESCE\","
                + "\"testo\":\"La fontanella segnata qui non eroga acqua.\",\"giorno\":\"2026-12-15\",\"tentata\":true,\"inviata\":false}"));
        assertEquals(new Report("node/1", 45.1, 12.1, Report.Problem.NO_WATER, "La fontanella segnata qui non eroga acqua.",
                DECEMBER, true, false), r);
    }

    // And what is written now must be readable by the same rule: the old codes, unchanged.
    @Test
    public void theStoredCodesAreTheOldOnes() throws JSONException {
        assertEquals("NON_ESCE", with(Report.Problem.NO_WATER).toJson().getString("caso"));
        assertEquals(List.of("NON_ESCE", "INVERNO", "NON_ESISTE", "SPOSTATA", "NON_POTABILE", "NON_ACCESSIBILE", "ALTRO"),
                Arrays.stream(Report.Problem.values()).map(p -> p.stored).toList());
        for (Report.Problem p : Report.Problem.values()) {
            assertEquals(p, Report.Problem.fromStored(p.stored));
        }
    }

    // An unknown code fails like valueOf did, so Reports skips an unreadable file as before.
    @Test
    public void anUnknownCodeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> Report.Problem.fromStored("NO_WATER"));
    }

    @Test
    public void excludedOnesAreNotOffered() {
        Fountain a = new Fountain("node/1", 45.01, 12, Map.of());
        Fountain b = new Fountain("node/2", 45.02, 12, Map.of());
        assertEquals(List.of(b), Fountain.without(List.of(a, b), Set.of("node/1")));
    }
}
