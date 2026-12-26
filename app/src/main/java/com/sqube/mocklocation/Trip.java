package com.sqube.mocklocation;

import org.json.JSONException;
import org.json.JSONObject;
import org.maplibre.geojson.Point;
import org.maplibre.geojson.utils.PolylineUtils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A path to travel along, measured in metres. Points are {lat, lng}. */
final class Trip {
    final List<double[]> points;
    final boolean onRoads;
    /** Places to wait at along the way, in order. */
    final List<Stop> stops = new ArrayList<>();
    private final double[] at; // distance from the start at each point

    Trip(List<double[]> points, boolean onRoads) {
        this.points = points;
        this.onRoads = onRoads;
        at = new double[points.size()];
        for (int i = 1; i < at.length; i++) {
            double[] a = points.get(i - 1), b = points.get(i);
            at[i] = at[i - 1] + metres(a[0], a[1], b[0], b[1]);
        }
    }

    static final class Stop {
        final double at; // metres from the start
        final double seconds;
        /** Leave at this minute of the day instead of after a fixed wait; -1 if unused. */
        final int leaveAt;

        Stop(double at, double seconds, int leaveAt) {
            this.at = at;
            this.seconds = seconds;
            this.leaveAt = leaveAt;
        }

        /** Wait when arriving at this second of the day. A time that has just passed means no wait. */
        double waitFrom(double daySecond) {
            if (leaveAt < 0) return seconds;
            double d = ((leaveAt * 60 - daySecond) % 86400 + 86400) % 86400;
            return d > 43200 ? 0 : d;
        }
    }

    /** Joins legs end to end. After each leg but the last, waits {minutes, or leave-at minute of day}. */
    static Trip join(List<Trip> legs, List<int[]> waits) {
        List<double[]> all = new ArrayList<>();
        boolean roads = true;
        int[] ends = new int[legs.size()];
        for (int i = 0; i < legs.size(); i++) {
            all.addAll(legs.get(i).points);
            roads &= legs.get(i).onRoads;
            ends[i] = all.size() - 1;
        }
        Trip t = new Trip(all, roads);
        for (int i = 0; i < legs.size() - 1; i++) {
            int[] w = waits.get(i);
            if (w[0] > 0 || w[1] >= 0) t.stops.add(new Stop(t.at[ends[i]], w[0] * 60, w[1]));
        }
        return t;
    }

    /** Next stop strictly ahead in the direction of travel. */
    Stop nextStop(double from, boolean backwards) {
        Stop best = null;
        for (Stop s : stops) {
            if (backwards ? s.at < from && (best == null || s.at > best.at)
                    : s.at > from && (best == null || s.at < best.at)) best = s;
        }
        return best;
    }

    /** Total of the waits, or -1 if any depends on the time of day. */
    double fixedWaits() {
        double sum = 0;
        for (Stop s : stops) {
            if (s.leaveAt >= 0) return -1;
            sum += s.seconds;
        }
        return sum;
    }

    /** {metres from the path, index of the nearest point on it}. */
    double[] nearest(double lat, double lng) {
        double best = Double.MAX_VALUE;
        int at = 0;
        for (int i = 0; i < points.size(); i++) {
            double d = metres(lat, lng, points.get(i)[0], points.get(i)[1]);
            if (d < best) {
                best = d;
                at = i;
            }
        }
        // Long straight pieces have no points in the middle, so check along them too.
        for (int i = 1; i < points.size(); i++) {
            double[] a = points.get(i - 1), b = points.get(i);
            double k = Math.cos(Math.toRadians(lat));
            double x = (b[1] - a[1]) * k, y = b[0] - a[0], q = x * x + y * y;
            if (q == 0) continue;
            double f = Math.max(0, Math.min(1, ((lng - a[1]) * k * x + (lat - a[0]) * y) / q));
            double d = metres(lat, lng, a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f);
            if (d < best - 0.01) {
                best = d;
                at = f < 0.5 ? i - 1 : i;
            }
        }
        return new double[]{best, at};
    }

    double length() { return at[at.length - 1]; }

    /** {lat, lng, bearing} at a distance along the path. */
    double[] locate(double d) {
        int i = 1;
        int lo = 1, hi = at.length - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (at[mid] < d) lo = mid + 1;
            else { i = mid; hi = mid - 1; }
        }
        if (d >= length()) i = at.length - 1;
        double[] a = points.get(i - 1), b = points.get(i);
        double span = at[i] - at[i - 1];
        double f = span <= 0 ? 1 : Math.max(0, Math.min(1, (d - at[i - 1]) / span));
        return new double[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, bearing(a, b)};
    }

    static double bearing(double[] a, double[] b) {
        double y = b[0] - a[0], x = (b[1] - a[1]) * Math.cos(Math.toRadians(a[0]));
        return (Math.toDegrees(Math.atan2(x, y)) + 360) % 360;
    }

    static double metres(double la1, double ln1, double la2, double ln2) {
        double s = Math.sin(Math.toRadians(la2 - la1) / 2), t = Math.sin(Math.toRadians(ln2 - ln1) / 2);
        double h = s * s + Math.cos(Math.toRadians(la1)) * Math.cos(Math.toRadians(la2)) * t * t;
        return 2 * 6371008.8 * Math.asin(Math.min(1, Math.sqrt(h)));
    }

    /** Which roads suit a speed: 0 on foot, 1 bike, 2 car. */
    static int kind(int kmh) { return kmh <= 7 ? 0 : kmh <= 25 ? 1 : 2; }

    /** Road route through the stops, on foot, bike or car roads depending on speed. Blocking. */
    static Trip fetch(List<double[]> stops, int kmh) throws IOException {
        StringBuilder url = new StringBuilder("https://routing.openstreetmap.de/")
                .append(kind(kmh) == 0 ? "routed-foot" : kind(kmh) == 1 ? "routed-bike" : "routed-car")
                .append("/route/v1/driving/");
        for (int i = 0; i < stops.size(); i++) {
            if (i > 0) url.append(';');
            url.append(String.format(Locale.US, "%.6f,%.6f", stops.get(i)[1], stops.get(i)[0]));
        }
        String json = Http.get(url.append("?overview=full&geometries=polyline6").toString());
        try {
            String line = new JSONObject(json).getJSONArray("routes").getJSONObject(0).getString("geometry");
            List<double[]> path = new ArrayList<>();
            path.add(stops.get(0));
            for (Point p : PolylineUtils.decode(line, 6)) path.add(new double[]{p.latitude(), p.longitude()});
            path.add(stops.get(stops.size() - 1)); // finish on the exact point, not the nearest road
            return new Trip(path, true);
        } catch (JSONException e) {
            throw new IOException(e);
        }
    }
}
