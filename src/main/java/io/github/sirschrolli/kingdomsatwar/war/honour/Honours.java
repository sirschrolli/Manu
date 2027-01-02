package io.github.sirschrolli.kingdomsatwar.war.honour;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Honour;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Orden und Ehrungen (seit 2.0, Teil 10): Vollbringt ein eigener Soldat eine Heldentat ({@link Deed}), erfährt es sein Herr, und über dem Soldaten schwebt ein Orden, bis er ihn bekommt.
 * Rechtsklick mit einem Orden: Er kniet nieder, der Herr hängt ihn an seine Kette, und die Kameraden jubeln. Jeder Orden macht ihn zäher, stärker und mutiger.
 */
public final class Honours {
    /** So viel mehr Leben, Schaden und Mut bringt jeder Orden. */
    public static final double HEALTH = 0.05;
    public static final double DAMAGE = 0.5;
    public static final float NERVE = 0.06f;
    /** So lange (Ticks) dauert die Ehrung; dazwischen hängt der Orden, jubeln die Kameraden und steht er auf. */
    public static final int CEREMONY = 92;
    public static final int PINNED = 32;
    private static final int CHEERS = 46;
    public static final int RISES = 56;
    private static final int SALUTES = 85;
    private static final double COMRADES = 22.0;

    private Honours() {}

    // =====================================================================================
    // Heldentaten
    // =====================================================================================

