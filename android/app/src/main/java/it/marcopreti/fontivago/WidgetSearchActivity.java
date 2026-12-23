// The "Finding your location…" panel that opens when the widget is tapped: it reads the location once, finds the three
// nearest fountains, hands them to the widget and closes. From "Take me to the nearest" it starts Google Maps straight away
// towards the first one.
// The location is read only here, with the panel open in front: for Android that counts as use while the app is open, so
// no new permissions are needed. If the permission is missing, or the area is not on the phone yet, it opens the app, which
// already explains what to do.
package it.marcopreti.fontivago;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.location.LocationRequest;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.List;

public class WidgetSearchActivity extends Activity {

    private static final String EXTRA_TAKE_ME = "take_me";

    private final CancellationSignal cancel = new CancellationSignal();
    private final Runnable onChange = this::choose;
    private FountainStore store;
    private TextView message;
    private Location here;
    private boolean chosen = false;

    // takeMe: true for "Take me to the nearest", false just to get the list on the widget.
    static Intent intent(Context c, boolean takeMe) {
        return new Intent(c, WidgetSearchActivity.class).putExtra(EXTRA_TAKE_ME, takeMe);
    }

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        build();
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            openApp();
            return;
        }
        LocationManager locations = getSystemService(LocationManager.class);
        if (!locations.isLocationEnabled()) {
            message.setText(R.string.widget_location_off);
            return;
        }
        store = FountainStore.get(this);
        store.listen(onChange);
        // If the phone has a freshly found location it gives it straight away; otherwise it looks for one, for at most half
        // a minute.
        locations.getCurrentLocation(LocationManager.FUSED_PROVIDER,
                new LocationRequest.Builder(0).setQuality(LocationRequest.QUALITY_HIGH_ACCURACY).build(),
                cancel, getMainExecutor(), this::onLocation);
    }

    @Override
    protected void onDestroy() {
        cancel.cancel();
        if (store != null) {
            store.stopListening(onChange);
        }
        super.onDestroy();
    }

    private void onLocation(Location l) {
        if (isFinishing()) {
            return;
        }
        if (l == null) {
            message.setText(R.string.widget_no_location);
            return;
        }
        here = l;
        store.follow(l.getLatitude(), l.getLongitude());
        choose();
    }

    // The choice is made only once, when the surrounding areas already saved on the phone have all been read back.
    private void choose() {
        if (here == null || chosen || store.hasUnreadCells(here.getLatitude(), here.getLongitude())) {
            return;
        }
        chosen = true;
        if (!store.covers(here.getLatitude(), here.getLongitude())) {
            openApp();
            return;
        }
        List<Fountain> all = Fountain.without(AddedFountains.get(this).mergedWith(store.fountains()),
                Reports.get(this).excluded());
        List<Fountain.Nearby> nearest = Fountain.nearest(all, here.getLatitude(), here.getLongitude(), SearchResult.COUNT);
        Widget.save(this, SearchResult.from(nearest, here.getLatitude(), here.getLongitude(), System.currentTimeMillis()));
        if (getIntent().getBooleanExtra(EXTRA_TAKE_ME, false) && !nearest.isEmpty()) {
            Fountain first = nearest.get(0).fountain();
            try {
                startActivity(FountainActivity.googleNavigation(first.lat(), first.lon()));
            } catch (ActivityNotFoundException e) {
                message.setText(R.string.no_maps_app);
                return;
            }
        }
        finish();
    }

    private void openApp() {
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }

    // A line of text in a panel at the bottom of the screen, over the phone's home screen. A tap closes it.
    private void build() {
        message = Ui.text(this, 20, R.color.text, true);
        int m = Ui.dp(this, 24);
        message.setPadding(m, m, m, m);
        message.setText(R.string.locating);
        message.setOnClickListener(v -> finish());
        setContentView(message);
        getWindow().setGravity(Gravity.BOTTOM);
        getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
