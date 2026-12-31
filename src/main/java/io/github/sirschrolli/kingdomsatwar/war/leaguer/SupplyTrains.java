package io.github.sirschrolli.kingdomsatwar.war.leaguer;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.siege.SiegeWagonEntity;
import io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Nachschub für eine belagerte Burg (seit 2.0, Teil 10): Etwa einmal am Tag versucht ein Planwagen mit ein paar Wachen durchzukommen, meistens von der Seite, auf der das Lager nicht steht.
 * Erreicht er das Tor, haben sie wieder für einen Tag zu essen; wer ihn abfängt, hat die Ladung.
 */
public final class SupplyTrains {
    /** So viele Tage Vorrat bringt ein Zug, und so viele Tage Mut kostet es sie, wenn er ausbleibt. */
    static final float BRINGS = 1.1f;
    static final float COSTS = 0.4f;
    private static final long PREFIX = 0x4B41_5A47_0000_0000L;

    private SupplyTrains() {}

    static void tick(ServerLevel level, Leaguer leaguer, ServerPlayer player, long now) {
        if (leaguer.convoy != null) {
            escort(level, leaguer, player);
            return;
        }
        if (now < leaguer.train && leaguer.train - now < 3 * Leaguers.DAY) {
            return;
        }
        long time = Math.floorMod(now, Leaguers.DAY);
        if (time < 800L || time > 9500L) {
            leaguer.train = now + Math.floorMod(1500L - time, Leaguers.DAY) + level.getRandom().nextInt(4000);
            return;
        }
        leaguer.train = now + Leaguers.DAY * 3 / 4 + level.getRandom().nextInt((int) Leaguers.DAY / 2);
        if (send(level, leaguer, player) == null && level.getRandom().nextInt(2) == 0) {
            // niemand sah ihn kommen
            leaguer.came++;
            leaguer.stores = Math.min(leaguer.full, leaguer.stores + BRINGS * 0.6f);
            Leaguers.tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.train.slipped", leaguer.realm.shortName()).withStyle(ChatFormatting.YELLOW));
        }
        Leaguers.save(level);
    }

