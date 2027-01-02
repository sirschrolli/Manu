// Stapelbare Gegenstände können sich nichts merken – was sie unterscheidet (Güte, Sterne, Fischart, Rezept), steht als Übersetzungsschlüssel in
// ihrer Beschreibung. Hier liest man ihn wieder heraus.

function* keys(part) {
  if (part === null || typeof part !== "object") return;
  if (part.translate) {
    const args = Array.isArray(part.with) ? part.with : part.with?.rawtext?.map(arg => arg.text ?? arg.translate) ?? [];
    yield { key: part.translate, args };
    for (const arg of part.with?.rawtext ?? []) yield* keys(arg);
  }
  for (const piece of part.rawtext ?? []) yield* keys(piece);
}

/** Der erste Schlüssel in der Beschreibung, auf den `pattern` passt: { found (Treffer), args } – oder `undefined`. */
export function mark(stack, pattern) {
  for (const line of stack?.getRawLore() ?? []) {
    for (const { key, args } of keys(line)) {
      const found = pattern.exec(key);
      if (found) return { found, args };
    }
  }
  return undefined;
}
