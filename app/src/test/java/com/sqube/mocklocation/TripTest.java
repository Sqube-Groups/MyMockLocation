package com.sqube.mocklocation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class TripTest {
    private static final List<double[]> STOPS = Arrays.asList(
            new double[]{12.305163, 76.655175}, new double[]{12.3150, 76.6450});

    private static void checkSteps(Trip t) {
        double step = 40 / 3.6 * 0.5; // 40 km/h, twice a second
        double[] prev = t.locate(0);
        for (double d = step; d < t.length(); d += step) {
            double[] now = t.locate(d);
            assertTrue(Trip.metres(prev[0], prev[1], now[0], now[1]) <= step + 0.01); // never jumps ahead
            prev = now;
        }
        double[] end = t.locate(t.length() + 5);
        assertEquals(12.3150, end[0], 1e-9);
        assertEquals(76.6450, end[1], 1e-9);
    }

    @Test public void straightLineKeepsSpeed() {
        Trip t = new Trip(STOPS, false);
        checkSteps(t);
        double[] a = t.locate(0), b = t.locate(100);
        assertEquals(100, Trip.metres(a[0], a[1], b[0], b[1]), 0.01);
    }

    @Test public void repeatedPointsAreHarmless() {
        Trip t = new Trip(Arrays.asList(STOPS.get(0), STOPS.get(0), STOPS.get(1), STOPS.get(1)), false);
        checkSteps(t);
        assertEquals(STOPS.get(0)[0], t.locate(0)[0], 1e-9);
    }

    @Test public void bearings() {
        assertEquals(0, Trip.bearing(new double[]{10, 10}, new double[]{11, 10}), 1e-6);
        assertEquals(90, Trip.bearing(new double[]{10, 10}, new double[]{10, 11}), 1e-6);
        assertEquals(270, Trip.bearing(new double[]{10, 10}, new double[]{10, 9}), 1e-6);
    }

    @Test public void coordinates() {
        assertNotNull(Place.parse("12.97, 77.59"));
        assertNotNull(Place.parse("-33.86 151.2"));
        assertNull(Place.parse("99.0, 10.0"));
        assertNull(Place.parse("Mysore Palace"));
    }

    /** 1000 m + 1000 m with a 2 minute wait between, at 10 m/s: 100 s, 120 s, 100 s. */
    private static Walker twoLegs() {
        double step = Math.toDegrees(1000 / 6371008.8);
        List<double[]> a = Arrays.asList(new double[]{0, 0}, new double[]{step, 0});
        List<double[]> b = Arrays.asList(new double[]{step, 0}, new double[]{2 * step, 0});
        return new Walker(Trip.join(Arrays.asList(new Trip(a, false), new Trip(b, false)), Arrays.asList(new int[]{2, -1}, new int[]{0, -1})));
    }

    @Test public void waitsAtStops() {
        Walker w = twoLegs();
        assertEquals(320, w.secondsLeft(10, 0), 0.01);
        int moving = 0, waiting = 0;
        boolean done = false;
        for (int i = 0; i < 1000 && !done; i++) { // half-second ticks, like the service
            done = w.advance(0.5, 10, false, 0);
            if (w.waiting > 0) waiting++;
            else moving++;
        }
        assertTrue(done);
        assertEquals(120, waiting / 2.0, 1);
        assertEquals(200, moving / 2.0, 1.5);
        assertEquals(2000, w.travelled, 0.01);
    }

    @Test public void oneBigStepEqualsManySmallOnes() {
        for (boolean loop : new boolean[]{false, true}) {
            Walker small = twoLegs(), big = twoLegs();
            for (int i = 0; i < 900; i++) small.advance(0.5, 10, loop, 0); // 450 s
            big.advance(450, 10, loop, 0);
            assertEquals(small.travelled, big.travelled, 0.1);
            assertEquals(small.waiting, big.waiting, 0.1);
        }
        Walker later = twoLegs();
        later.advance(640 * 1000 + 50, 10, true, 0); // a thousand rounds and 50 s
        assertEquals(500, later.travelled, 0.5);
    }

    @Test public void loopWaitsOnTheWayBackToo() {
        Walker w = twoLegs();
        w.advance(320 + 100 + 60, 10, true, 0);
        assertTrue(w.returning);
        assertEquals(1000, w.travelled, 0.01);
        assertEquals(60, w.waiting, 0.01);
    }

    @Test public void leavesAtTheChosenTime() {
        double step = Math.toDegrees(1000 / 6371008.8);
        List<double[]> a = Arrays.asList(new double[]{0, 0}, new double[]{step, 0});
        List<double[]> b = Arrays.asList(new double[]{step, 0}, new double[]{2 * step, 0});
        Trip t = Trip.join(Arrays.asList(new Trip(a, false), new Trip(b, false)),
                Arrays.asList(new int[]{0, 10 * 60 + 30}, new int[]{0, -1})); // leave at 10:30
        double start = 10 * 3600; // 10:00:00, arrives 10:01:40
        Walker w = new Walker(t);
        assertEquals(1800 + 100, w.secondsLeft(10, start), 0.01);
        w.advance(1799, 10, false, start);
        assertEquals(1000, w.travelled, 0.01);
        w.advance(11, 10, false, start + 1799);
        assertEquals(1100, w.travelled, 0.01);

        Walker late = new Walker(t); // 10:30 has already passed: carry on
        late.advance(150, 10, false, 11 * 3600);
        assertEquals(1500, late.travelled, 0.01);
    }

    @Test public void nearestFindsTheRightPart() {
        Trip t = new Trip(Arrays.asList(new double[]{0, 0}, new double[]{0, 0.01}, new double[]{0.01, 0.01}), false);
        assertEquals(0, t.nearest(0, 0.004)[0], 0.5); // on a long straight, away from any point
        assertEquals(1, t.nearest(0.001, 0.0101)[1], 0);
    }

    /** Live check of the routing service; run with -Dlive=true. */
    @Test public void roadRoutes() throws Exception {
        org.junit.Assume.assumeTrue(Boolean.getBoolean("live"));
        for (int kmh : new int[]{5, 20, 40}) {
            Trip t = Trip.fetch(STOPS, kmh);
            System.out.println(kmh + " km/h: " + t.points.size() + " points, " + Math.round(t.length()) + " m");
            assertTrue(t.points.size() > 10 && t.length() > 1400 && t.length() < 6000);
            checkSteps(t);
        }
    }
}
