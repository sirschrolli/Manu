package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierMoves;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Zeichnet die eigenen Soldaten (seit 2.0 räumlich wie die Truppen der Reiche, aus demselben Kleiderschrank): Blau mit goldener Krone, jeder mit eigenem Gesicht und Helm, seinen Rang sieht man
 * an Schärpe, Armbinde, Schulterstücken, Orden und Lorbeerkranz. Gibt man ihm eine andere Waffe, hält er genau diese.
 */
public class OwnTroopRenderer extends WardrobeRenderer<SoldierEntity> {
    public OwnTroopRenderer(EntityRendererProvider.Context context) {
        super(context, ModModelLayers.TROOP_OWN, TroopModel.Part.OWN);
    }

    @Override
    @Nullable String weapon(SoldierEntity soldier) {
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
        TroopLook look = TroopLook.soldier(soldier.getSoldierType(), soldier.getUUID().hashCode() + soldier.getVariant() * 31, soldier.getRank(), kind, weapon, SoldierMoves.shielded(soldier),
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
        return SoldierMoves.shielded(soldier);
    }

    @Override
    @Nullable String gesture(SoldierEntity soldier, float partialTicks, float[] at) {
        if ((at[0] = soldier.cheerProgress(partialTicks)) > 0.0f) {
            return "jubelt";
        }
        return (at[0] = soldier.saluteProgress(partialTicks)) > 0.0f ? "gruesst" : null;
    }
}
