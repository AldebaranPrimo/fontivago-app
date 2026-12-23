// A report about a fountain: what is wrong, the text of the note for OpenStreetMap and whether it has been sent yet. The
// ready-made problems live here too, with the strings.xml entries for their label and note. No user interface or network:
// it has its own tests.
package it.marcopreti.fontivago;

import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.Month;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// osmId: the fountain's element in OpenStreetMap, for example "node/123". lat and lon: where the note goes.
// attempted: a send has started and its outcome is unknown, so before trying again the app checks whether the note is
// already there.
record Report(String osmId, double lat, double lon, Problem problem, String text, LocalDate date,
              boolean attempted, boolean sent) {

    static final int MAX_LENGTH = 2000;   // characters accepted by OpenStreetMap, footer included

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // stored: the code saved in segnalazioni.json, the Italian name the constants had before the code moved to English.
    // label: string resource shown in the list. noteStart: string resource with the opening of the note, which can be
    // edited before sending; 0 when the note starts empty.
    // OpenStreetMap does not want short-lived information: that is why frost becomes "closed in winter", still true the
    // following year.
    enum Problem {
        NO_WATER("NON_ESCE", R.string.problem_no_water, R.string.problem_no_water_note),
        CLOSED_IN_WINTER("INVERNO", R.string.problem_closed_in_winter, R.string.problem_closed_in_winter_note),
        DOES_NOT_EXIST("NON_ESISTE", R.string.problem_does_not_exist, R.string.problem_does_not_exist_note),
        MOVED("SPOSTATA", R.string.problem_moved, R.string.problem_moved_note),
        NOT_DRINKABLE("NON_POTABILE", R.string.problem_not_drinkable, R.string.problem_not_drinkable_note),
        NOT_ACCESSIBLE("NON_ACCESSIBILE", R.string.problem_not_accessible, R.string.problem_not_accessible_note),
        OTHER("ALTRO", R.string.problem_other, 0);

        final String stored;   // stored on the phone: do not change
        final int label;
        final int noteStart;

        Problem(String stored, int label, int noteStart) {
            this.stored = stored;
            this.label = label;
            this.noteStart = noteStart;
        }

        // The problem saved under that code. Like valueOf, it throws IllegalArgumentException for an unknown code.
        static Problem fromStored(String code) {
            for (Problem p : values()) {
                if (p.stored.equals(code)) {
                    return p;
                }
            }
            throw new IllegalArgumentException("unknown problem: " + code);
        }
    }

    // Whether on that day the fountain is left out of the nearest ones. One closed in winter comes back by itself from
    // April to October.
    boolean excludes(LocalDate day) {
        return switch (problem) {
            case NO_WATER, DOES_NOT_EXIST, NOT_DRINKABLE, NOT_ACCESSIBLE -> true;
            case CLOSED_IN_WINTER -> day.getMonth().compareTo(Month.NOVEMBER) >= 0 || day.getMonth().compareTo(Month.MARCH) <= 0;
            case MOVED, OTHER -> false;
        };
    }

    // The line on the fountain's page: when it was reported, what for, and whether the note still has to go.
    String summary(Texts texts) {
        String what = problem == Problem.OTHER
                ? texts.get(R.string.report_own_note)
                : texts.get(problem.label).toLowerCase(Locale.ROOT);
        return texts.get(sent ? R.string.report_summary : R.string.report_summary_pending, DATE_FORMAT.format(date), what);
    }

    // What the app appends to every note: whoever reads it must know which element it is about and when it was seen.
    static String footer(String osmId, LocalDate date, Texts texts) {
        return "\n\n" + texts.get(R.string.report_footer, DATE_FORMAT.format(date), "https://www.openstreetmap.org/" + osmId);
    }

    Report withAttempted() {
        return new Report(osmId, lat, lon, problem, text, date, true, sent);
    }

    Report withSent() {
        return new Report(osmId, lat, lon, problem, text, date, attempted, true);
    }

    // The JSON keys and the problem codes are stored on the phone: do not change.
    JSONObject toJson() throws JSONException {
        return new JSONObject().put("elemento", osmId).put("lat", lat).put("lon", lon).put("caso", problem.stored)
                .put("testo", text).put("giorno", date.toString()).put("tentata", attempted).put("inviata", sent);
    }

    static Report fromJson(JSONObject j) throws JSONException {
        return new Report(j.getString("elemento"), j.getDouble("lat"), j.getDouble("lon"), Problem.fromStored(j.getString("caso")),
                j.getString("testo"), LocalDate.parse(j.getString("giorno")), j.getBoolean("tentata"), j.getBoolean("inviata"));
    }
}
