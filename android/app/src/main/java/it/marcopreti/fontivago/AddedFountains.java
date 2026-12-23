// The fountains added from this phone. It sends them to OpenStreetMap, straight away or the next time the app opens if there
// is no network, and meanwhile shows them in the app: the downloaded list only includes them from the next update onwards.
// There is only one for the whole app, shared between screens. It is used from the main thread; sending works on a separate
// thread and reports the result back here.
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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.Collectors;

final class AddedFountains {

    // How a send attempt ended.
    enum Outcome { ADDED, ALREADY_THERE, SIGN_IN_NEEDED, FAILED }

    // If after this long it has not appeared among the downloaded ones, someone has removed it from the map: it is no
    // longer shown.
    private static final int DAYS_TO_WAIT = 30;

    private static AddedFountains instance;

    private final File file;
    private final OsmAuth auth;
    private final List<AddedFountain> all = new ArrayList<>();
    private final Handler mainThread = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private boolean busy = false;

    private List<Fountain> downloaded;              // the last list received by mergedWith()
    private List<Fountain> merged = List.of();      // what came out of it

    static AddedFountains get(Context c) {
        if (instance == null) {
            instance = new AddedFountains(c.getApplicationContext());
        }
        return instance;
    }

    // The file is small, a few lines: it is read straight away, without a separate thread.
    private AddedFountains(Context c) {
        file = new File(c.getFilesDir(), "aggiunte.json");   // stored on the phone: do not change
        auth = new OsmAuth(c);
        if (!file.exists()) {
            return;
        }
        try {
            JSONArray a = new JSONArray(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) {
                all.add(AddedFountain.fromJson(a.getJSONObject(i)));
            }
        } catch (IOException | JSONException e) {
            Log.e("Fontivago", "reading the added fountains", e);
        }
    }

    // The downloaded fountains plus those added from here. As long as nothing changes it always returns the same list.
    List<Fountain> mergedWith(List<Fountain> justDownloaded) {
        if (justDownloaded == downloaded) {
            return merged;
        }
        downloaded = justDownloaded;
        Set<String> known = downloaded.stream().map(Fountain::osmId).collect(Collectors.toSet());
        LocalDate limit = LocalDate.now().minusDays(DAYS_TO_WAIT);
        if (all.removeIf(a -> a.isSent() && (known.contains(a.osmId()) || a.date().isBefore(limit)))) {
            save();
            downloaded = justDownloaded;
        }
        merged = new ArrayList<>(downloaded);
        for (AddedFountain a : all) {
            merged.add(a.toFountain());
        }
        return merged;
    }

    // True if that fountain was added here and has not been sent yet.
    boolean isPending(String osmId) {
        return all.stream().anyMatch(a -> !a.isSent() && a.osmId().equals(osmId));
    }

    int pendingCount() {
        return (int) all.stream().filter(a -> !a.isSent()).count();
    }

    void add(AddedFountain a) {
        all.add(a);
        save();
    }

    // Removes a fountain not yet sent. If it has been sent in the meantime it does nothing: it can only be removed from the
    // map.
    void discard(String osmId) {
        if (all.removeIf(a -> !a.isSent() && a.osmId().equals(osmId))) {
            save();
        }
    }

    // Sends whatever is waiting, one at a time. "done" receives the last outcome; if there is nothing to do it is not called.
    void send(Consumer<Outcome> done) {
        AddedFountain next = all.stream().filter(a -> !a.isSent()).findFirst().orElse(null);
        if (next == null || busy) {
            return;
        }
        if (!auth.canAddFountains()) {
            done.accept(Outcome.SIGN_IN_NEEDED);
            return;
        }
        busy = true;
        AddedFountain inProgress = next.withAttempted();
        replace(next, inProgress);
        worker.execute(() -> {
            Outcome outcome;
            String osmId = null;
            try {
                if (!auth.stillAllows(OsmAuth.WRITE_MAP)) {
                    outcome = Outcome.SIGN_IN_NEEDED;
                } else {
                    // First look at the map as it is now: someone else may have added it, or one of our own sends whose
                    // response never arrived.
                    osmId = Osm.fountainAt(next.lat(), next.lon());
                    outcome = osmId == null || next.attempted() ? Outcome.ADDED : Outcome.ALREADY_THERE;
                    if (osmId == null) {
                        osmId = Osm.addFountain(next, auth.token());
                    }
                }
            } catch (IOException | JSONException e) {
                Log.w("Fontivago", "sending the fountain: " + e);
                outcome = Outcome.FAILED;
            }
            Outcome last = outcome;
            String real = osmId;
            mainThread.post(() -> {
                busy = false;
                if (last == Outcome.SIGN_IN_NEEDED) {
                    auth.forget();
                } else if (last != Outcome.FAILED) {
                    replace(inProgress, inProgress.withOsmId(real));
                    if (pendingCount() > 0) {
                        send(done);
                        return;
                    }
                }
                done.accept(last);
            });
        });
    }

    private void replace(AddedFountain old, AddedFountain updated) {
        int index = all.indexOf(old);
        if (index >= 0) {
            all.set(index, updated);
            save();
        }
    }

    // First into a temporary file: if the phone switches off halfway through, the previous one stays intact.
    private void save() {
        downloaded = null;   // the merged list must be rebuilt
        try {
            JSONArray a = new JSONArray();
            for (AddedFountain x : all) {
                a.put(x.toJson());
            }
            File temporary = new File(file.getPath() + ".tmp");
            Files.write(temporary.toPath(), a.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | JSONException e) {
            Log.e("Fontivago", "saving the added fountains", e);
        }
    }
}
