// The watch's only screen: the map with the fountains nearest to where you are, framed by itself as on the phone. A tap on a
// drop starts Google Maps navigation by bike on the watch itself; whether Maps on the watch accepts it is what this test app
// is for. Three fountains, as many as the phone shows unless chosen otherwise, without the small drops of the ones further
// away: on a watch they would only cover the map.
// The map cannot be moved by hand: on the watch a sideways swipe closes the app, and the framing does the work.
// The location is used only while the screen is open.
package it.marcopreti.fontivago;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.location.LocationRequest;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.UiSettings;

import java.util.List;
import java.util.Locale;
import java.util.Set;

public class WatchActivity extends MapActivity {

    private static final int COUNT = 3;
    private static final int INTERVAL_MS = 2000;
    private static final String GOOGLE_MAPS = "com.google.android.apps.maps";

    private final LocationListener locationListener = this::onLocation;
    private LocationManager locations;
    private String provider;   // null if the watch has no location source
    private FountainStore store;
    private final Runnable onChange = this::refresh;

    private TextView status;
    private Location here;
    private double zoom = Double.NaN;   // the last one set by the app; NaN until the first framing

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        locations = getSystemService(LocationManager.class);
        // The fused location, as on the phone; on a watch without it, the first source it has. With none, the screen keeps
        // saying it is looking for the location.
        for (String p : List.of(
                LocationManager.FUSED_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            if (provider == null && locations.hasProvider(p)) {
                provider = p;
            }
        }
        store = FountainStore.get(this);
        build(savedState);
        if (!hasPermission()) {
            requestPermission();
        }
    }

    @Override
    protected void onMapReady() {
        UiSettings ui = map.getUiSettings();
        ui.setAllGesturesEnabled(false);
        // On the round screen the corners are missing: the logo goes, and the button with the map's credits, which the
        // licences of OpenStreetMap and OpenTopoMap require, moves to the bottom in the middle.
        ui.setLogoEnabled(false);
        ui.setAttributionGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        ui.setAttributionMargins(0, 0, 0, dp(4));
        map.addOnMapClickListener(this::onMapTap);
        refresh();
    }

