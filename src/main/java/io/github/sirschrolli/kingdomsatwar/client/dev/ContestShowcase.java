package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.fishing.FishingScreen;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.fishing.AnglerTrophyBlock;
import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies;
import io.github.sirschrolli.kingdomsatwar.fishing.Fishing;
import io.github.sirschrolli.kingdomsatwar.fishing.FishingContest;
import io.github.sirschrolli.kingdomsatwar.fishing.HookAccess;
import io.github.sirschrolli.kingdomsatwar.registry.Angling;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillagePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.util.Deque;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung des Angelwettbewerbs ({@code angelwettbewerb}, seit 3.7.8): ein Fachwerkdorf an einem Teich – die Fischerhütte mit ihrem
 * Steg, dahinter Wohnhaus, Bäckerei und Windmühle –, am siebten Sommertag. Am Morgen die Ansage und oben die Leiste; der Fischer
 * übernimmt die Führung; der Spieler auf dem Steg wirft aus, der Drill, ein Stör von 168 cm – „Du führst!“; bei Sonnenuntergang die
 * Siegerehrung; die drei Pokale auf einem Siegertreppchen am Ufer, der goldene im Fenster und in der Hand.
 */
final class ContestShowcase {
    /** Der siebte Tag des Sommers (Tag 14): der Angelwettbewerb. */
    private static final long DAY = 14L * 24000L;

    private ContestShowcase() {}

    private static final class Stage {
        volatile Vec3 base;
        volatile BlockPos center;
    }

