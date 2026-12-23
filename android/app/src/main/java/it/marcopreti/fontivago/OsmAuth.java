// Signing in to OpenStreetMap, with the flow documented for apps that cannot keep a secret (authorisation code with PKCE):
// the app opens the website in the browser, you sign in and authorise there, and the site reopens the app with a code that
// works only once. The app exchanges it for a token that never expires, kept in the app's private storage, which allows
// writing notes, editing the map and knowing the user's name. OpenStreetMap has no narrower permission for fountains only:
// it is the app that cannot do anything else. The password never passes through here.
// Guide: https://wiki.openstreetmap.org/wiki/OAuth
package it.marcopreti.fontivago;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Base64;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Map;
import java.util.Set;

final class OsmAuth {

    // The permissions, under the names the site uses when it says what is allowed.
    static final String WRITE_NOTES = "allow_write_notes";
    static final String WRITE_MAP = "allow_write_api";

    // Identifies the app as registered on OpenStreetMap by its author, not who uses it: notes always belong to whoever signed
    // in. Not a secret: it appears in the address opened in the browser. Anyone publishing their own build should register
    // their own app on openstreetmap.org (redirect URI fontivago://osm) and put its client ID here.
    private static final String CLIENT_ID = "A-OAZMLohpF4Jj6RJTIRsVQyLxXigrqrYjnGPCPwioY";
    private static final String REDIRECT_URI = "fontivago://osm";   // must match the manifest and the registration
    private static final String SCOPES = "write_notes write_api openid";   // notes, map, who signed in

    // Preference file and keys, stored on the phone: do not change.
    private static final String PREFS = "accesso-osm";
    private static final String KEY_TOKEN = "chiave";
    private static final String KEY_USER = "utente";
    private static final String KEY_PERMISSIONS = "permessi";
    private static final String KEY_VERIFIER = "verifica";
    private static final String KEY_STATE = "stato";

    private final SharedPreferences prefs;

    OsmAuth(Context c) {
        prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    boolean isSignedIn() {
        return token() != null;
    }

    String token() {
        return prefs.getString(KEY_TOKEN, null);
    }

    // False also for anyone who signed in before the app could add fountains: they must sign in again.
    boolean canAddFountains() {
        return isSignedIn() && prefs.getStringSet(KEY_PERMISSIONS, Set.of()).contains(WRITE_MAP);
    }

    // The name used to sign in; null if not signed in, or if the sign-in predates the app asking for it.
    String userName() {
        return prefs.getString(KEY_USER, null);
    }

    void forget() {
        prefs.edit().clear().apply();
    }

    // Asks OpenStreetMap whether the token still allows that action. Uses the network.
    boolean stillAllows(String permission) throws IOException, JSONException {
        String token = token();
        return token != null && Osm.permissions(token).contains(permission);
    }

    // The address to open in the browser. The verifier stays secret on the phone and proves, on return, that the code was
    // requested by this app; the state proves that the return answers this very request. Both are saved because Android may
    // close the app while you are in the browser.
    Uri beginSignIn() {
        String verifier = randomString();
        String state = randomString();
        prefs.edit().putString(KEY_VERIFIER, verifier).putString(KEY_STATE, state).commit();
        return Uri.parse(Osm.SITE + "oauth2/authorize").buildUpon()
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("client_id", CLIENT_ID)
                .appendQueryParameter("redirect_uri", REDIRECT_URI)
                .appendQueryParameter("scope", SCOPES)
                .appendQueryParameter("state", state)
                .appendQueryParameter("code_challenge", challenge(verifier))
                .appendQueryParameter("code_challenge_method", "S256")
                .build();
    }

    // Completes the sign-in with the address the site reopened the app with. Uses the network. False if authorisation was
    // refused or if the return does not match the request in progress.
    boolean completeSignIn(Uri callback) throws IOException, JSONException {
        String state = prefs.getString(KEY_STATE, null);
        String verifier = prefs.getString(KEY_VERIFIER, null);
        String code = callback.getQueryParameter("code");
        if (code == null || state == null || verifier == null || !state.equals(callback.getQueryParameter("state"))) {
            return false;
        }
        prefs.edit().remove(KEY_STATE).remove(KEY_VERIFIER).commit();
        JSONObject response = Osm.callJson(Osm.SITE + "oauth2/token", Map.of(
                "grant_type", "authorization_code",
                "code", code,
                "redirect_uri", REDIRECT_URI,
                "client_id", CLIENT_ID,
                "code_verifier", verifier), null);
        String token = response.getString("access_token");
        Set<String> permissions = Osm.permissions(token);
        if (!permissions.contains(WRITE_NOTES)) {
            return false;
        }
        prefs.edit().putString(KEY_TOKEN, token).putString(KEY_USER, Osm.userName(token))
                .putStringSet(KEY_PERMISSIONS, permissions).commit();
        return true;
    }

    private static String randomString() {
        byte[] b = new byte[32];
        new SecureRandom().nextBytes(b);
        return base64(b);
    }

    private static String challenge(String verifier) {
        try {
            return base64(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);   // every Android device has SHA-256
        }
    }

    private static String base64(byte[] b) {
        return Base64.encodeToString(b, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
    }
}
