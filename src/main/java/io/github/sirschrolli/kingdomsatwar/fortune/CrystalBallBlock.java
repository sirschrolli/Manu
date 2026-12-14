package io.github.sirschrolli.kingdomsatwar.fortune;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Die Kristallkugel (seit 3.6.1): eine Kugel aus Glas auf einem goldenen Fuß, in der ein violetter Nebel glimmt. Sie steht auf dem
 * Tisch der Wahrsagerin und lässt sich bauen; wer hineinschaut, sieht ein Bild – ein Rätselwort, ein Gleichnis – und hört sie
 * klingen. Sie leuchtet ein wenig.
 */
public class CrystalBallBlock extends Block {
    /** Wie viele Bilder die Kugel zeigen kann ({@code message.kingdomsatwar.crystal_ball.<n>}). */
    public static final int VISIONS = 10;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(4, 0, 4, 12, 4, 12), Block.box(3.5, 4, 3.5, 12.5, 13, 12.5));

    public CrystalBallBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Hineinschauen: ein Bild aus dem Nebel. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level instanceof ServerLevel server) {
            RandomSource random = server.getRandom();
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.crystal_ball." + random.nextInt(VISIONS))
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
            server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0f, 0.8f + random.nextFloat() * 0.4f);
            server.sendParticles(ParticleTypes.WITCH, pos.getX() + 0.5, pos.getY() + 0.55, pos.getZ() + 0.5, 10, 0.18, 0.18, 0.18, 0.02);
        }
        return InteractionResult.SUCCESS;
    }

    /** Im Glas wirbelt der Nebel: Zeichen schweben hinein, hin und wieder klingt die Kugel leise. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.53;
        double z = pos.getZ() + 0.5;
        if (random.nextInt(3) == 0) {
            // ENCHANT fliegt von (Ort + Bewegung) zum Ort: von einem Ring um die Kugel hinein in ihre Mitte
            double a = random.nextDouble() * Math.PI * 2.0;
            level.addParticle(ParticleTypes.ENCHANT, x, y, z, Math.cos(a) * 0.7, 0.2 + random.nextDouble() * 0.5, Math.sin(a) * 0.7);
        }
        if (random.nextInt(10) == 0) {
            level.addParticle(ParticleTypes.WITCH, x + (random.nextDouble() - 0.5) * 0.3, y + 0.05, z + (random.nextDouble() - 0.5) * 0.3,
                    0.0, 0.0, 0.0);
        }
        if (random.nextInt(80) == 0) {
            level.playLocalSound(pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.5f, 0.6f + random.nextFloat() * 0.5f, false);
        }
    }
}
