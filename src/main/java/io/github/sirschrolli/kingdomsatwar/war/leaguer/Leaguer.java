package io.github.sirschrolli.kingdomsatwar.war.leaguer;

import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import org.jspecify.annotations.Nullable;

/** Eine Belagerung (seit 2.0, Teil 10): Ein Spieler liegt mit seinem Feldlager vor einer Burg und hungert sie aus. */
public final class Leaguer {
    static final Codec<Leaguer> CODEC = CompoundTag.CODEC.xmap(Leaguer::new, Leaguer::write);

    final Realm realm;
    final UUID player;
    /** Der Feldherrentisch, um den das Lager steht. */
    BlockPos camp;
    /** Die Mitte der Burg, der Platz vor dem Tor und wie weit die Burg von der Mitte reicht (Blöcke). */
    BlockPos castle;
    BlockPos gate;
    int reach;
    /** Uhr der Oberwelt: seit wann, und wann zuletzt gerechnet wurde. */
    long began;
    long last;
    /** Für wie viele Tage die Burg noch zu essen hat, und wie viele es am Anfang waren. */
    float stores;
    float full;
    /** So viele Soldaten waren zuletzt im Lager. */
    int men;
    /** So lange (Ticks) steht der Ring schon offen. */
    long loose;
    /** Welche Meldungen schon kamen, und an welchem Tag zuletzt die Überläufer kamen. */
    int told;
    long dawn = -1L;
    /** Bis wann sie von einer Übergabe nichts hören wollen (Uhr). */
    long scorn;
    // Nachschub
    long train;
    int came;
    int caught;
    @Nullable UUID convoy;
    @Nullable UUID wagon;
    final List<UUID> guards = new ArrayList<>();
    /** So lange (Ticks) ist der Zug schon aus den Augen. */
    int lost;
    // Ausfall
    long night = -1L;
    int sorties;
    @Nullable UUID sortie;
    long until;
    int sent;
    int burnt;
    boolean fleeing;
    /** Haben die Wachen im Lager sie schon bemerkt? */
    boolean noticed;
    final List<UUID> out = new ArrayList<>();
    /** Wo Zelte verbrannt sind, und wie viele Sekunden es dort noch lichterloh brennt (das merkt sich niemand). */
    final List<BlockPos> ashes = new ArrayList<>();
    final java.util.Map<BlockPos, Integer> fires = new java.util.HashMap<>();
    // Übergabe
    boolean flag;
    boolean merciless;
    long flagged;
    @Nullable UUID herald;
    long asked;
    final List<BlockPos> cloth = new ArrayList<>();

    Leaguer(Realm realm, UUID player) {
        this.realm = realm;
        this.player = player;
        this.camp = BlockPos.ZERO;
        this.castle = BlockPos.ZERO;
        this.gate = BlockPos.ZERO;
    }

    public Realm realm() {
        return this.realm;
    }

    public UUID player() {
        return this.player;
    }

    public BlockPos camp() {
        return this.camp;
    }

    public BlockPos gate() {
        return this.gate;
    }

    public float stores() {
        return this.stores;
    }

    public float full() {
        return this.full;
    }

    public boolean flag() {
        return this.flag;
    }

    public int came() {
        return this.came;
    }

    public int caught() {
        return this.caught;
    }

    public int burnt() {
        return this.burnt;
    }

    /** Wie sehr sie hungern: 0 satt, 1 sie rationieren, 2 sie hungern, 3 es ist nichts mehr da. */
    public int hunger() {
        float share = this.full <= 0.0f ? 0.0f : this.stores / this.full;
        return this.stores <= 0.0f ? 3 : share <= 0.34f ? 2 : share <= 0.67f ? 1 : 0;
    }

