package io.github.sirschrolli.kingdomsatwar.vampire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;

/**
 * Der Blutpfad (seit 2.3.1): Ein Vampir steigt nicht mehr als Held auf – aber jeder Bluttropfen, den er aufnimmt, bringt ihn
 * auf seinem eigenen kleinen Pfad weiter: {@value #MAX_LEVEL} Blutstufen, für jede einen Punkt, und fünf Fähigkeiten mit je
 * {@value Skill#MAX_RANK} Rängen (also genau so viele Ränge wie Punkte – ganz oben ist alles ausgebaut). Die Fähigkeiten stehen
 * in drei Reihen: ab Stufe 1 Blutdurst und Sonnenhaut, ab Stufe 5 Nachtjäger und Lebensraub, ab Stufe 10 die Schattenschwinge.
 * Wie viele Tropfen es bis zur nächsten Stufe braucht, wächst kräftig (seit 2.3.1): erst 25, dann immer mehr – für die letzte
 * Stufe 1260, bis Stufe 15 zusammen {@value #TOTAL}. Der Pfad ist lang: Wer ihn ganz gehen will, muss sehr viel Blut trinken.
 */
public final class BloodPath {
    public static final int MAX_LEVEL = 15;
    /** So viele Tropfen braucht es bis zur höchsten Stufe (seit 2.3.1; zuvor 595). */
    public static final int TOTAL = 7175;

    /** Die Fähigkeiten des Blutpfads: ab welcher Blutstufe es sie gibt. */
    public enum Skill implements StringRepresentable {
        /** Blut hält länger: je Rang 30 Sekunden (zwei Minuten werden bis zu dreieinhalb). */
        BLOODTHIRST(1),
        /** Die Sonne brennt weniger: je Rang ein Viertel weniger. */
        SUNSKIN(1),
        /** Faust und Waffe: nachts je Rang 5 % stärker, am Tag je Rang 5 % weniger geschwächt. */
        NIGHT_HUNTER(5),
        /** Jeder Treffer stillt je Rang 3 % des Schadens als Leben – auch ohne Blut. */
        LIFE_DRAIN(5),
        /** Die Fledermaus trägt das Blut länger: je Rang 10 Sekunden mehr bis zum nächsten Tropfen (20 werden bis zu 50). */
        SHADOW_WINGS(10);

        public static final int MAX_RANK = 3;
        private final int level;

        Skill(int level) {
            this.level = level;
        }

        /** Ab welcher Blutstufe es die Fähigkeit gibt. */
        public int level() {
            return this.level;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public String translationKey() {
            return "vampire.kingdomsatwar.skill." + this.getSerializedName();
        }
    }

    /** Wie weit ein Vampir ist: wie viele Tropfen er aufgenommen hat (die Erfahrung) und die Ränge seiner Fähigkeiten. */
    public record Path(int essence, List<Integer> ranks) {
        public static final Path NONE = new Path(0, List.of());
        public static final Codec<Path> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("essence", 0).forGetter(Path::essence),
                Codec.INT.listOf().optionalFieldOf("ranks", List.of()).forGetter(Path::ranks)).apply(i, Path::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Path> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Path::essence,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Path::ranks,
                Path::new);

        public Path {
            essence = Math.max(0, essence);
            ranks = List.copyOf(ranks);
        }

        public int rank(Skill skill) {
            return skill.ordinal() < this.ranks.size() ? Mth.clamp(this.ranks.get(skill.ordinal()), 0, Skill.MAX_RANK) : 0;
        }

        public int level() {
            return levelFor(this.essence);
        }

        /** Verteilte Punkte. */
        public int spent() {
            int spent = 0;
            for (Skill skill : Skill.values()) {
                spent += this.rank(skill);
            }
            return spent;
        }

        /** Noch freie Punkte (einer je Blutstufe). */
        public int unspent() {
            return Math.max(0, this.level() - this.spent());
        }

