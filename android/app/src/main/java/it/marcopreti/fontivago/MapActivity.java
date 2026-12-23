// Base of the screens with a map (the main one, a fountain's page, adding a fountain): it creates the map, sets it up with
// north always at the top and passes on the screen's lifecycle events, all of which MapLibre asks to receive. Subclasses
// call createMap() inside onCreate and receive the fountain map in onMapReady().
package it.marcopreti.fontivago;

import android.app.Activity;
import android.os.Bundle;

import org.maplibre.android.MapLibre;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;

abstract class MapActivity extends Activity {

    protected MapView mapView;
    protected MapLibreMap map;
    protected FountainMap fountainMap;   // null until the map is ready

    // Map and background are ready: from here on "map" and "fountainMap" exist.
    protected abstract void onMapReady();

    protected MapView createMap(Bundle savedState) {
        MapLibre.getInstance(this);   // must be called before creating the MapView
        mapView = new MapView(this);
        mapView.onCreate(savedState);
        mapView.getMapAsync(m -> {
            map = m;
            map.getUiSettings().setRotateGesturesEnabled(false);
            map.getUiSettings().setTiltGesturesEnabled(false);
            FountainMap.prepare(this, map, f -> {
                fountainMap = f;
                onMapReady();
            });
        });
        return mapView;
    }

    @Override
    protected void onStart() {
        super.onStart();
        mapView.onStart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
    }

    @Override
    protected void onPause() {
        mapView.onPause();
        super.onPause();
    }

    @Override
    protected void onStop() {
        mapView.onStop();
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        mapView.onSaveInstanceState(outState);
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        mapView.onLowMemory();
    }

    @Override
    protected void onDestroy() {
        mapView.onDestroy();
        super.onDestroy();
    }
}
