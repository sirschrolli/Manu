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
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
    private static final Identifier END_PIECE = KingdomsAtWar.id(WorldMusicThemes.THEMES.get(Level.END).day());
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
                // die Musik der Kämpfe zählt nicht mit (seit 4.0.11)
                boolean battle = KingdomsAtWar.MODID.equals(playing.getIdentifier().getNamespace())
                        && io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.isPiece(playing.getIdentifier().getPath());
                if (level != null && !battle) {
                    ROTATION.started(level.dimension(), WorldMusicThemes.isPiece(playing.getIdentifier()));
                    KingdomsAtWar.LOGGER.debug("[WorldMusic] Stück begonnen in {}: {}", level.dimension().identifier(),
                            playing.getIdentifier());
                }
            }
            gapLevel = null;
            // Im End ersetzt Minecrafts gewöhnliche Musik jedes andere Stück sofort – das eigene Stück des Ends darf aber
            // zu Ende spielen
            Music music = event.getMusic();
            if (music != null && music == event.getOriginalMusic() && isEndMusic(music) && END_PIECE.equals(playing.getIdentifier())) {
                event.setMusic(new Music(sound(END_PIECE.getPath()), music.minDelay(), music.maxDelay(), false));
            }
            return;
        }
        Music music = event.getMusic();
        if (music == null || music != event.getOriginalMusic() || level == null || minecraft.player == null || !enabled()) {
            return;
        }
        // Musik, die die laufende ersetzt (Menü, Abspann, Enderdrache, Bosse), bleibt – nur die gewöhnliche Musik des Ends
        // ersetzt bei Minecraft ebenfalls, sie darf wechseln
        if (music.replaceCurrentMusic() && !isEndMusic(music)) {
            return;
        }
        WorldMusicThemes.Theme theme = WorldMusicThemes.THEMES.get(level.dimension());
        if (theme == null || theme.keepUnderwater() && minecraft.player.isUnderWater()) {
            return;
        }
        if (level.dimension() != gapLevel) {
            gapLevel = level.dimension();
            gapOwn = ROTATION.ownTurn(gapLevel, theme);
            KingdomsAtWar.LOGGER.debug("[WorldMusic] Pause in {}: eigenes Stück {} ({})", gapLevel.identifier(), gapOwn,
                    music.sound().value().location());
        }
        if (gapOwn) {
            event.setMusic(new Music(sound(theme.pick(level.isDarkOutside())), music.minDelay(), music.maxDelay(), false));
        }
    }

    private static boolean isEndMusic(Music music) {
        return music.sound().value().location().equals(SoundEvents.MUSIC_END.value().location());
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