        Path with(Skill skill, int rank) {
            List<Integer> next = new ArrayList<>();
            for (Skill s : Skill.values()) {
                next.add(s == skill ? rank : this.rank(s));
            }
            return new Path(this.essence, next);
        }

        Path withEssence(int essence) {
            return new Path(essence, this.ranks);
        }

        /** Kann er diese Fähigkeit jetzt um einen Rang steigern? */
        public boolean canLearn(Skill skill) {
            return this.unspent() > 0 && this.level() >= skill.level() && this.rank(skill) < Skill.MAX_RANK;
        }
    }

    private BloodPath() {}

    // =====================================================================================
    // Stufen
    // =====================================================================================

    /**
     * So viele Tropfen braucht es bis Blutstufe {@code level} (insgesamt). Der Schritt auf Stufe {@code k + 1} kostet
     * {@code 20·k + 5·k²}: 25 bis Stufe 2, 60 bis Stufe 3 … 1260 für die letzte – zusammen 350 bis Stufe 5, 2325 bis Stufe 10
     * und {@value #TOTAL} bis Stufe 15.
     */
    public static int total(int level) {
        int total = 0;
        for (int l = 2; l <= Math.min(level, MAX_LEVEL); l++) {
            int k = l - 1;
            total += 20 * k + 5 * k * k;
        }
        return total;
    }

    public static int levelFor(int essence) {
        int level = 1;
        while (level < MAX_LEVEL && essence >= total(level + 1)) {
            level++;
        }
        return level;
    }

    /** Wie weit es bis zur nächsten Stufe ist (0 bis 1; auf der höchsten Stufe 1). */
    public static float progress(int essence) {
        int level = levelFor(essence);
        if (level >= MAX_LEVEL) {
            return 1.0f;
        }
        int from = total(level);
        return Mth.clamp((essence - from) / (float) (total(level + 1) - from), 0.0f, 1.0f);
    }

    public static Path of(Player player) {
        return player.getData(ModAttachments.BLOOD_PATH);
    }

    public static int rank(Player player, Skill skill) {
        return of(player).rank(skill);
    }

