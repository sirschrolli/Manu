package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.renderer.biome.CompanionBirdRenderer;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.CompanionBird;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.OwlEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.RavenEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildFox;
import io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung „Neue Begleiter“ (2.5.4, {@code neue_begleiter}) auf einer Waldlichtung in der Taiga (eine Ecke verschneit): Raben am
 * Boden und auf den Zaunpfählen; geduckt mit einem Goldklümpchen – der Rabe nimmt an; der Späher bei Nacht (die Monster im Wald
 * leuchten); der Uhu in der Dämmerung auf dem umgestürzten Stamm, die Schneeeule im Schnee; bei Tag die dösende Eule und die, die
 * den Kopf ganz herumdreht; die Eule im Nachtflug unter dem Mond; der Fuchs, der seinem Herrn einen Fund bringt; alle drei zusammen.
 * Die Bilder zeigen gestellte Tiere (ohne eigenen Willen, Flügelhaltung fest).
 */
final class WildCompanionShowcase {
    private WildCompanionShowcase() {}

    private static final int KX = 7700;
    private static final int KZ = 6000;
    private static final int SY = 200;
    /** Flügelhaltungen {Zeit in Ticks, Flügelschlag}: gleiten; die Schwingen tief unten (Eule). */
    private static final float[] GLIDE = {100.0f, 0.0f};
    private static final float[] OWL_DOWN = {2.6f, 1.0f};
    /** Die Eule dreht den Kopf ganz herum (der Leib bleibt). */
    private static final float[] HEAD_BACK = {200.0f, Float.NaN, 132.0f};

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Der Zuschauer schwebt mit dem Auge bei {@code eye} (relativ zur Lichtung) und schaut auf {@code at}. */
    private static void hover(ServerPlayer player, Vec3 eye, Vec3 at) {
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        CaravanShowcase.look(player, KX + eye.x, SY + eye.y - 1.62, KZ + eye.z, KX + at.x, SY + at.y, KZ + at.z);
    }

    /** Der Spieler steht (relativ) bei {@code feet} und schaut auf {@code at}. */
    private static void stand(ServerPlayer player, Vec3 feet, Vec3 at) {
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
        CaravanShowcase.look(player, KX + feet.x, SY + feet.y, KZ + feet.z, KX + at.x, SY + at.y, KZ + at.z);
    }

    private static void aim(Minecraft minecraft, float yaw, float pitch) {
        minecraft.player.setYRot(yaw);
        minecraft.player.setXRot(pitch);
        minecraft.player.yRotO = yaw;
        minecraft.player.xRotO = pitch;
        minecraft.player.setYHeadRot(yaw);
        minecraft.player.yHeadRotO = yaw;
        minecraft.player.setYBodyRot(yaw);
        minecraft.player.yBodyRotO = yaw;
    }

    private static Step fov(int degrees) {
        return Step.once(minecraft -> minecraft.options.fov().set(degrees));
    }

    /** Blickrichtung (Grad) von a nach b, wie Minecraft sie zählt. */
    private static float yaw(double ax, double az, double bx, double bz) {
        return (float) (-Math.atan2(bx - ax, bz - az) * 180.0 / Math.PI);
    }

    /** Ein Vogel ohne eigenen Willen (relativ zur Lichtung); {@code tame}: gehört dem Spieler (ohne Fortschritt), wach. */
    private static <T extends CompanionBird> T bird(ServerLevel level, EntityType<T> type, double x, double y, double z, float yaw, int variant,
            boolean tame, boolean flying) {
        return BiomeBeastShowcase.creature(level, type, KX + x, SY + y, KZ + z, yaw, b -> {
            b.setVariant(variant);
            b.setAge(0);
            if (tame) {
                b.setTame(true, true);
                b.setOwner(player(level));
                b.setOrderedToSit(false);
            }
            if (flying) {
                b.setFlying(true);
            }
        });
    }

    private static WildFox fox(ServerLevel level, double x, double y, double z, float yaw, WildFox.Breed breed, boolean tame) {
        return BiomeBeastShowcase.creature(level, ModEntities.FOX.get(), KX + x, SY + y, KZ + z, yaw, f -> {
            f.setBreed(breed);
            f.setAge(0);
            if (tame) {
                f.setOwner(player(level));
            }
        });
    }

