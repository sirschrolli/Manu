package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.MiniBossShowcase.Scene;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.command.KawPlaces;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBoss;
import io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.WonderGround;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.Wonders;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung der Hüter der Wunder (2.0):
 * <ul>
 *     <li>{@code realmhome_<name>}: jeder Hüter schlafend an seinem Platz – sein Wunder wird in der Werkstatt hoch über seiner
 *     Dimension gebaut (wie {@code wlab_}), andere Wesen in seiner Nähe verschwinden, er schaut zur Kamera;</li>
 *     <li>{@code realmart_<name>}: zwei seiner Künste auf einer Bühne in der flachen Welt (wie {@link MiniBossShowcase}).</li>
 * </ul>
 */
final class RealmLordShowcase {
    private static final int LAB_Y = 170;

    /** Ein Hüter daheim: sein Wunder, die Kamera und der Blickpunkt (eigene Koordinaten des Wunders). */
    private record Home(String name, SiteKind kind, Supplier<? extends EntityType<? extends Mob>> type, double[] cam, double[] look) {}

    private static final List<Home> HOMES = List.of(
            new Home("gorrak", SiteKind.EMBER_DUNGEON, ModEntities.GORRAK, new double[] {2.6, -4.1, 8.3}, new double[] {0.5, -4.7, 10.5}),
            new Home("garden", SiteKind.CHORUS_GARDEN, ModEntities.CHORUS_WARDEN, new double[] {2.6, 2.2, 7.6}, new double[] {0.5, 2.0, 3.5}),
            new Home("archivist", SiteKind.SHADOW_LIBRARY, ModEntities.SHADOW_ARCHIVIST, new double[] {0.9, 2.0, 6.8}, new double[] {0.5, 1.6, 3.0}),
            new Home("keeper", SiteKind.VOID_BEACON, ModEntities.VOID_KEEPER, new double[] {2.2, 2.3, 14.6}, new double[] {0.5, 2.4, 9.5}),
            new Home("chainlord", SiteKind.CHAIN_KEEP, ModEntities.CHAIN_LORD, new double[] {1.2, 12.9, 1.6}, new double[] {0.5, 12.3, -1.5}),
            new Home("captain", SiteKind.GALLEON, ModEntities.GHOST_CAPTAIN, new double[] {1.4, 8.6, -9.35}, new double[] {0.5, 8.25, -11.5}),
            new Home("queen", SiteKind.THORN_CASTLE, ModEntities.THORN_QUEEN, new double[] {1.8, 13.3, -5.6}, new double[] {0.5, 12.9, -9.5}));

    private static BlockState s(net.minecraft.world.level.block.Block block) {
        return block.defaultBlockState();
    }

    /** Die Künste auf der Bühne: der Hüter in der Mitte (Blick nach Süden), der Ritter, die Kamera, der Zeitpunkt. */
    private static List<Scene> scenes() {
        BlockState ember = s(Blocks.POLISHED_BLACKSTONE_BRICKS);
        BlockState end = s(Blocks.END_STONE_BRICKS);
        BlockState shadow = s(ShadowBlocks.SHADOW_STONE_BRICKS.base().get());
        BlockState voidStone = s(VoidBlocks.POLISHED_VOID_STONE.base().get());
        BlockState chaos = s(AbyssBlocks.CHAOS_STONE_BRICKS.base().get());
        BlockState deck = s(Blocks.DARK_OAK_PLANKS);
        BlockState fae = s(FaeBlocks.FAE_GRASS.get());
        return List.of(
                new Scene("gorrak_stomp", ModEntities.GORRAK, "stomp", false, ember, new double[] {1, 4}, new double[] {6.5, 4.0, 7.0},
                        new double[] {0, 1.0, 1.5}, 21),
                new Scene("gorrak_brand", ModEntities.GORRAK, "brand", true, ember, new double[] {0, 11}, new double[] {7.5, 3.4, 2.5},
                        new double[] {0, 1.4, 5.5}, 27),
                new Scene("garden_hedge", ModEntities.CHORUS_WARDEN, "hedge", false, end, new double[] {0, 11}, new double[] {7.5, 3.4, 2.5},
                        new double[] {0, 1.4, 5.5}, 27),
                new Scene("garden_blossoms", ModEntities.CHORUS_WARDEN, "blossoms", false, end, new double[] {0, 8}, new double[] {7.5, 4.5, 3.0},
                        new double[] {0, 1.6, 6.0}, 33),
                new Scene("archivist_shackle", ModEntities.SHADOW_ARCHIVIST, "shackle", false, shadow, new double[] {0, 6},
                        new double[] {5.0, 3.0, 8.5}, new double[] {0, 1.3, 4.0}, 24),
                new Scene("archivist_pages", ModEntities.SHADOW_ARCHIVIST, "pages", false, shadow, new double[] {0, 8},
                        new double[] {7.5, 4.5, 3.0}, new double[] {0, 1.4, 6.0}, 37),
                new Scene("keeper_beacon", ModEntities.VOID_KEEPER, "beacon", false, voidStone, new double[] {0, 11}, new double[] {7.5, 3.4, 2.5},
                        new double[] {0, 1.6, 5.5}, 27),
                new Scene("keeper_flash", ModEntities.VOID_KEEPER, "flash", false, voidStone, new double[] {1, 4}, new double[] {6.0, 4.0, 7.5},
                        new double[] {0, 1.6, 1.5}, 20),
                new Scene("chainlord_whip", ModEntities.CHAIN_LORD, "whip", false, chaos, new double[] {0, 11}, new double[] {7.5, 3.2, 2.5},
                        new double[] {0, 1.2, 5.5}, 25),
                new Scene("chainlord_shackle", ModEntities.CHAIN_LORD, "shackle", false, chaos, new double[] {0, 6}, new double[] {5.0, 3.0, 8.5},
                        new double[] {0, 1.3, 4.0}, 24),
                new Scene("captain_cannonade", ModEntities.GHOST_CAPTAIN, "cannonade", false, deck, new double[] {0, 8},
                        new double[] {7.5, 4.5, 3.0}, new double[] {0, 1.0, 6.0}, 35),
                new Scene("captain_maelstrom", ModEntities.GHOST_CAPTAIN, "maelstrom", true, deck, new double[] {0, 7},
                        new double[] {6.5, 4.5, 6.5}, new double[] {0, 1.2, 3.0}, 12),
                new Scene("queen_roses", ModEntities.THORN_QUEEN, "roses", false, fae, new double[] {0, 8}, new double[] {7.5, 4.2, 3.0},
                        new double[] {0, 1.6, 6.0}, 33),
                new Scene("queen_vines", ModEntities.THORN_QUEEN, "vines", false, fae, new double[] {0, 11}, new double[] {7.5, 3.4, 2.5},
                        new double[] {0, 1.4, 5.5}, 27));
    }

