package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.BorderStoneBlock;
import io.github.sirschrolli.kingdomsatwar.block.entity.BorderStoneBlockEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.registry.Borders;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastlePlan;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * Das eigene Land (seit 3.0.1): Wer eine Siedlung regiert, steckt mit Grenzsteinen ihr Land ab. Ab {@value #MIN_STONES} Steinen ist
 * das Land die Fläche innerhalb der Steine (ihre Hülle); der Umkreis der Siedlung gehört immer dazu. Die Steine stehen höchstens
 * {@link #reach} Blöcke vom Stadtbanner (je größer die Siedlung, desto weiter), es sind höchstens {@value #MAX_STONES}.
 *
 * <p>Wessen Land es war, zählt: Ein Reich, das der Spieler erobert hat, gibt sein Land her; ein fremdes Reich nimmt es als
 * <b>Landnahme</b> und liegt danach mit ihm im Krieg – er wird gewarnt und muss den Stein ein zweites Mal setzen. Was andere erobert
 * oder abgesteckt haben, bleibt deren Land, und dicht an einer Burg steckt niemand Land ab.
 *
 * <p>Im eigenen Land liest jeder, wessen Land es ist; die Dörfer darin zeigen das Wappen des Spielers und geben ihm Rabatt wie ein
 * erobertes Reich; die Wachen melden Eindringlinge ({@link LandWatch}). Wer einen Grenzstein in der Hand hält, sieht die Grenzen
 * seines Landes und wie weit er gehen darf.
 */
public final class TownLand {
    public static final int MIN_STONES = 3;
    public static final int MAX_STONES = 16;
    /** Ein Morgen Land: so viele Quadratblöcke (ein Viertel Hektar). */
    public static final int MORGEN = 2500;
    /** So lange gilt die Warnung vor der Landnahme (Ticks): wer den Stein in dieser Zeit noch einmal setzt, nimmt das Land. */
    private static final long CONFIRM = 1200L;
    /** So nah an einer fremden Burg (über ihren Bauplatz hinaus) steckt niemand Land ab. */
    private static final int CASTLE_MARGIN = 32;

    private TownLand() {}

    /** Wie weit die Grenzsteine vom Stadtbanner stehen dürfen: vom Lager 80 bis zur Stadt 208 Blöcke. */
    public static int reach(Town town) {
        return switch (town.tier()) {
            case CAMP -> 80;
            case HAMLET -> 112;
            case VILLAGE -> 144;
            case MARKET_TOWN -> 176;
            case CITY -> 208;
        };
    }

    /** So viele Blöcke weiter reicht das Land je Landgeschenk eines Reichs (seit 2.0: Wer ihm half, einen Krieg zu gewinnen), höchstens dreimal. */
    public static final int GIFT = 24;

    public static int reach(MinecraftServer server, Town town) {
        return reach(town) + GIFT * Math.min(io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.GIFTS, io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.gifts(server.overworld(), town.owner()));
    }

    // =====================================================================================
    // Speicher und Hülle
    // =====================================================================================

    private static Map<UUID, List<BlockPos>> lands(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.TOWN_LANDS);
    }

    private static void save(MinecraftServer server, Map<UUID, List<BlockPos>> lands) {
        server.overworld().setData(ModAttachments.TOWN_LANDS, Map.copyOf(lands));
    }

    /** Die Grenzsteine einer Siedlung (in der Reihenfolge, in der sie gesetzt wurden). */
    public static List<BlockPos> stones(MinecraftServer server, UUID town) {
        return lands(server).getOrDefault(town, List.of());
    }

    /** Die Hülle der Grenzsteine: ein Vieleck gegen den Uhrzeigersinn (x nach rechts, z nach oben gedacht). */
    public record Hull(double[] xs, double[] zs) {
        public boolean contains(double x, double z) {
            int n = this.xs.length;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                double cross = (this.xs[j] - this.xs[i]) * (z - this.zs[i]) - (this.zs[j] - this.zs[i]) * (x - this.xs[i]);
                if (cross < -1.0e-9) {
                    return false;
                }
            }
            return true;
        }

        /** Fläche in Quadratblöcken. */
        public double area() {
            double sum = 0.0;
            int n = this.xs.length;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                sum += this.xs[i] * this.zs[j] - this.xs[j] * this.zs[i];
            }
            return Math.abs(sum) / 2.0;
        }

        public int size() {
            return this.xs.length;
        }
    }

    /** Die konvexe Hülle (monotone Kette); weniger als drei Ecken: {@code null}. */
    public static @Nullable Hull hullOf(List<BlockPos> stones) {
        if (stones.size() < MIN_STONES) {
            return null;
        }
        double[][] points = new double[stones.size()][];
        for (int i = 0; i < stones.size(); i++) {
            points[i] = new double[] {stones.get(i).getX() + 0.5, stones.get(i).getZ() + 0.5};
        }
        Arrays.sort(points, (a, b) -> a[0] != b[0] ? Double.compare(a[0], b[0]) : Double.compare(a[1], b[1]));
        double[][] hull = new double[points.length * 2][];
        int k = 0;
        for (double[] p : points) {
            while (k >= 2 && cross(hull[k - 2], hull[k - 1], p) <= 0) {
                k--;
            }
            hull[k++] = p;
        }
        for (int i = points.length - 2, t = k + 1; i >= 0; i--) {
            double[] p = points[i];
            while (k >= t && cross(hull[k - 2], hull[k - 1], p) <= 0) {
                k--;
            }
            hull[k++] = p;
        }
        int n = k - 1;
        if (n < 3) {
            return null;
        }
        double[] xs = new double[n];
        double[] zs = new double[n];
        for (int i = 0; i < n; i++) {
            xs[i] = hull[i][0];
            zs[i] = hull[i][1];
        }
        return new Hull(xs, zs);
    }

    private static double cross(double[] o, double[] a, double[] b) {
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
    }

    /** Zwischengespeicherte Hüllen: je Siedlung die Steine, aus denen sie gerechnet wurde. */
    private static final Map<UUID, Object[]> HULLS = new HashMap<>();

    /** Die Hülle des Landes einer Siedlung ({@code null}: noch keine drei Steine). */
    public static @Nullable Hull hull(MinecraftServer server, UUID town) {
        List<BlockPos> stones = stones(server, town);
        Object[] cached = HULLS.get(town);
        if (cached != null && cached[0] == stones) {
            return (Hull) cached[1];
        }
        Hull hull = hullOf(stones);
        HULLS.put(town, new Object[] {stones, hull});
        return hull;
    }

    /** Gehört der Ort zum Land der Siedlung (ihr Umkreis oder die Hülle ihrer Grenzsteine)? */
    public static boolean contains(MinecraftServer server, Town town, ResourceKey<Level> dimension, BlockPos pos) {
        if (town.contains(dimension, pos)) {
            return true;
        }
        if (!dimension.equals(town.dimension())) {
            return false;
        }
        Hull hull = hull(server, town.id());
        return hull != null && hull.contains(pos.getX() + 0.5, pos.getZ() + 0.5);
    }

    /** Die Siedlung, zu deren Land der Ort gehört (ihr Umkreis zuerst, dann die abgesteckten Länder) – oder {@code null}. */
    public static @Nullable Town at(ServerLevel level, BlockPos pos) {
        Towns towns = Towns.of(level.getServer());
        Town near = towns.at(level.dimension(), pos);
        if (near != null) {
            return near;
        }
        for (Map.Entry<UUID, List<BlockPos>> entry : lands(level.getServer()).entrySet()) {
            if (entry.getValue().size() < MIN_STONES) {
                continue;
            }
            Town town = towns.byId(entry.getKey());
            if (town != null && level.dimension().equals(town.dimension())) {
                Hull hull = hull(level.getServer(), town.id());
                if (hull != null && hull.contains(pos.getX() + 0.5, pos.getZ() + 0.5)) {
                    return town;
                }
            }
        }
        return null;
    }

    /** Wie groß das abgesteckte Land ist (in Morgen, gerundet; ohne Hülle: 0). */
    public static int morgen(MinecraftServer server, UUID town) {
        Hull hull = hull(server, town);
        return hull == null ? 0 : (int) Math.round(hull.area() / MORGEN);
    }

    // =====================================================================================
    // Steine setzen und verlieren
    // =====================================================================================

    /** Wer gerade vor einer Landnahme gewarnt wurde: Reich und Spielzeit (nicht gespeichert). */
    private record Warning(Realm realm, long time) {}

    private static final Map<UUID, Warning> WARNINGS = new HashMap<>();

    /**
     * Ein Spieler hat einen Grenzstein gesetzt: Gehört er zum Land seiner Siedlung, zeigt seine Vorderseite ins Land und seine
     * Rückseite das Wappen des Nachbarn; sonst kommt er zurück in die Tasche (mit dem Grund).
     */
    public static void place(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack stack) {
        MinecraftServer server = level.getServer();
        Towns towns = Towns.of(server);
        Town town = towns.ruledBy(player.getUUID());
        Component refusal = refusal(player, level, pos, town);
        if (refusal != null || town == null) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            if (!player.hasInfiniteMaterials()) {
                player.getInventory().placeItemBackInInventory(new ItemStack(Borders.BORDER_STONE.get()), Prediction.SERVER_ONLY);
            }
            if (refusal != null) {
                player.sendSystemMessage(refusal);
            }
            return;
        }
        Map<UUID, List<BlockPos>> lands = new HashMap<>(lands(server));
        List<BlockPos> stones = new ArrayList<>(lands.getOrDefault(town.id(), List.of()));
        boolean hadLand = stones.size() >= MIN_STONES;
        stones.add(pos.immutable());
        lands.put(town.id(), List.copyOf(stones));
        save(server, lands);
        // die Vorderseite schaut ins eigene Land (zum Stadtbanner), die Rückseite trägt das Wappen des Nachbarn
        double dx = town.banner().getX() - pos.getX();
        double dz = town.banner().getZ() - pos.getZ();
        Direction inward = Math.abs(dx) >= Math.abs(dz) ? (dx >= 0 ? Direction.EAST : Direction.WEST) : (dz >= 0 ? Direction.SOUTH : Direction.NORTH);
        level.setBlock(pos, level.getBlockState(pos).setValue(BorderStoneBlock.FACING, inward), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof BorderStoneBlockEntity stone) {
            stone.setTown(town.id());
            stone.setSides(BorderStoneBlockEntity.townSide(town.id()), neighbour(level, town, pos, dx, dz));
        }
        int count = stones.size();
        if (count < MIN_STONES) {
            player.sendSystemMessage(Component.translatable("border.kingdomsatwar.placed_more", count, MIN_STONES - count)
                    .withStyle(ChatFormatting.YELLOW));
        } else {
            int morgen = morgen(server, town.id());
            if (!hadLand) {
                player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
                player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("border.kingdomsatwar.land_title")
                        .withStyle(ChatFormatting.GOLD)));
                player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("border.kingdomsatwar.land_subtitle",
                        town.name(), morgen)));
                level.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1.1f);
            }
            player.sendSystemMessage(Component.translatable("border.kingdomsatwar.placed", count, MAX_STONES, morgen).withStyle(ChatFormatting.GREEN));
            io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "kingdoms/own_land");
        }
        level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1.0f, 0.7f);
        KingdomsAtWar.LOGGER.info("{} setzt einen Grenzstein für {} ({} Steine)", player.getName().getString(), town.name(), count);
    }

    /** Warum der Stein hier nicht stehen darf ({@code null}: er darf). Bei einer Landnahme wird gewarnt – oder sie geschieht. */
    private static @Nullable Component refusal(ServerPlayer player, ServerLevel level, BlockPos pos, @Nullable Town town) {
        MinecraftServer server = level.getServer();
        if (town == null) {
            return Component.translatable("border.kingdomsatwar.no_town").withStyle(ChatFormatting.RED);
        }
        if (!town.hasBanner() || !level.dimension().equals(town.dimension())) {
            return Component.translatable("border.kingdomsatwar.other_world", town.name()).withStyle(ChatFormatting.RED);
        }
        double dx = pos.getX() - town.banner().getX();
        double dz = pos.getZ() - town.banner().getZ();
        int far = reach(server, town);
        if (dx * dx + dz * dz > (double) far * far) {
            return Component.translatable("border.kingdomsatwar.too_far", far, town.name()).withStyle(ChatFormatting.RED);
        }
        if (stones(server, town.id()).size() >= MAX_STONES) {
            return Component.translatable("border.kingdomsatwar.too_many", MAX_STONES).withStyle(ChatFormatting.RED);
        }
        Town other = at(level, pos);
        if (other != null && other != town) {
            return Component.translatable("border.kingdomsatwar.foreign_town", other.name(), other.ownerName()).withStyle(ChatFormatting.RED);
        }
        if (level.dimension() != Level.OVERWORLD) {
            return null;
        }
        Realm realm = RealmMap.owner(level, pos);
        RealmState state = RealmState.of(level);
        BlockPos castle = state.castle(realm);
        UUID conqueror = state.isConquered(realm) ? state.conqueror(realm) : null;
        boolean ours = conqueror != null && Towns.of(server).allied(conqueror, player.getUUID());
        if (castle != null && !ours) {
            double cx = pos.getX() - castle.getX();
            double cz = pos.getZ() - castle.getZ();
            int keep = CastlePlan.of(realm).reach() + CASTLE_MARGIN;
            if (cx * cx + cz * cz < (double) keep * keep) {
                return Component.translatable("border.kingdomsatwar.castle", realm.displayName()).withStyle(ChatFormatting.RED);
            }
        }
        if (ours) {
            return null;
        }
        if (state.isConquered(realm)) {
            return Component.translatable("border.kingdomsatwar.conquered_by_other", realm.displayName()).withStyle(ChatFormatting.RED);
        }
        if (state.atWar(realm, player.getUUID())) {
            return null;
        }
        // seit 2.0, Teil 10: Dieses Reich hat ihm Land geschenkt – kein Grund für einen Krieg
        if (io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.granted(level, realm, town.owner()) || io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.granted(level, realm, player.getUUID())) {
            return null;
        }
        long now = level.getGameTime();
        Warning warning = WARNINGS.get(player.getUUID());
        if (warning != null && warning.realm() == realm && now - warning.time() < CONFIRM) {
            // die Landnahme: das Reich liegt nun mit dem Spieler (und dem Herrn der Siedlung) im Krieg
            WARNINGS.remove(player.getUUID());
            Diplomacy.war(level, realm, player.getUUID());
            Diplomacy.war(level, realm, town.owner());
            player.sendSystemMessage(Component.translatable("border.kingdomsatwar.seized", realm.displayName()).withStyle(ChatFormatting.RED));
            level.playSound(null, pos, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.4f, 1.0f);
            return null;
        }
        WARNINGS.put(player.getUUID(), new Warning(realm, now));
        return Component.translatable("border.kingdomsatwar.seize_warning", realm.displayName()).withStyle(ChatFormatting.GOLD);
    }

    /** Wessen Land jenseits des Steins liegt: ein anderes abgestecktes Land oder das Reich (in anderen Welten niemand). */
    private static String neighbour(ServerLevel level, Town town, BlockPos pos, double towardX, double towardZ) {
        double length = Math.max(1.0, Math.sqrt(towardX * towardX + towardZ * towardZ));
        BlockPos outside = pos.offset((int) Math.round(-towardX / length * 6.0), 0, (int) Math.round(-towardZ / length * 6.0));
        Town other = at(level, outside);
        if (other != null && other != town) {
            return BorderStoneBlockEntity.townSide(other.id());
        }
        return level.dimension() == Level.OVERWORLD ? RealmMap.owner(level, outside).id() : "";
    }

    /** Ein Stein ist fort (abgebaut, gesprengt): Er gehört nicht mehr zum Land. */
    public static void removed(ServerLevel level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        Map<UUID, List<BlockPos>> lands = lands(server);
        for (Map.Entry<UUID, List<BlockPos>> entry : lands.entrySet()) {
            if (!entry.getValue().contains(pos)) {
                continue;
            }
            Town town = Towns.of(server).byId(entry.getKey());
            if (town != null && !level.dimension().equals(town.dimension())) {
                continue;
            }
            Map<UUID, List<BlockPos>> updated = new HashMap<>(lands);
            List<BlockPos> stones = new ArrayList<>(entry.getValue());
            stones.remove(pos);
            if (stones.isEmpty()) {
                updated.remove(entry.getKey());
            } else {
                updated.put(entry.getKey(), List.copyOf(stones));
            }
            save(server, updated);
            if (town != null) {
                ServerPlayer owner = server.getPlayerList().getPlayer(town.owner());
                if (owner != null) {
                    owner.sendSystemMessage(Component.translatable(stones.size() >= MIN_STONES ? "border.kingdomsatwar.lost"
                            : "border.kingdomsatwar.lost_land", town.name(), stones.size()).withStyle(ChatFormatting.GOLD));
                }
            }
            return;
        }
    }

    /** Eine Siedlung ist aufgegeben: ihr Land auch. */
    public static void forget(MinecraftServer server, UUID town) {
        Map<UUID, List<BlockPos>> lands = lands(server);
        if (lands.containsKey(town)) {
            Map<UUID, List<BlockPos>> updated = new HashMap<>(lands);
            updated.remove(town);
            save(server, updated);
        }
    }

    // =====================================================================================
    // Anzeige
    // =====================================================================================

    /**
     * Wer das Land einer Siedlung betritt, liest, wessen Land es ist (über der Leiste) – seit 3.0.3 auch, wie sein Reich dazu steht:
     * verbündet, Feindesland, das eigene Lehen oder das Land des Lehnsherrn.
     */
    public static void announce(ServerPlayer player, Town town) {
        if (town.mayManage(player.getUUID())) {
            player.sendSystemMessage(Component.translatable("border.kingdomsatwar.enter_own", town.name()).withStyle(ChatFormatting.GOLD), true);
            return;
        }
        MinecraftServer server = player.level().getServer();
        Town mine = PlayerRealms.realmOf(server, player.getUUID());
        PlayerRealms.Standing standing = mine == null ? null
                : PlayerRealms.standing(LordBonds.of(server), mine.id(), town.id(), server.overworld().getGameTime());
        String key = "enter_town";
        ChatFormatting color = ChatFormatting.YELLOW;
        if (standing != null) {
            switch (standing) {
                case ALLIANCE, FELLOW -> {
                    key = "enter_town_allied";
                    color = ChatFormatting.GREEN;
                }
                case WAR -> {
                    key = "enter_town_enemy";
                    color = ChatFormatting.RED;
                }
                case VASSAL -> {
                    key = "enter_town_vassal";
                    color = ChatFormatting.GOLD;
                }
                case LIEGE -> {
                    key = "enter_town_liege";
                    color = ChatFormatting.GOLD;
                }
                default -> {
                }
            }
        }
        player.sendSystemMessage(Component.translatable("border.kingdomsatwar." + key, town.name(), town.ownerName()).withStyle(color), true);
    }

    private static final DustParticleOptions EDGE = new DustParticleOptions(0xF2C94C, 1.8f);
    private static final DustParticleOptions LIMIT = new DustParticleOptions(0xB8B8C8, 1.2f);
    /** So weit (waagrecht vom Spieler) sieht man die Grenze; die Punkte werden auch von fern gezeichnet. */
    private static final double SHOW = 64.0;

    /** Zweimal je Sekunde: Wer einen Grenzstein in der Hand hält, sieht die Grenzen seines Landes und wie weit er gehen darf. */
    static void show(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !(player.getMainHandItem().is(Borders.BORDER_STONE.get().asItem())
                    || player.getOffhandItem().is(Borders.BORDER_STONE.get().asItem()))) {
                continue;
            }
            Town town = Towns.of(level.getServer()).ruledBy(player.getUUID());
            if (town == null || !town.hasBanner() || !level.dimension().equals(town.dimension())) {
                continue;
            }
            double px = player.getX();
            double pz = player.getZ();
            // die Grenze des abgesteckten Landes (golden)
            Hull hull = hull(level.getServer(), town.id());
            if (hull != null) {
                for (int i = 0; i < hull.size(); i++) {
                    int j = (i + 1) % hull.size();
                    double ex = hull.xs()[j] - hull.xs()[i];
                    double ez = hull.zs()[j] - hull.zs()[i];
                    double length = Math.sqrt(ex * ex + ez * ez);
                    for (double t = 0.0; t <= length; t += 1.5) {
                        double x = hull.xs()[i] + ex * t / length;
                        double z = hull.zs()[i] + ez * t / length;
                        dot(level, player, EDGE, x, z, px, pz);
                    }
                }
            }
            // die Steine: eine kleine Säule über jedem
            for (BlockPos stone : stones(level.getServer(), town.id())) {
                if (Math.abs(stone.getX() - px) < SHOW && Math.abs(stone.getZ() - pz) < SHOW) {
                    for (int k = 1; k <= 3; k++) {
                        level.sendParticles(player, EDGE, true, false, stone.getX() + 0.5, stone.getY() + 0.6 + k * 0.5, stone.getZ() + 0.5, 1,
                                0.0, 0.0, 0.0, 0.0);
                    }
                }
            }
            // wie weit die Steine stehen dürfen (blasser Kreis um das Stadtbanner)
            int reach = reach(level.getServer(), town);
            double cx = town.banner().getX() + 0.5;
            double cz = town.banner().getZ() + 0.5;
            int steps = (int) (2 * Math.PI * reach / 3.0);
            for (int k = 0; k < steps; k++) {
                double angle = k * 2 * Math.PI / steps;
                dot(level, player, LIMIT, cx + Math.cos(angle) * reach, cz + Math.sin(angle) * reach, px, pz);
            }
        }
    }

    private static void dot(ServerLevel level, ServerPlayer player, DustParticleOptions dust, double x, double z, double px, double pz) {
        double dx = x - px;
        double dz = z - pz;
        if (dx * dx + dz * dz > SHOW * SHOW) {
            return;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
        level.sendParticles(player, dust, true, false, x, y + 0.25, z, 1, 0.0, 0.0, 0.0, 0.0);
    }
}
