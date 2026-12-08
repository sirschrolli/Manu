package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Archaeologist;
import io.github.sirschrolli.kingdomsatwar.registry.Archaeology;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.DigSite;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Die Archäologie im Bild ({@code ausgrabung}, 3.3.9): eine Ausgrabung auf einer Sommerwiese – der Schnitt mit den Erdschichten, dem
 * Mosaik, der Grundmauer und dem Grab, das Zelt, der Abraumhaufen mit dem Sieb, der Feldtisch des Archäologen unter dem Sonnendach;
 * Falko pinselt unten im Schnitt; eine kleine Ausstellung der Funde (Krone und Statuette auf Sockeln, an der Wand die alte Münze, die
 * Tontafel und die vier Bruchstücke), Brunhild trägt die Krone der alten Könige; eine zweite Grabung in der Wüste. Dazu die Funde in
 * der Hand (aus den eigenen Augen und von vorn).
 */
final class ArchaeologyShowcase {
    /** Die Grabung auf der Wiese (der erste freie Block über dem Gras). */
    private static final BlockPos MEADOW = new BlockPos(10400, 150, -12200);
    /** Die Grabung in der Wüste. */
    private static final BlockPos DESERT = new BlockPos(10700, 150, -12200);
    /** Die Ausstellung der Funde, westlich der Grabung auf der Wiese. */
    private static final BlockPos EXHIBIT = MEADOW.offset(-20, 0, -1);

