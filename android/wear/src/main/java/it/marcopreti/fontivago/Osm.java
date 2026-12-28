// On the watch, only how the app introduces itself to the servers it calls, which FountainStore (taken from the phone app)
// reads from here. The phone's Osm also talks to OpenStreetMap, which the watch does not do.
package it.marcopreti.fontivago;

final class Osm {

    static final String USER_AGENT = "Fontivago/" + BuildConfig.VERSION_NAME + " (Wear OS)";

    private Osm() {
    }
}
