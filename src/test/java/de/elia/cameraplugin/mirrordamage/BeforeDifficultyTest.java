package de.elia.cameraplugin.mirrordamage;

import org.bukkit.Difficulty;
import org.bukkit.damage.DamageSource;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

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

    /** A hit whose damage goes by the difficulty, that of a mob, or not, that of a player. */
    private static DamageSource source(boolean scales) {
        return (DamageSource) Proxy.newProxyInstance(BeforeDifficultyTest.class.getClassLoader(),
                new Class<?>[]{DamageSource.class}, (proxy, method, args) -> {
                    if (method.getName().equals("scalesWithDifficulty")) {
                        return scales;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void onlyTheHitOfAMobIsFittedToTheDifficulty() {
        // A zombie at hard: the pause after it has to know of 4.5, or the
        // next one gets through with what it deals above 3.
        assertEquals(4.5, DamageMirror.dealt(3.0, source(true), Difficulty.HARD), DELTA);
        assertEquals(2.5, DamageMirror.dealt(3.0, source(true), Difficulty.EASY), DELTA);
        assertEquals(3.0, DamageMirror.dealt(3.0, source(false), Difficulty.HARD), DELTA);
        assertEquals(3.0, DamageMirror.dealt(3.0, null, Difficulty.HARD), DELTA);
    }
}
