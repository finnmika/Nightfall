package dev.nightfall.modules;

/** Knockback-Schlag, Obsidian neben den Gegner, dann zwei Kristalle. */
public final class DTap extends TapCombo {
   public DTap() {
      super("D-Tap", "Schlägt den Gegner hoch, setzt Obsidian an die beste freie Stelle und zündet zwei Kristalle. Alles wird wirklich angeschaut.", "Beste Stelle", "Niedrig",
         Step.HIT, Step.OBSIDIAN, Step.CRYSTAL, Step.CRYSTAL);
   }
}
