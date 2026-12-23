// The reports made from this phone. It remembers them, because the fix on the map may take weeks to arrive, and sends to
// OpenStreetMap those not yet sent: straight away, or the next time the app opens if there is no network.
// There is only one for the whole app, shared between screens; for each fountain the latest report applies.
// It is used from the main thread; sending works on a separate thread and reports the result back here.
package it.marcopreti.fontivago;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

final class Reports {

    // How a send attempt ended.
    enum Outcome { SENT, SIGN_IN_NEEDED, FAILED }

    private static Reports instance;

    private final File file;
    private final OsmAuth auth;
    private final Map<String, Report> all = new LinkedHashMap<>();
    private final Handler mainThread = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private boolean busy = false;

    static Reports get(Context c) {
        if (instance == null) {
            instance = new Reports(c.getApplicationContext());
        }
        return instance;
    }

    // The file is small, a few lines: it is read straight away, without a separate thread.
    private Reports(Context c) {
        file = new File(c.getFilesDir(), "segnalazioni.json");   // stored on the phone: do not change
        auth = new OsmAuth(c);
        if (!file.exists()) {
            return;
        }
        try {
            JSONArray a = new JSONArray(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) {
                Report r = Report.fromJson(a.getJSONObject(i));
                all.put(r.osmId(), r);
            }
        } catch (IOException | JSONException | IllegalArgumentException e) {
            Log.e("Fontivago", "reading the reports", e);
        }
    }

    // null if that fountain has never been reported.
    Report about(String osmId) {
        return all.get(osmId);
    }

    // The fountains not to offer among the nearest ones.
    Set<String> excluded() {
        LocalDate today = LocalDate.now();
        Set<String> e = new HashSet<>();
        for (Report r : all.values()) {
            if (r.excludes(today)) {
                e.add(r.osmId());
            }
        }
        return e;
    }

    int pendingCount() {
        return (int) all.values().stream().filter(r -> !r.sent()).count();
    }

    void add(Report r) {
        all.put(r.osmId(), r);
        save();
    }

    // The fountain goes back among the nearest ones. A note already sent stays on OpenStreetMap; one not yet sent will no
    // longer go.
    void cancel(String osmId) {
        all.remove(osmId);
        save();
    }

    // Sends whatever is waiting, one note at a time. "done" receives the outcome; if there is nothing to do it is not called.
    void send(Consumer<Outcome> done) {
        Report next = all.values().stream().filter(r -> !r.sent()).findFirst().orElse(null);
        if (next == null || busy) {
            return;
        }
        if (!auth.isSignedIn()) {
            done.accept(Outcome.SIGN_IN_NEEDED);
            return;
        }
        busy = true;
        update(next, next.withAttempted());
        worker.execute(() -> {
            Outcome outcome;
            try {
                outcome = auth.stillAllows(OsmAuth.WRITE_NOTES) ? Outcome.SENT : Outcome.SIGN_IN_NEEDED;
                if (outcome == Outcome.SENT && !(next.attempted() && Osm.noteExists(next))) {
                    Osm.createNote(next, auth.token());
                }
            } catch (IOException | JSONException e) {
                Log.w("Fontivago", "sending the note: " + e);
                outcome = Outcome.FAILED;
            }
            Outcome last = outcome;
            mainThread.post(() -> {
                busy = false;
                if (last == Outcome.SIGN_IN_NEEDED) {
                    auth.forget();
                }
                if (last == Outcome.SENT) {
                    update(next.withAttempted(), next.withAttempted().withSent());
                    if (pendingCount() > 0) {
                        send(done);
                        return;
                    }
                }
                done.accept(last);
            });
        });
    }

    // Only if in the meantime it has not been cancelled or replaced by another one.
    private void update(Report old, Report updated) {
        if (all.replace(old.osmId(), old, updated)) {
            save();
        }
    }

    // First into a temporary file: if the phone switches off halfway through, the previous one stays intact.
    private void save() {
        try {
            JSONArray a = new JSONArray();
            for (Report r : all.values()) {
                a.put(r.toJson());
            }
            File temporary = new File(file.getPath() + ".tmp");
            Files.write(temporary.toPath(), a.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | JSONException e) {
            Log.e("Fontivago", "saving the reports", e);
        }
    }
}
