package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creator.SchrolliRenderer;
import io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity.Attack;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Vorführungen des neuen Schrolli (Vorschau 29): sein Leib in allen Gestalten, und der neue Nahkampf im Film. */
final class CreatorShowcase {
    private static final int OX = RulerShowcase.OX;
    private static final int OZ = RulerShowcase.OZ;

    private CreatorShowcase() {}

    private static void floor(ServerLevel level, Stage stage) {
        for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(OX - 46, stage.y, OZ - 46, OX + 46, stage.y + 14, OZ + 46)) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        Block[] stones = {Blocks.POLISHED_DIORITE, Blocks.SMOOTH_QUARTZ, Blocks.CALCITE, Blocks.POLISHED_DIORITE};
        for (int x = -44; x <= 44; x++) {
            for (int z = -44; z <= 44; z++) {
                double r = Math.hypot(x, z);
                Block block = Math.abs(r - 20.0) < 0.7 || Math.abs(r - 36.0) < 0.7 ? Blocks.GOLD_BLOCK : stones[Math.floorMod(x * 7 + z * 13 + x * z, 4)];
                level.setBlock(new net.minecraft.core.BlockPos(OX + x, stage.y - 1, OZ + z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static SchrolliEntity put(ServerLevel level, Stage stage, int form, double up, boolean still) {
        SchrolliEntity boss = ModEntities.SCHROLLI.get().create(level, EntitySpawnReason.COMMAND);
        Vec3 at = new Vec3(OX, stage.y + up, OZ);
        boss.bindTo(null, new Vec3(OX, stage.y, OZ));
        if (form == 2) {
            boss.forceTrueForm();
        } else if (form == 3) {
            boss.forceAlmighty();
        }
        RulerShowcase.place(level, boss, at, 0.0f, still);
        stage.lord = boss.getId();
        return boss;
    }

    private static void debug(Attack attack, float time, float ground, float walk) {
        SchrolliRenderer.debugAttack = attack == null ? -1 : attack.ordinal();
        SchrolliRenderer.debugTime = time;
        SchrolliRenderer.debugGround = ground;
        SchrolliRenderer.debugWalk = walk;
    }

    /** Standbilder: jede Gestalt schwebend und am Boden, der Kopf aus der Nähe, der Rücken. */
    static void body(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.server(level -> floor(level, stage)));
        for (int form = 1; form <= 3; form++) {
            int f = form;
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                put(level, stage, f, 1.0, true);
            }));
            steps.add(Step.once(minecraft -> debug(Attack.NONE, 0.0f, 0.0f, 0.0f)));
            steps.add(RulerShowcase.at(stage, 5.0, 4.0, 15.0, 0.0, 4.6, 0.0));
            steps.add(Step.waitTicks(50));
            steps.add(Step.waitForChunks(600));
            steps.add(Step.screenshot("schrolli_" + f + "_vorn"));
            steps.add(RulerShowcase.at(stage, 1.6, 6.2, 5.4, 0.0, f == 1 ? 6.0 : f == 2 ? 7.4 : 8.8, 0.0));
            steps.add(Step.waitTicks(8));
            steps.add(Step.screenshot("schrolli_" + f + "_kopf"));
            steps.add(RulerShowcase.at(stage, -6.0, 6.0, -15.0, 0.0, 4.6, 0.0));
            steps.add(Step.waitTicks(8));
            steps.add(Step.screenshot("schrolli_" + f + "_ruecken"));
            steps.add(Step.once(minecraft -> debug(Attack.NONE, 0.0f, 1.0f, 0.0f)));
            steps.add(RulerShowcase.at(stage, -6.0, 3.2, 14.0, 0.0, 4.2, 0.0));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("schrolli_" + f + "_boden"));
        }
        steps.add(Step.once(minecraft -> debug(null, 0.0f, 1.0f, 0.0f)));
    }

    /** Ein Gegner zum Üben: Er hält viel aus und läuft nicht fort. */
    private static LivingEntity foe(ServerLevel level, Stage stage, double x, double z) {
        Mob knight = net.minecraft.world.entity.EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
        RulerShowcase.place(level, knight, new Vec3(OX + x, stage.y, OZ + z), 180.0f, true);
        net.minecraft.world.entity.ai.attributes.AttributeInstance health = knight.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        health.setBaseValue(900.0);
        knight.setHealth(900.0f);
        stage.foe = knight.getId();
        return knight;
    }
}
