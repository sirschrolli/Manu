// Texte: Der Server kennt die Sprache der Spieler nicht, darum geht alles als Schlüssel hinaus, und jedes Spiel übersetzt selbst.

/** Ein übersetzter Text; Argumente dürfen Texte, Zahlen oder wieder übersetzte Texte sein. */
export function t(key, ...args) {
  if (!args.length) return { translate: key };
  return { translate: key, with: { rawtext: args.map(raw) } };
}

export function raw(value) {
  return value !== null && typeof value === "object" ? value : { text: String(value) };
}

/** Mehrere Stücke hintereinander. */
export const join = (...parts) => ({ rawtext: parts.map(raw) });

export const lines = (...parts) => join(...parts.flatMap((part, i) => (i ? ["\n", part] : [part])));

export const tell = (player, ...parts) => player.sendMessage(join(...parts));

export const actionbar = (player, ...parts) => player.onScreenDisplay.setActionBar(join(...parts));

/** Große Schrift in der Bildmitte, darunter eine kleinere Zeile. Zeiten in Ticks. */
export function title(player, main, sub, { fadeIn = 10, stay = 60, fadeOut = 20 } = {}) {
  player.onScreenDisplay.setTitle(join(main), { subtitle: sub === undefined ? undefined : join(sub), fadeInDuration: fadeIn, stayDuration: stay, fadeOutDuration: fadeOut });
}

/** Name eines Gegenstands oder Blocks der Mod. */
export const itemName = id => t(`item.${id}`);
export const entityName = id => t(`entity.${id}.name`);