    private ArchaeologyShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile java.util.UUID self;
        volatile ServerPlayer falko;
        volatile ServerPlayer brunhild;
    }

    static void ausgrabung(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "gamerule max_block_modifications 2000000", "time set 4600", "weather clear", "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (MEADOW.getX() + 2000) + " " + (MEADOW.getY() + 6) + " " + MEADOW.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Ausgrabung: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 6000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(40));

        Vec3 m = Vec3.atBottomCenterOf(MEADOW);
        // ---- die Grabung von oben
        steps.add(Step.server(level -> tp(level, stage, m.add(2.5, 8.2, 13.0), m.add(-2.0, -2.2, -2.0))));
        settle(steps, "ausgrabung_uebersicht", 80);
        // ---- in den Schnitt: Mosaik, Schichten, Grundmauer, Falko mit dem Pinsel
        steps.add(Step.server(level -> tp(level, stage, m.add(0.0, 5.2, 6.6), m.add(-1.0, -4.0, -0.8))));
        settle(steps, "ausgrabung_grube", 20);
        // ---- der Archäologe an seinem Feldtisch
        Vec3 desk = Vec3.atBottomCenterOf(MEADOW.offset(DigSite.DESK));
        steps.add(Step.server(level -> tp(level, stage, desk.add(0.7, 1.6, 2.9), desk.add(-0.3, 1.2, -0.6))));
        settle(steps, "ausgrabung_archaeologe", 20);
        // ---- die Ausstellung der Funde, Brunhild mit der Krone
        Vec3 e = Vec3.atBottomCenterOf(EXHIBIT);
        steps.add(Step.server(level -> tp(level, stage, e.add(0.5, 1.95, 4.1), e.add(0.5, 1.45, -2.0))));
        settle(steps, "ausgrabung_funde", 20);
        steps.add(Step.server(level -> {
            ServerPlayer b = stage.brunhild;
            Vec3 head = b != null ? b.position().add(0.0, 1.55, 0.0) : e.add(3.5, 1.55, 0.5);
            tp(level, stage, head.add(0.45, 0.25, 1.35), head.add(0.0, 0.15, 0.0));
        }));
        settle(steps, "ausgrabung_krone", 20);
        // ---- die Grabung in der Wüste
        Vec3 d = Vec3.atBottomCenterOf(DESERT);
        steps.add(Step.server(level -> tp(level, stage, d.add(7.0, 9.5, 14.0), d.add(-1.5, -2.5, -1.5))));
        settle(steps, "ausgrabung_wueste", 60);

        // ---- die Funde in der Hand: aus den eigenen Augen (mit der Leiste), von vorn
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Archaeology.ANCIENT_CROWN.get()));
            player.getInventory().setItem(1, new ItemStack(Archaeology.STATUETTE.get()));
            player.getInventory().setItem(2, tablet());
            player.getInventory().setItem(3, new ItemStack(Archaeology.ANCIENT_COIN.get(), 5));
            player.getInventory().setItem(4, new ItemStack(Archaeology.CROWN_CIRCLET.get()));
            player.getInventory().setItem(5, new ItemStack(Archaeology.CROWN_SPIKE.get()));
            player.getInventory().setItem(6, new ItemStack(Archaeology.CROWN_GEM.get()));
            player.getInventory().setItem(7, new ItemStack(Archaeology.CROWN_LILY.get()));
            player.getInventory().setItem(8, new ItemStack(Items.BRUSH));
            player.getInventory().setSelectedSlot(0);
            look(player, e.x + 1.5, e.y + 0.2, e.z + 3.5, e.x - 0.5, e.y + 1.2, e.z - 2.0);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(100));
        for (int slot : new int[] {0, 1, 2, 6}) {
            steps.add(Step.once(minecraft -> {
                minecraft.player.getInventory().setSelectedSlot(slot);
                ShowcaseRunner.hideHand = false;
            }));
            steps.add(Step.waitTicks(30));
            steps.add(clearHud());
            steps.add(Step.screenshot("ausgrabung_hand_" + slot));
        }
        // von vorn: draußen auf der Wiese, mit dem Rücken zur Ausstellung
        steps.add(Step.hud(false));
        steps.add(sync(level -> look(self(level, stage), e.x - 7.5, e.y, e.z + 3.5, e.x - 14.0, e.y + 1.4, e.z + 3.5)));
        steps.add(Step.once(minecraft -> {
            minecraft.player.getInventory().setSelectedSlot(1);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("ausgrabung_hand_vorn"));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(0)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("ausgrabung_hand_vorn_krone"));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(2)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("ausgrabung_hand_vorn_tafel"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(1)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("ausgrabung_hand_hinten"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
        }));

        steps.add(Step.server(level -> {
            for (ServerPlayer guest : new ServerPlayer[] {stage.brunhild, stage.falko}) {
                if (guest != null) {
                    ShowcaseGuest.leave(level, guest);
                }
            }
        }));
        steps.add(Step.quit());
    }

    private static ItemStack tablet() {
        ItemStack stack = new ItemStack(Archaeology.CLAY_TABLET.get());
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.kingdomsatwar.clay_tablet.2"));
        return stack;
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.server(ArchaeologyShowcase::tidy));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    /** Vor jedem Bild: nichts liegt herum. */
    private static void tidy(ServerLevel level) {
        for (BlockPos c : new BlockPos[] {MEADOW, DESERT}) {
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(48.0, 24.0, 48.0))) {
                item.discard();
            }
        }
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static void build(ServerLevel level, Stage stage) {
        RandomSource random = RandomSource.create(3309L);
        // ---- die Wiese: Gras über Erde, eben um die Grabung, weiter draußen sanfte Hügel
        for (int dx = -60; dx <= 60; dx++) {
            for (int dz = -50; dz <= 50; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                double t = Math.min(1.0, Math.max(0.0, (r - 20.0) / 18.0));
                double far = t * t * (3.0 - 2.0 * t);
                // sanfte Wellen schräg durcheinander (keine Ringe um die Grabung)
                double wave = 1.3 * Math.sin(0.071 * dx + 0.043 * dz + 0.5) + 1.1 * Math.sin(-0.052 * dx + 0.089 * dz + 1.7)
                        + 0.7 * Math.sin(0.11 * dx - 0.07 * dz + 2.9);
                int hill = (int) Math.round(Math.max(0.0, far * (wave + 1.4)));
                for (int y = -7; y <= hill - 1; y++) {
                    level.setBlock(MEADOW.offset(dx, y, dz), y == hill - 1 ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : y < -4 ? Blocks.STONE.defaultBlockState() : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                for (int y = hill; y <= 24; y++) {
                    level.setBlock(MEADOW.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // ---- die Wüste: Sand über Sandstein
        for (int dx = -44; dx <= 44; dx++) {
            for (int dz = -40; dz <= 40; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                double t = Math.min(1.0, Math.max(0.0, (r - 18.0) / 16.0));
                double far = t * t * (3.0 - 2.0 * t);
                double wave = 1.5 * Math.sin(0.083 * dx + 0.031 * dz + 1.2) + 1.0 * Math.sin(-0.047 * dx + 0.097 * dz + 0.4)
                        + 0.6 * Math.sin(0.13 * dx + 0.05 * dz + 2.2);
                int dune = (int) Math.round(Math.max(0.0, far * (wave + 1.2)));
                for (int y = -8; y <= dune - 1; y++) {
                    level.setBlock(DESERT.offset(dx, y, dz), y < -4 ? Blocks.SANDSTONE.defaultBlockState() : Blocks.SAND.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                }
                for (int y = dune; y <= 20; y++) {
                    level.setBlock(DESERT.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // ---- die Grabungen
        site(level, MEADOW, DigSite.GRASS, 3309L);
        site(level, DESERT, DigSite.SAND, 4409L);
        // ---- Blumen und Gras auf der Wiese, ein paar Eichen in der Ferne; Kakteen und verdorrte Büsche in der Wüste
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        List<BlockPos> trees = new ArrayList<>();
        for (int k = 0; k < 400 && trees.size() < 10; k++) {
            int dx = random.nextInt(116) - 58;
            int dz = random.nextInt(96) - 48;
            if (dx * dx + dz * dz < 26 * 26) {
                continue;
            }
            BlockPos at = surface(level, MEADOW.offset(dx, 0, dz));
            if (at == null || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK) || trees.stream().anyMatch(t -> t.distSqr(at) < 64.0)) {
                continue;
            }
            if (features.getOrThrow(random.nextInt(3) == 0 ? net.minecraft.data.worldgen.features.TreeFeatures.BIRCH
                    : net.minecraft.data.worldgen.features.TreeFeatures.OAK).value().place(level, level.getChunkSource().getGenerator(), random, at)) {
                trees.add(at);
            }
        }
        for (int k = 0; k < 900; k++) {
            int dx = random.nextInt(116) - 58;
            int dz = random.nextInt(96) - 48;
            if (dx * dx + dz * dz < 15 * 15 || Math.abs(dx + 20) < 7 && Math.abs(dz + 1) < 10) {
                continue;
            }
            BlockPos at = surface(level, MEADOW.offset(dx, 0, dz));
            if (at == null || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK) || !level.getBlockState(at).isAir()) {
                continue;
            }
            int f = random.nextInt(14);
            BlockState plant = f < 7 ? Blocks.SHORT_GRASS.defaultBlockState() : f < 8 ? Blocks.POPPY.defaultBlockState()
                    : f < 9 ? Blocks.DANDELION.defaultBlockState() : f < 10 ? Blocks.CORNFLOWER.defaultBlockState()
                    : f < 11 ? Blocks.OXEYE_DAISY.defaultBlockState() : f < 12 ? Blocks.AZURE_BLUET.defaultBlockState()
                    : Blocks.SHORT_GRASS.defaultBlockState();
            level.setBlock(at, plant, Block.UPDATE_CLIENTS);
        }
        for (int k = 0; k < 90; k++) {
            int dx = random.nextInt(84) - 42;
            int dz = random.nextInt(76) - 38;
            if (dx * dx + dz * dz < 17 * 17) {
                continue;
            }
            BlockPos at = surface(level, DESERT.offset(dx, 0, dz));
            if (at == null || !level.getBlockState(at.below()).is(Blocks.SAND)) {
                continue;
            }
            if (k % 3 == 0 && level.getBlockState(at.east()).isAir() && level.getBlockState(at.west()).isAir()
                    && level.getBlockState(at.north()).isAir() && level.getBlockState(at.south()).isAir()) {
                int tall = 1 + random.nextInt(3);
                for (int y = 0; y < tall; y++) {
                    level.setBlock(at.above(y), Blocks.CACTUS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            } else {
                level.setBlock(at, Blocks.DEAD_BUSH.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        exhibit(level);

        // ---- die Gäste: Falko unten im Schnitt mit dem Pinsel (vor der Erde über dem Mosaik), Brunhild mit der Krone in der Ausstellung
        Vec3 falkoAt = new Vec3(MEADOW.getX() + 1.5, MEADOW.getY() + DigSite.FLOOR + 1, MEADOW.getZ() - 0.5);
        stage.falko = ShowcaseGuest.join(level, "Falko", falkoAt, 90.0f, new ItemStack(Items.BRUSH), GameType.SURVIVAL);
        stage.falko.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 900, 4, false, false));
        stage.falko.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        stage.falko.setShiftKeyDown(true);
        stage.falko.setXRot(35.0f);
        Vec3 brunhildAt = Vec3.atBottomCenterOf(EXHIBIT.offset(3, 0, 0));
        stage.brunhild = ShowcaseGuest.join(level, "Brunhild", brunhildAt, 15.0f, new ItemStack(Archaeology.STATUETTE.get()), GameType.SURVIVAL);
        stage.brunhild.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Archaeology.ANCIENT_CROWN.get()));
        stage.brunhild.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
        // der Archäologe blickt zur Kamera, die über den Feldtisch schaut
        for (Archaeologist a : level.getEntitiesOfClass(Archaeologist.class, new AABB(MEADOW).inflate(20.0), Entity::isAlive)) {
            a.setNoAi(true);
            float yaw = (float) (-Math.atan2(0.7, 2.9) * 180.0 / Math.PI);
            a.snapTo(a.getX(), a.getY(), a.getZ(), yaw, 0.0f);
            a.setYHeadRot(yaw);
            a.setYBodyRot(yaw);
        }

        // die Biome: Ebene und Wüste (für die Farben von Gras und Laub)
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        for (Object[] area : new Object[][] {{MEADOW, 60, 50, "minecraft:plains"}, {DESERT, 44, 40, "minecraft:desert"}}) {
            BlockPos c = (BlockPos) area[0];
            int rx = (int) area[1];
            int rz = (int) area[2];
            level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT, "fillbiome %d %d %d %d %d %d %s",
                    c.getX() - rx, c.getY() - 10, c.getZ() - rz, c.getX() + rx, c.getY() + 24, c.getZ() + rz, area[3]));
        }
        List<CompletableFuture<?>> pending = new ArrayList<>();
        lightOf(level, MEADOW, 60, pending);
        lightOf(level, DESERT, 44, pending);
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    /** Baut eine Grabung wie die Weltgenerierung (alle Chunks auf einmal, in voller Höhe). */
    private static void site(ServerLevel level, BlockPos origin, int ground, long seed) {
        SitePiece piece = DigSite.piece(origin, Rotation.NONE, seed, ground);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5), all,
                ChunkPos.containing(origin), origin);
    }

    /**
     * Die Ausstellung: ein Boden aus poliertem Andesit, hinten eine Wand aus dunkler Eiche mit Bilderrahmen (die alte Münze, die
     * Tontafel, die vier Bruchstücke), davor auf zwei Sockeln die Krone und die Statuette, an den Seiten Laternen.
     */
    private static void exhibit(ServerLevel level) {
        BlockPos o = EXHIBIT;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                level.setBlock(o.offset(dx, -1, dz), (dx + dz) % 2 == 0 ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                        : Blocks.POLISHED_DIORITE.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = 0; y <= 5; y++) {
                    level.setBlock(o.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int dx = -4; dx <= 4; dx++) {
            for (int y = 0; y <= 3; y++) {
                boolean edge = dx == -4 || dx == 4 || y == 3;
                level.setBlock(o.offset(dx, y, -3), edge ? Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState() : Blocks.DARK_OAK_PLANKS.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
            }
        }
        // die Sockel mit Krone und Statuette (beide zur Kamera gewandt)
        for (int[] p : new int[][] {{-1, -1}, {1, -1}}) {
            level.setBlock(o.offset(p[0], 0, p[1]), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(o.offset(-1, 1, -1), Archaeology.ANCIENT_CROWN.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
        level.setBlock(o.offset(1, 1, -1), Archaeology.STATUETTE.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
        // Laternen auf den Ecken der Wand
        for (int dx : new int[] {-4, 4}) {
            level.setBlock(o.offset(dx, 4, -3), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // die Rahmen an der Wand: oben die Münze, die Tontafel; darunter die vier Bruchstücke
        List<ItemStack> top = List.of(new ItemStack(Archaeology.ANCIENT_COIN.get()), tablet());
        List<ItemStack> fragments = List.of(new ItemStack(Archaeology.CROWN_CIRCLET.get()), new ItemStack(Archaeology.CROWN_SPIKE.get()),
                new ItemStack(Archaeology.CROWN_GEM.get()), new ItemStack(Archaeology.CROWN_LILY.get()));
        for (int i = 0; i < top.size(); i++) {
            frame(level, o.offset(i == 0 ? -1 : 1, 2, -2), top.get(i));
        }
        for (int i = 0; i < fragments.size(); i++) {
            frame(level, o.offset(new int[] {-3, -2, 2, 3}[i], 1 + (i == 1 || i == 2 ? 1 : 0), -2), fragments.get(i));
        }
    }

    private static void frame(ServerLevel level, BlockPos at, ItemStack stack) {
        ItemFrame frame = new ItemFrame(level, at, Direction.SOUTH);
        frame.setItem(stack, false);
        level.addFreshEntity(frame);
    }

    /** Der erste freie Platz über dem Boden in dieser Säule (bis 20 Blöcke über {@code column}); {@code null}: keiner. */
    private static BlockPos surface(ServerLevel level, BlockPos column) {
        for (int y = 20; y >= -6; y--) {
            BlockPos pos = new BlockPos(column.getX(), column.getY() + y, column.getZ());
            BlockState below = level.getBlockState(pos.below());
            if ((level.getBlockState(pos).isAir() || level.getBlockState(pos).canBeReplaced()) && level.getFluidState(pos).isEmpty()
                    && !below.isAir() && below.getFluidState().isEmpty() && !below.canBeReplaced()) {
                return pos;
            }
        }
        return null;
    }

    // =====================================================================================
    // Kamera
    // =====================================================================================

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static void tp(ServerLevel level, Stage stage, Vec3 eye, Vec3 target) {
        ServerPlayer player = self(level, stage);
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f", player.getScoreboardName(),
                eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void look(ServerPlayer player, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dy = ty - (y + 1.62);
        double dz = tz - z;
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true);
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    /** Wie {@code Step.server}, aber der Ablauf wartet, bis der Server es getan hat. */
    private static Step sync(java.util.function.Consumer<ServerLevel> action) {
        java.util.concurrent.atomic.AtomicBoolean queued = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Ausgrabung: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }

    private static void lightOf(ServerLevel level, BlockPos center, int radius, List<CompletableFuture<?>> pending) {
        var light = level.getChunkSource().getLightEngine();
        for (int cx = (center.getX() - radius) >> 4; cx <= (center.getX() + radius) >> 4; cx++) {
            for (int cz = (center.getZ() - radius) >> 4; cz <= (center.getZ() + radius) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
    }
}
