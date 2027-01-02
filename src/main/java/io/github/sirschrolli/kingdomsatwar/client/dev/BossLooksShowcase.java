package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossAnims;
import io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Die Boss-Drachen mit ihrem neuen Leib (seit 2.0): Bilder von allen Seiten und je ein Film mit ihren Bewegungen. */
final class BossLooksShowcase {
    /** Ein Boss: seine Bühne, ob er fliegt, und welche Angriffe der Film zeigt (Angriff, Bilder bis zum nächsten). */
    private enum Role {
        PYRRHON(() -> ModEntities.PYRRHON.get(), true, new Block[] {Blocks.BLACKSTONE, Blocks.BASALT, Blocks.MAGMA_BLOCK, Blocks.BLACKSTONE},
                BossAnims.ROAR, 48, BossAnims.BITE, 26, BossAnims.CLAW, 28, BossAnims.STOMP, 36, BossAnims.BREATH, 72, BossAnims.RING, 48),
        GLACIARA(() -> ModEntities.GLACIARA.get(), true, new Block[] {Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.BLUE_ICE},
                BossAnims.ROAR, 48, BossAnims.BITE, 26, BossAnims.TAIL_SWEEP, 36, BossAnims.SPECIAL_1, 104, BossAnims.SPECIAL_2, 50),
        VOLTARION(() -> ModEntities.VOLTARION.get(), true, new Block[] {Blocks.DEEPSLATE, Blocks.TUFF, Blocks.STONE, Blocks.DEEPSLATE},
                BossAnims.ROAR, 48, BossAnims.BITE, 26, BossAnims.TAIL_SWEEP, 36, BossAnims.SPECIAL_1, 48, BossAnims.RING, 70),
        VERDANTIS(() -> ModEntities.VERDANTIS.get(), true, new Block[] {Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK, Blocks.PODZOL, Blocks.GRASS_BLOCK},
                BossAnims.ROAR, 48, BossAnims.BITE, 26, BossAnims.SPECIAL_1, 56, BossAnims.RING, 48, BossAnims.SPECIAL_2, 122),
        TERRAGON(() -> ModEntities.TERRAGON.get(), false, new Block[] {Blocks.STONE, Blocks.COARSE_DIRT, Blocks.GRANITE, Blocks.ANDESITE},
                BossAnims.ROAR, 48, BossAnims.BITE, 26, BossAnims.TAIL_SWEEP, 36, BossAnims.STOMP, 36, BossAnims.SPECIAL_2, 54),
        THALASSA(() -> ModEntities.THALASSA.get(), false, new Block[] {Blocks.SAND, Blocks.PRISMARINE, Blocks.DARK_PRISMARINE, Blocks.SAND},
                BossAnims.ROAR, 48, BossAnims.BITE, 26, BossAnims.TAIL_SWEEP, 38, BossAnims.RING, 42, BossAnims.SPECIAL_1, 44, BossAnims.BREATH, 72),
        NYXAR(() -> ModEntities.NYXAR.get(), true, new Block[] {Blocks.OBSIDIAN, Blocks.BLACKSTONE, Blocks.CRYING_OBSIDIAN, Blocks.BLACKSTONE},
                BossAnims.ROAR, 48, BossAnims.BITE, 26, BossAnims.CLAW, 28, BossAnims.WING_BUFFET, 34, BossAnims.SPECIAL_2, 156);

        final Supplier<? extends EntityType<? extends DragonBossEntity>> type;
        final boolean flies;
        final Block[] ground;
        final int[] acts;

        Role(Supplier<? extends EntityType<? extends DragonBossEntity>> type, boolean flies, Block[] ground, int... acts) {
            this.type = type;
            this.flies = flies;
            this.ground = ground;
            this.acts = acts;
        }

        String id() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private BossLooksShowcase() {}

    /** Der Platz ist für Bosse zu klein: Die Mauer und die Laternen dahinter kommen weg. */
    private static void sweep(ServerLevel level, Stage stage) {
        for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(OX - 44, stage.y, OZ - 44, OX + 44, stage.y + 14, OZ + 44)) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static DragonBossEntity put(ServerLevel level, Stage stage, Role role, double up, boolean air) {
        DragonBossEntity boss = role.type.get().create(level, EntitySpawnReason.COMMAND);
        RulerShowcase.place(level, boss, new Vec3(OX, stage.y + up, OZ), 0.0f, true);
        boss.devPose(air ? DragonBossEntity.MoveMode.AIR : DragonBossEntity.MoveMode.GROUND);
        return boss;
    }

