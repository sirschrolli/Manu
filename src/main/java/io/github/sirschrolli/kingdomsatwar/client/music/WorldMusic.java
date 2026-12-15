package io.github.sirschrolli.kingdomsatwar.client.music;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.world.music.WorldMusicThemes;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Musik der Welten (seit 4.0.10): Zwischen den Stücken von Minecraft spielt jede Welt ihr eigenes Stück der Mod
 * ({@link WorldMusicThemes}) – die Oberwelt eines für den Tag und eines für die Nacht. Wann ein Stück beginnt und wie lang
 * die Pausen dazwischen sind, bleibt wie bei Minecraft (Einstellung „Musikhäufigkeit“).
 * <p>
 * Die Wahl fällt einmal je Pause zwischen zwei Stücken und gilt bis zum nächsten Stück. Nichts ändert sich, solange ein Stück
 * läuft, im Menü, wenn eine Musik die laufende ersetzt (Enderdrache, Bosse, Intro), wenn eine andere Mod die Musik schon
 * gewählt hat, in der Oberwelt unter Wasser – und wenn die Einstellung „Musik der Welten“ aus ist.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class WorldMusic {
    private static final WorldMusicThemes.Rotation ROTATION = new WorldMusicThemes.Rotation();
    private static final Map<String, Holder<SoundEvent>> SOUNDS = new HashMap<>();
    /** Für welche Welt die laufende Pause entschieden ist, und wie. */
    private static @Nullable ResourceKey<Level> gapLevel;
    private static boolean gapOwn;
    private static @Nullable SoundInstance lastPlaying;

    private WorldMusic() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onSelectMusic(SelectMusicEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        SoundInstance playing = event.getPlayingMusic();
        if (playing != null) {
            if (playing != lastPlaying) {
                lastPlaying = playing;
                if (level != null) {
                    ROTATION.started(level.dimension(), WorldMusicThemes.isPiece(playing.getIdentifier()));
                }
            }
            gapLevel = null;
            return;
        }
        Music music = event.getMusic();
        if (music == null || music != event.getOriginalMusic() || music.replaceCurrentMusic() || level == null
                || minecraft.player == null || !enabled()) {
            return;
        }
        WorldMusicThemes.Theme theme = WorldMusicThemes.THEMES.get(level.dimension());
        if (theme == null || theme.keepUnderwater() && minecraft.player.isUnderWater()) {
            return;
        }
        if (level.dimension() != gapLevel) {
            gapLevel = level.dimension();
            gapOwn = ROTATION.ownTurn(gapLevel, theme);
        }
        if (gapOwn) {
            event.setMusic(new Music(sound(theme.pick(level.isDarkOutside())), music.minDelay(), music.maxDelay(), false));
        }
    }

    private static boolean enabled() {
        try {
            return ModClientConfig.WORLD_MUSIC.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    private static Holder<SoundEvent> sound(String name) {
        return SOUNDS.computeIfAbsent(name, key -> Holder.direct(SoundEvent.createVariableRangeEvent(KingdomsAtWar.id(key))));
    }
}
