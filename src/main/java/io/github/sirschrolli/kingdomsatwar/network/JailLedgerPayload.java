package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain;
import io.github.sirschrolli.kingdomsatwar.bounty.Jail;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;

/**
 * Server an Spiel (seit 3.2.4): das Kerkerbuch am Pult des Kerkermeisters öffnen oder auffrischen – je Gefangener sein Name, wie er
 * aussieht (Bandit, Bogenschütze oder Hauptmann, Gesicht), wie viele Tage er einsitzt, was seine Bande bietet (und ob schon) und was
 * der Richter zahlt.
 */
public record JailLedgerPayload(BlockPos ledger, List<Prisoner> prisoners) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<JailLedgerPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("jail_ledger"));
    /** Gefangene, die das Buch zeigt (mehr Pritschen hat kaum ein Kerker). */
    public static final int MAX = 6;

    /** Bandit mit Axt. */
    public static final int BANDIT = 0;
    /** Bogenschütze. */
    public static final int ARCHER = 1;
    /** Hauptmann einer Bande. */
    public static final int CAPTAIN = 2;
    /** Seit 2.0: ein besiegter Herrscher. */
    public static final int LORD = 3;

    /**
     * Ein Gefangener: Wesen-Nummer (für die Entscheidung), Name, Art und Gesicht, Tage, Lösegeld, Kopfgeld, ob das Angebot da ist – und bei
     * einem Herrscher, wer er ist (siehe {@link io.github.sirschrolli.kingdomsatwar.war.RulerHead#key}; sonst leer).
     */
    public record Prisoner(int id, Component name, int kind, int face, int days, int ransom, int bounty, boolean offered, String lord) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Prisoner> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Prisoner::id,
                ComponentSerialization.STREAM_CODEC, Prisoner::name,
                ByteBufCodecs.VAR_INT, Prisoner::kind,
                ByteBufCodecs.VAR_INT, Prisoner::face,
                ByteBufCodecs.VAR_INT, Prisoner::days,
                ByteBufCodecs.VAR_INT, Prisoner::ransom,
                ByteBufCodecs.VAR_INT, Prisoner::bounty,
                ByteBufCodecs.BOOL, Prisoner::offered,
                ByteBufCodecs.STRING_UTF8, Prisoner::lord,
                Prisoner::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, JailLedgerPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, JailLedgerPayload::ledger,
            Prisoner.STREAM_CODEC.apply(ByteBufCodecs.list()), JailLedgerPayload::prisoners,
            JailLedgerPayload::new);

    /** Wer im Kerker des Pults bei {@code ledger} einsitzt, wie es jetzt steht. */
    public static JailLedgerPayload of(ServerLevel level, BlockPos ledger) {
        List<Prisoner> prisoners = new ArrayList<>();
        // seit 2.0: zuerst die hohen Herren
        for (io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity lord : Jail.lords(level, ledger)) {
            int days = (int) Math.max(0L, (level.getGameTime() - lord.jailedAt()) / Jail.OFFER_DELAY);
            prisoners.add(new Prisoner(lord.getId(), lord.getDisplayName(), LORD, 0, days, io.github.sirschrolli.kingdomsatwar.war.Dynasty.ransom(lord.realm()),
                    io.github.sirschrolli.kingdomsatwar.war.Dynasty.bounty(lord.realm()), days > 0, lord.head().key()));
        }
        for (BanditEntity bandit : Jail.prisoners(level, ledger)) {
            if (prisoners.size() >= MAX) {
                break;
            }
            int kind = bandit instanceof BanditCaptain ? CAPTAIN : bandit.isArcher() ? ARCHER : BANDIT;
            int days = (int) Math.max(0L, (level.getGameTime() - bandit.jailedAt()) / Jail.OFFER_DELAY);
            prisoners.add(new Prisoner(bandit.getId(), bandit.getDisplayName(), kind, bandit.getVariant(), days, Jail.ransom(level, bandit),
                    Jail.bounty(level, bandit), Jail.offered(level, bandit), ""));
        }
        return new JailLedgerPayload(ledger, prisoners);
    }

    @Override
    public CustomPacketPayload.Type<JailLedgerPayload> type() {
        return TYPE;
    }
}
