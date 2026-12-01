package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateCaptainEntity;
import io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Adventures;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code piraten}, seit 3.1.3): eine Küste in der flachen Testwelt – vorn ein Sandstrand mit der Piratenbucht (Steg mit
 * Schaluppe, Schenke, Kapitänshaus, Ausguck), draußen auf dem warmen Meer das Piratenschiff vor Anker und weiter rechts die
 * Schatzinsel. Die Bilder: die Bucht von See her, der Ausguck, die Schenke, der Kapitän in seinem Haus; das Schiff schräg von vorn,
 * das Deck über die Reling hinweg, die Kajüte, der Laderaum; die Schatzinsel (dahinter das Schiff), das rote X, der ausgegrabene
 * Schatz; die Mannschaft in einer Reihe; das Entermesser in der Hand (aus eigener Sicht und von vorn).
 */
final class PirateShowcase {
    private static final int OX = 0;
    private static final int OZ = 2100;
    /** Wo Schiff und Insel liegen (von der Bucht aus). */
    private static final int[] SHIP = {-40, 70};
    private static final int[] ISLE = {42, 78};

    private PirateShowcase() {}

    private static final class Stage {
        BlockPos bay;
        BlockPos ship;
        BlockPos isle;
        final List<java.util.UUID> lineup = new ArrayList<>();
        boolean ready;
    }

