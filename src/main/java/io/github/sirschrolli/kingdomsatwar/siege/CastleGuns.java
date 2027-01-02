package io.github.sirschrolli.kingdomsatwar.siege;

import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Disguise;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastle;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Kanonen der Reiche (seit 2.0, Teil 10): Auf den Türmen jeder Burg stehen neben den Schützen Drachenkanonen. Ein Krieger in der Nähe bedient sie; sie schießen auf Feinde vor
 * der Burg, auf ihre Belagerungswaffen und ihre Drachen. Fällt die Mannschaft, schweigen sie – und wer hinaufsteigt, kann sie herumdrehen.
 */
public final class CastleGuns {
    private static final double RANGE = 76.0;
    private static final double TOO_CLOSE = 9.0;
    /** So nah muss jemand stehen, der sie bedient. */
    private static final double CREW = 5.0;
    /** Die Mannschaft der Burg lädt gemächlicher als ein geübter Schütze. */
    private static final int PAUSE = 110;
    /** Fehlt eine, kommt nach zwei ruhigen Tagen Ersatz. */
    private static final long REPLACED = 48_000L;

    private CastleGuns() {}

    /** Wann eine Burg zuletzt mit Kanonen versorgt wurde (an der Oberwelt gespeichert). */
    public static final class Supply {
        public static final Codec<Supply> CODEC = Codec.unboundedMap(Codec.STRING, Codec.LONG).xmap(Supply::new, s -> s.since);

        final Map<String, Long> since = new HashMap<>();

        public Supply() {}

        private Supply(Map<String, Long> since) {
            this.since.putAll(since);
        }
    }

    /** So viele Kanonen hat die Burg: eine Stammburg vier, eine große Burg drei, eine gewöhnliche zwei, ein Wohnturm eine. */
    static int count(Realm realm) {
        return switch (realm.seat()) {
            case STRONGHOLD -> 4;
            case FORTRESS -> 3;
            case CASTLE -> 2;
            case KEEP -> 1;
        };
    }

    /** Stellt Kanonen auf die Türme dieser Burg: beim ersten Mal alle, später nur, was fehlt (und nur, wenn niemand zusieht). Gibt zurück, wie viele. */
    public static int equip(ServerLevel level, RealmCastlePiece castle) {
        Realm realm = castle.realm();
        if (RealmState.of(level).isConquered(realm) || !level.isPositionEntityTicking(castle.center())) {
            return 0;
        }
        Supply supply = level.getData(ModAttachments.CASTLE_GUNS);
        Long last = supply.since.get(realm.id());
        long now = level.getGameTime();
        if (last != null && now - last < REPLACED) {
            return 0;
        }
        BlockPos center = castle.center();
        if (last != null && level.getNearestPlayer(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 70.0, false) != null) {
            return 0;
        }
        List<SiegeWeaponEntity> guns = level.getEntitiesOfClass(SiegeWeaponEntity.class, AABB.of(castle.getBoundingBox()).inflate(4.0), gun -> realm.id().equals(gun.garrison()));
        int missing = last == null ? count(realm) - guns.size() : Math.min(1, count(realm) - guns.size());
        int placed = 0;
        for (BlockPos post : posts(castle)) {
            if (placed >= missing) {
                break;
            }
            if (!level.isPositionEntityTicking(post)) {
                return placed;                                                                    // (die Burg ist noch nicht ganz da)
            }
            if (guns.stream().anyMatch(gun -> gun.position().distanceToSqr(Vec3.atBottomCenterOf(post)) < 5.0 * 5.0)) {
                continue;
            }
            SiegeWeaponEntity gun = place(level, realm, post, center);
            if (gun != null) {
                guns.add(gun);
                placed++;
            }
        }
        supply.since.put(realm.id(), now);
        level.setData(ModAttachments.CASTLE_GUNS, supply);
        return placed;
    }

    /** Die höchsten Posten der Schützen, die am weitesten auseinander liegen zuerst. */
    static List<BlockPos> posts(RealmCastlePiece castle) {
        List<BlockPos> out = new ArrayList<>();
        List<RealmCastle.Post> all = new ArrayList<>(castle.plan().posts());
        all.removeIf(post -> !post.role().equals("crossbowman") && !post.role().equals("archer"));
        // auf die Türme (dort stehen die Armbrustschützen), dann auf den Wehrgang
        all.sort(Comparator.comparingInt((RealmCastle.Post post) -> post.role().equals("crossbowman") ? 0 : 1).thenComparingInt(post -> -post.y()));
        List<BlockPos> rest = new ArrayList<>();
        for (RealmCastle.Post post : all) {
            rest.add(castle.world(new BlockPos(post.x(), post.y(), post.z())));
        }
        while (!rest.isEmpty()) {
            BlockPos next = out.isEmpty() ? rest.getFirst()
                    : rest.stream().limit(8).max(Comparator.comparingDouble(pos -> out.stream().mapToDouble(o -> o.distSqr(pos)).min().orElse(0.0))).orElse(rest.getFirst());
            rest.remove(next);
            out.add(next);
        }
        return out;
    }