    /**
     * Er hat {@code drops} Bluttropfen aufgenommen: Sie bringen ihn auf dem Blutpfad weiter (bis zur höchsten Stufe). Steigt er
     * auf, gibt es Klang, rote Funken und eine Meldung mit dem freien Punkt.
     */
    public static void gain(ServerPlayer player, int drops) {
        if (drops <= 0 || !Vampirism.isVampire(player)) {
            return;
        }
        Path path = of(player);
        int cap = total(MAX_LEVEL);
        if (path.essence() >= cap) {
            return;
        }
        int before = path.level();
        Path next = path.withEssence(Math.min(cap, path.essence() + drops));
        player.setData(ModAttachments.BLOOD_PATH, next);
        if (next.level() > before) {
            ServerLevel level = player.level();
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BAT_AMBIENT, SoundSource.PLAYERS, 1.0f, 0.6f);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 0.5f);
            // ein Ring aus Blutstaub um ihn (nicht dicht vor den Augen: da wären es große rote Flecken)
            for (int i = 0; i < 28; i++) {
                double angle = i * Math.PI * 2.0 / 28.0;
                double r = 1.4 + (i % 2) * 0.3;
                level.sendParticles(new DustParticleOptions(i % 3 == 0 ? 0x5A0610 : 0xB0142A, 0.8f), player.getX() + Math.cos(angle) * r,
                        player.getY() + 0.15 + (i % 4) * 0.12, player.getZ() + Math.sin(angle) * r, 1, 0.0, 0.05, 0.0, 0.0);
            }
            level.sendParticles(ParticleTypes.CRIMSON_SPORE, player.getX(), player.getY() + 0.3, player.getZ(), 20, 1.2, 0.3, 1.2, 0.0);
            // groß in der Mitte: die neue Blutstufe, darunter der freie Punkt
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(5, 45, 20));
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
                    Component.translatable("vampire.kingdomsatwar.path.title", next.level()).withStyle(ChatFormatting.DARK_RED)));
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
                    Component.translatable("vampire.kingdomsatwar.path.level_up.hint").withStyle(ChatFormatting.GRAY)));
            player.sendSystemMessage(Component.translatable("vampire.kingdomsatwar.path.level_up", next.level())
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            player.sendSystemMessage(Component.translatable("vampire.kingdomsatwar.path.level_up.hint").withStyle(ChatFormatting.GRAY));
            if (next.level() >= MAX_LEVEL) {
                io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "hero/blood_path");
            }
        }
    }

    /** Steigert eine Fähigkeit um einen Rang (wenn ein Punkt frei ist und die Stufe reicht). */
    public static boolean learn(ServerPlayer player, Skill skill) {
        Path path = of(player);
        if (!Vampirism.isVampire(player) || !path.canLearn(skill)) {
            return false;
        }
        player.setData(ModAttachments.BLOOD_PATH, path.with(skill, path.rank(skill) + 1));
        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "hero/blood_skill");
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.6f, 0.7f);
        Vampirism.update(player);
        return true;
    }

    /**
     * Passen die Ränge noch zur Blutstufe? Seit 2.3.1 braucht der Pfad viel mehr Blut – wer vorher schon weiter war, hat
     * vielleicht mehr Ränge, als seine Stufe jetzt hergibt (oder eine Fähigkeit über seiner Stufe). Dann bekommt er alle Punkte
     * zurück und verteilt sie neu; die gesammelten Tropfen bleiben. {@code true}, wenn zurückgesetzt wurde.
     */
    public static boolean check(ServerPlayer player) {
        Path path = of(player);
        boolean invalid = path.spent() > path.level();
        for (Skill skill : Skill.values()) {
            if (path.rank(skill) > 0 && skill.level() > path.level()) {
                invalid = true;
            }
        }
        if (!invalid) {
            return false;
        }
        player.setData(ModAttachments.BLOOD_PATH, new Path(path.essence(), List.of()));
        player.sendSystemMessage(Component.translatable("vampire.kingdomsatwar.path.reset", path.level()).withStyle(ChatFormatting.DARK_RED));
        return true;
    }

    /** Setzt alles auf einmal (Befehle, Tests). */
    public static void set(ServerPlayer player, Path path) {
        player.setData(ModAttachments.BLOOD_PATH, path);
        Vampirism.update(player);
    }

    // =====================================================================================
    // Was die Fähigkeiten bewirken
    // =====================================================================================

    /** Blutdurst: So lange (Ticks) hält ein Blutpunkt. */
    public static int bloodTicks(Player player) {
        return Vampirism.BLOOD_TICKS + 600 * rank(player, Skill.BLOODTHIRST);
    }

    /** Sonnenhaut: So viel der Sonne kommt durch (Anteil). */
    public static float sunFactor(Player player) {
        return 1.0f - 0.25f * rank(player, Skill.SUNSKIN);
    }

    /** Nachtjäger: so viel stärker (nachts) bzw. weniger geschwächt (am Tag) sind Faust und Waffe. */
    public static double hunter(Player player, Vampirism.Phase phase) {
        return phase == Vampirism.Phase.NONE ? 0.0 : 0.05 * rank(player, Skill.NIGHT_HUNTER);
    }

    /** Lebensraub: so viel des Schadens stillt jeder Treffer zusätzlich (Anteil). */
    public static float drain(Player player) {
        return 0.03f * rank(player, Skill.LIFE_DRAIN);
    }

    /** Schattenschwinge: so lange (Ticks) trägt ein Blutpunkt die Fledermaus. */
    public static int batTicks(Player player) {
        return BatForm.DRAIN_TICKS + 200 * rank(player, Skill.SHADOW_WINGS);
    }
}