    static void pirates(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_wardens false", "difficulty normal",
                "gamerule advance_time false", "time set 5000", "weather clear", "gamemode spectator", "gamerule max_block_modifications 4000000"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> build(level, stage)));
        steps.add(Step.until(() -> stage.ready, 8000));

        // die Bucht schräg von See her (das Segel der Schaluppe von der Seite, der Ausguck frei daneben), etwas herangeholt
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(55)));
        steps.add(at(stage, Where.BAY, 24.0, 10.0, 22.0, 0.0, 5.4, -1.0));
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("piraten_bucht"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
        // der Ausguck am Ende des Bohlenwegs, von unten (Leiter, Plattform mit Kanone und Glocke, die Flagge)
        steps.add(at(stage, Where.BAY, 8.0, 4.0, 7.0, 16.0, 6.3, -3.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("piraten_ausguck"));
        // in der Schenke: vorn ein Fass als Tisch mit Kerzen, dahinter die Theke mit dem Wirt, ein Gast, die Flagge an der Wand
        steps.add(at(stage, Where.BAY, -12.0, 3.2, -5.8, -12.0, 1.9, -10.6));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("piraten_schenke"));
        // der Kapitän in seinem Haus, hinter ihm seine Truhe und das Regal
        steps.add(at(stage, Where.BAY, 7.4, 2.75, -5.9, 11.0, 1.9, -8.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("piraten_kapitaen"));
        // das Schiff schräg von vorn, das Deck (unter dem Großsegel durch zum Achterdeck), die Kajüte, der Laderaum
        steps.add(at(stage, Where.SHIP, 24.0, 11.0, 27.0, 0.0, 9.0, 0.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("piraten_schiff"));
        steps.add(at(stage, Where.SHIP, 5.0, 6.8, 8.0, -2.0, 5.2, -6.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("piraten_deck"));
        steps.add(at(stage, Where.SHIP, 2.0, 4.6, -9.6, -0.5, 3.6, -12.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("piraten_kajuete"));
        steps.add(at(stage, Where.SHIP, 2.4, -0.3, 9.6, -1.0, -1.1, -6.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("piraten_laderaum"));
        // die Schatzinsel (dahinter das Schiff vor Anker), das rote X, der ausgegrabene Schatz
        steps.add(at(stage, Where.ISLE, 15.0, 7.0, 15.0, -1.5, 1.5, -1.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("schatzinsel"));
        steps.add(at(stage, Where.ISLE, -4.0, 8.0, 1.0, 1.0, 2.6, 1.0));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("schatzinsel_x"));
        steps.add(Step.server(level -> dig(level, stage)));
        steps.add(at(stage, Where.ISLE, 1.0, 4.2, 4.0, 1.0, -1.6, 1.3));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("schatzinsel_truhe"));
        // die Mannschaft in einer Reihe auf dem Bohlenweg
        steps.add(Step.server(level -> lineup(level, stage)));
        steps.add(at(stage, Where.BAY, 0.0, 2.3, 3.6, 0.0, 1.5, -2.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("piraten_mannschaft"));

        // das Entermesser in der Hand: von vorn, aus eigener Sicht (die Piraten um den Steg gehen dafür aus dem Bild)
        steps.add(Step.server(level -> {
            for (java.util.UUID id : stage.lineup) {
                if (level.getEntity(id) instanceof Entity e) {
                    e.discard();
                }
            }
            for (PirateEntity pirate : level.getEntitiesOfClass(PirateEntity.class, new AABB(stage.bay).inflate(24.0, 12.0, 24.0))) {
                pirate.discard();
            }
        }));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Adventures.CUTLASS.get()));
            player.getInventory().setItem(1, new ItemStack(Adventures.PIRATE_SPAWN_EGG.get()));
            player.getInventory().setItem(2, new ItemStack(Adventures.PIRATE_CAPTAIN_SPAWN_EGG.get()));
            player.getInventory().setItem(3, new ItemStack(Items.BURIED_TREASURE_MAP));
        }));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(0)));
        steps.add(tp(stage, 0.0, 1.0, 8.0, 160.0f, 6.0f));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            minecraft.options.fov().set(60);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(body(35.0f));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("entermesser_vorn"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.getAbilities().invulnerable = true;
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }));
        steps.add(tp(stage, 0.0, 1.0, 9.5, 180.0f, 4.0f));
        // (die Fortschritte für die gefundenen Bauwerke bringen Heldenerfahrung – deren Anzeige erst verblassen lassen)
        steps.add(Step.waitTicks(110));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("entermesser_hand"));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(10));
        steps.add(Step.quit());
    }

    private enum Where { BAY, SHIP, ISLE }

    /**
     * Die Küste: hinten Sandstrand (dahinter Gras), vorn das warme Meer, flach am Ufer und bald zwölf Blöcke tief; darauf die Bucht, das
     * Schiff und die Insel.
     */
    private static void build(ServerLevel level, Stage stage) {
        long started = System.currentTimeMillis();
        int g = Showcase.ground;
        stage.bay = new BlockPos(OX, g, OZ);
        stage.ship = stage.bay.offset(SHIP[0], 0, SHIP[1]);
        stage.isle = stage.bay.offset(ISLE[0], 0, ISLE[1]);
        BlockPos o = stage.bay;
        int x0 = -90;
        int x1 = 90;
        int z0 = -44;
        int z1 = 120;
        for (int cx = (o.getX() + x0) >> 4; cx <= (o.getX() + x1) >> 4; cx++) {
            for (int cz = (o.getZ() + z0) >> 4; cz <= (o.getZ() + z1) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
            }
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int wx = o.getX() + x;
                int wz = o.getZ() + z;
                if (z < 0) {
                    // Land: am Ufer Sand, weiter hinten Gras
                    boolean sand = z >= -26;
                    for (int y = -5; y <= -1; y++) {
                        level.setBlock(p.set(wx, g + y, wz), (y == -1 ? (sand ? Blocks.SAND : Blocks.GRASS_BLOCK) : sand ? Blocks.SAND : Blocks.DIRT)
                                .defaultBlockState(), Block.UPDATE_CLIENTS | 16);
                    }
                } else {
                    // Meer: am Ufer flach, nach zwölf Blöcken zwölf tief
                    int depth = Math.min(12, 1 + z);
                    for (int y = -16; y <= -1; y++) {
                        Block block = y < -depth - 2 ? Blocks.SANDSTONE : y < -depth ? Blocks.SAND : Blocks.WATER;
                        level.setBlock(p.set(wx, g + y, wz), block.defaultBlockState(), Block.UPDATE_CLIENTS | 16);
                    }
                }
            }
        }
        var biomes = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME);
        net.minecraft.server.commands.FillBiomeCommand.fill(level, o.offset(x0, -40, 0), o.offset(x1, 40, z1),
                biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.WARM_OCEAN));
        net.minecraft.server.commands.FillBiomeCommand.fill(level, o.offset(x0, -40, z0), o.offset(x1, 40, -1),
                biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.BEACH));
        // die drei Bauwerke
        place(level, SiteSamples.pirateBay(stage.bay), stage.bay, 24, 22, -20, 24);
        place(level, SiteSamples.pirateShip(stage.ship), stage.ship, 12, 30, -22, 28);
        place(level, SiteSamples.treasureIsle(stage.isle), stage.isle, 23, 16, -20, 20);
        // Bäume hinter dem Strand
        var features = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.FEATURE);
        var random = net.minecraft.util.RandomSource.create(3113L);
        int trees = 0;
        for (int gx = x0 + 4; gx <= x1 - 4; gx += 6) {
            for (int gz = z0 + 3; gz <= -29; gz += 6) {
                int x = gx + random.nextInt(4) - 2;
                int z = gz + random.nextInt(4) - 2;
                var tree = random.nextInt(3) == 0 ? net.minecraft.data.worldgen.features.TreeFeatures.JUNGLE_BUSH
                        : net.minecraft.data.worldgen.features.TreeFeatures.OAK;
                if (features.getOrThrow(tree).value().place(level, level.getChunkSource().getGenerator(), random, o.offset(x, 0, z))) {
                    trees++;
                }
            }
        }
        // die Piraten bleiben für die Bilder stehen, wo sie sind – erst aber auf die Füße (wer beim Bauen über einen Teppich gehoben
        // wurde, sinkt auf ihn hinab; ohne KI fiele er nicht mehr)
        int frozen = 0;
        for (PirateEntity pirate : level.getEntitiesOfClass(PirateEntity.class, new AABB(Vec3.atCenterOf(o.offset(x0, -20, z0)),
                Vec3.atCenterOf(o.offset(x1, 40, z1))))) {
            pirate.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(0.0, -1.0, 0.0));
            pirate.setNoAi(true);
            frozen++;
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Piraten bei {}: {} Bäume, {} Piraten, {} ms", o, trees, frozen, System.currentTimeMillis() - started);
        stage.ready = true;
    }

    private static void place(ServerLevel level, SitePiece piece, BlockPos o, int rx, int top, int z0, int z1) {
        BoundingBox all = BoundingBox.fromCorners(o.offset(-rx, -16, z0), o.offset(rx, top, z1));
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), all, ChunkPos.containing(o), o);
    }

    /**
     * Den Schatz freilegen: eine Grube von drei mal drei Blöcken bis hinab zur Truhe (Truhe, Knochen, Schädel bleiben), nach Süden ein
     * Graben mit Stufen herauf; unten eine Laterne, der Deckel der Truhe offen.
     */
    private static void dig(ServerLevel level, Stage stage) {
        BlockPos mark = stage.isle.offset(SiteSamples.TREASURE_ISLE_MARK.getX(), 0, SiteSamples.TREASURE_ISLE_MARK.getZ());
        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, mark.getX(), mark.getZ()) - 1;
        int bottom = top - SiteSamples.TREASURE_ISLE_DEPTH;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 6; dz++) {
                int from = dz <= 2 ? bottom : bottom + dz - 2;
                for (int y = from; y <= top + 1; y++) {
                    BlockPos q = new BlockPos(mark.getX() + dx, y, mark.getZ() + dz);
                    var state = level.getBlockState(q);
                    if (state.is(Blocks.SAND) || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SAND) || state.is(Blocks.SHORT_DRY_GRASS)
                            || state.is(Blocks.DEAD_BUSH)) {
                        level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | 16);
                    }
                }
            }
        }
        // eine Laterne im Graben (wer gräbt, bringt Licht mit), und die Truhe steht offen
        level.setBlock(new BlockPos(mark.getX() - 1, bottom, mark.getZ() + 2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS | 16);
        BlockPos chest = new BlockPos(mark.getX(), bottom, mark.getZ());
        level.blockEvent(chest, level.getBlockState(chest).getBlock(), 1, 1);
    }

    /** Drei Piraten (je ein Gesicht) und ihr Kapitän in einer Reihe auf dem Bohlenweg, den Blick zum Meer. */
    private static void lineup(ServerLevel level, Stage stage) {
        for (PirateEntity pirate : level.getEntitiesOfClass(PirateEntity.class, new AABB(stage.bay).inflate(6.0, 3.0, 6.0))) {
            pirate.discard();
        }
        double[] xs = {-2.4, -0.8, 0.8, 2.4};
        for (int i = 0; i < xs.length; i++) {
            PirateEntity pirate = (i == 3 ? ModEntities.PIRATE_CAPTAIN.get() : ModEntities.PIRATE.get()).create(level, EntitySpawnReason.COMMAND);
            if (pirate == null) {
                continue;
            }
            BlockPos at = stage.bay.offset(0, 1, -2);
            pirate.snapTo(at.getX() + 0.5 + xs[i], at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
            pirate.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.COMMAND, null);
            if (!(pirate instanceof PirateCaptainEntity)) {
                pirate.setVariant(i);
            }
            pirate.setNoAi(true);
            pirate.setYHeadRot(0.0f);
            pirate.setYBodyRot(0.0f);
            level.addFreshEntity(pirate);
            stage.lineup.add(pirate.getUUID());
        }
    }

    private static Step body(float offset) {
        return Step.once(minecraft -> {
            float yaw = minecraft.player.getYRot() + offset;
            minecraft.player.setYBodyRot(yaw);
            minecraft.player.yBodyRotO = yaw;
        });
    }

    private static BlockPos base(Stage stage, Where where) {
        return switch (where) {
            case BAY -> stage.bay;
            case SHIP -> stage.ship;
            case ISLE -> stage.isle;
        };
    }

    private static Vec3 local(BlockPos o, double x, double y, double z) {
        return new Vec3(o.getX() + x + 0.5, o.getY() + y, o.getZ() + z + 0.5);
    }

    /** Der Spieler selbst an den Punkt (x, y, z) der Bucht, mit Blick (Grad). */
    private static Step tp(Stage stage, double x, double y, double z, float yaw, float pitch) {
        return Step.once(minecraft -> {
            if (stage.bay == null) {
                return;
            }
            Vec3 p = local(stage.bay, x, y, z);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", p.x, p.y, p.z, yaw, pitch));
        });
    }

    /** Kamera am Punkt (dx, dy, dz) bei Bucht, Schiff oder Insel (Augenhöhe), Blick auf (tx, ty, tz). */
    private static Step at(Stage stage, Where where, double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            if (stage.bay == null) {
                return;
            }
            BlockPos o = base(stage, where);
            Vec3 eye = local(o, dx, dy, dz);
            Vec3 target = local(o, tx, ty, tz);
            Vec3 look = target.subtract(eye);
            float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw,
                    pitch));
        });
    }
}
