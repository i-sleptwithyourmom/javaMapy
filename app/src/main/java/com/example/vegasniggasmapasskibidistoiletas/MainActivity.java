package com.example.vegasniggasmapasskibidistoiletas;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.provider.MediaStore;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.navigationrail.NavigationRailView;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.OutputStream;

public class MainActivity extends AppCompatActivity implements LocationListener {

    private SwipeRefreshLayout swipeRefreshLayout;
    private TextView bestProvider, longitude, latitude, archivalData, textNetwork, textGps;
    private MapView map;
    private Marker marker;
    private LocationManager locationManager;
    private Location lastLocation;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        if (result.containsValue(true)) {
                            startLocationUpdates();
                        } else {
                            toast("Brak zgody na lokalizację");
                        }
                    });

    private final ActivityResultLauncher<String> storagePermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (granted) saveMapImage();
                        else toast("Brak zgody na zapis");
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Configuration.getInstance().load(getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
        Configuration.getInstance().setUserAgentValue(getPackageName());
        setContentView(R.layout.activity_main);

        bestProvider = findViewById(R.id.bestProvider);
        longitude = findViewById(R.id.longitude);
        latitude = findViewById(R.id.latitude);
        archivalData = findViewById(R.id.archival_data);
        textNetwork = findViewById(R.id.text_network);
        textGps = findViewById(R.id.text_gps);
        swipeRefreshLayout = findViewById(R.id.refreshLayout);
        map = findViewById(R.id.osm);
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        setupMap();
        setupMenus();

        swipeRefreshLayout.setColorSchemeColors(Color.YELLOW);
        swipeRefreshLayout.setOnRefreshListener(() -> {
            updateStatus();
            swipeRefreshLayout.setRefreshing(false);
        });

        if (!hasLocationPermission()) {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupMap() {
        map.setTileSource(new XYTileSource(
                "CyclOSM", 0, 20, 256, ".png",
                new String[]{
                        "https://a.tile-cyclosm.openstreetmap.fr/cyclosm/",
                        "https://b.tile-cyclosm.openstreetmap.fr/cyclosm/",
                        "https://c.tile-cyclosm.openstreetmap.fr/cyclosm/"
                },
                "© OpenStreetMap contributors, CyclOSM"));
        map.setMultiTouchControls(true);
        map.getController().setZoom(12.0);

        marker = new Marker(map);
        Drawable drawable = getResources().getDrawable(R.drawable.marker, null);
        Bitmap bitmap = Bitmap.createScaledBitmap(
                ((BitmapDrawable) drawable).getBitmap(), 70, 70, true);
        marker.setIcon(new BitmapDrawable(getResources(), bitmap));
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);

        View.OnTouchListener blockRefresh = (v, event) -> {
            int action = event.getAction();
            swipeRefreshLayout.setEnabled(action == MotionEvent.ACTION_UP
                    || action == MotionEvent.ACTION_CANCEL);
            return false;
        };
        map.setOnTouchListener(blockRefresh);
        findViewById(R.id.archival_scroll).setOnTouchListener(blockRefresh);
    }

    private void setupMenus() {
        NavigationRailView rail = findViewById(R.id.navigationRail);
        rail.setOnItemSelectedListener(item -> handleMenu(item.getItemId()));

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.inflateMenu(R.menu.menu);
        toolbar.setOnMenuItemClickListener(item -> handleMenu(item.getItemId()));
    }

    private boolean handleMenu(int id) {
        if (id == R.id.action_sms) sendSms();
        else if (id == R.id.action_save) saveMapImage();
        else if (id == R.id.action_share) shareResults();
        else if (id == R.id.action_weather) openWeather();
        else return false;
        return true;
    }

    private String coordinatesText() {
        return "Latitude: " + lastLocation.getLatitude()
                + ", Longitude: " + lastLocation.getLongitude();
    }

    private boolean noLocation() {
        if (lastLocation == null) {
            toast("Poczekaj na pierwszy odczyt GPS");
            return true;
        }
        return false;
    }

    private void sendSms() {
        if (noLocation()) return;
        Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"));
        intent.putExtra("sms_body", coordinatesText());
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            toast("Brak aplikacji do SMS");
        }
    }

    private void saveMapImage() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                && ActivityCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            return;
        }

        Bitmap bitmap = Bitmap.createBitmap(map.getWidth(), map.getHeight(), Bitmap.Config.ARGB_8888);
        map.draw(new Canvas(bitmap));

        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, "mapa_" + System.currentTimeMillis() + ".png");
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures");
        }

        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (uri == null) {
            toast("Nie udało się zapisać");
            return;
        }
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
            toast("Zapisano mapę w Pictures");
        } catch (Exception e) {
            toast("Błąd zapisu: " + e.getMessage());
        }
    }

    private void shareResults() {
        if (noLocation()) return;
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, coordinatesText());
        startActivity(Intent.createChooser(intent, "Udostępnij wyniki"));
    }

    private void openWeather() {
        if (noLocation()) return;
        Intent intent = new Intent(this, MyWeather.class);
        intent.putExtra("lat", lastLocation.getLatitude());
        intent.putExtra("lon", lastLocation.getLongitude());
        startActivity(intent);
    }

    private void updateStatus() {
        boolean gps = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        textGps.setText(gps ? "GPS ON" : "GPS OFF");
        textGps.setTextColor(gps ? Color.GREEN : Color.RED);

        boolean internet = isNetworkAvailable();
        textNetwork.setText(internet ? "Internet ON" : "Internet OFF");
        textNetwork.setTextColor(internet ? Color.GREEN : Color.RED);
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private boolean hasLocationPermission() {
        return ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    private void startLocationUpdates() {
        if (!hasLocationPermission()) return;
        Criteria criteria = new Criteria();
        criteria.setAccuracy(Criteria.ACCURACY_FINE);
        String provider = locationManager.getBestProvider(criteria, true);
        bestProvider.setText(String.format("Best provider: %s", provider));
        if (provider != null) {
            locationManager.requestLocationUpdates(provider, 1000L, 1f, this);
        }
    }

    @Override
    public void onLocationChanged(@NonNull Location location) {
        lastLocation = location;
        GeoPoint point = new GeoPoint(location.getLatitude(), location.getLongitude());
        map.getController().setCenter(point);
        marker.setPosition(point);
        if (!map.getOverlays().contains(marker)) map.getOverlays().add(marker);
        map.invalidate();

        latitude.setText(String.format("Latitude: %s", location.getLatitude()));
        longitude.setText(String.format("Longitude: %s", location.getLongitude()));
        archivalData.append(String.format("\n%s   :   %s", location.getLatitude(), location.getLongitude()));
    }

    @Override
    public void onProviderEnabled(@NonNull String provider) {
        updateStatus();
    }

    @Override
    public void onProviderDisabled(@NonNull String provider) {
        updateStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        map.onResume();
        updateStatus();
        startLocationUpdates();
    }

    @Override
    protected void onPause() {
        super.onPause();
        map.onPause();
        locationManager.removeUpdates(this);
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }
}