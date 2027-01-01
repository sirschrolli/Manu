package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossAnims;
import io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorWorkEntity;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.CyclopsEntity;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MinotaurEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

/** Das Wesen hinter einem Abbild aus Licht (seit 2.0): Es lebt nur im Bild, gehört zu keiner Welt, und macht die eine Bewegung, mit der es zuschlägt. */
final class EchoImage {
    /** Eigene Nummern, damit niemand ein Abbild mit einem Wesen der Welt verwechselt. */
    private static int number = -1_310_000_000;
    private @Nullable LivingEntity body;
    private @Nullable EntityRenderState state;
    private int ticks = -1;
    private int act;
    private boolean broken;

    EchoImage(CreatorWorkEntity work) {
        Minecraft minecraft = Minecraft.getInstance();
        Identifier id = Identifier.tryParse(work.what());
        if (id == null || minecraft.level == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
            this.broken = true;
            return;
        }
        try {
            Entity made = BuiltInRegistries.ENTITY_TYPE.getValue(id).create(minecraft.level, EntitySpawnReason.LOAD);
            if (made instanceof LivingEntity living) {
                this.body = living;
                living.setId(number--);                                   // (ohne Nummer wirft jedes Nachsehen in seinen Werten einen Fehler)
                living.noPhysics = true;
                living.setSilent(true);
                if (living instanceof Mob mob) {
                    mob.setNoAi(true);
                }
                if (living instanceof DragonBossEntity dragon) {
                    dragon.devPose(DragonBossEntity.MoveMode.GROUND);
                } else if (living instanceof CyclopsEntity cyclops) {
                    cyclops.mime(0);
                } else if (living instanceof MinotaurEntity bull) {
                    bull.mime(0);
                }
                this.place(work);
            } else {
                this.broken = true;
            }
        } catch (RuntimeException error) {
            this.fail(error);
        }
    }

    private void fail(RuntimeException error) {
        KingdomsAtWar.LOGGER.warn("Ein Abbild lässt sich nicht zeichnen", error);
        this.broken = true;
        this.body = null;
        this.state = null;
    }

    private void place(CreatorWorkEntity work) {
        LivingEntity b = this.body;
        float yaw = work.angles().y();
        b.setPos(work.getX(), work.getY(), work.getZ());
        b.xo = b.xOld = work.xo;
        b.yo = b.yOld = work.yo;
        b.zo = b.zOld = work.zo;
        b.setYRot(yaw);
        b.yRotO = yaw;
        b.setYBodyRot(yaw);
        b.yBodyRotO = yaw;
        b.setYHeadRot(yaw);
        b.yHeadRotO = yaw;
    }

    /** Einmal je Bild: Die Uhr des Abbilds läuft mit der des Werks. */
    void follow(CreatorWorkEntity work, float partialTicks) {
        LivingEntity b = this.body;
        if (this.broken || b == null) {
            return;
        }
        try {
            if (this.ticks < 0) {
                this.ticks = work.tickCount - 1;
            }
            int steps = Math.min(10, work.tickCount - this.ticks);
            for (int i = 0; i < steps; i++) {
                int act = work.fingers().ordinal();
                if (act != this.act) {
                    this.act = act;
                    this.strike(b, act);
                }
                this.place(work);
                if (!(b instanceof DragonBossEntity)) {
                    // (weit oben: Es soll niemanden anrempeln, und was es an Staub aufwirbelt, sieht keiner)
                    b.setPos(b.getX(), b.getY() + 3000.0, b.getZ());
                }
                b.tick();
                this.place(work);
            }
            this.ticks = work.tickCount;
            this.state = renderer(b).createRenderState(b, partialTicks);
            this.state.shadowPieces.clear();
            this.state.outlineColor = 0;
            this.state.nameTag = null;
        } catch (RuntimeException error) {
            this.fail(error);
        }
    }

    private void strike(LivingEntity b, int act) {
        if (b instanceof DragonBossEntity dragon) {
            dragon.cinematicAnim(act == 0 ? BossAnims.NONE : act == 1 ? BossAnims.BREATH : act == 2 ? BossAnims.STOMP : BossAnims.ROAR);
        } else if (b instanceof CyclopsEntity cyclops) {
            cyclops.mime(act);
        } else if (b instanceof MinotaurEntity bull) {
            bull.mime(act);
        }
    }

    @SuppressWarnings("unchecked")
    private static EntityRenderer<LivingEntity, EntityRenderState> renderer(LivingEntity body) {
        return (EntityRenderer<LivingEntity, EntityRenderState>) (EntityRenderer<?, ?>) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(body);
    }

    void draw(PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera, int tint) {
        if (this.broken || this.body == null || this.state == null) {
            return;
        }
        PoseStack.Pose before = poses.last().copy();
        poses.pushPose();
        try {
            renderer(this.body).submit(this.state, poses, new LightCollector(collector, tint, this.body instanceof DragonBossEntity ? 1 : 4), camera);
        } catch (RuntimeException error) {
            this.fail(error);
            while (!poses.last().pose().equals(before.pose())) {
                poses.popPose();
            }
            return;
        }
        poses.popPose();
    }
}
