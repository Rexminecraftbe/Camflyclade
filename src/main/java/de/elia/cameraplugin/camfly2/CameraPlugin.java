package de.elia.cameraplugin.camfly2;

import de.elia.cameraplugin.afk.CamAfk;
import de.elia.cameraplugin.back.CamBack;
import de.elia.cameraplugin.ban.BanList;
import de.elia.cameraplugin.ban.CamBan;
import de.elia.cameraplugin.battery.CamBattery;
import de.elia.cameraplugin.bedrock.BedrockGlow;
import de.elia.cameraplugin.bedrock.BedrockPlayers;
import de.elia.cameraplugin.body.BodyAlarm;
import de.elia.cameraplugin.body.BodySpawner;
import de.elia.cameraplugin.body.BodyWatch;
import de.elia.cameraplugin.command.CamCommandFilter;
import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.config.ConfigFile;
import de.elia.cameraplugin.config.ConfigIssue;
import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.config.NoEffectNotes;
import de.elia.cameraplugin.cost.StartCost;
import de.elia.cameraplugin.crash.CamCrashGuard;
import de.elia.cameraplugin.crash.GlowMark;
import de.elia.cameraplugin.display.CamActionBar;
import de.elia.cameraplugin.display.CamNameTag;
import de.elia.cameraplugin.display.CamParticles;
import de.elia.cameraplugin.display.SightGlow;
import de.elia.cameraplugin.fire.CamFireGuard;
import de.elia.cameraplugin.ghast.CamGhastGuard;
import de.elia.cameraplugin.hunger.CamHungerGuard;
import de.elia.cameraplugin.hunger.CamRegenGuard;
import de.elia.cameraplugin.interaction.CamInteractionGuard;
import de.elia.cameraplugin.interaction.CamKnockbackGuard;
import de.elia.cameraplugin.interaction.EssentialsSigns;
import de.elia.cameraplugin.interaction.ExitClickGuard;
import de.elia.cameraplugin.inventory.CamInventoryGuard;
import de.elia.cameraplugin.inventory.CamInventoryLock;
import de.elia.cameraplugin.list.CamList;
import de.elia.cameraplugin.list.CamListTeleport;
import de.elia.cameraplugin.locator.CamLocatorBar;
import de.elia.cameraplugin.log.CamLog;
import de.elia.cameraplugin.log.ConsoleLog;
import de.elia.cameraplugin.menu.CamMenu;
import de.elia.cameraplugin.mirrordamage.DamageMirror;
import de.elia.cameraplugin.mirrordamage.SwingStrength;
import de.elia.cameraplugin.mob.MobGaze;
import de.elia.cameraplugin.mob.MobTargeting;
import de.elia.cameraplugin.movement.CamBorderWall;
import de.elia.cameraplugin.movement.CamMovementGuard;
import de.elia.cameraplugin.nightvision.CamNightVision;
import de.elia.cameraplugin.nudge.CamNudge;
import de.elia.cameraplugin.orb.CamOrbGuard;
import de.elia.cameraplugin.ore.CamOreHider;
import de.elia.cameraplugin.photo.CamPhotoMode;
import de.elia.cameraplugin.potion.CamPotionGuard;
import de.elia.cameraplugin.preferences.CamPreferences;
import de.elia.cameraplugin.progress.CamProgressGuard;
import de.elia.cameraplugin.resume.CamResume;
import de.elia.cameraplugin.scoreboard.CamModeObjective;
import de.elia.cameraplugin.scoreboard.GuideTeam;
import de.elia.cameraplugin.scoreboard.NoCollisionTeam;
import de.elia.cameraplugin.scout.CamScoutGuard;
import de.elia.cameraplugin.session.CameraHead;
import de.elia.cameraplugin.session.CameraMode;
import de.elia.cameraplugin.session.CameraPlayers;
import de.elia.cameraplugin.session.EndReason;
import de.elia.cameraplugin.session.ExitKey;
import de.elia.cameraplugin.session.FlightAside;
import de.elia.cameraplugin.session.OwnState;
import de.elia.cameraplugin.session.SessionListener;
import de.elia.cameraplugin.session.SessionTicker;
import de.elia.cameraplugin.session.SessionTracker;
import de.elia.cameraplugin.signal.CamSignal;
import de.elia.cameraplugin.sky.CamSky;
import de.elia.cameraplugin.spawning.CamSpawnFilter;
import de.elia.cameraplugin.speed.CamFlightSpeed;
import de.elia.cameraplugin.spot.CamSpots;
import de.elia.cameraplugin.spot.JumpCheck;
import de.elia.cameraplugin.spot.SharedSpots;
import de.elia.cameraplugin.spot.SpotBans;
import de.elia.cameraplugin.spot.SpotGuestbook;
import de.elia.cameraplugin.spot.SpotModeration;
import de.elia.cameraplugin.spot.SpotViews;
import de.elia.cameraplugin.start.CamStarter;
import de.elia.cameraplugin.start.StartChecks;
import de.elia.cameraplugin.start.StartDelay;
import de.elia.cameraplugin.stats.CamStats;
import de.elia.cameraplugin.stop.CamStop;
import de.elia.cameraplugin.storage.BackgroundWriter;
import de.elia.cameraplugin.storage.PlayerStore;
import de.elia.cameraplugin.sulfurcube.CamSulfurCubeGuard;
import de.elia.cameraplugin.teleport.CamTeleportGuard;
import de.elia.cameraplugin.teleport.EssentialsBack;
import de.elia.cameraplugin.timelimit.CamTimeLimit;
import de.elia.cameraplugin.timelimit.EndWarning;
import de.elia.cameraplugin.tour.CamTour;
import de.elia.cameraplugin.tour.TourBans;
import de.elia.cameraplugin.tour.TourModeration;
import de.elia.cameraplugin.trail.CamTrail;
import de.elia.cameraplugin.visibility.CamVisibility;
import de.elia.cameraplugin.webmap.CamWebMap;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandMap;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * The plugin itself: it starts and stops everything camera mode is made of.
 * What camera mode does lives in the packages next to this one, each topic in
 * its own.
 */
