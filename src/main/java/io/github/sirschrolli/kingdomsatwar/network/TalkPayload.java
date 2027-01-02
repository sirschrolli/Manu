package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Server an Spiel (seit 2.0): Jemand sagt etwas, und man kann darunter wählen, was man antwortet. Ein Gespräch für alle Fälle – die Wahrsagerin auf dem Jahrmarkt benutzt es als Erste. Gewählt
 * wird mit {@link TalkAnswerPayload}; was dann geschieht, weiß die Figur selbst ({@link Partner}).
 *
 * @param entity mit wem man spricht (Nummer der Figur; ihr Bild steht links)
 * @param title die Überschrift des Fensters, {@code icon} das Bild daneben
 * @param role was sie ist (unter ihrem Namen)
 * @param text was sie sagt
 * @param choices die Antworten; leer: nur „Gehen“
 * @param purse so viel Geld hat der Spieler dabei
 */
public record TalkPayload(int entity, Component title, ItemStack icon, Component name, Component role, Component text, List<Choice> choices, int purse) implements CustomPacketPayload {
    /** Wer angesprochen werden kann. */
    public interface Partner {
        /** Der Spieler steht noch davor und hat Antwort {@code option} gewählt. */
        void answered(ServerPlayer player, int option);

        /** So weit weg darf man stehen (Blöcke); der Arenameister nimmt Wetten von den Rängen an. */
        default double reach() {
            return 8.0;
        }
    }

    /** Eine Antwort: was sie kostet (0: nichts) und ob sie gerade geht. */
    public record Choice(Component text, int price, boolean open) {
        static final StreamCodec<RegistryFriendlyByteBuf, Choice> STREAM_CODEC = StreamCodec.composite(ComponentSerialization.STREAM_CODEC, Choice::text, ByteBufCodecs.VAR_INT, Choice::price,
                ByteBufCodecs.BOOL, Choice::open, Choice::new);
    }

    public static final CustomPacketPayload.Type<TalkPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("talk"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Choice>> CHOICES = Choice.STREAM_CODEC.apply(ByteBufCodecs.list(6));
    public static final StreamCodec<RegistryFriendlyByteBuf, TalkPayload> STREAM_CODEC = StreamCodec.of((buffer, p) -> {
        buffer.writeVarInt(p.entity);
        ComponentSerialization.STREAM_CODEC.encode(buffer, p.title);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, p.icon);
        ComponentSerialization.STREAM_CODEC.encode(buffer, p.name);
        ComponentSerialization.STREAM_CODEC.encode(buffer, p.role);
        ComponentSerialization.STREAM_CODEC.encode(buffer, p.text);
        CHOICES.encode(buffer, p.choices);
        buffer.writeVarInt(Math.max(0, p.purse));
    }, buffer -> new TalkPayload(buffer.readVarInt(), ComponentSerialization.STREAM_CODEC.decode(buffer), ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer), ComponentSerialization.STREAM_CODEC.decode(buffer),
            ComponentSerialization.STREAM_CODEC.decode(buffer), ComponentSerialization.STREAM_CODEC.decode(buffer), CHOICES.decode(buffer), buffer.readVarInt()));

    /** Öffnet das Fenster (oder zeigt im offenen, wie es weitergeht). */
    public static <T extends LivingEntity & Partner> void say(ServerPlayer player, T who, Component title, ItemStack icon, Component role, Component text, List<Choice> choices) {
        ModNetwork.send(player, new TalkPayload(who.getId(), title, icon, who.getName(), role, text, choices, Coins.total(player)));
    }

    @Override
    public CustomPacketPayload.Type<TalkPayload> type() {
        return TYPE;
    }
}
