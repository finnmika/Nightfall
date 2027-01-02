package dev.nightfall.modules;

/** Drei Totems in einer Kombi: Schlag, Obsidian, Kristall, in der Luft mit der Axt nachsetzen, wieder Obsidian und Kristalle. */
public final class TripleTap extends TapCombo {
   public TripleTap() {
      super("Triple Tap", "Knackt dem Gegner drei Totems, immer in derselben Reihenfolge: ein Kristall, ein Schlag in der Luft, zwei Kristalle. Setzt Obsidian und Kristalle dorthin, wo er gleich ist.", true, 71);
   }
}
