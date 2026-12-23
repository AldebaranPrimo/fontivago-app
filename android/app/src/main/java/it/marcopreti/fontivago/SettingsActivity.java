// The settings: how many fountains to highlight on the map, when the list was last updated, and the connection to
// OpenStreetMap for reporting and adding. At the bottom, the privacy policy and the installed version.
// Every choice takes effect immediately and stays saved.
package it.marcopreti.fontivago;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public class SettingsActivity extends Activity {

    // Preference file and key, stored on the phone: do not change.
    private static final String PREFS = "impostazioni";
    private static final String KEY_COUNT = "quante";
    private static final int DEFAULT_COUNT = 3;
    private static final int MAX_COUNT = 6;
    private static final String PRIVACY_POLICY = "https://marcopreti.it/app/fontivago/privacy.html";

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Runnable onChange = this::showListStatus;
    private TextView updatedLabel;
    private Button updateButton;
    private TextView osmStatus;
    private Button connectButton;

    // How many nearest fountains to show as large drops.
    static int nearestCount(Context c) {
        return c.getSharedPreferences(PREFS, MODE_PRIVATE).getInt(KEY_COUNT, DEFAULT_COUNT);
    }

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        LinearLayout root = Ui.column(this);
        root.setFitsSystemWindows(true);
        LinearLayout content = Ui.column(this);
        int m = Ui.dp(this, 16);
        content.setPadding(m, m, m, m);
        ScrollView scroll = new ScrollView(this);   // with the phone's large font sizes the sections do not all fit
        scroll.addView(content);
        root.addView(scroll);

        content.addView(Ui.header(this, R.string.settings, this::finish));
        section(content, R.string.how_many);
        TextView explanation = Ui.text(this, 16, R.color.text_secondary, false);
        explanation.setText(R.string.how_many_explanation);
        content.addView(explanation, Ui.withTopMargin(this));

        String[] numbers = new String[MAX_COUNT];
        for (int i = 0; i < MAX_COUNT; i++) {
            numbers[i] = String.valueOf(i + 1);
        }
        content.addView(Ui.choiceRow(this, numbers, nearestCount(this) - 1, 18, 60, i ->
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt(KEY_COUNT, i + 1).apply()), Ui.withTopMargin(this));

        section(content, R.string.fountain_list);
        updatedLabel = Ui.text(this, 16, R.color.text_secondary, false);
        content.addView(updatedLabel, Ui.withTopMargin(this));
        updateButton = Ui.button(this, false);
        updateButton.setText(R.string.update_now);
        updateButton.setOnClickListener(v -> {
            FountainStore.get(this).refreshNow();
            showListStatus();
        });
        content.addView(updateButton, Ui.withTopMargin(this));

        section(content, R.string.osm);
        osmStatus = Ui.text(this, 16, R.color.text_secondary, false);
        content.addView(osmStatus, Ui.withTopMargin(this));
        connectButton = Ui.button(this, false);
        content.addView(connectButton, Ui.withTopMargin(this));

        section(content, R.string.privacy);
        Button policy = Ui.button(this, false);
        policy.setText(R.string.read_privacy_policy);
        policy.setOnClickListener(v -> openPrivacyPolicy());
        content.addView(policy, Ui.withTopMargin(this));

        // The installed version, to tell whether the Play Store has already delivered the latest one.
        TextView version = Ui.text(this, 14, R.color.text_secondary, false);
        version.setText(getString(R.string.version, versionName()));
        version.setGravity(Gravity.CENTER_HORIZONTAL);
        version.setPadding(0, Ui.dp(this, 32), 0, 0);
        content.addView(version);
        setContentView(root);
    }

    // The version name written in the package (versionName in build.gradle.kts). The package is this very one, so it is
    // always there: the exception is only for the compiler's benefit.
    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), PackageManager.PackageInfoFlags.of(0)).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "?";
        }
    }

    private void openPrivacyPolicy() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_LONG).show();
        }
    }

    private void section(LinearLayout content, int title) {
        TextView t = Ui.text(this, 20, R.color.text, true);
        t.setText(title);
        t.setPadding(0, Ui.dp(this, 24), 0, 0);
        content.addView(t);
    }

    // After signing in through the browser you may come back here: the status is read again every time.
    @Override
    protected void onResume() {
        super.onResume();
        FountainStore.get(this).listen(onChange);
        showListStatus();
        showOsmStatus();
    }

    @Override
    protected void onPause() {
        FountainStore.get(this).stopListening(onChange);
        super.onPause();
    }

    // The areas are downloaded again one at a time: until they are all fresh, the page says the work is in progress.
    private void showListStatus() {
        FountainStore store = FountainStore.get(this);
        long updatedAt = store.updatedAt();
        if (updatedAt > 0) {
            updatedLabel.setText(getString(R.string.list_updated_on,
                    DATE_FORMAT.format(Instant.ofEpochMilli(updatedAt).atZone(ZoneId.systemDefault()))));
        } else {
            updatedLabel.setText(store.hasError() ? R.string.list_error : R.string.list_updating);
        }
        updateButton.setEnabled(updatedAt > 0);
        updateButton.setAlpha(updatedAt > 0 ? 1f : 0.5f);
    }

    private void showOsmStatus() {
        OsmAuth auth = new OsmAuth(this);
        boolean signedIn = auth.isSignedIn();
        int notes = Reports.get(this).pendingCount();
        int added = AddedFountains.get(this).pendingCount();
        String user = auth.userName();
        String connected = user == null ? getString(R.string.osm_connected) : getString(R.string.osm_connected_as, user);
        osmStatus.setText((signedIn ? connected : getString(R.string.osm_disconnected))
                + (signedIn && !auth.canAddFountains() ? " " + getString(R.string.osm_reconnect) : "")
                + (notes == 0 ? "" : "\n" + getResources().getQuantityString(R.plurals.notes_pending, notes, notes))
                + (added == 0 ? "" : "\n" + getResources().getQuantityString(R.plurals.fountains_pending, added, added)));
        connectButton.setText(signedIn ? R.string.disconnect : R.string.connect);
        connectButton.setOnClickListener(v -> {
            if (signedIn) {
                auth.forget();
                showOsmStatus();
            } else {
                ReportActivity.openSignIn(this);
            }
        });
    }
}
