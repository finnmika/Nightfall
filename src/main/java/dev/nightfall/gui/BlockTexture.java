package dev.nightfall.gui;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.class_1011;
import net.minecraft.class_1058;
import net.minecraft.class_1087;
import net.minecraft.class_10799;
import net.minecraft.class_10889;
import net.minecraft.class_2248;
import net.minecraft.class_2350;
import net.minecraft.class_2680;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_5819;
import net.minecraft.class_777;
import net.minecraft.class_7923;

/**
 * Das Bild eines beliebigen Blocks, direkt aus dem installierten Minecraft. So kann jede Flaeche im Menue aus jedem Block
 * sein, auch aus bewegten wie Lava oder Prismarin und mit dem Texturenpaket des Spielers.
 */
public final class BlockTexture {
   /** Ein Bild im Block-Atlas. tint: Farbe fuer graue Texturen wie Gras und Laub. */
   private record Layer(class_2960 atlas, float u, float v, int w, int h, int atlasW, int atlasH, int tint) {
   }

   private static final Map<String, BlockTexture> CACHE = new HashMap<>();
   private final List<Layer> layers = new ArrayList<>();
   /** Durchschnittsfarbe, damit Schrift darauf lesbar bleibt. */
   private int average = 0xFF808080;
   private double contrast;
   /** Laesst der Block etwas durch, zum Beispiel Glas oder Blumen? */
   private boolean seeThrough;

   private BlockTexture() {
   }

   /** Nach einem Wechsel des Texturenpakets stimmen die alten Bilder nicht mehr. */
   public static void forget() {
      CACHE.clear();
   }

   /** top: Oberseite statt Vorderseite. null, wenn es den Block nicht gibt. */
   public static BlockTexture of(String id, boolean top) {
      if (id == null || id.isBlank()) return null;
      return CACHE.computeIfAbsent(id + (top ? "^" : ""), key -> load(id, top));
   }

   /** Wie unruhig das Muster ist, 0 bis 1. Auf TNT oder Glas braucht Schrift einen Rand. */
   public double contrast() {
      return this.contrast;
   }

   public int average() {
      return this.average;
   }

   public boolean seeThrough() {
      return this.seeThrough;
   }

   private static class_2960 key(String id) {
      return class_2960.method_12829(id.indexOf(':') < 0 ? "minecraft:" + id : id);
   }

   static class_2248 block(String id) {
      // Gibt es den Block nicht, liefert Minecraft hier Luft.
      class_2960 key = key(id);
      return (class_2248)class_7923.field_41175.method_63535(key == null ? class_2960.method_60656("air") : key);
   }

   private static BlockTexture load(String id, boolean top) {
      BlockTexture out = new BlockTexture();
      class_2248 block = block(id);
      class_310 mc = class_310.method_1551();
      class_2680 state = block.method_9564();
      if (state.method_26215()) return out;
      try {
         class_1087 model = mc.method_1541().method_3349(state);
         class_2350[] order = top ? new class_2350[]{class_2350.field_11036, class_2350.field_11043} : new class_2350[]{class_2350.field_11043, class_2350.field_11035, class_2350.field_11036};
         for (class_2350 side : order) {
            for (class_10889 part : (List<class_10889>)model.method_68512(class_5819.method_43049(42L))) {
               for (class_777 quad : part.method_68509(side)) out.add(quad.comp_3724(), quad.comp_3722() < 0 ? 0xFFFFFFFF : 0xFF000000 | mc.method_1505().method_1697(state, null, null, quad.comp_3722()));
            }
            if (!out.layers.isEmpty()) break;
         }
         if (out.layers.isEmpty()) {
            // Blumen, Fackeln und Truhen haben keine volle Seite.
            for (class_10889 part : (List<class_10889>)model.method_68512(class_5819.method_43049(42L))) {
               for (class_777 quad : part.method_68509(null)) {
                  if (out.layers.isEmpty()) out.add(quad.comp_3724(), quad.comp_3722() < 0 ? 0xFFFFFFFF : 0xFF000000 | mc.method_1505().method_1697(state, null, null, quad.comp_3722()));
               }
            }
         }
         if (out.layers.isEmpty()) out.add(model.method_68511(), 0xFFFFFFFF);
         out.measure(mc);
      } catch (RuntimeException | java.io.IOException broken) {
         out.layers.clear();
      }
      return out;
   }

