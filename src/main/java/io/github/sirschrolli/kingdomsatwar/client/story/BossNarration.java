package io.github.sirschrolli.kingdomsatwar.client.story;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.music.BattleMusic;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.locale.Language;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Der Erzähler kündigt die Bosse an (seit 1.0 Beta 17): Erscheint die Leiste eines Bosses, sagt er seinen Satz zu ihm
 * ({@code story.kingdomsatwar.narration.boss_<name>}, siehe {@code tools/audio/lines_mehr.py}) – auch, wenn der Boss mitten im Kampf eine neue
 * Gestalt annimmt und seine Leiste den Namen wechselt. Wer es gleich noch einmal versucht, hört ihn nicht schon wieder: frühestens nach
 * {@value #AGAIN} Millisekunden.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class BossNarration {
    private static final long AGAIN = 25L * 60L * 1000L;
    /** Wann der Erzähler zu welchem Boss zuletzt gesprochen hat. */
    private static final Map<String, Long> TOLD = new HashMap<>();
    /** Der Name, unter dem jede Leiste zuletzt zu sehen war. */
    private static final Map<UUID, String> BARS = new HashMap<>();

    private BossNarration() {}

    /** Die Kennung eines Bosses zum Übersetzungsschlüssel seiner Leiste ({@code null}: keine Leiste eines Bosses). */
    public static @Nullable String idOf(@Nullable String barKey) {
        if (barKey == null) {
            return null;
        }
        switch (barKey) {
            case "entity.kingdomsatwar.realm_warrior.of":
                return "realm_lord";
            case "entity.minecraft.ender_dragon", "entity.kingdomsatwar.ender_dragon":
                return "ender_dragon";
            case "entity.minecraft.wither", "entity.kingdomsatwar.wither":
                return "wither";
            default:
        }
        String prefix = "boss.kingdomsatwar.";
        if (!barKey.startsWith(prefix)) {
            return null;
        }
        String rest = barKey.substring(prefix.length());
        rest = rest.endsWith(".named") ? rest.substring(0, rest.length() - ".named".length()) : rest;
        return rest.isEmpty() || rest.indexOf('.') >= 0 ? null : rest;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            BARS.clear();
            TOLD.clear();
            return;
        }
        Map<UUID, LerpingBossEvent> bars = BattleMusic.bars(minecraft);
        if (bars == null || bars.isEmpty()) {
            BARS.clear();
            return;
        }
        BARS.keySet().retainAll(bars.keySet());
        for (LerpingBossEvent bar : bars.values()) {
            String key = BattleMusic.key(bar.getName());
            if (key != null && !key.equals(BARS.put(bar.getId(), key))) {
                announce(idOf(key));
            }
        }
    }

    private static void announce(@Nullable String boss) {
        // (seit 2.0 wird kein Boss mehr angekündigt: Sein Name steht im Titel und in der Leiste, mehr nicht)
        if (boss == null || !io.github.sirschrolli.kingdomsatwar.world.Tidings.told() || !Language.getInstance().has("story.kingdomsatwar.narration.boss_" + boss)) {
            return;
        }
        long now = Util.getMillis();
        Long before = TOLD.get(boss);
        if (before == null || now - before > AGAIN) {
            TOLD.put(boss, now);
            ChapterCardOverlay.boss("boss_" + boss);
        }
    }
}
