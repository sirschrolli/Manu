package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.client.army.FallenScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderer;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.network.FallenBookPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Honour;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.honour.Deed;
import io.github.sirschrolli.kingdomsatwar.war.honour.FallenBook;
import io.github.sirschrolli.kingdomsatwar.war.honour.Honours;
import io.github.sirschrolli.kingdomsatwar.war.honour.MemorialTabletBlockEntity;
import io.github.sirschrolli.kingdomsatwar.war.honour.Triumph;
import java.util.Deque;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Orden, Ehrenmal und Triumphzug im Bild (seit 2.0, Teil 10). */
final class HonourShowcase {
    static final int OX = 12_000;
    static final int OZ = 12_000;
    private static final int WIDE = 84;
    /** Halbmesser des Platzes, um den der Zug zieht. */
    private static final double RING = 13.5;

    private HonourShowcase() {}

    static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    static void eye(int[] y, Vec3 eye, Vec3 target) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        player.setDeltaMovement(Vec3.ZERO);
        player.snapTo(OX + eye.x, y[0] + eye.y - player.getEyeHeight(), OZ + eye.z, yaw, pitch);
        player.setOldPosAndRot();
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    static Step look(int[] y, double ex, double ey, double ez, double tx, double ty, double tz) {
        return Step.once(minecraft -> eye(y, new Vec3(ex, ey, ez), new Vec3(tx, ty, tz)));
    }

    static void film(Deque<Step> steps, int[] y, String name, int ticks, IntConsumer before, DoubleFunction<Vec3[]> path) {
        steps.add(Step.record(name, ticks, before, f -> 2, t -> {
            Vec3[] now = path.apply(Math.clamp(t / ticks, 0.0, 1.0));
            eye(y, now[0], now[1]);
        }));
    }

    static Vec3 mix(Vec3 a, Vec3 b, double t) {
        double s = t * t * (3.0 - 2.0 * t);
        return a.add(b.subtract(a).scale(s));
    }

