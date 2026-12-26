package com.sqube.mocklocation;

import android.Manifest;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.PointF;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.location.LocationCompat;
import androidx.core.location.LocationListenerCompat;
import androidx.core.location.LocationManagerCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdate;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.layers.BackgroundLayer;
import org.maplibre.android.style.layers.CircleLayer;
import org.maplibre.android.style.layers.FillLayer;
import org.maplibre.android.style.layers.Layer;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.LineString;
import org.maplibre.geojson.Point;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Full-screen map: move the map under the pin, tap one button. */
public class MapActivity extends AppCompatActivity {
    private static final String STYLE_LIGHT = "https://tiles.openfreemap.org/styles/liberty";
    private static final String STYLE_DARK = "https://tiles.openfreemap.org/styles/dark";
    private static final String ESRI = "https://server.arcgisonline.com/ArcGIS/rest/services/";
    private static final String STYLE_SATELLITE = "{\"version\":8,\"sources\":{"
            + raster("sat", "World_Imagery", "Imagery © Esri, Maxar, Earthstar Geographics") + ","
            + raster("roads", "Reference/World_Transportation", "© Esri") + ","
            + raster("names", "Reference/World_Boundaries_and_Places", "© Esri")
            + "},\"layers\":[{\"id\":\"sat\",\"type\":\"raster\",\"source\":\"sat\"},"
            + "{\"id\":\"roads\",\"type\":\"raster\",\"source\":\"roads\",\"minzoom\":12,\"paint\":{\"raster-opacity\":0.75}},"
            + "{\"id\":\"names\",\"type\":\"raster\",\"source\":\"names\"}]}";
    private static final int[][] SPEEDS = {{R.string.walk, 5}, {R.string.run, 10}, {R.string.cycle, 20},
            {R.string.drive, 40}, {R.string.highway, 80}};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService geo = Executors.newFixedThreadPool(2);
    private Geocoder geocoder;
    private Support earlier;

    private MapView mapView;
    private MapLibreMap map;
    private GeoJsonSource activeSource, routeSource, stopSource, meSource;
    private View pin, pinShadow, bottom, searchCard, setup, activeRow, speedBox, tripBox;
    private JoystickView joystick;
    private Slider speed;
    private TextView title, address, coords, activeText, tripInfo, speedText;
    private MaterialButton undo, addStop;
    private ImageButton star, clear;
    private MaterialButton start, stop;
    private EditText search;
    private LinearLayout results;
    private ChipGroup savedGroup;

    private List<Place> saved;
    private double lat = 12.9716, lng = 77.5946; // Bengaluru until something better is known
    private double zoom = 11;
    private String name;
    /** Point whose name we already know (search result or saved place): skip reverse geocoding. */
    private Place known;
    private Place typedPoint;
    private String addressLine = "";
    private Place me;
    private BottomSheetDialog savedSheet;
    private float meAccuracy;
    private long meTime;

    /** Trip being planned: chosen stops and the path through them. */
    private final List<Stop> stops = new ArrayList<>();

    /** One stop, with how it is reached from the previous one. */
    private static final class Stop {
        final double lat, lng;
        String name;
        int minutes;
        /** Leave at this minute of the day instead; -1 if unused. */
        int leaveAt = -1;
        /** Hand-drawn way here; null to follow roads or go straight. */
        List<double[]> drawn;
        Trip road; // fetched way here, kept so that other changes don't fetch it again
        int roadKind;

        Stop(double lat, double lng, String name) {
            this.lat = lat;
            this.lng = lng;
            this.name = name;
        }

        double[] point() { return new double[]{lat, lng}; }

        String label() { return name == null ? Place.format(lat, lng) : name; }
    }
    private Trip planned;
    private DrawView draw;
    private boolean adding;
    /** Waiting for a place to be chosen on the map for the schedule form; gets null if cancelled. */
    private java.util.function.Consumer<Place> picking;
    private AlertDialog stopsDialog;
    private boolean routing;
    private int routeRequest;
    private boolean travelMode, hadTrip, joystickWanted;
    /** Camera stays on the moving position until the user drags the map. */
    private boolean follow;
    /** Whole route is on screen, so the centre pin means nothing. */
    private boolean overview;
    private double shownLat, shownLng;
    private ValueAnimator glide;
    private Runnable stopLocating;
    private boolean askedExact, located;
    private int padTop, padBottom;
    private long cameraFreeAt;
    private int addressRequest, searchRequest;
    private boolean pinLifted;
    private boolean held; // only the panel moved the map, so the chosen point must not change
    private Runnable afterPermission;
    private ActivityResultLauncher<String[]> permission;

    private final Runnable lookup = this::lookupAddress;
    private final Runnable doSearch = this::runSearch;

