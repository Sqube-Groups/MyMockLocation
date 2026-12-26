package com.sqube.mocklocation;

import android.app.AppOpsManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.location.LocationManager;
import android.location.provider.ProviderProperties;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;

import java.util.ArrayList;
import java.util.List;

/**
 * Keeps the chosen point, or a moving one, flowing to every app: through Android's own providers
 * and through Google Play services, which Google Maps and most other apps read.
 * All state is touched on the main thread only.
 */
public class MockService extends Service {
    private static final String TAG = "MockService";
    private static final String STOP = "com.sqube.mocklocation.STOP";
    private static final String PAUSE = "com.sqube.mocklocation.PAUSE";
    private static final String CHANNEL = "active";

    interface Listener {
        void onMockChanged(boolean failed);
        void onMockMoved();
    }

    static Listener listener;
    /** Current mocked position; null when idle. */
    static Place active;
    /** Trip in progress (also while paused); null when standing still. */
    static Trip trip;
    static boolean paused;
    static boolean backAndForth;
    static int speedKmh = 5;
    /** Progress of the trip; null when there is none. */
    static Walker walker;

    private static MockService running;
    private static Trip nextTrip;
    private static double nextElapsed;
    private static float joyHeading, joyStrength;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<String> providers = new ArrayList<>();
    private LocationManager lm;
    private FusedLocationProviderClient google;
    private boolean googleReady;
    private PowerManager.WakeLock wake;
    private long lastTick, lastSaved;
    private int owner;
    private float bearing, speed;

    private final Runnable tick = this::onTick;

    static void start(Context c, Place p) {
        launch(c, p, null, 0);
    }

    /** Travels the path; the name is where it ends. */
    static void startTrip(Context c, Trip t, String name) {
        double[] a = t.points.get(0);
        launch(c, new Place(name, "", a[0], a[1]), t, 0);
    }

    /** Started by a schedule; its id decides whether its end time may stop us. */
    static void startScheduled(Context c, Place p, int schedule) {
        launchScheduled(c, p, null, schedule);
    }

    static void startScheduledTrip(Context c, Trip t, String name, int kmh, boolean loop, double elapsed, int schedule) {
        speedKmh = kmh;
        backAndForth = loop;
        nextElapsed = elapsed;
        double[] a = t.points.get(0);
        launchScheduled(c, new Place(name, "", a[0], a[1]), t, schedule);
    }

    private static void launchScheduled(Context c, Place p, Trip t, int schedule) {
        if (!isAllowed(c)) {
            warn(c);
            return;
        }
        try {
            launch(c, p, t, schedule);
        } catch (IllegalStateException e) { // Android refused a background start
            Log.e(TAG, "Scheduled start refused", e);
            warn(c);
        }
    }

    /** Schedule that set the current location; 0 if it was set by hand or nothing is set. */
    static int owner(Context c) {
        return Place.prefs(c).getInt("owner", 0);
    }

