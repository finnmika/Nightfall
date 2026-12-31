package dev.nightfall.modules;

/** Knockback-Schlag, Obsidian neben den Gegner, dann zwei Kristalle. */
public final class DTap extends TapCombo {
   public DTap() {
      super("D-Tap", "Schlägt den Gegner hoch, setzt Obsidian rechts neben ihn und zündet zwei Kristalle. Alles wird wirklich angeschaut.", 10.0,
         Step.HIT, Step.OBSIDIAN, Step.CRYSTAL, Step.CRYSTAL);
   }
}
