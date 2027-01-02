package dev.nightfall.gui;

import dev.nightfall.module.ModuleManager;
import dev.nightfall.modules.GUITheme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_310;
import net.minecraft.class_332;

/** Zeichenhelfer fuer alle Fenster des Clients: Schrift, runde Flaechen, Schalter und Leisten. */
public final class Ui {
   /** Nur fuer den Spieltest: erfaehrt von jedem Text und wie stark er verkleinert werden musste. */
   public static java.util.function.BiConsumer<String, Float> probe;

   private Ui() {
   }

   static GUITheme gui() {
      return ModuleManager.get(GUITheme.class);
   }

   // ---------------------------------------------------------------- Farben

   static int mix(int a, int b, float amount) {
      int r = Math.round((a >> 16 & 255) * (1 - amount) + (b >> 16 & 255) * amount);
      int g = Math.round((a >> 8 & 255) * (1 - amount) + (b >> 8 & 255) * amount);
      int blue = Math.round((a & 255) * (1 - amount) + (b & 255) * amount);
      return 0xFF000000 | r << 16 | g << 8 | blue;
   }

   static int alpha(int rgb, int a) {
      return a << 24 | rgb & 0xFFFFFF;
   }

   /** Helligkeit von 0 bis 1, so wie das Auge sie sieht. */
   static double light(int rgb) {
      return (0.299 * (rgb >> 16 & 255) + 0.587 * (rgb >> 8 & 255) + 0.114 * (rgb & 255)) / 255.0;
   }

   /** Schwarze oder weisse Schrift, je nachdem, was man auf dieser Farbe besser liest. */
   static int onColor(int rgb) {
      return light(rgb) > 0.5 ? 0xFF140C08 : 0xFFFFFFFF;
   }

   /** Diese Schriftfarbe bekommt beim Zeichnen einen Rand. Gemerkt wird das in der Deckkraft, sehen kann man den Unterschied nicht. */
   static int edged(int color) {
      return 0xFE000000 | color & 0xFFFFFF;
   }

   static boolean isEdged(int color) {
      return color >>> 24 == 0xFE;
   }

   // ---------------------------------------------------------------- Schrift

   static int width(String value, float scale) {
      return (int)Math.ceil(MenuTheme.width(value, gui().menuFont()) * scale);
   }

   static void label(class_332 ctx, String value, float x, float y, float scale, int color) {
      label(ctx, value, x, y, scale, color, gui().textShadow());
   }

   static void label(class_332 ctx, String value, float x, float y, float scale, int color, boolean shadow) {
      if (value.isEmpty()) return;
      var matrices = ctx.method_51448();
      matrices.pushMatrix();
      try {
         matrices.translate(x, y);
         matrices.scale(scale, scale);
         var font = class_310.method_1551().field_1772;
         var text = MenuTheme.text(value, gui().menuFont());
         if (isEdged(color)) {
            int edge = light(color) > 0.5 ? 0xFF0E0A08 : 0xFFFFF8EA;
            for (int i = 0; i < 9; i++) {
               if (i == 4) continue;
               matrices.pushMatrix();
               matrices.translate((i % 3 - 1) * 0.8F, (i / 3 - 1) * 0.8F);
               ctx.method_51439(font, text, 0, 0, edge, false);
               matrices.popMatrix();
            }
            shadow = false;
         }
         ctx.method_51439(font, text, 0, 0, color, shadow);
      } finally {
         matrices.popMatrix();
      }
   }

   /** Bricht Text an Leerzeichen um. Ein einzelnes zu langes Wort bleibt ganz, es wird beim Zeichnen kleiner. */
   static List<String> wrap(String value, int room, float scale) {
      List<String> lines = new ArrayList<>();
      String line = "";
      for (String word : value.split(" ")) {
         String next = line.isEmpty() ? word : line + " " + word;
         if (!line.isEmpty() && width(next, scale) > room) {
            lines.add(line);
            line = word;
         } else {
            line = next;
         }
      }
      if (!line.isEmpty()) lines.add(line);
      return lines;
   }

   /** Groesse, mit der dieser Text in eine Zeile passt. */
   static float fitted(String value, int room, float scale) {
      int width = width(value, scale);
      return width <= room || width == 0 ? scale : scale * room / width;
   }

   /** Eine Zeile, notfalls etwas kleiner. Gekuerzt wird nie. align: 0 links, 1 Mitte, 2 rechts. */
   static void line(class_332 ctx, String value, int x, int centerY, int room, float scale, int color, int align) {
      if (room <= 2 || value.isEmpty()) return;
      float used = fitted(value, room, scale);
      if (probe != null) probe.accept(value, used / scale);
      int width = width(value, used);
      float at = align == 0 ? x : align == 1 ? x + (room - width) / 2.0F : x + room - width;
      label(ctx, value, at, centerY - 4.0F * used, used, color);
   }

