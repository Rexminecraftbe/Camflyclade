package de.elia.cameraplugin.config;

import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Finds settings the config file changes that do nothing at all, because
 * another setting switches off what they belong to - such as
 * {@code afk.warning-seconds} while {@code afk.end} is {@code false}.
 *
 * <p>No value of such a file is wrong on its own, so nothing is replaced, and
 * {@link ConfigReader} has nothing to say about it. But whoever changed the
 * one setting expects it to do something, and the server ignores it without
 * a word. So each such combination is reported once after loading, after the
 * warnings - in the console, and in the chat of whoever started a reload.</p>
 *
 * <p>Only a setting the file itself changes counts: one at its default value
 * is just the file as it came. And not one changed to off - {@code false},
 * 0, nothing -, since switching a part off along with the whole is no
 * mistake. A note stands for one rule, with every setting of it the file
 * changes, and each setting is named once, by the first rule it falls under.
 * A setting whose value did not fit, or a rule that looks at one, is left to
 * the warning about it.</p>
 *
 * <p>A file older than the built-in one is left alone: the update could not
 * change it, so the plugin reads it as it was written, partly under keys
 * this does not know.</p>
 */
public final class NoEffectNotes {

    /** Message keys, matching the {@code messages} block of the language file. */
    static final String NO_EFFECT = "config-no-effect";
    static final String NO_EFFECT_MANY = "config-no-effect-many";

    /**
     * Sections whose keys are names the server owner chooses, not settings
     * of their own: they are compared as a whole.
     */
    private static final Set<String> OWN_KEYS = Set.of(
            "signal.block-costs", "hide-ores.blocks", "start-cost.items");

    private final ConfigurationSection config;
    private final Configuration defaults;
    private final Set<String> warned;
    private final Set<String> noted = new HashSet<>();
    private final List<ConfigIssue> notes = new ArrayList<>();
    /** Every setting a rule names, see {@link #namedSettings}. */
    private final Set<String> named = new LinkedHashSet<>();

    private NoEffectNotes(ConfigurationSection config, Configuration defaults, Set<String> warned) {
        this.config = config;
        this.defaults = defaults;
        this.warned = warned;
    }

    /**
     * The notes for a config file whose defaults are the built-in file, see
     * {@link Configuration#setDefaults}.
     *
     * @param warnings what {@link ConfigReader} found in it: the settings
     *                 they name are left out
     */
    public static List<ConfigIssue> find(Configuration config, List<ConfigIssue> warnings) {
        Configuration defaults = config.getDefaults();
        // Without the built-in file nothing tells a changed value from the default.
        if (defaults == null || version(config) < version(defaults)) {
            return List.of();
        }
        Set<String> warned = new HashSet<>();
        for (ConfigIssue warning : warnings) {
            String path = warning.getPath();
            if (path != null) {
                warned.add(path);
            }
        }
        NoEffectNotes finder = new NoEffectNotes(config, defaults, warned);
        finder.rules();
        return finder.notes;
    }

    /**
     * Every setting and section the rules name, for a test that each is in
     * the built-in file: a rule with a misspelt name would never say a thing.
     */
    static Set<String> namedSettings(Configuration builtIn) {
        NoEffectNotes finder = new NoEffectNotes(builtIn, builtIn, Set.of());
        finder.rules();
        return finder.named;
    }

    /** The {@code config-version} the file itself has, 0 for none. */
    private static int version(ConfigurationSection section) {
        return section.contains(ConfigUpdater.VERSION_KEY, true)
                && section.get(ConfigUpdater.VERSION_KEY) instanceof Number number ? number.intValue() : 0;
    }

    // ------------------------------------------------------------------- rules

