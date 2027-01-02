package io.github.sirschrolli.kingdomsatwar.entity.dragon.wild;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Collector;
import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonCharacter;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Wilde Drachen auf Raubzug (seit 2.0): Ist ein Spieler in einem Dorf oder seiner Siedlung und haust in der Gegend ein Drache, kommt der alle paar Tage herüber. Man
 * hört ihn von weitem, die Glocken läuten, die Leute laufen in die Häuser. Er kreist über den Dächern, stößt auf alles herab, was Waffen trägt, und holt sich am Ende
 * ein Tier. Wer ihn hart genug trifft, vertreibt ihn. Blöcke und Dorfbewohner bleiben unversehrt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class WildRaids {
    private static final long DAY = 24000L;
    private static final int CHECK = 100;
    /** So weit fliegt er für einen Raubzug. */
    static final double WITHIN = 1100.0;
    /** In diesem Umkreis um die Mitte des Orts stößt er herab. */
    static final double GROUNDS = 30.0;
    /** So lange (Ticks) bleibt er über dem Ort. */
    static final int LASTS = 20 * 70;
    /** So viel seines Lebens muss er verlieren, damit er aufgibt. */
    static final float ENOUGH = 0.3f;
    /** Vorher (Tage seit Beginn der Welt) kommt keiner. */
    private static final int CALM_DAYS = 8;

    /** Wo gerade einer über den Dächern kreist: Mitte, Ende. */
    private record Threat(ServerLevel level, BlockPos center, long until, UUID dragon) {}

    private static final List<Threat> THREATS = new ArrayList<>();

    private WildRaids() {}

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % CHECK != 0) {
            return;
        }
        if (!THREATS.isEmpty()) {
            for (Iterator<Threat> it = THREATS.iterator(); it.hasNext();) {
                Threat t = it.next();
                if (t.level == level && (level.getGameTime() > t.until || !(level.getEntity(t.dragon) instanceof DragonEntity))) {
                    it.remove();
                }
            }
        }
        int days = ModServerConfig.DRAGON_RAID_DAYS.get();
        if (days <= 0 || level.getDifficulty() == Difficulty.PEACEFUL || !THREATS.isEmpty() || level.getOverworldClockTime() < CALM_DAYS * DAY) {
            return;
        }
        long time = Math.floorMod(level.getOverworldClockTime(), DAY);
        if (time < 600L || time > 11800L || level.isRaining()) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (!WildDragon.fair(player) || level.getRandom().nextInt(50) != 0) {
                continue;
            }
            WildLairs.Lair lair = WildLairs.of(level).nearest(player.blockPosition(), WITHIN);
            if (lair == null || !ripe(level, lair, days) || level.getEntity(lair.dragon) != null) {
                continue;
            }
            BlockPos center = place(level, player);
            if (center != null) {
                begin(level, lair, center);
                return;
            }
        }
    }

    private static boolean ripe(ServerLevel level, WildLairs.Lair lair, int days) {
        float greed = DragonCharacter.of(lair.dragon) == DragonCharacter.GREEDY ? 0.6f : DragonCharacter.of(lair.dragon) == DragonCharacter.LAZY ? 1.5f : 1.0f;
        long now = level.getGameTime();
        return lair.alive && !lair.away && lair.health > 0.7f && now - lair.lastRaid > days * DAY * greed && now - lair.since > DAY / 2;
    }

    /** Die Mitte des Orts, in dem dieser Spieler gerade ist ({@code null}: Hier lebt niemand). */
    static @Nullable BlockPos place(ServerLevel level, ServerPlayer player) {
        for (Town town : Towns.of(level.getServer()).all()) {
            if (town.hasBanner() && town.dimension() == level.dimension() && town.residents().size() >= 3 && town.banner().closerThan(player.blockPosition(), 56.0)) {
                return town.banner();
            }
        }
        List<LivingEntity> folk = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(40.0, 16.0, 40.0),
                e -> e.isAlive() && (e instanceof VillagerEntity || e instanceof AbstractVillager));
        if (folk.size() < 4) {
            return null;
        }
        Vec3 sum = Vec3.ZERO;
        for (LivingEntity e : folk) {
            if (e instanceof VillagerEntity villager && villager.getVillageCenter() != null) {
                return villager.getVillageCenter();
            }
            sum = sum.add(e.position());
        }
        return BlockPos.containing(sum.scale(1.0 / folk.size()));
    }

    /** Er kommt: aus der Richtung seines Horts, hoch am Himmel. */
    public static @Nullable DragonEntity begin(ServerLevel level, WildLairs.Lair lair, BlockPos center) {
        DragonEntity dragon = WildDragon.create(level, lair.breed, lair.elder ? DragonStage.ELDER : DragonStage.ADULT, lair.dragon, lair.health);
        if (dragon == null) {
            return null;
        }
        Vec3 way = new Vec3(lair.core.getX() - center.getX(), 0.0, lair.core.getZ() - center.getZ());
        way = way.lengthSqr() < 1.0 ? new Vec3(1.0, 0.0, 0.0) : way.normalize();
        double far = 92.0;
        while (far > 40.0 && !level.isPositionEntityTicking(BlockPos.containing(center.getX() + way.x * far, center.getY(), center.getZ() + way.z * far))) {
            far -= 12.0;
        }
        double x = center.getX() + 0.5 + way.x * far;
        double z = center.getZ() + 0.5 + way.z * far;
        double y = Math.max(center.getY(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z))) + 30.0;
        float yaw = (float) (Mth.atan2(way.x, -way.z) * Mth.RAD_TO_DEG);
        dragon.snapTo(x, y, z, yaw, 0.0f);
        dragon.yBodyRot = yaw;
        dragon.yHeadRot = yaw;
        lair.away = true;
        lair.lastRaid = level.getGameTime();
        WildLairs.changed(level);
        level.addFreshEntity(dragon);
        dragon.setFlying(true);
        dragon.wild().raid(center, new Vec3(lair.core.getX(), lair.core.getY() + 30.0, lair.core.getZ()));
        dragon.orderStrike(center, GROUNDS, LASTS);
        dragon.roar();
        THREATS.add(new Threat(level, center.immutable(), level.getGameTime() + LASTS + 600L, dragon.getUUID()));
        ring(level, center);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(Vec3.atCenterOf(center)) < 96.0 * 96.0) {
                Town home = Towns.of(level.getServer()).ruledBy(player.getUUID());
                if (io.github.sirschrolli.kingdomsatwar.world.Tidings.told() || home != null && home.contains(level.dimension(), center)) {
                    player.sendSystemMessage(Component.translatable("message.kingdomsatwar.wild_raid", dragon.getDisplayName()).withStyle(ChatFormatting.RED));      // (Alarm für die eigene Siedlung)
                }
                Vec3 ear = player.position().add(way.scale(14.0));
                level.playSound(null, ear.x, ear.y + 8.0, ear.z, ModSounds.dragon(dragon.getDragonType()).roar(), SoundSource.HOSTILE, 1.6f, 0.7f);
            }
        }
        return dragon;
    }

    /** Die Glocken im Ort läuten Sturm. */
    private static void ring(ServerLevel level, BlockPos center) {
        int rung = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-28, -4, -28), center.offset(28, 14, 28))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.BELL) && state.getBlock() instanceof BellBlock bell) {
                bell.attemptToRing(null, level, pos.immutable(), null);
                if (++rung > 2) {
                    return;
                }
            }
        }
    }

    /** Kreist hier gerade ein Drache über den Dächern? (Die Leute bleiben in den Häusern.) */
    public static boolean over(Level level, BlockPos pos) {
        if (THREATS.isEmpty()) {
            return false;
        }
        for (Threat t : THREATS) {
            if (t.level == level && t.center.closerThan(pos, GROUNDS + 24.0) && level.getGameTime() < t.until) {
                return true;
            }
        }
        return false;
    }

    /** Vertrieben: Wer ihn getroffen hat, steht bei den Leuten hoch im Kurs. */
    static void repelled(ServerLevel level, DragonEntity dragon, BlockPos center, Iterable<UUID> foes) {
        over(dragon);
        for (UUID id : foes) {
            if (level.getPlayerByUUID(id) instanceof ServerPlayer player && player.distanceToSqr(Vec3.atCenterOf(center)) < 110.0 * 110.0) {
                Reputation.add(player, 25);
                Collector.give(player, "dragons/village_saved");
                player.sendSystemMessage(Component.translatable("message.kingdomsatwar.wild_repelled", dragon.getDisplayName()).withStyle(ChatFormatting.GOLD));
            }
        }
    }

    /** Der Raubzug ist vorbei: Die Leute können wieder heraus. */
    static void over(DragonEntity dragon) {
        THREATS.removeIf(t -> t.dragon.equals(dragon.getUUID()));
    }
}
