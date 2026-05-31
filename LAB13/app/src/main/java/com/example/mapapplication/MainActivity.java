package com.example.mapapplication;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.android.volley.AuthFailureError;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.StringRequest;
import com.android.volley.toolbox.Volley;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * GpsTrackerActivity — entry point of the GPS Tracker app.
 * Acquires device location, displays live coordinates on screen,
 * and forwards each fix to the remote backend via HTTP POST.
 */
public class MainActivity extends AppCompatActivity {

    // ── UI components ─────────────────────────────────────────────────────────
    private Button    openMapBtn;
    private TextView  statusLabel, latLabel, lonLabel, altLabel, precisionLabel, uploadCounter;
    private View      signalDot;
    private ImageView gpsIcon;

    // ── Location components ───────────────────────────────────────────────────
    private LocationManager locManager;
    private double latitude, longitude, altitude;
    private float  precision;

    // ── Networking ────────────────────────────────────────────────────────────
    private RequestQueue networkQueue;
    private static final String BACKEND_URL =
            "http://10.0.2.2/map_project/createPosition.php";

    // ── State tracking ────────────────────────────────────────────────────────
    private int uploadedFixes = 0;
    private static final int LOCATION_PERM_CODE = 101;

    // ─────────────────────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        tintIcons();
        wireButtons();

        networkQueue = Volley.newRequestQueue(getApplicationContext());
        locManager   = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        verifyLocationPermission();
    }

    // ── View initialisation ───────────────────────────────────────────────────

    private void initViews() {
        openMapBtn      = findViewById(R.id.btnMap);
        statusLabel     = findViewById(R.id.txtStatus);
        latLabel        = findViewById(R.id.txtLat);
        lonLabel        = findViewById(R.id.txtLon);
        altLabel        = findViewById(R.id.txtAlt);
        precisionLabel  = findViewById(R.id.txtAccuracy);
        uploadCounter   = findViewById(R.id.txtSentCount);
        signalDot       = findViewById(R.id.statusDot);
        gpsIcon         = findViewById(R.id.iconGps);
    }

    private void tintIcons() {
        gpsIcon.setColorFilter(0xFF00D4FF, android.graphics.PorterDuff.Mode.SRC_IN);
    }

    private void wireButtons() {
        openMapBtn.setOnClickListener(v -> {
            scaleClick(v);
            startActivity(new Intent(this, GoogleMapActivity.class));
        });
    }

    /** Lightweight press-feedback animation. */
    private void scaleClick(View target) {
        ObjectAnimator ax = ObjectAnimator.ofFloat(target, "scaleX", 1f, 0.94f, 1f);
        ObjectAnimator ay = ObjectAnimator.ofFloat(target, "scaleY", 1f, 0.94f, 1f);
        ax.setDuration(140);
        ay.setDuration(140);
        ax.start();
        ay.start();
    }

    // ── Runtime permissions ───────────────────────────────────────────────────

    private void verifyLocationPermission() {
        boolean granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;

        if (granted) {
            beginTracking();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    }, LOCATION_PERM_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code,
            @NonNull String[] perms, @NonNull int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == LOCATION_PERM_CODE
                && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED) {
            beginTracking();
        } else {
            showIdleStatus("Permission refusée");
        }
    }

    // ── Location tracking ─────────────────────────────────────────────────────

    private void beginTracking() {
        if (ActivityCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) return;

        showIdleStatus("Acquisition du signal GPS...");

        locManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                30_000L, 50f, gpsListener);
    }

    private final LocationListener gpsListener = new LocationListener() {
        @Override
        public void onLocationChanged(@NonNull Location fix) {
            latitude   = fix.getLatitude();
            longitude  = fix.getLongitude();
            altitude   = fix.getAltitude();
            precision  = fix.getAccuracy();
            refreshDisplay();
            uploadFix(latitude, longitude);
        }

        @Override public void onProviderEnabled(@NonNull String p)  { showActiveStatus(); }
        @Override public void onProviderDisabled(@NonNull String p) { showIdleStatus("GPS désactivé"); }
        @Override public void onStatusChanged(String p, int s, Bundle e) { /* unused */ }
    };

    // ── Display helpers ───────────────────────────────────────────────────────

    private void refreshDisplay() {
        latLabel.setText(String.format(Locale.US, "%.5f", latitude));
        lonLabel.setText(String.format(Locale.US, "%.5f", longitude));
        altLabel.setText(String.format(Locale.US, "%.1f m", altitude));
        precisionLabel.setText(String.format(Locale.US, "±%.0fm", precision));
        showActiveStatus();
        flashIn(latLabel);
        flashIn(lonLabel);
    }

    private void showActiveStatus() {
        statusLabel.setText("Signal GPS actif");
        statusLabel.setTextColor(0xFF00D4FF);
    }

    private void showIdleStatus(String text) {
        statusLabel.setText(text);
        statusLabel.setTextColor(0xFF6B7FA3);
    }

    private void flashIn(View v) {
        ObjectAnimator anim = ObjectAnimator.ofFloat(v, "alpha", 0.25f, 1f);
        anim.setDuration(380);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.start();
    }

    // ── Backend upload ────────────────────────────────────────────────────────

    private void uploadFix(final double lat, final double lon) {
        StringRequest req = new StringRequest(
                Request.Method.POST, BACKEND_URL,
                result -> {
                    uploadedFixes++;
                    uploadCounter.setText(uploadedFixes + " position(s) envoyée(s)");
                },
                err -> Toast.makeText(this,
                        "Erreur réseau", Toast.LENGTH_SHORT).show()
        ) {
            @Override
            protected Map<String, String> getParams() throws AuthFailureError {
                Map<String, String> body = new HashMap<>();
                SimpleDateFormat fmt =
                        new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
                body.put("latitude",  String.valueOf(lat));
                body.put("longitude", String.valueOf(lon));
                body.put("date",      fmt.format(new Date()));
                body.put("imei",      Settings.Secure.getString(
                        getContentResolver(), Settings.Secure.ANDROID_ID));
                return body;
            }
        };
        networkQueue.add(req);
    }
}
