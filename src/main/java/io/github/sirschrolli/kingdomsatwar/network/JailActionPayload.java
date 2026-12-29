package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.bounty.Jail;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Spiel an Server (seit 3.2.4): Im Kerkerbuch entscheidet der Spieler über einen Gefangenen – Lösegeld nehmen oder ausliefern. Der
 * Server prüft, ob er am Pult steht, ob der Gefangene in diesem Kerker sitzt und ob das Angebot seiner Bande schon da ist.
 */
public record JailActionPayload(BlockPos ledger, int prisoner, boolean ransom) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<JailActionPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("jail_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JailActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, JailActionPayload::ledger,
            ByteBufCodecs.VAR_INT, JailActionPayload::prisoner,
            ByteBufCodecs.BOOL, JailActionPayload::ransom,
            JailActionPayload::new);

    @Override
    public CustomPacketPayload.Type<JailActionPayload> type() {
        return TYPE;
    }

    static void handle(JailActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        BlockPos ledger = payload.ledger();
        if (!Jail.canDecide(player, ledger)) {
            return;
        }
        if (player.level().getEntity(payload.prisoner()) instanceof BanditEntity bandit && bandit.captive() == BanditEntity.JAILED
                && new AABB(ledger).inflate(Jail.RANGE, Jail.HEIGHT, Jail.RANGE).contains(bandit.position())) {
            if (payload.ransom()) {
                Jail.acceptRansom(player, bandit);
            } else {
                Jail.handOver(player, bandit);
            }
        }
        if (player.level().getEntity(payload.prisoner()) instanceof io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity lord
                && Jail.lords(player.level(), ledger).contains(lord)) {
            if (!payload.ransom()) {
                io.github.sirschrolli.kingdomsatwar.war.Dynasty.handedOver(player.level(), player, lord);
            } else if (player.level().getGameTime() - lord.jailedAt() >= Jail.OFFER_DELAY) {
                io.github.sirschrolli.kingdomsatwar.war.Dynasty.ransomed(player.level(), player, lord);
            }
        }
        ModNetwork.send(player, JailLedgerPayload.of(player.level(), ledger));
    }
}
