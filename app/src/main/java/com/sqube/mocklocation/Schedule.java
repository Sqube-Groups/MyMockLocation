package com.sqube.mocklocation;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import org.maplibre.geojson.Point;
import org.maplibre.geojson.utils.PolylineUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** "Put me at this place from this time to that time." Times are minutes after midnight, local time. */
final class Schedule {
    static final String START = "com.sqube.mocklocation.SCHEDULE_START";
    static final String END = "com.sqube.mocklocation.SCHEDULE_END";

    int id;
    String name = "";
    double lat, lng;
    /** Set for a scheduled trip, which ends at the place above; null to simply be there. */
    Trip path;
    String startName = "";
    int kmh = 40;
    boolean roads = true, loop;
    int from;
    /** End time, or -1 to stay until stopped by hand. */
    int to = -1;
    /** Repeat days, bit 0 is Monday; 0 means just once. */
    int days;
    boolean on = true;
    /** Start moment of a one-time schedule. */
    long once;

    // ---- Time ------------------------------------------------------------------------------

    private boolean repeatsOn(LocalDate d) {
        return (days & 1 << d.getDayOfWeek().getValue() - 1) != 0;
    }

    private static long at(LocalDate d, int minute, ZoneId z) {
        return d.atTime(minute / 60, minute % 60).atZone(z).toInstant().toEpochMilli();
    }

    /** When a run beginning at this moment ends; -1 if it has no end. An earlier end time means next day. */
    long endOf(long start, ZoneId z) {
        if (to < 0) return -1;
        LocalDate d = Instant.ofEpochMilli(start).atZone(z).toLocalDate();
        return at(to <= from ? d.plusDays(1) : d, to, z);
    }

    /** Next start strictly after now, or -1. */
    long nextStart(long now, ZoneId z) {
        if (days == 0) return once > now ? once : -1;
        LocalDate today = Instant.ofEpochMilli(now).atZone(z).toLocalDate();
        for (int i = 0; i <= 7; i++) {
            LocalDate d = today.plusDays(i);
            if (repeatsOn(d) && at(d, from, z) > now) return at(d, from, z);
        }
        return -1;
    }

    /** Start of the run that covers now, or -1. */
    long runningStart(long now, ZoneId z) {
        if (days == 0) return once > 0 && once <= now && endOf(once, z) > now ? once : -1;
        LocalDate today = Instant.ofEpochMilli(now).atZone(z).toLocalDate();
        for (int i = 0; i <= 1; i++) {
            LocalDate d = today.minusDays(i);
            long s = at(d, from, z);
            if (repeatsOn(d) && s <= now && endOf(s, z) > now) return s;
        }
        return -1;
    }

    /** Fixes the date of a one-time schedule: the run covering now if there is one, else the next. */
    void pickDate(long now, ZoneId z) {
        if (days != 0) return;
        LocalDate today = Instant.ofEpochMilli(now).atZone(z).toLocalDate();
        for (int i = -1; i <= 1; i++) {
            once = at(today.plusDays(i), from, z);
            if (once > now || endOf(once, z) > now) return;
        }
    }

    // ---- Storage ---------------------------------------------------------------------------

    static List<Schedule> load(Context c) {
        List<Schedule> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(Place.prefs(c).getString("schedules", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Schedule s = new Schedule();
                s.id = o.getInt("id");
                s.name = o.getString("n");
                s.lat = o.getDouble("a");
                s.lng = o.getDouble("o");
                s.from = o.getInt("f");
                s.to = o.getInt("t");
                s.days = o.getInt("d");
                s.on = o.getBoolean("on");
                s.once = o.getLong("once");
                if (o.has("path") && o.has("ws")) {
                    List<double[]> line = new ArrayList<>();
                    for (Point p : PolylineUtils.decode(o.getString("path"), 6)) {
                        line.add(new double[]{p.latitude(), p.longitude()});
                    }
                    s.path = new Trip(line, o.getBoolean("r"));
                    JSONArray w = o.getJSONArray("ws");
                    for (int k = 0; k < w.length(); k += 3) {
                        s.path.stops.add(new Trip.Stop(w.getDouble(k), w.getDouble(k + 1), w.getInt(k + 2)));
                    }
                    s.startName = o.getString("sn");
                    s.kmh = o.getInt("k");
                    s.roads = o.getBoolean("r");
                    s.loop = o.getBoolean("l");
                }
                out.add(s);
            }
        } catch (JSONException e) {
            out.clear();
        }
        return out;
    }

