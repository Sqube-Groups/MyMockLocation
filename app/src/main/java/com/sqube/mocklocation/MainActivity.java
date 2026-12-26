package com.sqube.mocklocation;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.RemoteException;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

public class MainActivity extends AppCompatActivity {

    private LocationManager locationManager;
    private EditText etLatitude, etLongitude;
    private Button btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etLatitude = findViewById(R.id.et_latitude);
        etLongitude = findViewById(R.id.et_longitude);
        btnSave = findViewById(R.id.btn_save);

        // Request location permissions
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    1);
        }

        btnSave.setOnClickListener(v -> saveMockLocation());

        // Set up LocationManager test provider
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        setupTestProvider();
    }

    private void setupTestProvider() {
        // Register this app as a test mock location provider
        // MOCK_LOCATION permission will be granted when user enables in Dev options
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.MOCK_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            // Will be granted after user enables in Developer options
            return;
        }
        
        // Add test GPS provider
        locationManager.addTestProvider("gps", false, false, false, false);
        
        // Enable test provider so other apps can receive mock locations
        locationManager.setTestProviderEnabled("gps", true);
    }

    private void saveMockLocation() {
        String latStr = etLatitude.getText().toString();
        String lngStr = etLongitude.getText().toString();

        if (latStr.isEmpty() || lngStr.isEmpty()) {
            Toast.makeText(this, "Enter coordinates", Toast.LENGTH_SHORT).show();
            return;
        }

        double lat = Double.parseDouble(latStr);
        double lng = Double.parseDouble(lngStr);

        // Save to content provider (this creates the history entry that makes app appear in Dev options)
        try {
            getContentResolver().insert(
                Uri.parse("content://com.sqube.mocklocation.journal"),
                new android.content.ContentValues() {{
                    put("latitude", lat);
                    put("longitude", lng);
                }}
            );
            Toast.makeText(this, "Saved: " + lat + ", " + lng, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e("MainActivity", "Save failed", e);
            Toast.makeText(this, "Save failed", Toast.LENGTH_SHORT).show();
        }
    }

    // Handle "Real GPS" button click
    public void onRealGpsClicked(View view) {
        // Logic to switch to real GPS mode
        Toast.makeText(this, "Real GPS mode", Toast.LENGTH_SHORT).show();
    }

    // Handle "Mock Location" button click
    public void onMockLocationClicked(View view) {
        // Logic to enable mock location mode
        Toast.makeText(this, "Mock Location mode", Toast.LENGTH_SHORT).show();
    }
}