    /** Ein Zug macht sich auf den Weg; {@code null}: Dort, wo er herkäme, ist gerade niemand. */
    static @Nullable SiegeWagonEntity send(ServerLevel level, Leaguer leaguer, ServerPlayer player) {
        RandomSource random = level.getRandom();
        double away = Math.atan2(leaguer.castle.getZ() - leaguer.camp.getZ(), leaguer.castle.getX() - leaguer.camp.getX()) + (random.nextDouble() - 0.5) * 1.4;
        for (int tries = 0; tries < 30; tries++) {
            double a = away + (tries % 2 == 0 ? 1 : -1) * (tries / 2) * 0.2;
            double far = leaguer.reach + 78.0 - tries % 5 * 11.0;
            BlockPos at = Leaguers.ground(level, BlockPos.containing(leaguer.castle.getX() + Math.cos(a) * far, leaguer.castle.getY(), leaguer.castle.getZ() + Math.sin(a) * far));
            if (at == null || Math.abs(at.getY() - leaguer.gate.getY()) > 26 || player.distanceToSqr(Vec3.atCenterOf(at)) < 30.0 * 30.0) {
                continue;
            }
            SiegeWagonEntity wagon = load(level, leaguer, at, (float) Math.toDegrees(a) + 90.0f);
            if (wagon == null) {
                return null;
            }
            Component where = Reign.compass(at.getX() - leaguer.castle.getX(), at.getZ() - leaguer.castle.getZ());
            Leaguers.tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.train", leaguer.realm.shortName(), where, at.getX(), at.getZ()).withStyle(ChatFormatting.YELLOW));
            player.level().playSound(null, player.blockPosition(), io.github.sirschrolli.kingdomsatwar.registry.ModSounds.TROOP_HORN_SCOUT.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
            KingdomsAtWar.LOGGER.info("Nachschub für {}: von {} mit {} Wachen", leaguer.realm.id(), at.toShortString(), leaguer.guards.size());
            return wagon;
        }
        return null;
    }

    static @Nullable SiegeWagonEntity load(ServerLevel level, Leaguer leaguer, BlockPos at, float yaw) {
        RandomSource random = level.getRandom();
        UUID convoy = new UUID(PREFIX | random.nextInt() & 0xFFFFFFFFL, random.nextLong());
        leaguer.convoy = convoy;
        leaguer.guards.clear();
        leaguer.lost = 0;
        // vorn der Reiter, der den Wagen zieht; er geht jedem Kampf aus dem Weg
        RealmWarriorEntity driver = man(level, leaguer, WarriorRole.LANCER, Vec3.atBottomCenterOf(at), yaw);
        SiegeWagonEntity wagon = ModEntities.WAGON.get().create(level, EntitySpawnReason.EVENT) instanceof SiegeWagonEntity made ? made : null;
        if (driver == null || wagon == null) {
            leaguer.convoy = null;
            return null;
        }
        driver.spy(true);
        Vec3 back = Vec3.directionFromRotation(0.0f, yaw).scale(-4.0);
        wagon.snapTo(at.getX() + 0.5 + back.x, at.getY() + 0.2, at.getZ() + 0.5 + back.z, yaw, 0.0f);
        Container cargo = wagon.cargo();
        ItemStack[] goods = {new ItemStack(Items.BREAD, 24 + random.nextInt(17)), new ItemStack(Items.WHEAT, 40 + random.nextInt(25)), new ItemStack(Items.BEEF, 8 + random.nextInt(9)),
                new ItemStack(Items.CARROT, 20 + random.nextInt(21)), new ItemStack(Items.APPLE, 10 + random.nextInt(11)), new ItemStack(Items.ARROW, 48 + random.nextInt(17)),
                new ItemStack(Items.COAL, 12 + random.nextInt(13)), new ItemStack(Items.IRON_INGOT, 4 + random.nextInt(7)), new ItemStack(Items.LEATHER, 4 + random.nextInt(6))};
        for (int i = 0; i < goods.length; i++) {
            cargo.setItem(i * 3 % cargo.getContainerSize() + random.nextInt(3), goods[i]);
        }
        cargo.setChanged();
        level.addFreshEntity(wagon);
        Entity horse = driver.getRootVehicle();
        if (horse != driver) {
            wagon.setLeashedTo(horse, true);
        }
        leaguer.wagon = wagon.getUUID();
        int count = 3 + Math.min(4, Diplomacy.size(leaguer.realm));
        WarriorRole[] roles = {WarriorRole.FOOTMAN, WarriorRole.ARCHER, WarriorRole.HALBERDIER, WarriorRole.FOOTMAN, WarriorRole.CROSSBOWMAN, WarriorRole.KNIGHT, WarriorRole.FOOTMAN};
        Vec3 side = Vec3.directionFromRotation(0.0f, yaw + 90.0f);
        for (int i = 0; i < count; i++) {
            Vec3 spot = wagon.position().add(side.scale(i % 2 == 0 ? 2.6 : -2.6)).add(back.scale((i / 2 - 0.6) * 0.5));
            BlockPos ground = Leaguers.ground(level, BlockPos.containing(spot));
            man(level, leaguer, roles[i % roles.length], ground == null ? wagon.position() : new Vec3(spot.x, ground.getY(), spot.z), yaw);
        }
        return wagon;
    }

    private static @Nullable RealmWarriorEntity man(ServerLevel level, Leaguer leaguer, WarriorRole role, Vec3 at, float yaw) {
        RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(role).get().create(level, EntitySpawnReason.EVENT);
        if (man == null) {
            return null;
        }
        man.setRealm(leaguer.realm);
        man.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        man.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.EVENT, null);
        man.setRealm(leaguer.realm);
        man.joinRaid(leaguer.convoy, leaguer.gate);
        man.setPersistenceRequired();
        level.addFreshEntityWithPassengers(man);
        leaguer.guards.add(man.getUUID());
        return man;
    }

    static List<RealmWarriorEntity> men(ServerLevel level, Leaguer leaguer) {
        List<RealmWarriorEntity> out = new ArrayList<>();
        for (UUID id : leaguer.guards) {
            if (level.getEntity(id) instanceof RealmWarriorEntity man && man.isAlive() && !man.hasYielded()) {
                out.add(man);
            }
        }
        return out;
    }

