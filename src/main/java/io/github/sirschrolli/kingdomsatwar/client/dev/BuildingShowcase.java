package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.command.KawPlaces;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteLab;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.Wonders;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Die Werkstatt aller Bauwerke ({@code bauten_<Auswahl>}, seit 1.0 Beta 17): Jedes gewählte Bauwerk wird hoch über seiner Welt gebaut und
 * von nahem fotografiert – schräg von vorn, schräg von hinten und auf Augenhöhe. Der Abstand richtet sich nach dem, was wirklich dasteht.
 *
 * <p>Auswahl: Namen (auch mehrere mit „+“, ein Teil genügt nicht), Welten ({@code overworld}, {@code nether} …) oder {@code alle}.
 * {@code -Dkingdomsatwar.blicke=1234}: welche Blicke (1 vorn, 2 hinten, 3 Augenhöhe, 4 Seite, 5 von oben; i: die eingetragenen Innenblicke
 * der Bauwerke von 2.0), sonst „12“. {@code -Dkingdomsatwar.uhr=18000}: eine andere Tageszeit.
 */
final class BuildingShowcase {
    private static final int SLOTS = 12;
    private static final int LAB_Y = 170;

    private record View(double x, double y, double z, double lx, double ly, double lz, String name) {}

    private BuildingShowcase() {}