@SuppressWarnings("removal")
public final class CameraPlugin extends JavaPlugin {

    private final ConsoleLog log = new ConsoleLog(this);
    private final Messages messages = new Messages(this);
    private final ConfigFile configFile = new ConfigFile(this, log, messages);
    private final CamSettings settings = new CamSettings(this, messages);
    private final CameraPlayers cameraPlayers = new CameraPlayers();
    /** The tick of each camera mode, which what watches over it runs on. */
    private final SessionTicker sessionTicker = new SessionTicker(this);
    /** Who plays on Bedrock, and what is offered them in place of what Bedrock cannot do. */
    private final BedrockPlayers bedrock = new BedrockPlayers(this);
    private final BedrockGlow bedrockGlow = new BedrockGlow(this);

    private final NoCollisionTeam noCollisionTeam = new NoCollisionTeam(this, settings, cameraPlayers);
    private final GuideTeam guideTeam = new GuideTeam();
    private final CamModeObjective camModeObjective = new CamModeObjective();
    private final CamVisibility visibility = new CamVisibility(this, settings, cameraPlayers);
    private final CamParticles particles = new CamParticles(this, settings, cameraPlayers);
    private final SightGlow sightGlow = new SightGlow(this, settings, cameraPlayers);
    private final CamNameTag nameTag = new CamNameTag(this, settings, messages, cameraPlayers);
    private final CamActionBar actionBar = new CamActionBar(this);
    private final CamFlightSpeed flightSpeed = new CamFlightSpeed(this);
    /** Writes statistics, spots, settings and the cam log away from the main thread. */
    private final BackgroundWriter writer = new BackgroundWriter(this, log);
    private final PlayerStore playerStore = new PlayerStore(this, log, writer);
    private final CamPreferences preferences = new CamPreferences(settings, playerStore);
    private final CamNightVision nightVision = new CamNightVision(this, sessionTicker, settings, messages,
            cameraPlayers, preferences);
    private final CamList camList = new CamList(settings, messages, cameraPlayers, bedrock);
    private final CamListTeleport listTeleport = new CamListTeleport(this);
    private final CamStop stop = new CamStop(this);
    private final CamBan ban = new CamBan(this, new BanList(this, log));
    private final CamCrashGuard crashGuard = new CamCrashGuard(this, log);
    private final GlowMark glowMark = new GlowMark(this);
    private final CamLocatorBar locatorBar = new CamLocatorBar(this);
    private final CamBattery battery = new CamBattery(this, playerStore);
    private final CamTimeLimit timeLimit = new CamTimeLimit(this, playerStore);
    private final CamStats stats = new CamStats(settings, messages, playerStore, battery, timeLimit,
            cameraPlayers);
    private final CamLog camLog = new CamLog(this, settings, log, writer);
    private final StartCost startCost = new StartCost(settings, messages, log);
    private final MobTargeting mobTargeting = new MobTargeting(this, sessionTicker, settings, cameraPlayers,
            noCollisionTeam);
    private final MobGaze mobGaze = new MobGaze(this, settings, cameraPlayers);
    private final CamOrbGuard orbGuard = new CamOrbGuard(this, cameraPlayers);
    private final BodyWatch bodyWatch = new BodyWatch(this);
    private final EndWarning endWarning = new EndWarning(this);
    private final BodyAlarm bodyAlarm = new BodyAlarm(this);
    private final CamNudge nudge = new CamNudge(this);
    private final ExitClickGuard exitClickGuard = new ExitClickGuard(settings);
    private final CamSignal signal = new CamSignal(this);
    private final CamAfk afk = new CamAfk(this);
    private final CamBack back = new CamBack(this);
    private final SharedSpots sharedSpots = new SharedSpots(this, log, settings);
    private final SpotViews spotViews = new SpotViews(this, log, settings);
    private final SpotGuestbook guestbook = new SpotGuestbook(this, log);
    private final SpotModeration spotModeration = new SpotModeration(this, new SpotBans(this, log));
    private final JumpCheck jumpCheck = new JumpCheck(this);
    private final CamSpots spots = new CamSpots(this, playerStore, sharedSpots, spotViews, guestbook, jumpCheck);
    private final CamResume resume = new CamResume(this, playerStore, jumpCheck);
    private final CamTour tour = new CamTour(this, log);
    private final TourModeration tourModeration = new TourModeration(this, new TourBans(this, log));
    private final CamScoutGuard scoutGuard = new CamScoutGuard(this);
    private final CamMenu menu = new CamMenu(this);
    private final CamPhotoMode photoMode = new CamPhotoMode(this);
    private final CamSky sky = new CamSky(this);
    private final StartChecks startChecks = new StartChecks(settings, messages, cameraPlayers);
    private final StartDelay startDelay = new StartDelay(this);
    private final CamStarter starter = new CamStarter(this);
    private final CamTrail trail = new CamTrail(this, log, writer);
    private final CamMovementGuard movementGuard = new CamMovementGuard(this);
    private final CamBorderWall borderWall = new CamBorderWall(this);
    private final EssentialsBack essentialsBack = new EssentialsBack();
    private final CamTeleportGuard teleportGuard = new CamTeleportGuard(this);
    private final OwnState ownState = new OwnState(
            (player, data) -> teleportGuard.announce(player, player.getLocation(), data.getBody().getLocation()),
            (player, data) -> teleportGuard.announce(player, data.getBody().getLocation(), player.getLocation()),
            (player, mode) -> FlightAside.changeGameMode(this, player, mode));
    private final CameraMode cameraMode = new CameraMode(this);
    private final CamWebMap webMap = new CamWebMap(this, log);
    private final CamOreHider oreHider = new CamOreHider(this);
    private final CamProgressGuard progressGuard = new CamProgressGuard(this);

