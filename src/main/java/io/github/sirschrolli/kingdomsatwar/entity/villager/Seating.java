package io.github.sirschrolli.kingdomsatwar.entity.villager;

import io.github.sirschrolli.kingdomsatwar.block.SeatBlock;
import io.github.sirschrolli.kingdomsatwar.block.jail.PrisonBunkBlock;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Hinsetzen (seit 2.0): Wer Zeit hat – Dorfbewohner und Bürger am Feierabend, Reisende in der Herberge –, geht zu einem freien Stuhl oder einer Bank, setzt sich, trinkt ein Ale oder isst ein
 * Stück Brot und steht nach einer Weile wieder auf. Auf den Thron und die Pritschen im Gefängnis setzt sich niemand.
 */
public final class Seating {
    /** So oft (Ticks) sieht er sich neu um; dazwischen merkt er sich, wo Stühle stehen. */
    private static final int LOOK_AGAIN = 1200;
    /** Findet er in dieser Zeit nicht hin, lässt er es (gezählt in Aufrufen: Ziele denken jeden zweiten Tick). */
    private static final int PATIENCE = 250;
    private static final double REACH = 2.0;

    private final Mob mob;
    private List<BlockPos> known = List.of();
    private @Nullable BoundingBox area;
    private long looked;
    private @Nullable BlockPos seat;
    private BlockPos beside = BlockPos.ZERO;
    private int left;
    private int patience;
    private int repath;
    private int sip;
    private int swallow;
    private ItemStack treat = ItemStack.EMPTY;

    public Seating(Mob mob) {
        this.mob = mob;
    }

    /** Hat er einen Platz (oder ist auf dem Weg dorthin)? */
    public boolean busy() {
        return this.seat != null;
    }

    public boolean sits() {
        return this.mob.getVehicle() instanceof SeatEntity;
    }

    public @Nullable BlockPos seat() {
        return this.seat;
    }

