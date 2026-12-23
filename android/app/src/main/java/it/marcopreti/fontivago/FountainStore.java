// The fountains kept on the phone, divided into cells (see GridCell). At every location it checks the cell you are in and the
// eight around it: those already saved are read back, those missing or older than 7 days are downloaded from OpenStreetMap,
// one at a time. If a download fails the previous ones stay valid, even old ones, and it tries again shortly after.
// There is only one for the whole app, shared between screens. It is used from the main thread only: network and disk work
// on a separate thread and report the result back here.
package it.marcopreti.fontivago;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONException;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class FountainStore {

    // Public servers that accept use from an app; the main one, overpass-api.de, advises against it. None of them promises to
    // answer, so if the first does not work the second is tried.
    private static final String[] SERVERS = {
            "https://ovp.dresel.systems/api/interpreter",
            "https://overpass.private.coffee/api/interpreter"};
    private static final long MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000;
    private static final long PAUSE_AFTER_ERROR_MS = 20_000;

    // A cell's content and when it was downloaded.
    private record Content(List<Fountain> fountains, long savedAt) {
    }

    private static FountainStore instance;

    private final File folder;
    private Runnable onChange = () -> { };
    private final Handler mainThread = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    private final Map<GridCell, Content> cells = new HashMap<>();
    private List<Fountain> all = List.of();
    private GridCell center;
    private double lastLat;
    private double lastLon;
    private boolean busy = false;
    private long lastError = 0;

    static FountainStore get(Context c) {
        if (instance == null) {
            instance = new FountainStore(c.getApplicationContext());
        }
        return instance;
    }

    private FountainStore(Context c) {
        folder = c.getFilesDir();   // the cell files sit at the top of the app's storage: do not move them
    }

    // Whoever wants to know when fountains arrive or a download fails: the screen in front, one at a time.
    void listen(Runnable listener) {
        onChange = listener;
    }

    // To be called when the screen closes. If another one is already listening in the meantime nothing changes.
    void stopListening(Runnable listener) {
        if (onChange == listener) {
            onChange = () -> { };
        }
    }

    // The fountains of all the cells present. As long as nothing changes it always returns the same list.
    List<Fountain> fountains() {
        return all;
    }

    // False if nothing is known about that point: in that case an empty list does not mean "there are no fountains".
    boolean covers(double lat, double lon) {
        return cells.containsKey(GridCell.of(lat, lon));
    }

    // True as long as around that point there is some cell saved on the phone and not yet read back: whoever looks for the
    // nearest ones without showing the map, like the widget, waits for all of them before choosing.
    boolean hasUnreadCells(double lat, double lon) {
        for (GridCell c : GridCell.of(lat, lon).withNeighbors()) {
            if (!cells.containsKey(c) && file(c).exists()) {
                return true;
            }
        }
        return false;
    }

    // How many of the nine cells are present: with nine you can set off without a network.
    int cellCount() {
        return cells.size();
    }

    // When the oldest of the cells present was downloaded; 0 if at least one is waiting to be downloaded again.
    long updatedAt() {
        return cells.values().stream().mapToLong(Content::savedAt).min().orElse(0);
    }

    // Downloads all the cells again, even recent ones. Until the new ones arrive these stay valid.
    void refreshNow() {
        if (center == null) {
            return;
        }
        cells.replaceAll((c, v) -> new Content(v.fountains, 0));
        lastError = 0;
        follow(lastLat, lastLon);
    }

    boolean hasError() {
        return lastError != 0;
    }

    // To be called at every new location: it decides by itself whether there is anything to do, one cell at a time.
    void follow(double lat, double lon) {
        lastLat = lat;
        lastLon = lon;
        GridCell here = GridCell.of(lat, lon);
        if (!here.equals(center)) {
            center = here;
            cells.keySet().retainAll(here.withNeighbors());
            collect();
        }
        if (busy) {
            return;
        }
        // First read back from the phone everything that is there, then download.
        long now = System.currentTimeMillis();
        for (GridCell c : here.withNeighbors()) {
            if (!cells.containsKey(c) && file(c).exists()) {
                startTask(() -> read(c), c, lat, lon);
                return;
            }
        }
        if (now - lastError < PAUSE_AFTER_ERROR_MS) {
            return;
        }
        for (GridCell c : here.withNeighbors()) {
            Content present = cells.get(c);
            if (present == null || now - present.savedAt > MAX_AGE_MS) {
                startTask(() -> download(c), c, lat, lon);
                return;
            }
        }
    }

    private interface Task {
        Content perform();   // null if it failed
    }

    private void startTask(Task task, GridCell c, double lat, double lon) {
        busy = true;
        worker.execute(() -> {
            Content arrived = task.perform();
            mainThread.post(() -> {
                busy = false;
                lastError = arrived == null ? System.currentTimeMillis() : 0;
                if (arrived != null && center.withNeighbors().contains(c)) {
                    cells.put(c, arrived);
                    collect();
                }
                onChange.run();
                if (arrived != null) {
                    follow(lat, lon);
                }
            });
        });
    }

    private void collect() {
        List<Fountain> fresh = new ArrayList<>();
        for (Content c : cells.values()) {
            fresh.addAll(c.fountains);
        }
        all = fresh;
    }

    private File file(GridCell c) {
        return new File(folder, c.fileName());
    }

    // ---- From here down the work happens on the separate thread ----

    // An unreadable file is deleted: next time round the cell is missing and is downloaded again.
    private Content read(GridCell c) {
        File f = file(c);
        try {
            return new Content(Fountain.parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)), f.lastModified());
        } catch (IOException | JSONException e) {
            Log.w("Fontivago", "reading " + f.getName(), e);
            f.delete();
            return null;
        }
    }

    // Tries the servers one after another. Only a response read to the end is saved: some report a fault with a web page and
    // the "all fine" status code.
    private Content download(GridCell c) {
        for (String server : SERVERS) {
            try {
                String json = post(server, c.query());
                List<Fountain> fresh = Fountain.parse(json);
                save(c, json);
                Log.i("Fontivago", c.fileName() + ": " + fresh.size() + " fountains from " + server);
                return new Content(fresh, System.currentTimeMillis());
            } catch (IOException | JSONException e) {
                Log.w("Fontivago", c.fileName() + " not downloaded from " + server + ": " + e.getMessage());
            }
        }
        return null;
    }

    private static String post(String server, String query) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(server).openConnection();
        try {
            c.setConnectTimeout(10_000);
            c.setReadTimeout(75_000);
            c.setRequestProperty("User-Agent", Osm.USER_AGENT);
            c.setDoOutput(true);
            try (OutputStream o = c.getOutputStream()) {
                o.write(("data=" + URLEncoder.encode(query, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8));
            }
            if (c.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("response " + c.getResponseCode());
            }
            try (InputStream i = c.getInputStream()) {
                return new String(i.readAllBytes(), StandardCharsets.UTF_8);
            }
        } finally {
            c.disconnect();
        }
    }

    // First write to a temporary file: if the phone switches off halfway through, the previous one stays intact.
    private void save(GridCell c, String json) throws IOException {
        File temporary = new File(folder, "in-arrivo.tmp");   // stored on the phone: do not change
        Files.write(temporary.toPath(), json.getBytes(StandardCharsets.UTF_8));
        Files.move(temporary.toPath(), file(c).toPath(), StandardCopyOption.REPLACE_EXISTING);
    }
}