    private Leaguer(CompoundTag tag) {
        Realm realm = Realm.byId(tag.getStringOr("Realm", ""));
        this.realm = realm == null ? Realm.EISENMARK : realm;
        this.player = tag.read("Player", UUIDUtil.CODEC).orElseGet(UUID::randomUUID);
        this.camp = tag.read("Camp", BlockPos.CODEC).orElse(BlockPos.ZERO);
        this.castle = tag.read("Castle", BlockPos.CODEC).orElse(BlockPos.ZERO);
        this.gate = tag.read("Gate", BlockPos.CODEC).orElse(BlockPos.ZERO);
        this.reach = tag.getIntOr("Reach", 30);
        this.began = tag.getLongOr("Began", 0L);
        this.last = tag.getLongOr("Last", 0L);
        this.stores = tag.getFloatOr("Stores", 1.0f);
        this.full = tag.getFloatOr("Full", 4.0f);
        this.men = tag.getIntOr("Men", 0);
        this.loose = tag.getLongOr("Loose", 0L);
        this.told = tag.getIntOr("Told", 0);
        this.dawn = tag.getLongOr("Dawn", -1L);
        this.scorn = tag.getLongOr("Scorn", 0L);
        this.train = tag.getLongOr("Train", 0L);
        this.came = tag.getIntOr("Came", 0);
        this.caught = tag.getIntOr("Caught", 0);
        this.convoy = tag.read("Convoy", UUIDUtil.CODEC).orElse(null);
        this.wagon = tag.read("Wagon", UUIDUtil.CODEC).orElse(null);
        this.guards.addAll(tag.read("Guards", UUIDUtil.CODEC.listOf()).orElse(List.of()));
        this.night = tag.getLongOr("Night", -1L);
        this.sorties = tag.getIntOr("Sorties", 0);
        this.sortie = tag.read("Sortie", UUIDUtil.CODEC).orElse(null);
        this.until = tag.getLongOr("Until", 0L);
        this.sent = tag.getIntOr("Sent", 0);
        this.burnt = tag.getIntOr("Burnt", 0);
        this.fleeing = tag.getBooleanOr("Fleeing", false);
        this.noticed = tag.getBooleanOr("Noticed", false);
        this.out.addAll(tag.read("Out", UUIDUtil.CODEC.listOf()).orElse(List.of()));
        this.ashes.addAll(tag.read("Ashes", BlockPos.CODEC.listOf()).orElse(List.of()));
        this.flag = tag.getBooleanOr("Flag", false);
        this.merciless = tag.getBooleanOr("Merciless", false);
        this.flagged = tag.getLongOr("Flagged", 0L);
        this.herald = tag.read("Herald", UUIDUtil.CODEC).orElse(null);
        this.asked = tag.getLongOr("Asked", 0L);
        this.cloth.addAll(tag.read("Cloth", BlockPos.CODEC.listOf()).orElse(List.of()));
    }

    private CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Realm", this.realm.id());
        tag.store("Player", UUIDUtil.CODEC, this.player);
        tag.store("Camp", BlockPos.CODEC, this.camp);
        tag.store("Castle", BlockPos.CODEC, this.castle);
        tag.store("Gate", BlockPos.CODEC, this.gate);
        tag.putInt("Reach", this.reach);
        tag.putLong("Began", this.began);
        tag.putLong("Last", this.last);
        tag.putFloat("Stores", this.stores);
        tag.putFloat("Full", this.full);
        tag.putInt("Men", this.men);
        tag.putLong("Loose", this.loose);
        tag.putInt("Told", this.told);
        tag.putLong("Dawn", this.dawn);
        tag.putLong("Scorn", this.scorn);
        tag.putLong("Train", this.train);
        tag.putInt("Came", this.came);
        tag.putInt("Caught", this.caught);
        if (this.convoy != null) {
            tag.store("Convoy", UUIDUtil.CODEC, this.convoy);
        }
        if (this.wagon != null) {
            tag.store("Wagon", UUIDUtil.CODEC, this.wagon);
        }
        tag.store("Guards", UUIDUtil.CODEC.listOf(), new ArrayList<>(this.guards));
        tag.putLong("Night", this.night);
        tag.putInt("Sorties", this.sorties);
        if (this.sortie != null) {
            tag.store("Sortie", UUIDUtil.CODEC, this.sortie);
        }
        tag.putLong("Until", this.until);
        tag.putInt("Sent", this.sent);
        tag.putInt("Burnt", this.burnt);
        tag.putBoolean("Fleeing", this.fleeing);
        tag.putBoolean("Noticed", this.noticed);
        tag.store("Out", UUIDUtil.CODEC.listOf(), new ArrayList<>(this.out));
        tag.store("Ashes", BlockPos.CODEC.listOf(), new ArrayList<>(this.ashes));
        tag.putBoolean("Flag", this.flag);
        tag.putBoolean("Merciless", this.merciless);
        tag.putLong("Flagged", this.flagged);
        if (this.herald != null) {
            tag.store("Herald", UUIDUtil.CODEC, this.herald);
        }
        tag.putLong("Asked", this.asked);
        tag.store("Cloth", BlockPos.CODEC.listOf(), new ArrayList<>(this.cloth));
        return tag;
    }
}
