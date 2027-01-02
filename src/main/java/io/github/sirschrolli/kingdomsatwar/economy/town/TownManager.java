package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Alles, was mit einer Siedlung geschieht: gründen (Stadtbanner setzen), Bürger anheuern und entlassen, Baustellen
 * einrichten und fertigstellen, Betten und Werkstätten verteilen. Läuft nur auf dem Server.
 */
public final class TownManager {
    /** Wie weit Siedlungen verschiedener Spieler mindestens auseinanderliegen (zusätzlich zum Radius). */
    public static final int TOWN_SPACING = 48;
    /** So viele Baustellen (auch Reparaturen und Abrisse) darf eine Siedlung zugleich haben. */
    public static final int MAX_PROJECTS = 3;

    private TownManager() {}

    // =====================================================================================
    // Gründen
    // =====================================================================================

    public enum FoundResult {
        FOUNDED,
        MOVED,
        /** Versetzt, weit weg vom alten Platz: Die Bürger kommen nach (seit 1.0 Beta 17). */
        MOVED_AWAY,
        HAS_BANNER,
        TOO_CLOSE,
        /** Die Siedlung steht in einer anderen Welt: Dort gehört das Banner hin (seit 1.0 Beta 17). */
        OTHER_WORLD,
        /** Die Häuser der Siedlung stehen zu weit weg (seit 1.0 Beta 17). */
        TOO_FAR;

        public String key() {
            return "message.kingdomsatwar.town.found." + this.name().toLowerCase(Locale.ROOT);
        }
    }

    /** So nah an einem ihrer Häuser muss das Banner stehen (so weit reicht das Land einer Stadt). */
    private static final int BANNER_REACH = TownTier.CITY.radius();
    /** Wer weiter vom Banner und von allen Häusern weg ist, ist zurückgeblieben (Blöcke). */
    private static final int LEFT_BEHIND = 128;

