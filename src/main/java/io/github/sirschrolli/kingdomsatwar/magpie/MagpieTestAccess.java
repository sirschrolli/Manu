package io.github.sirschrolli.kingdomsatwar.magpie;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Türen für die Spieltests und Vorführungen: Im Spiel selbst benutzt sie niemand. */
public final class MagpieTestAccess {
    private MagpieTestAccess() {}

    /** Alles vergessen, niemand unterwegs. */
    public static void reset(MinecraftServer server) {
        Heists.stop();
        Nest.stop();
        Contacts.stop();
        Smoke.stop();
        Guild.book(server).guilds.clear();
        Guild.save(server);
    }

    public static void state(MinecraftServer server, UUID player, int state, @Nullable BlockPos nest) {
        Guild guild = Guild.of(server, player);
        guild.state = state;
        guild.nest = nest;
        guild.built = nest != null;
        guild.job = null;
        Guild.save(server);
    }

    public static void hoard(MinecraftServer server, UUID player, ItemStack... stacks) {
        Guild.of(server, player).hoard.addAll(List.of(stacks));
    }

    public static void job(MinecraftServer server, UUID player, String kind, String realm, long due, boolean works, int reward) {
        Guild.of(server, player).job = new Guild.Job(kind, realm, due, works, reward);
    }

    public static List<String> gates(MinecraftServer server, UUID player) {
        return Guild.of(server, player).gates;
    }

    public static long next(MinecraftServer server, UUID player) {
        return Guild.of(server, player).next;
    }

    public static void talk(ServerPlayer player, ThiefEntity who) {
        if (who.isCaptive()) {
            Heists.talk(player, who);
        } else {
            Nest.talk(player, who);
        }
    }

    public static boolean call(ServerPlayer player) {
        return Contacts.call(player);
    }

    public static void raze(ServerLevel level, BlockPos root) {
        NestSite.raze(level, root);
    }

    public static int thanks(MinecraftServer server, UUID player) {
        return Guild.of(server, player).mercy;
    }
}
