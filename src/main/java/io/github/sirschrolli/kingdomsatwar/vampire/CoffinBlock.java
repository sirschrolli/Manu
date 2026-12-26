package io.github.sirschrolli.kingdomsatwar.vampire;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Sarg (seit 2.0, für den Vampir-Modus): zwei Blöcke lang wie ein Bett, ein Sechskantsarg aus schwarzem Holz, innen mit
 * rotem Samt und einem Kissen aus Seide. Ein Vampir legt sich am <b>Tag</b> hinein – der Deckel schließt sich über ihm, und
 * wenn alle schlafen, bricht die Nacht herein (die Zeit springt bis zur Dämmerung, siehe {@link Vampirism}). Der Sarg ist
 * dann sein Wiedereinstiegspunkt. Nachts findet er darin keine Ruhe (die Jagd ruft), und wer kein Vampir ist, legt sich in
 * keinen Sarg.
 *
 * <p>Die Umrisse stehen in {@link #HEAD_SEGMENTS} und {@link #FOOT_SEGMENTS} (Blick nach Norden: das Kopfende liegt im
 * Norden des Kopfblocks) – dieselben Zahlen bauen auch das Modell (Datengenerierung).
 *
 * <p>Liegt jemand darin, ist der Sarg innen hohl (seit 2.1): Boden, Wände und Deckel sind fest, der Schläfer liegt auf dem
 * Samt. Vorher steckte er mitten im Holz – das Spiel ließ ihn durch den Sarg fallen, und stand der Sarg nicht auf einem
 * vollen Block (Teppich, Stufe, Halbblock, Grube), sank er immer weiter, bis der Server ihn zurückholte: Er zuckte im Sarg auf
 * und ab.
 */
public class CoffinBlock extends AbstractBedBlock {
    /** Die Abschnitte des Kopfteils: {z0, z1, x0, x1} in Pixeln, Kopfende bei z = 0. */
    public static final float[][] HEAD_SEGMENTS = {{0, 2, 3, 13}, {2, 4, 2, 14}, {4, 12, 1, 15}, {12, 16, 2, 14}};
    /** Die Abschnitte des Fußteils: {z0, z1, x0, x1}, Fußende bei z = 16. */
    public static final float[][] FOOT_SEGMENTS = {{0, 4, 2, 14}, {4, 12, 3, 13}, {12, 16, 4, 12}};
    /** Oberkante des Bodens (innen Samt). */
    public static final float FLOOR = 2.0f;
    /** Oberkante der Wände (offen). */
    public static final float WALLS = 11.0f;
    /** Oberkante des Deckels (geschlossen). */
    public static final float LID = 13.0f;

    /** Am Tag: schlafen erlaubt, Wiedereinstiegspunkt immer. */
    static final BedRule DAY = new BedRule(BedRule.Rule.ALWAYS, BedRule.Rule.ALWAYS, false, false, Optional.empty());
    /** In der Nacht (und wo es keinen Tag gibt): keine Ruhe. */
    static final BedRule NIGHT = new BedRule(BedRule.Rule.NEVER, BedRule.Rule.ALWAYS, false, false,
            Optional.of(Component.translatable("block.kingdomsatwar.coffin.no_sleep")));

    private static final Map<Direction, VoxelShape> HEAD_OPEN = shapes(HEAD_SEGMENTS, WALLS);
    private static final Map<Direction, VoxelShape> HEAD_CLOSED = shapes(HEAD_SEGMENTS, LID);
    private static final Map<Direction, VoxelShape> FOOT_OPEN = shapes(FOOT_SEGMENTS, WALLS);
    private static final Map<Direction, VoxelShape> FOOT_CLOSED = shapes(FOOT_SEGMENTS, LID);
    private static final Map<Direction, VoxelShape> HEAD_HOLLOW = hollow(HEAD_SEGMENTS, true);
    private static final Map<Direction, VoxelShape> FOOT_HOLLOW = hollow(FOOT_SEGMENTS, false);

    public CoffinBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    private static Map<Direction, VoxelShape> shapes(float[][] segments, float height) {
        VoxelShape north = Shapes.empty();
        for (float[] s : segments) {
            north = Shapes.or(north, Block.box(s[2], 0.0, s[0], s[3], height, s[1]));
        }
        return new EnumMap<>(Shapes.rotateHorizontal(north.optimize()));
    }