    /**
     * Ein Spieler setzt ein Stadtbanner: gründet seine Siedlung oder versetzt das Banner seiner Siedlung hierher.
     *
     * <p>Seit 1.0 Beta 17 nur noch dorthin, wo die Siedlung auch ist: in ihre Welt und in die Nähe ihrer Häuser. Vorher nahm sie ein
     * Banner im Nether zwar an, erkannte es aber nie wieder – und weil sie ja „schon ein Banner hatte“, ließ sich auch kein anderes mehr
     * aufstellen. Solche Siedlungen (und solche, deren Banner auf andere Weise verschwand) bekommen jetzt wieder eines. Wer noch
     * keine Häuser hat, darf umziehen, wohin er will: Seine Leute kommen nach (siehe {@link #settleIn}).
     */
    public static FoundResult placeBanner(ServerPlayer player, ServerLevel level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        Towns towns = Towns.of(server);
        Town own = towns.byOwner(player.getUUID());
        if (own != null) {
            boolean here = own.dimension().equals(level.dimension());
            if (own.hasBanner() && !(here && own.banner().equals(pos))) {
                if (bannerStands(server, own)) {
                    return here ? FoundResult.HAS_BANNER : FoundResult.OTHER_WORLD;
                }
                own.removeBanner(); // dort steht gar keines mehr
                towns.save(server);
            }
            if (!here) {
                return FoundResult.OTHER_WORLD;
            }
            if (nearestHouse(own, pos) != null && !houseWithin(own, pos, BANNER_REACH) && !within(own.banner(), pos, TownTier.CAMP.radius())) {
                return FoundResult.TOO_FAR;
            }
        }
        if (tooClose(level, pos, own) != null) {
            return FoundResult.TOO_CLOSE;
        }
        if (own != null) {
            BlockPos old = own.banner();
            own.moveBanner(pos);
            own.setOwnerName(player.getName().getString());
            towns.save(server);
            if (own.residents().isEmpty() || within(old, pos, LEFT_BEHIND)) {
                return FoundResult.MOVED;
            }
            // das Lager ist umgezogen: Die alte Stelle bleibt ein paar Sekunden geladen, damit die Leute dort aufbrechen können
            level.getChunkSource().addTicketWithRadius(net.minecraft.server.level.TicketType.PORTAL,
                    net.minecraft.world.level.ChunkPos.containing(old), 5);
            return FoundResult.MOVED_AWAY;
        }
        Town town = Town.found(player.getUUID(), player.getName().getString(), TownNames.town(level.getRandom()), level.dimension(),
                pos, level.getGameTime());
        towns.add(town);
        towns.save(server);
        celebrate(level, pos);
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.town.founded", Component.literal(town.name())
                .withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.YELLOW));
        io.github.sirschrolli.kingdomsatwar.story.Story.onTownFounded(player);
        return FoundResult.FOUNDED;
    }

    /** Die fremde Siedlung, neben der hier kein Platz für die eigene ist ({@code null}: Platz genug). */
    public static @Nullable Town tooClose(ServerLevel level, BlockPos pos, @Nullable Town own) {
        for (Town other : Towns.of(level.getServer()).all()) {
            if (other != own && other.dimension().equals(level.dimension())) {
                double min = other.radius() + TOWN_SPACING;
                if (other.banner().distSqr(pos) < min * min) {
                    return other;
                }
            }
        }
        return null;
    }

    /** Steht das Banner der Siedlung noch dort, wo sie es aufgeschrieben hat? */
    private static boolean bannerStands(MinecraftServer server, Town town) {
        ServerLevel home = server.getLevel(town.dimension());
        return home != null && home.getBlockState(town.banner()).getBlock() instanceof io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
    }

    private static boolean within(BlockPos a, BlockPos b, int reach) {
        return flat(a, b) <= (long) reach * reach;
    }

    /** Das Quadrat der Entfernung ohne die Höhe. */
    private static long flat(BlockPos a, BlockPos b) {
        long dx = a.getX() - b.getX();
        long dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    /** Die Mitte des nächsten Hauses (oder der nächsten Baustelle) der Siedlung; {@code null}, wenn sie noch keine Häuser hat. */
    public static @Nullable BlockPos nearestHouse(Town town, BlockPos pos) {
        BlockPos best = null;
        for (BoundingBox box : houses(town)) {
            BlockPos center = box.getCenter();
            if (best == null || flat(center, pos) < flat(best, pos)) {
                best = center;
            }
        }
        return best;
    }

    private static boolean houseWithin(Town town, BlockPos pos, int reach) {
        for (BoundingBox box : houses(town)) {
            if (touches(box, pos, reach)) {
                return true;
            }
        }
        return false;
    }

    private static List<BoundingBox> houses(Town town) {
        List<BoundingBox> boxes = new ArrayList<>();
        for (Town.Building b : town.buildings()) {
            boxes.add(b.bounds());
        }
        for (Town.Project p : town.projects()) {
            boxes.add(p.bounds());
        }
        return boxes;
    }

    /** Das Banner wurde abgebaut: die Siedlung bleibt, bis ein neues Banner steht. */
    public static void bannerRemoved(ServerLevel level, BlockPos pos) {
        Towns towns = Towns.of(level.getServer());
        Town town = towns.byBanner(level.dimension(), pos);
        if (town != null) {
            town.removeBanner();
            towns.save(level.getServer());
            tell(level, town, Component.translatable("message.kingdomsatwar.town.banner_removed", Component.literal(town.name()))
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    /** Sagt allen, die die Siedlung regieren und gerade da sind, etwas: dem Herrn und (seit 1.0 Beta 17) auch seinen Mitregenten. */
    public static void tell(ServerLevel level, Town town, Component message) {
        for (ServerPlayer ruler : rulers(level.getServer(), town)) {
            ruler.sendSystemMessage(message);
        }
    }

    /** Der Herr und die Mitregenten einer Siedlung, die gerade im Spiel sind. */
    public static List<ServerPlayer> rulers(MinecraftServer server, Town town) {
        List<ServerPlayer> rulers = new ArrayList<>();
        ServerPlayer owner = server.getPlayerList().getPlayer(town.owner());
        if (owner != null) {
            rulers.add(owner);
        }
        for (Town.CoRuler ruler : town.coRulers()) {
            ServerPlayer player = server.getPlayerList().getPlayer(ruler.id());
            if (player != null) {
                rulers.add(player);
            }
        }
        return rulers;
    }

    public static void rename(ServerPlayer player, Town town, String name) {
        String clean = name.strip();
        if (!town.owner().equals(player.getUUID()) || clean.isEmpty() || clean.length() > 32) {
            return;
        }
        town.setName(clean);
        Towns.of(player.level().getServer()).save(player.level().getServer());
    }

    /** Was beim Ernennen oder Absetzen eines Mitregenten herauskam (mit dem Schlüssel der Meldung im Stadtfenster). */
    public enum CouncilResult {
        APPOINTED, DEPOSED, NOT_LORD, NOT_NEAR, ALREADY, FULL, UNKNOWN;

        public String key() {
            return "gui.kingdomsatwar.town.council." + this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /**
     * Der Herr ernennt einen Spieler, der bei ihm am Banner steht, zum Mitregenten (seit 1.11.6): Er verwaltet die Siedlung
     * mit (anheuern, entlassen, bauen), seine Soldaten und die des Herrn kämpfen Seite an Seite, und in seiner Chronik gilt
     * die Siedlung als gegründet.
     */
    public static CouncilResult appoint(ServerPlayer lord, Town town, ServerPlayer friend) {
        if (!town.owner().equals(lord.getUUID())) {
            return CouncilResult.NOT_LORD;
        }
        if (friend == lord || friend.isSpectator()) {
            return CouncilResult.UNKNOWN;
        }
        if (town.isCoRuler(friend.getUUID())) {
            return CouncilResult.ALREADY;
        }
        if (!town.hasBanner() || friend.level() != lord.level() || !friend.level().dimension().equals(town.dimension())
                || friend.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(town.banner())) > TownActions.RANGE * TownActions.RANGE) {
            return CouncilResult.NOT_NEAR;
        }
        if (!town.appoint(friend.getUUID(), friend.getName().getString())) {
            return CouncilResult.FULL;
        }
        Towns.of(lord.level().getServer()).save(lord.level().getServer());
        friend.sendSystemMessage(Component.translatable("message.kingdomsatwar.town.co_ruler.appointed", lord.getDisplayName(),
                Component.literal(town.name())).withStyle(ChatFormatting.GOLD));
        io.github.sirschrolli.kingdomsatwar.story.Story.onTownFounded(friend);
        return CouncilResult.APPOINTED;
    }

    /** Der Herr setzt einen Mitregenten ab – oder ein Mitregent legt selbst sein Amt nieder. */
    public static CouncilResult depose(ServerPlayer by, Town town, java.util.UUID ruler) {
        boolean resign = by.getUUID().equals(ruler);
        if (!town.owner().equals(by.getUUID()) && !resign) {
            return CouncilResult.NOT_LORD;
        }
        if (!town.depose(ruler)) {
            return CouncilResult.UNKNOWN;
        }
        MinecraftServer server = by.level().getServer();
        Towns.of(server).save(server);
        ServerPlayer other = server.getPlayerList().getPlayer(resign ? town.owner() : ruler);
        if (other != null) {
            other.sendSystemMessage(resign
                    ? Component.translatable("message.kingdomsatwar.town.co_ruler.resigned", by.getDisplayName(), Component.literal(town.name()))
                            .withStyle(ChatFormatting.GRAY)
                    : Component.translatable("message.kingdomsatwar.town.co_ruler.deposed", Component.literal(town.name()))
                            .withStyle(ChatFormatting.GRAY));
        }
        return CouncilResult.DEPOSED;
    }

    public static void setQueen(ServerPlayer player, Town town, boolean queen) {
        if (town.owner().equals(player.getUUID())) {
            town.setQueen(queen);
            Towns.of(player.level().getServer()).save(player.level().getServer());
        }
    }

    // =====================================================================================
    // Bürger
    // =====================================================================================

    public enum HireResult {
        HIRED, NOT_OWNER, NO_BANNER, NO_WORKPLACE, NO_BED, NOT_ENOUGH, NO_SPACE;

        public String key() {
            return "message.kingdomsatwar.town.hire." + this.name().toLowerCase(Locale.ROOT);
        }
    }

    /** Lohn beim Anheuern (nach der Krönung zahlt der König nichts mehr). */
    public static int hirePrice(Town town, Profession profession, Player player) {
        if (town.crowned() && town.owner().equals(player.getUUID())) {
            return 0;
        }
        return Reputation.discounted(profession.price(), Reputation.rank(player));
    }

    /** Hat die Siedlung eine freie Werkstatt für diesen Beruf? */
    public static Town.@Nullable Building freeWorkplace(Town town, Profession profession) {
        BuildingType type = profession.workplace();
        if (type == null) {
            return null;
        }
        for (Town.Building b : town.buildings()) {
            if (b.type() == type && town.workers(b.origin()) < type.jobs()) {
                return b;
            }
        }
        return null;
    }

    public static boolean hasWorkplace(Town town, Profession profession) {
        if (profession.workplace() == null) {
            return town.count(profession) < town.jobs(profession);
        }
        return freeWorkplace(town, profession) != null;
    }

    public static HireResult hire(ServerPlayer player, Town town, Profession profession) {
        if (!town.mayManage(player.getUUID())) {
            return HireResult.NOT_OWNER;
        }
        if (!town.hasBanner()) {
            return HireResult.NO_BANNER;
        }
        if (!hasWorkplace(town, profession)) {
            return HireResult.NO_WORKPLACE;
        }
        if (town.freeBeds() <= 0) {
            return HireResult.NO_BED;
        }
        int price = hirePrice(town, profession, player);
        if (!Coins.canAfford(player, price)) {
            return HireResult.NOT_ENOUGH;
        }
        ServerLevel level = player.level().getServer().getLevel(town.dimension());
        if (level == null) {
            return HireResult.NO_SPACE;
        }
        CitizenEntity citizen = spawnCitizen(level, town, profession);
        if (citizen == null) {
            return HireResult.NO_SPACE;
        }
        Coins.pay(player, price);
        Reputation.add(player, Reputation.HIRE);
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.town.hired", citizen.getName(),
                Component.translatable(profession.translationKey())).withStyle(ChatFormatting.GREEN));
        io.github.sirschrolli.kingdomsatwar.story.Story.onRecruited(player);
        return HireResult.HIRED;
    }

    /** Ein freier Platz gleich neben dem Banner. */
    public static Vec3 besideBanner(ServerLevel level, Town town) {
        return spotNear(level, town.banner());
    }

    /** Lässt einen neuen Bürger am Banner erscheinen und trägt ihn in die Siedlung ein (mit Bett und Werkstatt). */
    public static @Nullable CitizenEntity spawnCitizen(ServerLevel level, Town town, Profession profession) {
        return spawnCitizen(level, town, profession, null, null, null);
    }

    /** Wie oben; wer schon jemand ist (ein Flüchtling), bleibt, wo er steht ({@code at}), und behält seinen Namen. */
    public static @Nullable CitizenEntity spawnCitizen(ServerLevel level, Town town, Profession profession, @Nullable Vec3 at, @Nullable String known, @Nullable Boolean female) {
        CitizenEntity citizen = ModEntities.CITIZEN.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (citizen == null) {
            return null;
        }
        Vec3 spot = at != null ? at : spotNear(level, town.banner());
        citizen.snapTo(spot.x, spot.y, spot.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
        citizen.setProfession(profession);
        citizen.setVariant(level.getRandom().nextInt(profession.variants()));
        for (int variant = 0; female != null && citizen.isFeminine() != female && variant < profession.variants(); variant++) {
            citizen.setVariant(variant);
        }
        String name = known != null ? known : TownNames.citizen(level.getRandom(), citizen.isFeminine());
        citizen.setCustomName(Component.literal(name));
        Town.Building work = freeWorkplace(town, profession);
        Town.Resident resident = new Town.Resident(citizen.getUUID(), profession, name, citizen.getVariant(), Optional.empty(),
                Optional.ofNullable(work == null ? null : work.origin()));
        town.addResident(resident);
        citizen.assign(town.id(), null, resident.work().orElse(null));
        level.addFreshEntity(citizen);
        assignHomes(level, town);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, spot.x, spot.y + 1.0, spot.z, 14, 0.4, 0.6, 0.4, 0.0);
        level.playSound(null, spot.x, spot.y, spot.z, io.github.sirschrolli.kingdomsatwar.registry.ModSounds.humanYes(citizen.isFeminine()),
                SoundSource.NEUTRAL, 0.8f, 1.05f);
        Towns.of(level.getServer()).save(level.getServer());
        return citizen;
    }

    public static void dismiss(ServerPlayer player, Town town, java.util.UUID entity) {
        if (!town.mayManage(player.getUUID()) || town.resident(entity) == null) {
            return;
        }
        town.removeResident(entity);
        ServerLevel level = player.level().getServer().getLevel(town.dimension());
        if (level != null && level.getEntity(entity) instanceof CitizenEntity citizen) {
            farewell(level, town, citizen);
        } else {
            town.life().dismissed.add(entity); // gerade nicht geladen: Er geht, sobald er wieder da ist (siehe settleIn)
        }
        if (level != null) {
            assignHomes(level, town);   // sein Bett und seine Werkstatt sind wieder frei
        }
        Towns.of(player.level().getServer()).save(player.level().getServer());
    }

    /** Ein entlassener Bürger geht: Was er bei sich trägt, bringt er vorher ins Lager (seit 1.0 Beta 17 – vorher war es verloren). */
    public static void farewell(ServerLevel level, Town town, CitizenEntity citizen) {
        handOver(level, town, citizen);
        level.sendParticles(ParticleTypes.POOF, citizen.getX(), citizen.getY() + 1.0, citizen.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
        citizen.assign(town.id(), null, null);
        citizen.discard();
    }

    /**
     * Ein Bürger sieht nach, was die Siedlung über ihn aufgeschrieben hat (alle paar Sekunden, seit 1.0 Beta 17): Hat er inzwischen ein
     * anderes Bett oder eine andere Werkstatt (verteilt, während er nicht geladen war)? Wurde er in der Zeit entlassen, geht er jetzt.
     * Und steht er gar nicht im Buch (etwa nach einem Absturz des Spiels), trägt er sich wieder ein, statt als Geist weiterzuarbeiten.
     * Ist er weit weg zurückgeblieben (das Lager ist umgezogen), kommt er nach.
     *
     * @param saved er kam aus einer gespeicherten Welt (sonst ist er gerade erst entstanden und wird gleich eingetragen)
     */
    public static void settleIn(ServerLevel level, Town town, CitizenEntity citizen, boolean saved) {
        if (town.life().dismissed.remove(citizen.getUUID())) {
            if (town.removeResident(citizen.getUUID())) {
                assignHomes(level, town);
            }
            farewell(level, town, citizen);
            Towns.of(level.getServer()).save(level.getServer());
            return;
        }
        Town.Resident entry = town.resident(citizen.getUUID());
        if (entry == null) {
            if (saved) {
                town.addResident(new Town.Resident(citizen.getUUID(), citizen.getProfession(), citizen.getName().getString(), citizen.getVariant(),
                        Optional.empty(), Optional.empty()));
                assignHomes(level, town);
                Towns.of(level.getServer()).save(level.getServer());
            }
            return;
        }
        BlockPos bed = entry.bed().orElse(null);
        BlockPos work = entry.work().orElse(null);
        if (!java.util.Objects.equals(bed, citizen.getBed()) || !java.util.Objects.equals(work, citizen.getWork())) {
            citizen.assign(town.id(), bed, work);
        }
        if (leftBehind(level, town, citizen.blockPosition())) {
            citizen.stopSleeping();
            citizen.stopRiding();
            citizen.getNavigation().stop();
            Vec3 spot = spotNear(level, town.banner());
            citizen.teleportTo(spot.x, spot.y, spot.z);
        }
    }

    /**
     * Ist hier jemand zurückgeblieben? So weit weg vom Banner und von allen Häusern kommt kein Bürger von selbst: Das Lager ist umgezogen
     * (siehe {@link #placeBanner}), oder jemand hat ihn mit Boot oder Lore verschleppt. Allein fände er nie zurück.
     */
    private static boolean leftBehind(ServerLevel level, Town town, BlockPos pos) {
        return town.hasBanner() && level.dimension().equals(town.dimension()) && !within(town.banner(), pos, LEFT_BEHIND)
                && !houseWithin(town, pos, LEFT_BEHIND);
    }

    /** Liegt dieses Gebäude so weit vom Banner, dass von dort niemand hinkommt? */
    static boolean outlying(Town town, BoundingBox box) {
        return town.hasBanner() && !touches(box, town.banner(), LEFT_BEHIND);
    }

    /** Waren und Baustoffe, die ein Bürger bei sich trägt, kommen ins Lager; was dort keinen Platz hat, legt er vor sich ab. */
    public static void handOver(ServerLevel level, Town town, CitizenEntity citizen) {
        for (ItemStack stack : unload(citizen)) {
            ItemStack rest = TownStorage.store(level, town, stack, citizen.blockPosition());
            if (!rest.isEmpty()) {
                citizen.spawnAtLocation(level, rest);
            }
        }
    }

    /** Nimmt einem Bürger alles ab, was er bei sich trägt: Waren und Baustoffe (als Bretter, Bruchstein und Eisenbarren). */
    public static List<ItemStack> unload(CitizenEntity citizen) {
        List<ItemStack> load = new ArrayList<>();
        net.minecraft.world.SimpleContainer carried = citizen.carried();
        for (int i = 0; i < carried.getContainerSize(); i++) {
            if (!carried.getItem(i).isEmpty()) {
                load.add(carried.removeItemNoUpdate(i));
            }
        }
        for (Material m : Material.values()) {
            int units = citizen.stock(m);
            citizen.addStock(m, -units);
            while (units > 0) {
                int n = Math.min(64, units);
                load.add(Upkeep.asItem(m, n));
                units -= n;
            }
        }
        return load;
    }

    /** Ein Bürger ist gestorben (oder wurde entfernt): aus der Siedlung austragen und dem Besitzer melden. */
    public static void onCitizenDied(ServerLevel level, CitizenEntity citizen, @Nullable DamageSource source) {
        Towns towns = Towns.of(level.getServer());
        Town town = citizen.getTownId() == null ? null : towns.byId(citizen.getTownId());
        if (town == null || !town.removeResident(citizen.getUUID())) {
            return;
        }
        if (source != null) {
            // die Siedlung trauert: Ein, zwei Tage drückt das auf die Stimmung (seit 1.0 Beta 17)
            town.life().griefDay = TownLife.day(level);
        }
        assignHomes(level, town);
        towns.save(level.getServer());
        if (source != null) {
            tell(level, town, Component.translatable("message.kingdomsatwar.town.citizen_died", citizen.getName(),
                    Component.translatable(citizen.getProfession().translationKey()), Component.literal(town.name())).withStyle(ChatFormatting.RED));
            if (source.getEntity() instanceof ServerPlayer killer && town.mayManage(killer.getUUID())) {
                Reputation.add(killer, -60);
            }
        }
    }

    /** So weit um seine Stelle im Bauplan wird ein umgestelltes Bett gesucht (Blöcke). */
    private static final int MOVED_BED = 7;

    /** Steht hier das Kopfende eines Betts? */
    private static boolean bedStands(ServerLevel level, BlockPos pos) {
        net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof net.minecraft.world.level.block.BedBlock && state.getValue(net.minecraft.world.level.block.BedBlock.PART)
                == net.minecraft.world.level.block.state.properties.BedPart.HEAD;
    }

    /**
     * Die Betten eines Gebäudes, die wirklich stehen (seit 1.0 Beta 17): die aus dem Bauplan – und für jedes, das dort fehlt, ein anderes
     * in seiner Nähe im selben Haus (der Spieler hat umgeräumt). Mehr als im Plan werden es nie; was nicht geladen ist, gilt als da.
     */
    static List<BlockPos> standingBeds(ServerLevel level, Town.Building building) {
        List<BlockPos> planned = new ArrayList<>();
        for (BlockPos local : building.bedsLocal()) {
            planned.add(building.world(local));
        }
        List<BlockPos> beds = new ArrayList<>();
        List<BlockPos> missing = new ArrayList<>();
        for (BlockPos bed : planned) {
            (!level.isLoaded(bed) || bedStands(level, bed) ? beds : missing).add(bed);
        }
        if (missing.isEmpty()) {
            return beds;
        }
        BoundingBox house = building.bounds();
        for (BlockPos gone : missing) {
            for (BlockPos p : BlockPos.withinBoxByManhattanDistance(gone, MOVED_BED, 4, MOVED_BED)) {
                if (house.isInside(p) && level.isLoaded(p) && bedStands(level, p) && !planned.contains(p) && !beds.contains(p)) {
                    beds.add(p.immutable());
                    break;
                }
            }
        }
        return beds;
    }

    /** Alle Betten der Siedlung, die wirklich stehen (ohne die Gästebetten der Herberge). */
    private static List<BlockPos> standingBeds(ServerLevel level, Town town) {
        List<BlockPos> beds = new ArrayList<>();
        for (Town.Building b : town.buildings()) {
            if (b.type() != BuildingType.INN) {
                beds.addAll(standingBeds(level, b));
            }
        }
        return beds;
    }

    /**
     * Alle paar Sekunden: Stehen die Betten noch? Hat jemand eines weggenommen, umgestellt oder zurückgebracht – oder ist eines frei,
     * während einer keins hat –, werden die Schlafplätze neu verteilt.
     */
    static void checkBeds(ServerLevel level, Town town) {
        List<BlockPos> beds = standingBeds(level, town);
        boolean changed = !beds.equals(town.beds());
        if (!changed) {
            town.setStandingBeds(beds);
            boolean free = TownLife.homeless(town) > 0 && beds.stream().anyMatch(b -> !town.bedTaken(b));
            for (Town.Resident r : town.residents()) {
                changed |= r.bed().isEmpty() ? free : level.isLoaded(r.bed().get()) && !bedStands(level, r.bed().get());
            }
        }
        if (changed) {
            assignHomes(level, town);
            Towns.of(level.getServer()).save(level.getServer());
        }
    }

    /**
     * Werkstätten und Betten verteilen (und den Bürgern mitteilen). Seit 1.0 Beta 17 mit Verstand: Wer in einer Werkstatt mit eigenem Bett
     * arbeitet (Schmied, Wirt, Holzfäller …), wohnt dort; alle anderen bekommen das freie Bett, das ihrer Arbeit am nächsten steht, und
     * die Betten einer Werkstatt bleiben nach Möglichkeit für deren Leute. Wer schon wohnt, zieht nur um, wenn in seiner eigenen
     * Werkstatt ein Bett frei ist – oder wenn sein Bett nicht mehr steht.
     */
    public static void assignHomes(ServerLevel level, Town town) {
        town.setStandingBeds(level.dimension().equals(town.dimension()) ? standingBeds(level, town) : null);
        for (Town.Resident r : town.residents()) {
            if (r.work().isPresent() && town.building(r.work().get()) == null) {
                r = r.withWork(null);   // die Werkstatt gibt es nicht mehr
                town.updateResident(r);
            }
            if (r.bed().isPresent() && level.isLoaded(r.bed().get()) && !bedStands(level, r.bed().get())) {
                r = r.withBed(null);
                town.updateResident(r);
            }
            if (r.work().isEmpty() && r.profession().workplace() != null) {
                Town.Building work = freeWorkplace(town, r.profession());
                if (work != null) {
                    town.updateResident(r.withWork(work.origin()));
                }
            }
        }
        List<BlockPos> free = new ArrayList<>();
        java.util.Map<BlockPos, BlockPos> shop = new java.util.HashMap<>();   // Bett einer Werkstatt -> Werkstatt
        for (Town.Building b : town.buildings()) {
            if (b.type() == BuildingType.INN) {
                continue;
            }
            for (BlockPos bed : standingBeds(level, b)) {
                if (b.type().jobs() > 0) {
                    shop.put(bed, b.origin());
                }
                if (!town.bedTaken(bed)) {
                    free.add(bed);
                }
            }
        }
        // erst die Leute der Werkstätten in ihre eigenen Betten …
        for (Town.Resident r : town.residents()) {
            BlockPos work = r.work().orElse(null);
            if (work == null || r.bed().isPresent() && work.equals(shop.get(r.bed().get()))) {
                continue;
            }
            for (BlockPos bed : free) {
                if (work.equals(shop.get(bed))) {
                    free.remove(bed);
                    r.bed().ifPresent(free::add);
                    town.updateResident(r.withBed(bed));
                    break;
                }
            }
        }
        // … dann alle ohne Bett in das nächste freie
        for (Town.Resident r : town.residents()) {
            if (r.bed().isPresent() || free.isEmpty()) {
                continue;
            }
            BlockPos from = r.work().orElse(town.banner());
            BlockPos best = null;
            double bestDist = Double.MAX_VALUE;
            for (BlockPos bed : free) {
                double d = bed.distSqr(from) + (shop.containsKey(bed) ? 1.0e6 : 0.0);
                if (d < bestDist) {
                    bestDist = d;
                    best = bed;
                }
            }
            if (best != null) {
                free.remove(best);
                town.updateResident(r.withBed(best));
            }
        }
        for (Town.Resident r : town.residents()) {
            if (level.getEntity(r.entity()) instanceof CitizenEntity citizen) {
                citizen.assign(town.id(), r.bed().orElse(null), r.work().orElse(null));
            }
        }
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    public enum PlaceResult {
        PLACED, NOT_OWNER, NO_TOWN, OUTSIDE, OVERLAP, UNEVEN, WATER, TIER, NOT_ENOUGH, LIMIT, UNKNOWN, FOREIGN,
        /** Hier stehen die Truhen des Lagers (seit 1.0 Beta 17): Der Baumeister räumte sie sonst weg und wartete danach für immer auf Baustoffe. */
        STORAGE,
        /** Ein solches Wunder hat die Siedlung schon (seit 2.0). */
        ONLY_ONE;

        public String key() {
            return "message.kingdomsatwar.town.place." + this.name().toLowerCase(Locale.ROOT);
        }
    }

    /** Preis eines Baus (nach der Krönung baut der König umsonst). */
    public static int buildPrice(Town town, BuildingType type, Player player) {
        if (town.crowned() && town.owner().equals(player.getUUID())) {
            return 0;
        }
        return Reputation.discounted(type.price(), Reputation.rank(player));
    }

    /** Prüft einen Bauplatz (ohne zu bezahlen); {@code PLACED} heißt: hier darf gebaut werden. */
    public static PlaceResult check(ServerLevel level, Town town, BuildingType type, int design, BlockPos origin, Rotation rotation) {
        if (town.tier().ordinal() < type.tier().ordinal()) {
            return PlaceResult.TIER;
        }
        String wonder = io.github.sirschrolli.kingdomsatwar.architect.WonderPlans.id(type);
        if (wonder != null) {
            return town.count(type) > 0 || town.projects().stream().anyMatch(p -> p.type == type) ? PlaceResult.ONLY_ONE
                    : check(level, town, io.github.sirschrolli.kingdomsatwar.architect.WonderPlans.info(wonder), origin, rotation);
        }
        return check(level, town, type.blueprint(design), origin, rotation, type.castle());
    }

    /** Prüft einen Bauplatz für einen Bauplan (Gebiet, Überschneidungen, Gelände, Zahl der Baustellen). */
    public static PlaceResult check(ServerLevel level, Town town, Blueprint plan, BlockPos origin, Rotation rotation) {
        return check(level, town, plan, origin, rotation, false);
    }

    /**
     * Wie {@link #check(ServerLevel, Town, Blueprint, BlockPos, Rotation)}; Burgbausteine ({@code castle}) stehen am Rand der
     * Siedlung – bei ihnen muss nur die Mitte im Gebiet liegen –, und sie dürfen andere Burgbausteine berühren.
     */
    private static PlaceResult check(ServerLevel level, Town town, Blueprint plan, BlockPos origin, Rotation rotation, boolean castle) {
        if (town.projects().size() >= MAX_PROJECTS) {
            return PlaceResult.LIMIT;
        }
        BoundingBox box = plan.worldBounds(origin, rotation);
        if (!level.dimension().equals(town.dimension()) || !TownEdge.allows(town.banner(), town.radius(), box, origin, castle, false)) {
            return PlaceResult.OUTSIDE;
        }
        if (town.overlaps(box, castle)) {
            return PlaceResult.OVERLAP;
        }
        if (onStorage(level, town, box)) {
            return PlaceResult.STORAGE;
        }
        // Gelände: nicht zu steil, nicht im Wasser
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        int water = 0;
        for (BlockPos column : plan.footprint()) {
            BlockPos w = Blueprint.world(origin, rotation, column);
            int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR, w.getX(), w.getZ());
            int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, w.getX(), w.getZ());
            if (surface > ground + 1) {
                water++;
            }
            min = Math.min(min, ground);
            max = Math.max(max, ground);
        }
        if (water > plan.footprint().size() / 6) {
            return PlaceResult.WATER;
        }
        // große Bauten dürfen auf etwas unebenerem Gelände stehen (das Fundament gleicht es aus)
        int slack = 5 + Math.max(box.getXSpan(), box.getZSpan()) / 12;
        if (max - min > slack || origin.getY() - min > slack) {
            return PlaceResult.UNEVEN;
        }
        return PlaceResult.PLACED;
    }

    /**
     * Prüft einen Bauplatz für einen eigenen Plan, ohne den ganzen Plan aufzubauen. Ein Bau, der nie ganz ins Gebiet der
     * Siedlung passen würde (eine große Burg), darf darüber hinausreichen: er muss das Gebiet berühren – meist steht er
     * dann gleich neben der Siedlung –, darf aber wie jeder Bau weder Banner noch Häuser überbauen und kein Gebiet einer
     * anderen Siedlung berühren. Das Gelände wird an höchstens einigen tausend Säulen der Grundfläche geprüft (nur, wo
     * die Welt schon geladen ist).
     */
    public static PlaceResult check(ServerLevel level, Town town, io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info, BlockPos origin,
            Rotation rotation) {
        if (town.projects().size() >= MAX_PROJECTS) {
            return PlaceResult.LIMIT;
        }
        BoundingBox box = info.worldBounds(origin, rotation);
        if (!level.dimension().equals(town.dimension()) || !TownEdge.allows(town.banner(), town.radius(), box, origin, false, true)) {
            return PlaceResult.OUTSIDE;
        }
        if (!TownEdge.inside(town.banner(), town.radius(), box)) {
            for (Town other : Towns.of(level.getServer()).all()) {
                if (other != town && other.dimension().equals(level.dimension()) && touches(box, other.banner(), other.radius())) {
                    return PlaceResult.FOREIGN;
                }
            }
        }
        if (town.overlaps(box)) {
            return PlaceResult.OVERLAP;
        }
        if (onStorage(level, town, box)) {
            return PlaceResult.STORAGE;
        }
        io.github.sirschrolli.kingdomsatwar.architect.PlanScan scan = io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary.scan(info.id());
        if (scan == null) {
            return PlaceResult.UNKNOWN;
        }
        // Gelände: nicht zu steil, nicht im Wasser
        int stride = Math.max(1, (int) Math.sqrt(scan.sizeX * (double) scan.sizeZ / 4096.0));
        int ox = (scan.sizeX - 1) / 2;
        int oz = (scan.sizeZ - 1) / 2;
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        int columns = 0;
        int water = 0;
        for (int gz = 0; gz < scan.sizeZ; gz += stride) {
            for (int gx = 0; gx < scan.sizeX; gx += stride) {
                if (!scan.footprintColumn(gx, gz)) {
                    continue;
                }
                BlockPos w = Blueprint.world(origin, rotation, new BlockPos(gx - ox, 0, gz - oz));
                if (!level.hasChunkAt(w)) {
                    continue;
                }
                int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR, w.getX(), w.getZ());
                int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, w.getX(), w.getZ());
                columns++;
                if (surface > ground + 1) {
                    water++;
                }
                min = Math.min(min, ground);
                max = Math.max(max, ground);
            }
        }
        if (columns > 0 && water > columns / 6) {
            return PlaceResult.WATER;
        }
        int slack = 5 + Math.max(box.getXSpan(), box.getZSpan()) / 12;
        if (columns > 0 && (max - min > slack || origin.getY() - min > slack)) {
            return PlaceResult.UNEVEN;
        }
        return PlaceResult.PLACED;
    }

    /** Steht auf diesem Bauplatz eine Truhe oder ein Fass des Lagers? */
    private static boolean onStorage(ServerLevel level, Town town, BoundingBox box) {
        for (BlockPos chest : TownStorage.containers(level, town)) {
            if (box.isInside(chest)) {
                return true;
            }
        }
        return false;
    }

    /** Berührt ein Bereich den Kreis um einen Punkt? */
    static boolean touches(BoundingBox box, BlockPos center, int radius) {
        long dx = center.getX() - Math.max(box.minX(), Math.min(center.getX(), box.maxX()));
        long dz = center.getZ() - Math.max(box.minZ(), Math.min(center.getZ(), box.maxZ()));
        return dx * dx + dz * dz <= (long) radius * radius;
    }

    /** Richtet eine Baustelle ein (bezahlt den Bau; erster Entwurf); der Baumeister beginnt dann zu bauen. */
    public static PlaceResult placeProject(ServerPlayer player, BuildingType type, BlockPos origin, Rotation rotation) {
        return placeProject(player, type, 0, origin, rotation);
    }

    /** Richtet eine Baustelle für einen Entwurf ein (bezahlt den Bau); der Baumeister beginnt dann zu bauen. */
    public static PlaceResult placeProject(ServerPlayer player, BuildingType type, int design, BlockPos origin, Rotation rotation) {
        ServerLevel level = player.level();
        Towns towns = Towns.of(level.getServer());
        Town town = towns.managedAt(player.getUUID(), level.dimension(), origin);
        if (town == null) {
            return PlaceResult.NO_TOWN;
        }
        if (!town.dimension().equals(level.dimension())) {
            return PlaceResult.OUTSIDE;
        }
        if (type.castle()) {
            // ein Burgbaustein rastet im Raster um das Banner ein und dreht sich selbst
            CastleGrid.Spot spot = CastleGrid.snap(design, origin, town.banner(), CastleGrid.level(town), player.getX(), player.getZ());
            origin = spot.origin();
            rotation = spot.rotation();
        }
        PlaceResult result = check(level, town, type, design, origin, rotation);
        if (result != PlaceResult.PLACED) {
            return result;
        }
        int price = buildPrice(town, type, player);
        if (!Coins.pay(player, price)) {
            return PlaceResult.NOT_ENOUGH;
        }
        String wonder = io.github.sirschrolli.kingdomsatwar.architect.WonderPlans.id(type);
        Town.Project project = wonder == null ? new Town.Project(type, origin, rotation, 0, design) : new Town.Project(type, origin, rotation, 0, 0, wonder);
        project.fast = wonder != null;                                                         // (ein Wunder entsteht gleich abschnittsweise)
        town.addProject(project);
        towns.save(level.getServer());
        level.playSound(null, origin, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0f, 0.8f);
        boolean builder = town.count(Profession.BUILDER) > 0;
        player.sendSystemMessage(Component.translatable(builder ? "message.kingdomsatwar.town.project_started"
                : "message.kingdomsatwar.town.project_no_builder", Component.translatable(type.translationKey())).withStyle(
                builder ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        if (type.costsMaterials()) {
            // was der Bau an Baustoffen braucht und was davon im Lager liegt
            int[] costs = type.costs(design);
            int[] stock = TownStorage.counts(level, town);
            Component[] parts = new Component[Material.values().length];
            for (Material m : Material.values()) {
                parts[m.ordinal()] = Component.translatable("message.kingdomsatwar.town.material", costs[m.ordinal()],
                        Component.translatable(m.translationKey()), stock[m.ordinal()])
                        .withStyle(stock[m.ordinal()] >= costs[m.ordinal()] ? ChatFormatting.GRAY : ChatFormatting.RED);
            }
            player.sendSystemMessage(Component.translatable(TownStorage.exists(level, town) ? "message.kingdomsatwar.town.materials"
                    : "message.kingdomsatwar.town.materials_no_storage", parts[0], parts[1], parts[2]).withStyle(ChatFormatting.GRAY));
        }
        return PlaceResult.PLACED;
    }

    /** Preis eines Baus nach eigenem Plan (nach der Krönung baut der König umsonst). */
    public static int buildPrice(Town town, io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info, Player player) {
        if (town.crowned() && town.owner().equals(player.getUUID())) {
            return 0;
        }
        return Reputation.discounted(info.price(), Reputation.rank(player));
    }

    /** Der Name einer Baustelle: der Name des eigenen Plans oder der Gebäudeart. */
    public static Component name(Town.Project project) {
        io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info = project.info();
        return info != null && !project.type.wonder() ? Component.literal(info.name()) : Component.translatable(project.type.translationKey());
    }

    /**
     * Richtet eine Baustelle nach einem eigenen Bauplan ein (Dragon Architect; bezahlt den Bau). Der Baumeister holt die
     * Baustoffe und kostbaren Blöcke aus dem Lager.
     */
    public static PlaceResult placeCustom(ServerPlayer player, io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info, BlockPos origin,
            Rotation rotation) {
        ServerLevel level = player.level();
        Towns towns = Towns.of(level.getServer());
        Town town = towns.managedAt(player.getUUID(), level.dimension(), origin);
        if (town == null) {
            return PlaceResult.NO_TOWN;
        }
        if (!town.dimension().equals(level.dimension())) {
            return PlaceResult.OUTSIDE;
        }
        if (info.costs().blocks() <= 0 || io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary.scan(info.id()) == null) {
            return PlaceResult.UNKNOWN;
        }
        PlaceResult result = check(level, town, info, origin, rotation);
        if (result != PlaceResult.PLACED) {
            return result;
        }
        int price = buildPrice(town, info, player);
        if (!Coins.pay(player, price)) {
            return PlaceResult.NOT_ENOUGH;
        }
        Town.Project project = new Town.Project(BuildingType.CUSTOM, origin, rotation, 0, 0, info.id());
        // große Bauten gleich abschnittsweise
        project.fast = info.costs().blocks() >= FAST_FROM || SiteSections.large(info);
        town.addProject(project);
        towns.save(level.getServer());
        level.playSound(null, origin, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0f, 0.8f);
        boolean builder = town.count(Profession.BUILDER) > 0;
        player.sendSystemMessage(Component.translatable(builder ? "message.kingdomsatwar.town.project_started"
                : "message.kingdomsatwar.town.project_no_builder", Component.literal(info.name())).withStyle(
                builder ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        int[] stock = TownStorage.counts(level, town);
        Component[] parts = new Component[Material.values().length];
        for (Material m : Material.values()) {
            int need = info.costs().units(m);
            parts[m.ordinal()] = Component.translatable("message.kingdomsatwar.town.material", need, Component.translatable(m.translationKey()),
                    stock[m.ordinal()]).withStyle(stock[m.ordinal()] >= need ? ChatFormatting.GRAY : ChatFormatting.RED);
        }
        player.sendSystemMessage(Component.translatable(TownStorage.exists(level, town) ? "message.kingdomsatwar.town.materials"
                : "message.kingdomsatwar.town.materials_no_storage", parts[0], parts[1], parts[2]).withStyle(ChatFormatting.GRAY));
        for (io.github.sirschrolli.kingdomsatwar.architect.PlanInfo.Precious p : info.costs().precious()) {
            int have = TownStorage.count(level, town, p.item());
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.town.precious", p.count(), new net.minecraft.world.item.ItemStack(p.item()).getHoverName(), have)
                    .withStyle(have >= p.count() ? ChatFormatting.GRAY : ChatFormatting.RED));
        }
        return PlaceResult.PLACED;
    }

    /** Ab so vielen Blöcken baut der Baumeister einen eigenen Plan von Anfang an abschnittsweise. */
    public static final int FAST_FROM = 1500;

    /** Schaltet die Bauweise einer Baustelle um (Block für Block ↔ abschnittsweise). */
    public static void toggleFast(ServerPlayer player, Town town, int index) {
        if (!town.mayManage(player.getUUID()) || index < 0 || index >= town.projects().size()) {
            return;
        }
        Town.Project project = town.projects().get(index);
        project.fast = !project.fast;
        Towns.of(player.level().getServer()).save(player.level().getServer());
    }

    /**
     * Zieht eine Baustelle vor (seit 1.0 Beta 17): Der Baumeister macht weiter eine nach der anderen fertig – aber welche als Nächste
     * drankommt, bestimmt der Spieler. Gibt zurück, ob sich etwas geändert hat.
     */
    public static boolean prefer(ServerPlayer player, Town town, int index) {
        if (!town.mayManage(player.getUUID()) || index <= 0 || index >= town.projects().size() || !town.prefer(town.projects().get(index))) {
            return false;
        }
        Towns.of(player.level().getServer()).save(player.level().getServer());
        return true;
    }

    /** Der Name eines Gebäudes: der Name des eigenen Plans, der Burgbaustein oder die Gebäudeart. */
    public static Component name(Town.Building building) {
        io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info = building.info();
        return info != null && !building.type().wonder() ? Component.literal(info.name())
                : Component.translatable(building.type().castle() ? building.type().designKey(building.design()) : building.type().translationKey());
    }

    /** Eine Baustelle ist fertig: wird zum Gebäude, Betten und Werkstätten werden verteilt. */
    public static void completeProject(ServerLevel level, Town town, Town.Project project) {
        if (!town.projects().contains(project)) {
            return;
        }
        town.removeProject(project);
        clearScaffolds(level, project.bounds());
        if (project.kind() != Town.Kind.BUILD) {
            // ausgebessert oder abgerissen (seit 1.0 Beta 17)
            boolean torn = project.kind().tearsDown();
            if (torn) {
                Upkeep.tidy(level, project);
            }
            Upkeep.forget(town, project.origin);
            assignHomes(level, town);
            Towns.of(level.getServer()).save(level.getServer());
            level.playSound(null, project.origin, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.8f, torn ? 0.7f : 1.0f);
            tell(level, town, Component.translatable(torn ? "message.kingdomsatwar.town.torn_down" : "message.kingdomsatwar.town.repaired",
                    name(project), Component.literal(town.name())).withStyle(ChatFormatting.GREEN));
            return;
        }
        touchUp(level, project);
        town.addBuilding(project.building());
        assignHomes(level, town);
        Towns.of(level.getServer()).save(level.getServer());
        BlockPos door = Blueprint.world(project.origin, project.rotation, project.entranceLocal());
        celebrate(level, door);
        if (project.type == BuildingType.BARRACKS) {
            // die Garnison zieht vor die neue Kaserne
            for (io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity soldier : level.getEntitiesOfClass(
                    io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity.class, new net.minecraft.world.phys.AABB(town.banner())
                            .inflate(town.radius() + 32.0), s -> s.getOwnerId() != null && town.mayManage(s.getOwnerId()) && !s.isOnCampaign())) {
                io.github.sirschrolli.kingdomsatwar.army.Garrison.station(soldier);
            }
        }
        tell(level, town, Component.translatable("message.kingdomsatwar.town.project_done",
                name(project), Component.literal(town.name())).withStyle(ChatFormatting.GREEN));
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(town.owner());
        if (owner != null) {
            Reputation.add(owner, Reputation.BUILDING);
        }
    }

    /**
     * Der letzte Rundgang des Baumeisters (seit 1.0 Beta 16): Was beim Bauen wieder abgefallen ist – ein Schild, dessen Wand erst später
     * stand, eine Fackel –, kommt zurück, bevor das Gebäude fertig ist. Nur wenige Blöcke und nichts Kostbares: Wer der Baustelle etwas
     * weggenommen hat, bekommt es nicht geschenkt. Gibt zurück, wie viele Blöcke es waren.
     */
    public static int touchUp(ServerLevel level, Town.Project project) {
        if (project.sectioned()) {
            SiteSections site = project.site();
            io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info = project.info();
            return site == null || info == null ? 0 : site.touchUp(level, Math.max(8, info.costs().blocks() / 100));
        }
        java.util.List<Blueprint.Step> steps = project.steps();
        int limit = Math.max(8, steps.size() / 50);
        int fixed = 0;
        for (Blueprint.Step step : steps) {
            if (step.foundation() || step.state().isAir() || !level.isLoaded(step.pos()) || !Blueprint.needsWork(level, step)
                    || Town.Project.precious(project, step) != null) {
                continue;
            }
            if (++fixed > limit) {
                return limit;
            }
            Blueprint.apply(level, step);
        }
        return fixed;
    }

    /** Richtet eine Baustelle ohne Preis und ohne Prüfung der Stufe ein (Befehle, Tests). */
    public static Town.Project startProject(ServerLevel level, Town town, BuildingType type, BlockPos origin, Rotation rotation) {
        return startProject(level, town, type, 0, origin, rotation);
    }

    /** Richtet eine Baustelle nach einem eigenen Plan ein, ohne Preis und ohne Prüfung (Befehle, Tests, Vorführungen). */
    public static Town.Project startCustom(ServerLevel level, Town town, io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info,
            BlockPos origin, Rotation rotation) {
        Town.Project project = new Town.Project(BuildingType.CUSTOM, origin, rotation, 0, 0, info.id());
        project.fast = info.costs().blocks() >= FAST_FROM || SiteSections.large(info);
        town.addProject(project);
        Towns.of(level.getServer()).save(level.getServer());
        return project;
    }

    /** Wie {@link #startProject(ServerLevel, Town, BuildingType, BlockPos, Rotation)}, für einen bestimmten Entwurf. */
    public static Town.Project startProject(ServerLevel level, Town town, BuildingType type, int design, BlockPos origin, Rotation rotation) {
        Town.Project project = new Town.Project(type, origin, rotation, 0, design);
        town.addProject(project);
        Towns.of(level.getServer()).save(level.getServer());
        return project;
    }

    /**
     * Räumt die Baugerüste rund um eine Baustelle weg (fertig gebaut oder abgebrochen). Auch bei einer ganzen Burg schnell:
     * Lagen der Chunks, in denen kein Gerüst vorkommt, werden übersprungen.
     */
    public static void clearScaffolds(ServerLevel level, net.minecraft.world.level.levelgen.structure.BoundingBox bounds) {
        var box = bounds.inflatedBy(6, 0, 6);
        net.minecraft.world.level.block.state.BlockState scaffold =
                io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.BUILDER_SCAFFOLD.get().defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunk(cx, cz);
                for (int y = box.maxY() + 6; y >= box.minY() - 2; y--) {
                    int si = chunk.getSectionIndex(y);
                    if (si < 0 || si >= chunk.getSectionsCount() || !chunk.getSection(si).maybeHas(st -> st.is(scaffold.getBlock()))) {
                        y &= ~15; // weiter mit der Lage darunter
                        continue;
                    }
                    for (int z = Math.max(box.minZ(), cz << 4); z <= Math.min(box.maxZ(), (cz << 4) + 15); z++) {
                        for (int x = Math.max(box.minX(), cx << 4); x <= Math.min(box.maxX(), (cx << 4) + 15); x++) {
                            pos.set(x, y, z);
                            if (level.getBlockState(pos).is(scaffold.getBlock())) {
                                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                                        net.minecraft.world.level.block.Block.UPDATE_ALL);
                            }
                        }
                    }
                }
            }
        }
    }

    /** Baut einen Plan sofort (Kreativmodus, Befehle, Tests). */
    public static void buildInstantly(ServerLevel level, Town town, BuildingType type, BlockPos origin, Rotation rotation) {
        buildInstantly(level, town, type, 0, origin, rotation);
    }

    /** Baut einen Entwurf sofort. */
    public static void buildInstantly(ServerLevel level, Town town, BuildingType type, int design, BlockPos origin, Rotation rotation) {
        type.blueprint(design).placeAll(level, origin, rotation);
        String wonder = io.github.sirschrolli.kingdomsatwar.architect.WonderPlans.id(type);
        town.addBuilding(wonder == null ? new Town.Building(type, origin, rotation, design).withPrint(Upkeep.print(type, design))
                : new Town.Building(type, origin, rotation, 0, java.util.Optional.of(wonder), 0));
        assignHomes(level, town);
        Towns.of(level.getServer()).save(level.getServer());
    }

    public static void cancelProject(ServerPlayer player, Town town, int index) {
        if (!town.mayManage(player.getUUID()) || index < 0 || index >= town.projects().size()) {
            return;
        }
        Town.Project project = town.projects().get(index);
        town.removeProject(project);
        clearScaffolds(player.level(), project.bounds());
        if (project.kind() != Town.Kind.BUILD) {
            // Reparatur und Abriss kosten keine Münzen; was beim Abriss noch steht, gehört wieder zur Siedlung (und lässt sich ausbessern)
            if (project.kind() == Town.Kind.DEMOLISH) {
                town.addBuilding(project.building());
                Upkeep.forget(town, project.origin);
                assignHomes(player.level(), town);
            }
            Towns.of(player.level().getServer()).save(player.level().getServer());
            return;
        }
        // halbe Rückzahlung, wenn noch nichts gebaut ist sogar ganz (vom Preis, den der Spieler heute zahlen würde)
        io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info = project.info();
        int price = info != null && !project.type.wonder() ? buildPrice(town, info, player) : project.custom != null && !project.type.wonder() ? 0 : buildPrice(town, project.type, player);
        boolean started = project.started();
        Coins.give(player, started ? price / 2 : price);
        if (started && !Upkeep.large(project.building())) {
            // seit 1.0 Beta 17: Der halbfertige Bau bleibt nicht als Ruine stehen – der Baumeister räumt ihn weg (die Hälfte der
            // Baustoffe kommt zurück). Wer das auch noch abbricht, behält ihn, wie er ist.
            Town.Project clear = Town.Project.at(project.building(), Town.Kind.CLEAR);
            if (clear.steps().stream().anyMatch(s -> player.level().isLoaded(s.pos()) && clear.needsWork(player.level(), s))) {
                town.addProject(clear);
            } else {
                Upkeep.tidy(player.level(), clear); // erst das Fundament lag: wieder Gras darüber
            }
        }
        Towns.of(player.level().getServer()).save(player.level().getServer());
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static void celebrate(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.0f, 1.0f);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 24, 1.2, 1.0, 1.2, 0.0);
        level.sendParticles(ParticleTypes.FIREWORK, pos.getX() + 0.5, pos.getY() + 2.5, pos.getZ() + 0.5, 30, 0.6, 0.8, 0.6, 0.08);
    }

    /** Ein freier Platz neben dem Banner. */
    private static Vec3 spotNear(ServerLevel level, BlockPos banner) {
        for (int r = 1; r <= 4; r++) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int dy : new int[] {0, 1, -1}) {
                    BlockPos p = banner.relative(d, r).above(dy);
                    if (level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)
                            && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                            && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) {
                        return Vec3.atBottomCenterOf(p);
                    }
                }
            }
        }
        return Vec3.atBottomCenterOf(banner.above());
    }

    /** Löst eine Siedlung auf: die Bürger gehen, die Gebäude bleiben stehen (für Befehle und Tests). */
    public static void disband(MinecraftServer server, Town town) {
        ServerLevel level = server.getLevel(town.dimension());
        Towns towns = Towns.of(server);
        towns.remove(town);
        // ihr abgestecktes Land gibt es nicht mehr (seit 3.0.1; die Steine bleiben stehen)
        io.github.sirschrolli.kingdomsatwar.war.TownLand.forget(server, town.id());
        // und ihre Bündnisse, Fehden und Lehen (seit 3.0.3)
        io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.forget(server, town.id());
        // und wie sie regiert wurde (seit 3.0.4)
        io.github.sirschrolli.kingdomsatwar.war.Reign.forget(server, town.id());
        if (level != null) {
            for (Town.Resident r : town.residents()) {
                if (level.getEntity(r.entity()) instanceof CitizenEntity citizen) {
                    citizen.discard();
                }
            }
        }
        towns.save(server);
    }

    /** Für Befehle und Tests: das Lebewesen eines Bürgers (wenn geladen). */
    public static @Nullable CitizenEntity citizen(ServerLevel level, java.util.UUID id) {
        Entity e = level.getEntity(id);
        return e instanceof CitizenEntity c ? c : null;
    }
}
