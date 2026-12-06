package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonForms.Form;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMap;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonShape;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code dungeon_raeume}, seit 3.2.6): je Bauform ein Dungeon (die oberste Ebene, wie im Spiel ohne Gegner gebaut) – sein
 * Grundriss, so wie ihn die Karte des Kartographen zeichnet (als Bild neben die Screenshots gelegt: {@code karte_<bauform>.ppm}), und
 * die Räume, die es vorher nicht gab: Galerie, Zwischengeschoss, Turmkammer, Emporenhalle, Kathedralenschiff, Atrium, Innenhof,
 * Bergfried, Höhlendom, Brücken über dem Abgrund, die Schlucht, Gewölbe, Senke, Einsturz, Arkaden – und die Wächterhalle, hinter dem
 * Eintretenden das Fallgitter.
 */
final class DungeonRoomShowcase {
    private static final int CELL = DungeonRealm.CELL;
    /** Die Nummern der vorgeführten Dungeons (weit weg von allem, was ein Spiel sonst anlegt). */
    private static final int FIRST = 70;
    /** Welche Dungeonart je Bauform gezeigt wird (in der Reihenfolge von {@link DungeonShape}). */
    private static final DungeonTheme[] THEMES = {DungeonTheme.CRYPT, DungeonTheme.FORGE, DungeonTheme.SUNKEN, DungeonTheme.ICE,
            DungeonTheme.FORGE, DungeonTheme.ICE, DungeonTheme.CRYPT, DungeonTheme.SUNKEN};

    /** Ein Raum, der gezeigt werden soll: Name des Bilds, seine Form, und in welcher Bauform er am besten aussieht ({@code null}: egal). */
    private record Want(String name, Form form, DungeonShape shape) {}

    private static final List<Want> WANTED = List.of(
            new Want("galerie", Form.GALLERY, null),
            new Want("zwischengeschoss", Form.MEZZANINE, null),
            new Want("turmkammer", Form.TOWER, null),
            new Want("emporen", Form.HALL_GALLERIES, null),
            new Want("kathedrale", Form.HALL_NAVE, null),
            new Want("atrium", Form.ATRIUM, DungeonShape.TOWER),
            new Want("innenhof", Form.COURT, DungeonShape.RING),
            new Want("bergfried", Form.KEEP, DungeonShape.CITADEL),
            new Want("hoehlendom", Form.CAVERN, DungeonShape.CAVES),
            new Want("bruecken", Form.BRIDGE, DungeonShape.ISLANDS),
            new Want("schlucht", Form.CORRIDOR_CHASM, null),
            new Want("kreuzgewoelbe", Form.CROSS_VAULT, null),
            new Want("senke", Form.SUNKEN, null),
            new Want("eingestuerzt", Form.COLLAPSED, null),
            new Want("arkaden", Form.ARCADE, null),
            new Want("gruftgewoelbe", Form.HALL_CRYPT, null));

