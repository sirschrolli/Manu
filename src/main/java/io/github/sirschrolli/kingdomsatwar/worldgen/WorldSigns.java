package io.github.sirschrolli.kingdomsatwar.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Beschriftet Schilder beim Erzeugen der Welt (seit 1.0 Beta 17). {@code SignBlockEntity.setText} und {@code setWaxed} melden die Änderung der
 * Welt – beim Erzeugen hat das Schild aber noch keine, und das Spiel stürzt ab. Deshalb kommt die Schrift hier so hinein wie beim Laden eines
 * Spielstands; das geht in jeder Lage.
 */
public final class WorldSigns {
    private WorldSigns() {}

    /** Schreibt auf das Schild bei {@code pos}, falls dort eines steht; {@code waxed}: niemand ändert die Schrift mehr. */
    public static void write(WorldGenLevel level, BlockPos pos, SignText front, @Nullable SignText back, boolean waxed) {
        if (!(level.getBlockEntity(pos) instanceof SignBlockEntity sign)) {
            return;
        }
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        out.store("front_text", SignText.CODEC, front);
        out.store("back_text", SignText.CODEC, back != null ? back : SignText.EMPTY);
        out.putBoolean("is_waxed", waxed);
        sign.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
        sign.setChanged();
        if (sign.getLevel() instanceof ServerLevel world) {
            world.sendBlockUpdated(pos, sign.getBlockState(), sign.getBlockState(), 3);     // steht die Welt schon, sehen es auch die Spieler
        }
    }

    /** Die Vorderseite: ab Zeile {@code first} die Texte {@code key.1} bis {@code key.<lines>}. */
    public static void write(WorldGenLevel level, BlockPos pos, int first, String key, int lines) {
        SignText.Mutable text = SignText.EMPTY.asMutable();
        for (int i = 0; i < lines; i++) {
            text.setLine(first + i, Component.translatable(key + "." + (i + 1)));
        }
        write(level, pos, text.asImmutable(), null, false);
    }
}