    /** Ist schon ein anderer dorthin unterwegs? */
    private boolean taken(Level level, BlockPos pos) {
        return !level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(20.0, 6.0, 20.0), m -> m != this.mob && m instanceof Townsfolk folk && pos.equals(folk.claimed())).isEmpty();
    }

    /** Ein Stuhl oder eine Bank, auf die sich jeder setzen darf. */
    private static boolean chair(BlockState state) {
        return state.getBlock() instanceof SeatBlock && !(state.getBlock() instanceof PrisonBunkBlock) && !state.is(ModBlocks.THRONE.get());
    }

    private static boolean free(Level level, BlockPos pos) {
        return level.isLoaded(pos) && chair(level.getBlockState(pos)) && !SeatEntity.isOccupied(level, pos) && !level.getBlockState(pos.above()).isSuffocating(level, pos.above());
    }

    /** Sucht in diesem Bereich einen freien Platz, auf den man sich setzen darf ({@code allowed}), und macht sich auf den Weg. */
    public boolean choose(BoundingBox around, Predicate<BlockPos> allowed) {
        if (this.seat != null || this.mob.isPassenger()) {
            return this.seat != null;
        }
        Level level = this.mob.level();
        long now = level.getGameTime();
        if (!around.equals(this.area) || now - this.looked > LOOK_AGAIN || now < this.looked) {
            this.area = around;
            this.looked = now;
            List<BlockPos> found = new ArrayList<>();
            if (level.hasChunksAt(around.minX(), around.minZ(), around.maxX(), around.maxZ())) {
                for (BlockPos pos : BlockPos.betweenClosed(around.minX(), around.minY(), around.minZ(), around.maxX(), around.maxY(), around.maxZ())) {
                    if (chair(level.getBlockState(pos))) {
                        found.add(pos.immutable());
                    }
                }
            }
            this.known = found;
        }
        return this.choose(this.known, allowed);
    }

    /** Dasselbe unter Plätzen, die man schon kennt (die Bänke in den Hängenden Gärten). */
    public boolean choose(List<BlockPos> seats, Predicate<BlockPos> allowed) {
        if (this.seat != null || this.mob.isPassenger()) {
            return this.seat != null;
        }
        Level level = this.mob.level();
        RandomSource random = this.mob.getRandom();
        for (int attempt = 0; attempt < 8 && !seats.isEmpty(); attempt++) {
            BlockPos pos = seats.get(random.nextInt(seats.size()));
            BlockPos next = free(level, pos) && allowed.test(pos) && !this.taken(level, pos) ? this.step(level, pos) : null;
            if (next != null) {
                this.seat = pos;
                this.beside = next;
                this.patience = PATIENCE;
                this.repath = 0;
                return true;
            }
        }
        return false;
    }

    /** Wo man steht, ehe man sich setzt: am liebsten neben dem Stuhl, nicht dahinter. */
    private @Nullable BlockPos step(Level level, BlockPos pos) {
        Direction front = level.getBlockState(pos).getValue(SeatBlock.FACING);
        for (Direction side : new Direction[] {front, front.getClockWise(), front.getCounterClockWise(), front.getOpposite()}) {
            BlockPos p = pos.relative(side);
            if (VillagerGoals.standable(level, p)) {
                return p;
            }
        }
        for (Direction side : new Direction[] {front, front.getOpposite()}) {
            for (BlockPos p : new BlockPos[] {pos.relative(side).relative(side.getClockWise()), pos.relative(side).relative(side.getCounterClockWise())}) {
                if (VillagerGoals.standable(level, p)) {
                    return p;
                }
            }
        }
        return null;
    }

    /** Jeden zweiten Tick (aus seinem Ziel heraus), solange er Zeit hat. Gibt zurück, ob er noch sitzen will. */
    public boolean tick() {
        if (this.seat == null) {
            return false;
        }
        if (this.sits()) {
            if (--this.left <= 0 || this.mob.hurtTime > 0) {
                this.rise();
                return false;
            }
            this.enjoy();
            return true;
        }
        Level level = this.mob.level();
        if (--this.patience <= 0 || !free(level, this.seat)) {
            this.rise();
            return false;
        }
        Vec3 at = Vec3.atBottomCenterOf(this.seat);
        if (Math.abs(at.y - this.mob.getY()) < 1.2 && this.mob.position().subtract(at).horizontalDistanceSqr() < REACH * REACH) {
            this.mob.getNavigation().stop();
            BlockState state = level.getBlockState(this.seat);
            if (!(state.getBlock() instanceof SeatBlock chair) || !SeatEntity.sit(level, this.seat, chair.seatHeight(), state.getValue(SeatBlock.FACING), this.mob)) {
                this.rise();
                return false;
            }
            RandomSource random = this.mob.getRandom();
            this.left = 450 + random.nextInt(900);                                             // eine Dreiviertelminute bis gut zwei Minuten
            this.sip = 30 + random.nextInt(60);
            int what = random.nextInt(10);
            this.take(this.mob instanceof Townsfolk folk && folk.isVampire() || what > 7 ? ItemStack.EMPTY : new ItemStack(what < 6 ? ModItems.ALE.get() : Items.BREAD));
            return true;
        }
        if (--this.repath <= 0 || this.mob.getNavigation().isDone()) {
            this.repath = 20;
            // bis genau auf das Feld daneben (sonst bleibt er eine Armlänge vor dem Stuhl stehen und kommt nie an)
            this.mob.getNavigation().moveTo(this.mob.getNavigation().createPath(this.beside, 0), 0.55);
        }
        return true;
    }

    /** Ab und zu ein Schluck oder ein Bissen (zu sehen am Schwung der Hand, zu hören einen Augenblick später). */
    private void enjoy() {
        if (this.treat.isEmpty()) {
            return;
        }
        RandomSource random = this.mob.getRandom();
        if (this.swallow > 0 && --this.swallow == 0) {
            this.mob.level().playSound(null, this.mob.blockPosition(), this.treat.is(Items.BREAD) ? SoundEvents.GENERIC_EAT.value() : SoundEvents.GENERIC_DRINK.value(), this.mob.getSoundSource(), 0.35f,
                    0.9f + random.nextFloat() * 0.2f);
        }
        if (--this.sip <= 0) {
            this.sip = 65 + random.nextInt(130);
            this.swallow = 8;
            this.mob.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        }
    }

    private void take(ItemStack stack) {
        this.treat = stack;
        if (this.mob instanceof Townsfolk folk) {
            folk.treat(stack);
        }
    }

    /** Er steht auf (oder gibt den Weg dorthin auf). */
    public void rise() {
        if (this.seat == null) {
            return;
        }
        this.seat = null;
        this.take(ItemStack.EMPTY);
        if (this.sits()) {
            this.mob.stopRiding();
        }
    }
}
