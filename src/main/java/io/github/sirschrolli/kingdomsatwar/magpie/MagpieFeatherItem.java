package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Eine Feder, wie die Elstern sie zurücklassen (seit 2.0). Losgelassen fliegt sie ein Stück in die Richtung ihres Nests (sie verbraucht sich nicht: Im Nu steckt wieder eine in der Hand). Wer
 * mit den Elstern im Bund ist, pfeift darauf, und einer von ihnen kommt; geduckt zeigt sie auch ihm den Weg.
 */
public class MagpieFeatherItem extends Item {
    private static final int COOLDOWN = 60;
    /** So weit (Blöcke) fliegt sie voraus. */
    private static final double AHEAD = 17.0;

    public MagpieFeatherItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server && player instanceof ServerPlayer who) {
            Guild guild = Guild.of(server.getServer(), who.getUUID());
            if (guild.state == Guild.PACT && !player.isShiftKeyDown()) {
                if (!Contacts.call(who)) {
                    who.sendOverlayMessage(Component.translatable("magpie.kingdomsatwar.feather.nobody").withStyle(ChatFormatting.GRAY));
                }
            } else {
                this.fly(server, who, guild);
            }
        }
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        return InteractionResult.SUCCESS;
    }

    private void fly(ServerLevel level, ServerPlayer player, Guild guild) {
        if (level.dimension() != Level.OVERWORLD) {
            player.sendOverlayMessage(Component.translatable("magpie.kingdomsatwar.feather.far").withStyle(ChatFormatting.GRAY));
            return;
        }
        BlockPos nest = guild.nest != null ? guild.nest : Nest.nearest(level, player.position());
        if (nest == null && Nest.seek(level, guild, player.blockPosition())) {
            nest = guild.nest;
            Guild.save(level.getServer());
        }
        if (nest == null) {
            player.sendOverlayMessage(Component.translatable("magpie.kingdomsatwar.feather.far").withStyle(ChatFormatting.GRAY));
            return;
        }
        Vec3 from = player.getEyePosition().add(player.getViewVector(1.0f).scale(0.6)).add(0.0, -0.3, 0.0);
        Vec3 goal = new Vec3(nest.getX() + 0.5, nest.getY() + 3.0, nest.getZ() + 6.5);
        Vec3 way = goal.subtract(from);
        double far = way.horizontalDistance();
        way = far > AHEAD ? way.multiply(1.0, 0.0, 1.0).normalize().scale(AHEAD) : way;
        FeatherFlightEntity.rise(level, from, way);
        level.playSound(null, from.x, from.y, from.z, MagpieGuild.FEATHER_RISES.get(), SoundSource.PLAYERS, 0.9f, 0.95f + player.getRandom().nextFloat() * 0.1f);
    }
}