    /** Every rule: a setting, or a whole section, and what switches it off. */
    private void rules() {
        when(is("action-bar.display", "text", "false"), "action-bar.on-seconds");

        // The camera and its borders.
        when(off("camera-mode.max-distance-mode"), "camera-mode.max-distance");
        when(isNot("camera-mode.max-distance-mode", "signal"), "signal");
        // A wall stands at max-distance (fixed), at cam-area (always) and before
        // lava, water and powder snow the camera may not fly into: else none.
        when(isNot("camera-mode.max-distance-mode", "fixed")
                        .and(isNot("cam-area.level", "always"))
                        .and(is("camera-mode.allow-lava-flight", "true"))
                        .and(is("camera-mode.allow-water-flight", "true"))
                        .and(is("camera-mode.allow-powder-snow-flight", "true")),
                "camera-mode.border-mode", "camera-mode.border-block", "camera-mode.border-block-water",
                "camera-mode.border-block-lava", "camera-mode.border-block-powder-snow", "camera-mode.border-radius");
        when(is("camera-mode.border-mode", "push-back"),
                "camera-mode.border-block", "camera-mode.border-block-water", "camera-mode.border-block-lava",
                "camera-mode.border-block-powder-snow", "camera-mode.border-radius");

        // What the others see of him - nothing at all, without player-visibility.
        whenEvenOff(off("appearance.player-visibility"), "appearance.invisible");
        when(off("appearance.player-visibility"), "appearance.glowing-outline");
        when(off("appearance.glowing-outline").or(off("appearance.player-visibility")), "appearance.outline-color");
        when(off("appearance.name-visible"), "appearance.name-mode", "appearance.name");

        // The body.
        when(off("body.health-visible"), "body.health-position", "body.health-show-missing",
                "body.health-show-absorption", "body.health-rows-upward");
        when(off("body.name-visible").and(off("body.health-visible")), "body.name");
        // An armor stand that can be seen has a hitbox, which pushable needs.
        when(is("body.movement-sensitivity", "pushable").and(is("body.type", "armorstand"))
                .and(is("body.visible", "true")), "body.movement-sensitivity");
        when(isNot("body.mob-target", "custom"), "body.mob-target-radius");
        // No mob looks for the body, and no player is listened for.
        Cause noAlarm = off("body-alarm.mobs").or(off("body.mob-target")).and(zero("body-alarm.player-radius"));
        when(noAlarm, "body-alarm.cooldown");
        when(off("nudge.enabled"), "nudge.cooldown");
        when(isNot("mirror-damage.damage-mode", "custom"), "mirror-damage.custom-damage-hearts");
        when(isNot("mirror-damage.damage-armor-mode", "custom"), "mirror-damage.custom-armor-damage");
        when(off("flight-speed.mouse-wheel"), "flight-speed.step");
        when(isNot("night-vision.mode", "dark").and(off("night-vision.player-choice")), "night-vision.light-level");

        // Sounds of something that is switched off.
        when(zero("start-delay.seconds"), "sounds.start-delay");
        when(isNot("camera-mode.max-distance-mode", "signal"), "sounds.signal-lost");
        when(isNot("camera-mode.max-distance-mode", "signal").and(off("follow.enabled")), "sounds.signal-back");
        when(off("nudge.enabled"), "sounds.nudge");
        when(noAlarm, "sounds.body-alarm");
        when(off("flight-limit").and(off("afk.end").or(zero("afk.seconds"))), "sounds.end-warning");
        when(off("viewpoints.enabled").and(off("resume-command.enabled")), "sounds.spot");
        when(off("follow.enabled"), "sounds.follow-invite", "sounds.follow-reach");
        when(off("back-command.enabled").and(isNot("camera-mode.max-distance-mode", "signal")
                .or(isNot("signal.lost", "back"))), "sounds.back");

        // Without the statistics, /cam stats still shows the battery.
        when(off("statistics.enabled").and(isNot("flight-limit", "battery")), "statistics.view-others");
        when(off("statistics.enabled"), "statistics.min-seconds");
        when(off("cam-log.enabled"), "cam-log.console", "cam-log.keep-days");

        // How long a flight may last, and when nobody does anything.
        when(isNot("flight-limit", "time-limit"), "time-limit");
        when(isNot("flight-limit", "battery"), "battery");
        when(off("flight-limit"), "end-warning.seconds");
        when(off("time-limit.show-bossbar"), "time-limit.bossbar-color");
        when(off("battery.show-bossbar").and(off("battery.show-bossbar-charging")), "battery.bossbar-color");
        when(zero("afk.seconds"), "afk.end", "afk.warning-seconds");
        when(off("afk.end"), "afk.warning-seconds");
        when(zero("cooldown.seconds"), "cooldown.show-bossbar", "cooldown.bossbar-color");
        when(off("cooldown.show-bossbar"), "cooldown.bossbar-color");
        when(zero("cam-safety.delay"), "cam-safety.after-attack");
        when(zero("start-cost.xp"), "start-cost.xp-type");
        when(zero("camera-particles.particles-per-tick"),
                "camera-particles.particle", "camera-particles.height", "camera-particles.spread");

        // /cam menu and its buttons.
        Cause noMenu = is("menu.access", "command");
        when(noMenu, "menu.buttons", "menu.admin-buttons");
        Cause noAdminMenu = is("menu.admin-access", "command", "false");
        when(noAdminMenu, "menu.buttons.admin", "menu.admin-buttons");
        when(off("night-vision.player-choice"), "menu.buttons.nightvision");
        when(off("back-command.enabled"), "menu.buttons.back");
        when(off("resume-command.enabled"), "menu.buttons.resume");
        when(off("viewpoints.enabled"), "menu.buttons.spots", "menu.admin-buttons.spots");
        when(off("follow.enabled"), "menu.buttons.follow", "menu.admin-buttons.follow");
        when(off("photo-mode.enabled"), "menu.buttons.photo");
        when(off("cam-time.enabled"), "menu.buttons.time");
        when(off("cam-weather.enabled"), "menu.buttons.weather");
        when(off("statistics.enabled").and(isNot("flight-limit", "battery")),
                "menu.buttons.stats", "menu.admin-buttons.stats");
        when(off("cam-trail.enabled"), "menu.admin-buttons.trails");

        when(off("appearance.glowing-outline").or(off("appearance.player-visibility")), "bedrock.glow-particle");
        when(off("follow.enabled").or(off("follow.leader-view")), "bedrock.follow-view");

        // Spots, the web map and tours. The players in camera mode go on the
        // web map without spots as well, the spots only with sharing.
        when(off("viewpoints.enabled"), "viewpoints", "web-map.min-likes", "web-map.min-views", "web-map.link");
        when(off("viewpoints.sharing").or(off("viewpoints.guestbook")), "viewpoints.guestbook-interval-minutes");
        when(off("web-map.enabled"), "web-map");
        when(off("viewpoints.sharing"), "web-map.min-likes", "web-map.min-views", "web-map.link");
        when(off("viewpoints.enabled").or(off("viewpoints.sharing")).and(off("web-map.cam-players")),
                "web-map.hidden");
        // The link is a button of /cam spot list, which only the menu has then.
        when(is("menu.access", "menu"), "web-map.link");
        when(off("follow.enabled"), "follow");
        // Mirrored is only a leader who is not in camera mode.
        when(off("follow.lead-without-cam"), "follow.leader-name", "follow.mirror-item-details",
                "follow.mirror-experience");
        // Through the leader's eyes a follower sees his hotbar, without either of them.
        when(off("follow.mirror-hands").and(off("follow.mirror-effects")).and(off("follow.leader-view")),
                "follow.mirror-item-details");

        when(off("hide-ores.enabled"), "hide-ores");
        when(off("anti-scouting.enabled"), "anti-scouting.radius", "anti-scouting.measured-from");

        when(off("cam-trail.enabled"), "cam-trail");
        // Without show-mode an older file shows each line for show-seconds, see TrailSettings.
        when(isNot("cam-trail.show-mode", "fixed").and(quiet(config.contains("cam-trail.show-mode", true))),
                "cam-trail.show-seconds");
        when(isNot("cam-trail.show-mode", "dynamic"), "cam-trail.show-min-blocks", "cam-trail.show-min-seconds",
                "cam-trail.show-max-blocks", "cam-trail.show-max-seconds");

        when(off("cam-area.level"), "cam-area.forbidden-biomes", "cam-area.forbidden-structures-box",
                "cam-area.forbidden-structures-components", "cam-area.forbidden-worlds", "cam-area.dimensions");
        // The camera may not be in that dimension, so it never gets through the portal.
        when(is("cam-area.level", "always").and(off("cam-area.dimensions.nether")), "portals.nether");
        when(is("cam-area.level", "always").and(off("cam-area.dimensions.end")), "portals.end");
        when(off("portals.nether").and(off("portals.end")), "portals.return-to");
    }

