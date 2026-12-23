// Adding a missing fountain to the map. Everything on one page: at the top you move the map until the tip of the pin, fixed
// in the centre, sits on the fountain; below are three choices with defaults already set, and the button. The other
// fountains stay visible and, if there is already one nearby, the page says so. Nothing is sent without pressing "Add to
// map".
package it.marcopreti.fontivago;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;

public class AddFountainActivity extends MapActivity {

    private static final String EXTRA_LAT = "lat";
    private static final String EXTRA_LON = "lon";
    private static final double ZOOM = 17;
    private static final double NEARBY_M = 50;   // closer than this it might be the same one

    private AddedFountain.Kind kind = AddedFountain.Kind.DRINKING_FOUNTAIN;
    private AddedFountain.Answer openInWinter = AddedFountain.Answer.DONT_KNOW;
    private AddedFountain.Answer bottleFits = AddedFountain.Answer.DONT_KNOW;
    private TextView warning;
    private Button addButton;

    static Intent intent(Context c, double lat, double lon) {
        return new Intent(c, AddFountainActivity.class).putExtra(EXTRA_LAT, lat).putExtra(EXTRA_LON, lon);
    }

    // What to say after a send attempt.
    static int message(AddedFountains.Outcome outcome) {
        return switch (outcome) {
            case ADDED -> R.string.fountain_added;
            case ALREADY_THERE -> R.string.fountain_already_there;
            case SIGN_IN_NEEDED -> R.string.fountain_needs_sign_in;
            case FAILED -> R.string.fountain_postponed;
        };
    }

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        build(savedState);
    }

    @Override
    protected void onMapReady() {
        double lat = getIntent().getDoubleExtra(EXTRA_LAT, 0);
        double lon = getIntent().getDoubleExtra(EXTRA_LON, 0);
        fountainMap.markLocation(lat, lon);
        fountainMap.show(List.of(), allFountains(), Reports.get(this).excluded());
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(lat, lon), ZOOM));
        map.addOnCameraIdleListener(this::checkNearby);
        checkNearby();
        addButton.setEnabled(true);
        addButton.setAlpha(1f);
    }

    private List<Fountain> allFountains() {
        return AddedFountains.get(this).mergedWith(FountainStore.get(this).fountains());
    }

    private void checkNearby() {
        LatLng point = map.getCameraPosition().target;
        List<Fountain.Nearby> n = Fountain.nearest(allFountains(), point.getLatitude(), point.getLongitude(), 1);
        boolean duplicate = !n.isEmpty() && n.get(0).meters() < NEARBY_M;
        warning.setText(duplicate ? getString(R.string.already_nearby, Math.round(n.get(0).meters())) : getString(R.string.move_map));
        warning.setTextColor(getColor(duplicate ? R.color.warning : R.color.text_secondary));
    }

    private void add() {
        LatLng point = map.getCameraPosition().target;
        AddedFountains added = AddedFountains.get(this);
        added.add(AddedFountain.create(point.getLatitude(), point.getLongitude(), kind, openInWinter, bottleFits,
                LocalDate.now(), System.currentTimeMillis()));
        if (new OsmAuth(this).canAddFountains()) {
            Context app = getApplicationContext();
            added.send(outcome -> Toast.makeText(app, message(outcome), Toast.LENGTH_LONG).show());
        } else {
            ReportActivity.openSignIn(this);
        }
        finish();
    }

    private void build(Bundle savedState) {
        LinearLayout root = Ui.column(this);
        root.setFitsSystemWindows(true);
        FrameLayout top = new FrameLayout(this);
        top.addView(createMap(savedState));
        // The tip of the pin is at the bottom of the drawing: raising it by half its height puts it in the centre of the map.
        ImageView pin = new ImageView(this);
        pin.setImageResource(R.drawable.ic_pin);
        int side = Ui.dp(this, 56);
        pin.setTranslationY(-side / 2f);
        top.addView(pin, new FrameLayout.LayoutParams(side, side, Gravity.CENTER));
        ImageButton arrow = Ui.roundButton(this, R.drawable.ic_back, R.string.back, true);
        arrow.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(side, side, Gravity.TOP | Gravity.START);
        corner.setMargins(Ui.dp(this, 12), Ui.dp(this, 12), 0, 0);
        top.addView(arrow, corner);
        root.addView(top, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = Ui.column(this);
        int m = Ui.dp(this, 16);
        bottom.setPadding(m, m * 3 / 4, m, m);
        TextView title = Ui.text(this, 22, R.color.text, true);
        title.setText(R.string.new_fountain);
        bottom.addView(title);
        warning = Ui.text(this, 16, R.color.text_secondary, false);
        warning.setText(R.string.move_map);
        warning.setMinLines(2);   // constant height: otherwise the map shifts when the text changes
        bottom.addView(warning);

        bottom.addView(Ui.choiceRow(this, Arrays.stream(AddedFountain.Kind.values()).map(k -> getString(k.label)).toArray(String[]::new),
                kind.ordinal(), 14, 48, i -> kind = AddedFountain.Kind.values()[i]), Ui.withTopMargin(this));
        bottom.addView(question(R.string.ask_open_in_winter, i -> openInWinter = AddedFountain.Answer.values()[i]), Ui.withTopMargin(this));
        bottom.addView(question(R.string.ask_bottle_fits, i -> bottleFits = AddedFountain.Answer.values()[i]), Ui.withTopMargin(this));

        addButton = Ui.button(this, true);
        addButton.setText(R.string.add_to_map);
        addButton.setEnabled(false);   // until the map is ready there is no knowing where to put it
        addButton.setAlpha(0.5f);
        addButton.setOnClickListener(v -> add());
        bottom.addView(addButton, Ui.withTopMargin(this));
        TextView publicNotice = Ui.text(this, 14, R.color.text_secondary, false);
        publicNotice.setText(R.string.addition_is_public);
        publicNotice.setPadding(0, Ui.dp(this, 6), 0, 0);
        bottom.addView(publicNotice);
        root.addView(bottom);
        setContentView(root);
    }

    // A question on the left and, on the right, Yes, No and Don't know. It starts from "Don't know".
    private View question(int text, IntConsumer onAnswer) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = Ui.text(this, 16, R.color.text, false);
        t.setText(text);
        row.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.choiceRow(this, new String[] {getString(R.string.yes), getString(R.string.no), getString(R.string.dont_know)},
                        AddedFountain.Answer.DONT_KNOW.ordinal(), 14, 48, onAnswer),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f));
        return row;
    }
}
