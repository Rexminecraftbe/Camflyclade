package de.elia.cameraplugin.mirrordamage;

import org.bukkit.Difficulty;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link DamageMirror#beforeDifficulty}: what has to be dealt so that, after
 * the server has fitted it to the difficulty of the world, the damage of the
 * config file is what arrives.
 */
class BeforeDifficultyTest {

    private static final double DELTA = 1e-9;

    /** What the server makes of the damage of a mob, see {@code Player.hurtServer}. */
    private static double scaledByServer(double damage, Difficulty difficulty) {
        return switch (difficulty) {
            case PEACEFUL -> 0.0;
            case EASY -> Math.min(damage / 2.0 + 1.0, damage);
            case NORMAL -> damage;
            case HARD -> damage * 3.0 / 2.0;
        };
    }

    @Test
    void theDamageOfTheConfigFileArrivesOnEveryDifficulty() {
        for (Difficulty difficulty : new Difficulty[]{Difficulty.EASY, Difficulty.NORMAL, Difficulty.HARD}) {
            for (double damage : new double[]{0.0, 0.5, 1.0, 2.0, 3.0, 7.0, 20.0, 40.0}) {
                assertEquals(damage, scaledByServer(DamageMirror.beforeDifficulty(damage, difficulty), difficulty),
                        DELTA, damage + " on " + difficulty);
            }
        }
    }

    @Test
    void armourWearsForTheHitAsTheServerFitsItToTheDifficulty() {
        for (Difficulty difficulty : Difficulty.values()) {
            for (double damage : new double[]{0.0, 1.0, 2.0, 8.0, 20.0}) {
                assertEquals(scaledByServer(damage, difficulty), DamageMirror.afterDifficulty(damage, difficulty),
                        DELTA, damage + " on " + difficulty);
            }
        }
    }
}
