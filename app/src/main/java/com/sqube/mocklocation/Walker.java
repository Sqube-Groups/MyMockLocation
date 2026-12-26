package com.sqube.mocklocation;

/** Progress along a trip: moves at a speed, waits at stops, and optionally turns back at the ends. */
final class Walker {
    final Trip trip;
    double travelled;
    boolean returning;
    /** Seconds left to wait at the current stop. */
    double waiting;

    Walker(Trip trip) { this.trip = trip; }

    /** Uses up the given time, which began at this second of the day; true once the end is reached for good. */
    boolean advance(double seconds, double metresPerSecond, boolean loop, double daySecond) {
        double length = trip.length();
        boolean turns = loop && length > 1;
        double fixed = trip.fixedWaits();
        if (turns && fixed >= 0) { // skip whole rounds when resuming after a long time
            double rest = seconds % (2 * (length / metresPerSecond + fixed));
            daySecond += seconds - rest;
            seconds = rest;
        }
        double end = daySecond + seconds;
        while (seconds > 0) {
            if (waiting > 0) {
                double w = Math.min(waiting, seconds);
                waiting -= w;
                seconds -= w;
                continue;
            }
            double target = returning ? 0 : length;
            Trip.Stop stop = trip.nextStop(travelled, returning);
            if (stop != null) target = stop.at;
            double need = Math.abs(target - travelled) / metresPerSecond;
            if (need > seconds) {
                travelled += (returning ? -1 : 1) * seconds * metresPerSecond;
                return false;
            }
            seconds -= need;
            travelled = target;
            if (stop != null) {
                waiting = stop.waitFrom(end - seconds);
            } else if (turns) {
                returning = !returning;
            } else {
                return true;
            }
        }
        return false;
    }

    /** Seconds until arrival, waits included; meaningful when not looping. */
    double secondsLeft(double metresPerSecond, double daySecond) {
        double t = daySecond + waiting, at = travelled;
        for (Trip.Stop s; (s = trip.nextStop(at, false)) != null; at = s.at) {
            t += (s.at - at) / metresPerSecond;
            t += s.waitFrom(t);
        }
        return t + (trip.length() - at) / metresPerSecond - daySecond;
    }

    static double daySecond() { return java.time.LocalTime.now().toSecondOfDay(); }
}
