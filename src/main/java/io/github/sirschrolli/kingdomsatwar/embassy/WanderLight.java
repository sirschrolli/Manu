package io.github.sirschrolli.kingdomsatwar.embassy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Schein einer Laterne, die jemand durch die Nacht trägt: ein unsichtbares Licht, das mit ihm von Block zu Block wandert. So sieht man sie schon von Weitem. Wo es gerade steht, merkt sich das
 * {@link EmbassyBook}: Geht der Server mitten darin aus, räumt {@link #sweep} es später weg.
 */
final class WanderLight {
    private final int bright;
    private @Nullable GlobalPos at;

    WanderLight(int bright) {
        this.bright = bright;
    }

    /** Es ist jetzt hier (oder dicht darüber, falls dort etwas steht). */
    void follow(ServerLevel level, Vec3 to) {
        BlockPos spot = BlockPos.containing(to);
        if (this.at != null && this.at.dimension().equals(level.dimension()) && (this.at.pos().equals(spot) || this.at.pos().equals(spot.above()))) {
            return;
        }
        for (BlockPos pos : new BlockPos[] {spot, spot.above()}) {
            BlockState there = level.getBlockState(pos);
            if (there.isAir()) {
                this.out(level.getServer());
                level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, this.bright), Block.UPDATE_CLIENTS);
                this.at = GlobalPos.of(level.dimension(), pos.immutable());
                EmbassyBook.of(level.getServer()).lights.add(this.at);
                EmbassyBook.save(level.getServer());
                return;
            }
        }
    }

    /** Die Laterne geht aus. */
    void out(MinecraftServer server) {
        if (this.at != null && dark(server, this.at)) {
            EmbassyBook.of(server).lights.remove(this.at);
            EmbassyBook.save(server);
        }
        this.at = null;
    }

    /** {@code false}: Dort ist gerade nichts geladen. */
    private static boolean dark(MinecraftServer server, GlobalPos light) {
        ServerLevel level = server.getLevel(light.dimension());
        if (level == null) {
            return true;
        }
        if (!level.hasChunkAt(light.pos())) {
            return false;
        }
        if (level.getBlockState(light.pos()).is(Blocks.LIGHT)) {
            level.setBlock(light.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    /** Was von früher noch leuchtet, geht aus, sobald die Gegend geladen ist (nur rufen, wenn gerade niemand mit einer Laterne unterwegs ist). */
    static void sweep(MinecraftServer server) {
        EmbassyBook book = EmbassyBook.of(server);
        if (!book.lights.isEmpty() && book.lights.removeIf(light -> dark(server, light))) {
            EmbassyBook.save(server);
        }
    }
}
