package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.Tailoring;
import io.github.sirschrolli.kingdomsatwar.tailoring.Garment;
import io.github.sirschrolli.kingdomsatwar.tailoring.TailorTableBlock;
import io.github.sirschrolli.kingdomsatwar.tailoring.TailorTableMenu;
import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Disguise;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.Deque;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung der Verkleidung ({@code verkleidung}, seit 3.7.7): Am Schneidertisch bekommt ein Wappenrock Farbe und Wappen von
 * Rabenstein (das Banner des Reichs ist die Vorlage), im Fenster sagt er, was er kann. Dann – mit Rabenstein im Krieg – in seinen Farben:
 * im Tor bei Hauptmann und Wache („Unter falscher Flagge“), von vorn vor dem Torhaus, im Hof zwischen den Fußknechten, auf dem Wehrgang
 * neben einem Bogenschützen, im Thronsaal, wo ein Ritter einen mustert (das Misstrauen wächst), vor dem Herrscher („Bis vor den Thron“) –
 * und enttarnt, wer zu lange bleibt: die Ritter gehen auf ihn los.
 */
final class DisguiseShowcase {
    /** Der zwölfte Tag – mitten im Sommer (das Gras grün). */
    private static final long DAY = 12L * 24000L;
    private static final Realm REALM = Realm.RABENSTEIN;

    private DisguiseShowcase() {}

    private static final class Stage {
        /** Mitte der Burg (Hof auf y = 0, man steht auf y = 1; nicht gedreht: eigene Koordinaten = Welt). */
        volatile BlockPos center;
        volatile BlockPos table;
    }

