// Where the OpenStreetMap website brings you back after signing in through the browser (address fontivago://osm). It has no
// screen of its own: it completes the sign-in, sends the notes and fountains that were waiting for it, says how it went and
// goes back to the map.
package it.marcopreti.fontivago;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import org.json.JSONException;

import java.io.IOException;

public class OsmCallbackActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        Uri callback = getIntent().getData();
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
        if (callback == null) {
            return;
        }
        new Thread(() -> {
            boolean succeeded;
            try {
                succeeded = new OsmAuth(getApplicationContext()).completeSignIn(callback);
            } catch (IOException | JSONException e) {
                Log.w("Fontivago", "signing in to OpenStreetMap: " + e);
                succeeded = false;
            }
            boolean signedIn = succeeded;
            getMainExecutor().execute(() -> {
                toast(signedIn ? R.string.sign_in_succeeded : R.string.sign_in_failed);
                if (signedIn) {
                    Reports.get(getApplicationContext()).send(outcome -> toast(ReportActivity.message(outcome)));
                    AddedFountains.get(getApplicationContext()).send(outcome -> toast(AddFountainActivity.message(outcome)));
                }
            });
        }).start();
    }

    private void toast(int text) {
        Toast.makeText(getApplicationContext(), text, Toast.LENGTH_LONG).show();
    }
}
