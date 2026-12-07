package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Flüche und Segen für Gruppen (seit 3.2.5) – nur gewürfelt, wenn beim Entstehen eines Dungeons mehrere auf dem Server spielen,
 * und nur wirksam, solange mindestens zwei darin sind: Blutsbande, Schicksalsgemeinschaft, die unsichtbare Kette, einsame Pfade, der
 * Verräter, Bruderzwist, Seelentausch, die Zielscheibe, gefallene Schatten, gemeinsamer Hunger, Heerschar je Kopf, fremde Gesichter
 * (im Spiel des Spielers: {@code client.dungeon.DungeonClient}), der Schwarze Peter und „nur gemeinsam“ (in {@link DungeonWorlds#leave});
 * dazu Lebensband, Kameradenhilfe, leuchtende Gefährten, Beute für jeden und geteilte Erfahrung.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonGroupBanes {
    private DungeonGroupBanes() {}

    /** Damit geteilter Schaden und geteilte Heilung nicht wieder geteilt werden. */
    private static boolean sharing;
    /** Wer gerade wirklich stirbt (nach der halben Minute am Boden) – nicht noch einmal auffangen. */
    private static final Set<UUID> FINISHING = new HashSet<>();
    /** Kameradenhilfe: wer am Boden liegt, seit wann. */
    private static final Map<UUID, Long> DOWNED = new HashMap<>();
    /** Gemeinsamer Hunger: der Hunger jedes Spielers beim letzten Takt. */
    private static final Map<UUID, Integer> FOOD = new HashMap<>();
    /** Die Zielscheibe: je Dungeon wer gezeichnet ist und seit wann. */
    private static final Map<Integer, UUID> MARK = new HashMap<>();
    private static final Map<Integer, Long> MARK_SINCE = new HashMap<>();
    /** Der Schwarze Peter: je Dungeon wer ihn hat, seit wann, und wer ihn zuletzt weitergab (der bekommt ihn nicht gleich zurück). */
    private static final Map<Integer, UUID> PETER = new HashMap<>();
    private static final Map<Integer, Long> PETER_SINCE = new HashMap<>();
    private static final Map<Integer, UUID> PETER_FROM = new HashMap<>();
    /** Seelentausch: je Dungeon der letzte Tausch. */
    private static final Map<Integer, Long> SWAPPED = new HashMap<>();
    /** Woran man die Verstärkung der Heerschar erkennt (sie ruft keine weitere). */
    static final String EXTRA_TAG = "kaw_dungeon_extra";

    static final int DOWNED_TICKS = 600;
    static final int MARK_TICKS = 2400;
    static final int PETER_TICKS = 1200;
    static final int SWAP_TICKS = 3600;

    // =====================================================================================
    // Wer gehört dazu
    // =====================================================================================

    /** Die Gruppenflüche an dieser Stelle (seit 3.2.8 auch mehrere): der Dungeon, seine Flüche für Gruppen, wer darin ist. */
    record Group(ServerLevel realm, DungeonWorlds.Dungeon dungeon, List<DungeonBane> banes, List<ServerPlayer> party) {
        List<ServerPlayer> mates(Entity self) {
            List<ServerPlayer> list = new ArrayList<>(this.party);
            list.removeIf(p -> p == self);
            return list;
        }

        boolean has(DungeonBane bane) {
            return this.banes.contains(bane);
        }
    }

    /** Alle Spieler im Dungeon mit dieser Nummer (lebend, nicht im Kreativ- oder Zuschauermodus). */
    static List<ServerPlayer> party(ServerLevel realm, int index) {
        List<ServerPlayer> list = new ArrayList<>();
        for (ServerPlayer player : realm.players()) {
            if (player.isAlive() && !player.isSpectator() && !player.isCreative() && DungeonRealm.index(player.getX()) == index) {
                list.add(player);
            }
        }
        return list;
    }

    /** Der Gruppenfluch an der Stelle dieses Wesens – oder {@code null} (kein Dungeon, kein Gruppenfluch). */
    static @Nullable Group group(Entity entity) {
        if (!(entity.level() instanceof ServerLevel realm) || !DungeonWorlds.isRealm(realm)) {
            return null;
        }
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(realm.getServer()).byIndex(DungeonRealm.index(entity.getX()));
        if (dungeon == null) {
            return null;
        }
        List<DungeonBane> banes = new ArrayList<>();
        for (DungeonBane bane : dungeon.banes()) {
            if (bane.group()) {
                banes.add(bane);
            }
        }
        return banes.isEmpty() ? null : new Group(realm, dungeon, banes, party(realm, dungeon.index()));
    }

    /** Beim Hinausgehen (oder Sterben): was nur im Dungeon galt, vergessen. */
    static void forget(ServerPlayer player) {
        FOOD.remove(player.getUUID());
        if (DOWNED.remove(player.getUUID()) != null) {
            player.setForcedPose(null);
            player.removeEffect(MobEffects.SLOWNESS);
        }
    }

    private static void tell(List<ServerPlayer> players, Component message) {
        for (ServerPlayer player : players) {
            player.sendSystemMessage(message);
        }
    }

    // =====================================================================================
    // Der Takt (alle zehn Ticks je Dungeon, aus DungeonWorlds)
    // =====================================================================================

    static void tick(ServerLevel realm, DungeonWorlds worlds, DungeonWorlds.Dungeon dungeon, DungeonBane bane, List<ServerPlayer> party) {
        long now = realm.getGameTime();
        if (party.size() < 2) {
            // allein ruht der Gruppenfluch – nur wer am Boden liegt, braucht noch Hilfe, die nicht kommt
            if (bane == DungeonBane.COMRADES_AID) {
                downedTick(realm, party, now);
            }
            return;
        }
        switch (bane) {
            case INVISIBLE_CHAIN -> chain(realm, party, now);
            case LONELY_PATHS -> lonely(party, now);
            case TRAITOR -> traitor(worlds, dungeon, party, realm);
            case SOUL_SWAP -> swap(realm, dungeon, party, now);
            case THE_MARK -> mark(realm, dungeon, party, now);
            case SHARED_HUNGER -> hunger(party);
            case BLACK_PETER -> peter(realm, dungeon, party, now);
            case SHINING_COMPANIONS -> {
                for (ServerPlayer player : party) {
                    MobEffectInstance glow = player.getEffect(MobEffects.GLOWING);
                    if (glow == null || glow.getDuration() < 60) {
                        player.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0, true, false, false));
                    }
                }
            }
            case COMRADES_AID -> downedTick(realm, party, now);
            default -> { }
        }
    }

    /** Die unsichtbare Kette: wer sich zu weit vom nächsten Gefährten entfernt, den reißt es zurück. */
    private static void chain(ServerLevel realm, List<ServerPlayer> party, long now) {
        for (ServerPlayer player : party) {
            ServerPlayer nearest = null;
            double best = Double.MAX_VALUE;
            for (ServerPlayer other : party) {
                if (other != player && player.distanceToSqr(other) < best) {
                    best = player.distanceToSqr(other);
                    nearest = other;
                }
            }
            if (nearest == null || best <= 16 * 16) {
                continue;
            }
            Vec3 pull = nearest.position().subtract(player.position()).normalize().scale(0.7);
            player.setDeltaMovement(pull.x, Math.max(0.15, pull.y), pull.z);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            realm.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY(1.0), player.getZ(), 4, 0.2, 0.3, 0.2, 0.02);
            if (now % 40 < 10) {
                player.hurtServer(realm, player.damageSources().magic(), 2.0f);
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.chain", nearest.getName()).withStyle(ChatFormatting.RED));
            }
        }
    }

    /** Einsame Pfade: wer einem Gefährten zu nahe kommt, wird langsam und schwach. */
    private static void lonely(List<ServerPlayer> party, long now) {
        for (ServerPlayer player : party) {
            boolean near = false;
            for (ServerPlayer other : party) {
                if (other != player && player.distanceToSqr(other) < 5 * 5) {
                    near = true;
                    break;
                }
            }
            if (near) {
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, true, false, false));
                if (now % 60 < 10) {
                    player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.lonely").withStyle(ChatFormatting.GRAY));
                }
            }
        }
    }

    /** Der Verräter: sobald zwei im Dungeon sind, wird einer heimlich dazu (und bleibt es). */
    private static void traitor(DungeonWorlds worlds, DungeonWorlds.Dungeon dungeon, List<ServerPlayer> party, ServerLevel realm) {
        if (dungeon.traitor() != null) {
            return;
        }
        ServerPlayer chosen = party.get(realm.getRandom().nextInt(party.size()));
        dungeon.setTraitor(chosen.getUUID());
        worlds.save(realm.getServer());
        chosen.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
        chosen.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.kingdomsatwar.dungeon.traitor")
                .withStyle(ChatFormatting.DARK_RED)));
        chosen.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.kingdomsatwar.dungeon.traitor.sub")
                .withStyle(ChatFormatting.GRAY)));
        for (ServerPlayer player : party) {
            if (player != chosen) {
                player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.traitor_among").withStyle(ChatFormatting.DARK_RED));
            }
        }
    }

    static boolean isTraitor(DungeonWorlds.Dungeon dungeon, Entity entity) {
        return entity.getUUID().equals(dungeon.traitor());
    }

    /** Seelentausch: alle drei Minuten tauschen zwei die Plätze. */
    private static void swap(ServerLevel realm, DungeonWorlds.Dungeon dungeon, List<ServerPlayer> party, long now) {
        long last = SWAPPED.computeIfAbsent(dungeon.index(), k -> now);
        if (now - last < SWAP_TICKS) {
            if (now - last >= SWAP_TICKS - 100 && now - last < SWAP_TICKS - 90) {
                tell(party, Component.translatable("message.kingdomsatwar.dungeon.soul_swap_soon").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            return;
        }
        SWAPPED.put(dungeon.index(), now);
        List<ServerPlayer> pick = new ArrayList<>(party);
        java.util.Collections.shuffle(pick, new java.util.Random(realm.getRandom().nextLong()));
        ServerPlayer a = pick.get(0);
        ServerPlayer b = pick.get(1);
        Vec3 pa = a.position();
        Vec3 pb = b.position();
        float ya = a.getYRot();
        float yb = b.getYRot();
        a.teleport(new TeleportTransition(realm, pb, Vec3.ZERO, yb, a.getXRot(), TeleportTransition.DO_NOTHING));
        b.teleport(new TeleportTransition(realm, pa, Vec3.ZERO, ya, b.getXRot(), TeleportTransition.DO_NOTHING));
        for (Vec3 p : List.of(pa, pb)) {
            realm.sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y + 1.0, p.z, 30, 0.3, 0.6, 0.3, 0.05);
            realm.playSound(null, BlockPos.containing(p), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0f, 0.6f);
        }
        tell(party, Component.translatable("message.kingdomsatwar.dungeon.soul_swap", a.getName(), b.getName()).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    /** Die Zielscheibe: einer ist gezeichnet, alle zwei Minuten ein anderer; die Gegner ringsum jagen ihn. */
    private static void mark(ServerLevel realm, DungeonWorlds.Dungeon dungeon, List<ServerPlayer> party, long now) {
        UUID marked = MARK.get(dungeon.index());
        ServerPlayer target = marked != null ? find(party, marked) : null;
        long since = MARK_SINCE.getOrDefault(dungeon.index(), 0L);
        if (target == null || now - since >= MARK_TICKS) {
            List<ServerPlayer> pick = new ArrayList<>(party);
            if (target != null && pick.size() > 1) {
                pick.remove(target);
            }
            target = pick.get(realm.getRandom().nextInt(pick.size()));
            MARK.put(dungeon.index(), target.getUUID());
            MARK_SINCE.put(dungeon.index(), now);
            tell(party, Component.translatable("message.kingdomsatwar.dungeon.marked", target.getName()).withStyle(ChatFormatting.GOLD));
            realm.playSound(null, target.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.0f, 0.5f);
        }
        MobEffectInstance glow = target.getEffect(MobEffects.GLOWING);
        if (glow == null || glow.getDuration() < 60) {
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0, true, false, false));
        }
        for (Mob mob : realm.getEntitiesOfClass(Mob.class, target.getBoundingBox().inflate(24.0), DungeonGroupBanes::hunter)) {
            if (mob.getTarget() != target) {
                mob.setTarget(target);
            }
        }
    }

    /** Ein Gegner des Dungeons, der sich lenken lässt (kein Wächter, kein Endgegner). */
    private static boolean hunter(Mob mob) {
        return mob.isAlive() && mob instanceof Monster && mob.entityTags().contains(DungeonFurnisher.MOB_TAG)
                && !mob.entityTags().contains(DungeonFurnisher.BOSS_TAG);
    }

    private static @Nullable ServerPlayer find(List<ServerPlayer> party, UUID id) {
        for (ServerPlayer player : party) {
            if (player.getUUID().equals(id)) {
                return player;
            }
        }
        return null;
    }

    /** Gemeinsamer Hunger: was einer an Hunger verliert, verlieren alle. */
    private static void hunger(List<ServerPlayer> party) {
        Map<ServerPlayer, Integer> drops = new HashMap<>();
        int total = 0;
        for (ServerPlayer player : party) {
            int food = player.getFoodData().getFoodLevel();
            int last = FOOD.getOrDefault(player.getUUID(), food);
            int drop = Math.max(0, last - food);
            drops.put(player, drop);
            total += drop;
        }
        for (ServerPlayer player : party) {
            int food = player.getFoodData().getFoodLevel();
            int shared = total - drops.get(player);
            if (shared > 0) {
                food = Math.max(0, food - shared);
                player.getFoodData().setFoodLevel(food);
            }
            FOOD.put(player.getUUID(), food);
        }
    }

    /** Der Schwarze Peter: einer trägt das Fluchmal; nach einer Minute trifft es ihn schwer, dann springt es weiter. */
    private static void peter(ServerLevel realm, DungeonWorlds.Dungeon dungeon, List<ServerPlayer> party, long now) {
        UUID holder = PETER.get(dungeon.index());
        ServerPlayer carrier = holder != null ? find(party, holder) : null;
        if (carrier == null) {
            carrier = party.get(realm.getRandom().nextInt(party.size()));
            givePeter(realm, dungeon, party, carrier, null, now);
            return;
        }
        long held = now - PETER_SINCE.getOrDefault(dungeon.index(), now);
        realm.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, carrier.getX(), carrier.getY(1.1), carrier.getZ(), 3, 0.25, 0.2, 0.25, 0.01);
        if (held >= PETER_TICKS) {
            carrier.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 1));
            carrier.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 2));
            carrier.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1));
            carrier.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 200, 0));
            realm.playSound(null, carrier.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.6f, 1.4f);
            tell(party, Component.translatable("message.kingdomsatwar.dungeon.peter_struck", carrier.getName()).withStyle(ChatFormatting.DARK_PURPLE));
            List<ServerPlayer> others = new ArrayList<>(party);
            others.remove(carrier);
            givePeter(realm, dungeon, party, others.get(realm.getRandom().nextInt(others.size())), null, now);
        } else if (held % 200 < 10 && held > 0) {
            carrier.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.peter_left", (PETER_TICKS - held) / 20)
                    .withStyle(ChatFormatting.DARK_PURPLE));
        }
    }

    private static void givePeter(ServerLevel realm, DungeonWorlds.Dungeon dungeon, List<ServerPlayer> party, ServerPlayer to,
            @Nullable ServerPlayer from, long now) {
        PETER.put(dungeon.index(), to.getUUID());
        PETER_SINCE.put(dungeon.index(), now);
        if (from != null) {
            PETER_FROM.put(dungeon.index(), from.getUUID());
        } else {
            PETER_FROM.remove(dungeon.index());
        }
        realm.playSound(null, to.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2f, 0.8f);
        tell(party, Component.translatable("message.kingdomsatwar.dungeon.peter", to.getName()).withStyle(ChatFormatting.DARK_PURPLE));
    }

    // =====================================================================================
    // Kameradenhilfe
    // =====================================================================================

    static boolean downed(Entity entity) {
        return DOWNED.containsKey(entity.getUUID());
    }

    /** Wer am Boden liegt: die Uhr läuft; kommt keine Hilfe (oder ist niemand mehr auf den Beinen), stirbt er. */
    private static void downedTick(ServerLevel realm, List<ServerPlayer> party, long now) {
        boolean anyStanding = false;
        for (ServerPlayer player : party) {
            if (!downed(player)) {
                anyStanding = true;
                break;
            }
        }
        for (ServerPlayer player : List.copyOf(party)) {
            Long since = DOWNED.get(player.getUUID());
            if (since == null) {
                continue;
            }
            long left = DOWNED_TICKS - (now - since);
            if (left <= 0 || !anyStanding) {
                finish(realm, player);
                continue;
            }
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.downed", Math.max(1, left / 20)).withStyle(ChatFormatting.RED));
            realm.sendParticles(ParticleTypes.DAMAGE_INDICATOR, player.getX(), player.getY(0.3), player.getZ(), 1, 0.3, 0.1, 0.3, 0.0);
            for (Mob mob : realm.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0), m -> m.getTarget() == player)) {
                mob.setTarget(null);
            }
        }
    }

    /** Die halbe Minute ist um: er stirbt wirklich. */
    private static void finish(ServerLevel realm, ServerPlayer player) {
        DOWNED.remove(player.getUUID());
        player.setForcedPose(null);
        FINISHING.add(player.getUUID());
        try {
            player.hurtServer(realm, player.damageSources().genericKill(), Float.MAX_VALUE);
        } finally {
            FINISHING.remove(player.getUUID());
        }
    }

    /** Ein Gefährte hebt ihn auf. */
    private static void revive(ServerLevel realm, ServerPlayer player, ServerPlayer helper, List<ServerPlayer> party) {
        DOWNED.remove(player.getUUID());
        player.setForcedPose(null);
        player.removeEffect(MobEffects.SLOWNESS);
        player.setHealth(Math.min(player.getMaxHealth(), 6.0f));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
        realm.sendParticles(ParticleTypes.HEART, player.getX(), player.getY(1.0), player.getZ(), 6, 0.4, 0.4, 0.4, 0.0);
        realm.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.5f, 1.4f);
        tell(party, Component.translatable("message.kingdomsatwar.dungeon.revived", helper.getName(), player.getName()).withStyle(ChatFormatting.GREEN));
    }

    // =====================================================================================
    // Ereignisse
    // =====================================================================================

    /** Kameradenhilfe: wer fällt, liegt erst am Boden – wenn noch ein Gefährte auf den Beinen ist. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDeathFirst(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || FINISHING.contains(player.getUUID()) || downed(player)
                || event.getSource().is(io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes.DUNGEON_COLLAPSE)) {
            // (unter einem Einsturz liegt niemand nur am Boden – seit 3.2.13)
            return;
        }
        Group group = group(player);
        if (group == null || !group.has(DungeonBane.COMRADES_AID)) {
            return;
        }
        boolean helper = false;
        for (ServerPlayer mate : group.mates(player)) {
            if (!downed(mate)) {
                helper = true;
                break;
            }
        }
        if (!helper) {
            return;
        }
        event.setCanceled(true);
        player.setHealth(1.0f);
        player.clearFire();
        DOWNED.put(player.getUUID(), group.realm().getGameTime());
        player.setForcedPose(Pose.SWIMMING);
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, DOWNED_TICKS + 40, 5, false, false, false));
        group.realm().playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1.0f, 0.6f);
        tell(group.party(), Component.translatable("message.kingdomsatwar.dungeon.fallen", player.getName(), DOWNED_TICKS / 20)
                .withStyle(ChatFormatting.RED));
    }

    /** Schicksalsgemeinschaft, gefallene Schatten, der Verräter erbt die Beute; Heerschar: Nachschub. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled()) {
            return;
        }
        LivingEntity dead = event.getEntity();
        Group group = group(dead);
        if (group == null) {
            return;
        }
        if (dead instanceof ServerPlayer player) {
            if (player.isCreative() || player.isSpectator()) {
                return;
            }
            List<ServerPlayer> mates = group.mates(player);
            for (DungeonBane bane : group.banes()) {
                switch (bane) {
                    case SHARED_FATE -> {
                        sharing = true;
                        try {
                            for (ServerPlayer mate : mates) {
                                mate.hurtServer(group.realm(), mate.damageSources().magic(), mate.getHealth() / 2.0f);
                            }
                        } finally {
                            sharing = false;
                        }
                        tell(mates, Component.translatable("message.kingdomsatwar.dungeon.shared_fate", player.getName()).withStyle(ChatFormatting.DARK_RED));
                    }
                    case FALLEN_SHADOWS -> shade(group.realm(), player);
                    case TRAITOR -> {
                        ServerPlayer traitor = group.dungeon().traitor() != null ? find(mates, group.dungeon().traitor()) : null;
                        if (traitor != null) {
                            inherit(player, traitor);
                        }
                    }
                    default -> { }
                }
            }
            return;
        }
        if (group.has(DungeonBane.HOST_PER_HEAD) && dead instanceof Mob mob && hunter(mob) && !mob.entityTags().contains(EXTRA_TAG)
                && group.party().size() > 1) {
            float chance = 0.5f * (group.party().size() - 1);
            int spawns = (int) chance + (group.realm().getRandom().nextFloat() < chance - (int) chance ? 1 : 0);
            for (int k = 0; k < spawns; k++) {
                reinforce(group.realm(), mob);
            }
        }
    }

    /** Gefallene Schatten: aus dem Gefallenen erhebt sich sein Schatten – seine Gestalt, seine Rüstung, seine Waffe. */
    private static void shade(ServerLevel realm, ServerPlayer player) {
        MirrorImageEntity shade = ModEntities.MIRROR_IMAGE.get().create(realm, EntitySpawnReason.EVENT);
        if (shade == null) {
            return;
        }
        shade.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0f);
        shade.mirror(player, player.getMainHandItem(), -1);
        shade.makeShade(player);
        shade.addTag(DungeonFurnisher.MOB_TAG);
        realm.addFreshEntity(shade);
        realm.sendParticles(ParticleTypes.SQUID_INK, player.getX(), player.getY(0.5), player.getZ(), 30, 0.3, 0.6, 0.3, 0.05);
        realm.playSound(null, player.blockPosition(), SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 0.8f, 0.7f);
    }

    /** Der Verräter erbt, was der Gefallene im Dungeon aus den Truhen holte. */
    private static void inherit(ServerPlayer dead, ServerPlayer traitor) {
        var inventory = dead.getInventory();
        for (int k = 0; k < inventory.getContainerSize(); k++) {
            ItemStack stack = inventory.getItem(k);
            if (DungeonLoot.marked(stack)) {
                inventory.setItem(k, ItemStack.EMPTY);
                if (!traitor.getInventory().add(stack)) {
                    traitor.spawnAtLocation(traitor.level(), stack);
                }
            }
        }
    }

    /** Heerschar je Kopf: für den Gefallenen kommt Nachschub derselben Art. */
    private static void reinforce(ServerLevel realm, Mob dead) {
        EntityType<?> type = dead.getType();
        Entity fresh = type.create(realm, EntitySpawnReason.REINFORCEMENT);
        if (!(fresh instanceof Mob mob)) {
            return;
        }
        mob.snapTo(dead.getX(), dead.getY(), dead.getZ(), realm.getRandom().nextFloat() * 360.0f, 0.0f);
        mob.finalizeSpawn(realm, realm.getCurrentDifficultyAt(dead.blockPosition()), EntitySpawnReason.REINFORCEMENT, null);
        mob.setPersistenceRequired();
        mob.addTag(DungeonFurnisher.MOB_TAG);
        mob.addTag(EXTRA_TAG);
        realm.addFreshEntity(mob);
        realm.sendParticles(ParticleTypes.LARGE_SMOKE, dead.getX(), dead.getY(0.5), dead.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
    }

    /** Blutsbande: Schaden trifft die Gefährten zur Hälfte mit; der Verräter heilt sich an Gefährten. */
    @SubscribeEvent
    static void onDamaged(LivingDamageEvent.Post event) {
        if (sharing || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        float amount = event.getInflictedDamage();
        if (amount <= 0) {
            return;
        }
        Group group = group(player);
        if (group == null) {
            return;
        }
        if (group.has(DungeonBane.BLOOD_BOND)) {
            sharing = true;
            try {
                for (ServerPlayer mate : group.mates(player)) {
                    mate.hurtServer(group.realm(), mate.damageSources().magic(), amount / 2.0f);
                }
            } finally {
                sharing = false;
            }
        } else if (group.has(DungeonBane.TRAITOR) && event.getSource().getEntity() instanceof ServerPlayer attacker && attacker != player
                && isTraitor(group.dungeon(), attacker)) {
            attacker.heal(amount);
        }
    }

    /**
     * Bruderzwist und Verrat: Gefährten können sich auch dort treffen, wo es sonst nicht geht (dann zählt der Schlag als Wucht, nicht
     * als Waffe); der Schwarze Peter springt auf den, den man schlägt. Wer am Boden liegt, kann nicht zuschlagen.
     */
    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer attacker)) {
            return;
        }
        if (downed(attacker)) {
            event.setCanceled(true);
            return;
        }
        if (!(event.getTarget() instanceof ServerPlayer target)) {
            return;
        }
        Group group = group(attacker);
        if (group == null || !group.party().contains(target)) {
            return;
        }
        long now = group.realm().getGameTime();
        if (group.has(DungeonBane.BLACK_PETER) && attacker.getUUID().equals(PETER.get(group.dungeon().index()))
                && !target.getUUID().equals(PETER_FROM.get(group.dungeon().index()))) {
            givePeter(group.realm(), group.dungeon(), group.party(), target, attacker, now);
        }
        boolean forced = group.has(DungeonBane.STRIFE) || group.has(DungeonBane.TRAITOR) && isTraitor(group.dungeon(), attacker);
        if (forced && !attacker.canHarmPlayer(target)) {
            event.setCanceled(true);
            float damage = (float) attacker.getAttributeValue(Attributes.ATTACK_DAMAGE) * attacker.getAttackStrengthScale(0.5f);
            if (group.has(DungeonBane.STRIFE)) {
                damage *= 2.0f;
            }
            attacker.resetAttackStrengthTicker();
            if (damage >= 0.5f && target.hurtServer(group.realm(), target.damageSources().generic(), damage)) {
                Vec3 away = target.position().subtract(attacker.position()).multiply(1.0, 0.0, 1.0).normalize().scale(0.4);
                target.push(away.x, 0.2, away.z);
                target.connection.send(new ClientboundSetEntityMotionPacket(target));
                if (group.has(DungeonBane.TRAITOR)) {
                    attacker.heal(damage);
                }
            }
        }
    }

    /** Bruderzwist (wo man sich ohnehin treffen kann): doppelter Schaden; am Boden ist man unverwundbar; Heerschar: zähere Gegner. */
    @SubscribeEvent
    static void onIncoming(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (downed(victim) && !FINISHING.contains(victim.getUUID())
                && !event.getSource().is(io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes.DUNGEON_COLLAPSE)) {
            event.setCanceled(true);
            return;
        }
        Group group = group(victim);
        if (group == null) {
            return;
        }
        if (group.has(DungeonBane.STRIFE) && victim instanceof ServerPlayer && event.getSource().getEntity() instanceof ServerPlayer attacker
                && attacker != victim && group.party().contains(attacker)) {
            event.setAmount(event.getAmount() * 2.0f);
        } else if (group.has(DungeonBane.HOST_PER_HEAD) && victim instanceof Mob mob && mob.entityTags().contains(DungeonFurnisher.MOB_TAG)
                && event.getSource().getEntity() instanceof ServerPlayer && group.party().size() > 1) {
            event.setAmount(event.getAmount() / (1.0f + 0.3f * (group.party().size() - 1)));
        }
    }

    /** Lebensband: wer heilt, heilt die Gefährten in der Nähe zur Hälfte mit. */
    @SubscribeEvent
    static void onHeal(LivingHealEvent event) {
        if (sharing || !(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0) {
            return;
        }
        Group group = group(player);
        if (group == null || !group.has(DungeonBane.LIFE_BOND)) {
            return;
        }
        sharing = true;
        try {
            for (ServerPlayer mate : group.mates(player)) {
                if (mate.distanceToSqr(player) <= 16 * 16 && mate.getHealth() < mate.getMaxHealth()) {
                    mate.heal(event.getAmount() / 2.0f);
                }
            }
        } finally {
            sharing = false;
        }
    }

    /** Die Zielscheibe: die Gegner wollen nur den Gezeichneten; niemand greift an, wer am Boden liegt. */
    @SubscribeEvent
    static void onTarget(LivingChangeTargetEvent event) {
        LivingEntity next = event.getNewAboutToBeSetTarget();
        if (next == null) {
            return;
        }
        if (downed(next)) {
            event.setCanceled(true);
            return;
        }
        if (!(event.getEntity() instanceof Mob mob) || !(next instanceof ServerPlayer) || !hunter(mob)) {
            return;
        }
        Group group = group(mob);
        if (group == null || !group.has(DungeonBane.THE_MARK) || group.party().size() < 2) {
            return;
        }
        UUID marked = MARK.get(group.dungeon().index());
        ServerPlayer target = marked != null ? find(group.party(), marked) : null;
        if (target == null || target == next) {
            return;
        }
        if (target.distanceToSqr(mob) <= 32 * 32) {
            event.setNewAboutToBeSetTarget(target);
        } else {
            event.setCanceled(true);
        }
    }

    /** Geteilte Erfahrung: alle im Dungeon bekommen sie, und die Hälfte mehr. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onExperience(LivingExperienceDropEvent event) {
        if (event.getAttackingPlayer() == null || event.getDroppedExperience() <= 0) {
            return;
        }
        Group group = group(event.getEntity());
        if (group == null || !group.has(DungeonBane.SHARED_EXPERIENCE) || group.party().size() < 2) {
            return;
        }
        int each = Math.round(event.getDroppedExperience() * 1.5f);
        event.setDroppedExperience(0);
        for (ServerPlayer player : group.party()) {
            player.giveExperiencePoints(each);
        }
    }

    /** Kameradenhilfe: ein Rechtsklick auf den, der am Boden liegt, hebt ihn auf. */
    @SubscribeEvent
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer helper)) {
            return;
        }
        if (downed(helper)) {
            event.setCanceled(true);
            return;
        }
        if (!(event.getTarget() instanceof ServerPlayer player) || !downed(player)) {
            return;
        }
        Group group = group(player);
        if (group == null || !group.party().contains(helper)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        revive(group.realm(), player, helper, group.party());
    }

    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (downed(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** Beute für jeden: jede Truhe hat für jeden Spieler eigene Beute. Wer am Boden liegt, öffnet nichts. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (downed(player)) {
            event.setCanceled(true);
            return;
        }
        Group group = group(player);
        if (group == null || !group.has(DungeonBane.LOOT_FOR_ALL)) {
            return;
        }
        BlockPos pos = event.getPos();
        BlockEntity be = group.realm().getBlockEntity(pos);
        if (!(be instanceof RandomizableContainerBlockEntity chest) || chest.getLootTable() == null) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        openOwn(group.realm(), group.dungeon(), player, pos, chest);
    }

    /** Öffnet die eigene Truhe des Spielers an dieser Stelle (beim ersten Mal aus der Beutetabelle der Truhe gefüllt). */
    private static void openOwn(ServerLevel realm, DungeonWorlds.Dungeon dungeon, ServerPlayer player, BlockPos pos, RandomizableContainerBlockEntity chest) {
        String key = dungeon.index() + ":" + pos.asLong();
        Map<String, List<ItemStack>> chests = new HashMap<>(player.getData(ModAttachments.DUNGEON_CHESTS));
        OwnChest container = new OwnChest(player, key);
        List<ItemStack> stored = chests.get(key);
        if (stored == null) {
            LootTable table = realm.getServer().reloadableRegistries().getLootTable(chest.getLootTable());
            LootParams params = new LootParams.Builder(realm).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                    .withLuck(player.getLuck()).withParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.CHEST);
            table.fill(container, params, chest.getLootTableSeed() ^ player.getUUID().getLeastSignificantBits());
        } else {
            for (int k = 0; k < Math.min(stored.size(), 27); k++) {
                container.setItem(k, stored.get(k).copy());
            }
        }
        // gleich einmal sichern (auch wenn nichts herausgenommen wird, bleibt es dieselbe Beute)
        container.save();
        realm.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5f, 0.9f + realm.getRandom().nextFloat() * 0.1f);
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, container),
                Component.translatable("container.kingdomsatwar.dungeon_chest")));
    }

    /** Die eigene Truhe eines Spielers: Was sich darin ändert, wird gleich bei ihm vermerkt. */
    private static final class OwnChest extends SimpleContainer {
        private final ServerPlayer player;
        private final String key;

        OwnChest(ServerPlayer player, String key) {
            super(27);
            this.player = player;
            this.key = key;
        }

        void save() {
            List<ItemStack> items = new ArrayList<>();
            for (int k = 0; k < this.getContainerSize(); k++) {
                items.add(this.getItem(k).copy());
            }
            Map<String, List<ItemStack>> now = new HashMap<>(this.player.getData(ModAttachments.DUNGEON_CHESTS));
            now.put(this.key, items);
            this.player.setData(ModAttachments.DUNGEON_CHESTS, now);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            this.save();
        }

        @Override
        public void stopOpen(net.minecraft.world.entity.ContainerUser user) {
            super.stopOpen(user);
            this.save();
        }
    }
}
