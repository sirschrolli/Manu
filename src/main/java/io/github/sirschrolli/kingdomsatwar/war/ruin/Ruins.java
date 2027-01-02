package io.github.sirschrolli.kingdomsatwar.war.ruin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Coronation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Material;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.RuinViewPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.registry.Uprooted;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.war.RealmVillages;
import io.github.sirschrolli.kingdomsatwar.war.TownLand;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillagePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import org.jspecify.annotations.Nullable;

/**
 * Geplünderte Dörfer und ihr Wiederaufbau (seit 2.0, Teil 10): Nach einer verlorenen Feldschlacht zieht der Sieger durch ein Dorf des Verlierers und zündet ein paar Häuser an – nur ein Dorf,
 * in dem noch nie ein Spieler war (niemand verliert etwas, das er gebaut hat). Wer hinkommt, findet Ruinen, Rauch und den Dorfältesten. Mit Holz, Stein und Brot (oder Münzen) bauen die
 * Zimmerleute die Häuser Stück für Stück wieder auf, genau wie sie waren, und die Familien kehren heim. Steht alles, feiert das Dorf seinen Helfer und macht ihm für immer bessere Preise.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Ruins {
    /** So weit (Blöcke) um eine Siedlung wird ein Dorf geplündert, und so nah an einer Siedlung nie. */
    private static final int REACH = 2600;
    private static final double APART = 260.0;
    /** So viele Häuser brennen. */
    private static final int LEAST = 2;
    private static final int MOST = 5;
    /** So nah muss jemand sein, damit sich im Dorf etwas tut. */
    private static final double SIGHT = 210.0;
    /** War hier schon einmal so lange (Ticks) ein Spieler, bleibt das Haus heil. */
    private static final long LIVED = 12_000L;
    /** So viele Dörfer merkt sich die Welt. */
    private static final int KEEPS = 24;
    /** So lange raucht es aus den Trümmern. */
    private static final long SMOKES = 4 * 24_000L;
    private static final double TALK = 9.0;
    /** Rabatt der Händler in einem Dorf, das man wieder aufgebaut hat (Prozent). */
    public static final int THANKS = 12;
    /** So lange (Ticks) feiert das Dorf. */
    private static final int FEAST = 240;

    public static final int GIVE = 0;
    public static final int PAY = 1;

    private static final Set<VillageBuilding> BURNS = EnumSet.of(VillageBuilding.HOUSE_SMALL, VillageBuilding.HOUSE, VillageBuilding.HOUSE_LARGE, VillageBuilding.BAKERY, VillageBuilding.BUTCHERY,
            VillageBuilding.TANNERY, VillageBuilding.BOWYER, VillageBuilding.HERB_HOUSE, VillageBuilding.SCRIPTORIUM, VillageBuilding.BARN, VillageBuilding.FARMSTEAD, VillageBuilding.SMITHY,
            VillageBuilding.MASONRY, VillageBuilding.SMOKEHOUSE);

    private Ruins() {}

    // =====================================================================================
    // Gespeichert
    // =====================================================================================

    /** Alle geplünderten Dörfer (an der Oberwelt). */
    public static final class Book {
        public static final Codec<Book> CODEC = RecordCodecBuilder.create(i -> i.group(
                Ruin.CODEC.listOf().optionalFieldOf("ruins", List.of()).forGetter(b -> List.copyOf(b.ruins)),
                Codec.LONG.optionalFieldOf("next", 0L).forGetter(b -> b.next)
        ).apply(i, Book::new));

        final List<Ruin> ruins = new ArrayList<>();
        long next;

        public Book() {}

        private Book(List<Ruin> ruins, long next) {
            this.ruins.addAll(ruins);
            this.next = next;
        }
    }

    private static Book book(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.RUINS);
    }

    static void save(ServerLevel level) {
        level.getServer().overworld().setData(ModAttachments.RUINS, book(level));
    }

    public static List<Ruin> all(ServerLevel level) {
        return List.copyOf(book(level).ruins);
    }

    /** Das geplünderte Dorf mit dieser Mitte. */
    public static @Nullable Ruin at(ServerLevel level, BlockPos center) {
        for (Ruin ruin : book(level).ruins) {
            if (ruin.center.equals(center)) {
                return ruin;
            }
        }
        return null;
    }

    private static UUID id(Ruin ruin) {
        return UUID.nameUUIDFromBytes(("ruin:" + ruin.center.asLong()).getBytes(StandardCharsets.UTF_8));
    }

    private static @Nullable Ruin of(ServerLevel level, DisplacedEntity who) {
        for (Ruin ruin : book(level).ruins) {
            if (id(ruin).equals(who.group())) {
                return ruin;
            }
        }
        return null;
    }

    private static long now(ServerLevel level) {
        return level.getServer().overworld().getOverworldClockTime();
    }

    // =====================================================================================
    // Der Überfall
    // =====================================================================================

    /** Eine Horde auf der Suche nach einem Dorf ({@code any}: auch eines, das schon jemand kennt – nur auf Befehl). */
    private record Raid(Realm victim, Realm foe, BlockPos from, boolean any, VillageLocator.Search search) {}

    private static final List<Raid> RAIDS = new ArrayList<>();
    /** Wo gerade gefeiert wird, und seit wie vielen Ticks. */
    private static final Map<BlockPos, Integer> PARTIES = new HashMap<>();

    /** Nach einer Schlacht: Der Sieger ({@code foe}) plündert ein Dorf des Verlierers ({@code victim}), wenn die letzte Plünderung eine Weile her ist. */
    public static void plunder(ServerLevel level, Realm victim, Realm foe) {
        Book book = book(level);
        List<ServerPlayer> players = level.getServer().overworld().players();
        if (now(level) < book.next || players.isEmpty() || book.ruins.stream().filter(r -> r.stage != Ruin.Stage.REBUILT).count() >= 3) {
            return;
        }
        ServerPlayer player = players.get(level.getRandom().nextInt(players.size()));
        Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
        boolean home = town != null && town.hasBanner() && town.dimension() == net.minecraft.world.level.Level.OVERWORLD;
        raid(level, victim, foe, home ? town.banner() : player.blockPosition(), false);
    }

    static void raid(ServerLevel level, Realm victim, Realm foe, BlockPos from, boolean any) {
        RAIDS.add(new Raid(victim, foe, from, any, new VillageLocator.Search(level, from, REACH)));
    }

    /** Ein Häppchen Suche je Tick. */
    private static void seek(ServerLevel level) {
        Raid raid = RAIDS.getFirst();
        if (!raid.search.step(1)) {
            return;
        }
        RAIDS.removeFirst();
        List<VillageLocator.Found> found = new ArrayList<>();
        List<RealmVillages.Pole> known = level.getServer().overworld().getData(ModAttachments.REALM_VILLAGES);
        for (VillageLocator.Found village : raid.search.found()) {
            BlockPos center = village.center();
            if (village.night() || at(level, center) != null || TownLand.at(level, center) != null || !raid.any && RealmMap.owner(level, center) != raid.victim
                    || !raid.any && known.stream().anyMatch(pole -> pole.center().equals(center))) {
                continue;
            }
            boolean near = false;
            for (Town town : Towns.of(level.getServer()).all()) {
                near |= town.hasBanner() && town.banner().distSqr(center) < APART * APART;
            }
            if (!near) {
                found.add(village);
            }
        }
        if (found.isEmpty()) {
            KingdomsAtWar.LOGGER.info("Kein Dorf zu plündern ({} im Land von {})", raid.search.found().size(), raid.victim.id());
            return;
        }
        found.sort(Comparator.comparingDouble(v -> v.center().distSqr(raid.from)));
        VillageLocator.Found village = found.get(raid.any ? 0 : level.getRandom().nextInt(Math.min(3, found.size())));
        strike(level, village, raid.any ? RealmMap.owner(level, village.center()) : raid.victim, raid.foe, raid.from, raid.any);
    }

    /** Dieses Dorf trifft es. */
    static Ruin strike(ServerLevel level, VillageLocator.Found village, Realm victim, Realm foe, BlockPos from, boolean any) {
        Book book = book(level);
        while (book.ruins.size() >= KEEPS) {
            Ruin oldest = book.ruins.stream().filter(r -> r.stage == Ruin.Stage.REBUILT).findFirst().orElse(book.ruins.getFirst());
            book.ruins.remove(oldest);
        }
        Ruin ruin = new Ruin(village.center(), village.name().isEmpty() ? "?" : village.name(), victim.id(), (foe == victim ? Realm.values()[(victim.ordinal() + 1) % Realm.values().length] : foe).id(),
                now(level));
        ruin.any = any;
        book.ruins.add(ruin);
        book.next = now(level) + 4 * 24_000L;
        save(level);
        KingdomsAtWar.LOGGER.info("{} plündert {} ({}) bei {}", ruin.foe, ruin.name, ruin.realm, ruin.center.toShortString());
        for (ServerPlayer player : level.getServer().overworld().players()) {
            if (player.blockPosition().distSqr(ruin.center) < 4000.0 * 4000.0) {
                io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("ruin.kingdomsatwar.struck", Realm.byId(ruin.foe).displayName(), Component.literal(ruin.name).withStyle(ChatFormatting.WHITE), victim.shortName(),
                        where(player.blockPosition(), ruin.center)).withStyle(ChatFormatting.RED));
            }
        }
        Refugees.flee(level, ruin);
        return ruin;
    }

    /** „1240 Blöcke nordöstlich (x, z)“. */
    public static Component where(BlockPos from, BlockPos to) {
        return Component.translatable("ruin.kingdomsatwar.where", Math.round(io.github.sirschrolli.kingdomsatwar.economy.town.TownLife.distance(from, to) / 10.0f) * 10,
                io.github.sirschrolli.kingdomsatwar.war.Reign.compass(to.getX() - from.getX(), to.getZ() - from.getZ()), to.getX(), to.getZ());
    }

    // =====================================================================================
    // Jeden Tick
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level != level.getServer().overworld() || !level.tickRateManager().runsNormally()) {
            return;
        }
        if (!RAIDS.isEmpty()) {
            seek(level);
        }
        Book book = book(level);
        if (book.ruins.isEmpty()) {
            return;
        }
        long time = level.getGameTime();
        for (Ruin ruin : List.copyOf(book.ruins)) {
            int own = Math.floorMod(ruin.center.hashCode(), 20);
            if (time % 20 == own && watched(level, ruin.center, SIGHT)) {
                look(level, ruin);
            }
            if (ruin.stage != Ruin.Stage.BURNT || !watched(level, ruin.center, SIGHT)) {
                continue;
            }
            if (time % 2 == 0) {
                Ruin.House site = ruin.site();
                if (site != null) {
                    build(level, ruin, site, 1 + ruin.hands / 2);
                }
            }
            if (time % 8 == own % 8) {
                smoke(level, ruin);
            }
        }
        for (Map.Entry<BlockPos, Integer> party : List.copyOf(PARTIES.entrySet())) {
            party(level, party.getKey(), party.getValue());
        }
    }

    private static boolean watched(ServerLevel level, BlockPos center, double far) {
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - center.getX();
            double dz = player.getZ() - center.getZ();
            if (dx * dx + dz * dz < far * far) {
                return true;
            }
        }
        return false;
    }

    private static boolean loaded(ServerLevel level, BoundingBox box) {
        for (int x = box.minX() - 2 >> 4; x <= box.maxX() + 2 >> 4; x++) {
            for (int z = box.minZ() - 2 >> 4; z <= box.maxZ() + 2 >> 4; z++) {
                if (!level.hasChunk(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Einmal in der Sekunde, wenn jemand in der Gegend ist. */
    static void look(ServerLevel level, Ruin ruin) {
        if (!ruin.laid && !lay(level, ruin)) {
            return;
        }
        boolean changed = false;
        List<KingdomVillagePiece> pieces = null;
        for (Ruin.House house : List.copyOf(ruin.houses)) {
            if (house.burnt || !loaded(level, house.box)) {
                continue;
            }
            if (!ruin.any && level.getChunk(house.middle()).getInhabitedTime() > LIVED) {
                ruin.houses.remove(house);                                                     // hier war schon jemand: Das rührt keiner an
                changed = true;
                continue;
            }
            if (pieces == null) {
                pieces = VillageLocator.pieces(level, ruin.center);
            }
            burn(level, ruin, house, others(pieces, house.box));
            changed = true;
        }
        if (ruin.houses.isEmpty()) {
            book(level).ruins.remove(ruin);
            save(level);
            return;
        }
        if (changed) {
            save(level);
        }
        if (ruin.stage == Ruin.Stage.MARKED) {
            return;
        }
        flee(level, ruin);
        elder(level, ruin);
        carpenters(level, ruin);
        if (ruin.stage == Ruin.Stage.BURNT && ruin.houses.stream().allMatch(Ruin.House::stands)) {
            finish(level, ruin);
        }
    }

    static List<BoundingBox> others(List<KingdomVillagePiece> pieces, BoundingBox but) {
        List<BoundingBox> out = new ArrayList<>();
        for (KingdomVillagePiece piece : pieces) {
            BoundingBox box = piece.house();
            if (box != null && !box.equals(but)) {
                out.add(box);
            }
        }
        return out;
    }

    /** Sucht die Häuser aus, die brennen. */
    private static boolean lay(ServerLevel level, Ruin ruin) {
        List<KingdomVillagePiece> pieces = VillageLocator.pieces(level, ruin.center);
        if (pieces.isEmpty()) {
            return false;
        }
        List<KingdomVillagePiece> homes = new ArrayList<>();
        for (KingdomVillagePiece piece : pieces) {
            if (piece.building() != null && BURNS.contains(piece.building()) && piece.house() != null && TownLand.at(level, piece.house().getCenter()) == null) {
                homes.add(piece);
            }
        }
        // die Häuser um den Platz trifft es eher als die Höfe draußen
        Random random = new Random(ruin.center.asLong() * 31L + 7L);
        Map<KingdomVillagePiece, Double> rank = new HashMap<>();
        for (KingdomVillagePiece piece : homes) {
            rank.put(piece, Math.sqrt(piece.house().getCenter().distSqr(ruin.center)) * (0.5 + random.nextDouble()));
        }
        homes.sort(Comparator.comparingDouble(rank::get));
        int count = Mth.clamp(Math.round(homes.size() * 0.45f), LEAST, MOST);
        for (int i = 0; i < Math.min(count, homes.size()); i++) {
            ruin.houses.add(new Ruin.House(homes.get(i).house(), homes.get(i).building().id()));
        }
        ruin.laid = true;
        save(level);
        return true;
    }

    /** Es brennt nieder – noch bevor es jemand sieht. */
    static void burn(ServerLevel level, Ruin ruin, Ruin.House house, List<BoundingBox> others) {
        Arson.burn(level, house, others, house.box.hashCode() * 31L + ruin.center.asLong());
        int size = house.size();
        house.need[Ruin.WOOD] = Mth.clamp((16 + size / 16) / 4 * 4, 16, 96);
        house.need[Ruin.STONE] = Mth.clamp((8 + size / 30) / 4 * 4, 8, 64);
        house.need[Ruin.BREAD] = Mth.clamp(3 + size / 220, 3, 9);
        if (ruin.stage == Ruin.Stage.MARKED) {
            ruin.stage = Ruin.Stage.BURNT;
        }
    }

    // =====================================================================================
    // Die Leute
    // =====================================================================================

    /** Wer in einem abgebrannten Haus wohnte, ist geflohen – bis es wieder steht. */
    private static void flee(ServerLevel level, Ruin ruin) {
        for (Ruin.House house : ruin.houses) {
            if (!house.burnt || house.stands()) {
                continue;
            }
            for (VillagerEntity villager : level.getEntitiesOfClass(VillagerEntity.class, AABB.of(house.box).inflate(48.0, 24.0, 48.0))) {
                if (!house.box.equals(villager.house()) || villager.getCustomer() != null) {
                    continue;
                }
                villager.stopSleeping();
                villager.stopRiding();
                TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
                villager.saveWithoutId(out);
                house.family.add(out.buildResult());
                house.door = villager.getFrontDoor();
                villager.discard();
                save(level);
            }
        }
    }

    private static void comeHome(ServerLevel level, Ruin.House house) {
        for (CompoundTag tag : house.family) {
            VillagerEntity villager = ModEntities.VILLAGER.get().create(level, EntitySpawnReason.LOAD);
            if (villager == null) {
                continue;
            }
            villager.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            BlockPos door = house.door != null ? house.door : house.middle();
            Vec3 at = spot(level, door, 0, 4, level.getRandom());
            villager.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
            villager.setHealth(villager.getMaxHealth());
            if (level.addFreshEntity(villager)) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + 1.0, at.z, 10, 0.4, 0.6, 0.4, 0.0);
            }
        }
        house.family.clear();
    }

    /** Ein freier Platz {@code from} bis {@code to} Blöcke um diese Stelle. */
    static Vec3 spot(ServerLevel level, BlockPos center, int from, int to, RandomSource random) {
        for (int tries = 0; tries < 60; tries++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double r = from + random.nextDouble() * (to - from);
            int x = Mth.floor(center.getX() + 0.5 + Math.cos(a) * r);
            int z = Mth.floor(center.getZ() + 0.5 + Math.sin(a) * r);
            for (int dy : new int[] {0, 1, -1, 2, -2, 3, -3}) {
                BlockPos p = new BlockPos(x, center.getY() + dy, z);
                if (stands(level, p)) {
                    return Vec3.atBottomCenterOf(p);
                }
            }
        }
        return Vec3.atBottomCenterOf(center.above());
    }

    static boolean stands(ServerLevel level, BlockPos p) {
        return level.isLoaded(p) && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty() && level.getFluidState(p).isEmpty() && !level.getBlockState(p).is(Blocks.FIRE);
    }

    static @Nullable DisplacedEntity person(ServerLevel level, DisplacedEntity.Role role, String name, boolean female, UUID group, Vec3 at) {
        DisplacedEntity who = Uprooted.DISPLACED.get().create(level, EntitySpawnReason.EVENT);
        if (who == null) {
            return null;
        }
        who.become(role, name, female, group);
        who.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
        who.setYBodyRot(who.getYRot());
        who.setYHeadRot(who.getYRot());
        return level.addFreshEntity(who) ? who : null;
    }

    private static List<DisplacedEntity> people(ServerLevel level, Ruin ruin, DisplacedEntity.Role role) {
        UUID id = id(ruin);
        return level.getEntitiesOfClass(DisplacedEntity.class, new AABB(ruin.center).inflate(130.0, 60.0, 130.0), who -> who.role() == role && id.equals(who.group()));
    }

    /** Der Dorfälteste steht am Dorfplatz. */
    private static void elder(ServerLevel level, Ruin ruin) {
        if (!level.isPositionEntityTicking(ruin.center) || !level.areEntitiesLoaded(ChunkPos.pack(ruin.center.getX() >> 4, ruin.center.getZ() >> 4))) {
            return;
        }
        List<DisplacedEntity> elders = people(level, ruin, DisplacedEntity.Role.ELDER);
        if (!elders.isEmpty()) {
            for (int i = 1; i < elders.size(); i++) {
                elders.get(i).discard();
            }
            elders.getFirst().cheer(PARTIES.containsKey(ruin.center));
            return;
        }
        RandomSource random = RandomSource.create(ruin.center.asLong());
        boolean female = random.nextInt(3) == 0;
        DisplacedEntity elder = person(level, DisplacedEntity.Role.ELDER, TownNames.citizen(random, female), female, id(ruin), spot(level, ruin.center, 3, 9, random));
        if (elder != null) {
            ruin.elder = elder.getUUID();
            save(level);
        }
    }

    /** Die Zimmerleute gehen um das Haus herum und hämmern, solange es etwas zu tun gibt. */
    private static void carpenters(ServerLevel level, Ruin ruin) {
        Ruin.House site = ruin.site();
        List<DisplacedEntity> crew = people(level, ruin, DisplacedEntity.Role.CARPENTER);
        if (site == null) {
            for (DisplacedEntity one : crew) {
                one.work(false);
                if (one.there(1.5) && level.getRandom().nextInt(ruin.stage == Ruin.Stage.REBUILT ? 20 : 9) == 0) {
                    if (ruin.stage == Ruin.Stage.REBUILT) {
                        puff(level, one);                                                      // Feierabend
                        one.discard();
                    } else {
                        one.send(spot(level, ruin.center, 3, 10, level.getRandom()), 0.42);
                    }
                }
            }
            return;
        }
        int wanted = 2 + Math.min(2, ruin.hands);
        if (crew.size() < wanted && level.isPositionEntityTicking(ruin.center)) {
            boolean female = level.getRandom().nextInt(4) == 0;
            DisplacedEntity one = person(level, DisplacedEntity.Role.CARPENTER, TownNames.citizen(level.getRandom(), female), female, id(ruin), spot(level, ruin.center, 4, 11, level.getRandom()));
            if (one != null) {
                crew = new ArrayList<>(crew);
                crew.add(one);
            }
        }
        Vec3 middle = Vec3.atCenterOf(site.middle());
        for (DisplacedEntity one : crew) {
            boolean beside = one.getX() > site.box.minX() - 4 && one.getX() < site.box.maxX() + 5 && one.getZ() > site.box.minZ() - 4 && one.getZ() < site.box.maxZ() + 5;
            if (!one.there(1.3)) {
                continue;
            }
            if (beside && !one.isWorking()) {
                one.work(true);
            }
            if (beside) {
                one.getLookControl().setLookAt(middle.x, one.getEyeY(), middle.z);
                float yaw = (float) (Mth.atan2(middle.z - one.getZ(), middle.x - one.getX()) * Mth.RAD_TO_DEG) - 90.0f;
                one.setYRot(yaw);
                one.setYBodyRot(yaw);
            }
            if (!beside || level.getRandom().nextInt(9) == 0) {
                one.send(wall(level, site, level.getRandom()), 0.5);
            }
        }
    }

    /** Ein Platz dicht an der Außenwand. */
    private static Vec3 wall(ServerLevel level, Ruin.House house, RandomSource random) {
        BoundingBox b = house.box;
        for (int tries = 0; tries < 24; tries++) {
            boolean along = random.nextBoolean();
            boolean low = random.nextBoolean();
            int x = along ? Mth.nextInt(random, b.minX(), b.maxX()) : low ? b.minX() - 1 : b.maxX() + 1;
            int z = along ? low ? b.minZ() - 1 : b.maxZ() + 1 : Mth.nextInt(random, b.minZ(), b.maxZ());
            for (int dy = 4; dy >= -1; dy--) {
                BlockPos p = new BlockPos(x, b.minY() + 2 + dy, z);
                if (stands(level, p)) {
                    return Vec3.atBottomCenterOf(p);
                }
            }
        }
        return spot(level, house.middle(), 5, 9, random);
    }

    static void puff(ServerLevel level, DisplacedEntity who) {
        level.sendParticles(ParticleTypes.POOF, who.getX(), who.getY() + 1.0, who.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
    }

    /** Kennt dieses Dorf ihn noch? (Sonst geht er.) */
    static boolean knows(ServerLevel level, DisplacedEntity who) {
        return (who.role() == DisplacedEntity.Role.ELDER || who.role() == DisplacedEntity.Role.CARPENTER) && of(level, who) != null;
    }

    // =====================================================================================
    // Rauch
    // =====================================================================================

    private static void smoke(ServerLevel level, Ruin ruin) {
        if (now(level) - ruin.since > SMOKES && !ruin.any) {
            return;
        }
        RandomSource random = level.getRandom();
        for (Ruin.House house : ruin.houses) {
            if (!house.burnt || house.supplied() || !loaded(level, house.box)) {
                continue;
            }
            // immer dieselben drei Stellen: Dort glimmt es noch
            RandomSource places = RandomSource.create(house.box.hashCode());
            for (int i = 0; i < 3; i++) {
                int x = Mth.nextInt(places, house.box.minX() + 1, house.box.maxX() - 1);
                int z = Mth.nextInt(places, house.box.minZ() + 1, house.box.maxZ() - 1);
                if (random.nextInt(3) == 0) {
                    continue;
                }
                double y = house.box.minY() + 3.3;
                level.sendParticles(i == 0 ? ParticleTypes.CAMPFIRE_SIGNAL_SMOKE : ParticleTypes.CAMPFIRE_COSY_SMOKE, x + 0.5, y, z + 0.5, 0, (random.nextDouble() - 0.5) * 0.02, 0.06, (random.nextDouble() - 0.5) * 0.02,
                        1.0);
                if (i == 0 && random.nextInt(3) == 0) {
                    level.sendParticles(ParticleTypes.LAVA, x + 0.5, y, z + 0.5, 1, 0.2, 0.1, 0.2, 0.0);
                }
            }
        }
    }

    // =====================================================================================
    // Der Wiederaufbau
    // =====================================================================================

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    /** Die nächsten Blöcke, von unten nach oben. */
    static void build(ServerLevel level, Ruin ruin, Ruin.House house, int blocks) {
        if (!loaded(level, house.box)) {
            return;
        }
        int at = 0;
        int left = blocks;
        for (Map.Entry<Long, BlockState> entry : house.was.entrySet()) {
            if (at++ < house.back) {
                continue;
            }
            BlockPos pos = BlockPos.of(entry.getKey());
            BlockState state = entry.getValue();
            boolean full = !state.getCollisionShape(level, pos).isEmpty();
            if (full) {
                for (LivingEntity in : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).deflate(0.05))) {
                    if (in instanceof Player player) {
                        if (level.getGameTime() % 40 == 0 && player instanceof ServerPlayer server) {
                            server.sendOverlayMessage(Component.translatable("ruin.kingdomsatwar.in_the_way").withStyle(ChatFormatting.YELLOW));
                        }
                        return;                                                                // erst muss er zur Seite gehen
                    }
                    Vec3 out = wall(level, house, level.getRandom());
                    in.teleportTo(out.x, out.y, out.z);
                }
            }
            level.setBlock(pos, state, QUIET);
            house.back++;
            if (!state.isAir()) {
                if (house.back % 3 == 0) {
                    SoundType sound = state.getSoundType();
                    level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, 0.55f, sound.getPitch() * (0.85f + level.getRandom().nextFloat() * 0.25f));
                }
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.02);
                left--;
            }
            if (left <= 0) {
                break;
            }
        }
        if (house.stands()) {
            comeHome(level, house);
            save(level);
            level.playSound(null, house.middle(), ModSounds.VENTOR_CROWD.get(), SoundSource.NEUTRAL, 0.7f, 1.1f);
            long open = ruin.houses.stream().filter(h -> !h.stands()).count();
            tell(level, ruin, Component.translatable(open > 0 ? "ruin.kingdomsatwar.house_done" : "ruin.kingdomsatwar.last_house", ruin.name, open).withStyle(ChatFormatting.GREEN));
        } else if (house.back % 40 == 0) {
            save(level);
        }
    }

    private static void tell(ServerLevel level, Ruin ruin, Component text) {
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().distSqr(ruin.center) < 140.0 * 140.0 || ruin.helped(player.getUUID())) {
                player.sendSystemMessage(text);
            }
        }
    }

    /** Alles steht wieder: Das Dorf feiert. */
    private static void finish(ServerLevel level, Ruin ruin) {
        ruin.stage = Ruin.Stage.REBUILT;
        int sum = Math.max(1, ruin.helpers.values().stream().mapToInt(Integer::intValue).sum());
        Realm realm = Realm.byId(ruin.realm);
        for (Map.Entry<UUID, Integer> helper : ruin.helpers.entrySet()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(helper.getKey());
            if (realm != null) {
                io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.owe(level, realm, helper.getKey());
            }
            io.github.sirschrolli.kingdomsatwar.court.Heralds.tell(level.getServer(), helper.getKey(), "rebuilt", Component.literal(ruin.name));
            if (player == null) {
                continue;
            }
            Reputation.add(player, 8 + Math.round(22.0f * helper.getValue() / sum));
            Achievements.grant(player, "kingdoms/rebuilt");
            player.sendSystemMessage(Component.translatable("ruin.kingdomsatwar.thanks", ruin.name, THANKS, realm == null ? Component.empty() : realm.shortName()).withStyle(ChatFormatting.GOLD));
        }
        PARTIES.put(ruin.center, 0);
        save(level);
    }

    private static void party(ServerLevel level, BlockPos center, int t) {
        if (t >= FEAST || at(level, center) == null) {
            PARTIES.remove(center);
            return;
        }
        PARTIES.put(center, t + 1);
        if (t % 12 == 4) {
            Coronation.launchFirework(level, center, t, t % 36 == 4 ? 2 : 1);
        }
        if (t % 70 == 10) {
            level.playSound(null, center, ModSounds.VENTOR_CROWD.get(), SoundSource.NEUTRAL, 1.2f, 1.0f);
            level.playSound(null, center, ModSounds.MYSTIK_APPLAUSE.get(), SoundSource.NEUTRAL, 0.8f, 1.0f);
        }
    }

    /** Was dieses Dorf seinem Helfer nachlässt (Prozent). */
    public static int thanks(ServerLevel level, BlockPos pos, Player player) {
        for (Ruin ruin : book(level).ruins) {
            if (ruin.stage == Ruin.Stage.REBUILT && ruin.helped(player.getUUID()) && ruin.center.distSqr(pos) < 110.0 * 110.0) {
                return THANKS;
            }
        }
        return 0;
    }

    // =====================================================================================
    // Mit dem Ältesten reden
    // =====================================================================================

    static boolean talk(ServerPlayer player, DisplacedEntity who) {
        ServerLevel level = player.level();
        Ruin ruin = of(level, who);
        if (ruin == null) {
            return false;
        }
        if (who.role() == DisplacedEntity.Role.CARPENTER) {
            player.sendOverlayMessage(Component.translatable(ruin.site() != null ? "ruin.kingdomsatwar.carpenter.busy" : "ruin.kingdomsatwar.carpenter.idle", who.personName()).withStyle(ChatFormatting.GRAY));
            return true;
        }
        if (ruin.stage == Ruin.Stage.REBUILT) {
            return gift(player, ruin, who);
        }
        show(player, ruin);
        return true;
    }

    /** Jeden Tag ein kleines Geschenk für den, der geholfen hat. */
    private static boolean gift(ServerPlayer player, Ruin ruin, DisplacedEntity who) {
        long day = Math.floorDiv(now(player.level()), 24_000L);
        if (!ruin.helped(player.getUUID())) {
            player.sendOverlayMessage(Component.translatable("ruin.kingdomsatwar.elder.stranger", who.personName()).withStyle(ChatFormatting.GRAY));
            return true;
        }
        if (ruin.gifts.getOrDefault(player.getUUID(), -1L) == day) {
            player.sendOverlayMessage(Component.translatable("ruin.kingdomsatwar.elder.friend", who.personName()).withStyle(ChatFormatting.GREEN));
            return true;
        }
        ruin.gifts.put(player.getUUID(), day);
        save(player.level());
        ItemStack[] gifts = {new ItemStack(Items.BREAD, 4), new ItemStack(Items.APPLE, 5), new ItemStack(Items.EGG, 6), new ItemStack(Items.HONEY_BOTTLE, 2), new ItemStack(Items.PUMPKIN_PIE, 2), new ItemStack(Items.BAKED_POTATO, 5),
                new ItemStack(Items.WHEAT, 8), new ItemStack(Items.COOKED_CHICKEN, 3)};
        ItemStack gift = gifts[player.getRandom().nextInt(gifts.length)];
        player.sendOverlayMessage(Component.translatable("ruin.kingdomsatwar.elder.gift", who.personName(), gift.getCount(), gift.getHoverName()).withStyle(ChatFormatting.GREEN));
        if (!player.getInventory().add(gift)) {
            player.drop(gift, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        return true;
    }

    /** So viele Einheiten davon trägt er bei sich. */
    private static int carried(Player player, int good) {
        int sum = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            sum += units(stack, good) * stack.getCount();
        }
        return sum;
    }

    private static int units(ItemStack stack, int good) {
        return switch (good) {
            case Ruin.WOOD -> Material.WOOD.units(stack);
            case Ruin.STONE -> Material.STONE.units(stack);
            default -> stack.is(Items.BREAD) ? 1 : 0;
        };
    }

    /** Was es kostet, den Rest für dieses Haus kommen zu lassen (Bronze). */
    public static int price(Ruin.House house) {
        float sum = Math.max(0, house.need[Ruin.WOOD] - house.have[Ruin.WOOD]) * 0.9f + Math.max(0, house.need[Ruin.STONE] - house.have[Ruin.STONE]) * 0.7f
                + Math.max(0, house.need[Ruin.BREAD] - house.have[Ruin.BREAD]) * 3.0f;
        return Math.max(1, Mth.ceil(sum));
    }

    static void show(ServerPlayer player, Ruin ruin) {
        List<RuinViewPayload.House> rows = new ArrayList<>();
        for (Ruin.House house : ruin.houses) {
            if (house.burnt) {
                rows.add(new RuinViewPayload.House(house.kind, house.need.clone(), house.have.clone(), Math.round(house.built() * 100.0f), house.family.size()));
            }
        }
        Ruin.House next = ruin.wanting();
        boolean free = player.hasInfiniteMaterials();
        int[] mine = new int[Ruin.GOODS];
        for (int i = 0; i < mine.length; i++) {
            mine[i] = free ? 999 : carried(player, i);
        }
        ModNetwork.send(player, new RuinViewPayload(ruin.center, ruin.name, ruin.realm, ruin.foe, rows, mine, next == null ? 0 : price(next), ruin.hands,
                (int) Math.max(0L, Math.floorDiv(now(player.level()) - ruin.since, 24_000L))));
    }

    /** Der Spieler gibt Material oder Geld für das nächste Haus. */
    public static void order(ServerPlayer player, BlockPos center, int order) {
        ServerLevel level = player.level();
        Ruin ruin = level == level.getServer().overworld() ? at(level, center) : null;
        if (ruin == null || ruin.stage != Ruin.Stage.BURNT || level.getEntitiesOfClass(DisplacedEntity.class, player.getBoundingBox().inflate(TALK),
                who -> who.role() == DisplacedEntity.Role.ELDER && id(ruin).equals(who.group())).isEmpty()) {
            return;
        }
        Ruin.House house = ruin.wanting();
        if (house == null) {
            show(player, ruin);
            return;
        }
        int before = ruin.helpers.getOrDefault(player.getUUID(), 0);
        if (order == PAY) {
            int price = price(house);
            if (!player.hasInfiniteMaterials()) {
                if (!Coins.canAfford(player, price)) {
                    player.sendOverlayMessage(Component.translatable("ruin.kingdomsatwar.poor", Coins.format(price)).withStyle(ChatFormatting.RED));
                    return;
                }
                Coins.pay(player, price);
            }
            System.arraycopy(house.need, 0, house.have, 0, house.have.length);
            ruin.helpers.merge(player.getUUID(), price, Integer::sum);
        } else {
            for (int good = 0; good < Ruin.GOODS; good++) {
                int given = player.hasInfiniteMaterials() ? house.need[good] - house.have[good] : take(player, good, house.need[good] - house.have[good]);
                if (given > 0) {
                    house.have[good] = Math.min(house.need[good], house.have[good] + given);
                    ruin.helpers.merge(player.getUUID(), good == Ruin.BREAD ? given * 3 : given, Integer::sum);
                }
            }
        }
        if (ruin.helpers.getOrDefault(player.getUUID(), 0) == before) {
            player.sendOverlayMessage(Component.translatable("ruin.kingdomsatwar.nothing").withStyle(ChatFormatting.RED));
        } else {
            level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.VILLAGER_WORK_TOOLSMITH, SoundSource.NEUTRAL, 0.8f, 1.0f);
            if (house.supplied()) {
                tell(level, ruin, Component.translatable("ruin.kingdomsatwar.begins", ruin.name).withStyle(ChatFormatting.GREEN));
            }
        }
        save(level);
        show(player, ruin);
    }

    /** Nimmt bis zu {@code want} Einheiten aus seinem Inventar; gibt zurück, wie viele es waren (ein Stamm zählt vier, der Rest verfällt). */
    private static int take(ServerPlayer player, int good, int want) {
        int taken = 0;
        // erst die kleinen Stücke, damit kein Stamm für ein einzelnes Brett draufgeht
        for (int value : new int[] {1, 2, 4}) {
            for (int i = 0; i < player.getInventory().getContainerSize() && taken < want; i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (units(stack, good) != value) {
                    continue;
                }
                int count = Math.min(stack.getCount(), Mth.positiveCeilDiv(want - taken, value));
                stack.shrink(count);
                taken += count * value;
            }
        }
        return Math.min(want, taken);
    }

    // =====================================================================================
    // Für Prüfungen und Vorführungen
    // =====================================================================================

    /** Auf Befehl: Das nächste Dorf von hier aus brennt, gleich wem es gehört und wer dort schon war. */
    public static void force(ServerLevel level, BlockPos from) {
        Realm foe = Realm.values()[level.getRandom().nextInt(Realm.values().length)];
        raid(level, foe, foe, from, true);
    }

    public static void reset(ServerLevel level) {
        RAIDS.clear();
        PARTIES.clear();
        book(level).ruins.clear();
        book(level).next = 0L;
        save(level);
    }

    /** Alle Häuser dieses Dorfs sind in Reihenfolge ihrer Mitte sortiert (für Kamerafahrten). */
    public static List<Ruin.House> houses(Ruin ruin) {
        List<Ruin.House> out = new ArrayList<>(ruin.houses);
        Collections.reverse(out);
        return out;
    }
}
