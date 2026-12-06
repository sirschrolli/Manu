package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Link;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Was in den Dungeons umgeht (seit 3.2.5) – Flüche und Segen mit eigenen Wesen: die Trugbilder zwischen den Gegnern, der Verfolger,
 * der eigene Schatten in den großen Sälen, der Kobold mit den langen Fingern und das Irrlicht, das den Weg zum Endgegner zeigt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonHaunts {
    /** Woran man ein Trugbild erkennt (es zerstiebt bei Berührung). */
    public static final String PHANTOM_TAG = "kaw_phantom";
    /** Der Verfolger, der Kobold, das Irrlicht – dazu je {@code kaw_haunt_<Spieler>}. */
    public static final String PURSUER_TAG = "kaw_pursuer";
    public static final String THIEF_TAG = "kaw_thief";
    public static final String WISP_TAG = "kaw_guide_wisp";
    static final String OWNER_TAG = "kaw_haunt_";

    /** Der Verfolger: so lange nach dem Betreten erscheint er, so lange bleibt er nach einem Treffer fort (Ticks). */
    static final int PURSUER_DELAY = 600;
    static final int PURSUER_AWAY = 400;
    /** Der Kobold: frühestens so lange nach dem Betreten (dazu ein Zufall), so lange kann man ihn jagen, so lange dauert es bis zum nächsten. */
    static final int THIEF_DELAY = 1200;
    static final int THIEF_ESCAPE = 3000;
    static final int THIEF_AGAIN = 3600;
    /** Blöcke je Tick: der Kobold etwas langsamer als ein rennender Spieler, das Irrlicht etwas schneller. */
    static final double THIEF_SPEED = 0.26;
    static final double WISP_SPEED = 0.32;

    /** Was einem Spieler im Dungeon folgt. */
    private static final class Haunt {
        /** Wo er in den letzten dreißig Sekunden ging (eine Stelle je Sekunde) – der Verfolger geht ihm nach. */
        final ArrayDeque<Vec3> trail = new ArrayDeque<>();
        @Nullable ServerLevel level;
        int pursuer;
        long pursuerBack;
        int thief;
        long thiefNext = -1;
        long thiefGone;
        List<Vec3> thiefPath = List.of();
        int thiefStep;
        int wisp;
        List<Vec3> wispPath = List.of();
        /** Die Säle, in denen der Schatten schon erschien. */
        final Set<Integer> halls = new HashSet<>();
    }

    private static final Map<UUID, Haunt> HAUNTS = new HashMap<>();

    private DungeonHaunts() {}

    /** Beim Hinausgehen (oder Sterben): Verfolger, Kobold und Irrlicht verschwinden. */
    static void forget(ServerPlayer player) {
        Haunt haunt = HAUNTS.remove(player.getUUID());
        if (haunt != null && haunt.level != null) {
            for (int id : new int[] {haunt.pursuer, haunt.thief, haunt.wisp}) {
                Entity entity = id != 0 ? haunt.level.getEntity(id) : null;
                if (entity != null) {
                    puff(entity);
                    entity.discard();
                }
            }
        }
    }

    /** Für die Spiele der Tests: alles vergessen. */
    public static void reset() {
        HAUNTS.clear();
    }

    /** Aus {@link DungeonBaneEvents#tick} (alle zehn Ticks). */
    static void tick(DungeonBane bane, ServerPlayer player, long inside) {
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(player.level().getServer()).at(player);
        if (dungeon == null) {
            return;
        }
        Haunt haunt = HAUNTS.computeIfAbsent(player.getUUID(), id -> new Haunt());
        haunt.level = player.level();
        switch (bane) {
            case PHANTOMS -> touch(player);
            case THE_PURSUER -> pursue(player, haunt, inside);
            case DOPPELGANGER -> doppelganger(player, dungeon, haunt);
            case LIGHT_FINGERS -> thief(player, dungeon, haunt);
            case WILL_O_WISP -> wisp(player, dungeon, haunt);
            default -> { }
        }
    }

    /** Ein Wesen zerstiebt: Rauch, ein leiser Laut. */
    private static void puff(Entity entity) {
        if (entity.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY(0.5), entity.getZ(), 14, 0.25, 0.4, 0.25, 0.02);
            level.sendParticles(ParticleTypes.SMOKE, entity.getX(), entity.getY(0.5), entity.getZ(), 8, 0.2, 0.3, 0.2, 0.01);
            level.playSound(null, entity.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 0.6f, 1.4f);
        }
    }

    /** Alte Wesen dieses Spielers (nach einem Neustart), außer dem einen, das bleibt. */
    private static void sweep(ServerLevel level, ServerPlayer player, String tag, int keep) {
        String owner = OWNER_TAG + player.getUUID();
        for (Entity entity : level.getEntities((Entity) null, player.getBoundingBox().inflate(192.0, 96.0, 192.0),
                e -> e.getId() != keep && e.entityTags().contains(tag) && e.entityTags().contains(owner))) {
            entity.discard();
        }
    }

    // =====================================================================================
    // Trugbilder
    // =====================================================================================

    /** Wer einem Trugbild zu nahe kommt, vor dem zerstiebt es. */
    private static void touch(ServerPlayer player) {
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(1.2), m -> m.entityTags().contains(PHANTOM_TAG))) {
            puff(mob);
            mob.discard();
        }
    }

    /** Trugbilder verletzen niemanden – und zerstieben bei jedem Treffer. Den Verfolger trifft nichts (er ist unverwundbar). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.entityTags().contains(PHANTOM_TAG)) {
            event.setCanceled(true);
            if (!target.level().isClientSide()) {
                puff(target);
                target.discard();
            }
            return;
        }
        Entity source = event.getSource().getEntity();
        if (source != null && source.entityTags().contains(PHANTOM_TAG)) {
            event.setCanceled(true);
        }
    }

    // =====================================================================================
    // Der Verfolger
    // =====================================================================================

    /**
     * Der Verfolger: Eine halbe Minute nach dem Betreten tritt ein Schatten auf die Spur des Spielers und folgt ihr – unverwundbar,
     * angesehen nur schleichend, unbeobachtet schnell. Trifft er, zerfließt er und kommt erst nach einer Weile weiter hinten wieder.
     */
    private static void pursue(ServerPlayer player, Haunt haunt, long inside) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        if (inside % 20 < 10 && !player.level().getBlockState(player.blockPosition().below()).getCollisionShape(player.level(),
                player.blockPosition().below()).isEmpty()) {
            haunt.trail.addLast(player.position());
            while (haunt.trail.size() > 30) {
                haunt.trail.removeFirst();
            }
        }
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        Entity shade = haunt.pursuer != 0 ? level.getEntity(haunt.pursuer) : null;
        if (shade == null || !shade.isAlive()) {
            haunt.pursuer = 0;
            if (inside < PURSUER_DELAY || now < haunt.pursuerBack || haunt.trail.size() < 12) {
                return;
            }
            sweep(level, player, PURSUER_TAG, 0);
            Vec3 at = haunt.trail.peekFirst();
            var stalker = ModEntities.SHADE_STALKER.get().create(level, EntitySpawnReason.EVENT);
            if (stalker == null) {
                return;
            }
            stalker.snapTo(at.x, at.y, at.z, player.getYRot(), 0.0f);
            stalker.setPermanentlyInvulnerable(true);
            stalker.setPersistenceRequired();
            stalker.addTag(PURSUER_TAG);
            stalker.addTag(OWNER_TAG + player.getUUID());
            AttributeInstance speed = stalker.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                speed.addPermanentModifier(new AttributeModifier(DungeonBane.MODIFIER.withSuffix("_pursuer"), -0.3,
                        AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
            stalker.setTarget(player);
            level.addFreshEntity(stalker);
            haunt.pursuer = stalker.getId();
            level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 1.0, at.z, 20, 0.3, 0.6, 0.3, 0.02);
            level.playSound(null, BlockPos.containing(at), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.0f, 0.5f);
            return;
        }
        // abgehängt (oder eine Ebene tiefer): Er tritt wieder auf die Spur, ein gutes Stück hinter dem Spieler.
        if (shade.distanceToSqr(player) > 40 * 40 || Math.abs(shade.getY() - player.getY()) > 8.0) {
            Vec3 at = haunt.trail.isEmpty() ? player.position() : haunt.trail.peekFirst();
            if (at.distanceToSqr(player.position()) > 10 * 10) {
                shade.teleportTo(at.x, at.y, at.z);
            }
        }
        if (shade instanceof Mob mob && mob.getTarget() != player) {
            mob.setTarget(player);
        }
    }

    /** Hat der Verfolger getroffen, zerfließt er (und kommt später wieder). */
    @SubscribeEvent
    static void onDamaged(LivingDamageEvent.Post event) {
        Entity source = event.getSource().getEntity();
        if (source == null || !source.entityTags().contains(PURSUER_TAG) || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Haunt haunt = HAUNTS.get(player.getUUID());
        if (haunt != null && haunt.pursuer == source.getId()) {
            haunt.pursuer = 0;
            haunt.pursuerBack = player.level().getGameTime() + PURSUER_AWAY;
        }
        if (source.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SQUID_INK, source.getX(), source.getY(0.5), source.getZ(), 30, 0.3, 0.8, 0.3, 0.03);
            level.playSound(null, source.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.8f, 0.5f);
        }
        source.discard();
    }

    /** Wer nach dem Verfolger schlägt, schlägt ins Leere. */
    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (event.getTarget().entityTags().contains(PURSUER_TAG) && event.getTarget().level() instanceof ServerLevel level) {
            Entity shade = event.getTarget();
            level.sendParticles(ParticleTypes.SMOKE, shade.getX(), shade.getY(0.6), shade.getZ(), 10, 0.2, 0.4, 0.2, 0.02);
            level.playSound(null, shade.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 0.8f, 1.2f);
        }
    }

    // =====================================================================================
    // Der eigene Schatten
    // =====================================================================================

    /** Doppelgänger: Betritt man zum ersten Mal einen großen Saal, tritt einem am anderen Ende der eigene Schatten entgegen. */
    private static void doppelganger(ServerPlayer player, DungeonWorlds.Dungeon dungeon, Haunt haunt) {
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        Room room = DungeonRealm.room(dungeon.plan(), dungeon.index(), player.getX(), player.getY() + 0.1, player.getZ());
        if (room == null || room.kind != Kind.HALL || !haunt.halls.add(room.id)) {
            return;
        }
        ServerLevel level = player.level();
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int y0 = DungeonRealm.floorY(room.floor);
        Vec3 center = new Vec3(corner.getX() + (DungeonBuilder.x0(room) + DungeonBuilder.x1(room)) / 2.0 + 0.5, y0,
                corner.getZ() + (DungeonBuilder.z0(room) + DungeonBuilder.z1(room)) / 2.0 + 0.5);
        Vec3 away = new Vec3(center.x - player.getX(), 0.0, center.z - player.getZ());
        BlockPos at = BlockPos.containing(away.lengthSqr() < 1.0 ? center : center.add(away.normalize().scale(4.0)));
        if (!free(level, at)) {
            at = BlockPos.containing(center);
            if (!free(level, at)) {
                return;
            }
        }
        MirrorImageEntity shade = ModEntities.MIRROR_IMAGE.get().create(level, EntitySpawnReason.EVENT);
        if (shade == null) {
            return;
        }
        float yaw = (float) (Mth.atan2(player.getZ() - at.getZ() - 0.5, player.getX() - at.getX() - 0.5) * Mth.RAD_TO_DEG) - 90.0f;
        shade.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0f);
        shade.mirror(player, player.getMainHandItem(), -1);
        shade.makeShade(player);
        shade.addTag(DungeonFurnisher.MOB_TAG);
        shade.setTarget(player);
        level.addFreshEntity(shade);
        level.sendParticles(ParticleTypes.SQUID_INK, shade.getX(), shade.getY(0.5), shade.getZ(), 30, 0.3, 0.6, 0.3, 0.05);
        level.playSound(null, at, SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 0.8f, 0.7f);
    }

    /** Kann dort jemand stehen? */
    private static boolean free(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
    }

    // =====================================================================================
    // Langfinger
    // =====================================================================================

    /**
     * Langfinger: Irgendwann huscht ein Kobold heran, greift sich etwas aus dem Gepäck (nicht aus der Hand, nicht vom Leib) und flieht
     * damit durch die Gänge – ans andere Ende der Ebene. Wer ihn erwischt (oder ihm die Sache aus der Hand nimmt), hat sie wieder;
     * nach zweieinhalb Minuten ist er fort, und mit ihm die Beute.
     */
    private static void thief(ServerPlayer player, DungeonWorlds.Dungeon dungeon, Haunt haunt) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        if (haunt.thiefNext < 0) {
            haunt.thiefNext = now + THIEF_DELAY + player.getRandom().nextInt(2400);
        }
        Entity sprite = haunt.thief != 0 ? level.getEntity(haunt.thief) : null;
        if (sprite instanceof Mob thief && thief.isAlive()) {
            ItemStack loot = thief.getMainHandItem();
            if (loot.isEmpty()) {
                // zurückgeholt
                puff(thief);
                thief.discard();
                haunt.thief = 0;
                haunt.thiefNext = now + THIEF_AGAIN;
            } else if (now >= haunt.thiefGone) {
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.thief_gone", loot.getHoverName())
                        .withStyle(ChatFormatting.DARK_RED));
                level.playSound(null, thief.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 0.8f, 1.6f);
                thief.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                puff(thief);
                thief.discard();
                haunt.thief = 0;
                haunt.thiefNext = now + THIEF_AGAIN;
            } else if (haunt.thiefStep >= haunt.thiefPath.size() && thief.distanceToSqr(player) < 7 * 7) {
                // man ist ihm auf den Fersen: weiter, ans andere Ende
                haunt.thiefPath = flee(dungeon, thief, player);
                haunt.thiefStep = 0;
                level.playSound(null, thief.blockPosition(), SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM, SoundSource.HOSTILE, 0.8f, 1.5f);
            }
            return;
        }
        haunt.thief = 0;
        if (now < haunt.thiefNext || player.isCreative() || player.isSpectator()) {
            return;
        }
        int slot = pocket(player);
        if (slot < 0) {
            haunt.thiefNext = now + 600;
            return;
        }
        var fresh = ModEntities.ALLAY.get().create(level, EntitySpawnReason.EVENT);
        if (fresh == null) {
            return;
        }
        sweep(level, player, THIEF_TAG, 0);
        ItemStack stolen = player.getInventory().removeItemNoUpdate(slot);
        Vec3 at = player.getEyePosition().subtract(player.getLookAngle().multiply(1.0, 0.0, 1.0).normalize().scale(1.2));
        fresh.snapTo(at.x, at.y, at.z, player.getYRot(), 0.0f);
        fresh.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.EVENT, null);
        fresh.setNoAi(true);
        fresh.setNoGravity(true);
        fresh.noPhysics = true;
        fresh.setPersistenceRequired();
        fresh.addTag(THIEF_TAG);
        fresh.addTag(OWNER_TAG + player.getUUID());
        AttributeInstance health = fresh.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(6.0);
        }
        fresh.setHealth(6.0f);
        fresh.setItemInHand(InteractionHand.MAIN_HAND, stolen);
        fresh.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
        level.addFreshEntity(fresh);
        haunt.thief = fresh.getId();
        haunt.thiefGone = now + THIEF_ESCAPE;
        haunt.thiefPath = flee(dungeon, fresh, player);
        haunt.thiefStep = 0;
        level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.02);
        level.playSound(null, BlockPos.containing(at), SoundEvents.ALLAY_ITEM_TAKEN, SoundSource.HOSTILE, 1.0f, 1.3f);
        level.playSound(null, BlockPos.containing(at), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 0.6f, 1.8f);
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.thief", stolen.getHoverName()).withStyle(ChatFormatting.GOLD));
    }

    /** Ein Platz im Gepäck (nicht die Schnellleiste, nicht Rüstung oder zweite Hand), aus dem der Kobold greift – oder −1. */
    private static int pocket(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        List<Integer> slots = new ArrayList<>();
        for (int k = Inventory.getSelectionSize(); k < Inventory.INVENTORY_SIZE; k++) {
            if (!inventory.getItem(k).isEmpty()) {
                slots.add(k);
            }
        }
        return slots.isEmpty() ? -1 : slots.get(player.getRandom().nextInt(slots.size()));
    }

    /** Wird der Kobold erschlagen, lässt er fallen, was er trug. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.entityTags().contains(THIEF_TAG) && dead.level() instanceof ServerLevel level) {
            ItemStack loot = dead.getMainHandItem();
            if (!loot.isEmpty()) {
                dead.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                dead.spawnAtLocation(level, loot);
            }
        }
    }

    /** Dem Kobold kann man seine Sache aus der Hand nehmen (mit leerer Hand) – geben lässt er sich nichts. */
    @SubscribeEvent
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget().entityTags().contains(THIEF_TAG) && !event.getEntity().getItemInHand(event.getHand()).isEmpty()) {
            event.setCanceled(true);
        }
    }

    /** Wohin der Kobold flieht: ans Ende der Ebene, das am weitesten vom Spieler weg liegt (über die Gänge). */
    private static List<Vec3> flee(DungeonWorlds.Dungeon dungeon, Entity thief, ServerPlayer player) {
        DungeonPlan plan = dungeon.plan();
        int floor = DungeonRealm.floorOf(thief.getY() - 1.0);
        int[] from = DungeonRealm.cell(dungeon.index(), thief.getX(), thief.getZ());
        int[] danger = DungeonRealm.cell(dungeon.index(), player.getX(), player.getZ());
        if (floor < 0 || from == null || danger == null || plan.roomAt(floor, from[0], from[1]) == null) {
            return List.of();
        }
        int[][] far = distances(plan, dungeon, floor, danger);
        int[][] reach = distances(plan, dungeon, floor, from);
        int[] best = from;
        int bestScore = -1;
        for (int i = 0; i < plan.grid; i++) {
            for (int j = 0; j < plan.grid; j++) {
                Room room = plan.roomAt(floor, i, j);
                if (room == null || reach[i][j] < 0 || room.kind == Kind.STAIRS || room.kind == Kind.LANDING || room.kind == Kind.SECRET) {
                    continue;
                }
                int score = (far[i][j] < 0 ? 99 : far[i][j]) * 4 + reach[i][j];
                if (score > bestScore) {
                    bestScore = score;
                    best = new int[] {i, j};
                }
            }
        }
        return waypoints(plan, dungeon.index(), floor, route(plan, dungeon, floor, from, best), 1.6);
    }

    // =====================================================================================
    // Das Irrlicht
    // =====================================================================================

    /** Irrlicht: Ein Licht schwebt dem Spieler voraus – zur Halle des Wächters, nach seinem Fall zur Treppe, unten zum Endgegner. */
    private static void wisp(ServerPlayer player, DungeonWorlds.Dungeon dungeon, Haunt haunt) {
        ServerLevel level = player.level();
        Entity wisp = haunt.wisp != 0 ? level.getEntity(haunt.wisp) : null;
        if (wisp == null || !wisp.isAlive()) {
            var fresh = ModEntities.WILL_O_WISP.get().create(level, EntitySpawnReason.EVENT);
            if (fresh == null) {
                return;
            }
            sweep(level, player, WISP_TAG, 0);
            Vec3 at = player.getEyePosition().add(0.0, 0.6, 0.0);
            fresh.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
            fresh.setNoAi(true);
            fresh.setNoGravity(true);
            fresh.noPhysics = true;
            fresh.setPermanentlyInvulnerable(true);
            fresh.setPersistenceRequired();
            fresh.addTag(WISP_TAG);
            fresh.addTag(OWNER_TAG + player.getUUID());
            level.addFreshEntity(fresh);
            haunt.wisp = fresh.getId();
        }
        haunt.wispPath = guide(player, dungeon);
    }

    /** Der Weg zum nächsten Ziel (ab dem ersten Durchgang; steht man schon im Ziel, nur dessen Mitte). */
    private static List<Vec3> guide(ServerPlayer player, DungeonWorlds.Dungeon dungeon) {
        DungeonPlan plan = dungeon.plan();
        int floor = DungeonRealm.floorOf(player.getY() + 0.1);
        int[] cell = DungeonRealm.cell(dungeon.index(), player.getX(), player.getZ());
        if (floor < 0 || cell == null || plan.roomAt(floor, cell[0], cell[1]) == null) {
            return List.of();
        }
        int[] goal;
        if (floor < plan.floors - 1) {
            Room lair = plan.lair(floor);
            goal = dungeon.gateOpen(floor) ? plan.stairs(floor) : lair != null ? new int[] {lair.i0, lair.j0} : null;
        } else {
            Room target = dungeon.bossSlain() ? plan.first(Kind.VAULT) : plan.lair(floor);
            goal = target != null ? new int[] {target.i0, target.j0} : null;
        }
        if (goal == null) {
            return List.of();
        }
        List<Vec3> points = waypoints(plan, dungeon.index(), floor, route(plan, dungeon, floor, cell, goal), 2.2);
        return points.size() > 1 ? points.subList(1, points.size()) : points;
    }

    // =====================================================================================
    // Wege durch die Ebene
    // =====================================================================================

    /** Kann man vom Feld (i, j) in Richtung {@code dir} hinüber? (Bögen, offene Hallen, Tore; Gitter nur, wenn sie oben sind.) */
    private static boolean passable(DungeonPlan plan, DungeonWorlds.Dungeon dungeon, int floor, int i, int j, Direction dir) {
        Link link = plan.link(floor, i, j, dir);
        return link == Link.ARCH || link == Link.OPEN || link == Link.BOSS || link == Link.GATE && dungeon.gateOpen(floor);
    }

    /** Wie viele Felder jedes Feld der Ebene von {@code from} entfernt ist (−1: nicht zu erreichen). */
    private static int[][] distances(DungeonPlan plan, DungeonWorlds.Dungeon dungeon, int floor, int[] from) {
        int[][] dist = new int[plan.grid][plan.grid];
        for (int[] row : dist) {
            java.util.Arrays.fill(row, -1);
        }
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        dist[from[0]][from[1]] = 0;
        queue.add(from);
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                int ni = c[0] + dir.getStepX();
                int nj = c[1] + dir.getStepZ();
                if (ni >= 0 && nj >= 0 && ni < plan.grid && nj < plan.grid && dist[ni][nj] < 0 && passable(plan, dungeon, floor, c[0], c[1], dir)) {
                    dist[ni][nj] = dist[c[0]][c[1]] + 1;
                    queue.add(new int[] {ni, nj});
                }
            }
        }
        return dist;
    }

    /** Die Felder von {@code from} nach {@code to} (beide eingeschlossen) – leer, wenn kein Weg führt. */
    static List<int[]> route(DungeonPlan plan, DungeonWorlds.Dungeon dungeon, int floor, int[] from, int[] to) {
        int[][] dist = distances(plan, dungeon, floor, to);
        if (dist[from[0]][from[1]] < 0) {
            return List.of();
        }
        List<int[]> cells = new ArrayList<>();
        int[] c = from;
        cells.add(c);
        while (dist[c[0]][c[1]] > 0) {
            int[] next = null;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                int ni = c[0] + dir.getStepX();
                int nj = c[1] + dir.getStepZ();
                if (ni >= 0 && nj >= 0 && ni < plan.grid && nj < plan.grid && dist[ni][nj] == dist[c[0]][c[1]] - 1
                        && passable(plan, dungeon, floor, c[0], c[1], dir)) {
                    next = new int[] {ni, nj};
                    break;
                }
            }
            if (next == null) {
                break;
            }
            cells.add(next);
            c = next;
        }
        return cells;
    }

    /**
     * Punkte entlang des Wegs in der Luft ({@code height} über dem Boden): die Mitte jedes Felds und dazwischen die Mitte jedes Durchgangs.
     * (Wo eine Wendeltreppe steht, liegt der Punkt neben ihrem Pfeiler.)
     */
    static List<Vec3> waypoints(DungeonPlan plan, int index, int floor, List<int[]> cells, double height) {
        BlockPos corner = DungeonRealm.corner(index);
        double y = DungeonRealm.floorY(floor) + height;
        List<Vec3> out = new ArrayList<>();
        Vec3 previous = null;
        for (int[] c : cells) {
            Vec3 center = new Vec3(corner.getX() + c[0] * DungeonRealm.CELL + DungeonRealm.CELL / 2 + 0.5, y,
                    corner.getZ() + c[1] * DungeonRealm.CELL + DungeonRealm.CELL / 2 + 0.5);
            if (previous != null) {
                out.add(previous.add(center).scale(0.5));
            }
            Room room = plan.roomAt(floor, c[0], c[1]);
            boolean pillar = room != null && (room.kind == Kind.STAIRS || room.kind == Kind.LANDING);
            out.add(pillar ? center.add(2.5, 0.0, 2.5) : center);
            previous = center;
        }
        return out;
    }

    // =====================================================================================
    // Bewegung (jeden Tick)
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (HAUNTS.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        for (Map.Entry<UUID, Haunt> entry : HAUNTS.entrySet()) {
            Haunt haunt = entry.getValue();
            if (haunt.level == null) {
                continue;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (haunt.wisp != 0) {
                Entity wisp = haunt.level.getEntity(haunt.wisp);
                if (wisp != null && player != null && player.level() == haunt.level) {
                    lead(wisp, player, haunt.wispPath);
                }
            }
            if (haunt.thief != 0) {
                Entity thief = haunt.level.getEntity(haunt.thief);
                if (thief != null && haunt.thiefStep < haunt.thiefPath.size()) {
                    Vec3 goal = haunt.thiefPath.get(haunt.thiefStep);
                    if (fly(thief, goal, THIEF_SPEED) < 0.4) {
                        haunt.thiefStep++;
                    }
                }
            }
        }
    }

    /** Das Irrlicht schwebt zum ersten Punkt des Wegs, der mehr als dreieinhalb Blöcke vor dem Spieler liegt (ohne Weg: über ihm). */
    private static void lead(Entity wisp, ServerPlayer player, List<Vec3> path) {
        Vec3 goal = player.getEyePosition().add(0.0, 0.9, 0.0);
        for (Vec3 point : path) {
            goal = point;
            if (point.distanceToSqr(player.position()) > 3.5 * 3.5) {
                break;
            }
        }
        if (wisp.distanceToSqr(player) > 24 * 24) {
            wisp.setPos(player.getX(), player.getEyeY() + 0.6, player.getZ());
            return;
        }
        // ein leises Auf und Ab
        goal = goal.add(0.0, Math.sin(wisp.tickCount * 0.12) * 0.15, 0.0);
        fly(wisp, goal, wisp.position().distanceToSqr(goal) > 36.0 ? WISP_SPEED * 1.6 : WISP_SPEED);
    }

    /** Ein Stück auf {@code goal} zu; gibt den Abstand danach zurück. */
    private static double fly(Entity entity, Vec3 goal, double speed) {
        Vec3 to = goal.subtract(entity.position());
        double distance = to.length();
        if (distance < 1.0e-3) {
            return 0.0;
        }
        Vec3 step = distance <= speed ? to : to.scale(speed / distance);
        entity.setPos(entity.getX() + step.x, entity.getY() + step.y, entity.getZ() + step.z);
        if (step.horizontalDistanceSqr() > 1.0e-4) {
            float yaw = (float) (Mth.atan2(step.z, step.x) * Mth.RAD_TO_DEG) - 90.0f;
            entity.setYRot(yaw);
            if (entity instanceof LivingEntity living) {
                living.yBodyRot = yaw;
                living.yHeadRot = yaw;
            }
        }
        return Math.max(0.0, distance - speed);
    }

    /** Für die Tests: der Weg des Irrlichts (Punkte in der Luft), wie er gerade steht. */
    public static List<Vec3> wispPath(ServerPlayer player) {
        Haunt haunt = HAUNTS.get(player.getUUID());
        return haunt == null ? List.of() : Collections.unmodifiableList(haunt.wispPath);
    }

    /** Für die Tests: der Weg vom Spieler zum Ziel des Irrlichts (Punkte in der Luft). */
    public static List<Vec3> guideFor(ServerPlayer player, DungeonWorlds.Dungeon dungeon) {
        return guide(player, dungeon);
    }
}
