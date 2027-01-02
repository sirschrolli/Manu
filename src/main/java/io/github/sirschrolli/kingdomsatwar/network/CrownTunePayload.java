package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Server an Spiel: Hier spielt die Musik zur Krönung (seit 2.0) – im Thronsaal, im Zug (dann wandert sie mit dem König mit) oder zum Feuerwerk. Sie erfüllt den ganzen Platz und wird erst
 * leiser, wer sich entfernt.
 *
 * @param tune   welches Stück ({@link #STOP}: still)
 * @param follow wem sie folgt (Nummer des Wesens, 0: niemandem)
 * @param reach  so weit (Blöcke) hört man sie
 */
public record CrownTunePayload(int tune, double x, double y, double z, int follow, float reach) implements CustomPacketPayload {
    public static final int STOP = 0;
    public static final int RITE = 1;
    public static final int MARCH = 2;
    public static final int NIGHT = 3;
    /** Seit dem Hofball: Schreittanz und Springtanz im Thronsaal. */
    public static final int BALL = 4;

    public static final CustomPacketPayload.Type<CrownTunePayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("crown_tune"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CrownTunePayload> STREAM_CODEC = StreamCodec.of((buffer, p) -> {
        buffer.writeVarInt(p.tune);
        buffer.writeDouble(p.x);
        buffer.writeDouble(p.y);
        buffer.writeDouble(p.z);
        buffer.writeVarInt(p.follow);
        buffer.writeFloat(p.reach);
    }, buffer -> new CrownTunePayload(buffer.readVarInt(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readVarInt(), buffer.readFloat()));

    public static void play(ServerLevel level, Vec3 at, int tune, double reach) {
        send(level, at, new CrownTunePayload(tune, at.x, at.y, at.z, 0, (float) reach), reach);
    }

    public static void follow(ServerLevel level, Entity king, int tune, double reach) {
        send(level, king.position(), new CrownTunePayload(tune, king.getX(), king.getY(), king.getZ(), king.getId(), (float) reach), reach);
    }

    public static void stop(ServerLevel level, Vec3 at) {
        send(level, at, new CrownTunePayload(STOP, at.x, at.y, at.z, 0, 0.0f), 128.0);
    }

    private static void send(ServerLevel level, Vec3 at, CrownTunePayload payload, double reach) {
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(at) < reach * reach) {
                ModNetwork.send(player, payload);
            }
        }
    }

    @Override
    public CustomPacketPayload.Type<CrownTunePayload> type() {
        return TYPE;
    }
}
