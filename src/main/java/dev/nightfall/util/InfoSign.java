package dev.nightfall.util;

import dev.nightfall.gui.MenuTheme;
import java.util.List;
import net.minecraft.class_310;
import net.minecraft.class_332;
import org.joml.Matrix3x2fStack;

/** Kleines Schild ueber einem Ziel in der Welt: echte Items mit Text daneben, unten ein farbiger Streifen. */
public final class InfoSign {
   /** item leer: nur Text. */
   public record Part(String item, String text, int rgb) {
      public static Part of(String item, String text) {
         return new Part(item, text, 0xFFFFFF);
      }

      public static Part note(String text, int rgb) {
         return new Part("", text, rgb);
      }
   }

   private static final double[] POINT = new double[2];

   private InfoSign() {
   }

   /** icon: Kantenlaenge der Items. Gibt false zurueck, wenn der Punkt nicht im Bild ist. */
   public static boolean draw(class_332 ctx, double x, double y, double z, List<Part> parts, int accent, float scale, int icon) {
      class_310 mc = class_310.method_1551();
      if (parts.isEmpty() || !Projection.project(x, y, z, POINT)) return false;
      int width = 8 - 6, tall = icon + 5;
      for (Part part : parts) width += (part.item().isEmpty() ? 0 : icon + 3) + mc.field_1772.method_1727(part.text()) + 6;
      width += 4;
      Matrix3x2fStack m = ctx.method_51448();
      double pixel = Math.max(1, mc.method_22683().method_4495());
      m.pushMatrix();
      try {
         m.translate((float)(Math.round(POINT[0] * pixel) / pixel), (float)(Math.round(POINT[1] * pixel) / pixel));
         m.scale(scale, scale);
         float left = -width / 2.0F;
         Draw.rect(ctx, left + 1, -tall, left + width - 1, 0, 0xD012121A);
         Draw.rect(ctx, left, -tall + 1, left + 1, -1, 0xD012121A);
         Draw.rect(ctx, left + width - 1, -tall + 1, left + width, -1, 0xD012121A);
         Draw.rect(ctx, left + 2, -1.5, left + width - 2, 0, 0xFF000000 | accent);
         m.translate(left + 3, -tall + 2.0F);
         int at = 0;
         for (Part part : parts) {
            if (!part.item().isEmpty()) {
               MenuTheme.drawItem(ctx, part.item(), at, 0, icon);
               at += icon + 3;
            }
            ctx.method_51433(mc.field_1772, part.text(), at, (icon - 7) / 2, 0xFF000000 | part.rgb(), true);
            at += mc.field_1772.method_1727(part.text()) + 6;
         }
      } finally {
         m.popMatrix();
      }
      return true;
   }
}
