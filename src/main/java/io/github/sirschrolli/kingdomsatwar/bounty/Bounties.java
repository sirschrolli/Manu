package io.github.sirschrolli.kingdomsatwar.bounty;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.trade.Caravan;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Gesuchte Banditen (seit 2.3.2): Steckbriefe, Verstecke und Kopfgeld.
 *
 * <ul>
 *   <li>An einer <b>Steckbrieftafel</b> hängen je Gegend (1024 × 1024 Blöcke) und Woche drei Steckbriefe: ein Hauptmann, sein Lager
 *       350 bis 1100 Blöcke entfernt im Freien, das Kopfgeld (18 Bronze und je 40 Blöcke eine mehr). Wer einen nimmt, dem gehört die
 *       Jagd – der Steckbrief ist danach vergeben.</li>
 *   <li>Überfallen Banditen eine <b>Karawane</b>, gibt es einen Steckbrief für ihre Bande: Ihr Lager liegt am Weg, und mit dem Kopfgeld
 *       kommt die erbeutete Hälfte zurück.</li>
 *   <li>Das <b>Versteck</b> entsteht, wenn jemand in die Nähe kommt (siehe {@link Hideout}): der Hauptmann und zwei bis vier seiner
 *       Leute, die beim Feuer bleiben.</li>
 *   <li>Wer den Hauptmann besiegt, nimmt seinen <b>Siegelring</b>; an einer Steckbrieftafel gibt es dafür das Kopfgeld (und die Beute),
 *       ein wenig Ansehen – einmal je Bande.</li>
 * </ul>
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Bounties {
    /**
     * So nah (Blöcke, waagrecht) muss jemand dem Lager kommen, damit es entsteht – sobald dort die Welt läuft (weit genug, dass man es
     * nicht entstehen sieht).
     */
    public static final int APPROACH = 160;
    /** So weit (Blöcke) halten sich die Banditen um ihr Feuer. */
    static final int HOME = 12;
    /** So viele Steckbriefe hängen an einer Tafel. */
    public static final int OFFERS = 3;
    /** So groß ist eine Gegend der Tafeln (Blöcke). */
    public static final int REGION = 1024;
    /** So weit liegen die Lager der Tafel-Steckbriefe von der Mitte der Gegend. */
    static final int MIN_CAMP = 350;
    static final int MAX_CAMP = 1100;

    /** Die gefundenen Lagerplätze der Steckbriefe (je Welt; ein Platz hängt nur vom Weltgenerator ab). */
    private static final Map<ServerLevel, Map<String, Optional<BlockPos>>> CAMPS = new WeakHashMap<>();
    /** Wie oft der Hauptmann eines stehenden Lagers nicht da war, obwohl jemand in der Nähe ist (je Bande). */
    private static final Map<Integer, Integer> MISSING = new HashMap<>();
    /** So weit (Blöcke) bleiben die Lager von Dörfern (von der Mitte, wo eins stehen könnte). */
    static final int VILLAGE_DISTANCE = 300;
    /** So lange (Tage) bleiben ausgezahlte Banden noch gespeichert. */
    static final long FORGET_DAYS = 56;

    private Bounties() {}

    /** Das Kopfgeld (Bronze) für ein Lager so weit weg: 18 und je 40 Blöcke eine mehr. */
    public static int reward(double distance) {
        return 18 + (int) (Math.max(0.0, distance) / 40.0);
    }

    public static long day(Level level) {
        return Math.floorDiv(level.getOverworldClockTime(), 24000L);
    }

    // =====================================================================================
    // Die Steckbriefe der Tafeln
    // =====================================================================================

    /**
     * Ein Steckbrief an der Tafel: wer, wo (Lager), wie viel – und wie es um ihn steht ({@code state}: −1 noch zu haben, sonst der
     * Stand der Bande, die ihn genommen hat).
     */
    public record Offer(String key, String first, int epithet, int face, BlockPos camp, int reward, int state) {}

    /**
     * Die Steckbriefe an einer Tafel bei {@code board} (je Gegend und Woche dieselben, an jeder Tafel der Gegend). Ein vergebener zeigt,
     * was auf dem Steckbrief seiner Bande steht.
     */
    public static List<Offer> offers(ServerLevel level, BlockPos board) {
        int rx = Math.floorDiv(board.getX(), REGION);
        int rz = Math.floorDiv(board.getZ(), REGION);
        long week = Math.floorDiv(day(level), 7L);
        Gangs gangs = Gangs.of(level.getServer());
        long seed = level.getServer().overworld().getSeed();
        BlockPos origin = new BlockPos(rx * REGION + REGION / 2, 64, rz * REGION + REGION / 2);
        List<Offer> list = new ArrayList<>();
        List<BlockPos> planned = new ArrayList<>();
        Map<String, Optional<BlockPos>> camps = CAMPS.computeIfAbsent(level, l -> new HashMap<>());
        List<BlockPos> villages = new ArrayList<>();
        for (int i = 0; i < OFFERS; i++) {
            String key = rx + ":" + rz + ":" + week + ":" + i;
            RandomSource random = RandomSource.create(seed ^ rx * 341873128712L ^ rz * 132897987541L ^ week * 9876543211L ^ i * 7919L);
            String first = BanditNames.first(random);
            int epithet = BanditNames.epithet(random);
            int face = random.nextInt(BanditEntity.VARIANTS);
            if (villages.isEmpty() && !camps.containsKey(key)) {
                villages.addAll(VillageLocator.candidates(level, origin, MAX_CAMP + VILLAGE_DISTANCE + 200));
            }
            Optional<BlockPos> camp = camps.computeIfAbsent(key, k -> Optional.ofNullable(findCamp(level, origin, random, MIN_CAMP, MAX_CAMP, planned,
                    villages)));
            camp.ifPresent(planned::add);
            Gang gang = null;
            if (gangs.taken(key)) {
                for (Gang g : gangs.all()) {
                    if (g.offer().filter(key::equals).isPresent()) {
                        gang = g;
                    }
                }
                if (gang == null) {
                    // längst ausgezahlt und vergessen
                    if (camp.isPresent()) {
                        list.add(new Offer(key, first, epithet, face, camp.get(), reward(Math.sqrt(camp.get().distSqr(origin))), Gang.CLOSED));
                    }
                    continue;
                }
                list.add(new Offer(key, gang.first(), gang.epithet(), gang.face(), gang.camp(), gang.reward(), gang.state()));
                continue;
            }
            if (camp.isPresent()) {
                list.add(new Offer(key, first, epithet, face, camp.get(), reward(Math.sqrt(camp.get().distSqr(origin))), -1));
            }
        }
        return list;
    }

    /**
     * Ein Platz für ein Lager, {@code min} bis {@code max} Blöcke von {@code origin}: auf offenem Land über dem Meeresspiegel, nicht am
     * Ufer, nicht steil, mindestens 200 Blöcke von den Plätzen in {@code avoid} und {@link #VILLAGE_DISTANCE} von den möglichen Dörfern
     * in {@code villages} – ohne dass ein Chunk erzeugt werden muss (der Weltgenerator weiß es). {@code null}, wenn sich keiner findet.
     */
    public static @Nullable BlockPos findCamp(ServerLevel level, BlockPos origin, RandomSource random, int min, int max, List<BlockPos> avoid,
            List<BlockPos> villages) {
        for (int attempt = 0; attempt < 24; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = min + random.nextDouble() * (max - min);
            int x = origin.getX() + (int) Math.round(Math.cos(angle) * distance);
            int z = origin.getZ() + (int) Math.round(Math.sin(angle) * distance);
            if (!away(x, z, avoid, 200) || !away(x, z, villages, VILLAGE_DISTANCE)) {
                continue;
            }
            BlockPos camp = landAt(level, x, z);
            if (camp != null) {
                return camp;
            }
        }
        return null;
    }

    /** Liegt ({@code x}, {@code z}) waagrecht mindestens {@code distance} Blöcke von allen {@code places}? */
    private static boolean away(int x, int z, List<BlockPos> places, int distance) {
        for (BlockPos place : places) {
            double dx = place.getX() - x;
            double dz = place.getZ() - z;
            if (dx * dx + dz * dz < (double) distance * distance) {
                return false;
            }
        }
        return true;
    }

    /** Taugt ({@code x}, {@code z}) für ein Lager? Dann der Platz (Höhe nach dem Weltgenerator), sonst {@code null}. */
    public static @Nullable BlockPos landAt(ServerLevel level, int x, int z) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        int sea = level.getSeaLevel();
        int y;
        try {
            y = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
        } catch (RuntimeException e) {
            return null;
        }
        if (y <= sea + 1) {
            return null;
        }
        Holder<Biome> biome = level.getUncachedNoiseBiome(x >> 2, y >> 2, z >> 2);
        // nicht am Wasser, nicht auf Gipfeln, nicht im Dschungel, im dunklen Wald oder im Sumpf (dort fände die Bande keinen Platz)
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_JUNGLE)
                || biome.is(Biomes.FROZEN_PEAKS) || biome.is(Biomes.JAGGED_PEAKS) || biome.is(Biomes.STONY_PEAKS) || biome.is(Biomes.SNOWY_SLOPES)
                || biome.is(Biomes.DARK_FOREST) || biome.is(Biomes.PALE_GARDEN) || biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP)
                || biome.is(Biomes.MUSHROOM_FIELDS)) {
            return null;
        }
        for (int[] d : new int[][] {{7, 0}, {-7, 0}, {0, 7}, {0, -7}}) {
            int h;
            try {
                h = generator.getBaseHeight(x + d[0], z + d[1], Heightmap.Types.WORLD_SURFACE_WG, level, random);
            } catch (RuntimeException e) {
                return null;
            }
            if (Math.abs(h - y) > 4 || h <= sea) {
                return null;
            }
        }
        return new BlockPos(x, y, z);
    }

    /** Nimmt den Steckbrief {@code index} von der Tafel bei {@code board}: Die Jagd beginnt. {@code false} (mit Meldung), wenn nicht. */
    public static boolean take(ServerPlayer player, BlockPos board, int index) {
        ServerLevel level = player.level();
        List<Offer> offers = offers(level, board);
        if (index < 0 || index >= offers.size()) {
            return false;
        }
        Offer offer = offers.get(index);
        Gangs gangs = Gangs.of(level.getServer());
        if (offer.state() >= 0 || gangs.taken(offer.key())) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.bounty.taken").withStyle(ChatFormatting.GOLD));
            return false;
        }
        Gang gang = new Gang(gangs.nextId(), offer.first(), offer.epithet(), offer.face(), offer.camp(), offer.reward(), 0, day(level),
                Gang.WAITING, Optional.empty(), Optional.of(offer.key()), Optional.empty());
        gangs.prune(day(level) - FORGET_DAYS);
        gangs.put(gang);
        gangs.take(offer.key());
        gangs.save(level.getServer());
        player.getInventory().placeItemBackInInventory(poster(gang), net.minecraft.util.Prediction.SERVER_ONLY);
        level.playSound(null, board, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0f, 0.8f);
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.bounty.took", gang.name(), Coins.format(gang.reward()),
                direction(board, gang.camp())).withStyle(ChatFormatting.GOLD));
        Achievements.grant(player, "kingdoms/wanted");
        return true;
    }

    /** Der Steckbrief einer Bande. */
    public static ItemStack poster(Gang gang) {
        ItemStack poster = new ItemStack(Bounty.WANTED_POSTER.get());
        poster.set(Bounty.WANTED.get(), Wanted.of(gang));
        return poster;
    }

    /** „etwa 640 Blöcke nordöstlich“ – wo ein Ort von {@code from} aus liegt. */
    public static Component direction(BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz) / 10.0) * 10;
        // 0 = Norden, im Uhrzeigersinn in Achteln
        int octant = Math.floorMod((int) Math.round(Math.atan2(dx, -dz) / (Math.PI / 4.0)), 8);
        return Component.translatable("bounty.kingdomsatwar.direction", distance, Component.translatable("bounty.kingdomsatwar.compass." + octant));
    }

    // =====================================================================================
    // Eine überfallene Karawane
    // =====================================================================================

    /**
     * Banditen haben die Karawane des Tischs bei {@code table} überfallen: Ihre Bande wird gesucht – das Lager liegt am Weg zum Dorf (ein
     * Stück abseits), und wer sie aushebt, bekommt mit dem Kopfgeld die erbeutete Hälfte zurück. Gibt den Steckbrief.
     */
    public static ItemStack robbed(ServerLevel level, BlockPos table, Caravan.Trip trip) {
        long day = day(level);
        RandomSource random = RandomSource.create(level.getServer().overworld().getSeed() ^ table.asLong() * 31L ^ trip.start() * 1103515245L);
        Vec3 dir = new Vec3(trip.target().getX() - table.getX(), 0.0, trip.target().getZ() - table.getZ());
        double length = dir.length();
        dir = length < 1.0 ? new Vec3(1.0, 0.0, 0.0) : dir.scale(1.0 / length);
        BlockPos camp = null;
        List<BlockPos> villages = VillageLocator.candidates(level, table, (int) Math.min(1400.0, length) + VILLAGE_DISTANCE + 200);
        List<BlockPos> others = Gangs.of(level.getServer()).all().stream().map(Gang::camp).toList();
        for (int attempt = 0; attempt < 24 && camp == null; attempt++) {
            double along = Math.min(1200.0, length * (0.3 + 0.3 * random.nextDouble()));
            double aside = (40.0 + 100.0 * random.nextDouble()) * (random.nextBoolean() ? 1.0 : -1.0);
            int x = table.getX() + (int) Math.round(dir.x * along - dir.z * aside);
            int z = table.getZ() + (int) Math.round(dir.z * along + dir.x * aside);
            if (away(x, z, villages, VILLAGE_DISTANCE) && away(x, z, others, 150)) {
                camp = landAt(level, x, z);
            }
        }
        if (camp == null) {
            camp = findCamp(level, table, random, 250, 900, others, villages);
        }
        if (camp == null) {
            int x = table.getX() + (int) Math.round(dir.x * Math.min(600.0, length * 0.4));
            int z = table.getZ() + (int) Math.round(dir.z * Math.min(600.0, length * 0.4));
            camp = new BlockPos(x, level.getSeaLevel() + 4, z);
        }
        Gangs gangs = Gangs.of(level.getServer());
        int loot = Math.max(0, trip.revenue() - trip.payout());
        Gang gang = new Gang(gangs.nextId(), BanditNames.first(random), BanditNames.epithet(random), random.nextInt(BanditEntity.VARIANTS), camp,
                reward(Math.sqrt(camp.distSqr(table))), loot, day, Gang.WAITING, Optional.empty(), Optional.empty(), Optional.of(table));
        gangs.prune(day - FORGET_DAYS);
        gangs.put(gang);
        gangs.save(level.getServer());
        return poster(gang);
    }

    // =====================================================================================
    // Das Versteck entsteht
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 40L != 7L) {
            return;
        }
        Gangs gangs = Gangs.of(level.getServer());
        for (Gang gang : gangs.all()) {
            BlockPos camp = gang.camp();
            if (gang.state() == Gang.WAITING) {
                // erst, wenn rings um das Lager alles geladen ist (dort sucht die Bande ihren Platz)
                if (near(level, camp, APPROACH) && level.isPositionEntityTicking(camp)
                        && level.hasChunksAt(camp.getX() - 64, camp.getZ() - 64, camp.getX() + 64, camp.getZ() + 64)) {
                    materialize(level, gang);
                }
            } else if (gang.state() == Gang.CAMPED && gang.captain().isPresent()) {
                // der Hauptmann ist fort, ohne dass ihn jemand besiegt hat (friedlich, /kill …): Bald führt ein neuer die Bande
                if (near(level, camp, 48) && level.isPositionEntityTicking(camp) && level.getDifficulty() != Difficulty.PEACEFUL
                        && level.getEntity(gang.captain().get()) == null) {
                    if (MISSING.merge(gang.id(), 1, Integer::sum) >= 3) {
                        MISSING.remove(gang.id());
                        BanditCaptain captain = captain(level, gang, camp, RandomSource.create(level.getGameTime() ^ gang.id()));
                        if (captain != null) {
                            gangs.put(gang.withCamp(camp, captain.getUUID()));
                            gangs.save(level.getServer());
                        }
                    }
                } else {
                    MISSING.remove(gang.id());
                }
            }
        }
    }

    /** Ist jemand (kein Zuschauer) waagrecht näher als {@code radius} an {@code pos}? */
    private static boolean near(ServerLevel level, BlockPos pos, int radius) {
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - pos.getX();
            double dz = player.getZ() - pos.getZ();
            if (!player.isSpectator() && dx * dx + dz * dz < (double) radius * radius) {
                return true;
            }
        }
        return false;
    }

    /** Das Lager entsteht: das Versteck (wenn Platz ist), der Hauptmann und seine Leute. */
    public static void materialize(ServerLevel level, Gang gang) {
        long seed = level.getServer().overworld().getSeed() ^ gang.id() * 6364136223846793005L;
        BlockPos center = Hideout.build(level, gang.camp(), seed);
        RandomSource random = RandomSource.create(seed);
        BanditCaptain captain = captain(level, gang, center, random);
        if (captain == null) {
            return;
        }
        // seine Leute: am Feuer, neben den Zelten (zwei bis vier, darunter Bogenschützen)
        var difficulty = level.getCurrentDifficultyAt(center);
        int[][] spots = {{-1, -1}, {2, 1}, {-1, 2}, {1, 3}, {-2, 1}};
        int members = 2 + random.nextInt(3);
        for (int i = 0; i < members; i++) {
            boolean archer = i == 1 || i == 3;
            BanditEntity bandit = (archer ? ModEntities.BANDIT_ARCHER : ModEntities.BANDIT).get().create(level, EntitySpawnReason.EVENT);
            if (bandit == null) {
                continue;
            }
            bandit.snapTo(center.getX() + spots[i][0] + 0.5, center.getY(), center.getZ() + spots[i][1] + 0.5, random.nextFloat() * 360.0f, 0.0f);
            bandit.finalizeSpawn(level, difficulty, EntitySpawnReason.EVENT, null);
            bandit.joinGang(gang.id(), center, HOME);
            level.addFreshEntity(bandit);
        }
        Gangs gangs = Gangs.of(level.getServer());
        gangs.put(gang.withCamp(center, captain.getUUID()));
        gangs.save(level.getServer());
        KingdomsAtWar.LOGGER.info("[Kopfgeld] Lager der Bande {} ({}) bei {}", gang.id(), gang.first(), center);
    }

    /** Der Hauptmann einer Bande, neben ihrem Feuer bei {@code center} (mit Namen, Gesicht und Zuhause). */
    private static @Nullable BanditCaptain captain(ServerLevel level, Gang gang, BlockPos center, RandomSource random) {
        BanditCaptain captain = Bounty.BANDIT_CAPTAIN.get().create(level, EntitySpawnReason.EVENT);
        if (captain == null) {
            return null;
        }
        captain.snapTo(center.getX() + 1.5, center.getY(), center.getZ() + 1.5, random.nextFloat() * 360.0f, 0.0f);
        captain.finalizeSpawn(level, level.getCurrentDifficultyAt(center), EntitySpawnReason.EVENT, null);
        captain.setVariant(clampFace(gang.face()));
        captain.setCustomName(gang.name());
        captain.setCustomNameVisible(true);
        captain.joinGang(gang.id(), center, HOME);
        level.addFreshEntity(captain);
        return captain;
    }

    // =====================================================================================
    // Das Ende der Bande und das Kopfgeld
    // =====================================================================================

    /**
     * Seit 3.2.4: Der Hauptmann ist gefangen (gefesselt): Die Bande bekommt keinen neuen, und lebend ausgeliefert bringt er das Kopfgeld
     * (stirbt er doch noch, bringt es sein Ring).
     */
    static void captured(ServerLevel level, Gang gang) {
        if (gang.state() >= Gang.BROKEN) {
            return;
        }
        Gangs gangs = Gangs.of(level.getServer());
        gangs.put(gang.withState(Gang.CAPTURED));
        gangs.save(level.getServer());
    }

    /**
     * Seit 3.2.4: Der Hauptmann wird im Kerker ausgeliefert ({@code ransom}: oder gegen Lösegeld freigelassen) – die Sache ist erledigt,
     * die Steckbriefe der Bande im Inventar von {@code player} auch.
     */
    public static void settle(ServerPlayer player, Gang gang) {
        MinecraftServer server = player.level().getServer();
        Gangs gangs = Gangs.of(server);
        gangs.put(gang.withState(Gang.CLOSED));
        gangs.save(server);
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            Wanted poster = stack.is(Bounty.WANTED_POSTER.get()) ? stack.get(Bounty.WANTED.get()) : null;
            if (poster != null && poster.gang() == gang.id()) {
                stack.set(Bounty.WANTED.get(), poster.closed());
            }
        }
    }

    /** Der Hauptmann ist tot: Die Bande ist gesprengt, sein Ring bringt das Kopfgeld. */
    static void captainDied(ServerLevel level, BanditCaptain captain, Gang gang) {
        if (gang.state() >= Gang.BROKEN) {
            return;
        }
        Gangs gangs = Gangs.of(level.getServer());
        gangs.put(gang.withState(Gang.BROKEN));
        gangs.save(level.getServer());
    }

    /**
     * Gibt den Ring eines Hauptmanns ab ({@code ring} in der Hand des Spielers): das Kopfgeld und, nach einem Überfall, die Beute – einmal
     * je Bande. {@code false} (mit Meldung), wenn es nichts gibt.
     */
    public static boolean turnIn(ServerPlayer player, ItemStack ring) {
        Wanted wanted = ring.get(Bounty.WANTED.get());
        MinecraftServer server = player.level().getServer();
        Gangs gangs = Gangs.of(server);
        Gang gang = wanted == null ? null : gangs.get(wanted.gang());
        if (gang == null) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.bounty.unknown").withStyle(ChatFormatting.GOLD));
            return false;
        }
        if (gang.state() == Gang.CLOSED) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.bounty.paid", gang.name()).withStyle(ChatFormatting.GOLD));
            return false;
        }
        ring.shrink(1);
        pay(player, gang);
        return true;
    }

    /**
     * Das Kopfgeld für die Bande {@code gang} (und, nach einem Überfall, die Beute), ein wenig Ansehen; die Sache ist erledigt – für den
     * Ring an der Tafel und, seit 3.2.4, für den Hauptmann, der lebend im Kerker ausgeliefert wird.
     */
    public static void pay(ServerPlayer player, Gang gang) {
        settle(player, gang);
        Coins.give(player, gang.payout());
        Reputation.add(player, gang.loot() > 0 ? 6 : 4);
        if (gang.loot() > 0) {
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.bounty.reward_loot", gang.name(), Coins.format(gang.reward()),
                    Coins.format(gang.loot())).withStyle(ChatFormatting.GREEN));
            Achievements.grant(player, "kingdoms/avenged");
        } else {
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.bounty.reward", gang.name(), Coins.format(gang.reward()))
                    .withStyle(ChatFormatting.GREEN));
        }
        Achievements.grant(player, "kingdoms/bounty");
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.7f, 1.5f);
    }

    /** Wie es um die Bande eines Steckbriefs steht ({@link Gang#WAITING} …; −1: unbekannt). */
    public static int state(MinecraftServer server, Wanted wanted) {
        Gang gang = Gangs.of(server).get(wanted.gang());
        return gang == null ? -1 : gang.state();
    }

    /** Für Tests: die Lagerplätze vergessen. */
    public static void forgetCamps() {
        CAMPS.clear();
    }

    static int clampFace(int face) {
        return Mth.clamp(face, 0, BanditEntity.VARIANTS - 1);
    }
}
