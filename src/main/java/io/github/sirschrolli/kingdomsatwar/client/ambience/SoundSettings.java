package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Der eigene Regler der Biom-Klänge (seit 0.79): In „Optionen → Musik &amp; Geräusche“ steht unter den Reglern von Minecraft
 * eine Zeile „Kingdoms at War“ mit dem Regler <b>Biom-Klänge</b> (0 % = aus). Er schreibt denselben Wert wie die Einstellung
 * der Mod ({@link ModClientConfig#BIOME_AMBIENCE_VOLUME}) und wirkt sofort – die Klangwelten hängen damit nicht mehr am
 * Regler „Umgebung“. Darunter die Schalter <b>Musik der Welten</b> (seit 4.0.10, {@link ModClientConfig#WORLD_MUSIC}) und
 * <b>Musik der Kämpfe</b> (seit 4.0.11, {@link ModClientConfig#BATTLE_MUSIC}); seit 2.0 auch <b>Kopfhörer</b> und <b>Unheimliche Klänge</b>.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class SoundSettings {
    private static boolean loading;
    private static final OptionInstance<Double> BIOME_VOLUME = new OptionInstance<>("kingdomsatwar.options.biomeAmbience",
            OptionInstance.cachedConstantTooltip(Component.translatable("kingdomsatwar.options.biomeAmbience.tooltip")),
            SoundSettings::label, OptionInstance.UnitDouble.INSTANCE, 0.7, value -> {
                if (!loading) {
                    store(value);
                }
            });
    private static final OptionInstance<Boolean> WORLD_MUSIC = OptionInstance.createBoolean("kingdomsatwar.options.worldMusic",
            OptionInstance.cachedConstantTooltip(Component.translatable("kingdomsatwar.options.worldMusic.tooltip")), true, value -> {
                if (!loading) {
                    storeMusic(ModClientConfig.WORLD_MUSIC, value);
                }
            });
    private static final OptionInstance<Boolean> BATTLE_MUSIC = OptionInstance.createBoolean("kingdomsatwar.options.battleMusic",
            OptionInstance.cachedConstantTooltip(Component.translatable("kingdomsatwar.options.battleMusic.tooltip")), true, value -> {
                if (!loading) {
                    storeMusic(ModClientConfig.BATTLE_MUSIC, value);
                }
            });
    /** Raumklang (seit 1.0 Beta 17): schaltet auch „Richtungsabhängiger Ton“ von Minecraft mit um. */
    private static final OptionInstance<Boolean> SPATIAL = OptionInstance.createBoolean("kingdomsatwar.options.spatialSound",
            OptionInstance.cachedConstantTooltip(Component.translatable("kingdomsatwar.options.spatialSound.tooltip")), true, value -> {
                if (!loading) {
                    io.github.sirschrolli.kingdomsatwar.client.sound.SpatialSound.set(value);
                }
            });

    /** Kopfhörer oder Lautsprecher (seit 2.0). */
    private static final OptionInstance<Boolean> HEADPHONES = OptionInstance.createBoolean("kingdomsatwar.options.headphones",
            OptionInstance.cachedConstantTooltip(Component.translatable("kingdomsatwar.options.headphones.tooltip")), true, value -> {
                if (!loading) {
                    io.github.sirschrolli.kingdomsatwar.client.sound.SpatialSound.headphones(value);
                }
            });
    /** Unheimliche Klänge (seit 2.0): wer sich nicht gruseln mag, schaltet sie ab – in Höhlen wie in allen anderen Welten. */
    private static final OptionInstance<Boolean> SCARES = OptionInstance.createBoolean("kingdomsatwar.options.caveScares",
            OptionInstance.cachedConstantTooltip(Component.translatable("kingdomsatwar.options.caveScares.tooltip")), true, value -> {
                if (!loading) {
                    storeMusic(ModClientConfig.CAVE_SCARES, value);
                }
            });

    private SoundSettings() {}

    @SubscribeEvent
    static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof SoundOptionsScreen screen)) {
            return;
        }
        for (GuiEventListener child : screen.children()) {
            if (child instanceof OptionsList list) {
                loading = true;
                try {
                    BIOME_VOLUME.set(current());
                    WORLD_MUSIC.set(currentMusic(ModClientConfig.WORLD_MUSIC));
                    BATTLE_MUSIC.set(currentMusic(ModClientConfig.BATTLE_MUSIC));
                    SPATIAL.set(currentMusic(ModClientConfig.SPATIAL_SOUND));
                    SCARES.set(currentMusic(ModClientConfig.CAVE_SCARES));
                    HEADPHONES.set(currentMusic(ModClientConfig.HEADPHONES));
                } finally {
                    loading = false;
                }
                list.addHeader(Component.translatable("kingdomsatwar.options.sounds"));
                list.addSmall(SPATIAL, HEADPHONES);
                list.addBig(BIOME_VOLUME);
                list.addBig(SCARES);
                list.addSmall(WORLD_MUSIC, BATTLE_MUSIC);
                return;
            }
        }
    }

    private static Component label(Component caption, double value) {
        int percent = (int) Math.round(value * 100.0);
        return percent == 0 ? Options.genericValueLabel(caption, CommonComponents.OPTION_OFF)
                : Component.translatable("options.percent_value", caption, percent);
    }

    /** Der Wert aus den Einstellungen der Mod (0 – 1); sind sie noch nicht geladen, der Standard. */
    private static double current() {
        try {
            return ModClientConfig.BIOME_AMBIENCE.get() ? ModClientConfig.BIOME_AMBIENCE_VOLUME.get() / 100.0 : 0.0;
        } catch (IllegalStateException e) {
            return 0.7;
        }
    }

    private static boolean currentMusic(net.neoforged.neoforge.common.ModConfigSpec.BooleanValue option) {
        try {
            return option.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    private static void storeMusic(net.neoforged.neoforge.common.ModConfigSpec.BooleanValue option, boolean value) {
        try {
            option.set(value);
            option.save();
        } catch (IllegalStateException e) {
            KingdomsAtWar.LOGGER.debug("Einstellungen noch nicht geladen – Schalter der Musik nicht gespeichert");
        }
    }

    private static void store(double value) {
        try {
            int percent = (int) Math.round(value * 100.0);
            ModClientConfig.BIOME_AMBIENCE_VOLUME.set(percent);
            ModClientConfig.BIOME_AMBIENCE_VOLUME.save();
            if (percent > 0 && !ModClientConfig.BIOME_AMBIENCE.get()) {
                ModClientConfig.BIOME_AMBIENCE.set(true);
                ModClientConfig.BIOME_AMBIENCE.save();
            }
        } catch (IllegalStateException e) {
            KingdomsAtWar.LOGGER.debug("Einstellungen noch nicht geladen – Lautstärke der Biom-Klänge nicht gespeichert");
        }
    }
}