    /** Jeder Boss von schräg vorn, von der Seite, der Kopf aus der Nähe und (wer fliegt) in der Luft. {@code only}: nur diese (durch + getrennt; leer: alle). */
    static void looks(Deque<Step> steps, String only) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        for (Role role : Role.values()) {
            String id = "boss_" + role.id();
            if (!only.isEmpty() && !java.util.List.of(only.split("\\+")).contains(role.id())) {
                continue;
            }
            boolean low = role == Role.THALASSA;
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                sweep(level, stage);
                DragonLooksShowcase.floor(level, stage, role.ground, 40, false);
                put(level, stage, role, 0.0, false);
            }));
            steps.add(RulerShowcase.at(stage, 17.0, low ? 5.0 : 6.0, 21.0, 0.0, low ? 2.4 : 6.2, 2.0));
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot(id + "_vorn"));
            steps.add(RulerShowcase.at(stage, 24.0, 6.0, -1.0, 0.0, low ? 2.0 : 4.6, low ? -4.0 : -1.0));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot(id + "_seite"));
            steps.add(RulerShowcase.at(stage, 6.0, low ? 4.6 : 9.0, 15.5, 0.0, low ? 3.6 : 8.0, 9.0));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot(id + "_kopf"));
            if (role.flies) {
                steps.add(Step.server(level -> {
                    RulerShowcase.clear(level, stage);
                    put(level, stage, role, 9.0, true);
                }));
                steps.add(RulerShowcase.at(stage, 18.0, 6.0, 20.0, 0.0, 14.0, 1.0));
                steps.add(Step.waitTicks(40));
                steps.add(Step.screenshot(id + "_flug"));
            }
        }
    }

    /** Ein Film: wie er erwacht, und wie er stirbt. */
    static void rise(Deque<Step> steps, String who) {
        Role role = Role.valueOf(who.toUpperCase(java.util.Locale.ROOT));
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        DragonBossEntity[] boss = {null};
        boolean low = role == Role.THALASSA;
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            sweep(level, stage);
            DragonLooksShowcase.floor(level, stage, role.ground, 40, false);
            boss[0] = put(level, stage, role, 0.0, false);
        }));
        steps.add(RulerShowcase.at(stage, 21.0, low ? 6.0 : 7.5, 22.0, 0.0, low ? 3.0 : 6.0, 1.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            boss[0].setNoAi(false);
            boss[0].beginAwakening(level, boss[0].blockPosition());
        }));
        int[] frame = {0};
        steps.add(Step.record("film_ende_" + role.id(), 380, minecraft -> {
            int at = frame[0]++;
            minecraft.getSingleplayerServer().execute(() -> {
                ServerLevel level = (ServerLevel) boss[0].level();
                if (at == boss[0].awakeningTicks() + 12) {
                    boss[0].setNoAi(true);
                    boss[0].kill(level);
                }
            });
        }));
    }

    /** Ein Film: Er steht da, dann kommen seine Angriffe einer nach dem anderen. */
    static void film(Deque<Step> steps, String who) {
        Role role = Role.valueOf(who.toUpperCase(java.util.Locale.ROOT));
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        DragonBossEntity[] boss = {null};
        boolean low = role == Role.THALASSA;
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            sweep(level, stage);
            DragonLooksShowcase.floor(level, stage, role.ground, 40, false);
            boss[0] = put(level, stage, role, 0.0, false);
        }));
        steps.add(RulerShowcase.at(stage, 19.0, low ? 6.0 : 6.5, 22.0, 0.0, low ? 3.0 : 6.4, 2.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        int total = 24;
        for (int i = 1; i < role.acts.length; i += 2) {
            total += role.acts[i];
        }
        int[] frame = {0};
        steps.add(Step.record("film_boss_" + role.id(), total, minecraft -> {
            int at = frame[0]++ - 24;
            if (at % 8 == 0 && minecraft.level.getEntity(boss[0].getId()) instanceof DragonBossEntity shown
                    && minecraft.getEntityRenderDispatcher().getRenderer(shown) instanceof io.github.sirschrolli.kingdomsatwar.client.boss.BossDragonRenderer<?> renderer
                    && renderer.mouth(shown) != null) {
                // (stimmt das Maul, das man sieht, mit dem überein, aus dem der Odem kommt?)
                Vec3 seen = renderer.mouth(shown).subtract(shown.position());
                Vec3 meant = shown.mouthPosition().subtract(shown.position());
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info(String.format(java.util.Locale.ROOT, "GELENK maul %s bild %d angriff %d gesehen %.1f %.1f %.1f gedacht %.1f %.1f %.1f",
                        role.id(), at, shown.getAttackAnim(), seen.x, seen.y, seen.z, meant.x, meant.y, meant.z));
            }
            for (int i = 0; i < role.acts.length; i += 2) {
                if (at == 0) {
                    int act = role.acts[i];
                    minecraft.getSingleplayerServer().execute(() -> boss[0].cinematicAnim(act));
                    return;
                }
                at -= role.acts[i + 1];
            }
        }));
    }
}
