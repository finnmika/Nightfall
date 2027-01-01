package dev.nightfall.modules;

/** Wie D-Tap, dazwischen wird der Gegner in der Luft noch einmal getroffen. */
public final class TripleTap extends TapCombo {
   public TripleTap() {
      super("Triple-Tap", "Schlag, Obsidian und Kristall, dann den Gegner in der Luft noch einmal treffen, wieder Obsidian und zwei Kristalle.", "Rechts vom Gegner", "Mittel",
         Step.HIT, Step.OBSIDIAN, Step.CRYSTAL, Step.HIT, Step.OBSIDIAN, Step.CRYSTAL, Step.CRYSTAL);
   }
}
