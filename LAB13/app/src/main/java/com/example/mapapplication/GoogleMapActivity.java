package com.example.mapapplication;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * MapDisplayActivity — renders all stored GPS fixes on an OSMDroid map,
 * lets the user tap each pin to see its metadata, and provides a
 * "center on latest" shortcut button.
 */
public class GoogleMapActivity extends AppCompatActivity {

    // ── UI ────────────────────────────────────────────────────────────────────
    private MapView  mapSurface;
    private TextView pinCountLabel, pinDetailLabel;
    private CardView recenterBtn;

    // ── Data ──────────────────────────────────────────────────────────────────
    private final List<GeoPoint> storedPoints = new ArrayList<>();

    // ── Network ───────────────────────────────────────────────────────────────
    private RequestQueue httpClient;
    private static final String POSITIONS_URL =
            "http://10.0.2.2/map_project/getPosition.php";

    // ── Map defaults ──────────────────────────────────────────────────────────
    private static final double HOME_LAT  = 33.9716;
    private static final double HOME_LON  = -6.8498;
    private static final double HOME_ZOOM = 13.0;

    // ─────────────────────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        configureOsmdroid();
        setContentView(R.layout.activity_google_map);

        bindViews();
        applyTints();
        setupMap();
        wireRecenterButton();

        httpClient = Volley.newRequestQueue(getApplicationContext());
        loadPins();
    }

    // ── OSMDroid setup ────────────────────────────────────────────────────────

    private void configureOsmdroid() {
        Context ctx = getApplicationContext();
        Configuration.getInstance().setUserAgentValue(getPackageName());
        Configuration.getInstance().setOsmdroidBasePath(
                new File(getCacheDir(), "osmdroid"));
        Configuration.getInstance().setOsmdroidTileCache(
                new File(getCacheDir(), "osmdroid/tiles"));
        Configuration.getInstance().setTileDownloadThreads((short) 4);
        Configuration.getInstance().setTileFileSystemCacheMaxBytes(50L * 1024 * 1024);
        Configuration.getInstance().load(
                ctx, getSharedPreferences("osm_prefs", MODE_PRIVATE));
    }

    // ── View binding ──────────────────────────────────────────────────────────

    private void bindViews() {
        mapSurface     = findViewById(R.id.map);
        pinCountLabel  = findViewById(R.id.txtMarkerCount);
        pinDetailLabel = findViewById(R.id.txtSelectedPin);
        recenterBtn    = findViewById(R.id.btnCenter);
    }

    private void applyTints() {
        ImageView headerIcon = findViewById(R.id.iconHeader);
        ImageView centerIcon = findViewById(R.id.iconCenter);
        int color = 0xFF00D4FF;
        if (headerIcon != null)
            headerIcon.setColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN);
        if (centerIcon != null)
            centerIcon.setColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN);
    }

    // ── Map initialisation ────────────────────────────────────────────────────

    private void setupMap() {
        XYTileSource tiles = new XYTileSource(
                "OpenStreetMap", 0, 19, 256, ".png",
                new String[]{
                        "https://a.tile.openstreetmap.org/",
                        "https://b.tile.openstreetmap.org/",
                        "https://c.tile.openstreetmap.org/"
                }
        );
        mapSurface.setTileSource(tiles);
        mapSurface.setBuiltInZoomControls(false);
        mapSurface.setMultiTouchControls(true);
        mapSurface.getController().setZoom(HOME_ZOOM);
        mapSurface.getController().setCenter(new GeoPoint(HOME_LAT, HOME_LON));
    }

    private void wireRecenterButton() {
        recenterBtn.setOnClickListener(v -> {
            if (!storedPoints.isEmpty()) {
                GeoPoint newest = storedPoints.get(storedPoints.size() - 1);
                mapSurface.getController().animateTo(newest);
                mapSurface.getController().setZoom(15.0);
            } else {
                mapSurface.getController().animateTo(
                        new GeoPoint(HOME_LAT, HOME_LON));
            }
        });
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override protected void onResume()  { super.onResume();  mapSurface.onResume();  }
    @Override protected void onPause()   { super.onPause();   mapSurface.onPause();   }
    @Override protected void onDestroy() { super.onDestroy(); mapSurface.onDetach();  }

    // ── Data loading ──────────────────────────────────────────────────────────

    private void loadPins() {
        pinDetailLabel.setText("Chargement des positions...");

        JsonObjectRequest request = new JsonObjectRequest(
                Request.Method.POST,
                POSITIONS_URL,
                null,
                this::parsePinData,
                error -> {
                    pinDetailLabel.setText("Erreur de connexion au serveur");
                    error.printStackTrace();
                }
        );
        httpClient.add(request);
    }

    private void parsePinData(JSONObject payload) {
        try {
            JSONArray entries = payload.getJSONArray("positions");
            int total = entries.length();

            for (int i = 0; i < total; i++) {
                JSONObject row  = entries.getJSONObject(i);
                double lat      = row.getDouble("latitude");
                double lon      = row.getDouble("longitude");
                String ts       = row.optString("date", "");

                storedPoints.add(new GeoPoint(lat, lon));
                placePin(lat, lon, i + 1, ts);
            }

            mapSurface.invalidate();
            pinCountLabel.setText(total + " pts");
            pinDetailLabel.setText(total == 0
                    ? "Aucune position enregistrée"
                    : total + " position(s) — appuyez sur un marqueur");

            if (!storedPoints.isEmpty()) {
                mapSurface.getController().animateTo(
                        storedPoints.get(storedPoints.size() - 1));
            }

        } catch (JSONException ex) {
            ex.printStackTrace();
            pinDetailLabel.setText("Erreur lecture des données");
        }
    }

    // ── Marker placement ──────────────────────────────────────────────────────

    private void placePin(double lat, double lon, int num, String timestamp) {
        Marker marker = new Marker(mapSurface);
        marker.setPosition(new GeoPoint(lat, lon));
        marker.setTitle("Localisation #" + num);
        marker.setSnippet(timestamp);

        Drawable pinIcon = getResources().getDrawable(
                android.R.drawable.ic_menu_mylocation);
        marker.setIcon(pinIcon);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);

        marker.setOnMarkerClickListener((m, map) -> {
            pinDetailLabel.setText(
                    "Localisation #" + num
                    + "\nLat: " + String.format(Locale.US, "%.5f", lat)
                    + "  Lon: " + String.format(Locale.US, "%.5f", lon)
                    + (timestamp.isEmpty() ? "" : "\n" + timestamp));
            return true;
        });

        mapSurface.getOverlays().add(marker);
    }
}
