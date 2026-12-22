package de.elia.cameraplugin.tour;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
        assertEquals(4.0, TourFollowing.speed(new Vector(30.0, 0.0, 0.0), GAP, false).length(), 1e-9);
        assertEquals(4.0, TourFollowing.speed(new Vector(30.0, 0.0, 0.0), GAP, true).length(), 1e-9);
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
