package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.DamageTypeTagsProvider;
import net.minecraft.tags.DamageTypeTags;

/**
 * Tags der eigenen Schadensarten: Steinkugeln und Bolzen sind Geschosse (ein Schild fängt sie ab), der Rammbock und die
 * Steinkugel treffen auch den Helm.
 */
public class ModDamageTypeTagsProvider extends DamageTypeTagsProvider {
    public ModDamageTypeTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, lookupProvider, KingdomsAtWar.MODID);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        this.tag(DamageTypeTags.IS_PROJECTILE).add(ModDamageTypes.SIEGE_STONE, ModDamageTypes.BALLISTA_BOLT, ModDamageTypes.CANNONBALL);
        this.tag(DamageTypeTags.NO_KNOCKBACK).add(ModDamageTypes.CANNONBALL);
        this.tag(DamageTypeTags.DAMAGES_HELMET).add(ModDamageTypes.SIEGE_STONE);
        this.tag(DamageTypeTags.NO_KNOCKBACK).add(ModDamageTypes.SIEGE_STONE, ModDamageTypes.BALLISTA_BOLT, ModDamageTypes.BATTERING_RAM,
                ModDamageTypes.DIVINE);
        // das Licht des Schöpfers: durch jede Rüstung und jeden Schild (Verzauberungen und Widerstand helfen weiter)
        this.tag(DamageTypeTags.BYPASSES_ARMOR).add(ModDamageTypes.DIVINE);
        this.tag(DamageTypeTags.BYPASSES_SHIELD).add(ModDamageTypes.DIVINE);
        // der Bannpfeil der Himmelswacht: ein Geschoss (Schusssicher hilft), der Sturz kommt vom Flugbann, nicht vom Stoß
        this.tag(DamageTypeTags.IS_PROJECTILE).add(ModDamageTypes.SKY_BOLT);
        this.tag(DamageTypeTags.NO_KNOCKBACK).add(ModDamageTypes.SKY_BOLT);
        // die Sonne auf der Haut eines Vampirs (2.0): keine Rüstung, kein Schild, kein Rückstoß, nicht zu verzaubern
        this.tag(DamageTypeTags.BYPASSES_ARMOR).add(ModDamageTypes.SUNLIGHT);
        this.tag(DamageTypeTags.BYPASSES_SHIELD).add(ModDamageTypes.SUNLIGHT);
        this.tag(DamageTypeTags.BYPASSES_ENCHANTMENTS).add(ModDamageTypes.SUNLIGHT);
        this.tag(DamageTypeTags.NO_KNOCKBACK).add(ModDamageTypes.SUNLIGHT);
        // der Einsturz eines Dungeons (3.2.13): nichts hält die Decke auf – keine Rüstung, kein Schild, keine Verzauberung,
        // kein Widerstand, keine Unverwundbarkeit
        this.tag(DamageTypeTags.BYPASSES_INVULNERABILITY).add(ModDamageTypes.DUNGEON_COLLAPSE);
        this.tag(DamageTypeTags.BYPASSES_ARMOR).add(ModDamageTypes.DUNGEON_COLLAPSE);
        this.tag(DamageTypeTags.BYPASSES_SHIELD).add(ModDamageTypes.DUNGEON_COLLAPSE);
        this.tag(DamageTypeTags.BYPASSES_ENCHANTMENTS).add(ModDamageTypes.DUNGEON_COLLAPSE);
        this.tag(DamageTypeTags.BYPASSES_RESISTANCE).add(ModDamageTypes.DUNGEON_COLLAPSE);
        this.tag(DamageTypeTags.BYPASSES_EFFECTS).add(ModDamageTypes.DUNGEON_COLLAPSE);
        this.tag(DamageTypeTags.NO_KNOCKBACK).add(ModDamageTypes.DUNGEON_COLLAPSE);
        // Treibsand über dem Kopf (3.3.3): wie in einer Wand – keine Rüstung, kein Schild, kein Rückstoß
        this.tag(DamageTypeTags.BYPASSES_ARMOR).add(ModDamageTypes.QUICKSAND);
        this.tag(DamageTypeTags.BYPASSES_SHIELD).add(ModDamageTypes.QUICKSAND);
        this.tag(DamageTypeTags.NO_KNOCKBACK).add(ModDamageTypes.QUICKSAND);
        // … und der Morast (3.3.7) ebenso
        this.tag(DamageTypeTags.BYPASSES_ARMOR).add(ModDamageTypes.QUAGMIRE);
        this.tag(DamageTypeTags.BYPASSES_SHIELD).add(ModDamageTypes.QUAGMIRE);
        this.tag(DamageTypeTags.NO_KNOCKBACK).add(ModDamageTypes.QUAGMIRE);
        // die Blutung nach einem Widerhakenpfeil (3.7.5): durch jede Rüstung, an jedem Schild vorbei, ohne Rückstoß
        this.tag(DamageTypeTags.BYPASSES_ARMOR).add(ModDamageTypes.BLEEDING);
        this.tag(DamageTypeTags.BYPASSES_SHIELD).add(ModDamageTypes.BLEEDING);
        this.tag(DamageTypeTags.NO_KNOCKBACK).add(ModDamageTypes.BLEEDING);
        // der Kobold zwickt (1.0 Beta 9): immer ein halbes Herz – keine Rüstung, kein Schild, kein Rückstoß
        this.tag(DamageTypeTags.BYPASSES_ARMOR).add(ModDamageTypes.KOBOLD_PINCH);
        this.tag(DamageTypeTags.BYPASSES_SHIELD).add(ModDamageTypes.KOBOLD_PINCH);
        this.tag(DamageTypeTags.NO_KNOCKBACK).add(ModDamageTypes.KOBOLD_PINCH);
        // der Blitzaal (2.0): ein Blitz im Wasser, den kein Schild abhält
        this.tag(DamageTypeTags.IS_LIGHTNING).add(ModDamageTypes.EEL_SHOCK);
        this.tag(DamageTypeTags.BYPASSES_SHIELD).add(ModDamageTypes.EEL_SHOCK);
        this.tag(DamageTypeTags.NO_KNOCKBACK).add(ModDamageTypes.EEL_SHOCK);
    }
}
