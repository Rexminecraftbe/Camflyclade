package de.elia.cameraplugin.tour;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@link TourFollowing}: how fast the camera of a guest is sent after the guide. */
class TourFollowingTest {

    private static final Vector STEP = new Vector(1.0, 0.0, 0.0);
    private static final Vector GAP = new Vector(0.0, 0.0, 2.0);

    @Test
    void cameraGoesTheStepOfTheGuideAndClosesTheGap() {
        assertEquals(new Vector(1.0, 0.0, 0.6), TourFollowing.speed(STEP, GAP, false));
    }

    @Test
    void cameraNobodyHearsOfGoesTheStepsAlone() {
        assertEquals(STEP, TourFollowing.speed(STEP, GAP, true));
        // The guide stands still: so does it, whatever gap the server sees.
        assertEquals(new Vector(), TourFollowing.speed(new Vector(), GAP, true));
    }

    @Test
    void cameraIsSentNoFasterThanTheLimit() {
        assertEquals(8.0, TourFollowing.speed(new Vector(30.0, 0.0, 0.0), GAP, false).length(), 1e-9);
        assertEquals(8.0, TourFollowing.speed(new Vector(30.0, 0.0, 0.0), GAP, true).length(), 1e-9);
    }

    @Test
    void cameraKeepsUpWithTheFastestGuide() {
        // Sprinting at flight-speed 5 and rising: further a tick than 3.9 blocks, which once were the limit.
        Vector fastest = new Vector(5.44, 1.88, 0.0);
        assertEquals(fastest, TourFollowing.speed(fastest, new Vector(), false));
        assertEquals(fastest, TourFollowing.speed(fastest, new Vector(), true));
    }

    @Test
    void twoStepsOfAFastGuideAtOnceAreNoJump() {
        for (double step : new double[]{0.0, 1.09, 3.27, 5.76}) {
            assertTrue(TourFollowing.catchUp(new Vector(step, 0.0, 0.0)) > 2.0 * step, "step " + step);
        }
        // Slowly, a jump of the guide is one, as before.
        assertEquals(6.0, TourFollowing.catchUp(STEP));
    }

    @Test
    void whatItIsGivenStaysAsItIs() {
        Vector pace = STEP.clone();
        Vector gap = GAP.clone();
        TourFollowing.speed(pace, gap, false);
        assertEquals(STEP, pace);
        assertEquals(GAP, gap);
    }
}
