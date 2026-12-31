package dev.nightfall.modules;

/** Knockback-Schlag, Obsidian hinter den Gegner, dann zwei Kristalle. */
public final class DTap extends TapCombo {
   public DTap() {
      super("D-Tap", "Schlägt den Gegner hoch, setzt Obsidian hinter ihn und zündet zwei Kristalle. Alles wird wirklich angeschaut.", 10.0,
         Step.HIT, Step.OBSIDIAN, Step.CRYSTAL, Step.CRYSTAL);
   }
}
