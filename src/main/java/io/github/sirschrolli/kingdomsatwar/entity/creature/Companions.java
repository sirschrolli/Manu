package io.github.sirschrolli.kingdomsatwar.entity.creature;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;

/**
 * Das Gemeinsame der zähmbaren Begleiter (seit 2.0: Glutsalamander, Pilzling, dazu der Schneeleopard; 2.5.3 der Greif, 2.5.4
 * Rabe, Eule und Fuchs): die Begrüßung nach dem Zähmen und wen ein Begleiter angreifen darf.
 */
public final class Companions {
    private Companions() {}

    /** Nach dem Zähmen: eine Zeile im Chat und der Hinweis, wie man ihn sitzen lässt. */
    public static void welcome(Player player, LivingEntity animal) {
        if (player instanceof ServerPlayer server) {
            server.sendSystemMessage(Component.translatable("message.kingdomsatwar.companion.tamed", animal.getDisplayName())
                    .withStyle(ChatFormatting.GREEN));
            server.sendOverlayMessage(Component.translatable("message.kingdomsatwar.companion.hint").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Wie ein Wolf: keine Creeper, Rüstungsständer, gezähmten Pferde und Tiere, keine Spieler, die der Herr nicht angreifen darf. */
    public static boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target instanceof Creeper || target instanceof ArmorStand) {
            return false;
        }
        if (target instanceof Player player && owner instanceof Player ownerPlayer && !ownerPlayer.canHarmPlayer(player)) {
            return false;
        }
        if (target instanceof net.minecraft.world.entity.animal.equine.AbstractHorse horse && horse.isTamed()) {
            return false;
        }
        // keine gezähmten Tiere (auch kein gezähmter Fuchs)
        return !(target instanceof TamableAnimal animal && animal.isTame())
                && !(target instanceof io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildFox fox && fox.isTame());
    }
}
