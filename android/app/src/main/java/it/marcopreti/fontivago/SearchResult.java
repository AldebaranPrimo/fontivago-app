// What the widget keeps on screen: the three nearest fountains found by the last search, when it was made and in which
// direction each one lay. After 5 minutes it is stale: someone on a bike has moved on in the meantime, so the widget stops
// showing the distances and goes back to the button. Calculations only: it has its own tests.
package it.marcopreti.fontivago;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

// time: milliseconds on the phone's clock; entries: nearest first, at most three.
record SearchResult(long time, List<Entry> entries) {

    static final int COUNT = 3;
    static final long MAX_AGE_MS = 5 * 60 * 1000;

    // A fountain in the list: where it is, how far away it was and in which direction, seen from where you were.
    // direction: 0 to 7, clockwise from north; its name in each language is the string-array "directions".
    record Entry(double lat, double lon, double meters, int direction) {
    }

    static SearchResult from(List<Fountain.Nearby> nearby, double lat, double lon, long time) {
        List<Entry> entries = new ArrayList<>();
        for (Fountain.Nearby n : nearby.subList(0, Math.min(COUNT, nearby.size()))) {
            Fountain f = n.fountain();
            entries.add(new Entry(f.lat(), f.lon(), n.meters(), direction(lat, lon, f.lat(), f.lon())));
        }
        return new SearchResult(time, entries);
    }

    // Stale after 5 minutes; also if the clock has gone backwards, because then there is no telling how much time has passed.
    boolean isStale(long now) {
        return now < time || now - time >= MAX_AGE_MS;
    }

    // One of the eight compass directions, from one point towards the other, as a number from 0 (north) to 7 (north-west),
    // clockwise. As for distances, the Earth is treated as flat.
    static int direction(double fromLat, double fromLon, double toLat, double toLon) {
        double north = toLat - fromLat;
        double east = (toLon - fromLon) * Math.cos(Math.toRadians(fromLat));
        double degrees = Math.toDegrees(Math.atan2(east, north));   // 0 to the north, 90 to the east
        return (int) Math.round((degrees + 360) / 45) % 8;
    }

    // The JSON keys are stored on the phone: do not change. Up to version 0.9.2 the direction was saved as an Italian word
    // under "direzione": such a search has no "sector", fails to load and the widget simply shows its button again.
    String toJson() throws JSONException {
        JSONArray a = new JSONArray();
        for (Entry e : entries) {
            a.put(new JSONObject().put("lat", e.lat).put("lon", e.lon).put("metri", e.meters).put("sector", e.direction));
        }
        return new JSONObject().put("quando", time).put("voci", a).toString();
    }

    static SearchResult fromJson(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        JSONArray a = o.getJSONArray("voci");
        List<Entry> entries = new ArrayList<>(a.length());
        for (int i = 0; i < a.length(); i++) {
            JSONObject e = a.getJSONObject(i);
            entries.add(new Entry(e.getDouble("lat"), e.getDouble("lon"), e.getDouble("metri"), e.getInt("sector")));
        }
        return new SearchResult(o.getLong("quando"), entries);
    }
}
