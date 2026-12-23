// A fountain that was missing from the map, added from this phone: where it is, what kind it is, and whether it has reached
// OpenStreetMap yet. The choices of the "New fountain" page live here too, turned into the tags the volunteers use, and so
// do the two XML texts the service expects. No user interface or network: it has its own tests.
package it.marcopreti.fontivago;

import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

// osmId: "nuova/…" until it is sent, then the real one, for example "node/123".
// attempted: a send has started and its outcome is unknown.
record AddedFountain(String osmId, double lat, double lon, Map<String, String> tags, LocalDate date, boolean attempted) {

    private static final String NOT_SENT_PREFIX = "nuova/";   // stored on the phone: do not change

    // Drinking water only: whoever adds a fountain takes it for granted, and every combination says so.
    // label: string resource, the same title FountainInfo gives a fountain of that kind.
    enum Kind {
        DRINKING_FOUNTAIN(R.string.kind_drinking_fountain, Map.of("amenity", "drinking_water")),
        TAP(R.string.kind_tap, Map.of("amenity", "drinking_water", "man_made", "water_tap")),
        FOUNTAIN(R.string.kind_fountain, Map.of("amenity", "fountain", "drinking_water", "yes")),
        SPRING(R.string.kind_spring, Map.of("natural", "spring", "drinking_water", "yes"));

        final int label;
        private final Map<String, String> tags;

        Kind(int label, Map<String, String> tags) {
            this.label = label;
            this.tags = tags;
        }
    }

    // The answers to the two questions. "Don't know" writes nothing on the map: better a gap than made-up information.
    enum Answer { YES, NO, DONT_KNOW }

    static AddedFountain create(double lat, double lon, Kind kind, Answer openInWinter, Answer bottleFits, LocalDate date,
                                long now) {
        Map<String, String> t = new HashMap<>(kind.tags);
        if (openInWinter != Answer.DONT_KNOW) {
            t.put("seasonal", openInWinter == Answer.YES ? "no" : "yes");   // open in winter = not seasonal
        }
        if (bottleFits != Answer.DONT_KNOW) {
            t.put("bottle", bottleFits == Answer.YES ? "yes" : "no");
        }
        return new AddedFountain(NOT_SENT_PREFIX + now, lat, lon, t, date, false);
    }

    boolean isSent() {
        return !osmId.startsWith(NOT_SENT_PREFIX);
    }

    Fountain toFountain() {
        return new Fountain(osmId, lat, lon, tags);
    }

    AddedFountain withAttempted() {
        return new AddedFountain(osmId, lat, lon, tags, date, true);
    }

    AddedFountain withOsmId(String real) {
        return new AddedFountain(real, lat, lon, tags, date, attempted);
    }

    // Every change to the map must say who made it, why and on what basis. The comment is always in English, the common
    // language of the edit history that volunteers from anywhere review.
    static String changesetXml(String program) {
        return "<osm><changeset>" + tag("created_by", program)
                + tag("comment", "Added a drinking fountain seen on site")
                + tag("source", "survey") + "</changeset></osm>";
    }

    // Tags in alphabetical order, so the same point always gives the same text.
    String nodeXml(String changeset) {
        StringBuilder s = new StringBuilder(String.format(Locale.ROOT,
                "<osm><node changeset=\"%s\" lat=\"%.7f\" lon=\"%.7f\">", changeset, lat, lon));
        new TreeMap<>(tags).forEach((key, value) -> s.append(tag(key, value)));
        return s.append("</node></osm>").toString();
    }

    private static String tag(String key, String value) {
        return "<tag k=\"" + key + "\" v=\"" + value + "\"/>";
    }

    // The JSON keys are stored on the phone: do not change.
    JSONObject toJson() throws JSONException {
        JSONObject t = new JSONObject();
        for (Map.Entry<String, String> e : tags.entrySet()) {
            t.put(e.getKey(), e.getValue());
        }
        return new JSONObject().put("elemento", osmId).put("lat", lat).put("lon", lon).put("etichette", t)
                .put("giorno", date.toString()).put("tentata", attempted);
    }

    static AddedFountain fromJson(JSONObject j) throws JSONException {
        Map<String, String> t = new HashMap<>();
        JSONObject written = j.getJSONObject("etichette");
        for (Iterator<String> i = written.keys(); i.hasNext(); ) {
            String key = i.next();
            t.put(key, written.getString(key));
        }
        return new AddedFountain(j.getString("elemento"), j.getDouble("lat"), j.getDouble("lon"), t,
                LocalDate.parse(j.getString("giorno")), j.getBoolean("tentata"));
    }
}
