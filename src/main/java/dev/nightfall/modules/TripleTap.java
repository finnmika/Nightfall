package dev.nightfall.modules;

/** Drei Totems in einer Kombi: Schlag, Obsidian, Kristall, in der Luft mit der Axt nachsetzen, wieder Obsidian und Kristalle. */
public final class TripleTap extends TapCombo {
   public TripleTap() {
      super("Triple-Tap", "Knackt dem Gegner drei Totems hintereinander. Die Kombi denkt jeden Tick neu: Sie schlägt ihn hoch, setzt Obsidian und Kristalle dorthin, wo er gleich ist, und zündet erst, wenn es richtig sitzt und dir nichts passiert.", true, 71);
   }
}
