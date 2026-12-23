// The main screen: the map with the fountains nearest to where you are. The map follows your location and zooms out or in
// by itself to fit them all; if you move it by hand it stops, and a button sets it following again. Tapping a fountain
// opens its page. The location is used only while the screen is open.
// The class name is referenced by the launcher: do not rename it.
package it.marcopreti.fontivago;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.location.LocationRequest;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.MapLibreMap;

import java.util.List;
import java.util.Set;

public class MainActivity extends MapActivity {

    // Even when standing still: at every location the app retries a download that failed.
    private static final int INTERVAL_MS = 2000;
    // A jump like this between two locations means you moved without looking at the map (app in the background, no
    // signal): a view moved by hand shows a place that no longer matters, and the map goes back to following.
    private static final float JUMP_M = 1000;

    private final LocationListener locationListener = this::onLocation;
    private LocationManager locations;
    private FountainStore store;
    private Reports reports;
    private AddedFountains addedFountains;
    private final Runnable onChange = this::refresh;

    private TextView status;
    private TextView detail;
    private Button action;

    private Location here;
    private boolean following = true;   // false after the map has been moved by hand
    private double zoom = Double.NaN;   // the last one set by the app; NaN when starting afresh
    private int count;

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        locations = getSystemService(LocationManager.class);
        store = FountainStore.get(this);
        reports = Reports.get(this);
        addedFountains = AddedFountains.get(this);
        count = SettingsActivity.nearestCount(this);
        build(savedState);
        if (!hasPermission()) {
            requestPermissions(new String[] {
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
        }
    }

    @Override
    protected void onMapReady() {
        map.addOnMapClickListener(this::onMapTap);
        map.addOnCameraMoveStartedListener(reason -> {
            if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                following = false;
                refresh();
            }
        });
        refresh();
    }

    private boolean hasPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    // The permission dialog pauses the screen: when it closes, onResume restarts the search. The location calls below run only
    // after hasPermission(), which lint cannot see through.
    @SuppressLint("MissingPermission")
    @Override
    protected void onResume() {
        super.onResume();
        int chosen = SettingsActivity.nearestCount(this);
        if (chosen != count) {   // back from the settings: the map adapts to the new number
            count = chosen;
            following = true;
            zoom = Double.NaN;
        }
        store.listen(onChange);
        sendPending();
        if (hasPermission()) {
            // Coming back from the background, "here" is the location from when you left, and the first new one may take a
            // while: if the phone knows a more recent one (taken meanwhile by another app, the navigator for example) the
            // app starts from that.
            Location last = locations.getLastKnownLocation(LocationManager.FUSED_PROVIDER);
            if (last != null && (here == null || last.getElapsedRealtimeNanos() > here.getElapsedRealtimeNanos())) {
                onLocation(last);
            }
            locations.requestLocationUpdates(LocationManager.FUSED_PROVIDER,
                    new LocationRequest.Builder(INTERVAL_MS).setQuality(LocationRequest.QUALITY_HIGH_ACCURACY).build(),
                    getMainExecutor(), locationListener);
        }
        refresh();
    }

    @Override
    protected void onPause() {
        locations.removeUpdates(locationListener);
        store.stopListening(onChange);
        super.onPause();
    }

    // The notes and fountains left behind for lack of network. If it is still missing nothing is said: it will try again.
    private void sendPending() {
        OsmAuth auth = new OsmAuth(this);
        if (auth.isSignedIn()) {
            reports.send(outcome -> {
                if (outcome != Reports.Outcome.FAILED) {
                    toast(ReportActivity.message(outcome));
                }
            });
        }
        if (auth.canAddFountains()) {
            addedFountains.send(outcome -> {
                if (outcome != AddedFountains.Outcome.FAILED) {
                    toast(AddFountainActivity.message(outcome));
                }
            });
        }
    }

    private void toast(int text) {
        Toast.makeText(getApplicationContext(), text, Toast.LENGTH_LONG).show();
    }

    private void onLocation(Location l) {
        if (!following && here != null && here.distanceTo(l) > JUMP_M) {
            following = true;
            zoom = Double.NaN;
        }
        here = l;
        store.follow(l.getLatitude(), l.getLongitude());
        refresh();
    }

    // Brings location, fountains and message up to date on screen. It can be called at any time: whatever is missing is
    // skipped.
    private void refresh() {
        Set<String> excluded = reports.excluded();
        List<Fountain.Nearby> nearest = List.of();
        if (here != null && store.covers(here.getLatitude(), here.getLongitude())) {
            nearest = nearest(excluded, count);
        }
        writeStatus(nearest);
        if (fountainMap == null || here == null) {
            return;
        }
        fountainMap.markLocation(here.getLatitude(), here.getLongitude());
        fountainMap.show(nearest, allFountains(), excluded);
        if (following) {
            frame(nearest);
        }
    }

    private List<Fountain> allFountains() {
        return addedFountains.mergedWith(store.fountains());
    }

    private List<Fountain.Nearby> nearest(Set<String> excluded, int count) {
        return Fountain.nearest(Fountain.without(allFountains(), excluded),
                here.getLatitude(), here.getLongitude(), count);
    }

