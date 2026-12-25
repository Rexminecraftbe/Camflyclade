package de.elia.cameraplugin.ghast;

import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Who stands on the back of a happy ghast, see {@link CamGhastGuard#carries}. */
class GhastBackTest {

    /** A grown one, four blocks each way, its back at 104. */
    private static final BoundingBox GHAST = new BoundingBox(-2, 100, -2, 2, 104, 2);

    private static BoundingBox playerAt(double x, double y, double z) {
        return new BoundingBox(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3);
    }

    @Test
    void whoeverStandsOnItsBackIsCarried() {
        assertTrue(CamGhastGuard.isOnBack(GHAST, playerAt(0, 104, 0)));
        // At its edge, his middle already over the air.
        assertTrue(CamGhastGuard.isOnBack(GHAST, playerAt(2.25, 104, -2.25)));
        assertTrue(CamGhastGuard.isOnBack(GHAST, playerAt(1, 104.05, 1)));
    }

    @Test
    void whoeverStandsBesideOrBelowItIsNot() {
        assertFalse(CamGhastGuard.isOnBack(GHAST, playerAt(2.35, 104, 0)));
        assertFalse(CamGhastGuard.isOnBack(GHAST, playerAt(0, 104, 2.35)));
        assertFalse(CamGhastGuard.isOnBack(GHAST, playerAt(0, 98, 0)));
        assertFalse(CamGhastGuard.isOnBack(GHAST, playerAt(0, 105, 0)));
        assertFalse(CamGhastGuard.isOnBack(GHAST, playerAt(0, 102, 0)));
    }
}
