// The world divided into a grid of half-degree cells (about 55 km by 40 at mid latitudes). The phone keeps the fountains of
// the cell you are in and of the eight around it, downloaded one at a time: a larger area requested in one go makes the
// public servers time out. Calculations only: it has its own tests.
package it.marcopreti.fontivago;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

record GridCell(int row, int column) {

    private static final double SIZE = 0.5;   // degrees

    static GridCell of(double lat, double lon) {
        return new GridCell((int) Math.floor(lat / SIZE), (int) Math.floor(lon / SIZE));
    }

    // This cell and the eight around it; this one comes first, because it is the one needed straight away.
    List<GridCell> withNeighbors() {
        List<GridCell> all = new ArrayList<>(9);
        all.add(this);
        for (int r = -1; r <= 1; r++) {
            for (int c = -1; c <= 1; c++) {
                if (r != 0 || c != 0) {
                    all.add(new GridCell(row + r, column + c));
                }
            }
        }
        return all;
    }

    // The query for Overpass, the service that searches OpenStreetMap: drinking fountains, plus fountains, springs, taps and
    // wells only if marked as drinkable. One line per case, with no expressions: that way the server uses its indexes.
    // "out center" also gives a point to anything drawn as an area.
    String query() {
        return String.format(Locale.ROOT, "[out:json][timeout:60][bbox:%.1f,%.1f,%.1f,%.1f];(",
                row * SIZE, column * SIZE, (row + 1) * SIZE, (column + 1) * SIZE)
                + "nwr[amenity=drinking_water];"
                + "nwr[amenity=fountain][drinking_water=yes];"
                + "nwr[amenity=water_point][drinking_water=yes];"
                + "nwr[natural=spring][drinking_water=yes];"
                + "nwr[man_made=water_tap][drinking_water=yes];"
                + "nwr[man_made=water_well][drinking_water=yes];"
                + ");out center qt;";
    }

    // The name of the cell's file in the app's storage.
    String fileName() {
        return "cella_" + row + "_" + column + ".json";   // stored on the phone: do not change
    }
}
