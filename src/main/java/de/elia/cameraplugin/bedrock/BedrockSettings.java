package de.elia.cameraplugin.bedrock;

import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.config.SettingValues;
import org.bukkit.Particle;

/**
 * The section {@code bedrock} of the config file: what players on Bedrock
 * get in place of what Bedrock cannot do. See {@link de.elia.cameraplugin.config.CamSettings#bedrock()}.
 */
public final class BedrockSettings {

    /**
     * For whom the adjustments for Bedrock hold, {@code bedrock.apply-to}.
     * Left out of config.yml on purpose, like {@code mirror-damage.debug}:
     * Java players notice nothing of them anyway, and {@code all} is for
     * trying them out without a Bedrock device. Whoever needs it adds the
     * line under {@code bedrock} by hand; it is one of the
     * {@link de.elia.cameraplugin.config.CamSettings#UNLISTED_KEYS}.
     */
    public static final String SCOPE = "bedrock.apply-to";

    /** The particle of the outline for Bedrock players, see {@link #readGlowParticle}. */
    public static final String GLOW_PARTICLE = "bedrock.glow-particle";

    /**
     * The value of {@link #GLOW_PARTICLE} that draws the outline in dust of
     * the colour of {@code camera-mode.outline-color}, the one Java players
     * see.
     */
    public static final String OUTLINE = "outline";

    /** For whom the adjustments for Bedrock hold, {@link #SCOPE}. */
    private BedrockScope bedrockScope;
    /** The start of a name that marks a player on Bedrock, {@code bedrock.name-prefix}; empty for none. */
    private String bedrockNamePrefix;
    /** How {@code /cam menu} comes to Bedrock players, {@code bedrock.menu}. */
    private BedrockMenu bedrockMenu;
    /** Whether an invitation comes to them as a window as well, {@code bedrock.invitation-forms}. */
    private boolean bedrockInvitationForms;
    /**
     * Whether a guest on Bedrock who sees through the eyes of his guide is
     * turned along with him rather than shown Geyser's camera,
     * {@code bedrock.follow-view: turn}.
     */
    private boolean bedrockFollowTurn;
    /**
     * The particle of the outline Bedrock players see of a camera player in
     * place of the glowing one, {@code bedrock.glow-particle}; {@code null}
     * for none, {@link Particle#DUST} for dust in the colour of the outline.
     */
    private Particle bedrockGlowParticle;

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public BedrockSettings(ConfigReader config, Messages messages) {
        readBedrock(config, messages);
    }

    /**
     * Reads {@code bedrock}: for whom its adjustments hold, how a Bedrock
     * player is told apart by his name, and each adjustment that can be
     * switched off.
     */
    private void readBedrock(ConfigReader config, Messages messages) {
        String scope = config.getChoice(SCOPE, "bedrock", "bedrock", "all", "false");
        bedrockScope = scope.equalsIgnoreCase("all") ? BedrockScope.ALL
                : scope.equalsIgnoreCase("false") ? BedrockScope.OFF : BedrockScope.BEDROCK;
        bedrockNamePrefix = config.getString("bedrock.name-prefix", ".").trim();
        String menu = config.getChoice("bedrock.menu", "mixed", "forms", "mixed", "chest");
        bedrockMenu = menu.equalsIgnoreCase("forms") ? BedrockMenu.FORMS
                : menu.equalsIgnoreCase("chest") ? BedrockMenu.CHEST : BedrockMenu.MIXED;
        bedrockInvitationForms = config.getBoolean("bedrock.invitation-forms", true);
        bedrockFollowTurn = config.getChoice("bedrock.follow-view", "camera", "camera", "turn")
                .equalsIgnoreCase("turn");
        bedrockGlowParticle = readGlowParticle(config, messages.configMessage("config-allowed-glow-particles"));
    }

    /**
     * Reads {@link #GLOW_PARTICLE}: {@code false} is no outline at all
     * ({@code null}), {@link #OUTLINE} dust in the colour of the outline
     * ({@link Particle#DUST}), any other value a particle as
     * {@code camera-particles.particle} takes it. What is none of them is
     * noted, and the outline is dust.
     *
     * @param allowed what the note names as allowed
     */
    static Particle readGlowParticle(ConfigReader config, String allowed) {
        String raw = config.getString(GLOW_PARTICLE, OUTLINE);
        String value = raw.trim();
        if (value.equalsIgnoreCase("false")) {
            return null;
        }
        if (value.equalsIgnoreCase(OUTLINE)) {
            return Particle.DUST;
        }
        Particle particle = SettingValues.plainParticle(value);
        if (particle == null) {
            config.warnUnknownValue(GLOW_PARTICLE, raw, allowed, OUTLINE);
            return Particle.DUST;
        }
        return particle;
    }

    public BedrockScope scope() {
        return bedrockScope;
    }

    public String namePrefix() {
        return bedrockNamePrefix;
    }

    public BedrockMenu menu() {
        return bedrockMenu;
    }

    public boolean invitationForms() {
        return bedrockInvitationForms;
    }

    public boolean followTurn() {
        return bedrockFollowTurn;
    }

    /**
     * The particle of the outline for Bedrock players, or {@code null} for
     * none: {@link Particle#DUST} in the colour of the outline, see
     * {@link BedrockGlow}, or one that needs nothing but its name.
     */
    public Particle glowParticle() {
        return bedrockGlowParticle;
    }
}
