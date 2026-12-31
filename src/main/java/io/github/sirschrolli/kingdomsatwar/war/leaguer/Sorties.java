package io.github.sirschrolli.kingdomsatwar.war.leaguer;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.camp.Camp;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.registry.Warfields;
import io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.war.feud.BattleWreckBlock;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jspecify.annotations.Nullable;

/**
 * Ausfälle (seit 2.0, Teil 10): In der Nacht öffnet sich leise das Tor der belagerten Burg. Eine Schar schleicht sich an das Lager heran, steckt die Zelte an und schlägt auf die
 * Belagerungsgeräte ein. Vor dem Morgen ziehen sie sich zurück – wenn man sie lässt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Sorties {
    private static final long PREFIX = 0x4B41_5A46_0000_0000L;
    private static final long LONG = 1700L;

    private Sorties() {}

    static void tick(ServerLevel level, Leaguer leaguer, ServerPlayer player, long now) {
        long time = Math.floorMod(now, Leaguers.DAY);
        blaze(level, leaguer);
        if (leaguer.sortie != null) {
            run(level, leaguer, player, time);
            return;
        }
        long night = Math.floorDiv(now, Leaguers.DAY);
        if (time < 14200L || time > 19800L || leaguer.night == night || leaguer.stores <= 0.0f && !leaguer.merciless || leaguer.convoy != null) {
            return;
        }
        if (!level.isPositionEntityTicking(leaguer.camp) || !level.isPositionEntityTicking(leaguer.gate) || level.getRandom().nextInt(70) != 0) {
            return;
        }
        leaguer.night = night;
        if (level.getRandom().nextInt(4) != 0) {                                              // (nicht in jeder Nacht)
            send(level, leaguer, player);
        }
        Leaguers.save(level);
    }

    /** Die Schar schleicht aus dem Tor. Gibt zurück, wie viele es sind. */
    static int send(ServerLevel level, Leaguer leaguer, ServerPlayer player) {
        int size = Diplomacy.size(leaguer.realm);
        int count = Math.min(4 + 2 * size, Math.max(0, Leaguers.strength(level, leaguer) - 4));
        if (count < 3) {
            return 0;
        }
        leaguer.sortie = new UUID(PREFIX | level.getRandom().nextInt() & 0xFFFFFFFFL, level.getRandom().nextLong());
        leaguer.until = level.getGameTime() + LONG;
        leaguer.fleeing = false;
        leaguer.out.clear();
        leaguer.burnt = 0;
        WarriorRole[] roles = {WarriorRole.CAPTAIN, WarriorRole.FOOTMAN, WarriorRole.FOOTMAN, WarriorRole.HALBERDIER, WarriorRole.KNIGHT, WarriorRole.FOOTMAN, WarriorRole.GREATSWORD};
        Vec3 way = Vec3.atCenterOf(leaguer.camp).subtract(Vec3.atCenterOf(leaguer.gate)).multiply(1.0, 0.0, 1.0).normalize();
        Vec3 side = new Vec3(-way.z, 0.0, way.x);
        float yaw = (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0f;
        for (int i = 0; i < count; i++) {
            Vec3 spot = Vec3.atBottomCenterOf(leaguer.gate).add(side.scale((i % 3 - 1) * 1.5)).add(way.scale(-(i / 3) * 1.6));
            BlockPos ground = Leaguers.ground(level, BlockPos.containing(spot));
            if (ground == null || Math.abs(ground.getY() - leaguer.gate.getY()) > 3) {
                ground = leaguer.gate;
                spot = Vec3.atBottomCenterOf(ground);
            }
            RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(size < 2 && i == 0 ? WarriorRole.FOOTMAN : roles[i % roles.length]).get().create(level, EntitySpawnReason.EVENT);
            if (man == null) {
                continue;
            }
            man.setRealm(leaguer.realm);
            man.snapTo(spot.x, ground.getY(), spot.z, yaw, 0.0f);
            man.finalizeSpawn(level, level.getCurrentDifficultyAt(ground), EntitySpawnReason.EVENT, null);
            man.setRealm(leaguer.realm);
            man.joinRaid(leaguer.sortie, leaguer.camp);
            man.setPersistenceRequired();
            level.addFreshEntity(man);
            leaguer.out.add(man.getUUID());
        }
        leaguer.sent = leaguer.out.size();
        leaguer.sorties++;
        level.playSound(null, leaguer.gate, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.HOSTILE, 3.0f, 0.55f);
        KingdomsAtWar.LOGGER.info("Ausfall aus {}: {} Krieger", leaguer.realm.id(), leaguer.sent);
        return leaguer.sent;
    }

    static List<RealmWarriorEntity> men(ServerLevel level, Leaguer leaguer) {
        List<RealmWarriorEntity> out = new ArrayList<>();
        for (UUID id : leaguer.out) {
            if (level.getEntity(id) instanceof RealmWarriorEntity man && man.isAlive() && !man.hasYielded()) {
                out.add(man);
            }
        }
        return out;
    }

    static void run(ServerLevel level, Leaguer leaguer, ServerPlayer player, long time) {
        List<RealmWarriorEntity> men = men(level, leaguer);
        if (men.isEmpty()) {
            if (!leaguer.fleeing) {
                Leaguers.tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.sortie.beaten", leaguer.realm.shortName()).withStyle(ChatFormatting.GREEN));
                leaguer.stores = Math.max(0.0f, leaguer.stores - 0.3f);
                Leaguers.honour(level, leaguer, "kingdoms/sortie");
            }
            end(level, leaguer);
            return;
        }
        if (!leaguer.fleeing) {
            // die Wachen im Lager merken es, sobald die Ersten heran sind
            if (!leaguer.noticed && men.stream().anyMatch(man -> man.distanceToSqr(Vec3.atCenterOf(leaguer.camp)) < 46.0 * 46.0)) {
                leaguer.noticed = true;
                Leaguers.title(level, leaguer, Component.translatable("leaguer.kingdomsatwar.sortie.title").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                        Component.translatable("leaguer.kingdomsatwar.sortie.subtitle", leaguer.realm.displayName()).withStyle(ChatFormatting.GOLD));
                level.playSound(null, leaguer.camp, ModSounds.TROOP_HORN_CHARGE.get(), SoundSource.PLAYERS, 5.0f, 1.15f);
                level.playSound(null, leaguer.camp, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 4.0f, 1.3f);
            }
            if (time > 22200L || time < 12500L || level.getGameTime() > leaguer.until || men.size() * 3 <= leaguer.sent) {
                retreat(level, leaguer, player, men);
                return;
            }
            raid(level, leaguer, player, men);
            return;
        }
        for (RealmWarriorEntity man : men) {
            if (man.position().subtract(Vec3.atCenterOf(leaguer.gate)).horizontalDistance() < 7.0 || level.getGameTime() > leaguer.until + 1600L) {
                SupplyTrains.puff(level, man);
                leaguer.out.remove(man.getUUID());
                man.discard();
            } else {
                man.setRaidGoal(leaguer.gate);
                if (man.getTarget() != null && man.distanceToSqr(man.getTarget()) > 5.0 * 5.0) {
                    man.setTarget(null);
                }
            }
        }
        if (leaguer.out.isEmpty()) {
            end(level, leaguer);
        }
    }

    /** Im Lager: Wer gerade niemanden vor sich hat, steckt das nächste Zelt an oder schlägt auf ein Geschütz ein. */
    private static void raid(ServerLevel level, Leaguer leaguer, ServerPlayer player, List<RealmWarriorEntity> men) {
        boolean griefing = level.getGameRules().get(GameRules.MOB_GRIEFING);
        List<BlockPos> tents = griefing ? Camp.tents(level, leaguer.camp, Leaguers.CAMP) : List.of();
        List<SiegeWeaponEntity> engines = level.getEntitiesOfClass(SiegeWeaponEntity.class, new AABB(leaguer.camp).inflate(Leaguers.CAMP + 12.0, 20.0, Leaguers.CAMP + 12.0),
                engine -> engine.isAlive() && leaguer.player.equals(engine.owner()));
        for (RealmWarriorEntity man : men) {
            if (man.getTarget() != null && man.distanceToSqr(man.getTarget()) < 12.0 * 12.0) {
                continue;
            }
            Vec3 goal = null;
            BlockPos tent = null;
            SiegeWeaponEntity engine = null;
            double best = Double.MAX_VALUE;
            for (BlockPos pos : tents) {
                double d = man.distanceToSqr(Vec3.atCenterOf(pos));
                if (d < best) {
                    best = d;
                    tent = pos;
                    goal = Vec3.atCenterOf(pos);
                }
            }
            for (SiegeWeaponEntity thing : engines) {
                double d = man.distanceToSqr(thing);
                if (d < best) {
                    best = d;
                    engine = thing;
                    tent = null;
                    goal = thing.position();
                }
            }
            if (goal == null) {
                man.setRaidGoal(leaguer.camp);
                continue;
            }
            man.setRaidGoal(BlockPos.containing(goal));
            if (best > 2.4 * 2.4 && best < 7.0 * 7.0) {
                man.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.1);                    // (der Marsch endet drei Schritte davor)
            }
            if (best > 4.6 * 4.6 || best > 2.6 * 2.6 && level.getRandom().nextInt(3) != 0) {
                continue;
            }
            if (man.fighter() != null) {
                man.fighter().gesture("befehl");
            }
            if (tent != null) {
                burn(level, leaguer, tent);
                tents = tents.stream().filter(pos -> Camp.isTentHead(level.getBlockState(pos))).toList();
                if (leaguer.burnt++ == 0) {
                    Leaguers.tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.sortie.burns").withStyle(ChatFormatting.RED));
                }
            } else if (engine != null) {
                engine.hurtServer(level, level.damageSources().mobAttack(man), 9.0f);
                level.playSound(null, engine.blockPosition(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.8f, 0.8f);
            }
        }
    }

    /** Was gerade brennt, brennt noch ein paar Sekunden lichterloh. */
    private static void blaze(ServerLevel level, Leaguer leaguer) {
        leaguer.fires.replaceAll((pos, left) -> left - 1);
        leaguer.fires.values().removeIf(left -> left <= 0);
        leaguer.fires.forEach((pos, left) -> {
            level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6 + left * 2, 0.5, 0.35, 0.5, 0.03);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 2, 0.3, 0.2, 0.3, 0.02);
            level.playSound(null, pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.HOSTILE, 1.6f, 0.8f);
        });
    }

    /** Am nächsten Tag glüht nichts mehr, am übernächsten ist die Stelle verschwunden. */
    static void cool(ServerLevel level, Leaguer leaguer, boolean all) {
        for (BlockPos pos : List.copyOf(leaguer.ashes)) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!state.is(Warfields.BATTLE_WRECK.get())) {
                leaguer.ashes.remove(pos);
            } else if (all || state.getValue(BattleWreckBlock.GROWN)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                leaguer.ashes.remove(pos);
            } else {
                level.setBlock(pos, state.setValue(BattleWreckBlock.GROWN, true), Block.UPDATE_ALL);
            }
        }
    }

    /** Ein Zelt geht in Flammen auf; zurück bleibt eine schwelende Brandstelle. */
    static void burn(ServerLevel level, Leaguer leaguer, BlockPos head) {
        BlockState state = level.getBlockState(head);
        if (!Camp.isTentHead(state)) {
            return;
        }
        BlockPos foot = head.relative(state.getValue(AbstractBedBlock.FACING).getOpposite());
        for (BlockPos pos : new BlockPos[] {head, foot}) {
            level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 26, 0.45, 0.4, 0.45, 0.04);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 14, 0.4, 0.5, 0.4, 0.03);
            level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.2, 0.3, 0.0);
        }
        level.playSound(null, head, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.4f, 0.8f);
        level.setBlock(foot, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        BlockState pyre = Warfields.BATTLE_WRECK.get().defaultBlockState().setValue(BattleWreckBlock.KIND, BattleWreckBlock.Kind.PYRE).setValue(BattleWreckBlock.SEARCHED, true)
                .setValue(BattleWreckBlock.FACING, state.getValue(AbstractBedBlock.FACING));
        boolean stands = level.getBlockState(head.below()).isFaceSturdy(level, head.below(), net.minecraft.core.Direction.UP);
        level.setBlock(head, stands ? pyre : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        if (stands) {
            leaguer.ashes.add(head.immutable());
            leaguer.fires.put(head.immutable(), 9);
        }
    }

    private static void retreat(ServerLevel level, Leaguer leaguer, ServerPlayer player, List<RealmWarriorEntity> men) {
        leaguer.fleeing = true;
        leaguer.until = level.getGameTime();
        for (RealmWarriorEntity man : men) {
            man.setTarget(null);
            man.setRaidGoal(leaguer.gate);
        }
        level.playSound(null, men.getFirst().blockPosition(), ModSounds.TROOP_HORN_RETREAT.get(), SoundSource.HOSTILE, 4.0f, 1.1f);
        Leaguers.tell(level, leaguer, Component.translatable(leaguer.burnt > 0 ? "leaguer.kingdomsatwar.sortie.retreat.burnt" : "leaguer.kingdomsatwar.sortie.retreat", leaguer.realm.shortName(),
                leaguer.burnt).withStyle(ChatFormatting.YELLOW));
        if (men.size() * 2 <= leaguer.sent) {
            Leaguers.honour(level, leaguer, "kingdoms/sortie");
        }
        Leaguers.save(level);
    }

    private static void end(ServerLevel level, Leaguer leaguer) {
        leaguer.sortie = null;
        leaguer.out.clear();
        leaguer.noticed = false;
        leaguer.fleeing = false;
        Leaguers.save(level);
    }

    static void scatter(ServerLevel level, Leaguer leaguer) {
        if (leaguer.sortie == null) {
            return;
        }
        for (RealmWarriorEntity man : men(level, leaguer)) {
            SupplyTrains.puff(level, man);
            man.discard();
        }
        end(level, leaguer);
    }

    /** Wer beim Ausfall fällt, fehlt auf den Mauern. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof RealmWarriorEntity man) || !(man.level() instanceof ServerLevel level) || man.raid() == null) {
            return;
        }
        for (Leaguer leaguer : Leaguers.book(level).leaguers) {
            if (man.raid().equals(leaguer.sortie)) {
                leaguer.out.remove(man.getUUID());
                RealmState state = RealmState.of(level);
                state.warriorFallen(leaguer.realm);
                state.save(level);
                return;
            }
        }
    }

    /** (Für Tests.) */
    static @Nullable SoldierEntity anySoldier(ServerLevel level, Leaguer leaguer) {
        List<SoldierEntity> men = Leaguers.soldiers(level, leaguer.player, leaguer.camp);
        return men.isEmpty() ? null : men.getFirst();
    }
}
