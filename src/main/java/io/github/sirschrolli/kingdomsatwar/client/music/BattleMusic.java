package io.github.sirschrolli.kingdomsatwar.client.music;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.ambience.BiomeAmbience;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Musik der Kämpfe (seit 4.0.11): Sobald die Leiste eines Bosses der Mod erscheint, spielt sein Kampfthema
 * ({@link BattleThemes}) – es ersetzt die laufende Musik sofort. Sinkt sein Leben unter die Hälfte, wechselt es in die zweite,
 * vollere Stufe (und bleibt dort). Verschwindet die Leiste, endet die Kampfmusik; war der Boss fast besiegt, erklingt der
 * Siegesklang. Schrolli der Schöpfer behält seine eigene Musik; im Menü und im Abspann bleibt alles, wie es ist; abschaltbar
 * mit der Einstellung „Musik der Kämpfe“.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class BattleMusic {
    private static final Map<String, Music> MUSIC = new HashMap<>();
    /** Die höchste Stufe, die jede Leiste erreicht hat (sie fällt nicht zurück, wenn der Boss sich etwas heilt). */
    private static final Map<UUID, Integer> STAGES = new HashMap<>();
    private static @Nullable Field eventsField;
    private static boolean noAccess;
    /** Der Kampf im vorigen Tick. */
    private static @Nullable Fight last;

    /** Ein Kampf: die Leiste, ihr Thema, der Anteil des Lebens, die Stufe, die jetzt spielen müsste. */
    record Fight(UUID bar, String theme, float progress, int stage) {}

    private BattleMusic() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onSelectMusic(SelectMusicEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || !enabled()) {
            return;
        }
        if (minecraft.gui.screen() != null && minecraft.gui.screen().getBackgroundMusic() != null) {
            return;
        }
        Fight fight = fight(minecraft);
        if (fight != null) {
            int stage = Math.max(STAGES.getOrDefault(fight.bar(), 1), fight.stage());
            STAGES.put(fight.bar(), stage);
            event.overrideMusic(music(BattleThemes.piece(fight.theme(), stage)));
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Fight now = minecraft.level == null || minecraft.player == null ? null : fight(minecraft);
        Fight before = last;
        last = now;
        if (before == null || now != null) {
            return;
        }
        // der Kampf ist vorbei: die Kampfmusik endet, und war der Boss fast besiegt, erklingt der Sieg
        STAGES.clear();
        String playing = minecraft.getMusicManager().getCurrentMusicTranslationKey();
        if (playing != null && playing.startsWith(KingdomsAtWar.MODID + ".music/battle_")) {
            minecraft.getMusicManager().stopPlaying();
        }
        if (before.progress() <= BattleThemes.FALLEN && minecraft.player != null && minecraft.player.isAlive()) {
            BiomeAmbience.victory();
        }
        if (before.progress() <= BattleThemes.FALLEN && minecraft.player != null && minecraft.player.isAlive() && enabled()) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forMusic(music(BattleThemes.VICTORY).sound().value()));
        }
    }

    /** Der Kampf, den der Spieler gerade führt: die erste Leiste eines Bosses der Mod mit Kampfthema. */
    static @Nullable Fight fight(Minecraft minecraft) {
        Map<UUID, LerpingBossEvent> bars = bars(minecraft);
        if (bars == null) {
            return null;
        }
        for (LerpingBossEvent bar : bars.values()) {
            String key = key(bar.getName());
            String theme = BattleThemes.themeOf(key);
            if (theme != null) {
                return new Fight(bar.getId(), theme, bar.getProgress(), BattleThemes.stage(key, bar.getProgress()));
            }
        }
        return null;
    }

    /** Kämpft der Spieler gerade gegen einen Boss? Dann treten die Klänge der Umgebung zurück (seit 2.0). */
    public static boolean fighting() {
        return last != null;
    }

    /** Wie viel Leben der Boss noch hat (0 bis 1; ohne Kampf 1). */
    public static float progress() {
        Fight now = last;
        return now == null ? 1.0f : now.progress();
    }

    /** Der Übersetzungsschlüssel einer Leiste ({@code null}: ein fester Name). */
    public static @Nullable String key(Component name) {
        return name.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : null;
    }

    /** Alle Bossleisten, die gerade zu sehen sind ({@code null}: nicht lesbar). */
    public static @Nullable Map<UUID, LerpingBossEvent> bars(Minecraft minecraft) {
        return bars(minecraft.gui.hud.getBossOverlay());
    }

    /** Die Leisten der Anzeige (Minecraft hält sie privat; ohne Zugriff gibt es keine Kampfmusik, sonst ändert sich nichts). */
    @SuppressWarnings("unchecked")
    private static @Nullable Map<UUID, LerpingBossEvent> bars(BossHealthOverlay overlay) {
        if (noAccess) {
            return null;
        }
        try {
            if (eventsField == null) {
                eventsField = BossHealthOverlay.class.getDeclaredField("events");
                eventsField.setAccessible(true);
            }
            return (Map<UUID, LerpingBossEvent>) eventsField.get(overlay);
        } catch (ReflectiveOperationException | RuntimeException e) {
            noAccess = true;
            KingdomsAtWar.LOGGER.warn("Die Bossleisten sind nicht lesbar – keine Musik der Kämpfe", e);
            return null;
        }
    }

    private static Music music(String name) {
        return MUSIC.computeIfAbsent(name, key -> {
            Holder<SoundEvent> sound = Holder.direct(SoundEvent.createVariableRangeEvent(KingdomsAtWar.id(key)));
            return new Music(sound, 0, 0, true);
        });
    }

    private static boolean enabled() {
        try {
            return ModClientConfig.BATTLE_MUSIC.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }
}
