package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Schmiedens (2.2): Schmiedeamboss, Güte, das Fenster im Takt. */
final class SmithingLang {
    private SmithingLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.smithing_anvil", "Smithing Anvil", "Schmiedeamboss");
        text.add("lore.kingdomsatwar.smithing_anvil.1", "Use it with a weapon, tool or armour in hand", "Mit Waffe, Werkzeug oder Rüstung in der Hand benutzen");
        text.add("lore.kingdomsatwar.smithing_anvil.2", "Five strikes in rhythm – the truer, the finer", "Fünf Schläge im Takt – je genauer, desto feiner");
        text.add("lore.kingdomsatwar.smithing_anvil.3", "Costs one piece of its material, even if you stop", "Kostet ein Stück seines Materials, auch wenn du aufhörst");
        text.add("block.kingdomsatwar.smithing_anvil.hint", "Hold a weapon, tool or piece of armour – and some of its material.",
                "Halte eine Waffe, ein Werkzeug oder eine Rüstung in der Hand – und etwas von ihrem Material.");
        text.add("block.kingdomsatwar.smithing_anvil.material", "To forge this you need: %s", "Zum Schmieden brauchst du: %s");
        text.add("block.kingdomsatwar.smithing_anvil.wasted", "Stopped – the material is lost", "Abgebrochen – das Material ist verloren");
        text.add("block.kingdomsatwar.smithing_anvil.done", "Forged: %s %s", "Geschmiedet: %s %s");
        text.add("block.kingdomsatwar.smithing_anvil.master_hand", "✦ A master's hand – one quality better: %s %s",
                "✦ Meisterhand – eine Güte besser: %s %s");
        text.add("forge_quality.kingdomsatwar.none", "Plain", "Schlicht");
        text.add("forge_quality.kingdomsatwar.solid", "Solid", "Solide");
        text.add("forge_quality.kingdomsatwar.fine", "Fine", "Fein");
        text.add("forge_quality.kingdomsatwar.master", "Masterwork", "Meisterhaft");
        text.add("forge_quality.kingdomsatwar.legendary", "Legendary", "Legendär");
        text.add("tooltip.kingdomsatwar.forge_quality", "Forge quality: %s %s", "Schmiedegüte: %s %s");
        text.add("gui.kingdomsatwar.forge.title", "Smithing", "Schmieden");
        text.add("gui.kingdomsatwar.forge.title_item", "Forging: %s", "Schmieden: %s");
        text.add("gui.kingdomsatwar.forge.hint", "Space or click: strike · Esc: stop", "Leertaste oder Klick: zuschlagen · Esc: aufhören");
        text.add("gui.kingdomsatwar.forge.warning", "The material is already in the fire: stop, and it is lost.",
                "Das Material liegt schon im Feuer: Wer aufhört, verliert es.");
        text.add("gui.kingdomsatwar.forge.perfect", "Perfect!", "Meisterhaft!");
        text.add("gui.kingdomsatwar.forge.good", "Good", "Gut");
        text.add("gui.kingdomsatwar.forge.miss", "Missed", "Daneben");
        text.add("gui.kingdomsatwar.forge.done", "Forged! Click to close.", "Geschmiedet! Klick zum Schließen.");
        text.add("gui.kingdomsatwar.forge.plain", "Plain – no forge quality. Click to close.", "Schlicht – keine Schmiedegüte. Klick zum Schließen.");
    }
}