   /** Text in einem Kasten: eine Zeile, und wenn er dafuer zu lang ist, mehrere. Immer ausgeschrieben. */
   static void block(class_332 ctx, String value, int x, int centerY, int room, int lines, float scale, int color, int align) {
      if (width(value, scale) <= room || lines < 2) {
         line(ctx, value, x, centerY, room, scale, color, align);
         return;
      }
      List<String> parts = wrap(value, room, scale);
      float used = scale;
      while (parts.size() > lines && used > scale * 0.55F) {
         used *= 0.94F;
         parts = wrap(value, room, used);
      }
      float step = 9.5F * used, y = centerY - step * (parts.size() - 1) / 2.0F;
      for (String part : parts) {
         line(ctx, part, x, Math.round(y), room, used, color, align);
         y += step;
      }
   }

   // ---------------------------------------------------------------- Flaechen

   private static int inset(int r, int row) {
      double dy = r - row - 0.5;
      return (int)Math.round(r - Math.sqrt(Math.max(0.0, r * r - dy * dy)));
   }

   /** Rechteck, dessen linke und rechte Ecken einzeln rund sein koennen. */
   static void sideBox(class_332 ctx, int x, int y, int w, int h, int radius, int color, boolean left, boolean right) {
      if (w <= 0 || h <= 0 || color >>> 24 == 0) return;
      int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
      ctx.method_25294(x, y + r, x + w, y + h - r, color);
      for (int row = 0; row < r; row++) {
         int inset = inset(r, row), x1 = x + (left ? inset : 0), x2 = x + w - (right ? inset : 0);
         ctx.method_25294(x1, y + row, x2, y + row + 1, color);
         ctx.method_25294(x1, y + h - 1 - row, x2, y + h - row, color);
      }
   }

   static void box(class_332 ctx, int x, int y, int w, int h, int radius, int color) {
      sideBox(ctx, x, y, w, h, radius, color, true, true);
   }

   static void fill(class_332 ctx, MenuTheme.Surface s, int x, int y, int w, int h, int radius) {
      fill(ctx, s, x, y, w, h, radius, true, true, 255);
   }

   /** Flaeche aus einer Farbe oder aus Bloecken. */
   static void fill(class_332 ctx, MenuTheme.Surface s, int x, int y, int w, int h, int radius, boolean left, boolean right, int alpha) {
      if (w <= 0 || h <= 0) return;
      if (s.block() == null || s.block().seeThrough()) sideBox(ctx, x, y, w, h, radius, alpha(s.color(), alpha), left, right);
      if (s.block() == null) return;
      int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2)), tint = alpha(s.tint(), alpha), size = 16;
      int lx = left ? r : 0, rx = right ? r : 0;
      s.block().tile(ctx, x + lx, y, w - lx - rx, h, x, y, size, tint);
      if (lx > 0) s.block().tile(ctx, x, y + r, lx, h - r * 2, x, y, size, tint);
      if (rx > 0) s.block().tile(ctx, x + w - rx, y + r, rx, h - r * 2, x, y, size, tint);
      for (int row = 0; row < r; row++) {
         int inset = inset(r, row);
         if (inset >= r) continue;
         if (left) {
            s.block().tile(ctx, x + inset, y + row, r - inset, 1, x, y, size, tint);
            s.block().tile(ctx, x + inset, y + h - 1 - row, r - inset, 1, x, y, size, tint);
         }
         if (right) {
            s.block().tile(ctx, x + w - r, y + row, r - inset, 1, x, y, size, tint);
            s.block().tile(ctx, x + w - r, y + h - 1 - row, r - inset, 1, x, y, size, tint);
         }
      }
   }

   static void toggle(class_332 ctx, MenuTheme look, int x, int centerY, boolean on, int radius) {
      int r = Math.min(5, radius), track = on ? look.accent() : look.field.solid();
      box(ctx, x, centerY - 5, 19, 11, r, track);
      box(ctx, on ? x + 10 : x + 2, centerY - 3, 7, 7, Math.min(3, radius), on ? onColor(track) : look.field.ink());
   }

   static void scrollBar(class_332 ctx, int x, int y, int h, int content, int scroll, int color) {
      if (content <= h) return;
      int thumb = Math.max(14, h * h / content);
      int top = y + (h - thumb) * scroll / Math.max(1, content - h);
      box(ctx, x, top, 2, thumb, 1, color);
   }
}
