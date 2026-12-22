package de.elia.cameraplugin.scoreboard;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

/**
 * The scoreboard objective {@code cam_mode}: 1 while a player is in camera
 * mode, 0 otherwise.
 */
public final class CamModeObjective {

    private static final String CAM_OBJECTIVE = "cam_mode";

    /** Whether {@link #setUp()} has run. */
    private boolean ready;

    /** Takes the objective over, or creates it, and puts everybody on 0. */
    public void setUp() {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Objective camModeObjective = objective(scoreboard);
        for (String entry : scoreboard.getEntries()) {
            camModeObjective.getScore(entry).setScore(0);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            camModeObjective.getScore(p.getName()).setScore(0);
        }
        ready = true;
    }

    /** Sets the score of the player, as soon as {@link #setUp()} has run. */
    public void setScore(Player player, int score) {
        if (ready) {
            objective(Bukkit.getScoreboardManager().getMainScoreboard()).getScore(player.getName()).setScore(score);
        }
    }

    /**
     * The objective, created if it is not there. Looked up every time:
     * {@code /scoreboard objectives remove} may have taken it away meanwhile,
     * and one that is gone throws at whoever still sets a score in it - in the
     * middle of the start or the end of camera mode.
     */
    private static Objective objective(Scoreboard scoreboard) {
        Objective objective = scoreboard.getObjective(CAM_OBJECTIVE);
        return objective != null ? objective
                : scoreboard.registerNewObjective(CAM_OBJECTIVE, Criteria.DUMMY, "Cam Mode");
    }
}