    // In large type what you need while riding; in small type what to do, or how far along the surroundings are until they
    // are all there.
    private void writeStatus(List<Fountain.Nearby> nearest) {
        detail.setVisibility(nearest.isEmpty() ? View.GONE : View.VISIBLE);
        detail.setText(store.cellCount() == 9 ? getString(R.string.tap_a_drop)
                : getString(R.string.downloading_surroundings, store.cellCount()));
        if (!hasPermission()) {
            status.setText(R.string.location_permission_needed);
            showAction(R.string.open_settings, v -> startActivity(new Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))));
            return;
        }
        if (here == null) {
            status.setText(R.string.locating);
        } else if (!nearest.isEmpty()) {
            status.setText(getString(R.string.nearest, FountainMap.formatDistance(nearest.get(0).meters())));
        } else if (store.covers(here.getLatitude(), here.getLongitude())) {
            status.setText(R.string.no_fountains);
        } else {
            status.setText(store.hasError() ? R.string.download_failed : R.string.downloading);
        }
        if (following) {
            action.setVisibility(View.GONE);
        } else {
            showAction(R.string.my_location, v -> {
                following = true;
                zoom = Double.NaN;
                refresh();
            });
        }
    }

    private void showAction(int text, View.OnClickListener onClick) {
        action.setText(text);
        action.setOnClickListener(onClick);
        action.setVisibility(View.VISIBLE);
    }

    // Brings onto the screen the tightest box with the location and the large drops. The margins are those of the drops:
    // the tip sticks out above the point, the distance is written underneath, and the label is wide.
    private void frame(List<Fountain.Nearby> nearest) {
        double[] b = Framing.bounds(here.getLatitude(), here.getLongitude(), nearest);
        LatLngBounds bounds = new LatLngBounds.Builder()
                .include(new LatLng(b[0], b[1]))
                .include(new LatLng(b[2], b[3]))
                .build();
        CameraPosition fit = map.getCameraForLatLngBounds(bounds, new int[] {
                Ui.dp(this, 44), Ui.dp(this, 40), Ui.dp(this, 44), Ui.dp(this, 52)});
        if (fit == null) {
            return;
        }
        zoom = Framing.stableZoom(zoom, fit.zoom);
        map.easeCamera(CameraUpdateFactory.newCameraPosition(
                new CameraPosition.Builder().target(fit.target).zoom(zoom).build()), 600);
    }

    private boolean onMapTap(LatLng where) {
        Fountain f = here == null ? null : fountainMap.tapped(map.getProjection().toScreenLocation(where));
        if (f == null) {
            return false;
        }
        Fountain.Nearby n = new Fountain.Nearby(f, f.metersFrom(here.getLatitude(), here.getLongitude()));
        List<Fountain.Nearby> first = nearest(reports.excluded(), 1);
        startActivity(FountainActivity.intent(this, n, !first.isEmpty() && first.get(0).fountain() == f));
        return true;
    }

    private ImageButton settingsButton() {
        ImageButton b = Ui.roundButton(this, R.drawable.ic_settings, R.string.settings, true);
        b.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        return b;
    }

    private ImageButton addButton() {
        ImageButton b = Ui.roundButton(this, R.drawable.ic_add, R.string.new_fountain, true);
        b.setOnClickListener(v -> {
            if (here == null) {
                toast(R.string.locating);
            } else {
                startActivity(AddFountainActivity.intent(this, here.getLatitude(), here.getLongitude()));
            }
        });
        return b;
    }

    // At the top of the screen, the icon and the name: without them, with the app open, you cannot tell which app it is.
    private LinearLayout titleBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int m = Ui.dp(this, 16);
        bar.setPadding(m, m / 2, m, m / 2);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        int side = Ui.dp(this, 36);
        bar.addView(icon, new LinearLayout.LayoutParams(side, side));
        TextView name = Ui.text(this, 22, R.color.text, true);
        name.setText(R.string.app_name);
        name.setPadding(Ui.dp(this, 12), 0, 0, 0);
        bar.addView(name);
        return bar;
    }

    private void build(Bundle savedState) {
        LinearLayout root = Ui.column(this);
        root.setFitsSystemWindows(true);   // the app is drawn edge to edge: this keeps it clear of the phone's bars
        root.addView(titleBar());
        FrameLayout top = new FrameLayout(this);
        top.addView(createMap(savedState));
        int side = Ui.dp(this, 56);
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(side, side, Gravity.TOP | Gravity.END);
        corner.setMargins(0, Ui.dp(this, 12), Ui.dp(this, 12), 0);
        top.addView(settingsButton(), corner);
        FrameLayout.LayoutParams lower = new FrameLayout.LayoutParams(side, side, Gravity.BOTTOM | Gravity.END);
        lower.setMargins(0, 0, Ui.dp(this, 12), Ui.dp(this, 12));
        top.addView(addButton(), lower);
        root.addView(top, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout bottom = Ui.column(this);
        int m = Ui.dp(this, 16);
        bottom.setPadding(m, m * 3 / 4, m, m * 3 / 4);
        status = Ui.text(this, 22, R.color.text, true);
        bottom.addView(status);
        detail = Ui.text(this, 15, R.color.text, false);
        bottom.addView(detail);
        action = Ui.button(this, true);
        bottom.addView(action, Ui.withTopMargin(this));
        root.addView(bottom);
        setContentView(root);
    }
}