    static void lab(Deque<Step> steps, String which) {
        List<String> wanted = List.of(which.split("\\+"));
        String looks = System.getProperty("kingdomsatwar.blicke", "12");
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(6)));
        steps.add(Step.command("time set " + System.getProperty("kingdomsatwar.uhr", "5000")));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("gamerule spawn_mobs false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamerule advance_weather false"));
        steps.add(Step.command("effect give @s minecraft:night_vision infinite 0 true"));
        steps.add(Step.command("effect give @s minecraft:conduit_power infinite 0 true"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> AuditFog.clear = true));
        int n = 0;
        for (SiteLab.Sample sample : SiteLab.all()) {
            String world = sample.world().name().toLowerCase(Locale.ROOT);
            if (!which.equals("alle") && !wanted.contains(sample.id()) && !wanted.contains(world) && !wanted.contains(sample.kind().id())) {
                continue;
            }
            BlockPos origin = new BlockPos(20000 + n++ * 208, LAB_Y, 4000);
            ResourceKey<Level> dim = KawPlaces.level(sample.world());
            List<View> views = new ArrayList<>();
            int[] state = {0};
            steps.add(Step.server(level -> {
                try {
                    long started = System.currentTimeMillis();
                    ServerLevel target = level.getServer().getLevel(dim);
                    List<SitePiece> pieces = SiteLab.build(target, sample, origin, false);
                    look(target, sample, origin, pieces, looks, views);
                    KingdomsAtWar.LOGGER.info("[Bauten] {}: {} ms", sample.id(), System.currentTimeMillis() - started);
                    state[0] = 1;
                } catch (RuntimeException e) {
                    KingdomsAtWar.LOGGER.error("[Bauten] {} nicht gebaut", sample.id(), e);
                    state[0] = -1;
                }
            }));
            steps.add(Step.until(() -> state[0] != 0, 6000));
            for (int slot = 0; slot < SLOTS; slot++) {
                int index = slot;
                steps.add(Step.once(minecraft -> {
                    if (index < views.size()) {
                        View v = views.get(index);
                        double dx = v.lx() - v.x();
                        double dy = v.ly() - (v.y() + 1.62);
                        double dz = v.lz() - v.z();
                        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
                        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
                        minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in %s run tp @s %.2f %.2f %.2f %.1f %.1f",
                                dim.identifier(), v.x(), v.y(), v.z(), yaw, pitch));
                    }
                }));
                int[] complete = {-1};
                steps.add((minecraft, ticks) -> index >= views.size() || arrived(minecraft, dim, origin, ticks, complete, index == 0 ? 25 : 8));
                Step[] shot = {null};
                steps.add((minecraft, ticks) -> {
                    if (index >= views.size()) {
                        return true;
                    }
                    if (shot[0] == null) {
                        shot[0] = Step.screenshot("bau_" + sample.id() + "_" + views.get(index).name());
                    }
                    return shot[0].run(minecraft, ticks);
                });
            }
        }
    }

    /** Erst wenn die Welt dort steht: die richtige Welt, die Chunks ringsum geladen, alles gezeichnet. */
    private static boolean arrived(net.minecraft.client.Minecraft minecraft, ResourceKey<Level> dim, BlockPos origin, int ticks, int[] complete, int rest) {
        if (ticks > 1200) {
            return true;
        }
        if (ticks < 6 || minecraft.level == null || !minecraft.level.dimension().equals(dim)) {
            return false;
        }
        if (complete[0] < 0) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (!minecraft.level.getChunkSource().hasChunk((origin.getX() >> 4) + dx, (origin.getZ() >> 4) + dz)) {
                        return false;
                    }
                }
            }
            complete[0] = ticks;
        }
        return ticks - complete[0] >= rest && minecraft.levelRenderer.hasRenderedAllSections();
    }

    /** Sucht die Blicke nach dem, was über dem Boden wirklich dasteht. */
    private static void look(ServerLevel level, SiteLab.Sample sample, BlockPos o, List<SitePiece> pieces, String looks, List<View> views) {
        BoundingBox box = pieces.getFirst().getBoundingBox();
        for (SitePiece piece : pieces) {
            box = BoundingBox.encapsulating(box, piece.getBoundingBox());
        }
        boolean deep = sample.ground() == Wonders.Ground.ROCK;
        int from = sample.ground() == Wonders.Ground.AIR || sample.ground() == Wonders.Ground.CEILING ? box.minY() : deep ? o.getY() : o.getY();
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), from, box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !state.isSolid()) {
                continue;
            }
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        if (minX > maxX) {
            minX = box.minX();
            minY = from;
            minZ = box.minZ();
            maxX = box.maxX();
            maxY = box.maxY();
            maxZ = box.maxZ();
        }
        double cx = (minX + maxX + 1) / 2.0;
        double cz = (minZ + maxZ + 1) / 2.0;
        double w = maxX - minX + 1;
        double h = maxY - minY + 1;
        double d = maxZ - minZ + 1;
        double reach = Math.max(7.0, 0.62 * Math.hypot(w, d) + 0.45 * h + 2.0);
        double cy = minY + h * 0.42;
        KingdomsAtWar.LOGGER.info("[Bauten] {}: {} × {} × {}", sample.id(), w, h, d);
        double[] front = {28, 208, 0, 118, 35};
        double[] up = {0.42, 0.42, 0.0, 0.42, 1.25};
        String[] names = {"1vorn", "2hinten", "3auge", "4seite", "5oben"};
        for (int i = 0; i < 5; i++) {
            if (looks.indexOf('1' + i) < 0) {
                continue;
            }
            double a = Math.toRadians(front[i]);
            double far = i == 2 ? reach * 1.05 : i == 4 ? reach * 0.55 : reach;
            double ex = cx + Math.sin(a) * far;
            double ez = cz + Math.cos(a) * far;
            double ey = i == 2 ? Math.max(o.getY(), minY) + 0.3 : cy + up[i] * reach;
            views.add(new View(ex, ey - 1.0, ez, cx, i == 2 ? minY + h * 0.45 : cy, cz, names[i]));
        }
        if (looks.indexOf('i') >= 0) {
            Wonders.Wonder wonder = Wonders.get(sample.kind());
            if (wonder != null) {
                int k = 0;
                for (double[] v : wonder.views()) {
                    views.add(new View(o.getX() + v[0] + 0.5, o.getY() + v[1], o.getZ() + v[2] + 0.5, o.getX() + v[3] + 0.5, o.getY() + v[4],
                            o.getZ() + v[5] + 0.5, "i" + k++));
                }
            }
        }
        // eigene Blicke: -Dkingdomsatwar.kamera=x,y,z,lx,ly,lz;… (in Koordinaten des Bauwerks)
        String own = System.getProperty("kingdomsatwar.kamera", "");
        if (!own.isBlank()) {
            int k = 0;
            for (String part : own.split(";")) {
                String[] v = part.split(",");
                views.add(new View(o.getX() + num(v, 0) + 0.5, o.getY() + num(v, 1), o.getZ() + num(v, 2) + 0.5, o.getX() + num(v, 3) + 0.5,
                        o.getY() + num(v, 4), o.getZ() + num(v, 5) + 0.5, "k" + k++));
            }
        }
        while (views.size() > SLOTS) {
            views.removeLast();
        }
    }

    private static double num(String[] v, int i) {
        return i < v.length ? Mth.clamp(Double.parseDouble(v[i]), -200.0, 200.0) : 0.0;
    }
}