    static void disguise(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            minecraft.options.chunkSectionFadeInTime().set(0.0);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set " + (DAY + 4000), "gamerule advance_time false", "gamerule advance_weather false",
                "weather clear", "gamerule spawn_mobs false", "gamerule spawn_monsters false", "gamerule max_block_modifications 4000000",
                "difficulty easy", "gamemode creative", "effect clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(sync(level -> build(level, stage)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));

        // ---- 1: am Schneidertisch: der Wappenrock bekommt Farbe und Wappen von Rabenstein (die Maus neben dem Fenster)
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            Vec3 top = Vec3.atBottomCenterOf(stage.table).add(0.0, 0.9, 0.0);
            look(level, Vec3.atBottomCenterOf(stage.table).add(0.0, 1.62, 1.8), top);
            player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new TailorTableMenu(id, inventory,
                    ContainerLevelAccess.create(level, stage.table)), Component.translatable("container.kingdomsatwar.tailor_table")));
            if (player.containerMenu instanceof TailorTableMenu menu) {
                menu.getSlot(TailorTableMenu.GARMENT).set(new ItemStack(Tailoring.get(Garment.TABARD).get()));
                menu.getSlot(TailorTableMenu.BANNER).set(REALM.banner(level.registryAccess()));
                menu.broadcastChanges();
            }
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        for (int k = 0; k < 3; k++) {
            steps.add(Step.waitTicks(4));
            steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, 130, 40)));
        }
        steps.add(Step.waitTicks(4));
        steps.add(clearHud());
        steps.add(Step.screenshot("verkleidung_schneider"));
        steps.add(Step.once(minecraft -> minecraft.player.closeContainer()));
        // (der Tisch gibt Wappenrock und Banner zurück – erst danach wird das Inventar neu gefüllt)
        steps.add(Step.waitTicks(10));

        // ---- 2: Wappenrock, Umhang und Banner im Fenster (im Überlebensmodus – sonst öffnet sich das Kreativfenster)
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            player.getAbilities().invulnerable = true;
            player.onUpdateAbilities();
            var inv = player.getInventory();
            inv.clearContent();
            ItemStack banner = REALM.banner(level.registryAccess());
            inv.setItem(0, TailorTableMenu.tailor(new ItemStack(Tailoring.get(Garment.TABARD).get()), banner));
            inv.setItem(1, TailorTableMenu.tailor(new ItemStack(Tailoring.get(Garment.CLOAK).get()), banner));
            inv.setItem(2, banner);
            inv.setSelectedSlot(0);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(clearHud());
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(5));
        // (mehrmals: gleich nach dem Öffnen setzt das Fenster die Maus noch einmal in die Mitte)
        for (int k = 0; k < 3; k++) {
            steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 8, -83 + 142 + 8)));
            steps.add(Step.waitTicks(4));
        }
        steps.add(Step.screenshot("verkleidung_fenster"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));

        // ---- 3: Krieg mit Rabenstein – und im Tor halten Hauptmann und Wache einen für einen der Ihren („Unter falscher Flagge“)
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.getInventory().clearContent();
            Diplomacy.war(level, REALM, player.getUUID());
            Disguise.calm(player);
            look(level, castle(stage, 0.5, 2.62, 30.5), castle(stage, 0.5, 2.3, 21.5));
        }));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.gui.toastManager().clear();
        }));
        steps.add(Step.waitTicks(10));
        steps.add(server(level -> advanced(level, "kingdoms/false_colors"), 300));
        steps.add(Step.waitTicks(16));
        steps.add(tidy());
        steps.add(Step.screenshot("verkleidung_tor", true));

        // ---- 4: in Rabensteins Farben vor dem Torhaus (von vorn, die Kamera etwas weiter weg und tief)
        steps.add(Step.hud(false));
        steps.add(sync(level -> {
            cameraDistance(level, 5.0);
            stand(level, castle(stage, 0.5, 1.0, 50.5), 0.0f, 10.0f);
        }));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        settle(steps, "verkleidung_rock", 30);

        // ---- 5: im Hof zwischen den Fußknechten (von hinten: das Wappen auf dem Umhang)
        steps.add(sync(level -> {
            cameraDistance(level, 4.0);
            stand(level, castle(stage, 0.5, 1.0, 4.5), 180.0f, 0.0f);
        }));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        settle(steps, "verkleidung_hof", 30);

        // ---- 6: auf dem Wehrgang neben einem Bogenschützen
        steps.add(sync(level -> stand(level, castle(stage, -13.5, 12.0, 28.5), 90.0f, 4.0f)));
        settle(steps, "verkleidung_wehrgang", 30);

        // ---- 7: im Thronsaal: ein Ritter mustert einen – das Misstrauen wächst
        steps.add(sync(level -> {
            Disguise.calm(player(level));
            look(level, castle(stage, 0.5, 8.69, -11.4), castle(stage, 2.6, 8.4, -14.8));
        }));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(50));
        steps.add(tidy());
        steps.add(Step.screenshot("verkleidung_misstrauen"));

        // ---- 8: vor dem Herrscher („Bis vor den Thron“)
        steps.add(Step.once(minecraft -> minecraft.gui.toastManager().clear()));
        steps.add(sync(level -> {
            Disguise.calm(player(level));
            look(level, castle(stage, 0.5, 8.69, -16.6), castle(stage, 0.5, 8.6, -22.5));
        }));
        steps.add(server(level -> advanced(level, "kingdoms/throne_spy"), 200));
        steps.add(Step.waitTicks(24));
        steps.add(tidy());
        steps.add(Step.screenshot("verkleidung_thron", true));

        // ---- 9: wer bleibt, wird enttarnt – die Ritter gehen auf ihn los
        steps.add(server(level -> Disguise.burnt(level, player(level), REALM), 300));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            minecraft.gui.toastManager().clear();
        }));
        steps.add(Step.waitTicks(14));
        steps.add(tidy());
        steps.add(Step.screenshot("verkleidung_enttarnt"));
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.hud(false));
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Der Platz
    // =====================================================================================

    /** Ein Ort in der Burg (eigene Koordinaten, in Blöcken vom Mittelpunkt des Hofs). */
    private static Vec3 castle(Stage stage, double x, double y, double z) {
        return Vec3.atLowerCornerOf(stage.center).add(x, y, z);
    }

    /**
     * Der Platz: Rasen; im Norden die Stammburg von Rabenstein mit ihrer Besatzung, davor ein Schneidertisch. Der Spieler trägt
     * Wappenrock und Umhang in den Farben von Rabenstein.
     */
    private static void build(ServerLevel level, Stage stage) {
        ServerPlayer player = player(level);
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, player.blockPosition());
        for (Entity old : level.getEntitiesOfClass(Entity.class, new AABB(at).inflate(160.0), e -> !(e instanceof Player))) {
            old.discard();
        }
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-110, -1, -150), at.offset(110, -1, 60))) {
            level.setBlock(pos, grass, Block.UPDATE_CLIENTS);
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-70, 0, -125), at.offset(70, 44, 20))) {
            level.setBlock(pos, air, Block.UPDATE_CLIENTS);
        }
        var source = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
        level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                "fillbiome %d %d %d %d %d %d minecraft:plains", at.getX() - 110, at.getY() - 8, at.getZ() - 150, at.getX() + 110,
                at.getY() + 48, at.getZ() + 60));
        // die Stammburg von Rabenstein, das Tor nach Süden
        BlockPos center = at.offset(0, -1, -60);
        RealmCastlePiece piece = new RealmCastlePiece(REALM, center, Rotation.NONE, 377L, CastleStyle.Climate.TEMPERATE);
        BoundingBox box = piece.getBoundingBox();
        var generator = level.getChunkSource().getGenerator();
        for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) {
            for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) {
                level.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                BoundingBox chunkBox = new BoundingBox(cx << 4, level.getMinY(), cz << 4, (cx << 4) + 15, level.getMaxY(), (cz << 4) + 15);
                piece.postProcess(level, level.structureManager(), generator, RandomSource.create(1), chunkBox, new ChunkPos(cx, cz), center);
            }
        }
        stage.center = center;
        // der Schneidertisch, weit genug vor der Burg (dort ist man noch kein Eindringling)
        stage.table = at.offset(2, 0, -2);
        level.setBlock(stage.table, Tailoring.TAILOR_TABLE.get().defaultBlockState().setValue(TailorTableBlock.FACING, Direction.SOUTH),
                Block.UPDATE_ALL);
        // in den Farben von Rabenstein
        ItemStack banner = REALM.banner(level.registryAccess());
        WornAccessories.set(player, WornAccessories.of(player)
                .with(AccessorySlot.TABARD.first(), TailorTableMenu.tailor(new ItemStack(Tailoring.get(Garment.TABARD).get()), banner))
                .with(AccessorySlot.CLOAK.first(), TailorTableMenu.tailor(new ItemStack(Tailoring.get(Garment.CLOAK).get()), banner)));
        player.getInventory().clearContent();
        KingdomsAtWar.LOGGER.info("[Showcase] Verkleidung: Burg von {} bei {} (Hauptmann bei {}, Herrscher bei {})", REALM.id(), center,
                center.offset(0, 1, 21), center.offset(0, 7, -21));
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Hat der Spieler den Fortschritt {@code kingdomsatwar:<path>}? */
    private static boolean advanced(ServerLevel level, String path) {
        AdvancementHolder holder = level.getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player(level).getAdvancements().getOrStartProgress(holder).isDone();
    }

    /** Die Kamera: das Auge bei {@code eye}, der Blick auf {@code target} (im Kreativmodus schwebend, damit sie nicht fällt). */
    private static void look(ServerLevel level, Vec3 eye, Vec3 target) {
        ServerPlayer player = player(level);
        if (player.isCreative()) {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
        CaravanShowcase.look(player, eye.x, eye.y - 1.62, eye.z, target.x, target.y, target.z);
    }

    /** Der Spieler steht bei {@code feet} und blickt in Richtung {@code yaw} (für die Ansicht von außen). */
    private static void stand(ServerLevel level, Vec3 feet, float yaw, float pitch) {
        ServerPlayer player = player(level);
        player.teleportTo(level, feet.x, feet.y, feet.z, Set.of(), yaw, pitch, true);
        player.setYHeadRot(yaw);
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    /**
     * Chat und Titel leeren (über der Burg stünde sonst der Name des Reichs, in dessen Land der Vorführplatz liegt); die Meldung über
     * der Leiste und der Fortschritt bleiben.
     */
    private static Step tidy() {
        return Step.once(minecraft -> {
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.hud.clearTitles();
        });
    }

    /** Wie weit die Kamera von außen vom Spieler weg ist (sonst 4 Blöcke). */
    private static void cameraDistance(ServerLevel level, double blocks) {
        var attribute = player(level).getAttribute(Attributes.CAMERA_DISTANCE);
        if (attribute != null) {
            attribute.setBaseValue(blocks);
        }
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(6));
        steps.add(clearHud());
        steps.add(Step.screenshot(name));
    }

    /** Wartet (höchstens {@code maxTicks}), bis {@code condition} auf dem Server gilt. */
    private static Step server(Predicate<ServerLevel> condition, int maxTicks) {
        AtomicBoolean pending = new AtomicBoolean();
        AtomicBoolean met = new AtomicBoolean();
        return (minecraft, ticks) -> {
            if (met.get() || ticks > maxTicks) {
                if (!met.get()) {
                    KingdomsAtWar.LOGGER.warn("[Showcase] Verkleidung: Bedingung nach {} Takten nicht erfüllt", ticks);
                }
                return true;
            }
            if (pending.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        if (condition.test(server.overworld())) {
                            met.set(true);
                        }
                    } finally {
                        pending.set(false);
                    }
                });
            }
            return false;
        };
    }

    private static Step sync(Consumer<ServerLevel> action) {
        AtomicBoolean queued = new AtomicBoolean();
        AtomicBoolean done = new AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Verkleidung: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }
}