    private static Mob monster(ServerLevel level, EntityType<? extends Mob> type, double x, double z, float yaw) {
        return BiomeBeastShowcase.creature(level, type, KX + x, SY, KZ + z, yaw,
                m -> m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100000, 0, false, false)));
    }

    private static Step pose(CompanionBird[] b, int i, float[] pose) {
        return Step.once(minecraft -> CompanionBirdRenderer.DEV_POSE.put(b[i].getUUID(), pose));
    }

    private static void clear(ServerLevel level) {
        BiomeBeastShowcase.clear(level, KX, SY, KZ);
        // die Requisiten einzelner Bilder wieder fort
        for (int[] at : PROPS) {
            BiomeBeastShowcase.set(level, KX + at[0], SY, KZ + at[1], Blocks.AIR.defaultBlockState());
        }
    }

    /** Wo einzelne Bilder einen Zaunpfahl oder Stumpf brauchen (relativ, auf dem Boden). */
    private static final int[][] PROPS = {{-2, 3}, {-2, 4}, {2, 4}};

    private static void prop(ServerLevel level, int x, int z, BlockState state) {
        BiomeBeastShowcase.set(level, KX + x, SY, KZ + z, state);
    }

    // =====================================================================================
    // Die Bühne: eine Lichtung in der Taiga
    // =====================================================================================

    /**
     * Gras mit Podsol, grober Erde und Moos, Farne und Süßbeeren; ringsum Fichten und Birken, vorn frei; drei Zaunpfähle, ein
     * umgestürzter Stamm, ein Baumstumpf; hinten rechts eine verschneite Ecke mit Schneefichten und einem verschneiten Stumpf.
     */
    static void woods(ServerLevel level) {
        int cx = KX;
        int y = SY;
        int cz = KZ;
        BiomeBeastShowcase.clearAbove(level, cx, y, cz);
        RandomSource random = RandomSource.create(254);
        Showcase.fill(level, new BlockPos(cx - 46, y - 4, cz - 30), new BlockPos(cx + 46, y - 2, cz + 58), Blocks.DIRT.defaultBlockState());
        Showcase.fill(level, new BlockPos(cx - 46, y - 1, cz - 30), new BlockPos(cx + 46, y - 1, cz + 58), Blocks.GRASS_BLOCK.defaultBlockState());
        BlockState berries = Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3);
        for (int x = cx - 46; x <= cx + 46; x++) {
            for (int z = cz - 30; z <= cz + 58; z++) {
                boolean snowy = snowy(x - cx, z - cz);
                if (snowy) {
                    BiomeBeastShowcase.set(level, x, y - 1, z, Blocks.SNOW_BLOCK.defaultBlockState());
                    BiomeBeastShowcase.set(level, x, y, z, Blocks.SNOW.defaultBlockState().setValue(BlockStateProperties.LAYERS,
                            1 + random.nextInt(2)));
                    continue;
                }
                int r = random.nextInt(100);
                if (r < 14) {
                    BiomeBeastShowcase.set(level, x, y - 1, z, Blocks.PODZOL.defaultBlockState());
                } else if (r < 19) {
                    BiomeBeastShowcase.set(level, x, y - 1, z, Blocks.COARSE_DIRT.defaultBlockState());
                } else if (r < 23) {
                    BiomeBeastShowcase.set(level, x, y - 1, z, Blocks.MOSS_BLOCK.defaultBlockState());
                }
                boolean inner = Math.abs(x - cx) < 8 && z > cz - 10 && z < cz + 9;
                boolean clearing = Math.abs(x - cx) < 11 && z > cz - 14 && z < cz + 11;
                int p = random.nextInt(100);
                if (inner) {
                    continue;
                }
                if (clearing) {
                    if (p < 5) {
                        BiomeBeastShowcase.set(level, x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
                    } else if (p < 8) {
                        BiomeBeastShowcase.set(level, x, y, z, Blocks.FERN.defaultBlockState());
                    } else if (p < 9) {
                        BiomeBeastShowcase.set(level, x, y, z, berries);
                    }
                } else if (p < 16) {
                    BiomeBeastShowcase.set(level, x, y, z, Blocks.FERN.defaultBlockState());
                } else if (p < 28) {
                    BiomeBeastShowcase.set(level, x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
                } else if (p < 30) {
                    BiomeBeastShowcase.set(level, x, y, z, Blocks.LARGE_FERN.defaultBlockState()
                            .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
                    BiomeBeastShowcase.set(level, x, y + 1, z, Blocks.LARGE_FERN.defaultBlockState()
                            .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
                } else if (p < 32) {
                    BiomeBeastShowcase.set(level, x, y, z, berries);
                }
            }
        }
        // Fichten und Birken ringsum (vorn frei)
        for (int i = 0; i < 70; i++) {
            int x = cx - 44 + random.nextInt(89);
            int z = cz - 26 + random.nextInt(82);
            if (Math.abs(x - cx) < 12 && z < cz + 11 || level.getBlockState(new BlockPos(x, y - 1, z)).is(Blocks.SPRUCE_LOG)) {
                continue;
            }
            if (snowy(x - cx, z - cz)) {
                BiomeBeastShowcase.spruce(level, x, y, z, 7 + random.nextInt(5));
            } else if (random.nextInt(4) == 0) {
                birch(level, x, y, z, 6 + random.nextInt(3), random);
            } else {
                pine(level, x, y, z, 8 + random.nextInt(6));
            }
        }
        // drei Zaunpfähle links
        for (int x : new int[] {-7, -5}) {
            BiomeBeastShowcase.set(level, cx + x, y, cz + 4, Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        BiomeBeastShowcase.set(level, cx - 9, y, cz + 2, Blocks.SPRUCE_FENCE.defaultBlockState());
        // der umgestürzte, bemooste Stamm rechts und ein Baumstumpf
        for (int dx = 2; dx <= 6; dx++) {
            BiomeBeastShowcase.set(level, cx + dx, y, cz + 6, Blocks.SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS,
                    Direction.Axis.X));
        }
        BiomeBeastShowcase.set(level, cx + 6, y + 1, cz + 6, Blocks.MOSS_CARPET.defaultBlockState());
        BiomeBeastShowcase.set(level, cx + 7, y, cz + 1, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
        // der verschneite Stumpf in der Schneeecke
        BiomeBeastShowcase.set(level, cx + 20, y, cz + 10, Blocks.SPRUCE_LOG.defaultBlockState());
    }

    /** Die verschneite Ecke hinten rechts. */
    private static boolean snowy(int dx, int dz) {
        return dx > 13 && dz > 1 && (dx - 13) + (dz - 1) * 0.6 > 3;
    }

    /** Eine Fichte ohne Schnee. */
    private static void pine(ServerLevel level, int x, int y, int z, int height) {
        for (int dy = 0; dy < height; dy++) {
            BiomeBeastShowcase.set(level, x, y + dy, z, Blocks.SPRUCE_LOG.defaultBlockState());
        }
        BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        for (int dy = 2; dy <= height; dy++) {
            int r = Math.max(0, (height - dy) / 2);
            if ((height - dy) % 2 == 1) {
                r = Math.max(0, r - 1);
            }
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= r + 1 && level.getBlockState(new BlockPos(x + dx, y + dy, z + dz)).isAir()) {
                        BiomeBeastShowcase.set(level, x + dx, y + dy, z + dz, leaves);
                    }
                }
            }
        }
        BiomeBeastShowcase.set(level, x, y + height, z, leaves);
        BiomeBeastShowcase.set(level, x, y + height + 1, z, leaves);
    }

    private static void birch(ServerLevel level, int x, int y, int z, int height, RandomSource random) {
        for (int dy = 0; dy < height; dy++) {
            BiomeBeastShowcase.set(level, x, y + dy, z, Blocks.BIRCH_LOG.defaultBlockState());
        }
        BlockState leaves = Blocks.BIRCH_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        for (int dy = height - 3; dy <= height + 1; dy++) {
            int r = dy >= height ? 1 : 2;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    boolean corner = Math.abs(dx) == r && Math.abs(dz) == r;
                    if ((!corner || random.nextInt(2) == 0) && level.getBlockState(new BlockPos(x + dx, y + dy, z + dz)).isAir()) {
                        BiomeBeastShowcase.set(level, x + dx, y + dy, z + dz, leaves);
                    }
                }
            }
        }
    }

    // =====================================================================================
    // Die Bilder
    // =====================================================================================

    static void companions(Deque<Step> steps) {
        CompanionBird[] b = new CompanionBird[4];
        WildFox[] f = new WildFox[2];
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 11500", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty peaceful", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(o -> {
            ServerPlayer p = player(o);
            p.getInventory().clearContent();
            p.getInventory().setItem(0, new ItemStack(Items.GOLD_NUGGET, 6));
            p.getInventory().setItem(1, new ItemStack(Items.CHICKEN, 3));
            p.getInventory().setItem(2, new ItemStack(Items.RABBIT, 2));
            p.getInventory().setSelectedSlot(0);
            hover(p, new Vec3(0.0, 4.0, -4.0), new Vec3(0.0, 1.0, 6.0));
        }));
        BiomeBeastShowcase.build(steps, WildCompanionShowcase::woods, Biomes.TAIGA, KX, SY, KZ);
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(30));

        // 1: Raben auf der Lichtung – einer krächzt, einer pickt, die Nebelkrähe auf dem Zaunpfahl, einer zieht über die Wipfel
        steps.add(fov(50));
        steps.add(Step.server(o -> {
            clear(o);
            b[0] = bird(o, BiomeBeasts.RAVEN.get(), -2.3, 0.0, 3.7, -60.0f, 0, false, false);
            b[1] = bird(o, BiomeBeasts.RAVEN.get(), -3.7, 0.0, 5.3, 120.0f, 0, false, false);
            b[2] = bird(o, BiomeBeasts.RAVEN.get(), -4.5, 1.0, 4.5, -110.0f, 1, false, false);
            b[3] = bird(o, BiomeBeasts.RAVEN.get(), -6.0, 3.1, 9.5, 65.0f, 0, false, true);
            hover(player(o), new Vec3(-1.0, 0.95, 1.0), new Vec3(-3.0, 0.55, 4.6));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(pose(b, 3, GLIDE));
        steps.add(Step.server(o -> BiomeBeastShowcase.event(b[0], CompanionBird.EVENT_CALL)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.server(o -> BiomeBeastShowcase.event(b[1], CompanionBird.EVENT_PECK)));
        steps.add(Step.waitTicks(2));
        steps.add(Step.screenshot("begleiter_1_raben"));

        // 2: geduckt mit einem Goldklümpchen – der Rabe nimmt an (Herzen); aus eigener Sicht, das Gold in der rechten Hand
        steps.add(fov(70));
        steps.add(Step.server(o -> {
            clear(o);
            b[0] = bird(o, BiomeBeasts.RAVEN.get(), 0.25, 0.0, 1.95, 165.0f, 0, false, false);
            stand(player(o), new Vec3(0.5, 0.0, 0.3), new Vec3(0.25, 0.3, 1.95));
            player(o).getInventory().setSelectedSlot(0);
        }));
        steps.add(Step.waitTicks(15));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.options.keyShift.setDown(true);
            minecraft.gui.hud.getChat().clearMessages(false);
            aim(minecraft, 6.0f, 22.0f);
        }));
        steps.add(Step.waitTicks(25));
        steps.add(Step.server(o -> BiomeBeastShowcase.event(b[0], (byte) 7)));
        steps.add(Step.waitTicks(3));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] geduckt: schleicht {} Haltung {} fliegt {} Hand {}",
                minecraft.player.isShiftKeyDown(), minecraft.player.getPose(), minecraft.player.getAbilities().flying,
                minecraft.player.getMainHandItem())));
        steps.add(Step.screenshot("begleiter_2_zaehmen"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.keyShift.setDown(false);
            ShowcaseRunner.hideHand = true;
        }));

        // 3: der Späher bei Nacht – der Rabe krächzt auf dem Zaunpfahl (vorn), die Monster im Wald leuchten
        steps.add(Step.command("difficulty easy"));
        steps.add(Step.command("time set 13050"));
        steps.add(fov(56));
        steps.add(Step.server(o -> {
            clear(o);
            prop(o, -2, 3, Blocks.SPRUCE_FENCE.defaultBlockState());
            b[0] = bird(o, BiomeBeasts.RAVEN.get(), -1.5, 1.0, 3.5, -60.0f, 0, true, false);
            monster(o, ModEntities.ZOMBIE.get(), -1.5, 14.5, 170.0f);
            monster(o, ModEntities.SKELETON.get(), 3.5, 17.0, 200.0f);
            monster(o, ModEntities.CREEPER.get(), 6.0, 13.5, 150.0f);
            monster(o, ModEntities.SPIDER.get(), -6.0, 16.5, 170.0f);
            hover(player(o), new Vec3(-1.0, 1.2, 1.5), new Vec3(0.0, 1.2, 12.0));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(o -> BiomeBeastShowcase.event(b[0], CompanionBird.EVENT_CALL)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("begleiter_3_spaeher"));
        steps.add(Step.server(o -> clear(o)));
        steps.add(Step.command("difficulty peaceful"));

        // 4: der Uhu in der Dämmerung auf dem umgestürzten Stamm
        steps.add(Step.command("time set 12100"));
        steps.add(fov(34));
        steps.add(Step.server(o -> {
            clear(o);
            b[0] = bird(o, BiomeBeasts.OWL.get(), 4.5, 1.0, 6.5, yaw(4.5, 6.5, 3.5, 4.4), 0, true, false);
            hover(player(o), new Vec3(3.5, 1.55, 4.4), new Vec3(4.5, 1.6, 6.5));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("begleiter_4_uhu"));

        // 5: die Schneeeule auf dem verschneiten Stumpf
        steps.add(Step.command("time set 5000"));
        steps.add(Step.server(o -> {
            clear(o);
            b[0] = bird(o, BiomeBeasts.OWL.get(), 20.5, 1.0, 10.5, yaw(20.5, 10.5, 19.0, 8.0) + 20.0f, OwlEntity.SNOWY, true, false);
            hover(player(o), new Vec3(19.0, 1.5, 8.0), new Vec3(20.5, 1.5, 10.5));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("begleiter_5_schneeeule"));

        // 6: bei Tag – links döst eine Eule, rechts dreht eine den Kopf ganz herum (der Leib schaut weg)
        steps.add(fov(46));
        steps.add(Step.server(o -> {
            clear(o);
            b[0] = bird(o, BiomeBeasts.OWL.get(), 3.25, 1.0, 6.5, yaw(3.25, 6.5, 4.1, 4.0), 0, false, false);
            b[1] = bird(o, BiomeBeasts.OWL.get(), 5.0, 1.0, 6.5, 15.0f, 0, true, false);
            hover(player(o), new Vec3(4.1, 1.5, 4.0), new Vec3(4.1, 1.5, 6.5));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(pose(b, 1, HEAD_BACK));
        steps.add(Step.waitTicks(4));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] Eulen: döst {} / {}",
                b[0] instanceof OwlEntity owl ? owl.isDozing() : "?", b[1] instanceof OwlEntity owl ? owl.isDozing() : "?")));
        steps.add(Step.screenshot("begleiter_6_tagschlaf"));

        // 7: die Eule im Abendflug, gleich nach Sonnenuntergang (von unten, nah)
        steps.add(Step.command("time set 13100"));
        steps.add(fov(50));
        steps.add(Step.server(o -> {
            clear(o);
            b[0] = bird(o, BiomeBeasts.OWL.get(), 0.4, 3.4, 3.4, 125.0f, 0, true, true);
            hover(player(o), new Vec3(-0.4, 1.4, 1.4), new Vec3(0.35, 3.75, 3.4));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(pose(b, 0, GLIDE));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("begleiter_7_abendflug"));

        // 8: der Fuchs bringt seinem Herrn einen Fund (der Herr von vorn, ein Hühnchen in der Hand; sein Rotfuchs sitzt bei ihm)
        steps.add(Step.command("time set 11000"));
        steps.add(fov(55));
        steps.add(Step.server(o -> {
            clear(o);
            ServerPlayer p = player(o);
            stand(p, new Vec3(-0.2, 0.0, 3.0), new Vec3(-0.2, 1.0, -3.0));
            p.getInventory().setSelectedSlot(1);
            f[0] = fox(o, -0.95, 0.0, 3.1, 180.0f, WildFox.Breed.ROT, true);
            f[0].setOrderedToSit(true);
            f[1] = fox(o, 0.95, 0.0, 2.2, 150.0f, WildFox.Breed.POLAR, true);
            f[1].setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.RABBIT_FOOT));
        }));
        steps.add(Step.waitTicks(15));
        steps.add(Step.once(minecraft -> {
            aim(minecraft, 180.0f, 16.0f);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("begleiter_8_fuchs"));

        // 9: alle drei – der Rabe auf dem Zaunpfahl, die Eule auf dem Stumpf, der Fuchs zu Füßen seines Herrn
        steps.add(Step.command("time set 11800"));
        steps.add(fov(52));
        steps.add(Step.server(o -> {
            clear(o);
            ServerPlayer p = player(o);
            prop(o, -2, 4, Blocks.SPRUCE_FENCE.defaultBlockState());
            prop(o, 2, 4, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            stand(p, new Vec3(0.0, 0.0, 3.6), new Vec3(0.0, 1.0, -3.0));
            p.getInventory().setSelectedSlot(2);
            b[0] = bird(o, BiomeBeasts.RAVEN.get(), -1.5, 1.0, 4.5, -115.0f, 0, true, false);
            b[1] = bird(o, BiomeBeasts.OWL.get(), 2.5, 1.0, 4.5, 160.0f, 0, true, false);
            f[0] = fox(o, 1.0, 0.0, 3.1, 185.0f, WildFox.Breed.ROT, true);
            f[0].setOrderedToSit(true);
        }));
        steps.add(Step.waitTicks(15));
        steps.add(Step.once(minecraft -> {
            aim(minecraft, 180.0f, 12.0f);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("begleiter_9_gefaehrten"));

        steps.add(Step.server(o -> clear(o)));
        steps.add(Step.once(minecraft -> {
            CompanionBirdRenderer.DEV_POSE.clear();
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            KingdomsAtWar.LOGGER.info("[Showcase] Neue Begleiter fertig");
        }));
        steps.add(Step.waitTicks(10));
    }
}
