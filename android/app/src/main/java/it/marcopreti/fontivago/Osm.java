// The conversation with OpenStreetMap: creating a note, adding a fountain, finding out what is allowed, exchanging the
// sign-in code. Network only, to be called off the main thread. Documentation: https://wiki.openstreetmap.org/wiki/API_v0.6
package it.marcopreti.fontivago;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

final class Osm {

    static final String SITE = "https://www.openstreetmap.org/";
    private static final String API = "https://api.openstreetmap.org/api/0.6/";
    // How the app introduces itself to every server it calls: their rules ask for name and version.
    static final String USER_AGENT = "Fontivago/" + BuildConfig.VERSION_NAME + " (Android)";

    private static final String XML = "text/xml; charset=utf-8";

    private Osm() {
    }

    static void createNote(Report r, String token) throws IOException, JSONException {
        callJson(API + "notes.json", Map.of("lat", degrees(r.lat()), "lon", degrees(r.lon()), "text", r.text()), token);
    }

    // Whether the note has already arrived: needed when a send broke off without a response, so as not to publish it twice.
    static boolean noteExists(Report r) throws IOException, JSONException {
        double m = 0.0002;
        String box = degrees(r.lon() - m) + "," + degrees(r.lat() - m) + "," + degrees(r.lon() + m) + "," + degrees(r.lat() + m);
        JSONArray notes = callJson(API + "notes.json?closed=-1&bbox=" + box, null, null).getJSONArray("features");
        for (int i = 0; i < notes.length(); i++) {
            JSONArray comments = notes.getJSONObject(i).getJSONObject("properties").getJSONArray("comments");
            if (comments.length() > 0 && sameText(comments.getJSONObject(0).optString("text"), r.text())) {
                return true;
            }
        }
        return false;
    }

    // What that token allows, for example "allow_write_notes"; empty if the token is not valid. It must be asked before
    // every send: with a revoked token the server does not reject a note, it publishes it as anonymous (tested on
    // 15/12/2026 on the test server).
    static Set<String> permissions(String token) throws IOException, JSONException {
        JSONArray written = callJson(API + "permissions.json", null, token).getJSONArray("permissions");
        Set<String> permissions = new HashSet<>();
        for (int i = 0; i < written.length(); i++) {
            permissions.add(written.getString(i));
        }
        return permissions;
    }

    // The fountain already at that point, for example "node/123", looking at the map as it is now; null if there is none.
    // Ten metres: any further away and it may be a different one.
    static String fountainAt(double lat, double lon) throws IOException, JSONException {
        double m = 0.0002;
        String box = degrees(lon - m) + "," + degrees(lat - m) + "," + degrees(lon + m) + "," + degrees(lat + m);
        JSONArray elements = callJson(API + "map.json?bbox=" + box, null, null).optJSONArray("elements");
        for (int i = 0; elements != null && i < elements.length(); i++) {
            JSONObject e = elements.getJSONObject(i);
            JSONObject tags = e.optJSONObject("tags");
            if (!e.getString("type").equals("node") || tags == null) {
                continue;
            }
            boolean water = tags.optString("amenity").equals("drinking_water")
                    || tags.optString("drinking_water").equals("yes");
            Fountain f = new Fountain("node/" + e.getLong("id"), e.getDouble("lat"), e.getDouble("lon"), Map.of());
            if (water && f.metersFrom(lat, lon) < 10) {
                return f.osmId();
            }
        }
        return null;
    }

    // Puts the fountain on the map and returns its element. Every change sits inside a "changeset" with author and reason:
    // it is opened, the point is added, it is closed. If closing fails it does not matter: it closes by itself after an hour.
    static String addFountain(AddedFountain a, String token) throws IOException {
        String changeset = request("PUT", API + "changeset/create", XML, AddedFountain.changesetXml(USER_AGENT), token).trim();
        String node = request("POST", API + "nodes", XML, a.nodeXml(changeset), token).trim();
        try {
            request("PUT", API + "changeset/" + changeset + "/close", XML, "", token);
        } catch (IOException e) {
            Log.w("Fontivago", "closing changeset " + changeset + ": " + e);
        }
        return "node/" + node;
    }

    // The name of the user the token belongs to.
    static String userName(String token) throws IOException, JSONException {
        return callJson(SITE + "oauth2/userinfo", null, token).getString("preferred_username");
    }

    // A call that answers in JSON: with "form" it sends those fields, without it only reads.
    static JSONObject callJson(String url, Map<String, String> form, String token) throws IOException, JSONException {
        if (form == null) {
            return new JSONObject(request("GET", url, null, null, token));
        }
        StringJoiner body = new StringJoiner("&");
        form.forEach((name, value) -> body.add(name + "=" + URLEncoder.encode(value, StandardCharsets.UTF_8)));
        return new JSONObject(request("POST", url, "application/x-www-form-urlencoded", body.toString(), token));
    }

    // Any response other than 200 is an error, and its text ends up in the log: that is where the server writes the reason.
    private static String request(String method, String url, String contentType, String body, String token) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setRequestMethod(method);
            c.setConnectTimeout(10_000);
            c.setReadTimeout(30_000);
            c.setRequestProperty("User-Agent", USER_AGENT);
            if (token != null) {
                c.setRequestProperty("Authorization", "Bearer " + token);
            }
            if (body != null) {
                c.setRequestProperty("Content-Type", contentType);
                c.setDoOutput(true);
                try (OutputStream o = c.getOutputStream()) {
                    o.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = c.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IOException("response " + code + ": " + readText(c.getErrorStream()));
            }
            return readText(c.getInputStream());
        } finally {
            c.disconnect();
        }
    }

    private static String readText(InputStream i) throws IOException {
        if (i == null) {
            return "";
        }
        try (i) {
            return new String(i.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    // The server may change the line breaks: texts are compared ignoring whitespace.
    private static boolean sameText(String a, String b) {
        return a.replaceAll("\\s+", " ").trim().equals(b.replaceAll("\\s+", " ").trim());
    }

    private static String degrees(double v) {
        return String.format(Locale.ROOT, "%.6f", v);
    }
}
