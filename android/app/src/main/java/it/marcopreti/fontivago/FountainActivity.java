// A fountain's page, opened by tapping it on the map: the spot seen close up, the little OpenStreetMap knows about it and
// the buttons to be guided there, with Google Maps on the phone or with the navigation of the Garmin bike computer. The
// flag next to the name is for reporting that something is wrong.
package it.marcopreti.fontivago;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class FountainActivity extends MapActivity {

    private static final String EXTRA_OSM_ID = "osm_id";
    private static final String EXTRA_LAT = "lat";
    private static final String EXTRA_LON = "lon";
    private static final String EXTRA_METERS = "meters";
    private static final String EXTRA_NEAREST = "nearest";
    private static final String EXTRA_TAGS = "tags";

    // The maximum detail of OpenTopoMap's images, enlarged once: any closer and it would just look grainy.
    private static final double ZOOM = 17;

    private Fountain fountain;
    private TextView reportedLabel;

    // Prepares the page's opening. "nearest": it is the closest one, so its drop is orange here too.
    static Intent intent(Context c, Fountain.Nearby n, boolean nearest) {
        Bundle tags = new Bundle();
        n.fountain().tags().forEach(tags::putString);
        return new Intent(c, FountainActivity.class)
                .putExtra(EXTRA_OSM_ID, n.fountain().osmId())
                .putExtra(EXTRA_LAT, n.fountain().lat())
                .putExtra(EXTRA_LON, n.fountain().lon())
                .putExtra(EXTRA_METERS, n.meters())
                .putExtra(EXTRA_NEAREST, nearest)
                .putExtra(EXTRA_TAGS, tags);
    }

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        Bundle b = getIntent().getBundleExtra(EXTRA_TAGS);
        Map<String, String> tags = new HashMap<>();
        for (String key : b.keySet()) {
            tags.put(key, b.getString(key));
        }
        fountain = new Fountain(getIntent().getStringExtra(EXTRA_OSM_ID),
                getIntent().getDoubleExtra(EXTRA_LAT, 0), getIntent().getDoubleExtra(EXTRA_LON, 0), tags);
        build(savedState);
    }

    @Override
    protected void onMapReady() {
        refresh();
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(fountain.lat(), fountain.lon()), ZOOM));
    }

    // Coming back from the report page, something may have changed.
    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        Report r = Reports.get(this).about(fountain.osmId());
        boolean pending = AddedFountains.get(this).isPending(fountain.osmId());
        reportedLabel.setVisibility(r == null && !pending ? View.GONE : View.VISIBLE);
        reportedLabel.setText(pending ? getString(R.string.added_not_sent) : r == null ? "" : r.summary(this::getString));
        if (fountainMap != null) {
            int color = getIntent().getBooleanExtra(EXTRA_NEAREST, false) ? R.color.drop_nearest : R.color.drop;
            fountainMap.showSingle(new Fountain.Nearby(fountain, meters()),
                    r != null && r.excludes(LocalDate.now()) ? R.color.drop_excluded : color);
        }
    }

    private double meters() {
        return getIntent().getDoubleExtra(EXTRA_METERS, 0);
    }

    private String latLon() {
        return latLon(fountain.lat(), fountain.lon());
    }

    private static String latLon(double lat, double lon) {
        return String.format(Locale.ROOT, "%.6f,%.6f", lat, lon);
    }

    // Shares the location with Garmin Connect, as Google Maps would: from there you pick the device and send. The text must
    // have this form, name with the link underneath: Garmin Connect rejected the other forms tried.
    private void navigateWithGarmin() {
        try {
            startActivity(new Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .setPackage("com.garmin.android.apps.connectmobile")
                    .putExtra(Intent.EXTRA_TEXT,
                            FountainInfo.title(fountain.tags(), this::getString) + "\nhttps://maps.google.com/?q=" + latLon()));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_garmin, Toast.LENGTH_LONG).show();
        }
    }

    // Google Maps already navigating, by bike, towards that point. The widget uses it too.
    static Intent googleNavigation(double lat, double lon) {
        return new Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + latLon(lat, lon) + "&mode=b"))
                .setPackage("com.google.android.apps.maps");
    }

    // Opens Google Maps already navigating; if it is not there, any other maps app installed.
    private void navigateWithGoogle() {
        try {
            startActivity(googleNavigation(fountain.lat(), fountain.lon()));
        } catch (ActivityNotFoundException e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + latLon())));
            } catch (ActivityNotFoundException e2) {
                Toast.makeText(this, R.string.no_maps_app, Toast.LENGTH_LONG).show();
            }
        }
    }

    // A fountain not yet on the map cannot be reported, but it can still be withdrawn.
    private ImageButton discardButton() {
        ImageButton b = Ui.roundButton(this, R.drawable.ic_discard, R.string.discard, false);
        b.setOnClickListener(v -> {
            AddedFountains.get(this).discard(fountain.osmId());
            finish();
        });
        return b;
    }

    private ImageButton flagButton() {
        ImageButton b = Ui.roundButton(this, R.drawable.ic_flag, R.string.report_problem, false);
        b.setOnClickListener(v -> startActivity(ReportActivity.intent(this, fountain)));
        return b;
    }

    private void build(Bundle savedState) {
        LinearLayout root = Ui.column(this);
        root.setFitsSystemWindows(true);
        FrameLayout top = new FrameLayout(this);
        top.addView(createMap(savedState));
        ImageButton arrow = Ui.roundButton(this, R.drawable.ic_back, R.string.back, true);
        arrow.setOnClickListener(v -> finish());
        int large = Ui.dp(this, 56);
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(large, large, Gravity.TOP | Gravity.START);
        corner.setMargins(Ui.dp(this, 12), Ui.dp(this, 12), 0, 0);
        top.addView(arrow, corner);
        root.addView(top, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = Ui.column(this);
        int m = Ui.dp(this, 16);
        bottom.setPadding(m, m * 3 / 4, m, m);
        TextView title = Ui.text(this, 22, R.color.text, true);
        title.setText(FountainInfo.title(fountain.tags(), this::getString));
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        int side = Ui.dp(this, 48);
        header.addView(AddedFountains.get(this).isPending(fountain.osmId()) ? discardButton() : flagButton(), new LinearLayout.LayoutParams(side, side));
        bottom.addView(header);
        TextView distance = Ui.text(this, 18, R.color.text, false);
        distance.setText(getString(R.string.straight_line_distance, FountainMap.formatDistance(meters())));
        bottom.addView(distance);
        reportedLabel = Ui.text(this, 16, R.color.text, true);
        reportedLabel.setPadding(0, Ui.dp(this, 4), 0, 0);
        bottom.addView(reportedLabel);
        for (String line : FountainInfo.lines(fountain.tags(), this::getString)) {
            TextView t = Ui.text(this, 16, R.color.text_secondary, false);
            t.setText(line);
            t.setMaxLines(3);   // a long description must not push the buttons off the screen
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setPadding(0, Ui.dp(this, 4), 0, 0);
            bottom.addView(t);
        }
        Button garmin = Ui.button(this, true);
        garmin.setText(R.string.navigate_garmin);
        garmin.setOnClickListener(v -> navigateWithGarmin());
        bottom.addView(garmin, Ui.withTopMargin(this));
        Button google = Ui.button(this, false);
        google.setText(R.string.navigate_google);
        google.setOnClickListener(v -> navigateWithGoogle());
        bottom.addView(google, Ui.withTopMargin(this));
        root.addView(bottom);
        setContentView(root);
    }
}