    static void contest(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            minecraft.options.chunkSectionFadeInTime().set(0.0);
            ShowcaseRunner.hideHand = true;
            minecraft.gui.hud.getChat().clearMessages(false);
        }));
        for (String command : new String[] {"time set " + (DAY + 600), "gamerule advance_time false", "gamerule advance_weather false",
                "weather clear", "gamerule spawn_mobs false", "gamerule spawn_monsters false", "gamerule random_tick_speed 0",
                "gamerule max_block_modifications 4000000", "difficulty peaceful", "gamemode creative", "effect clear @s", "clear",
                // was sonst mitten in die Bilder platzte: freigeschaltete Rezepte, der erste Fang, die erste Silbermünze
                "recipe give @s *", "advancement grant @s only kingdomsatwar:adventure/fishing",
                "advancement grant @s only kingdomsatwar:kingdoms/silver"}) {
            steps.add(Step.command(command));
        }
        steps.add(sync(level -> build(level, stage)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        // (ein erfahrener Held: kein Aufstieg mitten in der Siegerehrung; dessen Szene ist vorbei, ehe das erste Bild kommt)
        steps.add(Step.waitTicks(160));

        // ---- 1: der Morgen des Wettbewerbs – die Ansage im Chat, oben die Leiste; das Dorf am Teich
        steps.add(sync(level -> look(level, at(stage, 4.0, 6.5, 27.0), at(stage, 2.0, 1.5, -2.0))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.command("time set " + (DAY + 1500)));
        steps.add(sync(level -> {
            FishingContest.Contest contest = FishingContest.open(level, stage.center, "Birkenau");
            contest.clearRivals();
            contest.plant("Bert", FishSpecies.RIVER_PERCH, 31, 1800L);
            contest.plant("Agnes", FishSpecies.CARP, 58, 2000L);
            contest.plant("Hanno", FishSpecies.PIKE, 104, 3000L);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        steps.add(tidyTitles());
        steps.add(Step.screenshot("angeln_dorf"));

        // ---- 2: der Fischer übernimmt die Führung (ein Hecht von 104 cm)
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(sync(level -> look(level, at(stage, 3.5, 1.62, 7.3), at(stage, -14.0, 0.9, 13.6))));
        steps.add(Step.command("time set " + (DAY + 3100)));
        steps.add(Step.waitTicks(50));
        steps.add(tidyTitles());
        steps.add(Step.screenshot("angeln_rivale"));

        // ---- 3: der Spieler auf dem Steg wirft aus (von vorn: dahinter die Hütte und das Dorf)
        steps.add(Step.hud(false));
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            player.getAbilities().invulnerable = true;
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FISHING_ROD));
            player.getInventory().setSelectedSlot(0);
            stand(level, at(stage, 3.5, 0.0, 7.3), 0.0f, 16.0f);
        }));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(cast(stage, 3.5, -0.6, 12.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(clearHud());
        steps.add(Step.screenshot("angeln_steg"));

        // ---- 4 und 5: der Drill – und der Fang: ein Stör von 168 cm
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(sync(level -> {
            stand(level, at(stage, 3.5, 0.0, 7.3), 0.0f, 22.0f);
            Fishing.devSpecies = FishSpecies.STURGEON;
            Fishing.devCm = 168;
        }));
        steps.add(Step.command("time set " + (DAY + 3600)));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(10));
        steps.add(cast(stage, 3.5, -0.6, 11.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(biteAndReel());
        fight(steps);

        // ---- 6: „Du führst!“ – oben steht nun der Spieler vorn (der Blick über den Teich zum Fischer am anderen Ufer)
        steps.add(sync(level -> stand(level, at(stage, 3.5, 0.0, 7.3), 52.0f, 7.0f)));
        steps.add(Step.waitTicks(16));
        steps.add(tidyTitles());
        steps.add(Step.screenshot("angeln_fuehrung"));

        // ---- 7: Sonnenuntergang – die Siegerehrung
        steps.add(sync(level -> stand(level, at(stage, 3.5, 0.0, 7.0), 75.0f, -6.0f)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.toastManager().clear();
        }));
        steps.add(Step.command("time set " + (DAY + FishingContest.UNTIL)));
        steps.add(Step.waitTicks(36));
        steps.add(Step.screenshot("angeln_sieg", true));

        // ---- 8: die drei Pokale auf dem Siegertreppchen am Ufer
        steps.add(Step.hud(false));
        steps.add(Step.command("time set " + (DAY + 9500)));
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            look(level, at(stage, 11.5, 2.5, 1.75), at(stage, 11.5, 1.95, -1.0));
        }));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = true;
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        }));
        settle(steps, "angeln_pokale", 30);

        // ---- 9: der goldene Pokal im Fenster (mit Dorf, Fisch und Größe)
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            stand(level, at(stage, 3.5, 0.0, 7.0), 30.0f, 12.0f);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        steps.add(Step.waitTicks(20));
        steps.add(clearHud());
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(5));
        int[] slot = {1};
        steps.add(Step.once(minecraft -> {
            var inventory = minecraft.player.getInventory();
            for (int i = 0; i < 9; i++) {
                if (inventory.getItem(i).is(Angling.GOLD_TROPHY.get().asItem())) {
                    slot[0] = i;
                }
            }
        }));
        for (int k = 0; k < 3; k++) {
            steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 18 * slot[0] + 8, -83 + 142 + 8)));
            steps.add(Step.waitTicks(4));
        }
        steps.add(Step.screenshot("angeln_fenster"));
        steps.add(Step.screen(minecraft -> null));

        // ---- 10: der Pokal in der Hand – aus eigener Sicht, von hinten und von vorn
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
            minecraft.player.getInventory().setSelectedSlot(slot[0]);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(Step.waitTicks(20));
        steps.add(clearHud());
        steps.add(Step.screenshot("angeln_hand"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("angeln_hand_hinten"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("angeln_hand_vorn"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.getInventory().clearContent();
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            FishingContest.reset();
        }));
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Angeln
    // =====================================================================================

    /** Wirft den Haken an eine Stelle (als hätte der Spieler ihn dorthin geworfen). */
    private static Step cast(Stage stage, double x, double y, double z) {
        return sync(level -> {
            ServerPlayer player = player(level);
            if (player.fishing != null) {
                player.fishing.discard();
            }
            Vec3 spot = at(stage, x, y, z);
            FishingHook hook = new FishingHook(player, level, 0, 0);
            hook.snapTo(spot.x, spot.y, spot.z, 0.0f, 0.0f);
            hook.setDeltaMovement(0.0, -0.05, 0.0);
            level.addFreshEntity(hook);
        });
    }

    /** Ein Fisch beißt, und der Spieler zieht an. */
    private static Step biteAndReel() {
        return sync(level -> {
            ServerPlayer player = player(level);
            if (player.fishing != null) {
                ((HookAccess) player.fishing).kingdomsatwar$forceBite();
                player.fishing.retrieve(player.getMainHandItem());
            }
        });
    }

    /** Der Drill läuft von selbst; ein Bild mittendrin und eins vom Fang. */
    private static void fight(Deque<Step> steps) {
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof FishingScreen, 80));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof FishingScreen screen) {
                screen.devAuto(true);
            } else {
                KingdomsAtWar.LOGGER.error("[Showcase] Angelwettbewerb: kein Drill");
            }
        }));
        steps.add(Step.waitTicks(45));
        steps.add(Step.screenshot("angeln_drill"));
        steps.add(Step.until(() -> !(Minecraft.getInstance().gui.screen() instanceof FishingScreen screen)
                || (screen.outcome() != 0 && (screen.outcome() < 0 || screen.confirmed())), 700));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("angeln_fang"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
    }

    // =====================================================================================
    // Der Platz
    // =====================================================================================

    private static Vec3 at(Stage stage, double dx, double dy, double dz) {
        return stage.base.add(dx, dy, dz);
    }

    /**
     * Das Dorf am Teich: Rasen, im Süden ein Teich (bis drei Blöcke tief, mit Sand am Ufer, Seerosen und Schilf), am Nordufer die
     * Fischerhütte mit dem Steg ins Wasser; dahinter am Dorfplatz Wohnhaus, Bäckerei und Windmühle, ringsum Bäume. Am Wasser der Fischer
     * Hanno, die Bäckerin Agnes und der Bauer Bert aus Birkenau; am Ufer rechts das Siegertreppchen mit den drei Pokalen.
     */
    private static void build(ServerLevel level, Stage stage) {
        ServerPlayer player = player(level);
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, player.blockPosition());
        for (Entity old : level.getEntitiesOfClass(Entity.class, new AABB(at).inflate(140.0), e -> !(e instanceof Player))) {
            old.discard();
        }
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-90, -4, -80), at.offset(90, -1, 80))) {
            level.setBlock(pos, pos.getY() == at.getY() - 1 ? grass : dirt, Block.UPDATE_CLIENTS);
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-70, 0, -60), at.offset(70, 30, 60))) {
            level.setBlock(pos, air, Block.UPDATE_CLIENTS);
        }
        var source = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
        level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                "fillbiome %d %d %d %d %d %d minecraft:plains", at.getX() - 90, at.getY() - 8, at.getZ() - 80, at.getX() + 90, at.getY() + 32,
                at.getZ() + 80));
        stage.base = Vec3.atBottomCenterOf(at).add(-0.5, 0.0, -0.5);

        // der Teich: eine Ellipse, Wasser von y −4 bis −2 (die Oberfläche einen Block unter dem Rasen), Sand am Rand und am Grund
        RandomSource random = RandomSource.create(378L);
        for (int x = -20; x <= 22; x++) {
            for (int z = 0; z <= 30; z++) {
                double e = Math.pow((x - 1) / 16.0, 2) + Math.pow((z - 14) / 10.0, 2);
                BlockPos column = at.offset(x, 0, z);
                if (e <= 1.0) {
                    level.setBlock(column.below(1), air, Block.UPDATE_CLIENTS);
                    for (int y = 2; y <= 4; y++) {
                        boolean shallow = e > 0.8 && y == 4;
                        level.setBlock(column.below(y), shallow ? Blocks.SAND.defaultBlockState() : Blocks.WATER.defaultBlockState(),
                                Block.UPDATE_CLIENTS);
                    }
                    level.setBlock(column.below(5), (random.nextInt(4) == 0 ? Blocks.GRAVEL : Blocks.SAND).defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (e <= 1.22) {
                    level.setBlock(column.below(1), Blocks.SAND.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // Seerosen und Schilf
        for (int i = 0; i < 16; i++) {
            int x = -12 + random.nextInt(26);
            int z = 9 + random.nextInt(12);
            BlockPos pad = at.offset(x, -1, z);
            if ((x < 0 || x > 7) && level.getBlockState(pad).isAir() && level.getBlockState(pad.below()).is(Blocks.WATER)) {
                level.setBlock(pad, Blocks.LILY_PAD.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int[] reed : new int[][] {{-14, 8}, {-15, 9}, {-13, 20}, {16, 7}, {17, 9}, {15, 21}, {-8, 23}, {10, 24}}) {
            BlockPos base = at.offset(reed[0], 0, reed[1]);
            for (int dy = 0; dy < 4; dy++) {
                BlockPos ground = base.below(1 + dy);
                if (level.getBlockState(ground).is(Blocks.SAND) || level.getBlockState(ground).is(Blocks.GRASS_BLOCK)) {
                    for (int h = 0; h < 2 + random.nextInt(2); h++) {
                        level.setBlock(ground.above(1 + h), Blocks.SUGAR_CANE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                    break;
                }
            }
        }

        // das Dorf: die Fischerhütte am Ufer (der Steg nach Süden ins Wasser), dahinter Wohnhaus, Bäckerei und Windmühle
        place(level, VillageBuilding.FISHING_HUT, at.offset(0, -1, -2), Rotation.NONE, 81L);
        place(level, VillageBuilding.HOUSE, at.offset(-8, -1, -9), Rotation.CLOCKWISE_180, 82L);
        place(level, VillageBuilding.BAKERY, at.offset(5, -1, -17), Rotation.CLOCKWISE_180, 83L);
        place(level, VillageBuilding.WINDMILL, at.offset(19, -1, -9), Rotation.CLOCKWISE_180, 84L);
        // die Bewohner der einzelnen Gebäude gehören zu keinem Dorf: weg damit, die drei aus Birkenau kommen gleich
        for (VillagerEntity villager : level.getEntitiesOfClass(VillagerEntity.class, new AABB(at).inflate(60.0))) {
            villager.discard();
        }
        for (int[] tree : new int[][] {{-26, -6}, {-24, 8}, {-30, 22}, {27, 4}, {30, -8}, {29, 24}, {-20, -26}, {-6, -30}, {26, -28}, {12, -34}}) {
            tree(level, tree[0] % 3 == 0 ? "birch" : tree[1] % 4 == 0 ? "fancy_oak" : "oak", at.offset(tree[0], 0, tree[1]), 31L * tree[0] + tree[1]);
        }
        BlockPos center = at.offset(1, 0, -8);
        stage.center = center;
        // der Fischer angelt am Westufer, der Bauer schaut ihm zu, die Bäckerin steht am Nordufer (der Steg gehört dem Spieler)
        resident(level, VillageProfession.FISHER, "Hanno", center, at(stage, -16.0, 0.0, 14.0), -90.0f, true);
        resident(level, VillageProfession.FARMER, "Bert", center, at(stage, -18.5, 0.0, 16.8), -110.0f, false);
        resident(level, VillageProfession.BAKER, "Agnes", center, at(stage, 8.5, 0.0, 2.4), 30.0f, false);
        // ein erfahrener Held (kein Aufstieg mitten in der Siegerehrung), und das Reich ringsum kennt er schon (keine Ansage dazwischen)
        io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.setExperience(player, io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.total(12));
        java.util.List<String> seen = new java.util.ArrayList<>(player.getData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.REALMS_SEEN));
        for (int dx = -96; dx <= 96; dx += 16) {
            for (int dz = -96; dz <= 96; dz += 16) {
                var realm = io.github.sirschrolli.kingdomsatwar.war.RealmMap.owner(level, at.offset(dx, 0, dz));
                if (realm != null && !seen.contains(realm.id())) {
                    seen.add(realm.id());
                }
            }
        }
        player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.REALMS_SEEN, java.util.List.copyOf(seen));

        // das Siegertreppchen am Ufer rechts: Gold in der Mitte (zwei Stufen hoch), Silber links, Bronze rechts, mit Blick über den Teich
        BlockState step = Blocks.SPRUCE_PLANKS.defaultBlockState();
        level.setBlock(at.offset(11, 0, -1), step, Block.UPDATE_CLIENTS);
        level.setBlock(at.offset(11, 1, -1), step, Block.UPDATE_CLIENTS);
        level.setBlock(at.offset(10, 0, -1), step, Block.UPDATE_CLIENTS);
        level.setBlock(at.offset(12, 0, -1), step, Block.UPDATE_CLIENTS);
        trophy(level, Angling.GOLD_TROPHY.get(), at.offset(11, 2, -1));
        trophy(level, Angling.SILVER_TROPHY.get(), at.offset(10, 1, -1));
        trophy(level, Angling.BRONZE_TROPHY.get(), at.offset(12, 1, -1));

        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        KingdomsAtWar.LOGGER.info("[Showcase] Angelwettbewerb: Dorf am Teich bei {}, Dorfplatz {}", at, center);
    }

    private static void place(ServerLevel level, VillageBuilding kind, BlockPos origin, Rotation rotation, long seed) {
        VillageShowcase.build(level, KingdomVillagePiece.single(VillageStyle.TIMBER, 0, kind, origin, rotation, seed));
    }

    private static void trophy(ServerLevel level, AnglerTrophyBlock block, BlockPos pos) {
        level.setBlock(pos, block.defaultBlockState().setValue(AnglerTrophyBlock.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
    }

    private static void resident(ServerLevel level, VillageProfession profession, String name, BlockPos center, Vec3 pos, float yaw, boolean rod) {
        VillagerEntity villager = ModEntities.VILLAGER.get().create(level, EntitySpawnReason.COMMAND);
        if (villager == null) {
            return;
        }
        villager.setup(profession, name.length() % 3, name, center, "Birkenau", null, null, name.hashCode());
        villager.snapTo(pos.x, pos.y, pos.z, yaw, 0.0f);
        villager.setYHeadRot(yaw);
        villager.setYBodyRot(yaw);
        villager.setNoAi(true);
        villager.setPersistenceRequired();
        if (rod) {
            villager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.FISHING_ROD));
        }
        level.addFreshEntity(villager);
    }

    private static void tree(ServerLevel level, String name, BlockPos at, long seed) {
        Feature feature = level.registryAccess().lookupOrThrow(Registries.FEATURE)
                .getOrThrow(ResourceKey.create(Registries.FEATURE, Identifier.withDefaultNamespace(name))).value();
        for (int attempt = 0; attempt < 6; attempt++) {
            if (feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed + attempt * 97L), at)) {
                return;
            }
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Die Kamera: das Auge bei {@code eye}, der Blick auf {@code target} (im Kreativmodus schwebend). */
    private static void look(ServerLevel level, Vec3 eye, Vec3 target) {
        ServerPlayer player = player(level);
        if (player.isCreative()) {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
        CaravanShowcase.look(player, eye.x, eye.y - 1.62, eye.z, target.x, target.y, target.z);
    }

    /** Der Spieler steht bei {@code feet} und blickt in Richtung {@code yaw}. */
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

    /** Nur die Titel weg (der Name der Gegend); Chat, Leiste und Meldungen bleiben. */
    private static Step tidyTitles() {
        return Step.once(minecraft -> minecraft.gui.hud.clearTitles());
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(6));
        steps.add(clearHud());
        steps.add(Step.screenshot(name));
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Angelwettbewerb: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }
}
