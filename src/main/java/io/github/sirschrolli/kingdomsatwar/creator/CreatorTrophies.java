package io.github.sirschrolli.kingdomsatwar.creator;

import io.github.sirschrolli.kingdomsatwar.entity.creator.DivineFx;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Was Schrolli der Schöpfer jedem Sieger hinterlässt (seit 2.0): bei jedem Sieg <b>ein Stück</b> seiner Rüstung und seiner Waffen ({@link CreatorBlocks#spoils()}) –
 * eines, das dieser Spieler noch nie von ihm bekam. Wer alle sieben hat, bekommt wieder irgendeines. Jeder, der mitgekämpft hat, bekommt sein eigenes; nur er kann es
 * aufheben.
 */
public final class CreatorTrophies {
    private CreatorTrophies() {}

    /** Wie viele verschiedene Stücke er schon bekam. */
    public static int count(ServerPlayer player) {
        return Integer.bitCount(player.getData(ModAttachments.CREATOR_SPOILS) & (1 << CreatorBlocks.spoils().size()) - 1);
    }

    /** Welches Stück als Nächstes fällt (und merkt es sich). */
    public static Item next(ServerPlayer player) {
        int had = player.getData(ModAttachments.CREATOR_SPOILS);
        int all = CreatorBlocks.spoils().size();
        List<Integer> left = new ArrayList<>();
        for (int i = 0; i < all; i++) {
            if ((had & 1 << i) == 0) {
                left.add(i);
            }
        }
        int pick = left.isEmpty() ? player.getRandom().nextInt(all) : left.get(player.getRandom().nextInt(left.size()));
        player.setData(ModAttachments.CREATOR_SPOILS, had | 1 << pick);
        return CreatorBlocks.spoils().get(pick).get();
    }

    /** Jeder in {@code radius} Blöcken um {@code center} bekommt sein Stück: Es sinkt in einer Säule aus Licht herab. */
    public static List<ItemEntity> award(ServerLevel level, Vec3 center, Vec3 spot, double radius) {
        List<ServerPlayer> victors = level.players().stream().filter(p -> !p.isSpectator() && p.distanceToSqr(center) <= radius * radius).toList();
        List<ItemEntity> fallen = new ArrayList<>();
        for (int i = 0; i < victors.size(); i++) {
            ServerPlayer player = victors.get(i);
            double a = Math.PI * 2.0 * i / victors.size();
            Vec3 at = CreatorArts.floor(level, spot.add(Math.cos(a) * 2.6, 0.0, Math.sin(a) * 2.6)).add(0.0, 0.2, 0.0);
            ItemStack stack = new ItemStack(next(player));
            ItemEntity drop = new ItemEntity(level, at.x, at.y + 5.0, at.z, stack);
            drop.setDeltaMovement(0.0, -0.05, 0.0);
            drop.setTarget(player.getUUID());
            drop.setUnlimitedLifetime();
            drop.setGlowingTag(true);
            level.addFreshEntity(drop);
            fallen.add(drop);
            // (ein Kreis am Boden und darüber ein schmaler Strahl bis in den Himmel: Eine ganze Säule aus Licht verschluckte das Stück)
            DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, at.add(0.0, -0.12, 0.0), DivineFx.GOLD, 160, 1.5f).spawn();
            DivineFx.fx(level, SpellFxEntity.Kind.BEAM, at.add(0.0, 2.4, 0.0), DivineFx.HOLY, 160, 0.14f).end(at.add(0.0, 40.0, 0.0)).spawn();
            DivineFx.sound(level, at, ModSounds.SCHROLLI_HEAL.get(), 1.5f, 1.0f);
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.creator.spoil", stack.getHoverName(), count(player), CreatorBlocks.spoils().size()).withColor(0xFFE89A));
        }
        return fallen;
    }
}
