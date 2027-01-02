package dev.nightfall.gui;

import net.minecraft.class_310;
import net.minecraft.class_332;

/** Hintergrund von Startbildschirm, Weltauswahl und Optionen ausserhalb einer Welt: derselbe Block wie im Menue, nur dunkler. */
public final class OutsideBackground {
   private OutsideBackground() {
   }

   public static void draw(class_332 ctx, int width, int height) {
      // Waehrend Minecraft noch laedt, gibt es keine Bloecke zum Zeichnen.
      if (class_310.method_1551().method_18506() == null) {
         try {
            var gui = Ui.gui();
            gui.look().drawBackground(ctx, width, height, gui.decor(), gui.menuAnimation());
            ctx.method_25294(0, 0, width, height, 0x73000000);
            return;
         } catch (RuntimeException broken) {
            // Dann eben einfarbig.
         }
      }
      ctx.method_25296(0, 0, width, height, 0xFF0D0B0A, 0xFF1C1714);
   }
}
