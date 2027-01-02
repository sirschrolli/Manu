package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ChainLeash;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateCaptainEntity;
import io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.RogueMoves;
import io.github.sirschrolli.kingdomsatwar.magpie.ThiefEntity;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.jspecify.annotations.Nullable;

/**
 * Zeichnet Räuber und Piraten (seit 2.0 räumlich, aus dem Kleiderschrank der Truppen und dem, was nur sie tragen): zusammengestohlen, geflickt, jeder anders. Die Hauptleute haben je Gesicht ihr
 * festes Aussehen – genau das vom Steckbrief. Wer sich ergibt, kniet mit erhobenen Händen; wer gefesselt ist, trägt Eisen und geht an einer Kette.
 */
public class RogueRenderer extends WardrobeRenderer<BanditEntity> {
    /** So viel höher als seine Füße sitzt ein Gefangener auf der Pritsche. */
    private static final float BUNK = 0.375f;

    public RogueRenderer(EntityRendererProvider.Context context) {
        super(context, ModModelLayers.TROOP_ROGUE, TroopModel.Part.ROGUE);
    }

    /** Was für ein Räuber er ist (Aufmachung und Farben stehen in troop/rogue.json). */
    static String role(BanditEntity bandit) {
        if (bandit instanceof ThiefEntity thief) {
            // (daheim und gefangen sieht man ihr Gesicht)
            return thief.leads() ? "magpie" : thief.isCaptive() || thief.fencing().equals("alltag") ? "thief" + TroopLook.BARE : "thief";
        }
        if (bandit instanceof PirateEntity) {
            return bandit instanceof PirateCaptainEntity ? "pirate_captain" : "pirate";
        }
        return bandit instanceof BanditCaptain ? "bandit_captain" : bandit.isArcher() ? "bandit_archer" : "bandit";
    }

    static String palette(String role, int variant) {
        return switch (role) {
            case "magpie" -> "elster";
            case "thief", "thief" + TroopLook.BARE -> "elster" + variant % 3;
            case "pirate_captain" -> "corsair";
            case "bandit_captain" -> TroopData.CHIEFS.get(variant % TroopData.CHIEFS.size()).palette();
            case "pirate" -> "pirate" + variant % 3;
            default -> "bandit" + variant % 3;
        };
    }

    @Override
    @Nullable String weapon(BanditEntity bandit) {
        if (bandit instanceof ThiefEntity thief) {
            // (die Dolche gehören zu seinem Gewand: Zu sehen sind sie nur, wenn er sie gezogen hat)
            return !thief.isCaptive() && (thief.mood() == ThiefEntity.FIGHTS || thief.stayed().equals(ThiefEntity.ARMED)) ? null : "";
        }
        return RogueMoves.weapon(bandit);
    }

    @Override
    TroopLook dress(BanditEntity bandit, TroopRenderState state, String kind, @Nullable String weapon) {
        String role = role(bandit);
        boolean captain = bandit instanceof BanditCaptain;
        TroopLook look = TroopLook.rogue(role, captain ? bandit.getVariant() : bandit.getUUID().hashCode() + bandit.getVariant() * 31, kind, weapon, bandit.captive() >= BanditEntity.BOUND, bandit.isLoaded());
        String palette = palette(role, bandit.getVariant());
        state.gear = TroopTextures.rogue(palette);
        state.folk = TroopTextures.folk(look.people());
        state.badges = TroopTextures.rags(palette);
        return look;
    }

    @Override
    @Nullable String stance(BanditEntity bandit) {
        return switch (bandit.captive()) {
            case BanditEntity.SURRENDERED -> "ergeben";
            case BanditEntity.BOUND -> "gefesselt";
            case BanditEntity.JAILED -> "sitzt";
            default -> bandit instanceof ThiefEntity thief ? thief.stance() : null;
        };
    }

    @Override
    @Nullable String gait(BanditEntity bandit) {
        if (bandit instanceof ThiefEntity thief && !thief.isCaptive()) {
            return thief.gait();
        }
        return bandit.captive() == BanditEntity.BOUND ? "gefesselt_geht" : null;
    }

    @Override
    float seat(BanditEntity bandit) {
        return bandit.captive() == BanditEntity.JAILED ? BUNK : super.seat(bandit);
    }

    /** Gefesselt geht er an einer eisernen Kette statt am Strick. */
    @Override
    public void submit(TroopRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        List<EntityRenderState.LeashState> leashes = state.leashStates;
        state.leashStates = null;
        super.submit(state, poseStack, collector, camera);
        state.leashStates = leashes;
        if (leashes != null && state.gear != null) {
            for (EntityRenderState.LeashState leash : leashes) {
                ChainLeash.submit(poseStack, collector, leash);
            }
        }
    }
}
