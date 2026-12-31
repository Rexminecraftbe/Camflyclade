package de.elia.cameraplugin.scoreboard;

import de.elia.cameraplugin.camfly2.PluginPart;
import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.session.CameraData;
import de.elia.cameraplugin.session.CameraPlayers;
import de.elia.cameraplugin.visibility.VisibilityMode;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The teams that keep camera mode out of everybody's way: {@code cam_no_push},
 * in which camera players walk through everybody else and nobody pushes them
 * around, and {@code cam_body}, in which nobody pushes their bodies either.
 * The colour of {@code cam_no_push} is the colour of the glowing outline of
 * the camera players, see {@link #outlineColor()}.
 */
public final class NoCollisionTeam implements PluginPart {

    private static final String NO_COLLISION_TEAM = "cam_no_push";
    /**
     * The team of the mannequins that take the hits, see
     * {@link #refreshBodyTeam()}. A team of their own and not the camera
     * players' one: its members see each other through the invisibility, and
     * the camera player would see the invisible body.
     */
    private static final String BODY_TEAM = "cam_body";

    /** The teams of camera mode itself, none of which is given back, see {@link #formerTeams}. */
    private static final Set<String> OWN_TEAMS = Set.of(NO_COLLISION_TEAM, BODY_TEAM, GuideTeam.GUIDE_TEAM);

    private final CamSettings settings;
    private final CameraPlayers cameraPlayers;
    /**
     * The team each camera player stood in before he joined
     * {@code cam_no_push}, by his name: his team of {@code /team}, or the one
     * a plugin for ranks and colours puts him into.
     *
     * <p>A name stands in one team of a scoreboard at most, and the game
     * takes it out of the one it is in when it joins another. Camera mode took
     * him out of his own team that way and left him in none at its end. Now he
     * gets it back when he leaves {@code cam_no_push} - unless it is gone by
     * then, or something else has put him into a team meanwhile.</p>
     */
    private final Map<String, String> formerTeams = new HashMap<>();
    /** Does the work of {@code cam_body} where the server does not find the team of a body. */
    private final BodyPushGuard bodyPushGuard;

    public NoCollisionTeam(JavaPlugin plugin, CamSettings settings, CameraPlayers cameraPlayers) {
        this.settings = settings;
        this.cameraPlayers = cameraPlayers;
        this.bodyPushGuard = new BodyPushGuard(plugin, cameraPlayers);
    }

    /**
     * Creates the team as soon as at least one player needs it, and returns it.
     */
    private Team ensureNoCollisionTeam() {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam(NO_COLLISION_TEAM);
        if (team == null) {
            team = scoreboard.registerNewTeam(NO_COLLISION_TEAM);
        }
        team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
        // Members see each other through the invisibility, which is what mode
        // CAM lives on. Mode NONE hides the player from everybody, so there it
        // would be a hole.
        team.setCanSeeFriendlyInvisibles(settings.cameraMode().visibilityMode() != VisibilityMode.NONE);
        // The name over a camera player is a text display of its own, see
        // CamNameTag. His name tag would stand there a second time.
        team.setOption(Team.Option.NAME_TAG_VISIBILITY,
                settings.cameraMode().showsName() ? Team.OptionStatus.NEVER : Team.OptionStatus.ALWAYS);
        team.setColor(outlineColor());
        return team;
    }

    /**
     * The colour of the team, which the client gives the glowing outline of
     * its members: that of {@code appearance.outline-color} - as long as
     * there is an outline. The colour of a team is on the names of its
     * members as well, in the tab list and in messages of the game, and
     * without an outline it would only be that.
     */
    private ChatColor outlineColor() {
        return settings.cameraMode().showsOutline() ? settings.cameraMode().outlineColor() : ChatColor.RESET;
    }

    /** Deletes both teams with all their entries, if they exist. */
    public void deleteNoCollisionTeam() {
        deleteTeam(NO_COLLISION_TEAM);
        deleteTeam(BODY_TEAM);
        bodyPushGuard.rest();
    }

    private void deleteTeam(String name) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam(name);
        if (team == null) return;
        Set<String> entries = new HashSet<>(team.getEntries());
        for (String entry : entries) {
            team.removeEntry(entry);
        }
        team.unregister();
        for (String entry : entries) {
            giveBackFormerTeam(entry);
        }
    }

    /** Puts a player into {@code cam_no_push}, noting down the team he leaves for it. */
    private void join(Team team, String name) {
        if (team.hasEntry(name)) {
            return;
        }
        Team former = Bukkit.getScoreboardManager().getMainScoreboard().getEntryTeam(name);
        if (former != null && !OWN_TEAMS.contains(former.getName())) {
            formerTeams.put(name, former.getName());
        }
        team.addEntry(name);
    }

    /**
     * The team a player stands in on the main scoreboard, the teams of camera
     * mode itself left out: the one camera mode is to give back to him.
     *
     * @return its name, or {@code null} for none
     */
    public String teamOf(Player player) {
        Team team = Bukkit.getScoreboardManager().getMainScoreboard().getEntryTeam(player.getName());
        return team == null || OWN_TEAMS.contains(team.getName()) ? null : team.getName();
    }

    /**
     * Whether the game lets one player hurt another in this world: not where
     * PvP is off, and not while they stand in the same team and it has
     * friendly fire switched off. The team counts a camera player stood in
     * before he joined {@code cam_no_push}.
     */
    public boolean mayHurt(Player attacker, Player victim, World world) {
        if (!world.getPVP()) {
            return false;
        }
        Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
        String former = formerTeams.get(attacker.getName());
        Team team = former != null ? main.getTeam(former) : attacker.getScoreboard().getEntryTeam(attacker.getName());
        if (team == null || team.allowFriendlyFire()) {
            return true;
        }
        former = formerTeams.get(victim.getName());
        return !team.hasEntry(victim.getName()) && (former == null || !team.equals(main.getTeam(former)));
    }

    /**
     * Puts a player whose camera mode a crash ended back into the team he
     * stood in when it started.
     *
     * <p>The server keeps the teams with the world. A crash after it had
     * saved him in {@code cam_no_push} left him there, and the start of the
     * plugin deletes that team - which of his own he stood in was only held
     * in memory and gone with the crash. It comes from the file of the crash
     * protection instead. Only while he stands in no team: one that something
     * else has put him into since stays.</p>
     */
    public void giveBackAfterCrash(Player player, String former) {
        if (former == null || OWN_TEAMS.contains(former)) {
            return;
        }
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam(former);
        Team now = scoreboard.getEntryTeam(player.getName());
        if (team != null && (now == null || now.getName().equals(NO_COLLISION_TEAM))) {
            team.addEntry(player.getName());
        }
    }

    /** Takes a player out of {@code cam_no_push} and back into the team he stood in before. */
    private void leave(Team team, String name) {
        if (team != null && team.hasEntry(name)) {
            team.removeEntry(name);
        }
        giveBackFormerTeam(name);
    }

    private void giveBackFormerTeam(String name) {
        String former = formerTeams.remove(name);
        if (former == null) {
            return;
        }
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam(former);
        if (team != null && scoreboard.getEntryTeam(name) == null) {
            team.addEntry(name);
        }
    }

    /** Deletes the teams as soon as no player is in camera mode any more. */
    public void deleteNoCollisionTeamIfUnused() {
        if (cameraPlayers.isEmpty()) {
            deleteNoCollisionTeam();
        }
    }

    /**
     * Keeps the teams alive exactly as long as at least one player is in
     * camera mode, and brings the membership of every online player and of
     * every body up to date.
     */
    public void refreshNoCollisionTeam() {
        if (cameraPlayers.isEmpty()) {
            deleteNoCollisionTeam();
            return;
        }
        ensureNoCollisionTeam();
        for (Player online : Bukkit.getOnlinePlayers()) {
            updateViewerTeam(online);
        }
        refreshBodyTeam();
    }

    /**
     * Puts the mannequin taking the hits for each camera player into
     * {@code cam_body}, whose collision rule keeps players and mobs from
     * pushing it - for as long as {@code body.movement-sensitivity} does not
     * allow them to.
     *
     * <p>Switching the mannequin non-collidable would keep them off as well,
     * but the server asks the very same switch whether anything can hit it
     * from afar: an arrow, a trident, a wind charge and the stab of a spear
     * went straight through, and only the armour stand of a visible armorstand
     * body caught them. The collision rule of a team leaves the hits
     * alone.</p>
     *
     * <p>Only the mannequin goes in, the armour stand of the armorstand body
     * is left as it always was. A body that is removed leaves the team by
     * itself, the server takes every entity out of its team when it goes.</p>
     */
    private void refreshBodyTeam() {
        if (settings.body().movementSensitivity().allowsEntityPush()) {
            deleteTeam(BODY_TEAM);
            bodyPushGuard.rest();
            return;
        }
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam(BODY_TEAM);
        if (team == null) {
            team = scoreboard.registerNewTeam(BODY_TEAM);
        }
        team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
        for (UUID playerId : cameraPlayers.ids()) {
            CameraData data = cameraPlayers.get(playerId);
            // Entities are entered by their id, players by their name.
            String entry = data.getDamageTarget().getUniqueId().toString();
            if (!team.hasEntry(entry)) {
                team.addEntry(entry);
            }
            bodyPushGuard.watch(data.getDamageTarget());
        }
    }

    public void removePlayerFromNoCollisionTeam(Player player) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        leave(scoreboard.getTeam(NO_COLLISION_TEAM), player.getName());
        deleteNoCollisionTeamIfUnused();
    }

    /**
     * Keeps the team down to the players who are in camera mode right now.
     *
     * <p>The team switches collisions off for its members, so everybody in it
     * walks through everybody else. Players who were only watching used to be
     * added as well - that let them see through the camera player's invisibility,
     * but it also took collisions away from the whole server as soon as a single
     * player started camera mode. The glowing outline shows the camera player to
     * everybody instead, so nobody else has to join the team.</p>
     */
    public void updateViewerTeam(Player player) {
        if (cameraPlayers.isEmpty()) {
            // Nobody in camera mode -> the team is not needed.
            deleteNoCollisionTeam();
            return;
        }
        Team team = ensureNoCollisionTeam();

        if (cameraPlayers.contains(player.getUniqueId())) {
            join(team, player.getName());
        } else {
            leave(team, player.getName());
        }
    }

    /** After {@code /cam reload}: the team as the config file says now, see {@link #refreshNoCollisionTeam()}. */
    @Override
    public void onReload() {
        refreshNoCollisionTeam();
    }

    /** When the plugin is switched off: no player is left in camera mode, so the team goes. */
    @Override
    public void onDisable() {
        deleteNoCollisionTeam();
    }
}
