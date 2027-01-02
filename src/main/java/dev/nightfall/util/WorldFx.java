package dev.nightfall.util;

import dev.nightfall.Nightfall;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.class_12249;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_4184;
import net.minecraft.class_4588;
import net.minecraft.class_4597;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Gemeinsames Zeichenwerkzeug fuer Effekte in der Welt. Alle Koordinaten sind Weltkoordinaten; gerechnet wird
 * relativ zur Kamera, damit auch weit weg vom Ursprung nichts zittert.
 */
public final class WorldFx {
   private final class_4588 out;
   private final Matrix4f matrix;
   public final boolean seeThrough;
   public final double camX;
   public final double camY;
   public final double camZ;
   /** Rechts und oben aus Sicht der Kamera. */
   public final Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F);
   public final Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F);

   private WorldFx(class_4588 out, Matrix4f matrix, class_243 camera, Quaternionf rotation, boolean seeThrough) {
      this.out = out;
      this.seeThrough = seeThrough;
      this.matrix = matrix;
      this.camX = camera.field_1352;
      this.camY = camera.field_1351;
      this.camZ = camera.field_1350;
      rotation.transform(this.right);
      rotation.transform(this.up);
   }

   /** Liefert null, wenn gerade nichts gezeichnet werden kann. Nach anderen Render-Layern neu anfordern. */
   public static WorldFx begin(WorldRenderContext context) {
      return begin(context, false);
   }

   /** seeThrough zeichnet durch Waende hindurch sichtbar. */
   public static WorldFx begin(WorldRenderContext context, boolean seeThrough) {
      class_310 mc = class_310.method_1551();
      if (mc.field_1687 == null || mc.field_1724 == null || context.matrices() == null || context.consumers() == null) return null;
      class_4184 camera = mc.field_1773.method_19418();
      if (camera == null || !camera.method_19332()) return null;
      return new WorldFx(context.consumers().method_73477(seeThrough ? class_12249.method_76001() : class_12249.method_76019()),
         context.matrices().method_23760().method_23761(), camera.method_71156(), new Quaternionf(camera.method_23767()), seeThrough);
   }

   /** Meldet einen Zeichner an. Ein Fehler darin setzt nur diesen Zeichner kurz aus und laesst das Spiel weiterlaufen. */
   public static void register(String name, Consumer<WorldRenderContext> renderer) {
      WorldRenderEvents.AFTER_ENTITIES.register(guarded(name, renderer)::accept);
   }

   /** Wie register, aber vor allen Entities und sofort gezeichnet: fuer den Himmel, der hinter allem liegen muss. */
   public static void registerBackground(String name, Consumer<WorldRenderContext> renderer) {
      Consumer<WorldRenderContext> safe = guarded(name, renderer);
      WorldRenderEvents.BEFORE_ENTITIES.register(context -> {
         safe.accept(context);
         if (context.consumers() instanceof class_4597.class_4598 immediate) immediate.method_22994(class_12249.method_76019());
      });
   }

   private static Consumer<WorldRenderContext> guarded(String name, Consumer<WorldRenderContext> renderer) {
      long[] pausedUntil = new long[1];
      int[] failures = new int[1];
      return context -> {
         if (System.nanoTime() < pausedUntil[0]) return;
         try {
            renderer.accept(context);
         } catch (Throwable error) {
            // Kurz aussetzen und danach weitermachen; erst bei staendigen Fehlern laenger pausieren.
            pausedUntil[0] = System.nanoTime() + (++failures[0] < 10 ? 1_000_000_000L : 60_000_000_000L);
            if (failures[0] > 3 && failures[0] % 10 != 0) return;
            Nightfall.LOGGER.error("Zeichenfehler in {}", name, error);
            NotificationCenter.push(name, Lang.t("Zeichenfehler, bitte latest.log schicken"));
         }
      };
   }

   public static int argb(int rgb, double alpha) {
      return (int)Math.max(0, Math.min(255, Math.round(alpha * 255.0))) << 24 | rgb & 0xFFFFFF;
   }

   public static int fade(int argb, double factor) {
      return argb(argb, (argb >>> 24) / 255.0 * factor);
   }

   /** Ecke mit Koordinaten relativ zur Kamera. */
   private void put(double x, double y, double z, int argb) {
      class_4588 vertex = this.out.method_22918(this.matrix, (float)x, (float)y, (float)z)
         .method_22915((argb >> 16 & 255) / 255.0F, (argb >> 8 & 255) / 255.0F, (argb & 255) / 255.0F, (argb >>> 24) / 255.0F);
      if (this.seeThrough) vertex.method_60803(15728880);
   }

   /** Viereck in Weltkoordinaten, jede Ecke mit eigener Farbe. Reihenfolge gegen den Uhrzeigersinn aus Sicht des Betrachters. */
   public void quad(double x0, double y0, double z0, int c0, double x1, double y1, double z1, int c1,
         double x2, double y2, double z2, int c2, double x3, double y3, double z3, int c3) {
      this.put(x0 - this.camX, y0 - this.camY, z0 - this.camZ, c0);
      this.put(x1 - this.camX, y1 - this.camY, z1 - this.camZ, c1);
      this.put(x2 - this.camX, y2 - this.camY, z2 - this.camZ, c2);
      this.put(x3 - this.camX, y3 - this.camY, z3 - this.camZ, c3);
   }

   /** Viereck relativ zur Kamera, fuer den Himmel. */
   public void skyQuad(double[] a, int ca, double[] b, int cb, double[] c, int cc, double[] d, int cd, double radius) {
      this.put(a[0] * radius, a[1] * radius, a[2] * radius, ca);
      this.put(b[0] * radius, b[1] * radius, b[2] * radius, cb);
      this.put(c[0] * radius, c[1] * radius, c[2] * radius, cc);
      this.put(d[0] * radius, d[1] * radius, d[2] * radius, cd);
   }

   /** Waagerechte Flaeche, von oben sichtbar. */
   public void floor(double x0, double z0, double x1, double z1, double y, int c00, int c10, int c11, int c01) {
      this.quad(x0, y, z0, c00, x0, y, z1, c01, x1, y, z1, c11, x1, y, z0, c10);
   }

   /** Senkrechte Wand, von beiden Seiten sichtbar. */
   public void wall(double x0, double z0, double x1, double z1, double y0, double y1, int bottom, int top) {
      this.quad(x0, y0, z0, bottom, x1, y0, z1, bottom, x1, y1, z1, top, x0, y1, z0, top);
      this.quad(x1, y0, z1, bottom, x0, y0, z0, bottom, x0, y1, z0, top, x1, y1, z1, top);
   }

   /** Linie als schmales Band, das immer zur Kamera zeigt. width in Bloecken. */
   public void line(double x0, double y0, double z0, double x1, double y1, double z1, double width, int c0, int c1) {
      double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
      double mx = (x0 + x1) * 0.5 - this.camX, my = (y0 + y1) * 0.5 - this.camY, mz = (z0 + z1) * 0.5 - this.camZ;
      double sx = dy * mz - dz * my, sy = dz * mx - dx * mz, sz = dx * my - dy * mx;
      double length = Math.sqrt(sx * sx + sy * sy + sz * sz);
      if (length < 1.0E-9) return;
      double k = width * 0.5 / length;
      sx *= k; sy *= k; sz *= k;
      // Vorderseite zur Kamera, die Rueckseite zeichnet Minecraft nicht.
      this.quad(x1 - sx, y1 - sy, z1 - sz, c1, x1 + sx, y1 + sy, z1 + sz, c1, x0 + sx, y0 + sy, z0 + sz, c0, x0 - sx, y0 - sy, z0 - sz, c0);
   }

   /** Linie mit gleichbleibender Dicke auf dem Bildschirm, wie bei normalen Minecraft-Umrissen. */
   public void screenLine(double x0, double y0, double z0, double x1, double y1, double z1, double thickness, int color) {
      double mx = (x0 + x1) * 0.5 - this.camX, my = (y0 + y1) * 0.5 - this.camY, mz = (z0 + z1) * 0.5 - this.camZ;
      double distance = Math.sqrt(mx * mx + my * my + mz * mz);
      this.line(x0, y0, z0, x1, y1, z1, Math.max(0.0015, distance * 0.0022 * thickness), color, color);
   }

   /** Zwoelf Kanten einer Box. */
   public void box(class_238 b, double thickness, int color) {
      double[] x = {b.field_1323, b.field_1320}, y = {b.field_1322, b.field_1325}, z = {b.field_1321, b.field_1324};
      for (int i = 0; i < 2; i++) {
         for (int j = 0; j < 2; j++) {
            this.screenLine(x[0], y[i], z[j], x[1], y[i], z[j], thickness, color);
            this.screenLine(x[i], y[0], z[j], x[i], y[1], z[j], thickness, color);
            this.screenLine(x[i], y[j], z[0], x[i], y[j], z[1], thickness, color);
         }
      }
   }

   /** Ecke eines Billboards: u nach rechts, v nach oben, gedreht um cos/sin. */
   private void corner(double x, double y, double z, double u, double v, double cos, double sin, int color) {
      double ru = u * cos - v * sin, rv = u * sin + v * cos;
      this.put(x + this.right.x * ru + this.up.x * rv, y + this.right.y * ru + this.up.y * rv, z + this.right.z * ru + this.up.z * rv, color);
   }

   /** Flaches Viereck, das zur Kamera zeigt. uv sind vier Ecken gegen den Uhrzeigersinn. */
   public void billboard(double x, double y, double z, double cos, double sin, double scale,
         double u0, double v0, int c0, double u1, double v1, int c1, double u2, double v2, int c2, double u3, double v3, int c3) {
      x -= this.camX; y -= this.camY; z -= this.camZ;
      this.corner(x, y, z, u0 * scale, v0 * scale, cos, sin, c0);
      this.corner(x, y, z, u1 * scale, v1 * scale, cos, sin, c1);
      this.corner(x, y, z, u2 * scale, v2 * scale, cos, sin, c2);
      this.corner(x, y, z, u3 * scale, v3 * scale, cos, sin, c3);
   }

   /** Weicher Lichtpunkt: in der Mitte hell, zum Rand durchsichtig. */
   public void glow(double x, double y, double z, double radius, int color) {
      int edge = color & 0xFFFFFF;
      double step = Math.PI / 4.0;
      for (int i = 0; i < 4; i++) {
         double a = i * 2 * step;
         this.billboard(x, y, z, 1.0, 0.0, radius, 0.0, 0.0, color,
            Math.cos(a), Math.sin(a), edge, Math.cos(a + step), Math.sin(a + step), edge,
            Math.cos(a + 2 * step), Math.sin(a + 2 * step), edge);
      }
   }
}