    private static void warn(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("problems", c.getString(R.string.channel_problems),
                NotificationManager.IMPORTANCE_DEFAULT));
        nm.notify(2, new NotificationCompat.Builder(c, "problems").setSmallIcon(R.drawable.ic_place)
                .setContentTitle(c.getString(R.string.schedule_failed))
                .setContentText(c.getString(R.string.schedule_failed_why))
                .setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MapActivity.class),
                        PendingIntent.FLAG_IMMUTABLE)).build());
    }

    private static void launch(Context c, Place p, Trip t, int schedule) {
        nextTrip = t;
        Place.prefs(c).edit().putInt("owner", schedule).apply();
        ContextCompat.startForegroundService(c, new Intent(c, MockService.class)
                .putExtra("owner", schedule).putExtra("name", p.name).putExtra("lat", p.lat).putExtra("lng", p.lng));
    }

    static void stop(Context c) {
        c.stopService(new Intent(c, MockService.class));
    }

    static void togglePause() {
        if (running == null || trip == null) return;
        paused = !paused;
        running.changed();
    }

    static void joystick(float heading, float strength) {
        if (running == null || active == null) return;
        boolean begin = joyStrength == 0 && strength > 0;
        joyHeading = heading;
        joyStrength = strength;
        if (begin) {
            if (trip != null) { // manual control takes over from the trip
                trip = null;
                running.changed();
            }
            running.wakeTick();
        }
    }

    /** Ends the trip but stays at the current position. */
    static void endTrip() {
        if (running == null || trip == null) return;
        trip = null;
        running.changed();
    }

    static boolean isJoystick() { return active != null && joyStrength > 0; }

    static boolean isMoving() {
        return active != null && ((trip != null && !paused) || joyStrength > 0);
    }

    static boolean isAllowed(Context c) {
        AppOpsManager ops = c.getSystemService(AppOpsManager.class);
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_MOCK_LOCATION, Process.myUid(), c.getPackageName())
                == AppOpsManager.MODE_ALLOWED;
    }

    @Override public void onCreate() {
        running = this;
        lm = getSystemService(LocationManager.class);
        wake = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MockLocation:active");
        wake.setReferenceCounted(false);
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, getString(R.string.channel), NotificationManager.IMPORTANCE_LOW));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (PAUSE.equals(action)) {
            togglePause();
            return START_STICKY;
        }
        if (intent != null) {
            active = new Place(intent.getStringExtra("name"), "",
                    intent.getDoubleExtra("lat", 0), intent.getDoubleExtra("lng", 0));
            owner = intent.getIntExtra("owner", 0);
            trip = nextTrip;
            nextTrip = null;
        } else { // restarted by the system after the process was killed: hold the last position
            SharedPreferences prefs = Place.prefs(this);
            active = new Place(prefs.getString("a_name", ""), "",
                    Double.parseDouble(prefs.getString("a_lat", "0")),
                    Double.parseDouble(prefs.getString("a_lng", "0")));
            owner = owner(this);
            trip = null;
        }
        wake.acquire(60_000);
        paused = false;
        walker = trip == null ? null : new Walker(trip);
        if (trip != null && nextElapsed > 1) { // resuming a scheduled trip partway
            walker.advance(nextElapsed, speedKmh / 3.6, backAndForth, Walker.daySecond() - nextElapsed);
            double[] now = trip.locate(walker.travelled);
            active = new Place(active.name, "", now[0], now[1]);
        }
        nextElapsed = 0;
        joyStrength = 0;
        speed = 0;
        save();

        try {
            goForeground();
        } catch (RuntimeException e) {
            Log.e(TAG, "Cannot run in foreground", e);
            fail();
            return START_NOT_STICKY;
        }
        if (providers.isEmpty()) {
            addProviders();
            connectGoogle();
        }
        if (providers.isEmpty() || !push()) {
            fail();
            return START_NOT_STICKY;
        }
        lastTick = SystemClock.elapsedRealtime();
        wakeTick();
        if (listener != null) listener.onMockChanged(false);
        return START_STICKY;
    }

    private void goForeground() {
        int location = Build.VERSION.SDK_INT >= 29 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION : 0;
        if (Build.VERSION.SDK_INT < 34) {
            ServiceCompat.startForeground(this, 1, notification(), location);
            return;
        }
        try {
            ServiceCompat.startForeground(this, 1, notification(),
                    location | ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } catch (SecurityException e) { // the location type is refused when started from the background
            ServiceCompat.startForeground(this, 1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        }
    }

    // ---- Movement --------------------------------------------------------------------------

    private void wakeTick() {
        lastTick = SystemClock.elapsedRealtime();
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, isMoving() ? 500 : 1000);
    }

    private void onTick() {
        wake.acquire(60_000); // renewed every tick, so it expires by itself if we die
        long now = SystemClock.elapsedRealtime();
        double seconds = (now - lastTick) / 1000.0; // real elapsed time keeps the speed exact
        double metres = speedKmh / 3.6 * seconds;
        lastTick = now;

        boolean moved = isMoving(), arrived = false, turned = false;
        speed = 0;
        if (moved && joyStrength > 0) {
            double d = metres * joyStrength, h = Math.toRadians(joyHeading);
            double la = active.lat + Math.toDegrees(d * Math.cos(h) / 6371008.8);
            double ln = active.lng + Math.toDegrees(d * Math.sin(h) / 6371008.8 / Math.cos(Math.toRadians(active.lat)));
            if (Math.abs(la) < 85) active = new Place(active.name, "", la, ((ln + 540) % 360) - 180);
            bearing = (joyHeading + 360) % 360;
            speed = speedKmh / 3.6f * joyStrength;
        } else if (moved) {
            boolean waited = walker.waiting > 0;
            arrived = walker.advance(seconds, speedKmh / 3.6, backAndForth, Walker.daySecond() - seconds);
            speed = walker.waiting > 0 ? 0 : speedKmh / 3.6f;
            turned = waited != walker.waiting > 0;
            double[] p = trip.locate(walker.travelled);
            active = new Place(active.name, "", p[0], p[1]);
            bearing = (float) (walker.returning ? (p[2] + 180) % 360 : p[2]);
        }
        if (arrived) {
            trip = null;
            speed = 0;
        }
        if (!push()) {
            fail();
            return;
        }
        if (arrived || now - lastSaved > 10_000) save();
        if (moved && listener != null) listener.onMockMoved();
        if (arrived || turned) {
            changed(); // also schedules the next tick
            return;
        }
        handler.postDelayed(tick, isMoving() ? 500 : 1000);
    }

    private void changed() {
        getSystemService(NotificationManager.class).notify(1, notification());
        wakeTick();
        if (listener != null) listener.onMockChanged(false);
    }

    static void speedChanged() {
        if (running != null && trip != null) {
            running.getSystemService(NotificationManager.class).notify(1, running.notification());
        }
    }

    private void save() {
        lastSaved = SystemClock.elapsedRealtime();
        Place.prefs(this).edit().putString("a_name", active.name)
                .putString("a_lat", Double.toString(active.lat))
                .putString("a_lng", Double.toString(active.lng)).apply();
    }

    // ---- Output ----------------------------------------------------------------------------

    private void addProviders() {
        List<String> names = new ArrayList<>();
        names.add(LocationManager.GPS_PROVIDER);
        names.add(LocationManager.NETWORK_PROVIDER);
        if (Build.VERSION.SDK_INT >= 31) names.add(LocationManager.FUSED_PROVIDER);
        for (String n : names) {
            try {
                lm.addTestProvider(n, false, false, false, false, true, true, true,
                        ProviderProperties.POWER_USAGE_LOW, ProviderProperties.ACCURACY_FINE);
                lm.setTestProviderEnabled(n, true);
                providers.add(n);
            } catch (SecurityException | IllegalArgumentException e) {
                Log.w(TAG, "Provider unavailable: " + n, e);
            }
        }
    }

    private void connectGoogle() {
        try {
            google = LocationServices.getFusedLocationProviderClient(this);
            google.setMockMode(true)
                    .addOnSuccessListener(v -> {
                        googleReady = running == this;
                        Log.i(TAG, "Google location override on");
                    })
                    .addOnFailureListener(e -> Log.w(TAG, "No Google location override", e));
        } catch (SecurityException e) {
            Log.w(TAG, "No Google location override", e);
        }
    }

    private Location location(String provider) {
        Location l = new Location(provider);
        l.setLatitude(active.lat);
        l.setLongitude(active.lng);
        l.setAltitude(0);
        l.setAccuracy(3f);
        l.setSpeed(speed);
        l.setBearing(bearing);
        l.setTime(System.currentTimeMillis());
        l.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
        return l;
    }

    private boolean push() {
        try {
            for (String n : providers) lm.setTestProviderLocation(n, location(n));
            if (googleReady) google.setMockLocation(location("fused"));
            return true;
        } catch (SecurityException | IllegalArgumentException e) {
            Log.e(TAG, "Mock update rejected", e);
            return false;
        }
    }

    private void fail() {
        handler.removeCallbacks(tick);
        active = null;
        trip = null;
        if (listener != null) listener.onMockChanged(true);
        else if (owner != 0) warn(this);
        stopSelf();
    }

    private Notification notification() {
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MapActivity.class), PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_place)
                .setContentTitle(trip == null ? getString(R.string.notif_title)
                        : paused ? getString(R.string.notif_paused)
                        : walker.waiting > 0 ? getString(R.string.notif_waiting) : getString(R.string.notif_moving, speedKmh))
                .setContentText(active.name)
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE);
        if (trip != null) b.addAction(0, getString(paused ? R.string.resume : R.string.pause), action(PAUSE, 2));
        return b.addAction(0, getString(R.string.stop), action(STOP, 1)).build();
    }

    private PendingIntent action(String name, int code) {
        return PendingIntent.getService(this, code,
                new Intent(this, MockService.class).setAction(name), PendingIntent.FLAG_IMMUTABLE);
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(tick);
        running = null;
        if (owner(this) == owner) Place.prefs(this).edit().putInt("owner", 0).apply();
        if (google != null) {
            try {
                google.setMockMode(false);
            } catch (SecurityException e) {
                Log.w(TAG, "Could not end Google override", e);
            }
        }
        for (String n : providers) {
            try {
                lm.removeTestProvider(n);
            } catch (SecurityException | IllegalArgumentException e) {
                Log.w(TAG, "Could not remove " + n, e);
            }
        }
        if (wake.isHeld()) wake.release();
        boolean was = active != null;
        active = null;
        trip = null;
        joyStrength = 0;
        if (was && listener != null) listener.onMockChanged(false);
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