    /**
     * Der geschlossene Sarg, innen hohl: der Boden (bis {@link #FLOOR}), die Wände (ein Pixel stark, an den Stirnseiten auch)
     * und der Deckel (ab {@link #WALLS}) – dazwischen der Raum, in dem der Schläfer liegt.
     */
    private static Map<Direction, VoxelShape> hollow(float[][] segments, boolean head) {
        VoxelShape north = Shapes.empty();
        for (int i = 0; i < segments.length; i++) {
            float[] s = segments[i];
            VoxelShape outer = Block.box(s[2], 0.0, s[0], s[3], LID, s[1]);
            float z0 = head && i == 0 ? s[0] + 1 : s[0];
            float z1 = !head && i == segments.length - 1 ? s[1] - 1 : s[1];
            VoxelShape cavity = Block.box(s[2] + 1, FLOOR, z0, s[3] - 1, WALLS, z1);
            north = Shapes.or(north, Shapes.join(outer, cavity, BooleanOp.ONLY_FIRST));
        }
        return new EnumMap<>(Shapes.rotateHorizontal(north.optimize()));
    }

    /** Liegt jemand darin, ist der Sarg innen hohl: Er liegt auf dem Samt, nicht im Holz (und sinkt nicht durch den Boden). */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(OCCUPIED)) {
            return (state.getValue(PART) == BedPart.HEAD ? HEAD_HOLLOW : FOOT_HOLLOW).get(state.getValue(FACING));
        }
        return this.getShape(state, level, pos, context);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean closed = state.getValue(OCCUPIED);
        Map<Direction, VoxelShape> shapes = state.getValue(PART) == BedPart.HEAD ? closed ? HEAD_CLOSED : HEAD_OPEN
                : closed ? FOOT_CLOSED : FOOT_OPEN;
        return shapes.get(state.getValue(FACING));
    }

    @Override
    protected EnvironmentAttribute<BedRule> getBedEnvironmentAttribute() {
        return EnvironmentAttributes.BED_RULE;
    }

    /** Am Tag darf ein Vampir hinein, nachts nicht (und wo es keinen Tag gibt, auch nicht). */
    @Override
    public BedRule getBedRule(Level level, BlockPos pos) {
        return Vampirism.phase(level) == Vampirism.Phase.DAY ? DAY : NIGHT;
    }

    /** Er liegt auf dem Samt, tief im Sarg (nicht oben auf dem Rand wie in einem Bett). */
    @Override
    public OptionalDouble getSleepHeight(BlockState state, Level level, BlockPos pos) {
        if (!state.is(this)) {
            return OptionalDouble.empty();
        }
        BlockPos other = pos.relative(getConnectedDirection(state));
        BlockState otherState = level.getBlockState(other);
        if (!otherState.is(this) || otherState.getValue(PART) == state.getValue(PART)) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(FLOOR / 16.0 - 0.125);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        // darin schläft ein Bewohner des Vampirdorfs (seit 2.1): der Deckel bleibt zu
        if (!level.isClientSide() && state.getValue(OCCUPIED)) {
            BlockPos head = state.getValue(PART) == BedPart.HEAD ? pos : pos.relative(state.getValue(FACING));
            var sleepers = level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(head).inflate(0.5),
                    e -> !(e instanceof Player) && e.getSleepingPos().map(head::equals).orElse(false));
            if (!sleepers.isEmpty()) {
                player.sendOverlayMessage(Component.translatable("block.kingdomsatwar.coffin.sleeper", sleepers.getFirst().getName()));
                return InteractionResult.SUCCESS_SERVER;
            }
        }
        if (!level.isClientSide() && !Vampirism.isVampire(player)) {
            player.sendOverlayMessage(Component.translatable("block.kingdomsatwar.coffin.not_vampire"));
            return InteractionResult.SUCCESS_SERVER;
        }
        InteractionResult result = super.useWithoutItem(state, level, pos, player, hitResult);
        if (!level.isClientSide() && player.isSleeping()) {
            // der Deckel schließt sich über ihm
            level.playSound(null, pos, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.9f, 0.55f);
            level.playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.6f, 0.5f);
        }
        return result;
    }

    @Override
    public void onStopSleeping(Level level, BlockPos pos) {
        super.onStopSleeping(level, pos);
        // der Deckel gleitet zur Seite
        level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.7f, 0.5f);
        level.playSound(null, pos, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6f, 0.6f);
    }

    @Override
    protected InteractionResult destroyOnUse(BlockState state, Level level, BlockPos pos, Player player) {
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected void destroyOnLeave(Level level, BlockPos pos) {
    }
}
