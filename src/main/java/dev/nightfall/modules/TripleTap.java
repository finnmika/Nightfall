package dev.nightfall.modules;

/** Wie D-Tap, dazwischen wird der Gegner in der Luft noch einmal getroffen, mit der Axt. */
public final class TripleTap extends TapCombo {
   public TripleTap() {
      super("Triple-Tap", "Schlag, Obsidian und Kristall, dann den Gegner in der Luft mit der Axt treffen, wieder Obsidian und zwei Kristalle.", "Rechts vom Gegner", "Hoch",
         Step.HIT, Step.OBSIDIAN, Step.CRYSTAL, Step.HIT, Step.OBSIDIAN, Step.CRYSTAL, Step.CRYSTAL);
   }
}