    /** Unterwegs: Die Wachen bleiben beim Wagen. Er kommt an, wird abgefangen – oder verschwindet aus den Augen. */
    private static void escort(ServerLevel level, Leaguer leaguer, ServerPlayer player) {
        Entity found = leaguer.wagon == null ? null : level.getEntity(leaguer.wagon);
        List<RealmWarriorEntity> men = men(level, leaguer);
        if (!(found instanceof SiegeWagonEntity wagon) || !wagon.isAlive()) {
            // zerschlagen – oder gerade nicht geladen
            leaguer.lost += 20;
            if (!men.isEmpty()) {
                foiled(level, leaguer, player, null);
            } else if (leaguer.lost > 1200) {
                boolean through = level.getRandom().nextInt(2) == 0;
                if (through) {
                    arrived(level, leaguer, player);
                } else {
                    end(level, leaguer);
                }
            }
            return;
        }
        leaguer.lost = 0;
        if (men.isEmpty()) {
            foiled(level, leaguer, player, wagon);
            return;
        }
        double left = wagon.position().subtract(Vec3.atCenterOf(leaguer.gate)).horizontalDistance();
        if (left < 9.0) {
            arrived(level, leaguer, player);
            return;
        }
        boolean led = wagon.getLeashHolder() instanceof Entity holder && holder.isAlive() && men.stream().anyMatch(man -> man.getRootVehicle() == holder);
        int i = 0;
        // die Wachen gehen zu Fuß: Fallen sie zurück, wartet der Wagen; ihr Ziel liegt immer ein Stück voraus
        double behind = 0.0;
        for (RealmWarriorEntity man : men) {
            if (!man.isPassenger() && man.getTarget() == null) {
                behind = Math.max(behind, man.distanceTo(wagon));
            }
        }
        Vec3 ahead = Vec3.atCenterOf(leaguer.gate).subtract(wagon.position()).multiply(1.0, 0.0, 1.0).normalize().scale(behind > 11.0 ? 0.0 : 5.0);
        for (RealmWarriorEntity man : men) {
            if (man.getRootVehicle() == wagon.getLeashHolder()) {
                man.setRaidGoal(behind > 11.0 && behind < 30.0 ? man.blockPosition() : leaguer.gate);
                // ist der Wagen hängen geblieben, zieht er ihn frei
                if (wagon.getDeltaMovement().horizontalDistanceSqr() < 1.0e-4 && man.getNavigation().isDone() && level.getRandom().nextInt(4) == 0) {
                    wagon.setDeltaMovement(wagon.getDeltaMovement().add(0.0, 0.32, 0.0));
                }
                continue;
            }
            if (!led && !man.isPassenger() && man.getTarget() == null && !wagon.isLeashed()) {
                // der Reiter ist tot: Ein anderer nimmt den Wagen an die Leine und zieht ihn zu Fuß weiter
                if (man.distanceToSqr(wagon) < 4.0 * 4.0) {
                    wagon.setLeashedTo(man, true);
                    led = true;
                }
            }
            double a = i++ * 2.1;
            man.setRaidGoal(BlockPos.containing(wagon.position().add(ahead).add(Math.cos(a) * 3.2, 0.0, Math.sin(a) * 3.2)));
            if (man.getTarget() != null && man.getTarget().distanceToSqr(wagon) > 34.0 * 34.0) {
                man.setTarget(null);
            }
        }
    }

    private static void arrived(ServerLevel level, Leaguer leaguer, ServerPlayer player) {
        leaguer.came++;
        leaguer.stores = Math.min(leaguer.full, leaguer.stores + BRINGS);
        Leaguers.tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.train.came", leaguer.realm.shortName(), Leaguers.days(leaguer.stores)).withStyle(ChatFormatting.RED));
        level.playSound(null, leaguer.gate, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 5.0f, 1.1f);
        scatter(level, leaguer);
    }

    /** Abgefangen: Der Wagen samt Ladung bleibt stehen. */
    private static void foiled(ServerLevel level, Leaguer leaguer, ServerPlayer player, @Nullable SiegeWagonEntity wagon) {
        leaguer.caught++;
        leaguer.stores = Math.max(0.0f, leaguer.stores - COSTS);
        if (wagon != null) {
            wagon.dropLeash();
            wagon.setOwner(player.getUUID());
        }
        Leaguers.tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.train.caught", leaguer.realm.shortName()).withStyle(ChatFormatting.GREEN));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.3f);
        Leaguers.honour(level, leaguer, "kingdoms/supply_train");
        for (RealmWarriorEntity man : men(level, leaguer)) {
            // wer noch übrig ist, sieht zu, dass er fortkommt
            Vec3 away = man.position().subtract(Vec3.atCenterOf(leaguer.castle)).multiply(1.0, 0.0, 1.0).normalize().scale(70.0);
            man.goHome(BlockPos.containing(man.position().add(away)));
        }
        end(level, leaguer);
    }

    private static void end(ServerLevel level, Leaguer leaguer) {
        leaguer.convoy = null;
        leaguer.wagon = null;
        leaguer.guards.clear();
        leaguer.lost = 0;
        Leaguers.save(level);
    }

    /** Der Zug ist im Tor verschwunden (oder die Belagerung vorbei). */
    static void scatter(ServerLevel level, Leaguer leaguer) {
        if (leaguer.convoy == null) {
            return;
        }
        if (leaguer.wagon != null && level.getEntity(leaguer.wagon) instanceof SiegeWeaponEntity wagon) {
            puff(level, wagon);
            wagon.dropLeash();
            wagon.discard();
        }
        for (RealmWarriorEntity man : men(level, leaguer)) {
            puff(level, man);
            Entity horse = man.getRootVehicle();
            if (horse != man) {
                horse.discard();
            }
            man.discard();
        }
        end(level, leaguer);
    }

    static void puff(ServerLevel level, Entity entity) {
        level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY() + 1.0, entity.getZ(), 10, Mth.clamp(entity.getBbWidth() * 0.4, 0.3, 1.2), 0.5, 0.3, 0.02);
    }
}