    // ------------------------------------------------------------------ causes

    /**
     * What switches settings off, and the settings it looks at.
     *
     * @param shown  the settings the note names as the reason
     * @param looked every setting it looks at, those not named as well
     */
    private record Cause(boolean holds, List<String> shown, List<String> looked) {

        Cause and(Cause other) {
            return new Cause(holds && other.holds, join(shown, other.shown), join(looked, other.looked));
        }

        /** Holds when either holds; only what holds is named. */
        Cause or(Cause other) {
            List<String> named = holds && other.holds ? join(shown, other.shown) : holds ? shown : other.shown;
            return new Cause(holds || other.holds, named, join(looked, other.looked));
        }

        private static List<String> join(List<String> first, List<String> second) {
            List<String> joined = new ArrayList<>(first);
            joined.addAll(second);
            return joined;
        }
    }

    /** The setting has one of {@code values}, ignoring case. */
    private Cause is(String path, String... values) {
        named.add(path);
        String now = text(path);
        boolean holds = false;
        for (String value : values) {
            holds |= value.equalsIgnoreCase(now);
        }
        return new Cause(holds, List.of(path), List.of(path));
    }

    /** The setting has none of {@code values}, ignoring case. */
    private Cause isNot(String path, String... values) {
        Cause is = is(path, values);
        return new Cause(!is.holds, is.shown, is.looked);
    }

