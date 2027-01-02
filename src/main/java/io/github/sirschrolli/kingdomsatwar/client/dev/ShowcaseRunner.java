package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.logging.LogUtils;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.FileUtil;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractBlockScreenEffectEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.slf4j.Logger;

/**
 * Nur für die Entwicklung: erzeugt automatisch eine Testwelt, baut Szenen auf und macht Screenshots.
 *
 * <p>Aktiv ausschließlich mit der JVM-Option {@code -Dkingdomsatwar.showcase=<szenen>} (z. B. {@code blocks,items}).
 * Im normalen Spiel passiert hier nichts.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class ShowcaseRunner {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String SCENES = System.getProperty("kingdomsatwar.showcase");

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static boolean worldRequested;
    /** Hand ausblenden (für Bilder mit Anzeige, aber ohne leere Hand im Bild). */
    static boolean hideHand;
    /** Für Bilder der Hand ohne Anzeigen: Alle Schichten der Anzeige (Leiste, Herzen, Fadenkreuz …) bleiben weg, die Hand nicht. */
    static boolean bareHud;
    private static boolean scenesQueued;
    private static int waitTicks;
    private static int stepTicks;

    private ShowcaseRunner() {}

    public static boolean enabled() {
        return SCENES != null && !SCENES.isBlank();
    }

    /**
     * Fügt Schritte direkt hinter dem gerade laufenden ein (für Szenen, deren Ablauf erst beim Spielen feststeht, z. B.
     * je Gebäude eines Dorfs ein Bild). Nur aus einem laufenden Schritt heraus aufrufen.
     */
    static void insertSteps(Deque<Step> extra) {
        Step current = STEPS.poll();
        java.util.Iterator<Step> reversed = extra.descendingIterator();
        while (reversed.hasNext()) {
            STEPS.addFirst(reversed.next());
        }
        if (current != null) {
            STEPS.addFirst(current);
        }
    }

    @SubscribeEvent
    static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!enabled() || worldRequested || !(event.getScreen() instanceof TitleScreen title)) {
            return;
        }
        worldRequested = true;
        Minecraft minecraft = Minecraft.getInstance();
        if (!MovedWorldShowcase.FOLDER.isBlank()) {
            LOGGER.info("[Showcase] Öffne die alte Welt '{}'", MovedWorldShowcase.FOLDER);
            minecraft.execute(() -> minecraft.createWorldOpenFlows().openWorld(MovedWorldShowcase.FOLDER, () -> LOGGER.error("[Showcase] Die alte Welt ging nicht auf")));
            return;
        }
        boolean flat = !(SCENES.contains("dorf_ruine") || SCENES.contains("wale_meer") || SCENES.contains("wale_tiefe") || SCENES.contains("terrain") || SCENES.contains("lair") || SCENES.contains("seal") || SCENES.contains("tower")
                || SCENES.contains("magefight") || SCENES.contains("biome") || SCENES.contains("villages") || SCENES.contains("worldsite")
                || SCENES.contains("wonder_") || SCENES.contains("endbiome")
                || SCENES.contains("castleworld") || SCENES.contains("conquest") || SCENES.contains("burgkampf") || SCENES.contains("thronsaal") || SCENES.contains("reiche") || SCENES.contains("reichswelt") || SCENES.contains("grenzen") || SCENES.contains("grenzland") || SCENES.contains("verhandeln") || SCENES.contains("mehrspieler") || SCENES.contains("herrschen") || SCENES.contains("turnier") || SCENES.contains("heerlager")
                || SCENES.contains("crystals") || SCENES.contains("atoll") || SCENES.contains("seafloor") || SCENES.contains("forge_boss") || SCENES.contains("ignara_boss")
                || SCENES.contains("phasmor_boss") || SCENES.contains("star_boss") || SCENES.contains("anni_boss") || SCENES.contains("boss_arena")
                || SCENES.contains("creator_boss") || SCENES.contains("creator_melee") || SCENES.contains("kaw_reise")
                || SCENES.contains("herold") || SCENES.contains("karawane") || SCENES.contains("steckbrief") || SCENES.contains("questreihen")
                || SCENES.contains("blutmond") || SCENES.contains("jahreszeiten") || SCENES.contains("meteor") || SCENES.contains("dorffest")
                || SCENES.contains("haendler") || SCENES.contains("vulkan_suche") || SCENES.contains("klangreise") || SCENES.contains("klangruhe") || SCENES.contains("klangwelt") || SCENES.contains("feld_karte"));
        try {
            String folder = FileUtil.findAvailableName(minecraft.getLevelSource().getBaseDir(), "Showcase", "");
            LevelSettings settings = new LevelSettings("Showcase", GameType.CREATIVE,
                    new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
            // Bauwerke: in echten Welten immer, in der flachen Testwelt nur für Szenen, die sie brauchen (z. B. Dörfer)
            boolean structures = !flat || SCENES.contains("village") || SCENES.contains("citadel") || SCENES.contains("nyxar")
                    || SCENES.contains("siteworld") || SCENES.contains("void_throne") || SCENES.contains("forge_boss") || SCENES.contains("ignara_boss") || SCENES.contains("star_boss")
                    || SCENES.contains("phasmor_boss") || SCENES.contains("abyss_hoard") || SCENES.contains("boss_arena") || SCENES.contains("kraken")
                    || SCENES.contains("sea_witch") || SCENES.contains("soul_shepherd") || SCENES.contains("star_weaver")
                    || SCENES.contains("hour_warden");
            WorldOptions options = new WorldOptions("kingdoms at war".hashCode(), structures, false);
            WorldOpenFlows flows = minecraft.createWorldOpenFlows();
            LOGGER.info("[Showcase] Erzeuge Welt '{}' (flach: {})", folder, flat);
            flows.createFreshLevel(folder, settings, options,
                    flat ? WorldPresets::createTestWorldDimensions : WorldPresets::createNormalWorldDimensions, title);
        } catch (IOException e) {
            LOGGER.error("[Showcase] Welt konnte nicht erzeugt werden", e);
        }
    }

    @SubscribeEvent
    static void onRenderGuiLayer(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre event) {
        if (enabled() && bareHud && !event.getName().getPath().equals("final_blow")) {
            event.setCanceled(true);
        }
    }

    /** Wann die Welt anhalten soll (Spielzeit der Oberwelt). */
    private static volatile long freezeAt = Long.MAX_VALUE;
    private static boolean freezeHooked;

    /**
     * Hält die Welt an, sobald die Spielzeit {@code at} erreicht ist – auf dem Server und damit auch beim Zuschauer: Flug, Funken,
     * Rauch und Staub stehen still (seit 2.4.2). So ist genau der richtige Augenblick im Bild, egal wie langsam der Rechner zeichnet.
     * Was der Zuschauer erst zeigt, wenn er weiterrechnet (Funken eines eben eingetroffenen Einschlags), braucht ein paar Ticks
     * Vorlauf. Weiter geht es mit {@link Step#thaw()}.
     */
    public static void freezeAt(long at) {
        freezeAt = at;
        if (!freezeHooked) {
            freezeHooked = true;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, event -> {
                if (event.getServer().overworld().getGameTime() >= freezeAt) {
                    freezeAt = Long.MAX_VALUE;
                    event.getServer().tickRateManager().setFrozen(true);
                }
            });
        }
    }

    /** Zwischenbilder für Zeitlupen: So weit zwischen dem vorigen und diesem Tick wird gezeichnet (NaN: wie das Spiel es will). */
    static float between = Float.NaN;

    /**
     * Die Uhr des Spiels für Zwischenbilder: Sie zeigt den Augenblick zwischen zwei Ticks, den die Aufnahme haben will. Sie muss schon stimmen, wenn das Spiel die
     * Wesen und Teilchen für das Bild einsammelt – das geschieht vor {@link RenderFrameEvent.Pre}; bis 1.1.2027 standen sie in den Zwischenbildern deshalb still.
     */
    private static final class FilmClock extends net.minecraft.client.DeltaTracker.Timer {
        FilmClock() {
            super(20.0f, 0L, mspt -> mspt);
        }

        @Override
        public float getGameTimeDeltaPartialTick(boolean anyway) {
            return Float.isNaN(between) ? super.getGameTimeDeltaPartialTick(anyway) : between;
        }
    }

    /** Setzt die {@link FilmClock} ein (einmal; sie übernimmt den Stand der alten Uhr). */
    private static void filmClock(Minecraft minecraft) {
        net.minecraft.client.DeltaTracker old = minecraft.getDeltaTracker();
        if (old instanceof FilmClock) {
            return;
        }
        try {
            FilmClock clock = new FilmClock();
            for (java.lang.reflect.Field field : net.minecraft.client.DeltaTracker.Timer.class.getDeclaredFields()) {
                if (!java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    field.set(clock, field.get(old));
                }
            }
            int set = 0;
            for (java.lang.reflect.Field field : Minecraft.class.getDeclaredFields()) {
                if (field.getType() == net.minecraft.client.DeltaTracker.Timer.class) {
                    field.setAccessible(true);
                    field.set(minecraft, clock);
                    set++;
                }
            }
            LOGGER.info("[Showcase] Filmuhr eingesetzt ({} Stelle, gilt: {})", set, minecraft.getDeltaTracker() == clock);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.error("[Showcase] Zwischenbilder gehen nicht", e);
        }
    }

    /** Wie viele Bilder schon gezeichnet sind (ein langsamer Rechner rechnet mehrere Ticks je Bild). */
    private static long frames;

    @SubscribeEvent
    static void onRenderFrame(RenderFrameEvent.Post event) {
        frames++;
    }

    @SubscribeEvent
    static void onRenderHand(net.neoforged.neoforge.client.event.RenderHandEvent event) {
        if (enabled() && hideHand) {
            event.setCanceled(true);
        }
    }

    /** In der Vorführung kein Flammenbild vor den Augen: Die Bilder sollen den Kampf zeigen, nicht den brennenden Spieler. */
    @SubscribeEvent
    static void onScreenEffect(ExtractBlockScreenEffectEvent event) {
        if (enabled() && event.getOverlayType() == ExtractBlockScreenEffectEvent.OverlayType.FIRE) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        if (!enabled()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        // fehlende Übersetzungen der Mod im Protokoll (nach jedem Neuladen der Ressourcen wieder einhängen)
        if (!(net.minecraft.locale.Language.getInstance() instanceof MissingKeys)) {
            net.minecraft.locale.Language.inject(new MissingKeys(net.minecraft.locale.Language.getInstance()));
        }
        if (minecraft.level == null || minecraft.player == null || minecraft.getSingleplayerServer() == null) {
            return;
        }
        if (!scenesQueued) {
            scenesQueued = true;
            Showcase.queue(SCENES, STEPS);
            LOGGER.info("[Showcase] {} Schritte geplant", STEPS.size());
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        Step step = STEPS.peek();
        if (step == null) {
            return;
        }
        stepTicks++;
        if (step.run(minecraft, stepTicks)) {
            STEPS.poll();
            stepTicks = 0;
        }
    }

    /** Meldet jeden Schlüssel der Mod, der angezeigt werden soll, aber keine Übersetzung hat (einmal je Schlüssel). */
    private static final class MissingKeys extends net.minecraft.locale.Language {
        private final net.minecraft.locale.Language inner;
        private final java.util.Set<String> reported = java.util.concurrent.ConcurrentHashMap.newKeySet();

        MissingKeys(net.minecraft.locale.Language inner) {
            this.inner = inner;
        }

        @Override
        public String getOrDefault(String key, String fallback) {
            if (key.contains(KingdomsAtWar.MODID) && !this.inner.has(key) && this.reported.add(key)) {
                LOGGER.warn("[Showcase] Übersetzung fehlt: {}", key);
            }
            return this.inner.getOrDefault(key, fallback);
        }

        @Override
        public boolean has(String key) {
            return this.inner.has(key);
        }

        @Override
        public boolean isDefaultRightToLeft() {
            return this.inner.isDefaultRightToLeft();
        }

        @Override
        public net.minecraft.util.FormattedCharSequence getVisualOrder(net.minecraft.network.chat.FormattedText text) {
            return this.inner.getVisualOrder(text);
        }
    }

    /** Ein Schritt im Ablauf. Gibt {@code true} zurück, wenn er fertig ist. */
    @FunctionalInterface
    public interface Step {
        boolean run(Minecraft minecraft, int ticksInStep);

        static Step once(Consumer<Minecraft> action) {
            return (minecraft, ticks) -> {
                action.accept(minecraft);
                return true;
            };
        }

        static Step server(Consumer<ServerLevel> action) {
            return once(minecraft -> {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> action.accept(server.overworld()));
            });
        }

        static Step command(String command) {
            return once(minecraft -> minecraft.player.connection.sendCommand(command));
        }

        static Step waitTicks(int ticks) {
            return once(minecraft -> waitTicks = ticks);
        }

        /** Wartet, bis alle sichtbaren Chunks gebaut sind (höchstens {@code maxTicks}). */
        static Step waitForChunks(int maxTicks) {
            return (minecraft, ticks) -> ticks > maxTicks || (ticks > 20 && minecraft.levelRenderer.hasRenderedAllSections());
        }

        static Step until(BooleanSupplier condition, int maxTicks) {
            return (minecraft, ticks) -> ticks > maxTicks || condition.getAsBoolean();
        }

        /** Wartet, bis die Welt auch beim Zuschauer steht (siehe {@link ShowcaseRunner#freezeAt}). */
        static Step frozen() {
            return until(() -> Minecraft.getInstance().level != null && Minecraft.getInstance().level.tickRateManager().isFrozen(), 600);
        }

        /** Die angehaltene Welt läuft weiter (und der nächste Schritt wartet, bis sie es auch beim Zuschauer tut). */
        static Step thaw() {
            return (minecraft, ticks) -> {
                if (ticks == 1) {
                    var server = minecraft.getSingleplayerServer();
                    server.execute(() -> server.tickRateManager().setFrozen(false));
                }
                return ticks > 200 || minecraft.level != null && !minecraft.level.tickRateManager().isFrozen();
            };
        }

        static Step hud(boolean visible) {
            return once(minecraft -> {
                if (minecraft.gui.hud.isHidden() == visible) {
                    minecraft.gui.hud.toggle();
                }
                // Chat leeren und ausblenden, solange Screenshots entstehen (Befehlsrückmeldungen kämen sonst ins Bild)
                minecraft.options.chatVisibility().set(visible
                        ? net.minecraft.world.entity.player.ChatVisiblity.FULL
                        : net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
                if (!visible) {
                    minecraft.gui.hud.getChat().clearMessages(false);
                }
                // was der Chat empfängt, hängt an dieser Einstellung – auch auf dem Server, der sonst keine Nachrichten mehr schickt
                minecraft.options.broadcastOptions();
                if (minecraft.player != null) {
                    minecraft.player.refreshChatAbilities();
                }
            });
        }

        static Step screen(java.util.function.Function<Minecraft, Screen> factory) {
            return once(minecraft -> minecraft.gui.setScreen(factory.apply(minecraft)));
        }

        /** Nur diese Bilder der Angriffsreihen ({@code -Dkingdomsatwar.shots=a,b,c}); ohne Angabe alle. */
        static boolean wanted(String shot) {
            String only = System.getProperty("kingdomsatwar.shots", "");
            if (only.isBlank()) {
                return true;
            }
            for (String name : only.split(",")) {
                if (name.trim().equals(shot)) {
                    return true;
                }
            }
            return false;
        }

        static Step screenshot(String name) {
            return screenshot(name, false);
        }

        /** Wie {@link #screenshot(String)}; mit {@code toasts} bleibt ein eben erzielter Fortschritt im Bild. */
        static Step screenshot(String name, boolean toasts) {
            // drei Ticks und zwei gezeichnete Bilder warten, damit Änderungen (HUD aus, Chat geleert, was eben geschah) sicher
            // im Bild angekommen sind – sonst hielte der Screenshot das vorige Bild fest
            long[] since = {-1L};
            return (minecraft, ticks) -> {
                if (since[0] < 0) {
                    since[0] = frames;
                }
                if (ticks < 3 || frames - since[0] < 2) {
                    // Hinweise wie „Rezept freigeschaltet“ gehören nicht ins Bild
                    if (!toasts) {
                        minecraft.gui.toastManager().clear();
                    }
                    return false;
                }
                LOGGER.info("[Showcase] Screenshot {}", name);
                Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1,
                        message -> LOGGER.info("[Showcase] {}", message.getString()));
                return true;
            };
        }

        /**
         * Nimmt eine Bildfolge auf (für Videos): Das Spiel steht still ({@code /tick freeze}); für jedes Bild läuft genau
         * ein Spieltick ({@code /tick step 1}), dann wird – nach zwei gezeichneten Bildern – ein Screenshot gemacht.
         * So entsteht bei 20 Bildern je Sekunde ein Video in Echtzeit, egal wie langsam der Rechner zeichnet.
         * {@code beforeFrame} läuft vor jedem Tick (z. B. um die Kamera nachzuführen).
         */
        static Step record(String name, int frames, Consumer<Minecraft> beforeFrame) {
            int[] state = new int[3];   // Bild, Phase, Wartezeit
            return (minecraft, ticks) -> {
                switch (state[1]) {
                    case 0 -> {
                        if (state[0] == 0) {
                            minecraft.player.connection.sendCommand("tick freeze");
                        }
                        beforeFrame.accept(minecraft);
                        minecraft.player.connection.sendCommand("tick step 1");
                        state[1] = 1;
                        state[2] = 0;
                    }
                    case 1 -> {
                        if (++state[2] >= 3) {
                            state[1] = 2;
                        }
                    }
                    default -> {
                        Screenshot.grab(minecraft.gameDirectory, String.format(java.util.Locale.ROOT, "%s_%04d.png", name, state[0]),
                                minecraft.gameRenderer.mainRenderTarget(), 1, message -> { });
                        state[0]++;
                        state[1] = 0;
                    }
                }
                if (state[0] >= frames) {
                    minecraft.player.connection.sendCommand("tick unfreeze");
                    LOGGER.info("[Showcase] Bildfolge {} fertig ({} Bilder)", name, frames);
                    return true;
                }
                return false;
            };
        }

        /**
         * Wie {@link #record}, aber mit Zeitlupe: Tick {@code f} wird in {@code parts(f)} Bilder geteilt. {@code before} läuft vor jedem Tick, {@code picture} vor
         * jedem Bild (mit der Zeit in Ticks, auch dazwischen).
         */
        static Step record(String name, int ticks, java.util.function.IntConsumer before, java.util.function.IntUnaryOperator parts, java.util.function.DoubleConsumer picture) {
            int[] state = new int[5];   // Tick, Teilbild, Phase, Bild, Wartezeit
            long[] drawn = {0L};
            return (minecraft, t) -> {
                switch (state[2]) {
                    case 0 -> {
                        if (state[0] == 0) {
                            filmClock(minecraft);
                            minecraft.player.connection.sendCommand("tick freeze");
                        }
                        between = 1.0f;
                        before.accept(state[0]);
                        minecraft.player.connection.sendCommand("tick step 1");
                        state[2] = 1;
                        state[4] = 0;
                    }
                    case 1 -> {
                        if (++state[4] >= 3) {
                            state[1] = 0;
                            state[2] = 2;
                        }
                    }
                    case 2 -> {
                        between = (state[1] + 1) / (float) Math.max(1, parts.applyAsInt(state[0]));
                        picture.accept(state[0] - 1.0 + between);
                        drawn[0] = ShowcaseRunner.frames;
                        state[2] = 3;
                    }
                    default -> {
                        if (ShowcaseRunner.frames - drawn[0] >= 2L) {
                            Screenshot.grab(minecraft.gameDirectory, String.format(java.util.Locale.ROOT, "%s_%04d.png", name, state[3]++),
                                    minecraft.gameRenderer.mainRenderTarget(), 1, message -> { });
                            state[2] = 2;
                            if (++state[1] >= Math.max(1, parts.applyAsInt(state[0]))) {
                                state[0]++;
                                state[2] = 0;
                            }
                        }
                    }
                }
                if (state[0] >= ticks) {
                    between = Float.NaN;
                    minecraft.player.connection.sendCommand("tick unfreeze");
                    LOGGER.info("[Showcase] Bildfolge {} fertig ({} Bilder)", name, state[3]);
                    return true;
                }
                return false;
            };
        }

        static Step quit() {
            return once(minecraft -> {
                LOGGER.info("[Showcase] Fertig, beende das Spiel");
                minecraft.stop();
            });
        }
    }
}