    /** Neben diesen Posten, wo Platz ist und fester Boden: eine Kanone, die von der Burg weg zeigt. */
    static @Nullable SiegeWeaponEntity place(ServerLevel level, Realm realm, BlockPos post, BlockPos center) {
        SiegeWeaponEntity gun = ModEntities.CANNON.get().create(level, EntitySpawnReason.STRUCTURE);
        if (gun == null) {
            return null;
        }
        Vec3 stand = Vec3.atBottomCenterOf(post);
        Vec3 out = stand.subtract(Vec3.atBottomCenterOf(center)).multiply(1.0, 0.0, 1.0).normalize();
        float yaw = (float) (Mth.atan2(-out.x, out.z) * Mth.RAD_TO_DEG);
        List<Vec3> spots = new ArrayList<>();
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                Vec3 spot = stand.add(x * 0.5, 0.0, z * 0.5);
                double d = spot.distanceTo(stand);
                if (d >= 1.45 && d <= 3.2) {
                    spots.add(spot);
                }
            }
        }
        // am liebsten nah am Schützen und eher zur Feldseite
        spots.sort(Comparator.comparingDouble(spot -> spot.distanceTo(stand) - 0.4 * spot.subtract(stand).dot(out)));
        for (Vec3 spot : spots) {
            gun.snapTo(spot.x, spot.y, spot.z, yaw, 0.0f);
            AABB box = gun.getBoundingBox();
            if (level.noCollision(gun, box.deflate(0.03)) && carried(level, box) && level.getEntitiesOfClass(SiegeWeaponEntity.class, box).isEmpty()) {
                gun.setGarrison(realm.id());
                gun.setHealthFraction(1.0f);
                gun.setAmmo(gun.capacity());
                level.addFreshEntity(gun);
                return gun;
            }
        }
        return null;
    }

    /** Steht sie auf allen vier Seiten auf festem Boden? */
    private static boolean carried(ServerLevel level, AABB box) {
        for (double x : new double[] {box.minX + 0.1, box.maxX - 0.1}) {
            for (double z : new double[] {box.minZ + 0.1, box.maxZ - 0.1}) {
                BlockPos below = BlockPos.containing(x, box.minY - 0.2, z);
                if (level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    // =====================================================================================
    // Die Mannschaft
    // =====================================================================================

    /** Wer sie gerade bedient: der nächste Krieger des Reichs, der bei Verstand ist. */
    static @Nullable RealmWarriorEntity gunner(ServerLevel level, SiegeWeaponEntity gun) {
        return level.getEntitiesOfClass(RealmWarriorEntity.class, gun.getBoundingBox().inflate(CREW, 2.5, CREW), man -> man.isAlive() && man.realm().id().equals(gun.garrison())
                && !man.hasYielded() && !man.isPanicking() && !man.role().beast() && !man.role().mounted() && man.role() != WarriorRole.LORD).stream()
                .min(Comparator.comparingDouble(gun::distanceToSqr)).orElse(null);
    }

    static void tick(ServerLevel level, SiegeWeaponEntity gun) {
        Realm realm = Realm.byId(gun.garrison());
        if (realm != null && io.github.sirschrolli.kingdomsatwar.war.fall.Successions.gone(realm)) {
            realm = io.github.sirschrolli.kingdomsatwar.war.fall.Successions.now(realm);       // (in der Burg herrscht jetzt ein anderes Reich)
            gun.setGarrison(realm.id());
        }
        RealmState state = RealmState.of(level);
        if (realm == null) {
            gun.setGarrison(null);
            return;
        }
        if (state.isConquered(realm)) {
            // die Burg ist gefallen: Ihre Kanonen gehören dem Sieger
            gun.setOwner(state.conqueror(realm));
            gun.setGarrison(null);
            return;
        }
        SiegeCrew.Orders orders = gun.orders;
        if ((level.getGameTime() + gun.getId()) % 20 == 0) {
            RealmWarriorEntity gunner = gunner(level, gun);
            LivingEntity foe = gunner == null || state.hushed(realm, level.getGameTime()) ? null : target(level, gun, gunner, realm);
            Entity engine = foe != null || gunner == null ? null : engine(level, gun, realm);
            orders.autoTarget = foe != null ? foe.getUUID() : engine != null ? engine.getUUID() : null;
            orders.gunner = gunner == null ? null : gunner.getUUID();
        }
        if (orders.autoTarget == null || orders.gunner == null || !(level.getEntity(orders.gunner) instanceof RealmWarriorEntity gunner) || !gunner.isAlive()) {
            return;
        }
        Entity target = level.getEntity(orders.autoTarget);
        if (target == null || !target.isAlive()) {
            orders.autoTarget = null;
            return;
        }
        Vec3 aim = target instanceof LivingEntity living ? SiegeCrew.lead(gun, living) : target.position().add(0.0, 0.6, 0.0);
        float yaw = (float) (Mth.atan2(-(aim.x - gun.getX()), aim.z - gun.getZ()) * Mth.RAD_TO_DEG);
        gun.turnToward(yaw, gun.siege().turnRate() * 0.8f);
        gun.aimAt(aim);
        gunner.getLookControl().setLookAt(aim.x, aim.y, aim.z);
        if (gun.yawError(yaw) < 3.0f && gun.sinceFired(0.0f) >= gun.siege().reload() + PAUSE) {
            RandomSource random = level.getRandom();
            // sie sind geübt, aber keine Scharfschützen: Auf weite Entfernung geht jede zweite Kugel daneben
            double off = Math.sqrt(gun.distanceToSqr(target)) * 0.035;
            gun.aimAt(aim.add(random.nextGaussian() * off, random.nextGaussian() * off * 0.5, random.nextGaussian() * off));
            gun.turnToward(yaw + (float) random.nextGaussian() * 1.4f, 6.0f);
            gun.setAmmo(gun.capacity());
            if (gun.fire(level, gunner) && gunner.fighter() != null) {
                gunner.fighter().gesture("befehl");
            }
        }
    }

    /** Feinde vor der Burg: Drachen zuerst, dann Spieler im Krieg und ihre Soldaten – wen man sieht und wer nicht schon unter der Mauer steht. */
    private static @Nullable LivingEntity target(ServerLevel level, SiegeWeaponEntity gun, RealmWarriorEntity gunner, Realm realm) {
        RealmState state = RealmState.of(level);
        LivingEntity best = null;
        double least = Double.MAX_VALUE;
        AABB area = gun.getBoundingBox().inflate(RANGE, 60.0, RANGE);
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && (e instanceof Player || e instanceof SoldierEntity || e instanceof DragonEntity))) {
            double weight;
            if (one instanceof ServerPlayer player) {
                if (player.isCreative() || player.isSpectator() || !state.atWar(realm, player.getUUID()) || player.isInvisible() || Disguise.fools(level, realm, player)) {
                    continue;
                }
                weight = 1.0;
            } else if (one instanceof SoldierEntity soldier) {
                if (soldier.getOwnerId() == null || !state.atWar(realm, soldier.getOwnerId())) {
                    continue;
                }
                weight = 1.15;
            } else if (one instanceof DragonEntity dragon) {
                UUID owner = DragonWar.ownerOf(dragon);
                if (owner == null || !state.atWar(realm, owner) || dragon.onGround() && dragon.getTarget() == null) {
                    continue;
                }
                weight = 0.5;
            } else {
                continue;
            }
            double d = one.distanceTo(gun);
            if (d < TOO_CLOSE || d > RANGE || d * weight >= least || !sees(level, gun, one)) {
                continue;
            }
            least = d * weight;
            best = one;
        }
        return best;
    }

    /** Eine Belagerungswaffe der Feinde (Kanone gegen Kanone). */
    private static @Nullable Entity engine(ServerLevel level, SiegeWeaponEntity gun, Realm realm) {
        RealmState state = RealmState.of(level);
        return level.getEntitiesOfClass(SiegeWeaponEntity.class, gun.getBoundingBox().inflate(RANGE, 40.0, RANGE), one -> one.garrison() == null && one.owner() != null
                        && state.atWar(realm, one.owner()) && one.distanceTo(gun) > TOO_CLOSE && sees(level, gun, one)).stream()
                .min(Comparator.comparingDouble(gun::distanceToSqr)).orElse(null);
    }

    /** Freie Bahn von der Mündung aus (in diese Richtung gedreht)? */
    private static boolean sees(ServerLevel level, SiegeWeaponEntity gun, Entity target) {
        Vec3 to = target.getBoundingBox().getCenter();
        Vec3 pivot = gun.position().add(0.0, 1.13, 0.0);
        Vec3 dir = to.subtract(pivot);
        double pitch = Mth.atan2(dir.y, dir.horizontalDistance()) * Mth.RAD_TO_DEG;
        if (pitch < gun.siege().lowest() - 8.0 || pitch > gun.siege().highest()) {
            return false;
        }
        Vec3 muzzle = pivot.add(dir.normalize().scale(1.85));
        return level.clip(new ClipContext(muzzle, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, gun)).getType() == HitResult.Type.MISS;
    }

    // =====================================================================================
    // Erobert
    // =====================================================================================

    /** Ein Spieler greift nach ihr: Steht noch jemand dabei, der sie bedient, muss der erst weichen. */
    static InteractionResult seize(ServerLevel level, SiegeWeaponEntity gun, Player player) {
        RealmWarriorEntity gunner = gunner(level, gun);
        Realm realm = Realm.byId(gun.garrison());
        if (gunner != null) {
            player.sendOverlayMessage(Component.translatable("siege.kingdomsatwar.gun.manned").withStyle(ChatFormatting.RED));
            if (realm != null && !player.isCreative()) {
                gunner.setTarget(player);
            }
            return InteractionResult.SUCCESS;
        }
        gun.setGarrison(null);
        gun.setOwner(player.getUUID());
        level.playSound(null, gun.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 0.7f);
        player.sendOverlayMessage(Component.translatable("siege.kingdomsatwar.gun.seized").withStyle(ChatFormatting.GOLD));
        return InteractionResult.SUCCESS;
    }
}