   private final List<class_2960> files = new ArrayList<>();

   private void add(class_1058 sprite, int tint) {
      if (sprite == null || this.layers.size() >= 3) return;
      float wide = sprite.method_4577() - sprite.method_4594(), high = sprite.method_4575() - sprite.method_4593();
      if (wide <= 0.0F || high <= 0.0F) return;
      int w = sprite.method_45851().method_45807(), h = sprite.method_45851().method_45815();
      int atlasW = Math.round(w / wide), atlasH = Math.round(h / high);
      this.layers.add(new Layer(sprite.method_45852(), Math.round(sprite.method_4594() * atlasW), Math.round(sprite.method_4593() * atlasH), w, h, atlasW, atlasH, tint));
      this.files.add(sprite.method_45851().method_45816());
   }

   private void measure(class_310 mc) throws java.io.IOException {
      double red = 0.0, green = 0.0, blue = 0.0, solid = 0.0, all = 0.0, lights = 0.0, squares = 0.0;
      for (int i = 0; i < this.files.size(); i++) {
         class_2960 file = this.files.get(i);
         var found = mc.method_1478().method_14486(class_2960.method_60655(file.method_12836(), "textures/" + file.method_12832() + ".png"));
         if (found.isEmpty()) continue;
         int tint = this.layers.get(i).tint;
         try (InputStream in = found.get().method_14482(); class_1011 image = class_1011.method_4309(in)) {
            int size = Math.min(image.method_4307(), image.method_4323());
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
               int c = image.method_61940(x, y);
               double a = (c >>> 24) / 255.0;
               if (i > 0 && a < 0.5) continue;
               if (i == 0) {
                  double light = Ui.light(multiply(c, tint));
                  all++;
                  solid += a;
                  lights += a * light;
                  squares += a * light * light;
               }
               red += a * (c >> 16 & 255) * (tint >> 16 & 255) / 255.0;
               green += a * (c >> 8 & 255) * (tint >> 8 & 255) / 255.0;
               blue += a * (c & 255) * (tint & 255) / 255.0;
            }
         }
         if (i == 0) this.seeThrough = all > 0.0 && solid / all < 0.98;
      }
      double weight = Math.max(1.0, solid);
      this.contrast = Math.sqrt(Math.max(0.0, squares / weight - lights / weight * lights / weight));
      this.average = 0xFF000000 | clamp(red / weight) << 16 | clamp(green / weight) << 8 | clamp(blue / weight);
   }

   private static int clamp(double v) {
      return (int)Math.max(0.0, Math.min(255.0, v));
   }

   static int multiply(int a, int b) {
      return (a >>> 24) * (b >>> 24) / 255 << 24 | (a >> 16 & 255) * (b >> 16 & 255) / 255 << 16 | (a >> 8 & 255) * (b >> 8 & 255) / 255 << 8 | (a & 255) * (b & 255) / 255;
   }

   /** Fuellt eine Flaeche mit Bloecken. origin: wo das Muster anfaengt, size: Groesse eines Blocks. */
   public void tile(class_332 ctx, int x, int y, int w, int h, int originX, int originY, int size, int tint) {
      if (w <= 0 || h <= 0) return;
      for (Layer layer : this.layers) {
         int color = multiply(layer.tint, tint);
         for (int py = y; py < y + h; ) {
            int offsetY = Math.floorMod(py - originY, size);
            int partH = Math.min(size - offsetY, y + h - py);
            for (int px = x; px < x + w; ) {
               int offsetX = Math.floorMod(px - originX, size);
               int partW = Math.min(size - offsetX, x + w - px);
               ctx.method_25293(class_10799.field_56883, layer.atlas, px, py, layer.u + offsetX * (float)layer.w / size, layer.v + offsetY * (float)layer.h / size,
                  partW, partH, Math.max(1, Math.round(partW * (float)layer.w / size)), Math.max(1, Math.round(partH * (float)layer.h / size)), layer.atlasW, layer.atlasH, color);
               px += partW;
            }
            py += partH;
         }
      }
   }

   /** Ein einzelnes Bild des Blocks. */
   public void draw(class_332 ctx, int x, int y, int size) {
      this.tile(ctx, x, y, size, size, x, y, size, 0xFFFFFFFF);
   }
}
