// What you see on the map: the topographic background, the fountains and the dot showing where you are. The nearest ones
// are large drops with the distance written underneath, the first one orange; the others are small drops, grey if reported
// as unusable. Drops that overlap fan out when tapped: they move just enough for one to be picked, and a short line ties
// each one to its real position.
// The background is OpenTopoMap: based on OpenStreetMap, free and with no key. Areas already seen
// stay cached (50 MB, MapLibre's default).
package it.marcopreti.fontivago;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.RectF;
import android.graphics.Typeface;

import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.expressions.Expression;
import org.maplibre.android.style.layers.CircleLayer;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.LineString;
import org.maplibre.geojson.Point;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

final class FountainMap {

    // Pre-rendered images up to level 17: closer in, those are enlarged. The "paper" tint shows where an image is missing,
    // for example with no network in a new area.
    private static final String BASE_STYLE = """
            {"version": 8,
             "sources": {"topographic": {"type": "raster", "tileSize": 256, "maxzoom": 17,
               "tiles": ["https://a.tile.opentopomap.org/{z}/{x}/{y}.png",
                         "https://b.tile.opentopomap.org/{z}/{x}/{y}.png",
                         "https://c.tile.opentopomap.org/{z}/{x}/{y}.png"],
               "attribution": "<a href='https://www.openstreetmap.org/copyright'>© OpenStreetMap</a>, SRTM | \
            <a href='https://opentopomap.org'>© OpenTopoMap</a> (CC-BY-SA)"}},
             "layers": [{"id": "paper", "type": "background", "paint": {"background-color": "#f2f1ec"}},
                        {"id": "topographic", "type": "raster", "source": "topographic"}]}""";

    private static final String NEAREST = "nearest";
    private static final String OTHERS = "others";
    private static final String LINKS = "links";
    private static final String FAN = "fan";
    private static final String HERE = "here";
    private static final String IMAGE = "image";
    private static final String ORDER = "order";
    private static final String EXCLUDED = "excluded";
    private static final String INDEX = "index";   // position in the list, to find the fountain that was tapped
    private static final String OSM_ID = "osm_id";
    private static final String DROP = "drop";   // followed by the position among the nearest ones
    private static final String SMALL = "small";
    private static final String SMALL_EXCLUDED = "small-excluded";
    private static final String SINGLE = "single";
    private static final int LOCATION_BLUE = 0xFF1A73E8;

    // The fan, in dp. Below OVERLAP two centres are so close that a finger cannot pick one.
    private static final float OVERLAP = 24;
    private static final float STEP = 72;
    private static final float RADIUS = 64;   // with less, the distance label would cover the connecting line
    // More would not fit on the screen. The ones nearest to the tap are kept; for the others, just zoom in.
    private static final int MAX_FANNED = 8;
    private static final double ZOOM_CHANGE = 0.5;   // beyond this, the overlapping drops are no longer the same

    private final Context context;
    private final MapLibreMap map;
    private final Style style;
    private final GeoJsonSource nearestSource = new GeoJsonSource(NEAREST);
    private final GeoJsonSource othersSource = new GeoJsonSource(OTHERS);
    private final GeoJsonSource hereSource = new GeoJsonSource(HERE);
    private final GeoJsonSource linksSource = new GeoJsonSource(LINKS);
    private final GeoJsonSource fanSource = new GeoJsonSource(FAN);
    private List<Fountain.Nearby> large = List.of();
    private List<Fountain> small = List.of();
    private Set<String> greyed = Set.of();

    private List<Fountain> fanned = List.of();   // the ones in the fan; empty when it is closed
    private double[][] offsets;                  // where each one sits, in pixels from the centre of the fan
    private LatLng fanCenter;
    private double fanZoom;

    // Sets up the background and hands over the map once ready. The style is written here: it works with no network too.
    static void prepare(Context c, MapLibreMap map, Consumer<FountainMap> ready) {
        map.setStyle(new Style.Builder().fromJson(BASE_STYLE), s -> ready.accept(new FountainMap(c, map, s)));
    }

