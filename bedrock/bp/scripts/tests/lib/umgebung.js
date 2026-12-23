// Für Proben: Was steht rund um jemanden, der nicht weiterkommt? Zwei Lagen (Füße, Kopf) von oben gesehen, dazu wer neben ihm steht.
const short = id => id.replace(/^.*:/, "");

/** „Füße: grass . fence / … | Kopf: … | daneben: citizen 0.7“ */
export function around(entity, r = 2) {
  const { dimension, location: p } = entity, x0 = Math.floor(p.x), y0 = Math.floor(p.y + 0.01), z0 = Math.floor(p.z);
  const layer = y => Array.from({ length: 2 * r + 1 }, (_, i) => Array.from({ length: 2 * r + 1 }, (__, k) => {
    const block = dimension.getBlock({ x: x0 + k - r, y, z: z0 + i - r }), name = !block ? "?" : block.isAir ? "." : short(block.typeId);
    return i === r && k === r ? `[${name}]` : name;
  }).join(" ")).join(" / ");
  const near = dimension.getEntities({ location: p, maxDistance: 1.6 }).filter(e => e.id !== entity.id).map(e => `${short(e.typeId)} ${(e.location.x - p.x).toFixed(1)} ${(e.location.y - p.y).toFixed(1)} ${(e.location.z - p.z).toFixed(1)}`);
  return `Boden: ${layer(y0 - 1)} | Füße: ${layer(y0)} | Kopf: ${layer(y0 + 1)}${near.length ? ` | daneben: ${near.join(", ")}` : ""}`;
}
