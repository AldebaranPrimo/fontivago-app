// The widget: the three nearest fountains found by the last search, each with distance and direction; a tap on one starts
// Google Maps towards it. After 5 minutes the list is stale and gives way to the "Take me to the nearest" button, with "Show
// me the three nearest" underneath. The widget never reads the location by itself: WidgetSearchActivity does, after a tap.
// The class name is referenced by the home-screen widgets already placed: do not rename it.
package it.marcopreti.fontivago;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.format.DateFormat;
import android.util.Log;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONException;

import java.util.Date;

public class Widget extends AppWidgetProvider {

    // Preference file and key, stored on the phone: do not change.
    private static final String PREFS = "widget";
    private static final String KEY_SEARCH = "ricerca";
    // Alarms already scheduled carry this action: do not change.
    private static final String ACTION_EXPIRY = "it.marcopreti.fontivago.SCADENZA";
    private static final int FLAGS = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;

    private static final int[] TILES = {R.id.tile_1, R.id.tile_2, R.id.tile_3};
    private static final int[] DISTANCES = {R.id.distance_1, R.id.distance_2, R.id.distance_3};
    private static final int[] DIRECTIONS = {R.id.direction_1, R.id.direction_2, R.id.direction_3};

    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] widgetIds) {
        draw(c);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        super.onReceive(c, intent);
        if (ACTION_EXPIRY.equals(intent.getAction())) {
            draw(c);
        }
    }

    // Keeps the search just made and puts it on the screen.
    static void save(Context c, SearchResult r) {
        try {
            prefs(c).edit().putString(KEY_SEARCH, r.toJson()).apply();
        } catch (JSONException e) {
            Log.e("Fontivago", "saving the widget search", e);
        }
        draw(c);
    }

    // null if no search has ever been made, or if what is saved can no longer be read.
    private static SearchResult last(Context c) {
        String saved = prefs(c).getString(KEY_SEARCH, null);
        try {
            return saved == null ? null : SearchResult.fromJson(saved);
        } catch (JSONException e) {
            Log.w("Fontivago", "reading the widget search", e);
            return null;
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // Redraws all of Fontivago's widgets: the list if the search is less than 5 minutes old, otherwise the button.
    static void draw(Context c) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        int[] widgetIds = manager.getAppWidgetIds(new ComponentName(c, Widget.class));
        if (widgetIds.length == 0) {
            return;
        }
        SearchResult r = last(c);
        boolean showList = r != null && !r.isStale(System.currentTimeMillis());
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setOnClickPendingIntent(R.id.take_me, searchIntent(c, true));
        v.setOnClickPendingIntent(R.id.show_me, searchIntent(c, false));
        v.setOnClickPendingIntent(R.id.search_again, searchIntent(c, false));
        v.setViewVisibility(R.id.buttons, showList ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.search_again, showList ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.tiles, showList && !r.entries().isEmpty() ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.none, showList && r.entries().isEmpty() ? View.VISIBLE : View.GONE);
        if (showList) {
            v.setTextViewText(R.id.title, c.getString(R.string.widget_from_where_you_were,
                    DateFormat.getTimeFormat(c).format(new Date(r.time()))));
            for (int i = 0; i < TILES.length; i++) {
                if (i >= r.entries().size()) {
                    v.setViewVisibility(TILES[i], View.INVISIBLE);
                    continue;
                }
                SearchResult.Entry entry = r.entries().get(i);
                String distance = FountainMap.formatDistance(entry.meters());
                String direction = c.getResources().getStringArray(R.array.directions)[entry.direction()];
                v.setViewVisibility(TILES[i], View.VISIBLE);
                v.setTextViewText(DISTANCES[i], distance);
                v.setTextViewText(DIRECTIONS[i], direction);
                v.setContentDescription(TILES[i], c.getString(R.string.widget_take_me_there, distance, direction));
                v.setOnClickPendingIntent(TILES[i], PendingIntent.getActivity(c, i,
                        FountainActivity.googleNavigation(entry.lat(), entry.lon()), FLAGS));
            }
            scheduleExpiry(c, r.time() + SearchResult.MAX_AGE_MS);
        } else {
            v.setTextViewText(R.id.title, c.getString(R.string.app_name));
        }
        manager.updateAppWidget(widgetIds, v);
    }

    private static PendingIntent searchIntent(Context c, boolean takeMe) {
        return PendingIntent.getActivity(c, takeMe ? 10 : 11, WidgetSearchActivity.intent(c, takeMe), FLAGS);
    }

    // When the 5 minutes are up the widget redraws itself. An inexact alarm that does not wake the phone: no permissions are
    // needed, and with the screen off the widget cannot be seen anyway. It arrives at the given time at the earliest,
    // perhaps a little later.
    private static void scheduleExpiry(Context c, long time) {
        PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(c, Widget.class).setAction(ACTION_EXPIRY), FLAGS);
        c.getSystemService(AlarmManager.class).set(AlarmManager.RTC, time, p);
    }
}
