package io.github.sirschrolli.kingdomsatwar.loot;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Was Glück in Truhen bewirkt (seit 2.0) – das Attribut Glück: das Talent Glück (0,2 je Punkt), der Ring des Glücks, das
 * Amulett des Archivars, der Trank des Glücks. Öffnet ein Spieler eine Truhe zum ersten Mal, wirkt sein Glück dreifach:
 * <ul>
 *     <li>Die Truhe bleibt voller: Die Kargheit ({@link LeanLootModifier}) wird um {@link #share} gemildert – weniger Stapel
 *     fallen weg, Wertvolles bleibt öfter liegen, die Stapel schrumpfen weniger;</li>
 *     <li>mit {@link #secondRoll} ein zweiter Griff in die Truhe: ihre Tabelle wird ein weiteres Mal gezogen;</li>
 *     <li>mit {@link #luckyFind} ein Glücksfund obendrauf ({@link ModLootTables#LUCKY_FIND}): ein Edelstein, Smaragde, ein
 *     Diamant, ein goldener Apfel, Erfahrungsfläschchen, ein Buch der Reiche oder ein Stück Zubehör.</li>
 * </ul>
 * Glück macht Truhen reicher, den Weg aber nicht kürzer: Was man für den Fortgang braucht (Herz- und Manakristalle,
 * Zaubertafeln, Schlüssel …), bringt auch der zweite Griff nicht. Ein zweiter Griff oder ein Glücksfund zeigt sich dem
 * Finder: ein goldener Hinweis über der Schnellleiste, ein Funkeln und ein heller Klang an der Truhe.
 */
public final class LuckLoot {
    private LuckLoot() {}

    /** Um welchen Anteil Glück die Kargheit mildert: Glück / (Glück + 8) – 4 Glück: 33 %, 8 Glück: 50 %, 12 Glück: 60 %. */
    public static float share(float luck) {
        return luck <= 0.0f ? 0.0f : luck / (luck + 8.0f);
    }

    /** Aussicht auf einen zweiten Griff in die Truhe: 5 % je Glück, höchstens 50 %. */
    public static float secondRoll(float luck) {
        return luck <= 0.0f ? 0.0f : Math.min(0.5f, luck * 0.05f);
    }

    /** Aussicht auf einen Glücksfund: 3 % je Glück, höchstens 30 %. */
    public static float luckyFind(float luck) {
        return luck <= 0.0f ? 0.0f : Math.min(0.3f, luck * 0.03f);
    }

    /** Zeigt dem Finder, dass ihm das Glück hold war (Hinweis über der Schnellleiste, Funkeln und Klang an der Truhe). */
    static void announce(LootContext context, boolean second, boolean found) {
        if (!second && !found || !(context.getOptional(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player)) {
            return;
        }
        String key = second && found ? "both" : second ? "second" : "find";
        player.sendOverlayMessage(Component.translatable("loot.kingdomsatwar.luck." + key).withStyle(ChatFormatting.GOLD));
        ServerLevel level = context.getLevel();
        Vec3 at = context.getOptional(LootContextParams.ORIGIN);
        if (at == null) {
            at = player.position();
        }
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + 0.7, at.z, found ? 16 : 9, 0.4, 0.3, 0.4, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, found ? 1.6f : 1.2f);
        if (found) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6f, 1.3f);
        }
    }
}
