package io.github.sirschrolli.kingdomsatwar.sky;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.network.BloodMoonPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import io.github.sirschrolli.kingdomsatwar.story.Moments;
import io.github.sirschrolli.kingdomsatwar.vampire.Vampirism;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Der Blutmond (seit 2.4.0): Manchmal geht der volle Mond blutrot auf – im Schnitt jeder dritte Vollmond (frühestens in der
 * zweiten Woche einer Welt), und angekündigt wird er am Abend vorher nicht, nur kurz vor Sonnenuntergang: „Der Mond geht heute
 * blutrot auf …“.
 *
 * <ul>
 *   <li>Vom Einbruch der Nacht bis zur Morgendämmerung färbt sich der Himmel rot, der Dunst auch, und der Mond glüht (siehe
 *       {@code BloodMoonSky}).</li>
 *   <li>Es kommen mehr Monster – um jeden Spieler herum, solange weniger als {@value #CROWD} in der Nähe sind –, und jedes, das in
 *       dieser Nacht erscheint, ist stärker: 40 % mehr Leben, ein Viertel mehr Schaden, es wittert weiter – und roter Dunst
 *       steigt von ihm auf.</li>
 *   <li>Niemand findet Schlaf; Vampire aber nährt der Blutmond (Stärke).</li>
 *   <li>Wer ein Monster des Blutmonds besiegt, findet manchmal ({@value #SHARD_CHANCE}) einen <b>Blutmondsplitter</b> – vier davon
 *       fassen ein Blutmondamulett.</li>
 *   <li>Wer die Nacht übersteht, dem gehört der Fortschritt „Blutmond“; wer in ihr 25 Monster besiegt, „Unter rotem Himmel“.</li>
 * </ul>
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class BloodMoon {
    /** Das Schlagwort der Monster, die der Blutmond gestärkt hat. */
    public static final String TAG = "kingdomsatwar.blood_moon";
    /** Von dieser Tageszeit (Einbruch der Nacht) … */
    public static final long RISE = 12600L;
    /** … bis zu dieser (Morgendämmerung) steht der Blutmond am Himmel. */
    public static final long SET = 23400L;
    /** Die Warnung kurz vor Sonnenuntergang. */
    static final long WARN = 11200L;
    /** Frühestens an diesem Tag (die erste Woche einer Welt bleibt ruhig). */
    public static final long FIRST_DAY = 8L;
    /**
     * So wahrscheinlich lässt ein Monster des Blutmonds einen Splitter fallen (wenn ein Spieler es besiegt): etwa eines von 67. Bis 1.0 war es
     * jedes zwanzigste, beim Spielen zu viel. Andere Quellen gibt es nicht.
     */
    public static final float SHARD_CHANCE = 0.015f;
    /** So viele Monster dürfen um einen Spieler sein, bis keine neuen mehr kommen. */
    static final int CROWD = 14;
    /** So viele Monster muss man in einer Blutmondnacht besiegen. */
    static final int HUNT = 25;

    static final Identifier HEALTH = KingdomsAtWar.id("blood_moon_health");
    static final Identifier DAMAGE = KingdomsAtWar.id("blood_moon_damage");
    static final Identifier RANGE = KingdomsAtWar.id("blood_moon_range");
    /** Der rote Dunst um die Monster des Blutmonds. */
    private static final DustParticleOptions HAZE = new DustParticleOptions(0xB3161C, 1.5f);

    /** Ein Blutmond, den jemand herbeigerufen hat ({@code /kaw blutmond}): an diesem Tag (−1: keiner). */
    private static long forcedDay = -1L;
    /** Für Tests: der Tag und die Tageszeit, die gelten sollen (−1: die der Welt). */
    public static long testClock = -1L;
    /** Für Tests: die Wahrscheinlichkeit eines Splitters (−1: {@link #SHARD_CHANCE}). */
    public static float testShardChance = -1.0f;
    private static boolean shining;
    private static long warned = -1L;
    /** Wer die Nacht miterlebt (und noch nicht gestorben ist). */
    private static final Set<UUID> WITNESSES = new HashSet<>();
    /** Wer in dieser Nacht wie viele Monster besiegt hat. */
    private static final Map<UUID, Integer> KILLS = new HashMap<>();

    private BloodMoon() {}

    // =====================================================================================
    // Wann
    // =====================================================================================

    /** Ist die Nacht des Tages {@code day} eine Blutmondnacht (Vollmond, jeder dritte im Schnitt, nicht in der ersten Woche)? */
    public static boolean scheduled(long seed, long day) {
        if (day < FIRST_DAY || Math.floorMod(day, 8L) != 0L) {
            return false;
        }
        long h = seed ^ (day / 8L) * 0x9E3779B97F4A7C15L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return Math.floorMod(h, 3L) == 0L;
    }

    /** Die Uhr der Oberwelt (Ticks seit Beginn), für Tests überschreibbar. */
    static long clock(Level level) {
        return testClock >= 0 ? testClock : level.getOverworldClockTime();
    }

    /** Steht der Mond (zur Tageszeit {@code clock}) am Himmel – zwischen Einbruch der Nacht und Morgendämmerung? */
    public static boolean night(long clock) {
        long t = Math.floorMod(clock, 24000L);
        return t >= RISE && t < SET;
    }

    /** Scheint gerade der Blutmond über dieser Welt (nur in der Oberwelt)? */
    public static boolean active(Level level) {
        if (!(level instanceof ServerLevel server) || level.dimension() != Level.OVERWORLD) {
            return false;
        }
        long clock = clock(level);
        long day = Math.floorDiv(clock, 24000L);
        return night(clock) && (day == forcedDay || scheduled(server.getSeed(), day));
    }

    /** Ruft den Blutmond herbei (in dieser Nacht – ist es Tag, in der kommenden) oder schickt ihn fort. */
    public static void force(ServerLevel level, boolean on) {
        long clock = clock(level);
        forcedDay = on ? Math.floorDiv(clock, 24000L) : -1L;
        if (!on && active(level)) {
            // ein geplanter Blutmond lässt sich nicht fortschicken – nur der herbeigerufene
            KingdomsAtWar.LOGGER.info("[Blutmond] Diese Nacht ist ohnehin eine Blutmondnacht");
        }
    }

    // =====================================================================================
    // Der Lauf der Nacht
    // =====================================================================================

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        forcedDay = -1L;
        shining = false;
        warned = -1L;
        WITNESSES.clear();
        KILLS.clear();
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 20L != 3L) {
            return;
        }
        boolean now = active(level);
        if (now != shining) {
            shining = now;
            for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
                ModNetwork.send(player, new BloodMoonPayload(now));
            }
            if (now) {
                rise(level);
            } else {
                set(level);
            }
        }
        long clock = clock(level);
        long day = Math.floorDiv(clock, 24000L);
        long t = Math.floorMod(clock, 24000L);
        if (t >= WARN && t < RISE && warned != day && (day == forcedDay || scheduled(level.getSeed(), day))) {
            warned = day;
            for (ServerPlayer player : level.players()) {
                io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("message.kingdomsatwar.blood_moon.warning").withStyle(ChatFormatting.DARK_RED));
            }
        }
        if (now && level.getGameTime() % 100L == 3L) {
            for (ServerPlayer player : level.players()) {
                if (Vampirism.isVampire(player)) {
                    // der Blutmond nährt die Vampire
                    player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 140, 0, true, false, true));
                }
                if (!player.isSpectator() && !player.isCreative()) {
                    crowd(level, player);
                }
            }
        }
    }

    /** Der Blutmond geht auf (seit 2.0 ohne Ansage): Wer jetzt in der Oberwelt ist, erlebt die Nacht mit. */
    static void rise(ServerLevel level) {
        WITNESSES.clear();
        KILLS.clear();
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator()) {
                WITNESSES.add(player.getUUID());
            }
            if (io.github.sirschrolli.kingdomsatwar.world.Tidings.told()) {
                player.connection.send(new ClientboundSetTitlesAnimationPacket(20, 70, 30));
                player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.kingdomsatwar.blood_moon")
                        .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
                player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.kingdomsatwar.blood_moon.subtitle")
                        .withStyle(ChatFormatting.RED)));
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAID_HORN, SoundSource.AMBIENT, 1.6f, 0.55f);
            }
            Moments.always(player, "blood_moon");
        }
        KingdomsAtWar.LOGGER.info("[Blutmond] Der Blutmond geht auf (Tag {})", Math.floorDiv(clock(level), 24000L));
    }

    /** Er geht unter: Wer die Nacht überstanden hat, dem gehört der Fortschritt. */
    static void set(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("message.kingdomsatwar.blood_moon.over").withStyle(ChatFormatting.GOLD));
            if (WITNESSES.contains(player.getUUID()) && player.isAlive()) {
                Achievements.grant(player, "adventure/blood_moon");
            }
        }
        WITNESSES.clear();
        KILLS.clear();
        if (forcedDay >= 0 && Math.floorDiv(clock(level), 24000L) >= forcedDay) {
            forcedDay = -1L;
        }
    }

    /**
     * Mehr Monster: Sind weniger als {@value #CROWD} um den Spieler, erscheinen 18 bis 36 Blöcke entfernt im Dunkeln bis zu zwei
     * weitere – von der Art, die dort auch sonst nachts umgeht (nicht auf friedlich und nicht, wenn keine Monster erscheinen sollen).
     */
    static void crowd(ServerLevel level, ServerPlayer player) {
        if (!level.isSpawningMonsters() || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        int near = level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(40.0, 20.0, 40.0)).size();
        if (near >= CROWD) {
            return;
        }
        RandomSource random = level.getRandom();
        int spawned = 0;
        for (int attempt = 0; attempt < 8 && spawned < 2; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = 18.0 + random.nextDouble() * 18.0;
            int x = (int) Math.floor(player.getX() + Math.cos(angle) * distance);
            int z = (int) Math.floor(player.getZ() + Math.sin(angle) * distance);
            if (!level.isLoaded(new BlockPos(x, 0, z))) {
                continue;
            }
            BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (Math.abs(pos.getY() - player.getY()) > 24 || level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 14.0, false) != null) {
                continue;
            }
            Optional<MobSpawnSettings.SpawnerData> data = net.neoforged.neoforge.event.EventHooks.getPotentialSpawns(level, MobCategory.MONSTER, pos,
                    level.getChunkSource().getGenerator().getMobsAt(level, level.structureManager(), MobCategory.MONSTER, pos))
                    .getRandom(random);
            if (data.isEmpty()) {
                continue;
            }
            EntityType<?> type = data.get().type();
            if (!SpawnPlacements.isSpawnPositionOk(type, level, pos) || !SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, pos, random)) {
                continue;
            }
            if (!(type.create(level, EntitySpawnReason.NATURAL) instanceof Mob mob)) {
                continue;
            }
            mob.snapTo(x + 0.5, pos.getY(), z + 0.5, random.nextFloat() * 360.0f, 0.0f);
            if (!level.noCollision(mob)) {
                mob.discard();
                continue;
            }
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.NATURAL, null);
            empower(mob);
            level.addFreshEntityWithPassengers(mob);
            spawned++;
        }
    }

    // =====================================================================================
    // Stärkere Monster, Splitter, Schlaflosigkeit
    // =====================================================================================

    /** Was in einer Blutmondnacht erscheint, ist stärker. */
    @SubscribeEvent
    static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        EntitySpawnReason reason = event.getSpawnType();
        if (!(mob instanceof Enemy) || !(event.getLevel().getLevel() instanceof ServerLevel level) || !active(level)) {
            return;
        }
        if (reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.REINFORCEMENT || reason == EntitySpawnReason.PATROL
                || reason == EntitySpawnReason.CHUNK_GENERATION) {
            empower(mob);
        }
    }

    /** Stärkt ein Monster: 40 % mehr Leben, ein Viertel mehr Schaden, es wittert die Hälfte weiter. */
    public static void empower(Mob mob) {
        if (mob.entityTags().contains(TAG)) {
            return;
        }
        mob.addTag(TAG);
        modify(mob.getAttribute(Attributes.MAX_HEALTH), HEALTH, 0.40);
        modify(mob.getAttribute(Attributes.ATTACK_DAMAGE), DAMAGE, 0.25);
        modify(mob.getAttribute(Attributes.FOLLOW_RANGE), RANGE, 0.50);
        mob.setHealth(mob.getMaxHealth());
    }

    private static void modify(AttributeInstance attribute, Identifier id, double amount) {
        if (attribute != null && !attribute.hasModifier(id)) {
            attribute.addPermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    /** Man sieht es ihm an: Von einem Monster des Blutmonds steigt dann und wann roter Dunst auf. */
    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || (mob.tickCount + mob.getId()) % 8 != 0 || !(mob.level() instanceof ServerLevel level)
                || !mob.entityTags().contains(TAG) || mob.isInvisible()) {
            return;
        }
        level.sendParticles(HAZE, mob.getX(), mob.getY() + mob.getBbHeight() * 0.55, mob.getZ(), 2, mob.getBbWidth() * 0.4,
                mob.getBbHeight() * 0.3, mob.getBbWidth() * 0.4, 0.0);
    }

    /** Ein Monster des Blutmonds lässt manchmal einen Splitter fallen – wenn ein Spieler es besiegt hat. */
    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !mob.entityTags().contains(TAG) || !(mob.level() instanceof ServerLevel level)
                || !(event.getSource().getEntity() instanceof Player)) {
            return;
        }
        if (level.getRandom().nextFloat() < (testShardChance >= 0.0f ? testShardChance : SHARD_CHANCE)) {
            event.getDrops().add(new ItemEntity(level, mob.getX(), mob.getY() + 0.5, mob.getZ(), new ItemStack(Sky.BLOOD_MOON_SHARD.get())));
        }
    }

    /** Wer in der Nacht stirbt, hat sie nicht überstanden; wer Monster besiegt, zählt mit. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !active(level)) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            WITNESSES.remove(player.getUUID());
            return;
        }
        if (event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer hunter) {
            int kills = KILLS.merge(hunter.getUUID(), 1, Integer::sum);
            if (kills >= HUNT) {
                Achievements.grant(hunter, "adventure/blood_moon_hunter");
            }
        }
    }

    /** Unter dem Blutmond findet niemand Schlaf. */
    @SubscribeEvent
    static void onSleep(CanPlayerSleepEvent event) {
        if (event.getProblem() == null && active(event.getLevel())) {
            event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
            event.getEntity().sendOverlayMessage(Component.translatable("message.kingdomsatwar.blood_moon.no_sleep").withStyle(ChatFormatting.RED));
        }
    }

    /**
     * Niemand heißt niemand (seit 3.2.1): Auch Dorfbewohner, Bürger und Soldaten legen sich unter dem Blutmond nicht hin, und wer
     * schon liegt, wenn er aufgeht, steht wieder auf. (Ihre Ziele fragen {@link #sleepless} vor dem Hinlegen; Vampire schlafen am
     * Tag und bleiben außen vor.)
     */
    @SubscribeEvent
    static void onKeepSleeping(net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent event) {
        net.minecraft.world.entity.LivingEntity entity = event.getEntity();
        if (!(entity instanceof Player) && !(entity instanceof io.github.sirschrolli.kingdomsatwar.entity.monster.VampireEntity)
                && sleepless(entity.level())) {
            event.setContinueSleeping(false);
        }
    }

    /** Darf sich hier gerade niemand schlafen legen? (Für die Ziele der Dorfbewohner, Bürger und Soldaten.) */
    public static boolean sleepless(Level level) {
        return active(level);
    }

    /** Wer sich anmeldet oder die Welt wechselt, sieht den Himmel, wie er ist. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ModNetwork.send(player, new BloodMoonPayload(active(player.level().getServer().overworld())));
        }
    }

    @SubscribeEvent
    static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ModNetwork.send(player, new BloodMoonPayload(active(player.level().getServer().overworld())));
        }
    }

    /** Für die Vorführung und Tests: wie viele Monster jemand in dieser Nacht besiegt hat. */
    public static int kills(Player player) {
        return KILLS.getOrDefault(player.getUUID(), 0);
    }

    /** Für Tests: alles zurück. */
    public static void reset() {
        forcedDay = -1L;
        testClock = -1L;
        testShardChance = -1.0f;
        shining = false;
        warned = -1L;
        WITNESSES.clear();
        KILLS.clear();
    }

}
