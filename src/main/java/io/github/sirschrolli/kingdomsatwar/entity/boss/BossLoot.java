package io.github.sirschrolli.kingdomsatwar.entity.boss;

import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Beute der Bosse, die mehrfach kommen (seit 1.1.5): Ihr Sonderstück (Waffe, Schwingen, Zylinder …) fällt bei jedem Sieg nur
 * mit {@link #SIGNATURE_CHANCE} – auch beim ersten. Der Manakristall kommt beim ersten eigenen Sieg sicher, danach nie
 * wieder; der Herzkristall (seit 1.2) bei jedem Sieg nur mit {@link #HEART_CHANCE}; Münzen und Schätze sind maßvoll. So lassen sich Waffen und Kristalle nicht beliebig ernten. Die
 * Beutetabellen prüfen den ersten Sieg über die Statistik „getötet“ des Spielers, der den Boss zuletzt getroffen hat; hier
 * steht die Wahrscheinlichkeit für Beute, die der Boss selbst fallen lässt (etwa der Gezeiten-Speer aus Karkinos' Kuppel).
 *
 * <p>Seit 1.0 Beta 16 geht keine Boss-Beute mehr verloren ({@link #secure}): Fällt ein Boss über dem Abgrund, über Lava oder über dem
 * Nichts zwischen den Inseln, liegt seine Beute am nächsten sicheren Ort – und sie verschwindet nicht nach fünf Minuten.
 */
public final class BossLoot {
    private BossLoot() {}

    /** Wie oft das Sonderstück bei einem Sieg fällt (auch beim ersten). */
    public static final float SIGNATURE_CHANCE = 0.2f;

    /**
     * Seit 1.2 ist auch der Herzkristall nie sicher (die Mod soll schwer sein): Bosse, die mehrfach kommen, lassen ihn bei
     * jedem Sieg eines Spielers nur mit dieser Wahrscheinlichkeit fallen (je Kristall) – auch beim ersten.
     */
    public static final float HEART_CHANCE = 0.25f;

    /** … Bosse, die nur einmal kommen (Drachen, Nyxar, der Zerbrochene König, der Weltenfresser), je Kristall mit dieser. */
    public static final float HEART_CHANCE_ONCE = 0.5f;

    /** So tief darf Beute fallen, so weit wird nach sicherem Grund gesucht. */
    private static final int DROP_DEPTH = 48;
    private static final int SEARCH_RADIUS = 32;

    /**
     * Ist das der erste eigene Sieg dieses Spielers über diesen Boss? Die Statistik zählt den Sieg schon mit, sobald der Boss
     * fällt – für den, der den letzten Treffer setzt, und (seit 1.11.6) für jeden Mitstreiter, auch wenn zuletzt ein Soldat
     * trifft (siehe {@link BossParty#honour}).
     */
    public static boolean firstVictory(@Nullable Player player, EntityType<?> boss) {
        return player instanceof ServerPlayer server && server.getStats().getValue(Stats.ENTITY_KILLED.get(boss)) == 1;
    }

    /** Fällt das Sonderstück? Bei jedem Sieg mit {@link #SIGNATURE_CHANCE}. */
    public static boolean signatureDrops(LivingEntity boss) {
        return boss.getRandom().nextFloat() < SIGNATURE_CHANCE;
    }

    /**
     * Sichert die Beute eines Bosses: Was ins Nichts, in Lava oder ins Feuer fiele, landet auf dem nächsten sicheren Boden (oder, wenn es
     * ringsum keinen gibt, beim nächsten Spieler); alles fällt senkrecht, damit nichts über die Kante rollt, und bleibt liegen, bis es
     * jemand aufhebt.
     */
    public static void secure(ServerLevel level, LivingEntity boss, Collection<ItemEntity> drops) {
        Vec3 refuge = null;
        for (ItemEntity drop : drops) {
            drop.setUnlimitedLifetime();
            drop.setDeltaMovement(0.0, 0.2, 0.0);
            if (safe(level, drop.blockPosition())) {
                continue;
            }
            if (refuge == null) {
                refuge = refuge(level, boss);
                if (refuge == null) {
                    // weit und breit nur Leere: Dann schwebt die Beute, wo der Boss fiel
                    drop.setNoGravity(true);
                    drop.setDeltaMovement(Vec3.ZERO);
                    continue;
                }
            }
            double a = level.getRandom().nextDouble() * Math.PI * 2.0;
            drop.setPos(refuge.x + Math.cos(a) * 0.25, refuge.y + 0.3, refuge.z + Math.sin(a) * 0.25);
        }
    }

    /** Fällt hier etwas auf sicheren Boden (oder ins Wasser) – und nicht ins Nichts, in Lava, Feuer oder an einen Kaktus? */
    public static boolean safe(ServerLevel level, BlockPos from) {
        BlockPos.MutableBlockPos pos = from.mutable();
        for (int i = 0; i < DROP_DEPTH && pos.getY() >= level.getMinY(); i++, pos.move(0, -1, 0)) {
            BlockState state = level.getBlockState(pos);
            if (state.getFluidState().is(FluidTags.LAVA) || state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES) || state.is(Blocks.CACTUS)) {
                return false;
            }
            if (state.getFluidState().is(FluidTags.WATER) || !state.getCollisionShape(level, pos).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Der nächste sichere Boden um den Boss (in Kreisen nach außen), sonst der nächste Spieler ({@code null}: keins von beiden). */
    private static @Nullable Vec3 refuge(ServerLevel level, LivingEntity boss) {
        Player near = level.getNearestPlayer(boss, 64.0);
        BlockPos center = boss.blockPosition();
        for (int r = 1; r <= SEARCH_RADIUS; r++) {
            for (int k = 0; k < r * 8; k++) {
                double a = Math.PI * 2.0 * k / (r * 8);
                BlockPos pos = center.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r));
                Vec3 ground = ground(level, pos);
                if (ground != null) {
                    return ground;
                }
            }
        }
        return near != null ? near.position() : null;
    }

    /** Fester, freier Boden in dieser Säule – von etwas über dem Boss bis {@link #DROP_DEPTH} darunter – oder {@code null}. */
    private static @Nullable Vec3 ground(ServerLevel level, BlockPos column) {
        BlockPos.MutableBlockPos pos = column.mutable().move(0, 6, 0);
        for (int i = 0; i < DROP_DEPTH + 6 && pos.getY() >= level.getMinY(); i++, pos.move(0, -1, 0)) {
            BlockState state = level.getBlockState(pos);
            if (!state.getCollisionShape(level, pos).isEmpty()) {
                BlockPos above = pos.above();
                BlockState over = level.getBlockState(above);
                boolean free = over.getCollisionShape(level, above).isEmpty() && safe(level, above);
                return free ? Vec3.atBottomCenterOf(above) : null;
            }
        }
        return null;
    }
}
