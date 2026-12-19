package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTraps;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.enchant.EnchantPower;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Was die Beute der Dungeons bewirkt (seit 3.2.5), soweit es nicht der Gegenstand selbst tut:
 * <ul>
 *   <li><b>Wächterrüstung</b> und <b>Fallengespür</b>: weniger Schaden durch Fallen (je Teil und je Stufe ein Viertel; ganz angelegt
 *   keiner mehr) – die Düsen und Stacheln selbst fragen {@link #trapFactor}.</li>
 *   <li><b>Fallenfinder-Amulett</b> und <b>Seelenglöckchen</b>: die Fallen ringsum leuchten auf (nur für den, der es trägt oder
 *   läutet).</li>
 *   <li><b>Ring der Spiegelbilder</b>: wer getroffen wird, dem springt manchmal sein Spiegelbild zur Seite (ein Verbündeter, 15 s).</li>
 *   <li><b>Talisman der Wahrheit</b>: verrät den Fluch oder Segen des Dungeons; Flüche wirken halb so stark ({@link #weaken}).</li>
 *   <li><b>Spiegelschlag</b>, <b>Wächterbann</b>, <b>Grabesruhe</b>: siehe {@link DungeonEnchantments}.</li>
 *   <li>Die Wächter lassen einen <b>Gewölbeschlüssel</b> fallen, die Endgegner dazu ihre <b>Trophäe</b>.</li>
 * </ul>
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class SpoilsEvents {
    private SpoilsEvents() {}

    /** So weit zeigt das Fallenfinder-Amulett die Fallen. */
    public static final double AMULET_RADIUS = 10.0;
    /** So wahrscheinlich springt beim Ring der Spiegelbilder ein Spiegelbild hervor, und so lange danach nicht wieder (Ticks). */
    public static final float MIRROR_RING_CHANCE = 0.2f;
    public static final int MIRROR_RING_PAUSE = 600;
    /** So lange kämpft das Spiegelbild (Ticks). */
    public static final int MIRROR_ALLY_TICKS = 300;
    /** Spiegelschlag: Wahrscheinlichkeit je Stufe, Anteil des Schadens, Verzögerung (nach dem Ende der Schonzeit des Getroffenen). */
    public static final float MIRROR_STRIKE_CHANCE = 0.1f;
    public static final float MIRROR_STRIKE_SHARE = 0.5f;
    public static final int MIRROR_STRIKE_DELAY = 11;
    /** Wächterbann: mehr Schaden je Stufe. */
    public static final float GUARDIAN_BANE_BONUS = 2.5f;

    // =====================================================================================
    // Was jemand trägt
    // =====================================================================================

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** Ist das ein Teil der Wächterrüstung? */
    public static boolean warden(ItemStack stack) {
        for (var piece : DungeonSpoils.wardenSet()) {
            if (stack.is(piece.get())) {
                return true;
            }
        }
        return false;
    }

    /** Wie viele Teile der Wächterrüstung jemand trägt. */
    public static int wardenPieces(LivingEntity living) {
        int pieces = 0;
        for (EquipmentSlot slot : ARMOR) {
            if (warden(living.getItemBySlot(slot))) {
                pieces++;
            }
        }
        return pieces;
    }

    /** Die Stufe des Fallengespürs auf den Stiefeln. */
    public static int trapSense(LivingEntity living) {
        return EnchantPower.level(living.getItemBySlot(EquipmentSlot.FEET), DungeonEnchantments.TRAP_SENSE);
    }

    /** Wie viel vom Schaden einer Falle ankommt (1: alles, 0: nichts): je Teil der Wächterrüstung und je Stufe Fallengespür ein Viertel weniger. */
    public static float trapFactor(LivingEntity living) {
        return Math.max(0.0f, 1.0f - 0.25f * wardenPieces(living) - 0.25f * trapSense(living));
    }

    /** Trägt der Spieler den Talisman der Wahrheit? */
    public static boolean truth(@Nullable Entity entity) {
        return entity instanceof Player player && WornAccessories.wears(player, Accessory.TRUTH_TALISMAN);
    }

    /** Ein Fluch für den Träger des Talismans der Wahrheit: Vom „mehr“ (oder „weniger“) bleibt die Hälfte. */
    public static float weaken(@Nullable Entity entity, float factor) {
        return truth(entity) ? 1.0f + (factor - 1.0f) * 0.5f : factor;
    }

    /** Trägt der Gegenstand Grabesruhe? */
    public static boolean graveRest(ItemStack stack) {
        return EnchantPower.level(stack, DungeonEnchantments.GRAVE_REST) > 0;
    }

    /** Ein Wächter oder Endgegner der Dungeons – oder ein anderer Boss? */
    public static boolean guardian(Entity entity) {
        return entity.entityTags().contains(DungeonFurnisher.BOSS_TAG) || entity.typeHolder().is(Tags.EntityTypes.BOSSES);
    }

    // =====================================================================================
    // Schaden
    // =====================================================================================

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        // Fallen: die Wächterrüstung und das Fallengespür
        if (source.is(ModDamageTypes.DUNGEON_TRAP) || source.is(ModDamageTypes.ROLLING_BOULDER)
                || source.getDirectEntity() != null && source.getDirectEntity().entityTags().contains(DungeonTraps.TRAP_ARROW)) {
            float factor = trapFactor(target);
            if (factor <= 0.0f) {
                event.setCanceled(true);
                return;
            }
            event.setAmount(event.getAmount() * factor);
        }
        // Wächterbann: mehr Schaden gegen Wächter, Endgegner und Bosse
        if (source.getEntity() instanceof LivingEntity attacker && source.isDirect() && guardian(target)) {
            int bane = EnchantPower.level(attacker.getMainHandItem(), DungeonEnchantments.GUARDIAN_BANE);
            if (bane > 0) {
                event.setAmount(event.getAmount() + GUARDIAN_BANE_BONUS * bane);
            }
        }
        // der Ring der Totenwache (3.2.7): Untote treffen seinen Träger schwächer
        if (target instanceof Player player && source.getEntity() instanceof LivingEntity attacker
                && attacker.typeHolder().is(net.minecraft.tags.EntityTypeTags.UNDEAD) && WornAccessories.wears(player, Accessory.DEATHWATCH_RING)) {
            event.setAmount(event.getAmount() * DEATHWATCH_FACTOR);
        }
    }

    /** Seit 3.2.7: So viel vom Schaden der Untoten kommt beim Träger des Rings der Totenwache an. */
    public static final float DEATHWATCH_FACTOR = 2.0f / 3.0f;
    /** Seit 3.2.7: So lange brennt (Essenherz) oder erstarrt (Frostherz), wer den Träger im Nahkampf trifft (Ticks). */
    public static final int RETALIATE_TICKS = 60;

    /** Läuft gerade ein Spiegelschlag (dann löst er keinen weiteren aus)? */
    private static boolean echoing;

    private record Echo(ResourceKey<Level> level, UUID target, UUID player, float amount, long at) {}

    private static final List<Echo> ECHOES = new ArrayList<>();
    private static final Map<UUID, Long> RING_READY = new HashMap<>();

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        if (!(target.level() instanceof ServerLevel level) || event.getInflictedDamage() <= 0.0f) {
            return;
        }
        // der Ring der Spiegelbilder
        if (target instanceof ServerPlayer player && source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof Player)
                && attacker.isAlive() && WornAccessories.wears(player, Accessory.MIRROR_RING)) {
            mirrorAlly(level, player, attacker);
        }
        // das Skarabäus-Amulett (3.3.3): Wer unter zwei Herzen fällt (und noch lebt), erwacht neu
        if (target instanceof ServerPlayer player && player.isAlive() && player.getHealth() <= SCARAB_THRESHOLD
                && WornAccessories.wears(player, Accessory.SCARAB_AMULET)) {
            rebirth(level, player);
        }
        // Spiegelschlag: kurz darauf noch einmal, mit halbem Schaden
        if (!echoing && source.getEntity() instanceof ServerPlayer player && source.getDirectEntity() == player && target != player) {
            int strike = EnchantPower.level(player.getMainHandItem(), DungeonEnchantments.MIRROR_STRIKE);
            if (strike > 0 && player.getRandom().nextFloat() < MIRROR_STRIKE_CHANCE * strike) {
                ECHOES.add(new Echo(level.dimension(), target.getUUID(), player.getUUID(), event.getInflictedDamage() * MIRROR_STRIKE_SHARE,
                        level.getGameTime() + MIRROR_STRIKE_DELAY));
            }
        }
        // die Pfeile des Raureifbogens (3.2.7): verlangsamen, jeder dritte Treffer friert ein
        if (source.getDirectEntity() != null && source.getDirectEntity().entityTags().contains(RimeBowItem.RIME_ARROW) && target.isAlive()) {
            FrostSpearItem.chill(level, target);
        }
        // Essenherz und Frostherz (3.2.7): wer den Träger im Nahkampf trifft, fängt Feuer oder erstarrt
        if (target instanceof Player wearer && source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker
                && attacker != wearer && attacker.isAlive()) {
            retaliate(level, wearer, attacker);
        }
        // die Taschenuhr (3.3.6): trifft den Träger ein Gegner, bleibt um ihn die Zeit stehen
        if (target instanceof ServerPlayer player && player.isAlive() && source.getEntity() instanceof LivingEntity attacker && attacker != player
                && WornAccessories.wears(player, Accessory.POCKET_WATCH)) {
            stopTime(level, player);
        }
    }

    /** Seit 3.3.6: So weit (Blöcke) bleibt um den Träger der Taschenuhr die Zeit stehen … */
    public static final double WATCH_RADIUS = 5.0;
    /** … so lange (Ticks: zwei Sekunden) … */
    public static final int WATCH_TICKS = 40;
    /** … und so lange (Ticks: eine halbe Minute) braucht die Uhr danach, bis sie wieder aufgezogen ist. */
    public static final int WATCH_PAUSE = 600;
    private static final int WATCH_GOLD = 0xF0C860;

    /** Wann die Taschenuhr wieder aufgezogen ist (Ticks des Servers). */
    private static final Map<UUID, Integer> WATCH_READY = new HashMap<>();

    /**
     * Die Taschenuhr (3.3.6): Alle Feinde ringsum ({@link #WATCH_RADIUS}) werden {@link #WATCH_TICKS} lang fast reglos (Langsamkeit V –
     * Wächter, Endgegner und Bosse nur Langsamkeit II), ein Ring aus Goldstaub zeigt, wie weit es reicht. Dann ruht die Uhr. {@code true},
     * wenn die Zeit stehen blieb.
     */
    public static boolean stopTime(ServerLevel level, ServerPlayer player) {
        int now = level.getServer().getTickCount();
        Integer ready = WATCH_READY.get(player.getUUID());
        if (ready != null && now < ready) {
            return false;
        }
        WATCH_READY.put(player.getUUID(), now + WATCH_PAUSE);
        for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(WATCH_RADIUS),
                e -> e != player && e.isAlive() && e.distanceTo(player) <= WATCH_RADIUS
                        && (e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == player))) {
            foe.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, WATCH_TICKS,
                    guardian(foe) ? 1 : 4), player);
            level.sendParticles(new DustParticleOptions(WATCH_GOLD, 1.2f), foe.getX(), foe.getY(0.6), foe.getZ(), 10, 0.3, 0.5, 0.3, 0.01);
        }
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI * 2.0 / 32.0;
            level.sendParticles(new DustParticleOptions(WATCH_GOLD, 1.0f), player.getX() + Math.cos(a) * WATCH_RADIUS, player.getY() + 0.2,
                    player.getZ() + Math.sin(a) * WATCH_RADIUS, 1, 0.0, 0.05, 0.0, 0.0);
        }
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY(0.6), player.getZ(), 8, 0.4, 0.5, 0.4, 0.02);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), io.github.sirschrolli.kingdomsatwar.registry.ModSounds.HOUR_WARDEN_TIME_STOP.get(),
                SoundSource.PLAYERS, 0.8f, 1.4f);
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.pocket_watch.stop").withColor(WATCH_GOLD));
        if (WATCH_READY.size() > 256) {
            WATCH_READY.values().removeIf(at -> at < now);
        }
        return true;
    }

    /** Für die Spieltests: Die Taschenuhr ist (wieder) aufgezogen. */
    public static void windWatch(Player player) {
        WATCH_READY.remove(player.getUUID());
    }

    /** Das Essenherz setzt den Angreifer in Brand, das Frostherz lässt ihn erstarren. */
    static void retaliate(ServerLevel level, Player wearer, LivingEntity attacker) {
        if (WornAccessories.wears(wearer, Accessory.FORGE_HEART) && !attacker.fireImmune()) {
            attacker.igniteForTicks(RETALIATE_TICKS);
            level.sendParticles(ParticleTypes.FLAME, attacker.getX(), attacker.getY(0.5), attacker.getZ(), 10, 0.3, 0.4, 0.3, 0.03);
        }
        if (WornAccessories.wears(wearer, Accessory.FROST_HEART)) {
            attacker.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, RETALIATE_TICKS, 2,
                    false, true, true));
            attacker.setTicksFrozen(Math.max(attacker.getTicksFrozen(), attacker.getTicksRequiredToFreeze()));
            level.sendParticles(ParticleTypes.SNOWFLAKE, attacker.getX(), attacker.getY(0.6), attacker.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
        }
    }

    /** Seit 3.3.3: Unter so viel Leben (zwei Herzen) erwacht der Träger des Skarabäus-Amuletts neu … */
    public static final float SCARAB_THRESHOLD = 4.0f;
    /** … und so lange ruht der Skarabäus danach (Ticks: zwei Minuten). */
    public static final int SCARAB_PAUSE = 2400;
    /** Seit 3.3.5: So oft (Ticks) heilt das Myzelamulett, und so viel (ein halbes Herz). */
    public static final int MYCEL_TICKS = 40;
    public static final float MYCEL_HEAL = 1.0f;
    /** Die Wiedergeburt: so lange Regeneration II, so lange ein Schild aus Gold (Absorption I, zwei Herzen) – in Ticks. */
    public static final int SCARAB_REGENERATION = 100;
    public static final int SCARAB_ABSORPTION = 200;

    /** Wann der Skarabäus wieder wach ist (Ticks des Servers). */
    private static final Map<UUID, Integer> SCARAB_READY = new HashMap<>();

    /**
     * Das Skarabäus-Amulett (3.3.3): Der Skarabäus rollt die Sonne neu herauf – Regeneration II (5 s) und ein Schild aus Gold (zwei Herzen,
     * 10 s), goldener Sand wirbelt um den Träger. Danach ruht er zwei Minuten. {@code true}, wenn er erwacht ist.
     */
    public static boolean rebirth(ServerLevel level, ServerPlayer player) {
        int now = level.getServer().getTickCount();
        Integer ready = SCARAB_READY.get(player.getUUID());
        if (ready != null && now < ready) {
            return false;
        }
        SCARAB_READY.put(player.getUUID(), now + SCARAB_PAUSE);
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, SCARAB_REGENERATION, 1));
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.ABSORPTION, SCARAB_ABSORPTION, 0));
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()), player.getX(), player.getY(1.0),
                player.getZ(), 30, 0.6, 0.5, 0.6, 0.0);
        level.sendParticles(ParticleTypes.WAX_ON, player.getX(), player.getY(0.6), player.getZ(), 16, 0.5, 0.7, 0.5, 0.4);
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY(0.5), player.getZ(), 8, 0.3, 0.6, 0.3, 0.05);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9f, 1.5f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 1.0f, 0.7f);
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.scarab_amulet.rebirth").withColor(0xF2C14A));
        if (SCARAB_READY.size() > 256) {
            SCARAB_READY.values().removeIf(at -> at < now);
        }
        return true;
    }

    /** Für die Spieltests: Der Skarabäus ist (wieder) wach. */
    public static void wakeScarab(Player player) {
        SCARAB_READY.remove(player.getUUID());
    }

    /**
     * Das Skarabäus-Amulett (3.3.3): Blindheit legt sich nicht über die Augen seines Trägers – Sand, Rauch und Flüche nicht; nur was ein
     * Wächter, Endgegner oder Boss wirkt, wirkt weiter.
     */
    @SubscribeEvent
    static void onEffect(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().is(net.minecraft.world.effect.MobEffects.BLINDNESS) && event.getEntity() instanceof Player player
                && (event.getEffectSource() == null || !guardian(event.getEffectSource())) && WornAccessories.wears(player, Accessory.SCARAB_AMULET)) {
            event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
        // der Ring der Weberin (3.3.4): Gift wirkt nicht – nur das eines Wächters, Endgegners oder Bosses
        if (event.getEffectInstance().is(net.minecraft.world.effect.MobEffects.POISON) && event.getEntity() instanceof Player player
                && (event.getEffectSource() == null || !guardian(event.getEffectSource())) && WornAccessories.wears(player, Accessory.WEAVER_RING)) {
            event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
        // das Myzelamulett (3.3.5): Übelkeit wirkt nicht – nur die eines Wächters, Endgegners oder Bosses
        if (event.getEffectInstance().is(net.minecraft.world.effect.MobEffects.NAUSEA) && event.getEntity() instanceof Player player
                && (event.getEffectSource() == null || !guardian(event.getEffectSource())) && WornAccessories.wears(player, Accessory.MYCEL_AMULET)) {
            event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Heilt das Myzelamulett diesen Spieler gerade (er steht auf Erde, Moos, Myzel oder Gras)? */
    public static boolean rooted(Player player) {
        if (!player.onGround() || !WornAccessories.wears(player, Accessory.MYCEL_AMULET)) {
            return false;
        }
        net.minecraft.world.level.block.state.BlockState ground = player.level().getBlockState(player.getBlockPosBelowThatAffectsMyMovement());
        return ground.is(net.minecraft.tags.BlockTags.DIRT) || ground.is(net.minecraft.world.level.block.Blocks.MOSS_BLOCK)
                || ground.is(net.minecraft.world.level.block.Blocks.MYCELIUM) || ground.is(net.minecraft.world.level.block.Blocks.PALE_MOSS_BLOCK);
    }

    /** Die Grabsichel (3.2.7): Wen sie niederstreckt, dessen Seele fängt sie. */
    @SubscribeEvent
    static void onKill(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        DamageSource source = event.getSource();
        if (event.isCanceled() || !(dead.level() instanceof ServerLevel level) || !(source.getEntity() instanceof LivingEntity reaper)
                || source.getDirectEntity() != reaper || !(dead instanceof net.minecraft.world.entity.monster.Enemy || dead instanceof Player)) {
            return;
        }
        ItemStack sickle = reaper.getMainHandItem();
        if (sickle.is(DungeonSpoils.GRAVE_SICKLE.get())) {
            GraveSickleItem.harvest(level, sickle, dead, reaper);
        }
    }

    /** Der Glutkernhammer (3.2.7): ein kritischer Treffer (ein Sprungschlag) lässt die Glutwelle laufen. */
    @SubscribeEvent
    static void onCriticalHit(net.neoforged.neoforge.event.entity.player.CriticalHitEvent event) {
        if (event.isCriticalHit() && event.getEntity() instanceof ServerPlayer player && player.getMainHandItem().is(DungeonSpoils.EMBER_HAMMER.get())) {
            EmberHammerItem.slam(player);
        }
    }

    /** Der Ring der Spiegelbilder: manchmal tritt das Spiegelbild des Spielers hervor und kämpft für ihn. */
    static void mirrorAlly(ServerLevel level, ServerPlayer player, LivingEntity attacker) {
        long now = level.getGameTime();
        if (now < RING_READY.getOrDefault(player.getUUID(), Long.MIN_VALUE) || player.getRandom().nextFloat() >= MIRROR_RING_CHANCE) {
            return;
        }
        MirrorImageEntity image = ModEntities.MIRROR_IMAGE.get().create(level, EntitySpawnReason.EVENT);
        if (image == null) {
            return;
        }
        RING_READY.put(player.getUUID(), now + MIRROR_RING_PAUSE);
        image.mirror(player, player.getMainHandItem(), -1);
        // neben den Spieler, wo Platz ist (sonst an seine Stelle)
        Vec3 side = Vec3.directionFromRotation(0.0f, player.getYRot() + 90.0f).scale(1.3);
        boolean placed = false;
        for (Vec3 at : new Vec3[] {player.position().add(side), player.position().subtract(side)}) {
            image.snapTo(at.x, player.getY(), at.z, player.getYRot(), 0.0f);
            if (level.noCollision(image)) {
                placed = true;
                break;
            }
        }
        if (!placed) {
            image.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0f);
        }
        image.makeAlly(MIRROR_ALLY_TICKS, attacker);
        level.addFreshEntity(image);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), image.getX(), image.getY(1.0), image.getZ(),
                24, 0.3, 0.6, 0.3, 0.05);
        level.sendParticles(ParticleTypes.END_ROD, image.getX(), image.getY(0.5), image.getZ(), 10, 0.3, 0.6, 0.3, 0.03);
        level.playSound(null, image.getX(), image.getY(), image.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 1.2f);
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.mirror_ring.ally").withColor(0xC9C2F2));
    }

    // =====================================================================================
    // Tod: Grabesruhe, Schlüssel und Trophäen
    // =====================================================================================

    /** Grabesruhe (außerhalb der Dungeons – dort rechnet DungeonLoot ab): Was sie trägt, bleibt beim Spieler. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()
                || DungeonWorlds.isRealm(player.level()) || !(player.level() instanceof ServerLevel level) || WornAccessories.keepsOnDeath(level)) {
            return;
        }
        Inventory inventory = player.getInventory();
        List<DungeonLoot.Slot> kept = new ArrayList<>(player.getData(ModAttachments.GRAVE_KEEP));
        for (int k = 0; k < inventory.getContainerSize(); k++) {
            ItemStack stack = inventory.getItem(k);
            if (!stack.isEmpty() && graveRest(stack)) {
                kept.add(new DungeonLoot.Slot(k, stack));
                inventory.setItem(k, ItemStack.EMPTY);
            }
        }
        if (!kept.isEmpty()) {
            player.setData(ModAttachments.GRAVE_KEEP, kept);
        }
    }

    /** Nach dem Tod: Was Grabesruhe trägt, ist wieder im Gepäck. */
    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.isEndConquered()) {
            return;
        }
        List<DungeonLoot.Slot> kept = player.getData(ModAttachments.GRAVE_KEEP);
        if (kept.isEmpty()) {
            return;
        }
        player.setData(ModAttachments.GRAVE_KEEP, List.of());
        Inventory inventory = player.getInventory();
        for (DungeonLoot.Slot slot : kept) {
            ItemStack stack = slot.stack().copy();
            if (slot.slot() >= 0 && slot.slot() < inventory.getContainerSize() && inventory.getItem(slot.slot()).isEmpty()) {
                inventory.setItem(slot.slot(), stack);
            } else if (!inventory.add(stack)) {
                player.spawnAtLocation(player.level(), stack);
            }
        }
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.grave_rest.kept", kept.size()).withStyle(ChatFormatting.DARK_AQUA));
    }

    /** Die Wächter der Dungeons lassen einen Gewölbeschlüssel fallen, die Endgegner dazu ihre Trophäe (nur, wenn ein Spieler sie besiegte). */
    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || !DungeonWorlds.isRealm(level) || !dead.entityTags().contains(DungeonFurnisher.BOSS_TAG)
                || !(dead.getKillCredit() instanceof Player)) {
            return;
        }
        drop(event, level, dead, new ItemStack(DungeonSpoils.VAULT_KEY.get()));
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(level.getServer()).at(dead);
        if (dungeon != null && DungeonWorlds.floorOf(dead) >= dungeon.plan().floors - 1) {
            var trophy = trophyOf(dead.getType());
            if (trophy != null) {
                drop(event, level, dead, new ItemStack(trophy));
            }
        }
    }

    private static void drop(LivingDropsEvent event, ServerLevel level, LivingEntity dead, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, dead.getX(), dead.getY() + 0.5, dead.getZ(), stack);
        item.setDefaultPickUpDelay();
        event.getDrops().add(item);
    }

    /** Die Trophäe dieses Endgegners (oder null). */
    public static @Nullable Block trophyOf(EntityType<?> type) {
        for (var trophy : DungeonSpoils.trophies()) {
            if (trophy.get().boss() == type) {
                return trophy.get();
            }
        }
        return null;
    }

    // =====================================================================================
    // Der Takt: Fallen zeigen, den Talisman sprechen lassen, Spiegelschläge
    // =====================================================================================

    private record Reveal(long until, double radius) {}

    private static final Map<UUID, Reveal> REVEAL = new HashMap<>();
    /** Wem der Talisman der Wahrheit was schon verraten hat (Dungeon und Fluch). */
    private static final Map<UUID, String> TOLD = new HashMap<>();

    /** Das Seelenglöckchen: Die Fallen um den Spieler leuchten eine Weile auf. */
    public static void reveal(ServerPlayer player, int ticks, double radius) {
        REVEAL.put(player.getUUID(), new Reveal(player.level().getGameTime() + ticks, radius));
    }

    /** Beim Verlassen eines Dungeons: Der Talisman darf beim nächsten wieder sprechen. */
    public static void forget(Player player) {
        TOLD.remove(player.getUUID());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        echoes(server);
        if (server.getTickCount() % 10 != 0) {
            return;
        }
        // Frostherz und Tiefenperle (3.2.7) wirken überall
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()) {
                continue;
            }
            if (player.getTicksFrozen() > 0 && WornAccessories.wears(player, Accessory.FROST_HEART)) {
                player.setTicksFrozen(0);
            }
            if (player.isInWater() && WornAccessories.wears(player, Accessory.ABYSS_PEARL)) {
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.CONDUIT_POWER, 60, 0,
                        true, false, true));
            }
            // das Myzelamulett (3.3.5): auf Erde, Moos, Myzel oder Gras alle zwei Sekunden ein halbes Herz
            if (server.getTickCount() % MYCEL_TICKS == 0 && player.getHealth() < player.getMaxHealth() && rooted(player)) {
                player.heal(MYCEL_HEAL);
            }
        }
        DungeonWorlds worlds = null;
        java.util.Set<ServerLevel> seen = new java.util.HashSet<>();
        for (DungeonTheme theme : DungeonTheme.values()) {
            ServerLevel realm = DungeonWorlds.realm(server, theme);
            // (auf dem Testserver vertritt eine Welt alle vier – sie zählt nur einmal)
            if (realm == null || !seen.add(realm) || realm.players().isEmpty()) {
                continue;
            }
            if (worlds == null) {
                worlds = DungeonWorlds.of(server);
            }
            long now = realm.getGameTime();
            for (ServerPlayer player : realm.players()) {
                DungeonWorlds.Dungeon dungeon = worlds.at(player);
                if (dungeon == null || player.isSpectator()) {
                    continue;
                }
                double radius = WornAccessories.wears(player, Accessory.TRAP_FINDER_AMULET) ? AMULET_RADIUS : 0.0;
                Reveal reveal = REVEAL.get(player.getUUID());
                if (reveal != null && reveal.until() >= now) {
                    radius = Math.max(radius, reveal.radius());
                }
                if (radius > 0.0) {
                    List<DungeonTraps.Mark> marks = new java.util.ArrayList<>(DungeonTraps.trapsNear(dungeon, player, radius));
                    // seit 3.2.10: Trügerische Zeichen – das Amulett zeigt auch Fallen, die es nicht gibt
                    if (dungeon.has(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane.DECEPTIVE_SIGNS) && !player.isCreative()) {
                        marks.addAll(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonCurses.fakeTraps(dungeon, player, radius));
                    }
                    for (DungeonTraps.Mark mark : marks) {
                        realm.sendParticles(player, new DustParticleOptions(mark.color(), 1.1f), true, false, mark.at().x, mark.at().y,
                                mark.at().z, 2, 0.22, 0.04, 0.22, 0.0);
                    }
                }
                if (server.getTickCount() % 20 == 0 && truth(player)) {
                    tell(player, dungeon);
                }
            }
        }
        REVEAL.values().removeIf(r -> r.until() < server.overworld().getGameTime() - 20);
    }

    /** Der Talisman der Wahrheit verrät die Flüche und Segen des Dungeons (einmal je Besuch; seit 3.2.8 auch Manuels). */
    private static void tell(ServerPlayer player, DungeonWorlds.Dungeon dungeon) {
        List<DungeonBane> banes = dungeon.banes();
        String key = dungeon.index() + ":" + (banes.isEmpty() ? "-" : DungeonBane.ids(banes));
        if (key.equals(TOLD.get(player.getUUID()))) {
            return;
        }
        TOLD.put(player.getUUID(), key);
        if (banes.isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.truth_talisman.none").withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            boolean anyCurse = false;
            for (DungeonBane bane : banes) {
                player.sendSystemMessage(Component.translatable("message.kingdomsatwar.truth_talisman.reveal", bane.title())
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
                player.sendSystemMessage(bane.description().copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                anyCurse |= bane.curse();
            }
            if (anyCurse) {
                player.sendSystemMessage(Component.translatable("message.kingdomsatwar.truth_talisman.weakened").withStyle(ChatFormatting.DARK_AQUA));
            }
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 0.7f);
    }

    /** Die fälligen Spiegelschläge. */
    private static void echoes(MinecraftServer server) {
        if (ECHOES.isEmpty()) {
            return;
        }
        Iterator<Echo> it = ECHOES.iterator();
        List<Echo> due = new ArrayList<>();
        while (it.hasNext()) {
            Echo echo = it.next();
            ServerLevel level = server.getLevel(echo.level());
            if (level == null || level.getGameTime() >= echo.at()) {
                it.remove();
                if (level != null) {
                    due.add(echo);
                }
            }
        }
        for (Echo echo : due) {
            ServerLevel level = server.getLevel(echo.level());
            ServerPlayer player = server.getPlayerList().getPlayer(echo.player());
            if (level == null || player == null || !(level.getEntity(echo.target()) instanceof LivingEntity target) || !target.isAlive()) {
                continue;
            }
            echoing = true;
            try {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), target.getX(), target.getY(0.6),
                        target.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.6), target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
                level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.5f);
                target.hurtServer(level, player.damageSources().playerAttack(player), echo.amount());
            } finally {
                echoing = false;
            }
        }
        if (ECHOES.size() > 256) {
            ECHOES.clear();
        }
    }
}
