package io.github.sirschrolli.kingdomsatwar.rules;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/**
 * Die Weltmodi (seit 2.0): Beim Erstellen einer Welt wählt man zwischen <b>Standard</b>, <b>Hardcore</b>, <b>Kreativ</b>
 * und <b>Vampir</b> (das Fenster: {@code client.world.WorldModeButton}). Hardcore und Kreativ sind die Spielmodi des Spiels;
 * Vampir ist Standard mit Vampiren (siehe {@link io.github.sirschrolli.kingdomsatwar.vampire.Vampirism}).
 *
 * <p>Der Vampir-Modus kommt als Spielregel {@code kingdomsatwar:vampire_mode} aus dem Fenster in die neue Welt (auf einem
 * Server: die Einstellung {@code vampireModeForNewWorlds}) und wird beim ersten Start festgeschrieben – danach lässt er sich
 * nicht mehr umstellen; stellt jemand die Spielregel um, springt sie zurück.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class WorldModes {
    public static final DeferredRegister<GameRule<?>> GAME_RULES = DeferredRegister.create(Registries.GAME_RULE, KingdomsAtWar.MODID);
    /** Vampir-Modus: nachts jagen Vampire, und wen sie töten, der wird selbst einer. */
    public static final DeferredHolder<GameRule<?>, GameRule<Boolean>> VAMPIRE_MODE = GAME_RULES.register("vampire_mode",
            () -> new GameRule<>(GameRuleCategory.MISC, GameRuleType.BOOL, BoolArgumentType.bool(), GameRuleTypeVisitor::visitBoolean,
                    Codec.BOOL, on -> on ? 1 : 0, false, FeatureFlagSet.of()));

    static final String STANDARD = "standard";
    static final String VAMPIRE = "vampire";

    private WorldModes() {}

    /** Ist diese Welt im Vampir-Modus? (Solange sie noch nicht festgeschrieben ist: was die Spielregel sagt.) */
    public static boolean vampire(@Nullable MinecraftServer server) {
        if (server == null) {
            return false;
        }
        String mode = server.overworld().getData(ModAttachments.WORLD_MODE);
        return mode.isEmpty() ? server.getGameRules().get(VAMPIRE_MODE.get()) : VAMPIRE.equals(mode);
    }

    /** Dasselbe für eine Welt (auf dem Server; im Spiel selbst immer {@code false}). */
    public static boolean vampire(Level level) {
        return level instanceof ServerLevel server && vampire(server.getServer());
    }

    /**
     * Schreibt den Modus fest: beim ersten Start aus der Spielregel (oder der Einstellung für neue Welten), danach folgt die
     * Spielregel der Welt.
     */
    public static void settle(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        String mode = overworld.getData(ModAttachments.WORLD_MODE);
        boolean rule = server.getGameRules().get(VAMPIRE_MODE.get());
        if (mode.isEmpty()) {
            boolean vampire = rule || ModServerConfig.VAMPIRE_MODE_FOR_NEW_WORLDS.getAsBoolean();
            overworld.setData(ModAttachments.WORLD_MODE, vampire ? VAMPIRE : STANDARD);
            if (vampire != rule) {
                server.getGameRules().set(VAMPIRE_MODE.get(), vampire, server);
            }
            KingdomsAtWar.LOGGER.info("[Welt] Modus festgeschrieben: {}", vampire ? "Vampir" : "Standard");
        } else if (rule != VAMPIRE.equals(mode)) {
            server.getGameRules().set(VAMPIRE_MODE.get(), VAMPIRE.equals(mode), server);
        }
    }

    /** Stellt den Modus um (nur für Tests und die Vorführung – sonst steht er mit der Welt fest). */
    public static void force(MinecraftServer server, boolean vampire) {
        server.overworld().setData(ModAttachments.WORLD_MODE, vampire ? VAMPIRE : STANDARD);
        server.getGameRules().set(VAMPIRE_MODE.get(), vampire, server);
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        settle(event.getServer());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 100 == 0) {
            settle(event.getServer());
        }
    }
}
