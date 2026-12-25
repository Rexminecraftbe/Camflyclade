package de.elia.cameraplugin.session;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** How far flying has carried a camera from its body, {@link CameraData#noteStep}. */
class FlownFromBodyTest {

    /** The most it is on a way from distance to distance from the body, without the jumps in between. */
    private static double farthest(double[]... flights) {
        double flown = 0.0;
        double farthest = 0.0;
        for (double[] flight : flights) {
            for (int i = 1; i < flight.length; i++) {
                flown = CameraData.flownFromBody(flown, flight[i - 1], flight[i]);
                farthest = Math.max(farthest, flown);
            }
        }
        return farthest;
    }

    @Test
    void aJumpAddsNothing() {
        assertEquals(30.0, farthest(new double[] {0, 10, 30, 20}));
        assertEquals(4.0, farthest(new double[] {500, 502, 504}));
        assertEquals(30.0, farthest(new double[] {0, 30}, new double[] {5, 12}));
    }

    @Test
    void norDoesTheWayBackFromThereTakeAnythingOff() {
        assertEquals(300.0, farthest(new double[] {500, 250, 0, 300}));
        assertEquals(300.0, farthest(new double[] {500, 400}, new double[] {0, 300}));
    }
}