    private static void store(Context c, List<Schedule> list) {
        JSONArray a = new JSONArray();
        try {
            for (Schedule s : list) {
                JSONObject o = new JSONObject();
                if (s.path != null) {
                    List<Point> line = new ArrayList<>(s.path.points.size());
                    JSONArray w = new JSONArray();
                    for (Trip.Stop x : s.path.stops) w.put(x.at).put(x.seconds).put(x.leaveAt);
                    o.put("ws", w);
                    for (double[] p : s.path.points) line.add(Point.fromLngLat(p[1], p[0]));
                    o.put("path", PolylineUtils.encode(line, 6)).put("sn", s.startName)
                            .put("k", s.kmh).put("r", s.roads).put("l", s.loop);
                }
                a.put(o.put("id", s.id).put("n", s.name).put("a", s.lat).put("o", s.lng)
                        .put("f", s.from).put("t", s.to).put("d", s.days).put("on", s.on).put("once", s.once));
            }
        } catch (JSONException e) {
            return;
        }
        Place.prefs(c).edit().putString("schedules", a.toString()).apply();
    }

    private static Schedule find(List<Schedule> list, int id) {
        for (Schedule s : list) if (s.id == id) return s;
        return null;
    }

    // ---- Changes made by the user (app in front) -------------------------------------------

    /** Adds or replaces, and starts right away if its time is already running. */
    static void save(Context c, Schedule s) {
        long now = System.currentTimeMillis();
        ZoneId z = ZoneId.systemDefault();
        List<Schedule> list = load(c);
        if (s.id == 0) {
            for (Schedule x : list) s.id = Math.max(s.id, x.id);
            s.id++;
            list.add(s);
        } else {
            for (int i = 0; i < list.size(); i++) if (list.get(i).id == s.id) list.set(i, s);
        }
        if (s.on) s.pickDate(now, z);
        store(c, list);
        if (s.on && s.runningStart(now, z) >= 0) run(c, s, s.runningStart(now, z));
        else if (MockService.owner(c) == s.id) MockService.stop(c);
        arm(c);
    }

    static void delete(Context c, Schedule s) {
        cancel(c, s.id);
        List<Schedule> list = load(c);
        list.removeIf(x -> x.id == s.id);
        store(c, list);
        if (MockService.owner(c) == s.id) MockService.stop(c);
    }

    // ---- Alarms ----------------------------------------------------------------------------

    private static PendingIntent intent(Context c, String action, int id) {
        return PendingIntent.getBroadcast(c, id, new Intent(c, ScheduleReceiver.class).setAction(action)
                .putExtra("id", id), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static void cancel(Context c, int id) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.cancel(intent(c, START, id));
        am.cancel(intent(c, END, id));
    }

    /** Sets the next start and end alarm of every schedule. */
    static void arm(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        long now = System.currentTimeMillis();
        ZoneId z = ZoneId.systemDefault();
        for (Schedule s : load(c)) {
            cancel(c, s.id);
            if (!s.on) continue;
            long next = s.nextStart(now, z), running = s.runningStart(now, z);
            if (next > 0) set(am, next, intent(c, START, s.id));
            long end = running >= 0 ? s.endOf(running, z) : next > 0 ? s.endOf(next, z) : -1;
            if (end > now) set(am, end, intent(c, END, s.id));
        }
    }

    private static void set(AlarmManager am, long when, PendingIntent p) {
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, p);
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, p);
        }
    }

    static void onAlarm(Context c, String action, int id) {
        List<Schedule> list = load(c);
        Schedule s = find(list, id);
        if (s == null || !s.on) return;
        if (START.equals(action)) {
            run(c, s, System.currentTimeMillis());
            if (s.days == 0 && s.to < 0) s.on = false;
        } else {
            // Leave it alone if the user has since chosen another place by hand.
            if (MockService.owner(c) == id) MockService.stop(c);
            if (s.days == 0) s.on = false;
        }
        store(c, list);
        arm(c);
    }

    /** After a reboot, update or clock change: resume or begin whatever should be running now. */
    static void catchUp(Context c) {
        long now = System.currentTimeMillis();
        ZoneId z = ZoneId.systemDefault();
        List<Schedule> list = load(c);
        for (Schedule s : list) {
            if (!s.on) continue;
            long running = s.runningStart(now, z);
            boolean interrupted = MockService.active == null && MockService.owner(c) == s.id;
            if (running >= 0 && (interrupted || Place.prefs(c).getLong("ran_" + s.id, 0) < running)) {
                run(c, s, running);
            } else if (s.days == 0 && s.once <= now && running < 0) {
                s.on = false; // its time passed while the phone was off
            }
        }
        store(c, list);
        arm(c);
    }

    private static void run(Context c, Schedule s, long start) {
        Place.prefs(c).edit().putLong("ran_" + s.id, start).apply();
        Place to = new Place(s.name, "", s.lat, s.lng);
        if (s.path == null) {
            MockService.startScheduled(c, to, s.id);
        } else { // when resuming, continue from where the trip should be by now
            double elapsed = Math.max(0, System.currentTimeMillis() - start) / 1000.0;
            MockService.startScheduledTrip(c, s.path, s.name, s.kmh, s.loop, elapsed, s.id);
        }
    }
}
