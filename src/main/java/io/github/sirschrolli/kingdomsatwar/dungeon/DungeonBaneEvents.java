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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.enchanting.GetEnchantmentLevelEvent;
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

    /** Die Flüche und Segen, unter denen dieses Wesen steht (wenn es in einem Dungeon ist; seit 3.2.8 auch mehrere) – oder keine. */
    static List<DungeonBane> banesAt(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level) || !DungeonWorlds.isRealm(level)) {
            return List.of();
        }
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(level.getServer()).byIndex(DungeonRealm.index(entity.getX()));
        return dungeon != null ? dungeon.banes() : List.of();
    }

    /** Steht dieses Wesen unter diesem Fluch oder Segen? */
    static boolean hasAt(Entity entity, DungeonBane bane) {
        return banesAt(entity).contains(bane);
    }

    private static List<DungeonBane> playerBanes(Entity entity) {
        return entity instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator() ? banesAt(player) : List.of();
    }

    private static boolean playerHas(Entity entity, DungeonBane bane) {
        return playerBanes(entity).contains(bane);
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
            case PHANTOMS, THE_PURSUER, DOPPELGANGER, LIGHT_FINGERS, WILL_O_WISP -> DungeonHaunts.tick(bane, player, inside);
            case CRUMBLING_GROUND, CAVE_IN, SEALED_HALLS, WANDERING_WALLS, FALSE_DOORS -> DungeonShifts.tick(bane, player);
            case CARTOGRAPHER -> DungeonMap.tick(player);
            case HEALING_SPRINGS -> {
                // in der Quelle (sprudelndes Wasser über Seelensand) heilt das Leben schnell
                BlockPos feet = player.blockPosition();
                if (level.getBlockState(feet).is(Blocks.BUBBLE_COLUMN) && level.getBlockState(feet.below()).is(Blocks.SOUL_SAND)
                        && player.getHealth() < player.getMaxHealth()) {
                    player.heal(1.5f);
                    level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.9, player.getZ(), 1, 0.3, 0.2, 0.3, 0.0);
                }
            }
            default -> { }
        }
    }

    // =====================================================================================
    // Tote Magie
    // =====================================================================================

    /** Tote Magie: die Gegenstände der Spieler darin (nach Identität, alle zehn Ticks neu gesammelt) – ihre Verzauberungen schweigen. */
    private static volatile Set<ItemStack> deadMagic = Set.of();
    /** Dasselbe für die Träger des Talismans der Wahrheit: Ihre Verzauberungen wirken halb. */
    private static volatile Set<ItemStack> halfMagic = Set.of();

    @SubscribeEvent
    static void onEnchantments(GetEnchantmentLevelEvent event) {
        Set<ItemStack> dead = deadMagic;
        Set<ItemStack> half = halfMagic;
        if (dead.isEmpty() && half.isEmpty() || !(event.getStack() instanceof ItemStack stack)) {
            return;
        }
        if (dead.contains(stack)) {
            event.getEnchantments().removeIf(holder -> true);
        } else if (half.contains(stack)) {
            for (var holder : List.copyOf(event.getEnchantments().keySet())) {
                event.getEnchantments().set(holder, event.getEnchantments().getLevel(holder) / 2);
            }
        }
    }

    /** Sammelt, was die Spieler unter toter Magie bei sich tragen. */
    private static void gatherDeadMagic(net.minecraft.server.MinecraftServer server) {
        Set<ItemStack> dead = null;
        Set<ItemStack> half = null;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            // (seit 3.2.10: Verblasste Runen – die Verzauberungen wirken halb, wie unter toter Magie mit dem Talisman)
            boolean faded = playerHas(player, DungeonBane.FADED_RUNES);
            if (!faded && !playerHas(player, DungeonBane.DEAD_MAGIC)) {
                continue;
            }
            Set<ItemStack> into;
            if (faded || io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.truth(player)) {
                into = half = half != null ? half : java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            } else {
                into = dead = dead != null ? dead : java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            }
            var inventory = player.getInventory();
            for (int k = 0; k < inventory.getContainerSize(); k++) {
                if (!inventory.getItem(k).isEmpty()) {
                    into.add(inventory.getItem(k));
                }
            }
            for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
                if (!player.getItemBySlot(slot).isEmpty()) {
                    into.add(player.getItemBySlot(slot));
                }
            }
        }
        deadMagic = dead != null ? dead : Set.of();
        halfMagic = half != null ? half : Set.of();
    }

    // =====================================================================================
    // Truhenmonster und Schatztruhen
    // =====================================================================================

    public static final String BITTEN = "kaw_mimic_bitten";
    public static final String RICH = "kaw_treasure_rolled";
    /** Truhen, deren Deckel nach dem Biss gleich wieder zuschlägt. */
    private record Lid(ServerLevel level, BlockPos pos, long at) {}
    private static final List<Lid> LIDS = new ArrayList<>();

    /** Jede dritte Truhe (nach ihrem Ort) ist ein Truhenmonster – oder, beim Truhenjäger, eine Schatztruhe. */
    public static boolean mimic(BlockPos pos) {
        return Math.floorMod(pos.getX() * 7 + pos.getY() * 13 + pos.getZ() * 31, 3) == 0;
    }

    /**
     * Truhenmonster: Wer eine noch volle Truhe öffnen will, die ein Truhenmonster ist, den beißt sie (einmal; danach ist sie zahm).
     * Truhenjäger: Dieselben Truhen sind Schatztruhen – ihre Beute wird zweimal gewürfelt. Die verschlossene Schatztruhe bleibt, wie sie ist.
     */
    private static void chest(PlayerInteractEvent.RightClickBlock event, ServerPlayer player, DungeonBane bane) {
        ServerLevel level = player.level();
        BlockPos pos = event.getPos();
        if (!(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) || chest.getLootTable() == null
                || chest.getLootTable() == io.github.sirschrolli.kingdomsatwar.loot.ModLootTables.DUNGEON_LOCKED || !mimic(pos)) {
            return;
        }
        net.minecraft.nbt.CompoundTag data = chest.getPersistentData();
        if (bane == DungeonBane.MIMICS) {
            if (data.getBooleanOr(BITTEN, false)) {
                return;
            }
            data.putBoolean(BITTEN, true);
            chest.setChanged();
            event.setCanceled(true);
            level.blockEvent(pos, level.getBlockState(pos).getBlock(), 1, 1);
            LIDS.add(new Lid(level, pos.immutable(), level.getGameTime() + 6));
            level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 1.0f, 0.6f);
            level.playSound(null, pos, SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 1.0f, 0.8f);
            level.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 12, 0.3, 0.2, 0.3, 0.2);
            float damage = io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.truth(player) ? 3.0f : 6.0f;
            player.hurtServer(level, DungeonTraps.trap(level), damage);
            Vec3 push = player.position().subtract(Vec3.atCenterOf(pos)).multiply(1.0, 0.0, 1.0);
            push = push.lengthSqr() < 1.0e-4 ? Vec3.ZERO : push.normalize().scale(0.7);
            player.setDeltaMovement(push.add(0.0, 0.3, 0.0));
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.mimic").withStyle(ChatFormatting.DARK_RED));
        } else {
            if (data.getBooleanOr(RICH, false)) {
                return;
            }
            data.putBoolean(RICH, true);
            chest.setChanged();
            var table = chest.getLootTable();
            long seed = chest.getLootTableSeed();
            chest.unpackLootTable(player);
            net.minecraft.world.level.storage.loot.LootParams params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, player)
                    .withLuck(player.getLuck())
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
            level.getServer().reloadableRegistries().getLootTable(table).fill(chest, params, seed ^ 0x5EED5EEDL);
            level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 16, 0.3, 0.3, 0.3, 0.05);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2f, 1.2f);
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.treasure_chest").withStyle(ChatFormatting.GOLD));
        }
    }

    /** Wer außerhalb eines Dungeons ins Spiel kommt, trägt keinen grauen Schleier mehr. */
    @SubscribeEvent
    static void onLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !DungeonWorlds.isRealm(player.level())) {
            player.removePostEffect(DungeonBane.GREY_VEIL_EFFECT);
            player.removePostEffect(DungeonBane.GREY_VEIL_HALF);
        }
    }

    // =====================================================================================
    // Schaden und Heilung
    // =====================================================================================

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        List<DungeonBane> banes = playerBanes(target);
        if (!banes.isEmpty()) {
            // (wer den Talisman der Wahrheit trägt, den trifft ein Fluch nur halb: SpoilsEvents.weaken)
            for (DungeonBane bane : banes) {
                if (event.isCanceled()) {
                    break;
                }
                damage(event, target, bane);
            }
            return;
        }
        // Treffer gegen Gegner im Dungeon
        if (target instanceof Mob && event.getSource().getEntity() instanceof ServerPlayer player) {
            List<DungeonBane> hers = playerBanes(player);
            if (hers.contains(DungeonBane.ARROW_PROOF) && event.getSource().is(DamageTypeTags.IS_PROJECTILE)
                    && !(io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.truth(player) && player.getRandom().nextBoolean())) {
                event.setCanceled(true);
                target.level().playSound(null, target.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.HOSTILE, 0.8f, 1.2f);
            } else if (hers.contains(DungeonBane.BLOOD_THIRST)) {
                player.heal(event.getAmount() * 0.15f);
            }
        }
    }

    /** Was ein Fluch oder Segen mit einem Treffer gegen einen Spieler macht. */
    private static void damage(LivingIncomingDamageEvent event, LivingEntity target, DungeonBane bane) {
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
    }

    /** Blutarmut: Das Leben heilt nicht von selbst (vom Essen) – Tränke, goldene Äpfel (Regeneration) und Quellen helfen noch. */
    @SubscribeEvent
    static void onHeal(LivingHealEvent event) {
        if (playerHas(event.getEntity(), DungeonBane.BLOOD_THIN) && event.getAmount() <= 1.0f
                && !event.getEntity().hasEffect(MobEffects.REGENERATION)
                && !(io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.truth(event.getEntity()) && event.getEntity().getRandom().nextBoolean())) {
            event.setCanceled(true);
        }
    }

    /** Fauliges Fleisch: Essen vergiftet mit eins zu drei. */
    @SubscribeEvent
    static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (playerHas(event.getEntity(), DungeonBane.ROTTEN_MEAT)
                && event.getItem().has(net.minecraft.core.component.DataComponents.FOOD) && event.getEntity().getRandom().nextInt(3) == 0) {
            event.getEntity().addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
            event.getEntity().addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 0));
        }
    }

    /** Verdorbene Tränke: Was man trinkt (nicht, was der Dungeon selbst gibt), wirkt halb so stark und halb so lang. */
    @SubscribeEvent
    static void onEffect(MobEffectEvent.Added event) {
        if (spoiling || !(event.getEntity() instanceof ServerPlayer player) || !playerHas(player, DungeonBane.SPOILED_POTIONS)) {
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
        // der Schutzengel: einmal je Besuch nicht sterben (seit 3.2.13: nur gegen einen Einsturz hilft auch er nicht)
        if (dead instanceof ServerPlayer player && playerHas(player, DungeonBane.GUARDIAN_ANGEL)
                && !event.getSource().is(io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes.DUNGEON_COLLAPSE) && SAVED.add(player.getUUID())) {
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
                && hasAt(mob, DungeonBane.RISEN_DEAD) && event.getSource().getEntity() instanceof Player) {
            RISING.add(new Rising(level, mob.getType(), mob.position(), mob.getYRot(), level.getGameTime() + 50));
        }
    }

    static final String RISEN = "kaw_risen";

    /** Weisheit: doppelte Erfahrung von Gegnern im Dungeon. */
    @SubscribeEvent
    static void onExperience(LivingExperienceDropEvent event) {
        if (event.getAttackingPlayer() instanceof ServerPlayer player && playerHas(player, DungeonBane.WISDOM)) {
            event.setDroppedExperience(event.getDroppedExperience() * 2);
        }
    }

    /** Gier: Mit jeder ungeöffneten Truhe, die jemand aufmacht, werden die Gegner im Dungeon stärker. */
    @SubscribeEvent
    static void onOpen(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        List<DungeonBane> banes = playerBanes(player);
        // (Truhenmonster und Truhenjäger schließen einander aus; erst die Truhe selbst, dann die Gier)
        for (DungeonBane bane : banes) {
            if (bane == DungeonBane.MIMICS || bane == DungeonBane.MIMIC_HUNTER) {
                chest(event, player, bane);
            }
        }
        if (event.isCanceled() || !banes.contains(DungeonBane.GREED)) {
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
        if (event.getServer().getTickCount() % 10 == 0) {
            gatherDeadMagic(event.getServer());
        }
        if (!LIDS.isEmpty()) {
            LIDS.removeIf(lid -> {
                if (lid.level().getGameTime() < lid.at()) {
                    return false;
                }
                lid.level().blockEvent(lid.pos(), lid.level().getBlockState(lid.pos()).getBlock(), 1, 0);
                lid.level().playSound(null, lid.pos(), SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 1.0f, 0.6f);
                return true;
            });
        }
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
