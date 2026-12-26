// Was tief im Fels liegt (es stört niemanden an der Oberfläche und hat sein eigenes Fach im Verzeichnis)
import { RULES } from "./generated/rules.js";

export const DEEP = new Set(Object.keys(RULES.depths));