    private FountainMap(Context c, MapLibreMap map, Style style) {
        this.context = c;
        this.map = map;
        this.style = style;
        style.addSource(othersSource);
        style.addSource(hereSource);
        style.addSource(nearestSource);
        style.addSource(linksSource);
        style.addSource(fanSource);
        style.addImage(SMALL, smallDrop(R.color.drop));
        style.addImage(SMALL_EXCLUDED, smallDrop(R.color.drop_excluded));
        // They shrink as you zoom out: in a city there are dozens, and at full size they would cover everything.
        style.addLayer(new SymbolLayer(OTHERS, OTHERS).withProperties(
                PropertyFactory.iconImage(Expression.switchCase(Expression.get(EXCLUDED),
                        Expression.literal(SMALL_EXCLUDED), Expression.literal(SMALL))),
                PropertyFactory.iconSize(Expression.interpolate(Expression.linear(), Expression.zoom(),
                        Expression.stop(12, 0.6f), Expression.stop(15, 1f))),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER)));
        style.addLayer(new SymbolLayer(NEAREST, NEAREST).withProperties(
                PropertyFactory.iconImage(Expression.get(IMAGE)),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                PropertyFactory.symbolSortKey(Expression.get(ORDER))));
        // Above the drops: a nearby one must not hide where you are.
        style.addLayer(new CircleLayer(HERE, HERE).withProperties(
                PropertyFactory.circleColor(LOCATION_BLUE),
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(4f)));
        // The fan sits above everything, because it is what has to be tapped. The lines have a white outline to stand out
        // from the background.
        int dark = c.getColor(R.color.icon_ink);
        style.addLayer(new LineLayer("links-outline", LINKS).withProperties(
                PropertyFactory.lineColor(Color.WHITE),
                PropertyFactory.lineWidth(5f))
                .withFilter(Expression.eq(Expression.geometryType(), "LineString")));
        style.addLayer(new LineLayer(LINKS, LINKS).withProperties(
                PropertyFactory.lineColor(dark),
                PropertyFactory.lineWidth(2f))
                .withFilter(Expression.eq(Expression.geometryType(), "LineString")));
        style.addLayer(new CircleLayer("real-positions", LINKS).withProperties(
                PropertyFactory.circleColor(dark),
                PropertyFactory.circleRadius(4f),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(2f))
                .withFilter(Expression.eq(Expression.geometryType(), "Point")));
        style.addLayer(new SymbolLayer(FAN, FAN).withProperties(
                PropertyFactory.iconImage(Expression.get(IMAGE)),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER)));
        map.addOnCameraMoveListener(this::onCameraMove);
    }

    void markLocation(double lat, double lon) {
        hereSource.setGeoJson(Point.fromLngLat(lon, lat));
    }

    // Shows the nearest ones large and all of them small. The small ones are redrawn only when the list changes or the
    // excluded ones change.
    void show(List<Fountain.Nearby> nearest, List<Fountain> all, Set<String> excluded) {
        large = nearest;
        List<Feature> drops = new ArrayList<>();
        for (int i = 0; i < nearest.size(); i++) {
            Fountain.Nearby n = nearest.get(i);
            String name = DROP + i;
            style.addImage(name, largeDrop(n.meters(), i == 0 ? R.color.drop_nearest : R.color.drop));
            Feature f = feature(n.fountain(), i);
            f.addStringProperty(IMAGE, name);
            f.addNumberProperty(ORDER, -i);   // the nearest one sits above the others
            drops.add(f);
        }
        nearestSource.setGeoJson(FeatureCollection.fromFeatures(drops));
        if (all != small || !excluded.equals(greyed)) {
            if (all != small) {
                closeFan();   // some of the fanned ones might no longer be there
            }
            small = all;
            greyed = excluded;
            List<Feature> smallDrops = new ArrayList<>(all.size());
            for (int i = 0; i < all.size(); i++) {
                Feature f = feature(all.get(i), i);
                f.addBooleanProperty(EXCLUDED, excluded.contains(all.get(i).osmId()));
                smallDrops.add(f);
            }
            othersSource.setGeoJson(FeatureCollection.fromFeatures(smallDrops));
        }
        drawFan();   // as you move, the nearest ones and their distances change, fanned ones included
    }

    // A single drop, for a fountain's page, in the colour it has on the map.
    void showSingle(Fountain.Nearby n, int color) {
        style.addImage(SINGLE, largeDrop(n.meters(), color));
        Feature f = feature(n.fountain(), 0);
        f.addStringProperty(IMAGE, SINGLE);
        f.addNumberProperty(ORDER, 0);
        nearestSource.setGeoJson(f);
    }

    // The fountain picked with a tap; null if there is none, or if there is more than one under the finger: in that case
    // they fan out, and the next tap picks. A tap outside the fan closes it.
    Fountain tapped(PointF p) {
        Fountain picked = fannedAt(p);
        if (picked != null) {
            return picked;
        }
        closeFan();
        picked = underFinger(p);
        if (picked == null) {
            return null;
        }
        List<Fountain> group = overlapping(picked);
        if (group.size() < 2) {
            return picked;
        }
        openFan(group);
        return null;
    }

    // With some slack for someone tapping on the move. Among several, the one whose centre is closest to the tap wins: the
    // image of a large drop is wide and would cover the small ones around it.
    private Fountain underFinger(PointF p) {
        Fountain best = null;
        double minimum = Double.MAX_VALUE;
        for (String layer : List.of(NEAREST, OTHERS)) {
            for (Feature found : map.queryRenderedFeatures(around(p, dp(14)), layer)) {
                int index = found.getNumberProperty(INDEX).intValue();
                Fountain f = layer.equals(NEAREST) ? large.get(index).fountain() : small.get(index);
                double distance = distance(onScreen(f), p);
                if (distance < minimum) {
                    minimum = distance;
                    best = f;
                }
            }
        }
        return best;
    }

    // The given one and those too close to it to be tapped one by one. Searching the small ones is enough: they are all
    // there, even those with a large drop on top.
    private List<Fountain> overlapping(Fountain picked) {
        PointF p = onScreen(picked);
        return map.queryRenderedFeatures(around(p, dp(OVERLAP)), OTHERS).stream()
                .map(found -> small.get(found.getNumberProperty(INDEX).intValue()))
                .distinct()   // straddling two map tiles, the same one can come back twice
                .filter(f -> distance(onScreen(f), p) < dp(OVERLAP))
                .sorted(Comparator.comparingDouble(f -> distance(onScreen(f), p)))
                .limit(MAX_FANNED)
                .collect(Collectors.toList());
    }

    private void openFan(List<Fountain> group) {
        double[][] points = new double[group.size()][];
        for (int i = 0; i < points.length; i++) {
            PointF p = onScreen(group.get(i));
            points[i] = new double[] {p.x, p.y};
        }
        double[] c = FanOut.center(points);
        offsets = FanOut.positions(points, dp(STEP), dp(RADIUS));
        // Near an edge the fan moves inwards, just enough to see every drop with its label.
        double margin = Math.hypot(offsets[0][0], offsets[0][1]) + dp(44);
        fanCenter = map.getProjection().fromScreenLocation(
                new PointF(clamp(c[0], margin, map.getWidth()), clamp(c[1], margin, map.getHeight())));
        fanZoom = map.getCameraPosition().zoom;
        fanned = group;
        hideFanned();
        drawFan();
    }

    private void closeFan() {
        if (fanned.isEmpty()) {
            return;
        }
        fanned = List.of();
        hideFanned();
        linksSource.setGeoJson(FeatureCollection.fromFeatures(List.of()));
        fanSource.setGeoJson(FeatureCollection.fromFeatures(List.of()));
    }

    // Removes from their real position the drops now in the fan; with the fan closed it puts them back.
    private void hideFanned() {
        Object[] ids = fanned.stream().map(Fountain::osmId).toArray();
        Expression notFanned = Expression.not(
                Expression.in(Expression.get(OSM_ID), Expression.literal(ids)));
        for (String layer : List.of(NEAREST, OTHERS)) {
            ((SymbolLayer) style.getLayer(layer)).setFilter(notFanned);
        }
    }

    // The fan has a fixed size on screen: when the map moves, its points must be recalculated.
    private void onCameraMove() {
        if (Math.abs(map.getCameraPosition().zoom - fanZoom) > ZOOM_CHANGE) {
            closeFan();
        }
        drawFan();
    }

    private void drawFan() {
        if (fanned.isEmpty()) {
            return;
        }
        List<Feature> links = new ArrayList<>();
        List<Feature> drops = new ArrayList<>();
        for (int i = 0; i < fanned.size(); i++) {
            Fountain f = fanned.get(i);
            Point real = Point.fromLngLat(f.lon(), f.lat());
            LatLng l = map.getProjection().fromScreenLocation(fanPosition(i));
            Point moved = Point.fromLngLat(l.getLongitude(), l.getLatitude());
            links.add(Feature.fromGeometry(LineString.fromLngLats(List.of(real, moved))));
            links.add(Feature.fromGeometry(real));
            Feature drop = Feature.fromGeometry(moved);
            drop.addStringProperty(IMAGE, imageFor(f));
            drops.add(drop);
        }
        linksSource.setGeoJson(FeatureCollection.fromFeatures(links));
        fanSource.setGeoJson(FeatureCollection.fromFeatures(drops));
    }

    // In the fan every drop stays as it was: large with the distance, small, or grey.
    private String imageFor(Fountain f) {
        for (int i = 0; i < large.size(); i++) {
            if (large.get(i).fountain() == f) {
                return DROP + i;
            }
        }
        return greyed.contains(f.osmId()) ? SMALL_EXCLUDED : SMALL;
    }

    // The fan drop under the finger; null if there is none. The margin is wide because it includes the distance label.
    private Fountain fannedAt(PointF p) {
        Fountain best = null;
        double minimum = dp(40);
        for (int i = 0; i < fanned.size(); i++) {
            double distance = distance(fanPosition(i), p);
            if (distance < minimum) {
                minimum = distance;
                best = fanned.get(i);
            }
        }
        return best;
    }

    // Where fan drop i is on the screen right now.
    private PointF fanPosition(int i) {
        PointF c = map.getProjection().toScreenLocation(fanCenter);
        return new PointF((float) (c.x + offsets[i][0]), (float) (c.y + offsets[i][1]));
    }

    private PointF onScreen(Fountain f) {
        return map.getProjection().toScreenLocation(new LatLng(f.lat(), f.lon()));
    }

    private static float clamp(double value, double margin, float size) {
        return (float) Math.max(margin, Math.min(value, size - margin));
    }

    private static RectF around(PointF p, float margin) {
        return new RectF(p.x - margin, p.y - margin, p.x + margin, p.y + margin);
    }

    private static double distance(PointF a, PointF b) {
        return Math.hypot(a.x - b.x, a.y - b.y);
    }

    // A distance as shown in the app, for example "320 m", or "1.5 km" with the decimal separator of the phone's language.
    static String formatDistance(double meters) {
        return meters < 1000 ? Math.round(meters / 10) * 10 + " m" : String.format(Locale.getDefault(), "%.1f km", meters / 1000);
    }

    private static Feature feature(Fountain f, int index) {
        Feature p = Feature.fromGeometry(Point.fromLngLat(f.lon(), f.lat()));
        p.addNumberProperty(INDEX, index);
        p.addStringProperty(OSM_ID, f.osmId());
        return p;
    }

    // A drop with the distance underneath, drawn here: MapLibre's text would require downloading fonts from the network.
    // The drop sits at the centre of the image, so the fountain is exactly at that point of the map.
    private Bitmap largeDrop(double meters, int color) {
        float w = dp(84);
        float h = dp(100);
        float x = w / 2;
        float y = h / 2;
        float r = dp(color == R.color.drop_nearest ? 17 : 14);
        Bitmap b = Bitmap.createBitmap(Math.round(w), Math.round(h), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        drawDrop(c, x, y, r, dp(6), color);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        String text = formatDistance(meters);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(dp(15));
        p.setTextAlign(Paint.Align.CENTER);
        float half = p.measureText(text) / 2 + dp(6);
        float top = y + r * 1.1f + dp(5);
        p.setColor(Color.WHITE);
        c.drawRoundRect(x - half, top, x + half, top + dp(21), dp(7), dp(7), p);
        p.setColor(context.getColor(R.color.icon_ink));
        c.drawText(text, x, top + dp(16), p);
        return b;
    }

    // A drop without a distance, for the fountains further away. Here too the round part sits at the centre of the image.
    private Bitmap smallDrop(int color) {
        float w = dp(26);
        float h = dp(42);
        Bitmap b = Bitmap.createBitmap(Math.round(w), Math.round(h), Bitmap.Config.ARGB_8888);
        drawDrop(new Canvas(b), w / 2, h / 2, dp(10), dp(5), color);
        return b;
    }

    // The shape shared by all drops: x, y and r are the centre and radius of the round part. Half the white outline stays
    // under the colour.
    private void drawDrop(Canvas c, float x, float y, float r, float outline, int color) {
        Path shape = new Path();
        shape.moveTo(x, y - r * 1.75f);
        shape.cubicTo(x + r * 0.45f, y - r * 0.95f, x + r, y - r * 0.55f, x + r, y + r * 0.1f);
        shape.arcTo(new RectF(x - r, y - r * 0.9f, x + r, y + r * 1.1f), 0, 180, false);
        shape.cubicTo(x - r, y - r * 0.55f, x - r * 0.45f, y - r * 0.95f, x, y - r * 1.75f);
        shape.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(outline);
        p.setColor(Color.WHITE);
        c.drawPath(shape, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(context.getColor(color));
        c.drawPath(shape, p);
    }

    private float dp(float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }
}
