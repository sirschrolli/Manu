package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierMoves;
import io.github.sirschrolli.kingdomsatwar.registry.Honour;
import io.github.sirschrolli.kingdomsatwar.war.honour.Honours;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Zeichnet die eigenen Soldaten (seit 2.0 räumlich wie die Truppen der Reiche, aus demselben Kleiderschrank): Blau mit goldener Krone, jeder mit eigenem Gesicht und Helm, seinen Rang sieht man
 * an Schärpe, Armbinde, Schulterstücken, Orden und Lorbeerkranz. Gibt man ihm eine andere Waffe, hält er genau diese.
 */
public class OwnTroopRenderer extends WardrobeRenderer<SoldierEntity> {
    /** So lange (Ticks) dauert es, niederzuknien und aufzustehen (siehe troop/times.json). */
    private static final float KNEEL = 24.0f;
    private static final float RISE = 28.0f;
    /** So weit (Blöcke) sieht man, dass einer einen Orden verdient hat. */
    private static final double SEEN = 32.0;

    private final net.minecraft.client.renderer.item.ItemModelResolver items;

    public OwnTroopRenderer(EntityRendererProvider.Context context) {
        super(context, ModModelLayers.TROOP_OWN, TroopModel.Part.OWN);
        this.items = context.getItemModelResolver();
    }

    @Override
    public void extractRenderState(SoldierEntity soldier, TroopRenderState state, float partialTicks) {
        super.extractRenderState(soldier, state, partialTicks);
        state.due.clear();
        if (!state.isInvisible && state.distanceToCameraSq < SEEN * SEEN && Honours.waits(soldier, Minecraft.getInstance().player)) {
            this.items.updateForNonLiving(state.due, new ItemStack(Honour.MEDAL.get()), ItemDisplayContext.GUI, soldier);
        }
    }

    /** Über dem Kopf dessen, der einen Orden verdient hat, schwebt einer – nur sein Herr sieht ihn. */
    @Override
    public void submit(TroopRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        if (state.due.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0f, state.boundingBoxHeight + (state.nameTag != null ? 0.72f : 0.5f) + 0.05f * Mth.sin(state.ageInTicks * 0.09f), 0.0f);
        poseStack.rotate(camera.orientation);
        poseStack.scale(0.46f, 0.46f, 0.46f);
        state.due.submit(poseStack, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }

    @Override
    @Nullable String weapon(SoldierEntity soldier) {
        if (soldier.parade() > SoldierEntity.PARADE_MARCH && !soldier.isPassenger()) {
            return soldier.parade() == SoldierEntity.PARADE_BANNER ? "wp_banner" : "wp_drum";
        }
        ItemStack held = soldier.getMainHandItem();
        if (held.getItem() instanceof CrossbowItem) {
            return held.is(Items.CROSSBOW) ? "wp_crossbow" : "wp_arbalest";
        }
        if (held.getItem() instanceof BowItem) {
            return held.is(Items.BOW) ? "wp_bow" : "wp_longbow";
        }
        return !held.isEmpty() && SoldierMoves.standard(soldier) ? null : "";
    }

    @Override
    TroopLook dress(SoldierEntity soldier, TroopRenderState state, String kind, @Nullable String weapon) {
        TroopLook look = TroopLook.soldier(soldier.getSoldierType(), soldier.getUUID().hashCode() + soldier.getVariant() * 31, soldier.getRank(), soldier.medals(), kind, weapon, this.shielded(soldier),
                soldier.isFeminine());
        state.gear = TroopTextures.army();
        state.folk = TroopTextures.folk(look.people());
        state.badges = TroopTextures.own();
        return look;
    }

    @Override
    @Nullable String gait(SoldierEntity soldier) {
        return soldier.flees() ? "flieht" : null;
    }

    @Override
    boolean shielded(SoldierEntity soldier) {
        return SoldierMoves.shielded(soldier) && soldier.parade() <= SoldierEntity.PARADE_MARCH;
    }

    @Override
    @Nullable String gesture(SoldierEntity soldier, float partialTicks, float[] at) {
        // seit Teil 10: Er kniet nieder, bekommt seinen Orden und steht wieder auf
        float honour = soldier.honourTime(partialTicks);
        if (honour >= 0.0f && honour < Honours.RISES + RISE) {
            if (honour < KNEEL) {
                at[0] = Math.max(0.001f, honour / KNEEL);
                return "kniet_nieder";
            }
            if (honour < Honours.RISES) {
                at[0] = Math.max(0.001f, (honour - KNEEL) / 56.0f % 1.0f);
                return "kniet";
            }
            at[0] = Math.max(0.001f, (honour - Honours.RISES) / RISE);
            return "steht_auf";
        }
        if ((at[0] = soldier.cheerProgress(partialTicks)) > 0.0f) {
            return "jubelt";
        }
        if (soldier.parade() == SoldierEntity.PARADE_DRUM && !soldier.isPassenger()) {
            at[0] = Math.max(0.001f, (soldier.level().getGameTime() % 20 + partialTicks) / 20.0f % 1.0f);     // (alle Trommler im selben Takt)
            return "trommelt";
        }
        return (at[0] = soldier.saluteProgress(partialTicks)) > 0.0f ? "gruesst" : null;
    }
}