    private DungeonRoomShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
    }

    /** Ein Dungeon der Vorführung. */
    private record Show(DungeonShape shape, DungeonTheme theme, long seed, int index, DungeonPlan plan) {}

    static void rooms(Deque<Step> steps) {
        Stage stage = new Stage();
        List<Show> shows = new ArrayList<>();
        for (DungeonShape shape : DungeonShape.values()) {
            long seed = pick(shape);
            shows.add(new Show(shape, THEMES[shape.ordinal()], seed, FIRST + shape.ordinal(), DungeonPlan.of(seed)));
        }
        List<String[]> shots = cameras(shows);
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(80);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "time set 6000", "weather clear",
                "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s 5200 200 -7000 0 20"));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> {
            long started = System.currentTimeMillis();
            try {
                build(level, shows, stage);
                KingdomsAtWar.LOGGER.info("[Showcase] Dungeon-Räume gebaut: {} ms", System.currentTimeMillis() - started);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Dungeon-Räume: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(40));
        for (int k = 0; k < shots.size(); k++) {
            String[] shot = shots.get(k);
            int first = k;
            steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(shot[1])));
            steps.add(Step.waitTicks(first == 0 ? 80 : 30));
            steps.add(Step.waitForChunks(1500));
            steps.add(Step.waitTicks(15));
            steps.add(Step.screenshot("raum_" + shot[0]));
        }
        steps.add(Step.quit());
    }

    /**
     * Ein Samen für diese Bauform: das Hallennetz gigantisch (ab 18 × 18 Feldern), die anderen mittelgroß – und unter den ersten
     * Kandidaten der, auf dessen oberster Ebene die meisten der gewünschten Raumformen vorkommen.
     */
    private static long pick(DungeonShape shape) {
        long best = 0x32600000L;
        int bestScore = -1;
        int found = 0;
        for (int k = 0; k < 6000 && found < 12; k++) {
            long seed = 0x32600000L + shape.ordinal() * 1_000_003L + k * 7919L;
            DungeonPlan plan = DungeonPlan.create(seed);
            if (plan.shape != shape || (shape == DungeonShape.NET ? plan.grid < 18 : plan.grid > Math.max(15, shape.minGrid))) {
                continue;
            }
            found++;
            Set<Form> forms = new HashSet<>();
            for (Room room : plan.rooms(0)) {
                forms.add(room.form);
            }
            int score = 0;
            for (Want want : WANTED) {
                score += forms.contains(want.form()) ? 1 : 0;
            }
            if (score > bestScore) {
                bestScore = score;
                best = seed;
            }
        }
        return best;
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static void build(ServerLevel overworld, List<Show> shows, Stage stage) {
        List<CompletableFuture<?>> pending = new ArrayList<>();
        DungeonWorlds worlds = DungeonWorlds.of(overworld.getServer());
        for (Show show : shows) {
            ServerLevel realm = DungeonWorlds.realm(overworld.getServer(), show.theme());
            if (realm == null) {
                continue;
            }
            long started = System.currentTimeMillis();
            DungeonWorlds.Dungeon dungeon = worlds.createAt(show.index(), overworld.dimension(), new BlockPos(5200, 180, -7000), show.theme(),
                    show.seed(), DungeonBane.CAT_EYES);
            DungeonWorlds.buildBare(realm, dungeon, 0);
            KingdomsAtWar.LOGGER.info("[Showcase] {}: {} – {} ms", show.shape().id(), show.plan().describe(), System.currentTimeMillis() - started);
            BlockPos corner = DungeonRealm.corner(show.index());
            int half = show.plan().grid * CELL / 2;
            lightOf(realm, corner.offset(half, DungeonRealm.TOP_Y, half), half + 8, pending);
            writeMap(realm, dungeon, "karte_" + show.shape().id());
            if (show.shape() == DungeonShape.NET) {
                // eingesperrt: hinter dem, der eintrat, ist das Fallgitter gefallen
                for (BlockPos bar : DungeonBuilder.bossDoorBars(show.plan(), show.index(), 0)) {
                    if (realm.getBlockState(bar).isAir()) {
                        realm.setBlock(bar, Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        worlds.save(overworld.getServer());
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    /** Der Grundriss der obersten Ebene, wie ihn die Karte zeichnet – als Bild (128 × 128, PPM) neben die Screenshots. */
    private static void writeMap(ServerLevel realm, DungeonWorlds.Dungeon dungeon, String name) {
        ItemStack stack = DungeonMap.mapFor(realm, dungeon, 0);
        MapItemSavedData data = MapItem.getSavedData(stack, realm);
        if (data == null) {
            return;
        }
        byte[] header = "P6\n128 128\n255\n".getBytes(StandardCharsets.US_ASCII);
        byte[] out = new byte[header.length + 128 * 128 * 3];
        System.arraycopy(header, 0, out, 0, header.length);
        for (int k = 0; k < 128 * 128; k++) {
            int packed = data.colors[k] & 0xFF;
            int argb = packed >> 2 == 0 ? 0xFFE6D8B8 : MapColor.getColorFromPackedId(packed);
            out[header.length + k * 3] = (byte) (argb >> 16);
            out[header.length + k * 3 + 1] = (byte) (argb >> 8);
            out[header.length + k * 3 + 2] = (byte) argb;
        }
        DungeonPlan plan = dungeon.plan();
        try {
            Path dir = realm.getServer().getServerDirectory().resolve("screenshots");
            Files.createDirectories(dir);
            Files.write(dir.resolve(name + ".ppm"), out);
            Files.writeString(dir.resolve(name + ".txt"), plan.grid + " " + plan.floors + " " + plan.rooms().size() + "\n");
        } catch (IOException e) {
            KingdomsAtWar.LOGGER.error("[Showcase] Karte {} nicht geschrieben", name, e);
        }
    }

    private static void lightOf(ServerLevel level, BlockPos center, int radius, List<CompletableFuture<?>> pending) {
        var light = level.getChunkSource().getLightEngine();
        for (int cx = (center.getX() - radius) >> 4; cx <= (center.getX() + radius) >> 4; cx++) {
            for (int cz = (center.getZ() - radius) >> 4; cz <= (center.getZ() + radius) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
    }

    // =====================================================================================
    // Kameras
    // =====================================================================================

    private static String look(Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        return String.format(Locale.ROOT, "%.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }

    /** Die Kameras: je gewünschter Raumform ein Raum (wo möglich in seiner Bauform, jeder nur einmal), dazu das Fallgitter. */
    private static List<String[]> cameras(List<Show> shows) {
        List<String[]> shots = new ArrayList<>();
        Set<Room> used = new HashSet<>();
        java.util.Map<DungeonTheme, Integer> themes = new java.util.EnumMap<>(DungeonTheme.class);
        for (Want want : WANTED) {
            Show where = null;
            Room found = null;
            // (die Dungeonarten abwechselnd: zuerst die, die noch am wenigsten zu sehen war)
            List<Show> order = new ArrayList<>(shows);
            order.sort(java.util.Comparator.comparingInt(s -> themes.getOrDefault(s.theme(), 0)));
            for (int pass = 0; pass < 2 && found == null; pass++) {
                for (Show show : order) {
                    if (pass == 0 && want.shape() != null && show.shape() != want.shape()) {
                        continue;
                    }
                    for (Room room : show.plan().rooms(0)) {
                        if (room.form == want.form() && !used.contains(room) && fits(show.plan(), room)
                                && (found == null || better(room, found))) {
                            found = room;
                            where = show;
                        }
                    }
                    if (found != null && pass == 0) {
                        break;
                    }
                }
            }
            if (found == null) {
                KingdomsAtWar.LOGGER.warn("[Showcase] keine Raumform {} gefunden", want.form());
                continue;
            }
            used.add(found);
            themes.merge(where.theme(), 1, Integer::sum);
            shots.add(new String[] {want.name(), view(where, found)});
        }
        Show net = shows.get(DungeonShape.NET.ordinal());
        String lock = lockShot(net);
        if (lock != null) {
            shots.add(new String[] {"eingesperrt", lock});
        }
        return shots;
    }

    /** Lässt sich der Raum gut zeigen? (Die Schlucht und die Brücke: ein gerader Weg hindurch.) */
    private static boolean fits(DungeonPlan plan, Room room) {
        if (room.form == Form.CORRIDOR_CHASM || room.form == Form.BRIDGE) {
            boolean ew = plan.link(room.floor, room.i0, room.j0, Direction.EAST) != null && plan.link(room.floor, room.i0, room.j0, Direction.WEST) != null;
            boolean ns = plan.link(room.floor, room.i0, room.j0, Direction.NORTH) != null && plan.link(room.floor, room.i0, room.j0, Direction.SOUTH) != null;
            return ew || ns;
        }
        return true;
    }

    /** Lieber eine eingerichtete Kammer als einen Gang, lieber ein Feld als zwei (bei den Kammerformen). */
    private static boolean better(Room room, Room than) {
        int a = (room.kind == Kind.CHAMBER || room.kind == Kind.GUARD ? 2 : 0) + (room.cells() == 1 ? 1 : 0);
        int b = (than.kind == Kind.CHAMBER || than.kind == Kind.GUARD ? 2 : 0) + (than.cells() == 1 ? 1 : 0);
        return a > b;
    }

    /** Kamera und Ziel in Raumkoordinaten (vom Nordwesteck des Raums, Höhe über dem Boden). */
    private static String at(Show show, Room room, double ex, double ey, double ez, double tx, double ty, double tz) {
        BlockPos corner = DungeonRealm.corner(show.index());
        double x0 = corner.getX() + room.i0 * CELL;
        double z0 = corner.getZ() + room.j0 * CELL;
        double y0 = DungeonRealm.floorY(room.floor);
        String dim = show.theme().level().identifier().toString();
        return "execute in " + dim + " run tp @s " + look(new Vec3(x0 + ex, y0 + ey, z0 + ez), new Vec3(x0 + tx, y0 + ty, z0 + tz));
    }

    /** Wie man einen Raum dieser Form am besten sieht. */
    private static String view(Show show, Room room) {
        int h = room.height;
        double w = room.width() * CELL;
        double l = room.length() * CELL;
        double cx = w / 2.0 + 0.5;
        double cz = l / 2.0 + 0.5;
        boolean alongX = w > l;
        return switch (room.form) {
            // aus einer Ecke schräg hinauf: die Galerie an zwei Wänden
            case GALLERY -> at(show, room, 2.2, 2.0, 2.2, w - 2.5, 7.2, l - 2.5);
            // vom Boden der offenen Seite hinauf zum Zwischengeschoss über der stillen Seite
            case MEZZANINE -> {
                Direction quiet = quietSide(show.plan(), room);
                double fx = cx - quiet.getStepX() * (w / 2.0 - 1.8);
                double fz = cz - quiet.getStepZ() * (l / 2.0 - 1.8);
                double tx = cx + quiet.getStepX() * (w / 2.0 - 2.5);
                double tz = cz + quiet.getStepZ() * (l / 2.0 - 2.5);
                yield at(show, room, fx, 2.2, fz, tx, 5.5, tz);
            }
            // von der Wand auf halber Höhe auf die Wendeltreppe: unten der Boden, oben die Plattform
            case TOWER -> at(show, room, cx, 6.0, 1.3, cx, 6.0, cz);
            // vom Boden hinauf: Gewölbe, Bögen, Balken und Säulen sind oben
            case CROSS_VAULT, BARREL_VAULT, ARCADE, BEAMS, COLUMNS, TALL -> at(show, room, cx, 1.7, 1.6, cx, h - 1.5, l - 4.5);
            // auf die eingestürzte Ecke (hinauf zur klaffenden Decke)
            case COLLAPSED -> {
                int corner = room.variant % 4;
                double ox = corner % 2 == 0 ? 3.5 : 11.5;
                double oz = corner / 2 == 0 ? 3.5 : 11.5;
                yield at(show, room, 14.0 - ox, 2.6, 14.0 - oz, ox, h * 0.45, oz);
            }
            case ATRIUM -> at(show, room, 2.2, 1.8, 2.2, w - 3.0, h * 0.75, l - 3.0);
            case KEEP -> at(show, room, 2.2, 1.8, 2.2, w - 3.0, h * 0.75, l - 3.0);
            case COURT -> at(show, room, 2.2, h * 0.55, 2.2, cx, 0.5, cz);
            case BRIDGE -> at(show, room, 2.0, 6.5, 2.0, 9.5, -1.0, 9.5);
            // schräg von oben in die Schlucht unter dem Steg
            case CORRIDOR_CHASM -> show.plan().link(room.floor, room.i0, room.j0, Direction.EAST) != null
                    && show.plan().link(room.floor, room.i0, room.j0, Direction.WEST) != null
                    ? at(show, room, 4.3, 4.6, 7.5, 7.5, -4.0, 7.5) : at(show, room, 7.5, 4.6, 4.3, 7.5, -4.0, 7.5);
            // aus der Mitte schräg hinauf in den Dom
            case CAVERN -> at(show, room, cx, 2.4, cz, cx + w * 0.4, h - 2.0, cz + 2.0);
            case HALL_GALLERIES -> alongX ? at(show, room, 1.8, 2.6, cz, w - 2.0, 7.5, cz) : at(show, room, cx, 2.6, 1.8, cx, 7.5, l - 2.0);
            case HALL_PILLARS, HALL_NAVE, HALL_CRYPT -> {
                if (room.width() == room.length() && room.width() > 1) {
                    yield at(show, room, 2.5, h * 0.5, 2.5, w - 3.0, 1.0, l - 3.0);
                }
                double eyeH = room.form == Form.HALL_NAVE ? h * 0.55 : Math.min(h * 0.45, 5.0);
                yield alongX ? at(show, room, 1.8, eyeH, cz, w - 2.0, 1.2, cz) : at(show, room, cx, eyeH, 1.8, cx, 1.2, l - 2.0);
            }
            default -> at(show, room, cx, Math.min(h - 1.4, 4.3), 1.7, cx, 0.6, l - 3.0);
        };
    }

    /** Die stille Seite eines Raums (ohne Durchgang; dort liegt das Zwischengeschoss) – wie {@code DungeonFormBuilder.quietSide}. */
    private static Direction quietSide(DungeonPlan plan, Room room) {
        Direction[] order = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int k = 0; k < 4; k++) {
            Direction dir = order[Math.floorMod(room.variant + k, 4)];
            boolean door = false;
            for (int i = room.i0; i <= room.i1 && !door; i++) {
                for (int j = room.j0; j <= room.j1; j++) {
                    if (!room.covers(i + dir.getStepX(), j + dir.getStepZ()) && plan.link(room.floor, i, j, dir) != null) {
                        door = true;
                        break;
                    }
                }
            }
            if (!door) {
                return dir;
            }
        }
        return Direction.NORTH;
    }

    /** In der Wächterhalle des Hallennetzes, Blick zurück auf das große Tor – das Fallgitter ist gefallen. */
    private static String lockShot(Show show) {
        DungeonPlan.GateSpot door = show.plan().bossDoor(0);
        if (door == null) {
            return null;
        }
        BlockPos corner = DungeonRealm.corner(show.index());
        double y0 = DungeonRealm.floorY(0);
        Direction in = door.dir();
        double wx = corner.getX() + door.i() * CELL + 7.5 + in.getStepX() * 7.0;
        double wz = corner.getZ() + door.j() * CELL + 7.5 + in.getStepZ() * 7.0;
        Vec3 eye = new Vec3(wx + in.getStepX() * 5.5, y0 + 3.2, wz + in.getStepZ() * 5.5);
        String dim = show.theme().level().identifier().toString();
        return "execute in " + dim + " run tp @s " + look(eye, new Vec3(wx, y0 + 2.0, wz));
    }
}
