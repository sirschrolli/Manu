package io.github.sirschrolli.kingdomsatwar.war.captain;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.network.OpenCaptainPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.RealmRaids;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/** Was aus einem Hauptmann wird, der vor dem Sieger kniet (Teil 10): in Dienst nehmen, laufen lassen oder sein Ehrenwort nehmen. */
public final class CaptainDeals {
    public static final int HIRE = 0;
    public static final int SPARE = 1;
    public static final int PAROLE = 2;
    /** So lange (Spieltage) lässt sein Reich den in Ruhe, der ihn laufen ließ. */
    public static final int GRATITUDE = 3;

    private CaptainDeals() {}

    /** Zeigt dem Sieger, was er mit ihm anfangen kann. */
    public static void open(ServerPlayer player, RealmWarriorEntity warrior) {
        ServerLevel level = player.level();
        Captain captain = Captains.byId(level, warrior.captainId());
        if (captain == null || !warrior.hasYielded() || !player.getUUID().equals(warrior.victor())) {
            return;
        }
        Captain.Memory memory = captain.memory(player.getUUID());
        PacketDistributor.sendToPlayer(player, new OpenCaptainPayload(warrior.getId(), captain.realm().id(), captain.badge().write(), captain.flaw().id(), captain.price(), GRATITUDE, memory.met(), memory.escaped()));
    }

    /** Die Antwort des Siegers. */
    public static void answer(ServerPlayer player, int entity, int choice) {
        ServerLevel level = player.level();
        if (!(level.getEntity(entity) instanceof RealmWarriorEntity warrior) || !warrior.hasYielded() || !player.getUUID().equals(warrior.victor()) || warrior.distanceToSqr(player) > 100.0) {
            return;
        }
        Captain captain = Captains.byId(level, warrior.captainId());
        if (captain == null) {
            return;
        }
        switch (choice) {
            case HIRE -> hire(level, player, warrior, captain);
            case SPARE -> spare(level, player, warrior, captain);
            case PAROLE -> warrior.giveParole(level);
            default -> { }
        }
    }

    /** Er tritt in den Dienst des Siegers. {@code null}: Das Geld reicht nicht. */
    public static @Nullable SoldierEntity hire(ServerLevel level, ServerPlayer player, RealmWarriorEntity warrior, Captain captain) {
        if (!player.isCreative() && !Coins.canAfford(player, captain.price())) {
            player.sendSystemMessage(Component.translatable("captain.kingdomsatwar.poor", Coins.format(captain.price())).withStyle(ChatFormatting.RED), true);
            return null;
        }
        SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.CAPTAIN).get().create(level, EntitySpawnReason.CONVERSION);
        if (soldier == null) {
            return null;
        }
        if (!player.isCreative()) {
            Coins.pay(player, captain.price());
        }
        soldier.snapTo(warrior.getX(), warrior.getY(), warrior.getZ(), warrior.getYRot(), 0.0f);
        soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(warrior.blockPosition()), EntitySpawnReason.CONVERSION, null);
        soldier.becomeCaptain(captain.name(), captain.female(), captain.quirk(), captain.level());
        warrior.forgetCaptain();
        warrior.discard();
        level.addFreshEntity(soldier);
        soldier.recruitIntoField(player);
        Captains.hired(level, captain, player.getUUID());
        player.sendSystemMessage(Component.translatable("captain.kingdomsatwar.hired", captain.fullName().withStyle(ChatFormatting.WHITE), captain.quirk().description())
                .withStyle(ChatFormatting.GOLD));
        level.playSound(null, soldier.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.2f);
        Achievements.grant(player, "kingdoms/captain_hired");
        return soldier;
    }

    /** Er darf gehen: Er vergisst seinen Groll und sorgt daheim dafür, dass eine Weile Ruhe ist. */
    static void spare(ServerLevel level, ServerPlayer player, RealmWarriorEntity warrior, Captain captain) {
        captain.memory(player.getUUID()).escaped = 0;
        captain.status = Captain.Status.READY;
        captain.bearer = null;
        captain.raid = null;
        Captains.save(level);
        RealmRaids.postpone(level, captain.realm(), player.getUUID(), GRATITUDE * 24000L);
        player.sendSystemMessage(Component.translatable("captain.kingdomsatwar.spared", captain.fullName().withStyle(ChatFormatting.WHITE), captain.realm().shortName(), GRATITUDE)
                .withStyle(ChatFormatting.GOLD));
        Achievements.grant(player, "kingdoms/captain_spared");
        level.sendParticles(ParticleTypes.POOF, warrior.getX(), warrior.getY() + 1.0, warrior.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        warrior.forgetCaptain();
        warrior.discard();
    }
}
