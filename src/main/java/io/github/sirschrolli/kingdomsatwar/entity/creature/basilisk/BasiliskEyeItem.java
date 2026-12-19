package io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Das Basiliskenauge (seit 3.4.0): das Auge eines besiegten Basilisken, in dem sein Blick noch dreimal wohnt. Wer es den Feinden
 * entgegenhält (Rechtsklick), lässt alle vor sich – bis zwölf Blöcke weit und in Sicht – für dreieinhalb Sekunden zu Stein werden
 * (Bosse nicht). Danach ruht es zehn Sekunden; nach dem dritten Blick zerfällt es.
 */
public class BasiliskEyeItem extends Item {
    /** So oft blickt es, so weit, so breit (Kegel), so lange bleiben die Getroffenen Stein, so lange ruht es danach. */
    public static final int USES = 3;
    public static final double RANGE = 12.0;
    public static final double CONE = 0.8;
    public static final int STONE_TICKS = 70;
    public static final int COOLDOWN = 200;

    public BasiliskEyeItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            StoneGaze.glare(server, player, RANGE, CONE, STONE_TICKS);
            server.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.BASILISK_EYE_GLARE.get(), SoundSource.PLAYERS, 1.0f,
                    0.95f + player.getRandom().nextFloat() * 0.1f);
            player.getCooldowns().addCooldown(stack, COOLDOWN);
            stack.hurtAndBreak(1, player, hand);
        }
        return InteractionResult.SUCCESS;
    }
}