    private CamFireGuard camFireGuard;
    private CamHungerGuard camHungerGuard;
    private CamGhastGuard camGhastGuard;
    private CamSulfurCubeGuard camSulfurCubeGuard;
    private CamInventoryGuard camInventoryGuard;
    private DamageMirror damageMirror;
    private BodySpawner bodySpawner;
    private boolean shuttingDown = false;
    /** Whether the start got past the config file and actually set anything up. */
    private boolean startedUp = false;
    /**
     * What has something to do at the start, on {@code /cam reload} and when
     * the plugin is switched off, in the order it does it, see {@link #parts()}.
     */
    private List<PluginPart> parts = List.of();

    @Override
    public void onEnable() {
        shuttingDown = false;
        // A message whose switch says actionbar stands there as long as the
        // client shows a line, and the distance of the action bar waits for it.
        messages.useActionBar(actionBar::warn);
        configFile.saveDefaultFiles();
        // Read before anything is set up, and not left to the first getConfig():
        // Bukkit would answer a file it cannot parse with a stack trace and an
        // empty configuration. A file that cannot be read at all stops the
        // start here - camera mode on settings nobody wrote down is worse than
        // no camera mode, and the file has to be repaired either way. Single
        // values that do not fit are a different matter: they fall back one by
        // one, are listed below, and the plugin starts.
        if (!configFile.readConfigInto(null)) {
            log.log(Level.SEVERE, ChatColor.stripColor(messages.configMessage("config-start-failed")));
            unregisterCommands();
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        camHungerGuard = new CamHungerGuard(this);
        // Created before the values are read, so its own go through the same
        // load and its notes end up in the same report.
        camFireGuard = new CamFireGuard(this, sessionTicker);
        camGhastGuard = new CamGhastGuard(this);
        camSulfurCubeGuard = new CamSulfurCubeGuard(this, sessionTicker);
        camInventoryGuard = new CamInventoryGuard(this, sessionTicker, this::isInCameraMode);
        parts = parts();
        loadConfigValues(null);
        // Geyser and Floodgate are started by now: both come before, see softdepend.
        for (PluginPart part : parts) {
            part.load();
        }
        bodySpawner = new BodySpawner(this, settings, messages, log, cameraPlayers);
        camModeObjective.setUp();
        bodySpawner.removeLeftoverEntities();
        camSulfurCubeGuard.releaseLeftovers();
        warmUpProfileService();
        // Nobody is in camera mode at startup -> remove a team left over.
        noCollisionTeam.deleteNoCollisionTeam();
        // Nobody shows anybody round either: a name tag a crash left hidden comes back.
        guideTeam.delete();
        this.getCommand("cam").setExecutor(new CamCommand(this));
        this.getCommand("cam").setTabCompleter(new CamTabCompleter(this));
        registerListeners();
        // The public spots on the web maps, from now on along with every change.
        sharedSpots.onChange(webMap::changed);
        webMap.start();
        noCollisionTeam.refreshNoCollisionTeam();
        // Before the crash files: what they give back is saved right away,
        // and the note of the outline is to be gone by then.
        glowMark.giveBackOnline();
        locatorBar.giveBackOnline();
        crashGuard.restoreOnline();
        // Started by hand on a running server: for the battery and the
        // cooldowns, everybody online joins now.
        for (Player player : Bukkit.getOnlinePlayers()) {
            battery.onJoin(player);
            timeLimit.onJoin(player);
        }
        startedUp = true;
        getLogger().info("CameraPlugin has been enabled!");
    }

    /** Hands every event handler of camera mode to the server. */
    private void registerListeners() {
        PluginManager pluginManager = this.getServer().getPluginManager();
        SwingStrength swingStrength = new SwingStrength(this, cameraPlayers);
        damageMirror = new DamageMirror(this, swingStrength);
        CamInteractionGuard interactionGuard = new CamInteractionGuard(this);
        CamPotionGuard potionGuard = new CamPotionGuard(this);
        List<Listener> listeners = List.of(
                damageMirror,
                interactionGuard,
                exitClickGuard,
                mobTargeting,
                new CamRegenGuard(cameraPlayers),
                startChecks,
                startDelay,
                new SessionListener(this),
                movementGuard,
                // Before the wall: a teleport that ends camera mode takes the
                // wall down, and the wall then has nothing left to rebuild.
                teleportGuard,
                borderWall,
                nameTag,
                camSulfurCubeGuard,
                bodySpawner,
                camInventoryGuard,
                new CamInventoryLock(cameraPlayers),
                potionGuard,
                flightSpeed,
                crashGuard,
                glowMark,
                locatorBar,
                new SessionTracker(cameraPlayers, tour),
                trail,
                new ExitKey(this),
                afk,
                photoMode,
                sky,
                scoutGuard,
                menu,
                tour,
                tour.guestEvents(),
                sharedSpots,
                guestbook,
                webMap,
                oreHider,
                bedrock,
                new CamCommandFilter(this),
                new CamSuggestionFilter(this));
        for (Listener listener : listeners) {
            pluginManager.registerEvents(listener, this);
        }
        // These register themselves: what they hook into depends on the
        // server.
        new CamKnockbackGuard(this, cameraPlayers).register();
        interactionGuard.register();
        potionGuard.register();
        swingStrength.register();
        damageMirror.watchBursts();
        teleportGuard.watchEssentials();
        EssentialsSigns.watch(this, cameraPlayers::contains);
        mobTargeting.watchWardenAnger();
        tour.watchTickEnd();
        oreHider.register();
        new CamSpawnFilter(this).register();
        progressGuard.register();
        for (PluginPart part : parts) {
            part.start();
        }
    }

    /**
     * The parts of camera mode that have something to do at the start, on
     * {@code /cam reload} or when the plugin is switched off, see
     * {@link PluginPart}, in the order they do it. A part that is not in here
     * is never loaded, started nor stopped.
     *
     * <p>What the order is for: Bedrock is known before anything else is
     * read; the spots are counted after the shares and the restrictions are
     * read; the files of the players are saved after the battery has settled
     * the charge; and the teams go last, when no part of camera mode is left
     * that would show anybody in them.</p>
     */
    private List<PluginPart> parts() {
        return List.of(
                camFireGuard,
                camInventoryGuard,
                camGhastGuard,
                camSulfurCubeGuard,
                borderWall,
                movementGuard,
                mobGaze,
                orbGuard,
                menu,
                bedrock,
                bedrockGlow,
                particles,
                sightGlow,
                nameTag,
                actionBar,
                nightVision,
                oreHider,
                ban,
                sharedSpots,
                spotViews,
                guestbook,
                spotModeration,
                spots,
                timeLimit,
                startCost,
                camLog,
                bodyAlarm,
                nudge,
                signal,
                afk,
                tour,
                tourModeration,
                photoMode,
                scoutGuard,
                startDelay,
                trail,
                // After camera mode has ended for everybody, which settled the
                // batteries in flight and counted the flights.
                battery,
                playerStore,
                preferences,
                resume,
                // No player left in camera mode -> remove the team.
                noCollisionTeam,
                guideTeam);
    }

    /**
     * Touches the profile handling once while the server is still starting.
     *
     * <p>The first time the server works with a skin, Mojang's authlib logs its
     * environment ("Environment[sessionHost=...]"). Without this that line lands
     * in the middle of the game, right after the first /cam, because that is
     * when the body gets the player's head and skin.</p>
     *
     * <p>A bare profile is not enough to set that off - one carrying a texture
     * is, and building the camera head does exactly that. It is therefore built
     * once here and thrown away.</p>
     *
     * <p>The work is framed by two lines of its own, so the authlib line in
     * between reads as part of loading the skins instead of standing there
     * without context.</p>
     *
     * <p>Nothing depends on this, so anything that goes wrong is only reported:
     * at worst the line appears later, as it did before.</p>
     */
    private void warmUpProfileService() {
        logStartupMessage(Level.INFO, "startup-skins-loading", null);
        try {
            CameraHead.create(getLogger());
        } catch (RuntimeException ex) {
            // Purely cosmetic, the log line is not worth a failed start.
            logStartupMessage(Level.WARNING, "startup-skins-failed", ex.toString());
            return;
        }
        logStartupMessage(Level.INFO, "startup-skins-loaded", null);
    }

    /**
     * Writes a startup line from the language file into the console. Its
     * switch in {@code message-settings} or an empty entry switches the line
     * off; {@code {error}} is replaced when a reason is given.
     */
    private void logStartupMessage(Level level, String key, String error) {
        if (!messages.isMessageEnabled(key)) {
            return;
        }
        String text = ChatColor.stripColor(messages.getMessage(key));
        if (text.isEmpty()) {
            return;
        }
        log.log(level, error == null ? text : text.replace("{error}", error));
    }

    @Override
    public void onDisable() {
        shuttingDown = true;
        if (!startedUp) {
            // The start stopped at the config file, so there is nothing set up
            // that would have to be taken down.
            writer.finish();
            return;
        }
        // Before the maps themselves are switched off, which comes after.
        webMap.stop();
        for (Player player : inCameraMode()) {
            exitCameraMode(player, EndReason.SHUTDOWN);
        }
        // Every part, in the order of parts(): the files of the players
        // among them, once camera mode has ended for everybody.
        for (PluginPart part : parts) {
            part.onDisable();
        }
        bodySpawner.removeLeftoverEntities();
        // Whatever of a camera mode is still running: the parts above have
        // stopped their own already.
        sessionTicker.shutdown();
        // Last: everything above may still have handed over a file, and the
        // server must not go down before it is on the disk.
        writer.finish();
        getLogger().info("CameraPlugin has been disabled!");
    }

    /** The config file as it was last read, see {@link ConfigFile#readConfigInto}. */
    @Override
    public FileConfiguration getConfig() {
        return configFile.getConfig();
    }

    /**
     * Reads the config file again, without a player waiting for an answer.
     *
     * <p>Overridden because Bukkit answers a file it cannot parse with an empty
     * configuration and a stack trace in the log: every single setting would
     * quietly fall back to its default, and a {@code /cam reload} would still
     * report success. Here such a file changes nothing, and the reason is said
     * in one line.</p>
     */
    @Override
    public void reloadConfig() {
        configFile.readConfigInto(null);
    }

    /**
     * Reads every value out of the config file and checks the switches of the
     * language file. Then reports a note for each value that did not fit and
     * was replaced, and one for each setting that has no effect, see
     * {@link NoEffectNotes} - in the console and in the chat of
     * {@code initiator}, if there is one.
     */
    private void loadConfigValues(Player initiator) {
        ConfigReader config = new ConfigReader(getConfig());
        configFile.checkLanguage(config);
        settings.load(config);
        CameraHead.use(settings.getCameraHeadTexture());
        if (camFireGuard != null) {
            camFireGuard.loadConfig(config);
        }
        config.warnUnknownKeys(CamSettings.UNLISTED_KEYS);
        List<ConfigIssue> warnings = new ArrayList<>(config.getWarnings());
        warnings.addAll(messages.check());
        configFile.reportConfigWarnings(warnings, initiator);
        configFile.reportConfigNotes(NoEffectNotes.find(getConfig(), config.getWarnings()), initiator);
    }

    /**
     * Reads the config file again and puts everything that depends on it back
     * together.
     *
     * <p>The file is read first, before anybody is disturbed: a file with a
     * mistake in it changes nothing at all then, and whoever is in camera mode
     * stays there.</p>
     *
     * @return whether the reload went through
     */
    public boolean reloadPlugin(Player initiator) {
        if (!configFile.readConfigInto(initiator)) {
            return false;
        }
        for (Player camPlayer : inCameraMode()) {
            messages.sendConfiguredMessage(camPlayer, "reload-exit");
            exitCameraMode(camPlayer, EndReason.RELOAD);
        }
        // What the start asks for may change with the file.
        startDelay.callOffAll("start-delay-cancelled");
        loadConfigValues(initiator);
        // First every part forgets what held for the file as it was, then
        // each reads anew: the spots kept in memory are gone before they are
        // counted again.
        for (PluginPart part : parts) {
            part.onReload();
        }
        for (PluginPart part : parts) {
            part.load();
        }
        webMap.start();
        return true;
    }

    /**
     * Takes the plugin's command out of the list the server answers from.
     *
     * <p>A command out of the plugin.yml stays registered even after the plugin
     * has been switched off, and {@code PluginCommand} then answers it with an
     * exception and a stack trace in the log - before a single line of this
     * plugin is reached, so it cannot be caught from inside. Taken out here, a
     * {@code /cam} is simply an unknown command while the plugin is off, which
     * is the truth.</p>
     *
     * <p>Done by reflection because only Paper hands out that list
     * ({@code Server#getCommandMap()}); the Spigot API the plugin is built
     * against does not have it. Where it is missing nothing happens, and the
     * command keeps answering the way the server means it to.</p>
     */
    private void unregisterCommands() {
        PluginCommand command = getCommand("cam");
        if (command == null) {
            return;
        }
        try {
            Object map = Bukkit.getServer().getClass().getMethod("getCommandMap")
                    .invoke(Bukkit.getServer());
            Object known = map.getClass().getMethod("getKnownCommands").invoke(map);
            if (known instanceof Map<?, ?> commands) {
                // Takes the plain name and every alias with it, whatever they
                // are called.
                commands.values().removeIf(entry -> entry == command);
            }
            if (map instanceof CommandMap commandMap) {
                command.unregister(commandMap);
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            log.log(Level.WARNING, "The command /cam could not be unregistered, so it answers"
                    + " with an error of the server: " + ex);
        }
    }

    // ------------------------------------------------------------------------
    // Camera mode itself
    // ------------------------------------------------------------------------

    /** Puts the body of a start down, see {@link CameraMode#putDownBody}; {@code null} when it cannot stand there. */
    public CameraMode.PutDown putDownBody(Player player) {
        return cameraMode.putDownBody(player);
    }

    /** Takes a body away again whose start did not happen, see {@link CameraMode#takeAway}. */
    public void takeAwayBody(CameraMode.PutDown putDown) {
        cameraMode.takeAway(putDown);
    }

    /** Starts camera mode on the body {@link #putDownBody} has put down in this tick. */
    public void enterCameraMode(Player player, CameraMode.PutDown putDown) {
        cameraMode.enterCameraMode(player, putDown);
    }

    /** Everybody in camera mode, in the order to end it for all of them, see {@link CamTour#followersFirst}. */
    private List<Player> inCameraMode() {
        List<Player> players = new ArrayList<>();
        for (UUID playerId : cameraPlayers.ids()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) {
                players.add(player);
            }
        }
        return tour.followersFirst(players);
    }

    /** Ends camera mode, with the sound that goes with the reason. */
    public void exitCameraMode(Player player, EndReason reason) {
        cameraMode.exitCameraMode(player, reason);
    }

    /** The game mode and the flight of a player a teleport takes out of camera mode. */
    public OwnState getOwnState() {
        return ownState;
    }

    /** Ends camera mode for a player being teleported away, see {@link CameraMode#exitCameraModeForTeleport}. */
    public void exitCameraModeForTeleport(Player player) {
        cameraMode.exitCameraModeForTeleport(player);
    }

    /** Ends camera mode for a player whose body loses its world, see {@link CameraMode#exitCameraModeWithoutWorld}. */
    public void exitCameraModeWithoutWorld(Player player) {
        cameraMode.exitCameraModeWithoutWorld(player);
    }

    public boolean isInCameraMode(Player player) {
        return cameraPlayers.contains(player.getUniqueId());
    }

    // ------------------------------------------------------------------------
    // The parts, for each other
    // ------------------------------------------------------------------------

    /** Whether the plugin is being switched off right now. */
    public boolean isShuttingDown() {
        return shuttingDown;
    }

    public CamSettings getSettings() {
        return settings;
    }

    public Messages getMessages() {
        return messages;
    }

    public BedrockPlayers getBedrock() {
        return bedrock;
    }

    public CameraPlayers getCameraPlayers() {
        return cameraPlayers;
    }

    /** The tick of each camera mode, see {@link SessionTicker}. */
    public SessionTicker getSessionTicker() {
        return sessionTicker;
    }

    public BodySpawner getBodySpawner() {
        return bodySpawner;
    }

    public BodyWatch getBodyWatch() {
        return bodyWatch;
    }

    public MobTargeting getMobTargeting() {
        return mobTargeting;
    }

    public CamOrbGuard getOrbGuard() {
        return orbGuard;
    }

    public CamParticles getParticles() {
        return particles;
    }

    public SightGlow getSightGlow() {
        return sightGlow;
    }

    public CamNameTag getNameTag() {
        return nameTag;
    }

    public CamActionBar getActionBar() {
        return actionBar;
    }

    public CamFlightSpeed getFlightSpeed() {
        return flightSpeed;
    }

    public CamNightVision getNightVision() {
        return nightVision;
    }

    public CamList getCamList() {
        return camList;
    }

    public CamListTeleport getListTeleport() {
        return listTeleport;
    }

    public CamStop getStop() {
        return stop;
    }

    public CamBan getBan() {
        return ban;
    }

    public SpotModeration getSpotModeration() {
        return spotModeration;
    }

    public CamCrashGuard getCrashGuard() {
        return crashGuard;
    }

    public GlowMark getGlowMark() {
        return glowMark;
    }

    public CamLocatorBar getLocatorBar() {
        return locatorBar;
    }

    public CamFireGuard getFireGuard() {
        return camFireGuard;
    }

    public CamHungerGuard getHungerGuard() {
        return camHungerGuard;
    }

    public CamGhastGuard getGhastGuard() {
        return camGhastGuard;
    }

    public CamSulfurCubeGuard getSulfurCubeGuard() {
        return camSulfurCubeGuard;
    }

    /** The hits on the bodies, passed on to their players; {@code null} until the listeners are registered. */
    public DamageMirror getDamageMirror() {
        return damageMirror;
    }

    public CamInventoryGuard getInventoryGuard() {
        return camInventoryGuard;
    }

    public GuideTeam getGuideTeam() {
        return guideTeam;
    }

    public NoCollisionTeam getNoCollisionTeam() {
        return noCollisionTeam;
    }

    public CamVisibility getVisibility() {
        return visibility;
    }

    public CamModeObjective getCamModeObjective() {
        return camModeObjective;
    }

    public CamTimeLimit getTimeLimit() {
        return timeLimit;
    }

    public EndWarning getEndWarning() {
        return endWarning;
    }

    public BodyAlarm getBodyAlarm() {
        return bodyAlarm;
    }

    public CamNudge getNudge() {
        return nudge;
    }

    public ExitClickGuard getExitClickGuard() {
        return exitClickGuard;
    }

    public CamSignal getSignal() {
        return signal;
    }

    public CamAfk getAfk() {
        return afk;
    }

    public CamBack getBack() {
        return back;
    }

    public SpotGuestbook getGuestbook() {
        return guestbook;
    }

    public CamSpots getSpots() {
        return spots;
    }

    public CamWebMap getWebMap() {
        return webMap;
    }

    public CamOreHider getOreHider() {
        return oreHider;
    }

    public CamTour getTour() {
        return tour;
    }

    public TourModeration getTourModeration() {
        return tourModeration;
    }

    public CamResume getResume() {
        return resume;
    }

    public CamScoutGuard getScoutGuard() {
        return scoutGuard;
    }

    public CamMenu getMenu() {
        return menu;
    }

    public CamPreferences getPreferences() {
        return preferences;
    }


    public CamPhotoMode getPhotoMode() {
        return photoMode;
    }

    public CamSky getSky() {
        return sky;
    }

    public StartChecks getStartChecks() {
        return startChecks;
    }

    public StartDelay getStartDelay() {
        return startDelay;
    }

    public CamStarter getStarter() {
        return starter;
    }

    public CamTrail getTrail() {
        return trail;
    }

    public PlayerStore getPlayerStore() {
        return playerStore;
    }

    public CamBattery getBattery() {
        return battery;
    }

    public CamStats getStats() {
        return stats;
    }

    public CamLog getCamLog() {
        return camLog;
    }

    public StartCost getStartCost() {
        return startCost;
    }

    public CamMovementGuard getMovementGuard() {
        return movementGuard;
    }

    public CamBorderWall getBorderWall() {
        return borderWall;
    }

    public CamProgressGuard getProgressGuard() {
        return progressGuard;
    }

    public EssentialsBack getEssentialsBack() {
        return essentialsBack;
    }

    public CamTeleportGuard getTeleportGuard() {
        return teleportGuard;
    }
}