    /** The setting says {@code false}. */
    private Cause off(String path) {
        return is(path, "false");
    }

    /** The setting is a number of 0. */
    private Cause zero(String path) {
        named.add(path);
        boolean holds = config.get(path) instanceof Number number && number.doubleValue() == 0.0;
        return new Cause(holds, List.of(path), List.of(path));
    }

    /** Something that is no setting of its own, named nowhere. */
    private static Cause quiet(boolean holds) {
        return new Cause(holds, List.of(), List.of());
    }

    private String text(String path) {
        Object value = config.get(path);
        return value == null || value instanceof ConfigurationSection ? "" : String.valueOf(value).toLowerCase(Locale.ROOT);
    }

    // ------------------------------------------------------------------- notes

    /**
     * A note for the settings the file changes, while {@code cause} holds. A
     * section stands for each of its settings, but for those {@code cause}
     * looks at.
     */
    private void when(Cause cause, String... settings) {
        note(cause, false, settings);
    }

    /** As {@link #when}, for a setting whose change to off is what does nothing. */
    private void whenEvenOff(Cause cause, String... settings) {
        note(cause, true, settings);
    }

    private void note(Cause cause, boolean evenOff, String... settings) {
        named.addAll(List.of(settings));
        if (!cause.holds() || cause.looked().stream().anyMatch(warned::contains)) {
            return;
        }
        Set<String> changed = new LinkedHashSet<>();
        for (String setting : settings) {
            collect(setting, false, cause.looked(), evenOff, changed);
        }
        if (changed.isEmpty()) {
            return;
        }
        noted.addAll(changed);
        List<String> named = new ArrayList<>();
        for (String setting : changed) {
            named.add(describe(setting));
        }
        Set<String> reasons = new LinkedHashSet<>();
        for (String path : cause.shown()) {
            // A setting that is its own reason, such as one value of it.
            if (!changed.contains(path)) {
                reasons.add(path + ": " + show(config.get(path)));
            }
        }
        notes.add(ConfigIssue.of(changed.size() == 1 ? NO_EFFECT : NO_EFFECT_MANY)
                .with("settings", String.join(", ", named))
                .with("causes", String.join(", ", reasons)));
    }