    private RealmLordShowcase() {}

    static void arts(Deque<Step> steps, String only) {
        // (zurück in die Oberwelt, falls die Kamera eben noch in einem Wunder einer anderen Dimension war)
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(
                "execute in minecraft:overworld run tp @s 52000 " + (Showcase.ground + 30) + " 46980")));
        steps.add(Step.waitTicks(40));
        MiniBossShowcase.stage(steps, only, scenes(), "realmart_", 52000);
    }

    /** Jeder Hüter schlafend in seinem Wunder. */
    static void homes(Deque<Step> steps, String only) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(10)));
        steps.add(Step.command("time set 18000"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("gamerule spawn_mobs false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("effect give @s minecraft:night_vision infinite 0 true"));
        steps.add(Step.command("effect give @s minecraft:conduit_power infinite 0 true"));
        steps.add(Step.command("gamemode spectator"));
        for (int i = 0; i < HOMES.size(); i++) {
            Home home = HOMES.get(i);
            if (!only.isEmpty() && !home.name().equals(only)) {
                continue;
            }
            Wonders.Wonder wonder = Wonders.all().stream().filter(w -> w.kind() == home.kind()).findFirst().orElseThrow();
            ResourceKey<Level> dim = KawPlaces.level(home.kind().world());
            BlockPos origin = new BlockPos(60000 + i * 112, LAB_Y, 0);
            int[] state = {0};
            steps.add(Step.server(level -> {
                ServerLevel world = level.getServer().getLevel(dim);
                if (world == null) {
                    state[0] = -1;
                    return;
                }
                SitePiece piece = WonderGround.build(world, wonder, origin);
                Vec3 cam = Vec3.atLowerCornerOf(origin).add(home.cam()[0], home.cam()[1], home.cam()[2]);
                List<Mob> mobs = world.getEntitiesOfClass(Mob.class, AABB.of(piece.getBoundingBox()).inflate(4.0));
                Mob lord = null;
                for (Mob mob : mobs) {
                    if (mob.getType() == home.type().get()) {
                        lord = mob;
                    }
                }
                for (Mob mob : mobs) {
                    // die anderen Wesen nahe beim Hüter treten zur Seite (sie stünden sonst im Bild)
                    if (mob != lord && lord != null && mob.distanceTo(lord) < 9.0f) {
                        mob.discard();
                    }
                }
                if (lord != null) {
                    Vec3 d = cam.subtract(lord.position());
                    float yaw = (float) (Math.atan2(d.z, d.x) * 180.0 / Math.PI) - 90.0f;
                    lord.setYRot(yaw);
                    lord.setYBodyRot(yaw);
                    lord.setYHeadRot(yaw);
                    lord.setNoAi(true);
                }
                KingdomsAtWar.LOGGER.info("[Showcase] Hüter {}: {} bei {} ({}), wach {}", home.name(), lord == null ? "FEHLT" : lord.getName().getString(),
                        lord == null ? null : lord.blockPosition(), dim.identifier(), lord instanceof MiniBoss boss && boss.isAwake());
                state[0] = 1;
            }));
            steps.add(Step.until(() -> state[0] != 0, 6000));
            steps.add(Step.once(minecraft -> {
                Vec3 cam = Vec3.atLowerCornerOf(origin).add(home.cam()[0], home.cam()[1], home.cam()[2]);
                Vec3 look = Vec3.atLowerCornerOf(origin).add(home.look()[0], home.look()[1], home.look()[2]).subtract(cam);
                float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
                float pitch = (float) (-Math.atan2(look.y, look.horizontalDistance()) * 180.0 / Math.PI);
                minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in %s run tp @s %.2f %.2f %.2f %.1f %.1f",
                        dim.identifier(), cam.x, cam.y - 1.62, cam.z, yaw, pitch));
            }));
            steps.add(Step.waitTicks(120));
            steps.add(Step.waitForChunks(1500));
            steps.add(Step.waitTicks(20));
            steps.add(Step.screenshot("realmhome_" + home.name()));
        }
    }
}
