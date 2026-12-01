package io.github.sirschrolli.kingdomsatwar.camp;

import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Das Zelt (seit 3.0.6): eine Bettrolle unter einem Giebel aus Leinen, zwei Blöcke lang – vorn der Eingang mit
 * zurückgeschlagenen Planen (Fußteil), hinten geschlossen (Kopfteil), auf der vorderen Stange ein Wimpel. Man schläft darin wie
 * in einem Bett (dort wacht man auch wieder auf), und Soldaten rasten nachts darin ({@link Camp}). Liegt ein eigener Soldat darin,
 * macht er seinem Herrn Platz. Wo Betten nicht taugen (Nether, End), taugt auch kein Zelt – es bleibt aber heil. Leinen brennt.
 */
public class TentBlock extends AbstractBedBlock {
    /** Wie hoch die Bettrolle ist: Darauf liegt, wer schläft. */
    private static final double BEDROLL = 1.5 / 16.0;
    /** Der Giebel in Stufen – mit dem First längs der Blickrichtung (hier Norden). */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.box(0.5, 0, 0, 15.5, 4, 16),
            Block.box(2.4, 4, 0, 13.6, 8, 16),
            Block.box(4.3, 8, 0, 11.7, 12, 16),
            Block.box(6.2, 12, 0, 9.8, 16, 16)));

    public TentBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected EnvironmentAttribute<BedRule> getBedEnvironmentAttribute() {
        return EnvironmentAttributes.BED_RULE;
    }

    /** Wo ein Bett zerspränge, bleibt das Zelt heil – man kann darin nur nicht schlafen. */
    @Override
    protected InteractionResult destroyOnUse(BlockState state, Level level, BlockPos pos, Player player) {
        player.sendOverlayMessage(Component.translatable("camp.kingdomsatwar.tent.no_rest").withStyle(ChatFormatting.RED));
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected void destroyOnLeave(Level level, BlockPos pos) {
    }

    /** Man liegt auf der Bettrolle, nicht auf dem Giebel. */
    @Override
    public OptionalDouble getSleepHeight(BlockState state, Level level, BlockPos pos) {
        return state.is(this) ? OptionalDouble.of(BEDROLL) : OptionalDouble.empty();
    }

    /**
     * Wer hinein will: Liegt ein eigener Soldat darin, steht er auf und macht Platz; liegt niemand mehr darin, obwohl das Zelt
     * belegt heißt (der Schläfer ist fort), ist es wieder frei. Dann wie ein Bett.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            BlockPos head = state.getValue(PART) == BedPart.HEAD ? pos : pos.relative(state.getValue(FACING));
            BlockState headState = level.getBlockState(head);
            if (headState.is(this) && headState.getValue(PART) == BedPart.HEAD && headState.getValue(OCCUPIED)) {
                List<LivingEntity> sleepers = level.getEntitiesOfClass(LivingEntity.class, new AABB(head).inflate(1.5),
                        entity -> entity.isSleeping() && entity.getSleepingPos().map(head::equals).orElse(false));
                if (sleepers.isEmpty()) {
                    level.setBlockAndUpdate(head, headState.setValue(OCCUPIED, false));
                } else if (sleepers.getFirst() instanceof SoldierEntity soldier && soldier.isOwnedBy(player)) {
                    soldier.yieldTent(head);
                }
            }
        }
        return super.useWithoutItem(state, level, pos, player, hitResult);
    }

    /** Leinen brennt wie Wolle. */
    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 60;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 30;
    }
}