    private void collect(String path, boolean inSection, List<String> looked, boolean evenOff, Set<String> into) {
        if (inSection && looked.contains(path)) {
            return;
        }
        if (defaults.isConfigurationSection(path) && !OWN_KEYS.contains(path)) {
            for (String key : defaults.getConfigurationSection(path).getKeys(false)) {
                collect(path + "." + key, true, looked, evenOff, into);
            }
            return;
        }
        if (!noted.contains(path) && !warned.contains(path) && changed(path, evenOff)) {
            into.add(path);
        }
    }

    /** Whether the file has another value here than the built-in file, and, unless {@code evenOff}, not off. */
    private boolean changed(String path, boolean evenOff) {
        if (!config.contains(path, true)) {
            return false;
        }
        Object value = config.get(path);
        return !same(value, defaults.get(path)) && (evenOff || !isOff(path, value));
    }

    /** Whether two values say the same: numbers by their value, text ignoring case. */
    private static boolean same(Object first, Object second) {
        if (first instanceof Number one && second instanceof Number other) {
            return Double.compare(one.doubleValue(), other.doubleValue()) == 0;
        }
        if (first instanceof ConfigurationSection one && second instanceof ConfigurationSection other) {
            return same(one.getValues(false), other.getValues(false));
        }
        if (first instanceof List<?> one && second instanceof List<?> other) {
            if (one.size() != other.size()) {
                return false;
            }
            for (int i = 0; i < one.size(); i++) {
                if (!same(one.get(i), other.get(i))) {
                    return false;
                }
            }
            return true;
        }
        if (first == null || second == null || first instanceof ConfigurationSection
                || second instanceof ConfigurationSection || first instanceof List<?> || second instanceof List<?>) {
            return Objects.equals(first, second);
        }
        return String.valueOf(first).equalsIgnoreCase(String.valueOf(second));
    }

    private static boolean same(Map<String, Object> first, Map<String, Object> second) {
        if (!first.keySet().equals(second.keySet())) {
            return false;
        }
        for (Map.Entry<String, Object> entry : first.entrySet()) {
            if (!same(entry.getValue(), second.get(entry.getKey()))) {
                return false;
            }
        }
        return true;
    }

    /** Off: false, nothing, or 0 - a slot of 0 is a place, not nothing. */
    private static boolean isOff(String path, Object value) {
        return switch (value) {
            case Boolean on -> !on;
            case Number number -> number.doubleValue() == 0.0 && !path.endsWith(".slot");
            case String text -> text.isBlank();
            case List<?> list -> list.isEmpty();
            case ConfigurationSection section -> section.getKeys(false).isEmpty();
            case null, default -> false;
        };
    }

    /** A setting as the note names it: with its value, a section of names without. */
    private String describe(String path) {
        Object value = config.get(path);
        return value instanceof ConfigurationSection ? path : path + ": " + show(value);
    }

    private static String show(Object value) {
        if (value instanceof List<?> list) {
            List<String> entries = new ArrayList<>(list.size());
            for (Object entry : list) {
                entries.add(String.valueOf(entry));
            }
            return "[" + String.join(", ", entries) + "]";
        }
        String text = String.valueOf(value);
        return text.isEmpty() ? "''" : text;
    }
}