    /** Eine Wiese, auf der nichts von selbst erscheint. */
    static void land(Deque<Step> steps, int[] y, int time, boolean town) {
        boolean[] ready = {false};
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(9);
            minecraft.options.gamma().set(0.6);
            minecraft.options.fov().set(55);
            ShowcaseRunner.hideHand = true;
            CitizenRenderer.quiet = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_mobs false", "difficulty normal", "gamerule advance_time false", "time set " + time, "weather clear 999999",
                "gamerule show_advancement_messages false", "gamemode spectator", "tp @s " + OX + " 90 " + (OZ + 30)}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            level.getChunk(OX >> 4, OZ >> 4);                                                  // (auf einem langsamen Rechner ist er noch nicht da, und dann hieße die Höhe „ganz unten“)
            int base = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, OX, OZ);
            RandomSource random = RandomSource.create(5L);
            for (int cx = (OX - WIDE) >> 4; cx <= (OX + WIDE) >> 4; cx++) {
                for (int cz = (OZ - WIDE) >> 4; cz <= (OZ + WIDE) >> 4; cz++) {
                    level.getChunk(cx, cz);
                    level.setChunkForced(cx, cz, true);
                }
            }
            for (int x = -WIDE; x <= WIDE; x++) {
                for (int z = -WIDE; z <= WIDE; z++) {
                    double r = Math.hypot(x, z);
                    boolean way = town && (Math.abs(x) <= 3 && z > RING - 2 || Math.abs(r - RING) < 3.2 || Math.abs(x) <= 1 && z < -RING + 2 && z > -22 || r < 3.6);
                    BlockPos foot = new BlockPos(OX + x, base - 1, OZ + z);
                    int worn = random.nextInt(12);
                    level.setBlock(foot, way ? (worn < 2 ? Blocks.GRAVEL : worn < 4 ? Blocks.COBBLESTONE : worn < 5 ? Blocks.ANDESITE : Blocks.STONE_BRICKS).defaultBlockState()
                            : Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                    int plant = random.nextInt(100);
                    if (!way && plant < (town && r < RING ? 46 : 20)) {
                        level.setBlock(foot.above(), (plant < 12 ? Blocks.SHORT_GRASS : plant < 15 ? Blocks.OXEYE_DAISY : plant < 18 ? Blocks.POPPY : plant < 20 ? Blocks.DANDELION
                                : plant < 30 ? Blocks.CORNFLOWER : plant < 38 ? Blocks.POPPY : Blocks.AZURE_BLUET).defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            for (int x = -96; x < 96; x += 32) {
                for (int z = -96; z < 96; z += 32) {
                    level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(),
                            "fillbiome " + (OX + x) + " " + (base - 8) + " " + (OZ + z) + " " + (OX + x + 31) + " " + (base + 23) + " " + (OZ + z + 31) + " minecraft:meadow");
                }
            }
            y[0] = base;
            ready[0] = true;
        }));
        steps.add(Step.until(() -> ready[0], 6000));
        steps.add(Step.waitTicks(20));
    }

    private static SoldierEntity soldier(ServerLevel level, int y, ServerPlayer lord, SoldierType type, int number, int rank, double x, double z, float yaw) {
        SoldierEntity man = ModEntities.SOLDIERS.get(type).get().create(level, EntitySpawnReason.COMMAND);
        man.equip();
        man.setVariant(number % type.variants());
        man.giveRandomName();
        man.snapTo(OX + x, y, OZ + z, yaw, 0.0f);
        man.setYBodyRot(yaw);
        man.setYHeadRot(yaw);
        man.setOwner(lord);
        man.setRank(rank);
        man.setMode(SoldierEntity.MODE_HOLD, man.blockPosition());
        man.setRations(7);
        man.setCustomNameVisible(false);
        level.addFreshEntity(man);
        return man;
    }

    static void crown(ServerPlayer lord) {
        lord.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.GEMSTONE_CROWN.get()));
        lord.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        lord.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        lord.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
    }

    /** Wie Spieler dastehen und gehen, ohne und mit Rüstung, von allen Seiten (zum Nachsehen). */
    static void stance(Deque<Step> steps) {
        int[] y = new int[1];
        ServerPlayer[] men = new ServerPlayer[4];
        land(steps, y, 5_000, false);
        steps.add(look(y, 0.0, 2.0, 7.0, 0.0, 1.0, 0.0));
        steps.add(Step.server(level -> {
            for (int i = 0; i < men.length; i++) {
                int number = i;
                men[i] = ShowcaseGuest.join(level, List.of("SirSchrolli", "Queeni1i", "Killerbanny", "ArchitektP").get(i), new Vec3(OX - 3.0 + i * 2.0, y[0], OZ), 0.0f,
                        i == 3 ? new ItemStack(Items.IRON_SWORD) : ItemStack.EMPTY, GameType.SURVIVAL, lord -> {
                            if (number == 1) {
                                crown(lord);
                            } else if (number >= 2) {
                                lord.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
                                lord.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
                                lord.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
                            }
                        });
            }
        }));
        steps.add(Step.waitTicks(50));
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(90.0 + i * 60.0);
            steps.add(look(y, Math.cos(a) * 6.2, 1.9, Math.sin(a) * 6.2, 0.0, 0.95, 0.0));
            steps.add(Step.waitTicks(6));
            steps.add(Step.screenshot("haltung_" + i));
        }
        steps.add(Step.once(minecraft -> {
            for (var player : minecraft.level.players()) {
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] {}: {} Boden {} duckt {} | {}", player.getName().getString(), player.getPose(), player.onGround(), player.isCrouching(),
                        io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves.debug(player));
            }
        }));
        // sie gehen auf und ab
        film(steps, y, "film_haltung", 90, f -> Minecraft.getInstance().getSingleplayerServer().execute(() -> {
            for (ServerPlayer man : men) {
                double z = man.getZ() + 0.06 * (f % 80 < 40 ? 1 : -1);
                man.snapTo(man.getX(), y[0], z, f % 80 < 40 ? 0.0f : 180.0f, 0.0f);
                man.setYBodyRot(man.getYRot());
                man.setYHeadRot(man.getYRot());
            }
        }), t -> new Vec3[] {new Vec3(7.5 - 2.0 * t, 1.7, 4.0), new Vec3(0.0, 0.95, 0.5)});
        steps.add(Step.server(level -> {
            for (ServerPlayer man : men) {
                ShowcaseGuest.leave(level, man);
            }
        }));
    }

    // =====================================================================================
    // Ehrenmal und Orden
    // =====================================================================================

    static void honour(Deque<Step> steps) {
        int[] y = new int[1];
        ServerPlayer[] guest = {null};
        SoldierEntity[] hero = {null};
        land(steps, y, 3200, false);
        steps.add(Step.server(level -> {
            ServerPlayer me = player(level);
            BuildingType.MEMORIAL.blueprint().placeAll(level, new BlockPos(OX, y[0], OZ), Rotation.NONE);
            FallenBook.clear(level.getServer(), me.getUUID());
            String[][] men = {{"swordsman", "Gerwin"}, {"archer", "Mechthild"}, {"knight", "Konrad"}, {"spearman", "Alwin"}, {"crossbowman", "Hedwig"}, {"swordsman", "Ruprecht"}, {"knight", "Irmgard"},
                    {"shieldbearer", "Dietmar"}, {"swordsman", "Lambert"}, {"archer", "Siegbert"}, {"man_at_arms", "Wolfram"}, {"lancer", "Ekkehard"}, {"swordsman", "Roswitha"}, {"spearman", "Bruno"},
                    {"field_surgeon", "Adelheid"}, {"archer", "Folkmar"}, {"swordsman", "Hartmut"}, {"knight", "Gisela"}, {"spearman", "Norbert"}};
            String[] foes = {"Graf Gernot dem Hageren", "einem Dragoner aus Eisenmark", "einer Riesenspinne", "Hauptmann Wulfram dem Fuchs", "einem Bogenschützen aus Dornfels"};
            for (int i = 0; i < men.length; i++) {
                int rank = Math.max(0, 3 - i % 5);
                Component name = Component.translatable(rank == 0 ? "soldier.kingdomsatwar.name" : "soldier.kingdomsatwar.name.ranked", Component.translatable(SoldierType.valueOf(men[i][0].toUpperCase(java.util.Locale.ROOT)).translationKey()),
                        men[i][1], "★".repeat(rank));
                FallenBook.enter(level.getServer(), me.getUUID(), new FallenBook.Fallen(name, rank, i % 4 == 2 ? 0b00101 : i % 7 == 4 ? 0b01000 : 0, 12 + i * 3L,
                        Component.literal(men[i][1] + " wurde von " + foes[i % foes.length] + " erschlagen")));
            }
            for (BlockPos pos : BlockPos.betweenClosed(OX - 3, y[0], OZ - 3, OX + 3, y[0] + 3, OZ + 3)) {
                if (level.getBlockEntity(pos) instanceof MemorialTabletBlockEntity tablet) {
                    tablet.claim(me.getUUID());
                    tablet.refresh(level);
                    if (tablet.page() == 0) {
                        for (var flower : new net.minecraft.world.item.Item[] {Items.POPPY, Items.WHITE_TULIP, Items.POPPY, Items.CORNFLOWER, Items.OXEYE_DAISY}) {
                            tablet.flower(me, new ItemStack(flower));
                        }
                    }
                }
            }
        }));
        steps.add(look(y, -7.5, 4.6, -11.5, 0.0, 2.6, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(900));
        steps.add(Step.screenshot("ehrenmal"));
        film(steps, y, "film_ehrenmal", 130, f -> { }, t -> {
            double a = Math.toRadians(-118.0 + 70.0 * t);
            return new Vec3[] {new Vec3(Math.cos(a) * 11.0, 4.4 - 1.2 * t, Math.sin(a) * 11.0), new Vec3(0.0, 2.9, 0.0)};
        });
        steps.add(look(y, 0.35, 1.62, -3.1, 0.0, 1.5, 0.0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("ehrenmal_tafeln"));
        steps.add(look(y, -1.9, 3.5, -3.6, 0.0, 4.5, 0.0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("ehrenmal_ritter"));
        steps.add(Step.command("time set 15500"));
        steps.add(look(y, -3.6, 2.0, -8.2, 0.3, 2.9, 0.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("ehrenmal_nacht"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.waitTicks(10));
        FallenBookPayload[] book = {null};
        steps.add(Step.server(level -> book[0] = new FallenBookPayload(FallenBook.total(level.getServer(), player(level).getUUID()), FallenBook.of(level.getServer(), player(level).getUUID()))));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screen(minecraft -> new FallenScreen(book[0])));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("fenster_gefallene"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.command("gamemode spectator"));
        // ---------------------------------------------------------------- die Ehrung auf der Wiese nebenan
        steps.add(Step.command("time set 9500"));
        int px = 34;
        steps.add(Step.server(level -> {
            guest[0] = ShowcaseGuest.join(level, "SirSchrolli", new Vec3(OX + px + 0.5, y[0], OZ + 2.1), 0.0f, new ItemStack(Honour.MEDAL.get(), 3), GameType.SURVIVAL, HonourShowcase::crown);
            Honours.shown = true;
            hero[0] = soldier(level, y[0], guest[0], SoldierType.SWORDSMAN, 1, 2, px + 0.5, 4.0, 180.0f);
            hero[0].earn(Deed.CROWN, "Graf Gernot");
            SoldierType[] types = {SoldierType.KNIGHT, SoldierType.ARCHER, SoldierType.SPEARMAN, SoldierType.SWORDSMAN, SoldierType.CROSSBOWMAN, SoldierType.SHIELDBEARER, SoldierType.MAN_AT_ARMS};
            for (int i = 0; i < types.length; i++) {
                double a = Math.toRadians(242.0 - 150.0 * i / (types.length - 1));
                soldier(level, y[0], guest[0], types[i], i, i % 3, px + 0.5 + Math.cos(a) * 4.6, 3.2 + Math.sin(a) * 5.6, (float) Math.toDegrees(a) + 90.0f);
            }
        }));
        steps.add(look(y, px + 4.9, 1.9, 2.0, px + 0.5, 1.25, 3.3));
        steps.add(Step.waitTicks(50));
        steps.add(Step.screenshot("orden_verdient"));
        film(steps, y, "film_orden", 150, f -> {
            if (f == 14) {
                Minecraft.getInstance().getSingleplayerServer().execute(() -> Honours.decorate((ServerLevel) hero[0].level(), guest[0], hero[0], InteractionHand.MAIN_HAND));
            }
        }, t -> new Vec3[] {mix(new Vec3(px + 4.7, 1.95, 1.9), new Vec3(px + 2.5, 1.75, 2.0), t), mix(new Vec3(px + 0.5, 1.2, 3.2), new Vec3(px + 0.5, 1.3, 3.9), t)});
        steps.add(Step.screenshot("orden_getragen"));
        // ---------------------------------------------------------------- fünf Orden an fünf Leuten
        steps.add(Step.server(level -> {
            SoldierType[] types = {SoldierType.SWORDSMAN, SoldierType.KNIGHT, SoldierType.CAPTAIN, SoldierType.ARCHER, SoldierType.SPEARMAN};
            int[] medals = {0b00001, 0b00011, 0b11111, 0b01100, 0b10000};
            for (int i = 0; i < types.length; i++) {
                SoldierEntity man = soldier(level, y[0], guest[0], types[i], i, new int[] {0, 1, 4, 2, 0}[i], px + 0.5 + (i - 2) * 1.35, -22.0, 180.0f);
                man.setNoAi(true);
                for (Deed deed : Deed.of(medals[i])) {
                    man.award(deed);
                }
            }
        }));
        steps.add(look(y, px + 0.5, 1.75, -27.2, px + 0.5, 1.15, -22.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("orden_reihe"));
        steps.add(look(y, px + 0.5, 1.72, -23.9, px + 0.5, 1.42, -22.0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("orden_kette"));
        steps.add(Step.server(level -> ShowcaseGuest.leave(level, guest[0])));
    }

    // =====================================================================================
    // Der Triumphzug
    // =====================================================================================

    /** Der Weg des Zugs: von Süden herein, einmal um den Platz, dann zum Banner. */
    private static Vec3 way(double s) {
        double in = 62.0 - RING;
        if (s < in) {
            return new Vec3(0.0, 0.0, 62.0 - s);
        }
        double round = RING * Math.PI * 2.0;
        if (s < in + round) {
            double a = Math.PI / 2.0 - (s - in) / RING;
            return new Vec3(Math.cos(a) * RING, 0.0, Math.sin(a) * RING);
        }
        return new Vec3(0.0, 0.0, Math.max(5.4, RING - (s - in - round)));
    }

    /** Ein Haus mit der Vorderseite zur Straße: {@code side} −1 links (Westen), 1 rechts; gibt zurück, wo das nächste beginnt. */
    static int lot(ServerLevel level, int y, Town town, BuildingType type, int side, int front, int z) {
        Rotation turn = side < 0 ? Rotation.CLOCKWISE_90 : Rotation.COUNTERCLOCKWISE_90;
        int[] b = extent(type, turn);
        int x = side < 0 ? -front - b[1] : front - b[0];
        TownManager.buildInstantly(level, town, type, new BlockPos(OX + x, y, OZ + z - b[2]), turn);
        return z + b[3] - b[2] + 2;
    }

    /** Ausdehnung eines gedrehten Bauplans: von x, bis x, von z, bis z. */
    private static int[] extent(BuildingType type, Rotation turn) {
        var b = type.blueprint().bounds();
        BlockPos p = new BlockPos(b.minX(), 0, b.minZ()).rotate(turn);
        BlockPos q = new BlockPos(b.maxX(), 0, b.maxZ()).rotate(turn);
        return new int[] {Math.min(p.getX(), q.getX()), Math.max(p.getX(), q.getX()), Math.min(p.getZ(), q.getZ()), Math.max(p.getZ(), q.getZ())};
    }

    static void post(ServerLevel level, int y, double x, double z, boolean flag) {
        BlockPos foot = BlockPos.containing(OX + x, y, OZ + z);
        level.setBlock(foot, Blocks.COBBLESTONE_WALL.defaultBlockState(), Block.UPDATE_ALL);
        for (int i = 1; i <= 2; i++) {
            level.setBlock(foot.above(i), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(foot.above(3), flag ? Blocks.BANNER.pick(net.minecraft.world.item.DyeColor.BLUE).defaultBlockState().setValue(net.minecraft.world.level.block.BannerBlock.ROTATION, x < 0 ? 12 : 4)
                : Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static Step ride(ServerPlayer[] guest, int[] y, double[] s, double step, int ticks) {
        return (minecraft, t) -> {
            minecraft.getSingleplayerServer().execute(() -> walk(guest[0], y[0], s, step));
            return t >= ticks;
        };
    }

    /** {@code all}: der ganze Zug; sonst nur die Feier am Banner. */
    static void triumph(Deque<Step> steps, boolean all) {
        int[] y = new int[1];
        ServerPlayer[] guest = {null};
        double[] s = {0.0, 0.0};
        land(steps, y, 2600, true);
        steps.add(look(y, 0.0, 26.0, 52.0, 0.0, 0.0, 0.0));
        // Bäume hinter den Häusern und am Platz
        double[][] trees = {{-7, -19}, {8, -20}, {-20, -24}, {21, -25}, {-34, 2}, {35, 0}, {-30, 22}, {31, 24}, {-27, 40}, {28, 42}, {-29, 56}, {27, 58}, {-36, -16}, {38, -14}, {-16, -40}, {17, -41}};
        for (int i = 0; i < trees.length; i++) {
            double[] at = trees[i];
            boolean big = i % 3 == 0;
            steps.add((minecraft, t) -> {
                minecraft.player.connection.sendCommand("place feature minecraft:" + (big ? "fancy_oak" : "birch") + " " + (int) (OX + at[0]) + " " + y[0] + " " + (int) (OZ + at[1]));
                return true;
            });
        }
        steps.add(Step.server(level -> {
            guest[0] = ShowcaseGuest.join(level, "SirSchrolli", new Vec3(OX, y[0], OZ + 62.0), 180.0f, ItemStack.EMPTY, GameType.SURVIVAL, HonourShowcase::crown);
            BlockPos banner = new BlockPos(OX, y[0], OZ);
            BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, Direction.SOUTH);
            level.setBlock(banner, lower, Block.UPDATE_ALL);
            level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            TownManager.placeBanner(guest[0], level, banner);
            Town town = Towns.of(level.getServer()).byOwner(guest[0].getUUID());
            if (town == null) {
                KingdomsAtWar.LOGGER.error("[Showcase] Keine Siedlung");
                return;
            }
            int z = 20;
            for (BuildingType type : new BuildingType[] {BuildingType.TOWNHOUSE, BuildingType.HOUSE, BuildingType.TAVERN}) {
                z = lot(level, y[0], town, type, -1, 7, z);
            }
            z = 20;
            for (BuildingType type : new BuildingType[] {BuildingType.HOUSE, BuildingType.TOWNHOUSE, BuildingType.HOUSE, BuildingType.HOUSE}) {
                z = lot(level, y[0], town, type, 1, 7, z);
            }
            lot(level, y[0], town, BuildingType.TOWNHOUSE, -1, 20, 2);
            lot(level, y[0], town, BuildingType.HOUSE, -1, 20, -10);
            lot(level, y[0], town, BuildingType.SMITHY, 1, 20, 3);
            lot(level, y[0], town, BuildingType.TOWNHOUSE, 1, 20, -9);
            TownManager.buildInstantly(level, town, BuildingType.MEMORIAL, new BlockPos(OX, y[0], OZ - 29), Rotation.CLOCKWISE_180);
            for (int i = 0; i < 9; i++) {
                post(level, y[0], -5.0, 18.5 + i * 5.0, i % 2 == 0);
                post(level, y[0], 5.0, 18.5 + i * 5.0, i % 2 == 0);
            }
            Profession[] jobs = Profession.values();
            int made = 0;
            for (int i = 0; i < 24; i++) {
                CitizenEntity c = TownManager.spawnCitizen(level, town, jobs[1 + i % (jobs.length - 1)]);
                if (c != null) {
                    made++;
                    c.snapTo(OX + (i % 2 == 0 ? -4.4 : 4.4), y[0], OZ + 22.0 + i * 1.4, 0.0f, 0.0f);
                }
            }
            SoldierType[] types = {SoldierType.CAPTAIN, SoldierType.KNIGHT, SoldierType.KNIGHT, SoldierType.KNIGHT, SoldierType.KNIGHT, SoldierType.MAN_AT_ARMS, SoldierType.MAN_AT_ARMS, SoldierType.SHIELDBEARER,
                    SoldierType.SHIELDBEARER, SoldierType.ARCHER, SoldierType.ARCHER, SoldierType.CROSSBOWMAN, SoldierType.CROSSBOWMAN, SoldierType.SPEARMAN, SoldierType.SPEARMAN, SoldierType.SWORDSMAN,
                    SoldierType.SWORDSMAN, SoldierType.SWORDSMAN};
            for (int i = 0; i < types.length; i++) {
                SoldierEntity man = soldier(level, y[0], guest[0], types[i], i, i == 0 ? 4 : i < 5 ? 3 - i / 2 : i % 2, (i % 2 == 0 ? -1.0 : 1.0), 66.0 + i, 180.0f);
                man.setMode(SoldierEntity.MODE_FOLLOW, null);
                if (i < 6) {
                    for (Deed deed : Deed.of(new int[] {0b11111, 0b00101, 0b00010, 0b01001, 0b10000, 0b00100}[i])) {
                        man.award(deed);
                    }
                }
            }
            level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), "summon minecraft:horse " + OX + " " + y[0] + " " + (OZ + 62)
                    + " {NoAI:1b,Tame:1b,Variant:0,equipment:{saddle:{id:\"minecraft:saddle\"},body:{id:\"minecraft:golden_horse_armor\"}},PersistenceRequired:1b}");
            var horses = level.getEntitiesOfClass(net.minecraft.world.entity.animal.equine.Horse.class, new net.minecraft.world.phys.AABB(OX, y[0], OZ + 62.0, OX, y[0], OZ + 62.0).inflate(4.0));
            if (horses.isEmpty() || !guest[0].startRiding(horses.getFirst(), true, true)) {
                KingdomsAtWar.LOGGER.error("[Showcase] Kein Pferd");
            }
            Triumph.victory(level.getServer(), guest[0].getUUID(), Realm.RABENSTEIN.shortName());
            KingdomsAtWar.LOGGER.info("[Showcase] Siedlung {} mit {} Bürgern, Umkreis {}", town.name(), made, town.radius());
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.server(level -> {
            Component missing = Triumph.start(guest[0]);
            KingdomsAtWar.LOGGER.info("[Showcase] Triumphzug: {}", missing == null ? "beginnt" : missing.getString());
        }));
        steps.add(ride(guest, y, s, 0.12, 110));
        IntConsumer walk = f -> Minecraft.getInstance().getSingleplayerServer().execute(() -> walk(guest[0], y[0], s, 0.14));
        if (all) {
            // ---------------------------------------------------------------- die Straße herauf
            film(steps, y, "film_triumph_strasse", 170, walk, t -> {
                Vec3 lord = way(s[1]);
                return new Vec3[] {lord.add(mix(new Vec3(-1.6, 2.3, -8.0), new Vec3(1.9, 2.9, -7.0), t)), lord.add(0.0, 1.7, 2.0)};
            });
            steps.add(Step.screenshot("triumph_strasse"));
            steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Zug: {} Blöcke, {} Zuschauer", Math.round(Triumph.progress(guest[0].getUUID())), Triumph.watchers(guest[0].getUUID()))));
            // ---------------------------------------------------------------- vom Straßenrand aus
            film(steps, y, "film_triumph_rand", 170, walk, t -> new Vec3[] {mix(new Vec3(-4.3, 3.0, 14.6), new Vec3(-3.9, 2.5, 15.2), t), mix(new Vec3(0.3, 1.5, 21.0), new Vec3(1.6, 1.2, 19.0), t)});
            steps.add(Step.screenshot("triumph_rand"));
            // ---------------------------------------------------------------- vom Banner aus rings um den Platz
            film(steps, y, "film_triumph_platz", 210, walk, t -> {
                Vec3 lord = way(Math.max(0.0, s[1] - 5.0));
                double a = Math.atan2(lord.z, lord.x);
                return new Vec3[] {new Vec3(-Math.cos(a) * 2.6, 4.6, -Math.sin(a) * 2.6), new Vec3(lord.x, 1.5, lord.z)};
            });
            steps.add(Step.screenshot("triumph_platz"));
            steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Zug: {} Blöcke, {} Zuschauer", Math.round(Triumph.progress(guest[0].getUUID())), Triumph.watchers(guest[0].getUUID()))));
        }
        // ---------------------------------------------------------------- am Banner, in der Dämmerung
        steps.add(Step.command("time set 12850"));
        steps.add((minecraft, t) -> {
            minecraft.getSingleplayerServer().execute(() -> walk(guest[0], y[0], s, 0.2));
            return s[0] > 62.0 - RING + RING * Math.PI * 2.0 + 2.0 || t > 1400;
        });
        film(steps, y, "film_triumph_feier", 110, walk, t -> new Vec3[] {mix(new Vec3(5.6, 2.1, -0.6), new Vec3(3.6, 1.9, -1.4), t), mix(new Vec3(-0.4, 1.9, 8.0), new Vec3(-0.2, 2.2, 7.0), t)});
        steps.add(Step.screenshot("triumph_feier"));
        film(steps, y, "film_triumph_feuerwerk", 130, walk, t -> new Vec3[] {mix(new Vec3(-15.0, 3.2, -15.0), new Vec3(-17.0, 6.5, -18.0), t), mix(new Vec3(1.0, 7.5, 4.0), new Vec3(1.0, 11.0, 4.0), t)});
        steps.add(Step.screenshot("triumph_feuerwerk"));
        steps.add(Step.server(level -> {
            KingdomsAtWar.LOGGER.info("[Showcase] Zug am Ende: {}", Triumph.progress(guest[0].getUUID()));
            ShowcaseGuest.leave(level, guest[0]);
        }));
    }

    /** Ein Schritt auf dem Weg ({@code s}: wie weit er ist, auf dem Server und für die Kamera). */
    private static void walk(ServerPlayer lord, int y, double[] s, double step) {
        s[0] += step;
        Vec3 at = way(s[0]);
        Vec3 next = way(s[0] + 0.4);
        float yaw = next.distanceToSqr(at) < 1.0e-4 ? lord.getYRot() : (float) (Mth.atan2(next.z - at.z, next.x - at.x) * Mth.RAD_TO_DEG) - 90.0f;
        var mover = lord.getVehicle() == null ? lord : lord.getVehicle();
        mover.snapTo(OX + at.x, y, OZ + at.z, Mth.approachDegrees(mover.getYRot(), yaw, 10.0f), 0.0f);
        mover.setYHeadRot(mover.getYRot());
        mover.setYBodyRot(mover.getYRot());
        mover.setOnGround(true);
        if (mover != lord) {
            lord.setYRot(mover.getYRot());
            lord.setYHeadRot(mover.getYRot());
            lord.setYBodyRot(mover.getYRot());
        }
        s[1] = s[0];
    }
}
