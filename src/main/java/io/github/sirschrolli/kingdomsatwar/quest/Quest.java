package io.github.sirschrolli.kingdomsatwar.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Ein Auftrag (seit 2.0): welche Vorlage, wie viel verlangt ist, wie weit er ist (nur bei der Jagd – beim Bringen zählt, was
 * man bei sich hat) und die Belohnung (Bronze, Heldenerfahrung, Ansehen und manchmal ein Gegenstand), die schon beim Anbieten
 * feststeht.
 */
public record Quest(String template, int amount, int progress, int coins, int experience, int reputation, ItemStack bonus) {
    public static final Codec<Quest> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("template").forGetter(Quest::template),
            Codec.INT.fieldOf("amount").forGetter(Quest::amount),
            Codec.INT.optionalFieldOf("progress", 0).forGetter(Quest::progress),
            Codec.INT.optionalFieldOf("coins", 0).forGetter(Quest::coins),
            Codec.INT.optionalFieldOf("experience", 0).forGetter(Quest::experience),
            Codec.INT.optionalFieldOf("reputation", 0).forGetter(Quest::reputation),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("bonus", ItemStack.EMPTY).forGetter(Quest::bonus)
    ).apply(i, Quest::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Quest> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Quest::template,
            ByteBufCodecs.VAR_INT, Quest::amount,
            ByteBufCodecs.VAR_INT, Quest::progress,
            ByteBufCodecs.VAR_INT, Quest::coins,
            ByteBufCodecs.VAR_INT, Quest::experience,
            ByteBufCodecs.VAR_INT, Quest::reputation,
            ItemStack.OPTIONAL_STREAM_CODEC, Quest::bonus,
            Quest::new);

    public static final StreamCodec<RegistryFriendlyByteBuf, List<Quest>> LIST_STREAM_CODEC = STREAM_CODEC.apply(ByteBufCodecs.list());

    /** Die Vorlage (null, wenn es sie nicht mehr gibt). */
    public @Nullable QuestTemplate kind() {
        return QuestTemplate.byId(this.template);
    }

    public Quest withProgress(int progress) {
        return new Quest(this.template, this.amount, Math.min(this.amount, progress), this.coins, this.experience, this.reputation, this.bonus);
    }

    /** Ist eine Jagd erfüllt? (Beim Bringen entscheidet erst die Abgabe.) */
    public boolean hunted() {
        return this.progress >= this.amount;
    }
}