    @Override protected void onCreate(Bundle state) {
        EdgeToEdge.enable(this);
        super.onCreate(state);
        MapLibre.getInstance(this);
        setContentView(R.layout.activity_map);
        geocoder = new Geocoder(this, Locale.getDefault());
        permission = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), r -> {
            Runnable next = afterPermission;
            afterPermission = null;
            if (!hasLocation()) message(R.string.need_location);
            else if (next != null) next.run();
        });

        bindViews();
        SharedPreferences prefs = Place.prefs(this);
        boolean firstRun = !prefs.contains("v_lat");
        if (!firstRun) {
            lat = Double.parseDouble(prefs.getString("v_lat", "0"));
            lng = Double.parseDouble(prefs.getString("v_lng", "0"));
            zoom = prefs.getFloat("v_zoom", 15);
        }
        saved = Place.load(this, "saved");
        if (MockService.active == null) MockService.speedKmh = prefs.getInt("speed", 5);
        renderSpeed();
        renderSaved();
        renderPoint();
        renderState();

        mapView.onCreate(state);
        mapView.getMapAsync(m -> onMapReady(m, firstRun));
        if (state == null) handleShare(getIntent());
        finishPayment();
    }

    private void bindViews() {
        mapView = findViewById(R.id.map);
        pin = findViewById(R.id.pin);
        pinShadow = findViewById(R.id.pin_shadow);
        bottom = findViewById(R.id.bottom);
        searchCard = findViewById(R.id.search_card);
        setup = findViewById(R.id.setup);
        activeRow = findViewById(R.id.active);
        activeText = findViewById(R.id.active_text);
        title = findViewById(R.id.title);
        coords = findViewById(R.id.coords);
        star = findViewById(R.id.star);
        clear = findViewById(R.id.clear);
        start = findViewById(R.id.start);
        stop = findViewById(R.id.stop);
        search = findViewById(R.id.search);
        results = findViewById(R.id.results);
        savedGroup = findViewById(R.id.saved);
        address = findViewById(R.id.address);
        speedBox = findViewById(R.id.speed_box);
        tripBox = findViewById(R.id.trip_box);
        tripInfo = findViewById(R.id.trip_info);
        speedText = findViewById(R.id.speed_text);
        speed = findViewById(R.id.speed);
        joystick = findViewById(R.id.joystick);
        undo = findViewById(R.id.trip_undo);
        addStop = findViewById(R.id.trip_add);
        bindTravel();

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root), (v, insets) -> {
            Insets b = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) searchCard.getLayoutParams();
            lp.topMargin = b.top + dp(8);
            lp.leftMargin = b.left + dp(12);
            lp.rightMargin = b.right + dp(12);
            searchCard.setLayoutParams(lp);
            bottom.setPadding(b.left + dp(12), 0, b.right + dp(12), b.bottom + dp(12));
            return insets;
        });
        View.OnLayoutChangeListener relayout = (v, l, t, r, b, ol, ot, or, ob) -> {
            if (b - t != ob - ot || t != ot) v.post(this::placePin);
        };
        bottom.addOnLayoutChangeListener(relayout);
        findViewById(R.id.root).addOnLayoutChangeListener(relayout);

        findViewById(R.id.setup_open).setOnClickListener(v -> onSetupAction());
        findViewById(R.id.locate).setOnClickListener(v -> locate(true));
        start.setOnClickListener(v -> onPrimary());
        findViewById(R.id.layers).setOnClickListener(this::showLayers);
        findViewById(R.id.schedule).setOnClickListener(v -> {
            if (picking == null) showSchedules();
        });
        stop.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if (picking != null) finishPicking(null);
            else MockService.stop(this);
        });
        star.setOnClickListener(v -> toggleSaved());
        coords.setOnClickListener(v -> {
            getSystemService(ClipboardManager.class)
                    .setPrimaryClip(ClipData.newPlainText("coordinates", Place.format(lat, lng)));
            if (Build.VERSION.SDK_INT < 33) message(R.string.copied); // Android 13+ shows its own
        });

        clear.setOnClickListener(v -> search.setText(""));
        findViewById(R.id.places).setOnClickListener(v -> showSaved());
        findViewById(R.id.about).setOnClickListener(v -> About.show(this));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                clear.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                findViewById(R.id.places).setVisibility(s.length() > 0 ? View.GONE : View.VISIBLE);
                findViewById(R.id.about).setVisibility(s.length() > 0 ? View.GONE : View.VISIBLE);
                searchRequest++;
                handler.removeCallbacks(doSearch);
                if (s.toString().trim().length() < 2) showRecent();
                else handler.postDelayed(doSearch, 300);
            }
        });
        search.setOnFocusChangeListener((v, focused) -> {
            if (focused && search.length() == 0) showRecent();
        });
        search.setOnEditorActionListener((v, action, e) -> {
            handler.removeCallbacks(doSearch);
            if (search.getText().toString().trim().length() >= 2) runSearch();
            return true;
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (search.hasFocus() || search.length() > 0) closeSearch();
                else if (picking != null) finishPicking(null);
                else moveTaskToBack(true); // keeps the map warm for an instant return
            }
        });
    }

    // ---- Map -------------------------------------------------------------------------------

    private void onMapReady(MapLibreMap m, boolean firstRun) {
        map = m;
        m.getUiSettings().setCompassFadeFacingNorth(true);
        m.setMaxZoomPreference(20);
        m.getUiSettings().setLogoEnabled(false);
        placePin();
        m.moveCamera(under(lat, lng, zoom));

        applyStyle();
        m.addOnCameraMoveStartedListener(reason -> {
            handler.removeCallbacks(lookup);
            if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                held = false;
                if (search.hasFocus()) closeSearch();
                known = null;
                follow = false;
                overview = false;
                if (stopLocating != null && located) stopLocating.run(); // still waiting: keep looking
                renderPin();
                liftPin(true);
            }
            if (gliding()) return;
            if (known == null) title.setText(R.string.finding);
            else if (known.name != null) title.setText(known.name);
        });
        m.addOnCameraMoveListener(this::readCamera);
        m.addOnCameraIdleListener(() -> {
            liftPin(false);
            readCamera();
            if (gliding()) return;
            if (known != null && known.isAt(lat, lng)) {
                name = known.name;
                addressLine = known.detail;
                renderPoint();
                if (addressLine.isEmpty()) handler.postDelayed(lookup, 250);
            } else {
                name = null;
                addressLine = "";
                renderPoint();
                handler.postDelayed(lookup, 250);
            }
        });
        m.addOnMapClickListener(point -> {
            if (search.hasFocus()) closeSearch();
            else {
                held = false;
                known = null;
                follow = false;
                overview = false;
                renderPin();
                m.animateCamera(under(point.getLatitude(), point.getLongitude(), zoom), 300);
            }
            return true;
        });

        if (MockService.active != null) goTo(MockService.active, false);
        else if (firstRun) locate(false);
    }

    private static String raster(String id, String service, String credit) {
        return "\"" + id + "\":{\"type\":\"raster\",\"tileSize\":256,\"maxzoom\":19,\"attribution\":\"" + credit
                + "\",\"tiles\":[\"" + ESRI + service + "/MapServer/tile/{z}/{y}/{x}\"]}";
    }

    private void applyStyle() {
        String type = Place.prefs(this).getString("map", "standard");
        Style.Builder b = new Style.Builder();
        if (type.equals("satellite")) b.fromJson(STYLE_SATELLITE);
        else b.fromUri(type.equals("dark") ? STYLE_DARK : STYLE_LIGHT);
        activeSource = routeSource = stopSource = meSource = null;
        // Status icons sit on the map, so they follow the map's brightness, not the app theme.
        WindowCompat.getInsetsController(getWindow(), mapView)
                .setAppearanceLightStatusBars(type.equals("standard"));
        map.setStyle(b, style -> {
            if (type.equals("dark")) brighten(style);
            int accent = getColor(R.color.launcher_bg);
            style.addSource(routeSource = new GeoJsonSource("route"));
            style.addSource(stopSource = new GeoJsonSource("stops"));
            style.addSource(meSource = new GeoJsonSource("me"));
            style.addSource(activeSource = new GeoJsonSource("active"));
            style.addLayer(line("route-edge", 9f, 0xFFFFFFFF));
            style.addLayer(line("route-line", 5.5f, 0xFF1A73E8));
            style.addLayer(circle("stops", "stops", 6f, 0xFFFFFFFF, 0xFF1A73E8));
            style.addLayer(circle("me", "me", 7f, 0xFF1A73E8, 0xFFFFFFFF));
            style.addLayer(new CircleLayer("active-halo", "active").withProperties(
                    PropertyFactory.circleRadius(22f), PropertyFactory.circleColor(accent),
                    PropertyFactory.circleOpacity(0.25f)));
            style.addLayer(circle("active-dot", "active", 8f, accent, 0xFFFFFFFF));
            renderActiveDot();
            renderRoute();
            showMe();
        });
    }

    private static LineLayer line(String id, float width, int color) {
        return new LineLayer(id, "route").withProperties(
                PropertyFactory.lineWidth(width), PropertyFactory.lineColor(color),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND));
    }

    private static CircleLayer circle(String id, String source, float radius, int fill, int stroke) {
        return new CircleLayer(id, source).withProperties(
                PropertyFactory.circleRadius(radius), PropertyFactory.circleColor(fill),
                PropertyFactory.circleStrokeWidth(2.5f), PropertyFactory.circleStrokeColor(stroke));
    }

    private void showLayers(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        String[] keys = {"standard", "satellite", "dark"};
        int[] names = {R.string.map_standard, R.string.map_satellite, R.string.map_dark};
        String now = Place.prefs(this).getString("map", "standard");
        for (int i = 0; i < keys.length; i++) {
            menu.getMenu().add(1, i, i, names[i]).setCheckable(true).setChecked(keys[i].equals(now));
        }
        menu.getMenu().setGroupCheckable(1, true, true);
        menu.setOnMenuItemClickListener(item -> {
            Place.prefs(this).edit().putString("map", keys[item.getItemId()]).apply();
            if (map != null) applyStyle();
            return true;
        });
        menu.show();
    }

    /** The stock dark style is close to black on black; lift it to match the app's palette. */
    private static void brighten(Style style) {
        for (Layer l : style.getLayers()) {
            String id = l.getId();
            if (l instanceof BackgroundLayer) {
                l.setProperties(PropertyFactory.backgroundColor("#1B2421"));
            } else if (l instanceof FillLayer) {
                String c = id.equals("water") ? "#17364A"
                        : id.equals("landcover_wood") || id.equals("landuse_park") ? "#1E3A2D"
                        : id.equals("landuse_residential") ? "#1E2825"
                        : id.equals("building") ? "#26312D"
                        : id.startsWith("aeroway") ? "#2A3431" : null;
                if (c != null) l.setProperties(PropertyFactory.fillColor(c));
                if (id.equals("building")) l.setProperties(PropertyFactory.fillOutlineColor("#33413B"));
            } else if (l instanceof LineLayer) {
                String c = id.equals("waterway") ? "#17364A"
                        : id.endsWith("_casing") ? "#1B2421"
                        : id.startsWith("highway_motorway") ? "#7A6A45"
                        : id.startsWith("highway_major") ? "#4A5852"
                        : id.equals("highway_minor") || id.equals("highway_path") ? "#3A4742"
                        : id.startsWith("aeroway-runway") ? "#3A4742" : null;
                if (c != null) l.setProperties(PropertyFactory.lineColor(c));
            } else if (l instanceof SymbolLayer) {
                if (id.startsWith("place_")) l.setProperties(
                        PropertyFactory.textColor("#C3D0CA"), PropertyFactory.textHaloColor("#1B2421"));
                else if (id.startsWith("highway_name")) l.setProperties(
                        PropertyFactory.textColor("#98A8A0"), PropertyFactory.textHaloColor("#1B2421"));
                else if (id.equals("water_name")) l.setProperties(
                        PropertyFactory.textColor("#7FB0CC"), PropertyFactory.textHaloColor("#17364A"));
            }
        }
    }

    /** Reads the point exactly under the pin tip. */
    private void readCamera() {
        zoom = map.getCameraPosition().zoom;
        if (overview) return;
        LatLng t = map.getProjection().fromScreenLocation(
                new PointF(mapView.getWidth() / 2f, (padTop + mapView.getHeight() - padBottom) / 2f));
        if (held && known == null) { // the panel changed height: the chosen point stays, without pixel rounding
            PointF p = map.getProjection().toScreenLocation(new LatLng(lat, lng)), q = map.getProjection().toScreenLocation(t);
            if (Math.hypot(p.x - q.x, p.y - q.y) < 3) return;
        }
        lat = t.getLatitude();
        lng = t.getLongitude();
        if (known != null && known.isAt(lat, lng)) { // no rounding from screen pixels
            lat = known.lat;
            lng = known.lng;
        }
        coords.setText(Place.format(lat, lng));
    }

    /** Camera update that puts the point under the pin, between the search bar and the panel. */
    private CameraUpdate under(double la, double ln, double z) {
        return CameraUpdateFactory.newCameraPosition(new CameraPosition.Builder(map.getCameraPosition())
                .target(new LatLng(la, ln)).zoom(z).padding(0, padTop, 0, padBottom).build());
    }

    /** Centres pin and map target in the area left free by the search bar and bottom panel. */
    private void placePin() {
        int h = findViewById(R.id.root).getHeight();
        if (h == 0) return;
        int top = searchCard.getTop() + dp(52);
        int bot = h - (bottom.getTop() + findViewById(R.id.panel).getTop());
        padTop = top;
        padBottom = bot;
        // Two columns when four buttons in a row would slide under the search bar.
        arrangeTools(h - bot - top < dp(4 * 62 + 20) ? 2 : 1);
        float y = (top - bot) / 2f;
        pinShadow.setTranslationY(y);
        pin.setTag(y - pin.getHeight() / 2f + dp(2));
        pin.animate().cancel();
        pin.setTranslationY((float) pin.getTag());
        pinLifted = false;
        if (map == null) return;
        if (drawing()) readCamera(); // the map must hold still between strokes
        else if (!overview) {
            held = true;
            map.moveCamera(under(lat, lng, zoom));
        }
        // OpenStreetMap attribution must stay visible.
        map.getUiSettings().setAttributionMargins(dp(12), 0, 0, bot + dp(8));
        map.getUiSettings().setCompassMargins(0, top + dp(12), dp(16), 0);
        if (overview) showRoute();
    }

    private void arrangeTools(int columns) {
        GridLayout tools = findViewById(R.id.tools);
        if (tools.getColumnCount() == columns) return;
        if (columns > 1) tools.setColumnCount(columns); // the grid must be wide enough before and after the move
        for (int i = 0; i < tools.getChildCount(); i++) {
            GridLayout.LayoutParams lp = (GridLayout.LayoutParams) tools.getChildAt(i).getLayoutParams();
            lp.rowSpec = GridLayout.spec(i / columns);
            lp.columnSpec = GridLayout.spec(i % columns);
            tools.getChildAt(i).setLayoutParams(lp);
        }
        tools.setColumnCount(columns);
    }

    private void liftPin(boolean up) {
        if (pinLifted == up || pin.getTag() == null) return;
        pinLifted = up;
        float base = (float) pin.getTag();
        pin.animate().translationY(up ? base - dp(12) : base).setDuration(up ? 140 : 260)
                .setInterpolator(up ? new DecelerateInterpolator() : new OvershootInterpolator(2f)).start();
        pinShadow.animate().scaleX(up ? 0.6f : 1f).scaleY(up ? 0.6f : 1f).setDuration(160).start();
    }

    private void goTo(Place p, boolean animate) {
        known = p;
        follow = false;
        overview = false;
        renderPin();
        if (map == null) {
            lat = p.lat;
            lng = p.lng;
            return;
        }
        double z = Math.max(map.getCameraPosition().zoom, 16);
        cameraFreeAt = SystemClock.uptimeMillis() + (animate ? 950 : 0); // let the flight finish
        if (animate) map.animateCamera(under(p.lat, p.lng, z), 900);
        else map.moveCamera(under(p.lat, p.lng, z));
    }

    /** Exact position: high-accuracy GPS, refined for up to 25 seconds or until it is within 10 m. */
    @SuppressLint("MissingPermission") // checked by hasLocation()
    private void locate(boolean ask) {
        if (MockService.active != null) {
            Place a = MockService.active;
            goTo(new Place(MockService.trip == null ? a.name : null, "", a.lat, a.lng), true);
            follow = true;
            if (ask) Snackbar.make(findViewById(R.id.root), R.string.located_mock, 6000)
                    .setAnchorView(R.id.panel)
                    .setAction(R.string.use_real, v -> {
                        MockService.stop(this);
                        handler.postDelayed(() -> locate(true), 800); // let the real providers come back
                    }).show();
            return;
        }
        if (!hasLocation() || ask && !hasExact() && afterPermission == null && !askedExact) {
            askedExact = true;
            if (ask) requestLocation(() -> locate(true));
            return;
        }
        LocationManager lm = getSystemService(LocationManager.class);
        if (!LocationManagerCompat.isLocationEnabled(lm)) {
            if (ask) locationOff();
            return;
        }
        if (stopLocating != null) stopLocating.run();
        if (ask) message(getString(R.string.locating));

        float[] best = {Float.MAX_VALUE};
        located = false;
        if (me != null && SystemClock.elapsedRealtime() - meTime < 90_000) { // a worse new fix must not replace it
            best[0] = meAccuracy;
            goTo(me, true);
            known = null;
        }
        Runnable timeout = () -> {
            if (stopLocating != null) stopLocating.run();
            if (!ask) return;
            if (best[0] == Float.MAX_VALUE) message(R.string.no_fix);
            else message(getString(R.string.located, Math.round(best[0])));
        };
        java.util.function.Consumer<Location> onFix = l -> {
            if (l == null || stopLocating == null || MockService.active != null) return;
            boolean fresh = SystemClock.elapsedRealtimeNanos() - l.getElapsedRealtimeNanos() < 30_000_000_000L;
            Log.i("Locate", l.getProvider() + " accuracy=" + Math.round(l.getAccuracy())
                    + " fresh=" + fresh + " mock=" + LocationCompat.isMock(l));
            if (LocationCompat.isMock(l) || !fresh || l.getAccuracy() >= best[0]) return;
            best[0] = l.getAccuracy();
            me = new Place(null, "", l.getLatitude(), l.getLongitude());
            meAccuracy = best[0];
            meTime = SystemClock.elapsedRealtime();
            showMe();
            goTo(me, true);
            known = null;
            located = true;
            if (best[0] <= 10) timeout.run();
        };

        // Listen to every source at once: network answers in a second or two, GPS then sharpens it.
        LocationListenerCompat raw = onFix::accept;
        for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            try {
                if (lm.getAllProviders().contains(p)) lm.requestLocationUpdates(p, 1000, 0, raw, Looper.getMainLooper());
            } catch (SecurityException e) {
                Log.w("Locate", p + " needs exact permission");
            }
        }
        boolean hasGoogle = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(this)
                == ConnectionResult.SUCCESS;
        FusedLocationProviderClient client = hasGoogle
                ? LocationServices.getFusedLocationProviderClient(this) : null;
        LocationCallback fused = new LocationCallback() {
            @Override public void onLocationResult(LocationResult r) { onFix.accept(r.getLastLocation()); }
        };
        if (client != null) {
            client.requestLocationUpdates(new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000)
                    .setWaitForAccurateLocation(false).build(), fused, Looper.getMainLooper())
                    .addOnFailureListener(e -> Log.w("Locate", "Google location failed", e));
        }
        stopLocating = () -> {
            stopLocating = null;
            handler.removeCallbacks(timeout);
            lm.removeUpdates(raw);
            if (client != null) client.removeLocationUpdates(fused);
        };
        handler.postDelayed(timeout, 25_000);
    }

    private void showMe() {
        if (meSource == null) return;
        if (me == null || MockService.active != null) meSource.setGeoJson(empty());
        else meSource.setGeoJson(Feature.fromGeometry(Point.fromLngLat(me.lng, me.lat)));
    }

    private void locationOff() {
        Snackbar.make(findViewById(R.id.root), R.string.location_off, Snackbar.LENGTH_LONG).setAnchorView(R.id.panel)
                .setAction(R.string.settings, v -> startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)))
                .show();
    }

    // ---- Names and search ------------------------------------------------------------------

    @SuppressWarnings("deprecation") // the async variant needs API 33
    private void lookupAddress() {
        int request = ++addressRequest;
        double la = lat, ln = lng;
        geo.execute(() -> {
            String found = null, full = "";
            try {
                List<Address> a = geocoder.getFromLocation(la, ln, 1);
                if (a != null && !a.isEmpty()) {
                    found = Search.shortName(a.get(0));
                    if (a.get(0).getMaxAddressLineIndex() >= 0) full = a.get(0).getAddressLine(0);
                }
            } catch (IOException | IllegalArgumentException e) {
                // Offline or no geocoder: coordinates alone are fine.
            }
            String result = found, line = full;
            handler.post(() -> {
                if (request != addressRequest || la != lat || ln != lng) return;
                if (known == null || known.name == null) name = result == null ? getString(R.string.dropped_pin) : result;
                addressLine = line;
                renderPoint();
            });
        });
    }

    private void runSearch() {
        String q = search.getText().toString().trim();
        int request = ++searchRequest;
        double la = lat, ln = lng;
        geo.execute(() -> {
            List<Place> found = new ArrayList<>();
            boolean failed = false;
            try {
                found = Search.run(geocoder, q, la, ln);
            } catch (IOException | IllegalArgumentException e) {
                failed = true;
            }
            List<Place> list = found;
            int empty = failed ? R.string.search_failed
                    : q.contains("://") ? R.string.link_failed : R.string.no_results;
            handler.post(() -> {
                if (request != searchRequest) return;
                typedPoint = Place.parse(q) != null && !list.isEmpty() ? list.get(0) : null;
                showResults(list, empty);
            });
        });
    }

    private void showRecent() {
        List<Place> recent = search.hasFocus() ? Place.load(this, "recent") : new ArrayList<>();
        showResults(recent.isEmpty() ? null : recent, 0);
        for (int i = 0; i < results.getChildCount(); i++) {
            View row = results.getChildAt(i), delete = row.findViewById(R.id.row_delete);
            Place p = recent.get(i);
            ((android.widget.ImageView) row.findViewById(R.id.row_icon)).setImageResource(R.drawable.ic_history);
            delete.setVisibility(View.VISIBLE);
            delete.setContentDescription(getString(R.string.history_delete, p.name));
            delete.setOnClickListener(v -> {
                recent.remove(p);
                Place.store(this, "recent", recent);
                showRecent();
            });
        }
        if (recent.isEmpty()) return;
        MaterialButton all = new MaterialButton(this, null, com.google.android.material.R.attr.borderlessButtonStyle);
        all.setText(R.string.history_clear);
        all.setOnClickListener(v -> new MaterialAlertDialogBuilder(this).setTitle(R.string.history_clear_ask)
                .setPositiveButton(R.string.history_clear, (d, w) -> {
                    Place.store(this, "recent", new ArrayList<>());
                    showRecent();
                })
                .setNegativeButton(R.string.cancel, null).show());
        results.addView(all, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
    }

    private void showSchedules() {
        List<Place> places = new ArrayList<>();
        Place here = savedHere();
        places.add(here != null ? here : new Place(name == null ? Place.format(lat, lng) : name, "", lat, lng));
        for (String list : new String[]{"saved", "recent"}) {
            for (Place p : Place.load(this, list)) {
                boolean known = false;
                for (Place q : places) known |= q.isAt(p.lat, p.lng);
                if (!known) places.add(p);
            }
        }
        boolean route = travelMode && planned != null && MockService.trip == null;
        new ScheduleSheet(this, places, route ? planned : null,
                route ? stops.get(0).label() : "", route ? stops.get(stops.size() - 1).label() : "");
    }

    void pickOnMap(Place from, java.util.function.Consumer<Place> done) {
        ((Chip) findViewById(R.id.draw_route)).setChecked(false);
        if (joystick.getVisibility() == View.VISIBLE) hideJoystick();
        adding = false;
        picking = done;
        goTo(from, true);
        renderState();
    }

    private void finishPicking(Place p) {
        java.util.function.Consumer<Place> done = picking;
        picking = null;
        renderState();
        done.accept(p);
    }

    /** A schedule runs with the app closed, so setup has to be finished before it is saved as on. */
    boolean readyToSchedule() {
        return ready(() -> {});
    }

    /** Text shared from another app: a Google Maps link, an address or coordinates. */
    private void handleShare(Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return;
        String text = i.getStringExtra(Intent.EXTRA_TEXT);
        if (text == null) return;
        search.requestFocus();
        search.setText(text.replace('\n', ' ').trim());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleShare(intent);
    }

    private void showResults(List<Place> list, int emptyText) {
        results.removeAllViews();
        if (list == null) {
            results.setVisibility(View.GONE);
            return;
        }
        if (list.isEmpty()) {
            TextView t = new TextView(this);
            t.setText(emptyText);
            t.setTextColor(getColor(R.color.text_dim));
            t.setTextSize(15);
            t.setPadding(dp(52), dp(12), dp(16), dp(12));
            results.addView(t);
        }
        for (Place p : list) {
            View row = getLayoutInflater().inflate(R.layout.row_result, results, false);
            ((TextView) row.findViewById(R.id.row_title)).setText(p.name);
            TextView sub = row.findViewById(R.id.row_sub);
            sub.setText(p.detail);
            sub.setVisibility(p.detail.isEmpty() ? View.GONE : View.VISIBLE);
            row.setOnClickListener(v -> {
                closeSearch();
                goTo(p, true);
                if (p == typedPoint) known = null; // look up its address
            });
            results.addView(row);
        }
        results.setVisibility(View.VISIBLE);
    }

    private void closeSearch() {
        search.clearFocus();
        search.setText("");
        showResults(null, 0);
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    // ---- Mocking ---------------------------------------------------------------------------

    /** Runs the action once permission, setup and phone location are all in place. */
    private boolean ready(Runnable retry) {
        if (!hasLocation()) {
            requestLocation(retry);
            return false;
        }
        if (!MockService.isAllowed(this)) {
            renderState();
            openDeveloperOptions();
            return false;
        }
        if (!LocationManagerCompat.isLocationEnabled(getSystemService(LocationManager.class))) {
            locationOff();
            return false;
        }
        if (stopLocating != null) stopLocating.run();
        return true;
    }

    private void startMock() {
        if (!ready(this::startMock)) return;
        start.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        saveView();
        Place p = new Place(name == null ? Place.format(lat, lng) : name, "", lat, lng);
        clearTrip();
        Place.addRecent(this, p);
        MockService.start(this, p);
    }

    // ---- Travel ----------------------------------------------------------------------------

    private void bindTravel() {
        ((MaterialButtonToggleGroup) findViewById(R.id.mode)).addOnButtonCheckedListener((g, id, on) -> {
            if (!on) return;
            travelMode = id == R.id.mode_travel;
            if (!travelMode && joystick.getVisibility() == View.VISIBLE) hideJoystick();
            if (travelMode && joystick.getVisibility() != View.VISIBLE) startTripFromHere();
            renderState();
        });
        undo.setOnClickListener(v -> {
            if (!stops.isEmpty()) stops.remove(stops.size() - 1);
            overview = false;
            adding = false;
            plan();
        });
        addStop.setOnClickListener(v -> setAdding(!adding));
        findViewById(R.id.trip_extend).setOnClickListener(v -> addPoint(lat, lng));
        findViewById(R.id.trip_stops).setOnClickListener(v -> showStops());
        draw = findViewById(R.id.draw);
        draw.onStroke = this::onStroke;
        draw.below = mapView;
        ((Chip) findViewById(R.id.draw_route)).setOnCheckedChangeListener((b, on) -> setDrawing(on));
        ((Chip) findViewById(R.id.roads)).setOnCheckedChangeListener((b, on) -> plan());
        ((Chip) findViewById(R.id.loop)).setOnCheckedChangeListener((b, on) -> {
            MockService.backAndForth = on;
            renderTripInfo();
        });
        ((Chip) findViewById(R.id.loop)).setChecked(MockService.backAndForth);

        speed.addOnChangeListener((s, value, user) -> {
            if (user) setSpeed(Math.round(value));
        });
        speed.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(Slider s) {}
            @Override public void onStopTrackingTouch(Slider s) { speedChosen(); }
        });
        ChipGroup presets = findViewById(R.id.presets);
        for (int[] p : SPEEDS) {
            Chip c = new Chip(this);
            c.setText(p[0]);
            c.setOnClickListener(v -> {
                setSpeed(p[1]);
                speedChosen();
            });
            presets.addView(c);
        }

        joystick.onMove = (heading, strength) -> {
            if (strength > 0) follow = true;
            MockService.joystick(heading + (map == null ? 0 : (float) map.getCameraPosition().bearing), strength);
        };
        ((Chip) findViewById(R.id.hold)).setOnCheckedChangeListener((b, on) -> joystick.setHold(on));
        findViewById(R.id.joystick_toggle).setOnClickListener(v -> {
            if (joystick.getVisibility() == View.VISIBLE) hideJoystick();
            else if (MockService.active != null) showJoystick();
            else {
                joystickWanted = true; // opens as soon as the location is set
                startMock();
            }
        });
    }

    private void showJoystick() {
        joystickWanted = false;
        MockService.endTrip();
        joystick.setVisibility(View.VISIBLE); // before the tab switch, which would otherwise begin planning a trip
        ((MaterialButtonToggleGroup) findViewById(R.id.mode)).check(R.id.mode_travel);
        Place a = MockService.active;
        known = new Place(a.name, "", a.lat, a.lng);
        overview = false;
        follow = true;
        renderState();
        // Close enough that walking pace is visible.
        cameraFreeAt = SystemClock.uptimeMillis() + 650;
        if (map != null) map.animateCamera(under(a.lat, a.lng, Math.max(zoom, 18)), 600);
    }

    private void hideJoystick() {
        joystick.release();
        joystick.setVisibility(View.GONE);
        if (travelMode) startTripFromHere();
        renderState();
    }

    /** A new trip begins at the location already set, if there is one. */
    private void startTripFromHere() {
        Place a = MockService.active;
        if (stops.isEmpty() && a != null && MockService.trip == null) addPoint(a.lat, a.lng);
    }

    private void setSpeed(int kmh) {
        MockService.speedKmh = kmh;
        renderSpeed();
        renderTripInfo();
    }

    /** Speed settled: remember it, and re-route if it changes between foot, bike and car roads. */
    private void speedChosen() {
        Place.prefs(this).edit().putInt("speed", MockService.speedKmh).apply();
        MockService.speedChanged();
        if (MockService.trip == null) plan();
        renderState();
    }

    private void renderSpeed() {
        speedText.setText(getString(R.string.speed, MockService.speedKmh));
        speed.setValue(Math.max(1, Math.min(200, MockService.speedKmh)));
    }

    private void onPrimary() {
        if (picking != null) {
            Place s = savedHere();
            finishPicking(new Place(s != null ? s.name : name == null ? Place.format(lat, lng) : name, "", lat, lng));
        } else if (!travelMode) {
            startMock();
        } else if (MockService.trip != null) {
            MockService.togglePause();
            follow = !MockService.paused;
        } else if (adding) {
            insertStop();
        } else if (stops.size() < 2) {
            addPoint(lat, lng);
        } else {
            startTrip();
        }
    }

    private void setDrawing(boolean on) {
        draw.setVisibility(on ? View.VISIBLE : View.GONE);
        if (on) {
            overview = false;
            adding = false;
            message(R.string.draw_hint);
        }
        renderState();
    }

    /** A finger stroke becomes a leg of the trip, joined to where the last one ended. */
    private void onStroke(List<PointF> stroke) {
        if (map == null) return;
        List<double[]> line = new ArrayList<>();
        for (PointF p : stroke) {
            LatLng l = map.getProjection().fromScreenLocation(p);
            line.add(new double[]{l.getLatitude(), l.getLongitude()});
        }
        double[] a = line.get(0), z = line.get(line.size() - 1);
        if (stops.isEmpty()) addStop(new Stop(a[0], a[1], null));
        else line.add(0, stops.get(stops.size() - 1).point());
        Stop end = new Stop(z[0], z[1], null);
        end.drawn = line;
        addStop(end);
        plan();
    }

    private void addStop(Stop s) {
        stops.add(s);
        if (s.name != null) return;
        geo.execute(() -> {
            String n = null;
            try {
                @SuppressWarnings("deprecation") List<Address> a = geocoder.getFromLocation(s.lat, s.lng, 1);
                if (a != null && !a.isEmpty()) n = Search.shortName(a.get(0));
            } catch (IOException | IllegalArgumentException e) {
                // offline: coordinates will do
            }
            String found = n;
            handler.post(() -> s.name = found);
        });
    }

    /** List of stops: set how long to wait at each, or remove one. */
    private void showStops() {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(24), dp(8), dp(12), 0);
        for (int i = 0; i < stops.size(); i++) {
            Stop s = stops.get(i);
            boolean mid = i > 0 && i < stops.size() - 1;
            View row = getLayoutInflater().inflate(R.layout.row_stop, list, false);
            ((TextView) row.findViewById(R.id.stop_name)).setText(getString(R.string.stop_row, i + 1, s.label()));
            ((TextView) row.findViewById(R.id.stop_wait)).setText(i == 0 ? getString(R.string.stop_first)
                    : !mid ? getString(R.string.stop_last)
                    : s.leaveAt >= 0 ? getString(R.string.stop_leave, clock(s.leaveAt))
                    : s.minutes == 0 ? getString(R.string.stop_no_wait)
                    : getResources().getQuantityString(R.plurals.stop_wait, s.minutes, s.minutes));
            MaterialButton wait = row.findViewById(R.id.stop_set);
            wait.setVisibility(mid ? View.VISIBLE : View.GONE);
            wait.setOnClickListener(v -> askWait(s));
            View remove = row.findViewById(R.id.stop_remove);
            remove.setContentDescription(getString(R.string.stop_remove, s.label()));
            remove.setOnClickListener(v -> {
                int at = stops.indexOf(s);
                stops.remove(s);
                // The way to the next stop started here, so it has to be found again.
                if (at < stops.size()) {
                    stops.get(at).drawn = null;
                    stops.get(at).road = null;
                }
                plan();
                stopsDialog.dismiss();
                if (stops.size() > 1) showStops();
            });
            list.addView(row);
        }
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(list);
        stopsDialog = new MaterialAlertDialogBuilder(this).setTitle(R.string.stops).setView(scroll)
                .setPositiveButton(R.string.done, null)
                .setNeutralButton(R.string.stop_add, (d, w) -> setAdding(true)).show();
    }

    private String clock(int minute) {
        return java.time.LocalTime.of(minute / 60, minute % 60).format(java.time.format.DateTimeFormatter.ofPattern(
                android.text.format.DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm a", Locale.getDefault()));
    }

    /** One tap for the usual waits, or a custom length, or a clock time to leave at. */
    private void askWait(Stop s) {
        int[] usual = {0, 5, 10, 15, 30, 60};
        String[] items = new String[usual.length + 2];
        items[0] = getString(R.string.stop_no_wait);
        for (int i = 1; i < usual.length; i++) {
            items[i] = getResources().getQuantityString(R.plurals.stop_wait, usual[i], usual[i]);
        }
        items[usual.length] = getString(R.string.stop_other);
        items[usual.length + 1] = getString(R.string.stop_leave_at);
        new MaterialAlertDialogBuilder(this).setTitle(R.string.stop_how_long).setItems(items, (d, i) -> {
            if (i < usual.length) setWait(s, usual[i], -1);
            else if (i == usual.length) askMinutes(s);
            else askLeaveTime(s);
        }).show();
    }

    private void askMinutes(Stop s) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(8), dp(24), 0);
        EditText minutes = field(box, R.string.stop_minutes, s.minutes == 0 ? "" : String.valueOf(s.minutes));
        minutes.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        minutes.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4)});
        new MaterialAlertDialogBuilder(this).setTitle(R.string.stop_how_long).setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String t = minutes.getText().toString();
                    setWait(s, t.isEmpty() ? 0 : Integer.parseInt(t), -1);
                }).show();
    }

    private void askLeaveTime(Stop s) {
        java.time.LocalTime t = s.leaveAt >= 0 ? java.time.LocalTime.of(s.leaveAt / 60, s.leaveAt % 60)
                : java.time.LocalTime.now().plusHours(1);
        MaterialTimePicker p = new MaterialTimePicker.Builder().setTitleText(R.string.stop_leave_at)
                .setTimeFormat(android.text.format.DateFormat.is24HourFormat(this)
                        ? TimeFormat.CLOCK_24H : TimeFormat.CLOCK_12H)
                .setHour(t.getHour()).setMinute(t.getMinute()).build();
        p.addOnPositiveButtonClickListener(v -> setWait(s, 0, p.getHour() * 60 + p.getMinute()));
        p.show(getSupportFragmentManager(), "leave");
    }

    private void setWait(Stop s, int minutes, int leaveAt) {
        s.minutes = minutes;
        s.leaveAt = leaveAt;
        plan();
        if (stopsDialog != null) stopsDialog.dismiss();
        showStops();
    }

    /** Choosing where a stop in the middle goes: the pin comes back and the main button adds it. */
    private void setAdding(boolean on) {
        adding = on;
        if (on) {
            ((Chip) findViewById(R.id.draw_route)).setChecked(false);
            overview = false;
            readCamera();
        }
        renderState();
    }

    /** Puts a stop into the part of the route nearest to the pin. */
    private void insertStop() {
        List<Trip> legs = legs(stops, ((Chip) findViewById(R.id.roads)).isChecked());
        int leg = 0;
        double[] best = {Double.MAX_VALUE, 0};
        for (int i = 0; i < legs.size(); i++) {
            double[] n = legs.get(i).nearest(lat, lng);
            if (n[0] < best[0]) {
                best = n;
                leg = i;
            }
        }
        Stop next = stops.get(leg + 1), made;
        if (next.drawn == null) {
            made = new Stop(lat, lng, name);
        } else { // keep the drawn line: the stop goes on it, and splits it in two
            List<double[]> line = next.drawn;
            int cut = Math.max(1, Math.min(line.size() - 2, (int) best[1]));
            if (line.size() < 3) {
                made = new Stop(lat, lng, name);
                next.drawn = null;
            } else {
                double[] p = line.get(cut);
                made = new Stop(p[0], p[1], name);
                made.drawn = new ArrayList<>(line.subList(0, cut + 1));
                next.drawn = new ArrayList<>(line.subList(cut, line.size()));
            }
        }
        next.road = null;
        stops.add(leg + 1, made);
        adding = false;
        overview = true;
        plan();
        askWait(made);
    }

    private void addPoint(double la, double ln) {
        if (!stops.isEmpty()) {
            Stop last = stops.get(stops.size() - 1);
            if (Trip.metres(last.lat, last.lng, la, ln) < 5) {
                message(getString(R.string.trip_hint_to));
                return;
            }
        }
        Place a = MockService.active;
        boolean here = a != null && a.lat == la && a.lng == ln;
        addStop(new Stop(la, ln, here ? a.name : name));
        if (stops.size() > 1) overview = true;
        plan();
    }

    private void plan() {
        int request = ++routeRequest;
        planned = null;
        routing = false;
        if (stops.size() >= 2) {
            boolean roads = ((Chip) findViewById(R.id.roads)).isChecked();
            int kmh = MockService.speedKmh, kind = Trip.kind(kmh);
            List<Stop> all = new ArrayList<>(stops);
            List<int[]> waits = new ArrayList<>();
            boolean fetch = false;
            for (int i = 1; i < all.size(); i++) {
                Stop s = all.get(i);
                waits.add(new int[]{s.minutes, s.leaveAt});
                fetch |= roads && s.drawn == null && (s.road == null || s.roadKind != kind);
            }
            if (!fetch) {
                planned = Trip.join(legs(all, roads), waits);
                if (overview) showRoute();
            } else {
                routing = true;
                geo.execute(() -> {
                    boolean failed = false;
                    Trip[] found = new Trip[all.size()];
                    for (int i = 1; i < all.size(); i++) {
                        Stop s = all.get(i);
                        if (s.drawn != null || s.road != null && s.roadKind == kind) continue;
                        List<double[]> ends = new ArrayList<>();
                        ends.add(all.get(i - 1).point());
                        ends.add(s.point());
                        try {
                            found[i] = Trip.fetch(ends, kmh);
                        } catch (IOException e) {
                            failed = true;
                        }
                    }
                    boolean noRoad = failed;
                    handler.post(() -> {
                        if (request != routeRequest) return;
                        for (int i = 1; i < all.size(); i++) {
                            if (found[i] == null) continue;
                            all.get(i).road = found[i];
                            all.get(i).roadKind = kind;
                        }
                        routing = false;
                        planned = Trip.join(legs(all, true), waits);
                        if (noRoad) message(R.string.trip_no_road);
                        if (overview) showRoute();
                        renderRoute();
                        renderState();
                    });
                });
            }
        }
        renderRoute();
        renderState();
    }

    private static List<Trip> legs(List<Stop> all, boolean roads) {
        List<Trip> legs = new ArrayList<>();
        for (int i = 1; i < all.size(); i++) {
            Stop s = all.get(i);
            List<double[]> line = s.drawn;
            if (line == null) {
                if (roads && s.road != null) {
                    legs.add(s.road);
                    continue;
                }
                line = new ArrayList<>();
                line.add(all.get(i - 1).point());
                line.add(s.point());
            }
            legs.add(new Trip(line, false));
        }
        return legs;
    }

    private void startTrip() {
        if (planned == null || !ready(this::startTrip)) return;
        start.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        Trip t = planned;
        String tripName = stops.get(stops.size() - 1).label();
        ((Chip) findViewById(R.id.draw_route)).setChecked(false);
        double[] end = t.points.get(t.points.size() - 1), a = t.points.get(0);
        Place.addRecent(this, new Place(tripName, "", end[0], end[1]));
        MockService.startTrip(this, t, tripName);
        goTo(new Place(null, "", a[0], a[1]), true);
        follow = true;
    }

    private void clearTrip() {
        routeRequest++;
        stops.clear();
        planned = null;
        routing = false;
        overview = false;
        adding = false;
    }

    /** Fits the route between the search bar and the panel. */
    private void showRoute() {
        if (map == null || planned == null) return;
        LatLngBounds.Builder b = new LatLngBounds.Builder();
        for (double[] p : planned.points) b.include(new LatLng(p[0], p[1]));
        known = null;
        renderPin();
        map.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(),
                dp(36), padTop + dp(36), dp(76), padBottom + dp(36)), 600);
    }

    private void renderRoute() {
        if (routeSource == null) return;
        Trip t = MockService.trip != null ? MockService.trip : planned;
        if (t == null) {
            routeSource.setGeoJson(empty());
        } else {
            List<Point> line = new ArrayList<>(t.points.size());
            for (double[] p : t.points) line.add(Point.fromLngLat(p[1], p[0]));
            routeSource.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(line)));
        }
        List<Feature> dots = new ArrayList<>();
        for (Stop p : stops) dots.add(Feature.fromGeometry(Point.fromLngLat(p.lng, p.lat)));
        stopSource.setGeoJson(FeatureCollection.fromFeatures(dots));
    }

    private void renderTripInfo() {
        Trip t = MockService.trip;
        if (t != null && MockService.walker.waiting > 0) {
            int left = (int) Math.ceil(MockService.walker.waiting / 60);
            tripInfo.setText(getResources().getQuantityString(R.plurals.waiting_left, left, left));
        } else if (t != null) {
            tripInfo.setText(MockService.backAndForth ? getString(R.string.trip_loop)
                    : describe(R.string.trip_left, t.length() - MockService.walker.travelled,
                            MockService.walker.secondsLeft(MockService.speedKmh / 3.6, Walker.daySecond())));
        } else if (adding) {
            tripInfo.setText(R.string.stop_add_hint);
        } else if (stops.isEmpty()) {
            tripInfo.setText(drawing() ? R.string.draw_hint : R.string.trip_hint_from);
        } else if (stops.size() == 1) {
            tripInfo.setText(R.string.trip_hint_to);
        } else if (planned == null) {
            tripInfo.setText(R.string.trip_routing);
        } else {
            tripInfo.setText(describe(R.string.trip_info, planned.length(),
                    new Walker(planned).secondsLeft(MockService.speedKmh / 3.6, Walker.daySecond())));
        }
    }

    private String describe(int text, double metres, double seconds) {
        String far = metres < 1000 ? Math.round(metres) + " m"
                : String.format(Locale.getDefault(), metres < 100_000 ? "%.1f km" : "%.0f km", metres / 1000);
        long min = Math.round(seconds / 60);
        String time = min < 1 ? "1 min" : min < 60 ? min + " min" : min / 60 + " h " + min % 60 + " min";
        return getString(text, far, time);
    }

    private boolean drawing() { return draw.getVisibility() == View.VISIBLE; }

    private boolean gliding() {
        return follow && MockService.isMoving() || overview;
    }

    /** Slides the dot, and the camera when following, between the service's twice-a-second positions. */
    private void onMoved() {
        Place a = MockService.active;
        if (a == null || map == null) return;
        if (glide != null) glide.cancel();
        double fromLat = shownLat, fromLng = shownLng;
        if (Trip.metres(fromLat, fromLng, a.lat, a.lng) > 500) {
            fromLat = a.lat;
            fromLng = a.lng;
        }
        double la = fromLat, ln = fromLng;
        glide = ValueAnimator.ofFloat(0, 1).setDuration(520);
        glide.setInterpolator(new LinearInterpolator());
        glide.addUpdateListener(v -> {
            float f = v.getAnimatedFraction();
            shownLat = la + (a.lat - la) * f;
            shownLng = ln + (a.lng - ln) * f;
            drawActive();
            if (follow && SystemClock.uptimeMillis() > cameraFreeAt) {
                held = false;
                map.moveCamera(under(shownLat, shownLng, map.getCameraPosition().zoom));
            }
        });
        glide.start();
        renderTripInfo();
        if (MockService.isJoystick()) activeText.setText(getString(R.string.moving_to, MockService.speedKmh, a.name));
        else if (MockService.trip == null) activeText.setText(getString(R.string.active_at, a.name));
    }

    // ---- Setup -----------------------------------------------------------------------------

    private boolean batteryLimited() {
        return !getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
    }

    private void onSetupAction() {
        if (!MockService.isAllowed(this)) {
            openDeveloperOptions();
            return;
        }
        Place.prefs(this).edit().putBoolean("battery_asked", true).apply();
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    /** Android asks people to turn this on themselves. Without it, a schedule can start late or not at all. */
    void askExactTime() {
        if (Build.VERSION.SDK_INT < 31 || getSystemService(AlarmManager.class).canScheduleExactAlarms()) return;
        new MaterialAlertDialogBuilder(this).setTitle(R.string.exact_title).setMessage(R.string.exact_body)
                .setPositiveButton(R.string.setup_open, (d, w) -> startActivity(new Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName()))))
                .setNegativeButton(R.string.not_now, null).show();
    }

    private void openDeveloperOptions() {
        boolean on = Settings.Global.getInt(getContentResolver(),
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1;
        try {
            startActivity(new Intent(on ? Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
                    : Settings.ACTION_DEVICE_INFO_SETTINGS));
        } catch (ActivityNotFoundException e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private boolean hasExact() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasLocation() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestLocation(Runnable next) {
        afterPermission = next;
        List<String> wanted = new ArrayList<>();
        wanted.add(Manifest.permission.ACCESS_FINE_LOCATION);
        wanted.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        if (Build.VERSION.SDK_INT >= 33) wanted.add(Manifest.permission.POST_NOTIFICATIONS);
        permission.launch(wanted.toArray(new String[0]));
    }

    // ---- Rendering -------------------------------------------------------------------------

    private void renderPoint() {
        Place s = savedHere();
        title.setText(s != null ? s.name : name != null ? name : getString(R.string.finding));
        address.setText(addressLine);
        coords.setText(Place.format(lat, lng));
        star.setImageResource(s != null ? R.drawable.ic_star_on : R.drawable.ic_star);
        star.setContentDescription(getString(s != null ? R.string.unsave_place : R.string.save_place));
    }

    private void renderState() {
        Place a = MockService.active;
        Trip t = MockService.trip;
        boolean allowed = MockService.isAllowed(this);
        boolean battery = allowed && (a != null || !Schedule.load(this).isEmpty()) && batteryLimited()
                && !Place.prefs(this).getBoolean("battery_asked", false);
        setup.setVisibility(!allowed || battery ? View.VISIBLE : View.GONE);
        boolean dev = Settings.Global.getInt(getContentResolver(),
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1;
        ((TextView) findViewById(R.id.setup_title)).setText(battery ? R.string.battery_title : R.string.setup_title);
        ((TextView) findViewById(R.id.setup_body)).setText(battery ? R.string.battery_body
                : dev ? R.string.setup_body : R.string.setup_no_dev);
        ((TextView) findViewById(R.id.setup_open)).setText(R.string.setup_open);

        activeRow.setVisibility(a != null ? View.VISIBLE : View.GONE);
        if (a != null) activeText.setText(t == null ? getString(R.string.active_at, a.name)
                : MockService.paused ? getString(R.string.paused_at, a.name)
                : MockService.walker.waiting > 0 ? getString(R.string.notif_waiting)
                : getString(R.string.moving_to, MockService.speedKmh, a.name));
        stop.setVisibility(a != null ? View.VISIBLE : View.GONE);
        if (a == null) joystick.setVisibility(View.GONE);

        boolean planning = travelMode && t == null;
        boolean stick = joystick.getVisibility() == View.VISIBLE;
        start.setVisibility(stick ? View.GONE : View.VISIBLE);
        findViewById(R.id.point_box).setVisibility(stick || travelMode && (t != null || !adding && stops.size() > 1 || drawing()) ? View.GONE : View.VISIBLE);
        findViewById(R.id.saved_scroll).setVisibility(!travelMode && !stick && !saved.isEmpty() ? View.VISIBLE : View.GONE);
        speedBox.setVisibility(travelMode || joystick.getVisibility() == View.VISIBLE ? View.VISIBLE : View.GONE);
        findViewById(R.id.hold).setVisibility(joystick.getVisibility());
        tripBox.setVisibility(travelMode && !stick ? View.VISIBLE : View.GONE);
        findViewById(R.id.roads).setVisibility(planning ? View.VISIBLE : View.GONE);
        undo.setVisibility(planning && !stops.isEmpty() ? View.VISIBLE : View.GONE);
        findViewById(R.id.trip_stops).setVisibility(planning && stops.size() > 1 ? View.VISIBLE : View.GONE);
        findViewById(R.id.trip_actions).setVisibility(planning && !stops.isEmpty() ? View.VISIBLE : View.GONE);
        findViewById(R.id.draw_route).setVisibility(planning ? View.VISIBLE : View.GONE);
        if ((!planning || stick) && drawing()) ((Chip) findViewById(R.id.draw_route)).setChecked(false);
        if (!planning || stops.size() < 2) adding = false;
        addStop.setVisibility(planning && stops.size() > 1 ? View.VISIBLE : View.GONE);
        addStop.setText(adding ? R.string.cancel : R.string.stop_add);
        if (!travelMode) start.setText(a != null ? R.string.move_here : R.string.start_here);
        else if (t != null) start.setText(MockService.paused ? R.string.resume : R.string.pause);
        else if (adding) start.setText(R.string.stop_add_here);
        else start.setText(stops.isEmpty() ? R.string.trip_from : stops.size() == 1 ? R.string.trip_to : R.string.trip_start);
        start.setEnabled(!planning || !routing && !(drawing() && stops.size() < 2));
        findViewById(R.id.mode).setVisibility(picking == null ? View.VISIBLE : View.GONE);
        findViewById(R.id.joystick_toggle).setEnabled(picking == null);
        stop.setText(picking == null ? R.string.stop : R.string.cancel);
        if (picking != null) { // only the pin, saved places and two buttons
            for (int id : new int[]{R.id.speed_box, R.id.trip_box, R.id.active, R.id.setup}) {
                findViewById(id).setVisibility(View.GONE);
            }
            findViewById(R.id.point_box).setVisibility(View.VISIBLE);
            findViewById(R.id.saved_scroll).setVisibility(saved.isEmpty() ? View.GONE : View.VISIBLE);
            stop.setVisibility(View.VISIBLE);
            start.setVisibility(View.VISIBLE);
            start.setEnabled(true);
            start.setText(R.string.pick_this);
        }
        renderTripInfo();
        renderPin();
        renderActiveDot();
    }

    private void renderPin() {
        boolean hide = drawing() || gliding() || MockService.trip != null && follow;
        pin.setVisibility(hide ? View.INVISIBLE : View.VISIBLE);
        pinShadow.setVisibility(hide ? View.INVISIBLE : View.VISIBLE);
        findViewById(R.id.trip_extend).setVisibility(travelMode && MockService.trip == null && stops.size() > 1
                && !overview && !drawing() && !adding ? View.VISIBLE : View.GONE);
    }

    private void renderActiveDot() {
        Place a = MockService.active;
        if (a != null && (glide == null || !glide.isRunning())) {
            shownLat = a.lat;
            shownLng = a.lng;
        }
        drawActive();
    }

    private void drawActive() {
        if (activeSource == null) return;
        if (MockService.active == null) activeSource.setGeoJson(empty());
        else activeSource.setGeoJson(Feature.fromGeometry(Point.fromLngLat(shownLng, shownLat)));
    }

    private static FeatureCollection empty() {
        return FeatureCollection.fromFeatures(new ArrayList<Feature>());
    }

    private Place savedHere() {
        for (Place p : saved) if (p.isAt(lat, lng)) return p;
        return null;
    }

    private void toggleSaved() {
        star.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        Place s = savedHere();
        if (s != null) editSaved(s);
        else editSaved(new Place(name == null ? "" : name, addressLine, lat, lng));
    }

    private void renderSaved() {
        savedGroup.removeAllViews();
        for (Place p : saved) {
            Chip c = new Chip(this);
            c.setText(p.name);
            c.setMaxWidth(dp(200));
            c.setEllipsize(android.text.TextUtils.TruncateAt.END);
            c.setOnClickListener(v -> goTo(p, true));
            c.setOnLongClickListener(v -> {
                editSaved(p);
                return true;
            });
            savedGroup.addView(c);
        }
        findViewById(R.id.saved_scroll).setVisibility(!travelMode && !saved.isEmpty()
                && joystick.getVisibility() != View.VISIBLE ? View.VISIBLE : View.GONE);
    }

    /** Add, rename or delete. A place not in the list yet is added; null starts an empty form. */
    private void editSaved(Place p) {
        boolean exists = p != null && saved.contains(p);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(8), dp(24), 0);
        EditText nameField = field(box, R.string.place_name, p == null ? "" : p.name);
        EditText pointField = field(box, R.string.place_point, p == null ? "" : Place.format(p.lat, p.lng));
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(this)
                .setTitle(exists ? R.string.edit_place : R.string.save_place).setView(box)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null);
        if (exists) b.setNeutralButton(R.string.delete, (d, w) -> {
            saved.remove(p);
            savedChanged();
        });
        AlertDialog dialog = b.show();
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            Place at = Place.parse(pointField.getText().toString());
            if (at == null) {
                pointField.setError(getString(R.string.place_point_bad));
                return;
            }
            String n = nameField.getText().toString().trim();
            Place made = new Place(n.isEmpty() ? Place.format(at.lat, at.lng) : n,
                    Place.format(at.lat, at.lng), at.lat, at.lng);
            if (exists) saved.set(saved.indexOf(p), made);
            else saved.add(0, made);
            savedChanged();
            dialog.dismiss();
        });
    }

    private EditText field(LinearLayout box, int label, String text) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(getColor(R.color.text_dim));
        t.setPadding(0, dp(8), 0, 0);
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setText(text);
        e.setSelectAllOnFocus(true);
        e.setId(View.generateViewId());
        t.setLabelFor(e.getId());
        box.addView(t);
        box.addView(e);
        return e;
    }

    /** Full list of saved places by name. */
    private void showSaved() {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        sheet.setContentView(R.layout.sheet_saved);
        savedSheet = sheet;
        sheet.setOnDismissListener(d -> savedSheet = null);
        sheet.findViewById(R.id.saved_add).setOnClickListener(v -> editSaved(null));
        fillSheet();
        sheet.show();
    }

    private void fillSheet() {
        if (savedSheet == null) return;
        LinearLayout list = savedSheet.findViewById(R.id.saved_list);
        list.removeAllViews();
        savedSheet.findViewById(R.id.saved_empty).setVisibility(saved.isEmpty() ? View.VISIBLE : View.GONE);
        for (Place p : saved) {
            View row = getLayoutInflater().inflate(R.layout.row_saved, list, false);
            ((TextView) row.findViewById(R.id.saved_name)).setText(p.name);
            ((TextView) row.findViewById(R.id.saved_point)).setText(Place.format(p.lat, p.lng));
            row.setOnClickListener(v -> {
                savedSheet.dismiss();
                goTo(p, true);
            });
            row.findViewById(R.id.saved_edit).setOnClickListener(v -> editSaved(p));
            list.addView(row);
        }
    }

    private void savedChanged() {
        Place.store(this, "saved", saved);
        renderSaved();
        renderPoint();
        fillSheet();
    }

    private void message(int text) {
        message(getString(text));
    }

    private void message(String text) {
        Snackbar.make(findViewById(R.id.root), text, Snackbar.LENGTH_LONG).setAnchorView(R.id.panel).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // ---- Lifecycle -------------------------------------------------------------------------

    @Override protected void onStart() {
        super.onStart();
        mapView.onStart();
        MockService.listener = new MockService.Listener() {
            @Override public void onMockChanged(boolean failed) {
                if (MockService.active == null) follow = false;
                if (hadTrip && MockService.trip == null) clearTrip(); // arrived or stopped
                hadTrip = MockService.trip != null;
                if (hadTrip) { // a schedule may have started it while the app is open
                    if (!travelMode) ((MaterialButtonToggleGroup) findViewById(R.id.mode)).check(R.id.mode_travel);
                    ((Chip) findViewById(R.id.loop)).setChecked(MockService.backAndForth);
                    renderSpeed();
                }
                showMe();
                renderRoute();
                renderState();
                if (joystickWanted && MockService.active != null) showJoystick();
                if (failed) {
                    joystickWanted = false;
                    message(R.string.mock_failed);
                }
            }

            @Override public void onMockMoved() { onMoved(); }
        };
        if (hadTrip && MockService.trip == null) clearTrip(); // finished while in the background
        hadTrip = MockService.trip != null;
        if (hadTrip && !travelMode) ((MaterialButtonToggleGroup) findViewById(R.id.mode)).check(R.id.mode_travel);
        renderRoute();
    }

    @Override protected void onResume() {
        super.onResume();
        mapView.onResume();
        renderState(); // the user may be returning from Developer options
    }

    @Override protected void onPause() {
        mapView.onPause();
        super.onPause();
    }

    @Override protected void onStop() {
        MockService.listener = null;
        if (glide != null) glide.cancel();
        if (stopLocating != null) stopLocating.run();
        mapView.onStop();
        saveView();
        super.onStop();
    }

    private void saveView() {
        if (map == null) return;
        Place.prefs(this).edit().putString("v_lat", Double.toString(lat))
                .putString("v_lng", Double.toString(lng)).putFloat("v_zoom", (float) zoom).apply();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        mapView.onSaveInstanceState(out);
    }

    @Override public void onLowMemory() {
        super.onLowMemory();
        mapView.onLowMemory();
    }

    /** A payment that finished after the app was closed. */
    private void finishPayment() {
        earlier = Support.finishEarlier(this, new Support.Listener() {
            @Override public void onChanged() {}
            @Override public void onEvent(Support.Event e) {
                if (e == Support.Event.THANKS) message(R.string.support_thanks);
            }
        });
    }

    @Override protected void onDestroy() {
        if (earlier != null) earlier.close();
        handler.removeCallbacksAndMessages(null);
        geo.shutdownNow();
        mapView.onDestroy();
        super.onDestroy();
    }
}
