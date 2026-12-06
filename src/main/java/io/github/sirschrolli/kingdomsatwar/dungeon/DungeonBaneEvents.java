package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayDeque;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Was Flüche und Segen der Dungeons (seit 3.2.5, {@link DungeonBane}) über Werte und Zauber hinaus tun: Schaden und Heilung, Essen und
 * Tränke, Gegner, die wieder aufstehen oder sich unsichtbar anschleichen, die Gier der Truhen, die Zeitschleife und das Licht, das man
 * trägt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonBaneEvents {
    /** Wer im Dungeon schon einmal vom Schutzengel gerettet wurde (je Besuch einmal). */
    private static final Set<UUID> SAVED = new HashSet<>();
    /** Die Zeitschleife: wo der Spieler in den letzten Sekunden stand (eine Stelle je Sekunde). */
    private static final Map<UUID, ArrayDeque<Vec3>> TRAIL = new HashMap<>();
    /** Der Lichtträger: wo sein Licht gerade brennt. */
    private static final Map<UUID, BlockPos> LIGHT = new HashMap<>();
    /** Gegner, die wieder aufstehen werden (wann, wo, was). */
    private record Rising(ServerLevel level, EntityType<?> type, Vec3 pos, float yaw, long at) {}
    private static final List<Rising> RISING = new ArrayList<>();
    /** Tränke, deren Wirkung der Fluch der verdorbenen Tränke im nächsten Tick halbiert. */
    private record Spoil(ServerPlayer player, MobEffectInstance effect) {}
    private static final List<Spoil> SPOILING = new ArrayList<>();
    private static boolean spoiling;

    private DungeonBaneEvents() {}

    /** Der Fluch oder Segen, unter dem dieses Wesen steht (wenn es in einem Dungeon ist) – oder {@code null}. */
    static @Nullable DungeonBane baneAt(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level) || !DungeonWorlds.isRealm(level)) {
            return null;
        }
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(level.getServer()).byIndex(DungeonRealm.index(entity.getX()));
        return dungeon != null ? DungeonBane.byId(dungeon.bane()) : null;
    }

    private static @Nullable DungeonBane playerBane(Entity entity) {
        return entity instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator() ? baneAt(player) : null;
    }

    /** Was beim Hinausgehen zurückgesetzt wird. */
    static void forget(ServerPlayer player) {
        SAVED.remove(player.getUUID());
        TRAIL.remove(player.getUUID());
        BlockPos light = LIGHT.remove(player.getUUID());
        if (light != null && player.level().getBlockState(light).is(Blocks.LIGHT)) {
            player.level().setBlock(light, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /** Aus {@link DungeonBane#tick} (alle zehn Ticks): was mehr als Werte und Zauber braucht. */
    static void tick(DungeonBane bane, ServerPlayer player, long inside) {
        ServerLevel level = player.level();
        switch (bane) {
            case BURNING_BLOOD -> player.removeEffect(MobEffects.FIRE_RESISTANCE);
            case TIME_LOOP -> {
                ArrayDeque<Vec3> trail = TRAIL.computeIfAbsent(player.getUUID(), id -> new ArrayDeque<>());
                if (inside % 20 < 10) {
                    trail.addLast(player.position());
                    while (trail.size() > 21) {
                        trail.removeFirst();
                    }
                }
                if (inside > 0 && inside % 2400 < 10 && trail.size() >= 20 && player.onGround()) {
                    Vec3 back = trail.peekFirst();
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1.0, player.getZ(), 40, 0.3, 0.8, 0.3, 0.1);
                    player.teleportTo(back.x, back.y, back.z);
                    player.resetFallDistance();
                    level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 0.5f);
                    player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.time_loop").withStyle(ChatFormatting.LIGHT_PURPLE));
                    trail.clear();
                }
            }
            case SHADOW_STALKERS -> {
                for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0), m -> m.isAlive() && m.getTarget() != null
                        || m.isAlive() && m.distanceToSqr(player) < 32 * 32)) {
                    if (mob.distanceToSqr(player) > 9.0) {
                        mob.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 30, 0, false, false));
                    } else {
                        mob.removeEffect(MobEffects.INVISIBILITY);
                    }
                }
            }
            case LIGHT_BEARER -> {
                BlockPos head = BlockPos.containing(player.getEyePosition());
                BlockPos old = LIGHT.get(player.getUUID());
                if (!head.equals(old)) {
                    if (old != null && level.getBlockState(old).is(Blocks.LIGHT)) {
                        level.setBlock(old, Blocks.AIR.defaultBlockState(), 3);
                    }
                    if (level.getBlockState(head).isAir()) {
                        level.setBlock(head, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 14), 3);
                        LIGHT.put(player.getUUID(), head);
                    } else {
                        LIGHT.remove(player.getUUID());
                    }
                }
            }
            default -> { }
        }
    }

    // =====================================================================================
    // Schaden und Heilung
    // =====================================================================================

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        DungeonBane bane = playerBane(target);
        if (bane != null) {
            // (wer den Talisman der Wahrheit trägt, den trifft ein Fluch nur halb: SpoilsEvents.weaken)
            switch (bane) {
                case THIN_SKIN -> event.setAmount(event.getAmount() * io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.weaken(target, 1.5f));
                case IRON_SKIN -> event.setAmount(event.getAmount() * 0.75f);
                case GLASS_BONES -> {
                    if (event.getSource().is(DamageTypes.FALL)) {
                        event.setAmount(event.getAmount() * io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.weaken(target, 3.0f));
                    }
                }
                case FEATHER_FALL -> {
                    if (event.getSource().is(DamageTypes.FALL)) {
                        event.setCanceled(true);
                    }
                }
                case BURNING_BLOOD -> {
                    if (event.getSource().is(DamageTypeTags.IS_FIRE)) {
                        event.setAmount(event.getAmount() * io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.weaken(target, 2.0f));
                    }
                }
                case BLOODSUCKERS -> {
                    if (event.getSource().getEntity() instanceof Mob mob && mob.isAlive()) {
                        mob.heal(event.getAmount() * (io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.truth(target) ? 0.5f : 1.0f));
                    }
                }
                default -> { }
            }
            return;
        }
        // Treffer gegen Gegner im Dungeon
        if (target instanceof Mob && event.getSource().getEntity() instanceof ServerPlayer player) {
            DungeonBane hers = playerBane(player);
            if (hers == DungeonBane.ARROW_PROOF && event.getSource().is(DamageTypeTags.IS_PROJECTILE)
                    && !(io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.truth(player) && player.getRandom().nextBoolean())) {
                event.setCanceled(true);
                target.level().playSound(null, target.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.HOSTILE, 0.8f, 1.2f);
            } else if (hers == DungeonBane.BLOOD_THIRST) {
                player.heal(event.getAmount() * 0.15f);
            }
        }
    }

    /** Blutarmut: Das Leben heilt nicht von selbst (vom Essen) – Tränke, goldene Äpfel (Regeneration) und Quellen helfen noch. */
    @SubscribeEvent
    static void onHeal(LivingHealEvent event) {
        if (playerBane(event.getEntity()) == DungeonBane.BLOOD_THIN && event.getAmount() <= 1.0f
                && !event.getEntity().hasEffect(MobEffects.REGENERATION)
                && !(io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.truth(event.getEntity()) && event.getEntity().getRandom().nextBoolean())) {
            event.setCanceled(true);
        }
    }

    /** Fauliges Fleisch: Essen vergiftet mit eins zu drei. */
    @SubscribeEvent
    static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (playerBane(event.getEntity()) == DungeonBane.ROTTEN_MEAT
                && event.getItem().has(net.minecraft.core.component.DataComponents.FOOD) && event.getEntity().getRandom().nextInt(3) == 0) {
            event.getEntity().addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
            event.getEntity().addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 0));
        }
    }

    /** Verdorbene Tränke: Was man trinkt (nicht, was der Dungeon selbst gibt), wirkt halb so stark und halb so lang. */
    @SubscribeEvent
    static void onEffect(MobEffectEvent.Added event) {
        if (spoiling || !(event.getEntity() instanceof ServerPlayer player) || playerBane(player) != DungeonBane.SPOILED_POTIONS) {
            return;
        }
        MobEffectInstance effect = event.getEffectInstance();
        if (effect.isAmbient() || !effect.getEffect().value().isBeneficial() || effect.isInfiniteDuration()) {
            return;
        }
        SPOILING.add(new Spoil(player, effect));
    }

    // =====================================================================================
    // Tod und Wiederkehr
    // =====================================================================================

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        // der Schutzengel: einmal je Besuch nicht sterben
        if (dead instanceof ServerPlayer player && playerBane(player) == DungeonBane.GUARDIAN_ANGEL && SAVED.add(player.getUUID())) {
            event.setCanceled(true);
            player.setHealth(6.0f);
            player.removeAllEffects();
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 1));
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 1));
            player.level().broadcastEntityEvent(player, (byte) 35);
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.guardian_angel").withStyle(ChatFormatting.GOLD));
            return;
        }
        // die Toten stehen auf: jeder Gegner einmal
        // (Wächter und Endgegner bleiben liegen, Spiegelbilder zerspringen für immer)
        if (dead instanceof Mob mob && !mob.entityTags().contains(RISEN) && !mob.entityTags().contains(DungeonFurnisher.BOSS_TAG)
                && !(mob instanceof io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity) && dead.level() instanceof ServerLevel level
                && baneAt(mob) == DungeonBane.RISEN_DEAD && event.getSource().getEntity() instanceof Player) {
            RISING.add(new Rising(level, mob.getType(), mob.position(), mob.getYRot(), level.getGameTime() + 50));
        }
    }

    static final String RISEN = "kaw_risen";

    /** Weisheit: doppelte Erfahrung von Gegnern im Dungeon. */
    @SubscribeEvent
    static void onExperience(LivingExperienceDropEvent event) {
        if (event.getAttackingPlayer() instanceof ServerPlayer player && playerBane(player) == DungeonBane.WISDOM) {
            event.setDroppedExperience(event.getDroppedExperience() * 2);
        }
    }

    /** Gier: Mit jeder ungeöffneten Truhe, die jemand aufmacht, werden die Gegner im Dungeon stärker. */
    @SubscribeEvent
    static void onOpen(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || playerBane(player) != DungeonBane.GREED) {
            return;
        }
        if (player.level().getBlockEntity(event.getPos()) instanceof RandomizableContainerBlockEntity chest && chest.getLootTable() != null) {
            // jede Truhe eine Stufe Stärke mehr (höchstens vier), ab der zweiten auch schneller
            for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(160.0, 48.0, 160.0), Mob::isAlive)) {
                MobEffectInstance strength = mob.getEffect(MobEffects.STRENGTH);
                int level = strength == null ? 0 : Math.min(3, strength.getAmplifier() + 1);
                mob.addEffect(new MobEffectInstance(MobEffects.STRENGTH, -1, level, false, true));
                if (level >= 1) {
                    mob.addEffect(new MobEffectInstance(MobEffects.SPEED, -1, 0, false, true));
                }
            }
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.greed").withStyle(ChatFormatting.DARK_RED));
            player.level().playSound(null, event.getPos(), SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 0.4f, 0.7f);
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (!SPOILING.isEmpty()) {
            spoiling = true;
            try {
                for (Spoil spoil : List.copyOf(SPOILING)) {
                    MobEffectInstance now = spoil.player().getEffect(spoil.effect().getEffect());
                    if (now != null && now.getDuration() > 20) {
                        spoil.player().removeEffect(spoil.effect().getEffect());
                        spoil.player().addEffect(new MobEffectInstance(now.getEffect(), now.getDuration() / 2, Math.max(0, now.getAmplifier() - 1),
                                false, now.isVisible(), now.showIcon()));
                    }
                }
            } finally {
                SPOILING.clear();
                spoiling = false;
            }
        }
        if (!RISING.isEmpty()) {
            long now = event.getServer().overworld().getGameTime();
            RISING.removeIf(rising -> {
                if (rising.level().getGameTime() < rising.at()) {
                    return false;
                }
                Entity entity = rising.type().create(rising.level(), EntitySpawnReason.MOB_SUMMONED);
                if (entity instanceof Mob mob) {
                    mob.snapTo(rising.pos().x, rising.pos().y, rising.pos().z, rising.yaw(), 0.0f);
                    mob.addTag(RISEN);
                    mob.setPersistenceRequired();
                    mob.setHealth(mob.getMaxHealth() * 0.5f);
                    rising.level().addFreshEntity(mob);
                    rising.level().sendParticles(ParticleTypes.SOUL, rising.pos().x, rising.pos().y + 0.8, rising.pos().z, 16, 0.3, 0.5, 0.3, 0.02);
                    rising.level().playSound(null, BlockPos.containing(rising.pos()), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.HOSTILE, 0.7f, 0.6f);
                }
                return true;
            });
        }
    }
}
