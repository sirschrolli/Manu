"""Alle Blöcke der Java-Mod: Verhalten (bp/blocks), Aussehen (rp/models, Bilder), Klänge, Namen, Kreativ-Inventar."""
from .blockstates import bedrock_state, layout  # noqa: F401  (auch für andere Themen: bedrock_state(ctx, name, {java-Eigenschaften}))


def run(ctx):
    ctx.report(f"{sum(layout(ctx, name).count for name in ctx.blocks)} Zustände")
