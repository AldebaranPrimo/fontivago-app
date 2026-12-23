// Reporting to OpenStreetMap that a fountain is not working. Two steps: you pick the problem, then you see the text of the
// note, which can be edited, and press "Send". Nothing goes by itself: notes are public and cannot be deleted.
// If the fountain has already been reported, this page also lets you cancel the report and put it back among the nearest.
package it.marcopreti.fontivago;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.location.LocationManager;
import android.location.LocationRequest;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.time.LocalDate;

public class ReportActivity extends Activity {

    private static final String EXTRA_OSM_ID = "osm_id";
    private static final String EXTRA_LAT = "lat";
    private static final String EXTRA_LON = "lon";
    private static final String STATE_PROBLEM = "problem";

    private Reports reports;
    private String osmId;
    private Report.Problem problem;   // null while on the list
    private EditText noteField;
    private TextView locationLabel;
    private Button sendButton;
    private final OnBackInvokedCallback backToListCallback = this::backToList;
    private Location here;             // needed only when the fountain is somewhere else

    static Intent intent(Context c, Fountain f) {
        return new Intent(c, ReportActivity.class)
                .putExtra(EXTRA_OSM_ID, f.osmId()).putExtra(EXTRA_LAT, f.lat()).putExtra(EXTRA_LON, f.lon());
    }

    // What to say after a send attempt.
    static int message(Reports.Outcome outcome) {
        return switch (outcome) {
            case SENT -> R.string.note_sent;
            case SIGN_IN_NEEDED -> R.string.note_needs_sign_in;
            case FAILED -> R.string.note_postponed;
        };
    }

    // Opens the OpenStreetMap website in the browser to sign in; you then come back through OsmCallbackActivity.
    static void openSignIn(Activity a) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, new OsmAuth(a).beginSignIn()));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(a, R.string.no_browser, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        reports = Reports.get(this);
        osmId = getIntent().getStringExtra(EXTRA_OSM_ID);
        String chosen = savedState == null ? null : savedState.getString(STATE_PROBLEM);
        if (chosen == null) {
            showProblems();
        } else {
            showPreview(Report.Problem.valueOf(chosen));
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_PROBLEM, problem == null ? null : problem.name());
    }

    // ---- First step: what is wrong ----

    private void showProblems() {
        LinearLayout content = page();
        content.addView(Ui.header(this, R.string.report_problem, this::finish));
        Report existing = reports.about(osmId);
        if (existing != null) {
            addText(content, existing.summary(this::getString));
            Button cancel = Ui.button(this, true);
            cancel.setText(R.string.cancel_report);
            cancel.setOnClickListener(v -> {
                reports.cancel(osmId);
                Toast.makeText(this, existing.sent() ? R.string.report_cancelled_note_stays : R.string.report_cancelled, Toast.LENGTH_LONG).show();
                finish();
            });
            content.addView(cancel, Ui.withTopMargin(this));
            addText(content, getString(R.string.report_something_else));
        }
        for (Report.Problem p : Report.Problem.values()) {
            Button b = Ui.button(this, false);
            b.setText(p.label);
            b.setOnClickListener(v -> showPreview(p));
            content.addView(b, Ui.withTopMargin(this));
        }
    }

    // ---- Second step: the text, and sending ----

    private void showPreview(Report.Problem chosen) {
        problem = chosen;
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, backToListCallback);
        LinearLayout content = page();
        content.addView(Ui.header(this, R.string.your_note, this::backToList));
        String footer = Report.footer(osmId, LocalDate.now(), this::getString);

        noteField = new EditText(this);
        noteField.setId(android.R.id.edit);   // with an id, Android keeps the typed text by itself
        noteField.setTextSize(18);
        noteField.setTextColor(getColor(R.color.text));
        noteField.setGravity(Gravity.TOP);
        noteField.setMinLines(3);
        noteField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        noteField.setFilters(new InputFilter[] {new InputFilter.LengthFilter(Report.MAX_LENGTH - footer.length())});
        noteField.setHint(R.string.note_hint);
        noteField.setHintTextColor(getColor(R.color.text_secondary));
        noteField.setText(chosen.noteStart == 0 ? "" : getString(chosen.noteStart));
        noteField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateSendButton();
            }
        });
        content.addView(noteField, Ui.withTopMargin(this));
        addText(content, footer.trim());
        locationLabel = addText(content, "");
        locationLabel.setVisibility(chosen == Report.Problem.MOVED ? TextView.VISIBLE : TextView.GONE);
        addText(content, getString(R.string.note_is_public));

        sendButton = Ui.button(this, true);
        sendButton.setText(R.string.send);
        sendButton.setOnClickListener(v -> send(footer));
        content.addView(sendButton, Ui.withTopMargin(this));
        if (chosen == Report.Problem.MOVED) {
            findLocation();
        }
        updateSendButton();
    }

    // Without text there is no note; and a fountain that has moved needs its real location.
    private void updateSendButton() {
        boolean ready = !noteField.getText().toString().isBlank() && (problem != Report.Problem.MOVED || here != null);
        sendButton.setEnabled(ready);
        sendButton.setAlpha(ready ? 1f : 0.5f);
    }

    // A fresh location, taken now: the map's one might be a few streets old.
    private void findLocation() {
        locationLabel.setText(R.string.locating);
        LocationManager locations = getSystemService(LocationManager.class);
        try {
            locations.getCurrentLocation(LocationManager.FUSED_PROVIDER,
                    new LocationRequest.Builder(0).setQuality(LocationRequest.QUALITY_HIGH_ACCURACY).build(),
                    null, getMainExecutor(), l -> {
                        here = l;
                        locationLabel.setText(l == null ? getString(R.string.location_not_found)
                                : getString(R.string.note_at_your_location, Math.round(l.getAccuracy())));
                        updateSendButton();
                    });
        } catch (SecurityException e) {
            locationLabel.setText(R.string.location_permission_needed);
        }
    }

    private void send(String footer) {
        boolean moved = problem == Report.Problem.MOVED;
        reports.add(new Report(osmId,
                moved ? here.getLatitude() : getIntent().getDoubleExtra(EXTRA_LAT, 0),
                moved ? here.getLongitude() : getIntent().getDoubleExtra(EXTRA_LON, 0),
                problem, noteField.getText().toString().trim() + footer, LocalDate.now(), false, false));
        if (new OsmAuth(this).isSignedIn()) {
            Context app = getApplicationContext();
            reports.send(outcome -> Toast.makeText(app, message(outcome), Toast.LENGTH_LONG).show());
        } else {
            openSignIn(this);
        }
        finish();
    }

    // The "back" gesture from the text returns to the list; from the list, without this callback, it leaves the page.
    private void backToList() {
        getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backToListCallback);
        problem = null;
        showProblems();
    }

    private LinearLayout page() {
        ScrollView outer = new ScrollView(this);
        outer.setFitsSystemWindows(true);
        LinearLayout content = Ui.column(this);
        int m = Ui.dp(this, 16);
        content.setPadding(m, m, m, m);
        outer.addView(content);
        setContentView(outer);
        return content;
    }

    private TextView addText(LinearLayout content, String what) {
        TextView t = Ui.text(this, 16, R.color.text_secondary, false);
        t.setText(what);
        content.addView(t, Ui.withTopMargin(this));
        return t;
    }
}