    private boolean hasPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestPermission() {
        requestPermissions(new String[] {
                Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
    }

    // The permission dialog pauses the screen: when it closes, onResume restarts the search. The location calls below run only
    // after hasPermission(), which lint cannot see through.
    @SuppressLint("MissingPermission")
    @Override
    protected void onResume() {
        super.onResume();
        store.listen(onChange);
        if (hasPermission() && provider != null) {
            // The last location the watch knows, so that the map is there straight away; then the new ones.
            Location last = locations.getLastKnownLocation(provider);
            if (last != null && (here == null || last.getElapsedRealtimeNanos() > here.getElapsedRealtimeNanos())) {
                onLocation(last);
            }
            locations.requestLocationUpdates(provider,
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

    private void onLocation(Location l) {
        here = l;
        store.follow(l.getLatitude(), l.getLongitude());
        refresh();
    }

    // Brings location, fountains and message up to date on screen. It can be called at any time: whatever is missing is
    // skipped.
    private void refresh() {
        List<Fountain.Nearby> nearest = List.of();
        if (here != null && store.covers(here.getLatitude(), here.getLongitude())) {
            nearest = Fountain.nearest(store.fountains(), here.getLatitude(), here.getLongitude(), COUNT);
        }
        writeStatus(nearest);
        if (fountainMap == null || here == null) {
            return;
        }
        fountainMap.markLocation(here.getLatitude(), here.getLongitude());
        // No small drops: the list of all the fountains stays empty, always the same one.
        fountainMap.show(nearest, List.of(), Set.of());
        frame(nearest);
    }

    // With the drops on the map nothing is written: the distances are under the drops. Otherwise, what is happening.
    private void writeStatus(List<Fountain.Nearby> nearest) {
        int text;
        if (!hasPermission()) {
            text = R.string.location_permission_needed;
        } else if (here == null) {
            text = R.string.locating;
        } else if (!nearest.isEmpty()) {
            status.setVisibility(View.GONE);
            return;
        } else if (store.covers(here.getLatitude(), here.getLongitude())) {
            text = R.string.no_fountains;
        } else {
            text = store.hasError() ? R.string.download_failed : R.string.downloading;
        }
        status.setText(text);
        status.setVisibility(View.VISIBLE);
    }

    // Without the permission, a tap on the message asks for it again; if Android no longer shows the question, it opens the
    // app's settings.
    private void onStatusTap(View v) {
        if (hasPermission()) {
            return;
        }
        if (shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
            requestPermission();
        } else {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)));
            } catch (ActivityNotFoundException e) {
                requestPermission();
            }
        }
    }

    // The tightest box with the location and the drops, inside the part of the round screen where they can be seen whole.
    // The first time the map jumps there without animation: on the watch every background image in between costs time.
    private void frame(List<Fountain.Nearby> nearest) {
        double[] b = Framing.bounds(here.getLatitude(), here.getLongitude(), nearest);
        LatLngBounds bounds = new LatLngBounds.Builder()
                .include(new LatLng(b[0], b[1]))
                .include(new LatLng(b[2], b[3]))
                .build();
        DisplayMetrics m = getResources().getDisplayMetrics();
        int[] padding = WatchFraming.padding(mapView.getWidth(), mapView.getHeight(), m.density,
                getResources().getConfiguration().isScreenRound());
        CameraPosition fit = map.getCameraForLatLngBounds(bounds, padding);
        if (fit == null) {
            return;
        }
        boolean first = Double.isNaN(zoom);
        zoom = Framing.stableZoom(zoom, fit.zoom);
        CameraPosition target = new CameraPosition.Builder().target(fit.target).zoom(zoom).build();
        if (first) {
            map.moveCamera(CameraUpdateFactory.newCameraPosition(target));
        } else {
            map.easeCamera(CameraUpdateFactory.newCameraPosition(target), 600);
        }
    }

    private boolean onMapTap(LatLng where) {
        Fountain f = fountainMap.tapped(map.getProjection().toScreenLocation(where));
        if (f == null) {
            return false;
        }
        navigate(f);
        return true;
    }

    // Google Maps already navigating by bike, as on the phone; if it is not on the watch, any maps app that opens the place.
    // The log says which one started: useful for the first tests on the wrist.
    private void navigate(Fountain f) {
        String latLon = String.format(Locale.ROOT, "%.6f,%.6f", f.lat(), f.lon());
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + latLon + "&mode=b"))
                    .setPackage(GOOGLE_MAPS));
            Log.i("Fontivago", "navigation started with Google Maps on the watch");
        } catch (ActivityNotFoundException e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + latLon)));
                Log.i("Fontivago", "Google Maps did not accept the navigation: place opened with another app");
            } catch (ActivityNotFoundException e2) {
                Log.i("Fontivago", "no app on the watch opens a place");
                Toast.makeText(this, R.string.no_maps_app, Toast.LENGTH_LONG).show();
            }
        }
    }

    // The whole screen is the map; the message sits in the lower part, narrow enough to stay inside the round glass.
    private void build(Bundle savedState) {
        FrameLayout root = new FrameLayout(this);
        root.addView(createMap(savedState));
        status = new TextView(this);
        status.setTextColor(0xFFFFFFFF);
        status.setTextSize(14);
        status.setGravity(Gravity.CENTER);
        int p = dp(8);
        status.setPadding(p, p / 2, p, p / 2);
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xCC000000);
        background.setCornerRadius(dp(12));
        status.setBackground(background);
        status.setOnClickListener(this::onStatusTap);
        DisplayMetrics m = getResources().getDisplayMetrics();
        FrameLayout.LayoutParams lower = new FrameLayout.LayoutParams(
                Math.round(m.widthPixels * 0.68f), FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lower.bottomMargin = Math.round(m.heightPixels * 0.16f);
        root.addView(status, lower);
        setContentView(root);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
