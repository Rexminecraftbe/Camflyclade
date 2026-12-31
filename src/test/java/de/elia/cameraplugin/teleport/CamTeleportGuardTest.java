package de.elia.cameraplugin.teleport;

import org.bukkit.Location;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which of two cameras at the same spot a teleport goes to: the one that looks where it looks. */
class CamTeleportGuardTest {

    private static Location looking(double yaw, double pitch) {
        return new Location(null, 0.0, 64.0, 0.0, (float) yaw, (float) pitch);
    }

    @Test
    void sameLookIsNoTurn() {
        assertEquals(0.0, CamTeleportGuard.turned(looking(90, 10), looking(90, 10)), 1.0e-6);
        assertEquals(0.0, CamTeleportGuard.turned(looking(-180, 0), looking(180, 0)), 1.0e-6);
        assertEquals(0.0, CamTeleportGuard.turned(looking(730, 0), looking(10, 0)), 1.0e-6);
    }

    @Test
    void goesRoundTheShorterWay() {
        assertEquals(20.0, CamTeleportGuard.turned(looking(-170, 0), looking(170, 0)), 1.0e-6);
        assertEquals(180.0, CamTeleportGuard.turned(looking(0, 0), looking(180, 0)), 1.0e-6);
        assertEquals(35.0, CamTeleportGuard.turned(looking(10, -5), looking(-10, 10)), 1.0e-6);
    }

    @Test
    void theOneMeantIsTheNearer() {
        Location to = looking(-179, 5);
        assertTrue(CamTeleportGuard.turned(looking(178, 5), to) < CamTeleportGuard.turned(looking(-170, 5), to));
    }
}