    /** {@code man} hat {@code victim} besiegt. */
    public static void felled(ServerLevel level, SoldierEntity man, LivingEntity victim) {
        UUID lord = man.getOwnerId();
        if (lord == null || man.isVillageGuard() || victim == man || !(victim instanceof Mob)) {
            return;
        }
        boolean foe = victim instanceof Enemy || victim instanceof RealmWarriorEntity || victim instanceof BanditEntity;
        if (foe && man.countFoe() >= Deed.FOES) {
            earned(level, man, Deed.SWORDS, "");
        }
        if (leader(victim)) {
            earned(level, man, Deed.CROWN, name(victim));
        }
        if (!foe) {
            return;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(lord);
        if (player != null && player.level() == level && player.isAlive() && ((Mob) victim).getTarget() == player && player.getHealth() <= player.getMaxHealth() * 0.35f
                && player.distanceToSqr(man) < 18.0 * 18.0) {
            earned(level, man, Deed.SHIELD, "");
        }
        if (man.isAlive() && man.getHealth() <= man.getMaxHealth() * 0.2f) {
            earned(level, man, Deed.BEAR, "");
        }
    }

    private static boolean leader(LivingEntity victim) {
        return victim instanceof RealmLordEntity || victim instanceof RealmWarriorEntity warrior && (warrior.role() == WarriorRole.CAPTAIN || warrior.role() == WarriorRole.LORD)
                || Hardness.isBoss(victim);
    }

    private static String name(LivingEntity victim) {
        if (victim instanceof RealmLordEntity lord) {
            return lord.rulerName().getString();
        }
        if (victim instanceof RealmWarriorEntity warrior && warrior.badge() != null) {
            return warrior.badge().fullName().getString();
        }
        return victim.getName().getString();
    }

    /** Eine Burg ist erobert: Wer von den eigenen Leuten steht dem Thron am nächsten? */
    public static void stormed(ServerLevel level, ServerPlayer lord, RealmCastlePiece piece) {
        BoundingBox box = piece.getBoundingBox();
        BlockPos throne = piece.world(piece.plan().throne());
        SoldierEntity first = null;
        for (SoldierEntity man : SoldierEntity.soldiersOf(lord, 96.0)) {
            if (man.isAlive() && box.isInside(man.blockPosition()) && man.blockPosition().distSqr(throne) < 24.0 * 24.0
                    && (first == null || man.blockPosition().distSqr(throne) < first.blockPosition().distSqr(throne))) {
                first = man;
            }
        }
        if (first != null) {
            earned(level, first, Deed.TOWER, "");
        }
    }

    /** Er hat einen Orden verdient (jeden nur einmal). */
    public static boolean earned(ServerLevel level, SoldierEntity man, Deed deed, String foe) {
        if (((man.medals() | man.deeds()) & deed.bit()) != 0) {
            return false;
        }
        boolean waits = man.deeds() != 0;
        man.earn(deed, foe);
        level.sendParticles(ParticleTypes.WAX_ON, man.getX(), man.getY() + 2.4, man.getZ(), 10, 0.3, 0.25, 0.3, 0.0);
        level.playSound(null, man.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1.2f, 1.2f);
        ServerPlayer lord = man.getOwnerId() == null ? null : level.getServer().getPlayerList().getPlayer(man.getOwnerId());
        if (lord != null) {
            lord.sendSystemMessage(Component.translatable("honour.kingdomsatwar.earned", man.getDisplayName(), deed.reason(foe)).withStyle(ChatFormatting.GOLD));
            if (!waits && man.medals() == 0) {
                lord.sendSystemMessage(Component.translatable("honour.kingdomsatwar.earned.hint", Component.translatable(Honour.MEDAL.get().getDescriptionId())).withStyle(ChatFormatting.GRAY));
            }
        }
        return true;
    }

    // =====================================================================================
    // Die Ehrung
    // =====================================================================================

    /** Der Herr hält seinem Soldaten einen Orden hin. */
    public static void decorate(ServerLevel level, ServerPlayer lord, SoldierEntity man, InteractionHand hand) {
        Deed deed = Deed.first(man.deeds());
        if (deed == null) {
            lord.sendOverlayMessage(Component.translatable("honour.kingdomsatwar.no_deed", man.getDisplayName()).withStyle(ChatFormatting.GRAY));
            lord.sendSystemMessage(Component.translatable("honour.kingdomsatwar.deeds", Deed.FOES).withStyle(ChatFormatting.GRAY));
            man.salute();
            return;
        }
        if (man.honoured() > 0 || man.getTarget() != null || man.flees()) {
            lord.sendOverlayMessage(Component.translatable("honour.kingdomsatwar.busy", man.getDisplayName()).withStyle(ChatFormatting.GRAY));
            return;
        }
        ItemStack stack = lord.getItemInHand(hand);
        stack.consume(1, lord);
        lord.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        man.kneelFor(lord);
        level.playSound(null, man.blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 1.0f, 0.9f);
    }

    /** Ein Tick der Ehrung ({@code left}: so viele sind noch übrig). */
    public static void ceremony(ServerLevel level, SoldierEntity man, int left) {
        int t = CEREMONY - left;
        ServerPlayer lord = man.getOwnerId() == null ? null : level.getServer().getPlayerList().getPlayer(man.getOwnerId());
        if (t == PINNED) {
            pin(level, man, lord);
        } else if (t == CHEERS) {
            for (SoldierEntity friend : comrades(level, man)) {
                friend.cheer();
                friend.courage().gain(18.0f);
            }
            level.playSound(null, man.blockPosition(), ModSounds.TROOP_HORN_ADVANCE.get(), SoundSource.NEUTRAL, 1.6f, 1.12f);
        } else if (t == SALUTES) {
            man.salute();
        }
        if (t > PINNED && t < RISES && t % 5 == 0) {
            level.sendParticles(ParticleTypes.WAX_ON, man.getX(), man.getY() + 1.3, man.getZ(), 3, 0.3, 0.4, 0.3, 0.0);
        }
    }

    private static void pin(ServerLevel level, SoldierEntity man, @Nullable ServerPlayer lord) {
        Deed deed = Deed.first(man.deeds());
        if (deed == null) {
            return;
        }
        String foe = man.crownFoe();
        man.award(deed);
        Vec3 look = Vec3.directionFromRotation(0.0f, man.getYRot()).scale(0.4);
        level.sendParticles(ParticleTypes.END_ROD, man.getX() + look.x, man.getY() + 1.15, man.getZ() + look.z, 8, 0.1, 0.1, 0.1, 0.04);
        level.playSound(null, man.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.4f, 1.3f);
        level.playSound(null, man.blockPosition(), SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 1.0f, 1.1f);
        man.gainCombatExperience(40.0f);
        if (lord == null) {
            return;
        }
        lord.sendSystemMessage(Component.translatable("honour.kingdomsatwar.awarded", man.getDisplayName(), deed.title().copy().withStyle(style -> style.withColor(tint(deed))), deed.reason(foe))
                .withStyle(ChatFormatting.YELLOW));
        Achievements.grant(lord, "kingdoms/medal");
        if (Deed.of(man.medals()).size() == Deed.values().length) {
            Achievements.grant(lord, "kingdoms/all_medals");
        }
        KingdomsAtWar.LOGGER.debug("{} trägt jetzt {}", man.getName().getString(), deed.id());
    }

    private static int tint(Deed deed) {
        return deed == Deed.BEAR ? 0xC98A50 : deed.color();
    }

    /** Die eigenen Kameraden in der Nähe, die gerade nichts Wichtigeres zu tun haben. */
    static List<SoldierEntity> comrades(ServerLevel level, SoldierEntity man) {
        return level.getEntitiesOfClass(SoldierEntity.class, man.getBoundingBox().inflate(COMRADES),
                s -> s != man && s.isAlive() && s.getTarget() == null && !s.flees() && !s.isSleeping() && man.getOwnerId() != null && man.getOwnerId().equals(s.getOwnerId()));
    }

    /** „Kronenorden, Bärenorden“. */
    public static Component list(int medals) {
        MutableComponent out = Component.empty();
        boolean first = true;
        for (Deed deed : Deed.of(medals)) {
            if (!first) {
                out.append(", ");
            }
            out.append(deed.title());
            first = false;
        }
        return out;
    }

    /** Ist dieses Wesen einer der eigenen Leute dessen, der es ansieht? */
    public static boolean waits(SoldierEntity man, @Nullable Entity viewer) {
        return man.deeds() != 0 && man.honoured() <= 0 && viewer != null && (shown || viewer.getUUID().equals(man.getOwnerId()));
    }

    /** Nur für Vorführungen: Jeder sieht, wer einen Orden verdient hat. */
    public static boolean shown;
}
