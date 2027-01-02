package dev.nightfall.render;

import dev.nightfall.Nightfall;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.modules.SkyVisuals;
import dev.nightfall.util.Lang;
import dev.nightfall.util.NotificationCenter;
import dev.nightfall.util.Storage;
import dev.nightfall.util.Theme;
import dev.nightfall.util.WorldFx;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.class_310;

/**
 * Zeichnet den Himmel als grosse Kuppel hinter dem sichtbaren Gelaende. Die Farben der Kuppel werden nur bei
 * geaenderten Einstellungen berechnet; pro Bild bewegen sich Drehung, Sterne, Aurora und Sternschnuppen.
 */
public final class SkyVisualRenderer {
   private static final double LOWEST = -0.45;
   private static final int MAX_STARS = 3000;
   private static final double[][] STARS = new double[MAX_STARS][];
   private static String signature = "";
   private static int columns;
   private static int rows;
   private static double[][][] points;
   private static int[][] colors;
   private static final Meteor[] METEORS = new Meteor[6];
   private static long lastFrame;

   static {
      Random random = new Random(20260101L);
      for (int i = 0; i < MAX_STARS; i++) {
         double y = random.nextDouble() * 1.25 - 0.25;
         double a = random.nextDouble() * Math.PI * 2.0;
         double r = Math.sqrt(Math.max(0.0, 1.0 - y * y));
         double power = Math.pow(random.nextDouble(), 5.0);
         int tint = switch (random.nextInt(6)) {
            case 0 -> 0xFFD9B0;
            case 1 -> 0xB9CCFF;
            case 2 -> 0xFFC4E4;
            default -> 0xFFFFFF;
         };
         STARS[i] = new double[]{Math.cos(a) * r, y, Math.sin(a) * r, 0.0011 + power * 0.0042, random.nextDouble() * 6.28, tint, power};
      }
   }

   private static final class Meteor {
      double[] from, direction;
      double age, life;
   }

   private SkyVisualRenderer() {
   }

   public static void register() {
      WorldFx.registerBackground("Custom Sky", SkyVisualRenderer::render);
   }

   public static void invalidate() {
      signature = "";
   }

   private static void render(WorldRenderContext context) {
      SkyVisuals sky;
      try {
         sky = ModuleManager.get(SkyVisuals.class);
      } catch (Throwable ignored) {
         return;
      }
      if (!sky.isEnabled()) return;
      WorldFx fx = WorldFx.begin(context);
      if (fx == null) return;

      String wanted = sky.signature();
      if (!wanted.equals(signature)) {
         build(sky);
         signature = wanted;
      }

      long now = System.nanoTime();
      double time = now / 1.0E9 % 100000.0;
      double dt = Math.min(0.1, Math.max(0.0, (now - lastFrame) / 1.0E9));
      lastFrame = now;
      // Hinter dem letzten geladenen Chunk, aber vor der hinteren Sichtgrenze.
      double radius = Math.max(4, class_310.method_1551().field_1690.method_42503().method_41753()) * 16.0 * 2.2;
      double angle = time * 0.004 * sky.rotation.get();
      double alpha = sky.opacity.get();
      SkyVisuals.Look look = sky.look();
      String body = sky.body.is("Vom Stil") ? look.body() : sky.body.get();

      drawDome(fx, sky, radius, angle, alpha);
      if (body.equals("Galaxie")) drawGalaxy(fx, look, radius * 0.985, angle, alpha, sky.bodySize.get());
      drawStars(fx, sky, look, radius * 0.97, angle, time, alpha);
      if (!body.equals("Keiner") && !body.equals("Galaxie")) drawBody(fx, sky, look, body, radius * 0.94, time, alpha);
      double aurora = (look.aurora() > 0.0 ? look.aurora() : 0.0) * sky.aurora.get();
      if (aurora > 0.01) drawAurora(fx, look, radius * 0.9, time, alpha * Math.min(2.0, aurora));
      drawMeteors(fx, sky, radius * 0.96, dt, alpha);
      if (sky.style.is("Synthwave")) drawGrid(fx, radius * 0.92, time, alpha);
   }

   // ---------------------------------------------------------------- Kuppel

   private static void build(SkyVisuals sky) {
      columns = sky.columns();
      rows = columns * 3 / 8;
      points = new double[rows + 1][columns + 1][];
      colors = new int[rows + 1][columns + 1];
      SkyVisuals.Look look = sky.look();
      BufferedImage image = sky.style.is(SkyVisuals.IMAGE) ? loadImage(sky.image.get()) : null;
      double strength = look.clouds() * sky.clouds.get();
      double scale = 2.4 / sky.cloudSize.get();
      double light = sky.brightness.get();
      for (int row = 0; row <= rows; row++) {
         double lowest = Math.asin(LOWEST);
         double y = row == rows ? 1.0 : Math.sin(lowest + (Math.PI / 2.0 - lowest) * row / rows);
         double ring = Math.sqrt(Math.max(0.0, 1.0 - y * y));
         for (int column = 0; column <= columns; column++) {
            double a = Math.PI * 2.0 * (column % columns) / columns;
            double x = Math.cos(a) * ring, z = Math.sin(a) * ring;
            points[row][column] = new double[]{x, y, z};
            colors[row][column] = brighten(image != null ? sample(image, x, y, z) : color(look, x, y, z, strength, scale), light);
         }
      }
   }

   private static int color(SkyVisuals.Look look, double x, double y, double z, double strength, double scale) {
      int base;
      if (y < 0.0) base = Theme.lerp(look.horizon(), look.ground(), (float)Math.min(1.0, -y * 5.0));
      else if (y < 0.32) base = Theme.lerp(look.horizon(), look.middle(), (float)smooth(y / 0.32));
      else base = Theme.lerp(look.middle(), look.top(), (float)smooth((y - 0.32) / 0.68));
      if (strength <= 0.0) return base;
      double warpX = fbm(x * scale + 7.1, y * scale, z * scale, 3), warpZ = fbm(x * scale, y * scale + 3.7, z * scale + 9.2, 3);
      double n = fbm(x * scale + warpX * 1.6, y * scale * 1.3, z * scale + warpZ * 1.6, 5);
      double detail = fbm(x * scale * 3.0 + warpZ, y * scale * 3.0, z * scale * 3.0 + warpX, 4);
      double amount = Math.max(0.0, n - 0.42) * 2.4 * (0.5 + detail) * strength * (y < 0.0 ? Math.max(0.0, 1.0 + y * 4.0) : 1.0);
      int cloud = Theme.lerp(look.cloud1(), look.cloud2(), (float)Math.max(0.0, Math.min(1.0, warpX * 1.8 - 0.4)));
      int mixed = Theme.lerp(base, cloud, (float)Math.min(0.85, amount));
      // Helle Kerne, wo der Nebel am dichtesten ist.
      return Theme.lerp(mixed, 0xFFFFFF, (float)Math.min(0.4, Math.max(0.0, amount - 0.75) * 0.6));
   }

   private static double smooth(double t) {
      t = Math.max(0.0, Math.min(1.0, t));
      return t * t * (3.0 - 2.0 * t);
   }

   private static int brighten(int rgb, double factor) {
      int r = (int)Math.min(255, (rgb >> 16 & 255) * factor), g = (int)Math.min(255, (rgb >> 8 & 255) * factor), b = (int)Math.min(255, (rgb & 255) * factor);
      return r << 16 | g << 8 | b;
   }

   private static double hash(int x, int y, int z) {
      int h = x * 374761393 + y * 668265263 + z * 1274126177;
      h = (h ^ h >>> 13) * 1274126177;
      return ((h ^ h >>> 16) & 0x7FFFFFFF) / (double)0x7FFFFFFF;
   }

   private static double noise(double x, double y, double z) {
      int ix = (int)Math.floor(x), iy = (int)Math.floor(y), iz = (int)Math.floor(z);
      double fx = smooth(x - ix), fy = smooth(y - iy), fz = smooth(z - iz);
      double value = 0.0;
      for (int i = 0; i < 8; i++) {
         int dx = i & 1, dy = i >> 1 & 1, dz = i >> 2;
         value += hash(ix + dx, iy + dy, iz + dz) * (dx == 1 ? fx : 1 - fx) * (dy == 1 ? fy : 1 - fy) * (dz == 1 ? fz : 1 - fz);
      }
      return value;
   }

   private static double fbm(double x, double y, double z, int octaves) {
      double sum = 0.0, weight = 0.5, total = 0.0;
      for (int i = 0; i < octaves; i++) {
         sum += noise(x, y, z) * weight;
         total += weight;
         weight *= 0.5;
         x = x * 2.03 + 5.3; y = y * 2.03 + 1.7; z = z * 2.03 + 8.1;
      }
      return sum / total;
   }

   /** Eigenes Bild aus config/nightfall/sky: 2:1-Panorama oder 3:2-Wuerfelbild im OptiFine-Format. */
   private static BufferedImage loadImage(String name) {
      try {
         Path folder = Storage.dir().resolve("sky");
         Files.createDirectories(folder);
         Path file = folder.resolve(Path.of(name).getFileName());
         if (!Files.isRegularFile(file)) {
            NotificationCenter.push("Custom Sky", Lang.t("Bild fehlt: config/nightfall/sky/") + file.getFileName());
            return null;
         }
         BufferedImage image = ImageIO.read(file.toFile());
         if (image == null) NotificationCenter.push("Custom Sky", Lang.t("Das Bild kann nicht gelesen werden (PNG oder JPG benutzen)"));
         return image;
      } catch (Exception error) {
         Nightfall.LOGGER.warn("Himmelsbild konnte nicht geladen werden", error);
         NotificationCenter.push("Custom Sky", Lang.t("Bild konnte nicht geladen werden"));
         return null;
      }
   }

   private static int sample(BufferedImage image, double x, double y, double z) {
      double w = image.getWidth(), h = image.getHeight();
      if (w / h > 1.75) {
         double u = Math.atan2(z, x) / (Math.PI * 2.0) + 0.5, v = Math.acos(Math.max(-1.0, Math.min(1.0, y))) / Math.PI;
         return pixel(image, u * w, v * h, 0, 0, (int)w, (int)h);
      }
      double ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z);
      int column, row;
      double u, v;
      if (ay >= ax && ay >= az) {
         column = 0; row = y > 0 ? 0 : 1;
         u = (1 + x / ay) / 2; v = (1 - z / y) / 2;
      } else if (ax >= az) {
         column = x > 0 ? 2 : 1; row = x > 0 ? 0 : 1;
         u = (1 + z / x) / 2; v = (1 - y / ax) / 2;
         if (x < 0) u = (1 - z / ax) / 2;
      } else {
         column = z < 0 ? 1 : 2; row = z < 0 ? 0 : 1;
         u = z < 0 ? (1 + x / az) / 2 : (1 - x / az) / 2; v = (1 - y / az) / 2;
      }
      double tw = w / 3.0, th = h / 2.0;
      return pixel(image, (column + u) * tw, (row + v) * th, (int)(column * tw), (int)(row * th), (int)((column + 1) * tw), (int)((row + 1) * th));
   }

   private static int pixel(BufferedImage image, double x, double y, int minX, int minY, int maxX, int maxY) {
      x -= 0.5; y -= 0.5;
      int x0 = (int)Math.floor(x), y0 = (int)Math.floor(y);
      float fx = (float)(x - x0), fy = (float)(y - y0);
      int left = Math.max(minX, Math.min(maxX - 1, x0)), right = Math.max(minX, Math.min(maxX - 1, x0 + 1));
      int upper = Math.max(minY, Math.min(maxY - 1, y0)), lower = Math.max(minY, Math.min(maxY - 1, y0 + 1));
      return Theme.lerp(Theme.lerp(image.getRGB(left, upper), image.getRGB(right, upper), fx),
         Theme.lerp(image.getRGB(left, lower), image.getRGB(right, lower), fx), fy) & 0xFFFFFF;
   }

   private static void drawDome(WorldFx fx, SkyVisuals sky, double radius, double angle, double alpha) {
      double cos = Math.cos(angle), sin = Math.sin(angle);
      double[][] below = new double[columns + 1][], above = new double[columns + 1][];
      double fade = sky.horizonFade.get();
      for (int row = 0; row <= rows; row++) {
         double y = points[row][0][1];
         for (int c = 0; c <= columns; c++) {
            double[] p = points[row][c];
            above[c] = new double[]{p[0] * cos - p[2] * sin, y, p[0] * sin + p[2] * cos};
         }
         if (row > 0) {
            double a0 = alpha * horizon(points[row - 1][0][1], fade), a1 = alpha * horizon(y, fade);
            for (int c = 0; c < columns; c++) {
               fx.skyQuad(below[c], WorldFx.argb(colors[row - 1][c], a0), below[c + 1], WorldFx.argb(colors[row - 1][c + 1], a0),
                  above[c + 1], WorldFx.argb(colors[row][c + 1], a1), above[c], WorldFx.argb(colors[row][c], a1), radius);
            }
         }
         double[][] swap = below;
         below = above;
         above = swap;
      }
   }

   private static double horizon(double y, double fade) {
      return y >= 0.0 ? 1.0 : Math.max(0.0, 1.0 - fade * y / LOWEST * 1.5);
   }

   // ---------------------------------------------------------------- Sterne und Koerper

   /** Zwei Richtungen quer zur Blickrichtung d, damit Formen flach auf der Kuppel liegen. */
   private static double[][] basis(double[] d) {
      double[] side = Math.abs(d[1]) > 0.98 ? new double[]{1, 0, 0} : new double[]{-d[2], 0, d[0]};
      double length = Math.sqrt(side[0] * side[0] + side[2] * side[2]);
      side[0] /= length; side[2] /= length;
      double[] up = {side[1] * d[2] - side[2] * d[1], side[2] * d[0] - side[0] * d[2], side[0] * d[1] - side[1] * d[0]};
      if (up[1] < 0.0) { up[0] = -up[0]; up[1] = -up[1]; up[2] = -up[2]; }
      return new double[][]{side, up};
   }

   private static double[] at(double[] d, double[][] b, double u, double v) {
      double x = d[0] + b[0][0] * u + b[1][0] * v, y = d[1] + b[0][1] * u + b[1][1] * v, z = d[2] + b[0][2] * u + b[1][2] * v;
      // Auf die Kugel legen, sonst ragen grosse Formen am Rand hinter die Himmelskuppel.
      double length = Math.sqrt(x * x + y * y + z * z);
      return new double[]{x / length, y / length, z / length};
   }

   /** Fuer kleine und runde Formen beide Richtungen zeichnen, dann ist die Reihenfolge der Ecken egal. */
   private static void both(WorldFx fx, double[] a, int ca, double[] b, int cb, double[] c, int cc, double[] d, int cd, double radius) {
      double nx = (b[1] - a[1]) * (c[2] - a[2]) - (b[2] - a[2]) * (c[1] - a[1]);
      double ny = (b[2] - a[2]) * (c[0] - a[0]) - (b[0] - a[0]) * (c[2] - a[2]);
      double nz = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
      if (nx * a[0] + ny * a[1] + nz * a[2] < 0.0) fx.skyQuad(a, ca, b, cb, c, cc, d, cd, radius);
      else fx.skyQuad(d, cd, c, cc, b, cb, a, ca, radius);
   }

   private static double[] turn(double[] p, double cos, double sin) {
      return new double[]{p[0] * cos - p[2] * sin, p[1], p[0] * sin + p[2] * cos};
   }

   private static void drawStars(WorldFx fx, SkyVisuals sky, SkyVisuals.Look look, double radius, double angle, double time, double alpha) {
      int count = (int)Math.min(MAX_STARS, sky.stars.get() * (sky.style.is(SkyVisuals.IMAGE) ? 0.0 : look.stars()));
      double cos = Math.cos(angle), sin = Math.sin(angle), size = sky.starSize.get(), flicker = sky.twinkle.get();
      for (int i = 0; i < count; i++) {
         double[] star = STARS[i];
         double shine = (1.0 - flicker * (0.5 + 0.5 * Math.sin(time * (1.2 + star[4] * 0.4) + star[4] * 9.0))) * Math.min(1.0, Math.max(0.0, star[1] * 6.0 + 1.0));
         if (shine < 0.05) continue;
         double[] d = turn(star, cos, sin);
         double[][] b = basis(d);
         double s = star[3] * size;
         int color = WorldFx.argb((int)star[5], alpha * shine * (0.55 + 0.45 * star[6]));
         both(fx, at(d, b, 0, -s), color, at(d, b, s, 0), color, at(d, b, 0, s), color, at(d, b, -s, 0), color, radius);
         if (star[6] > 0.35) {
            int soft = WorldFx.fade(color, 0.5), none = color & 0xFFFFFF;
            double l = s * 4.5, w = s * 0.28;
            both(fx, at(d, b, -l, 0), none, at(d, b, 0, -w), soft, at(d, b, l, 0), none, at(d, b, 0, w), soft, radius);
            both(fx, at(d, b, 0, -l), none, at(d, b, w, 0), soft, at(d, b, 0, l), none, at(d, b, -w, 0), soft, radius);
         }
      }
   }

   private interface Shade { int color(double u, double v, double r); }

   private static void disc(WorldFx fx, double[] d, double[][] b, double inner, double outer, int rings, int segments, double radius, Shade shade) {
      for (int ring = 0; ring < rings; ring++) {
         double r0 = inner + (outer - inner) * ring / rings, r1 = inner + (outer - inner) * (ring + 1) / rings;
         for (int i = 0; i < segments; i++) {
            double a = Math.PI * 2.0 * i / segments, c = Math.PI * 2.0 * (i + 1) / segments;
            double ua = Math.cos(a), va = Math.sin(a), uc = Math.cos(c), vc = Math.sin(c);
            both(fx, at(d, b, ua * r0, va * r0), shade.color(ua * r0, va * r0, r0), at(d, b, ua * r1, va * r1), shade.color(ua * r1, va * r1, r1),
               at(d, b, uc * r1, vc * r1), shade.color(uc * r1, vc * r1, r1), at(d, b, uc * r0, vc * r0), shade.color(uc * r0, vc * r0, r0), radius);
         }
      }
   }

   private static void drawBody(WorldFx fx, SkyVisuals sky, SkyVisuals.Look look, String body, double radius, double time, double alpha) {
      double yaw = Math.toRadians(sky.bodyAngle.get() + 90.0), pitch = Math.toRadians(sky.bodyHeight.get());
      if (body.equals("Synthsonne")) pitch = Math.toRadians(Math.min(sky.bodyHeight.get(), 90.0) * 0.45);
      double[] d = {Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch), Math.sin(yaw) * Math.cos(pitch)};
      double[][] b = basis(d);
      boolean own = sky.bodyOwnColor.get();
      int tint = sky.bodyColor.rgb();
      double size = sky.bodySize.get();
      switch (body) {
         case "Eclipse" -> {
            double s = 0.15 * size;
            int glow = own ? tint : 0xFFB070;
            disc(fx, d, b, s * 0.98, s * 3.2, 8, 72, radius * 1.004, (u, v, r) -> {
               double t = (r - s) / (s * 2.2), ray = 0.65 + 0.35 * Math.sin(Math.atan2(v, u) * 9.0 + time * 0.25) * Math.sin(Math.atan2(v, u) * 5.0 - time * 0.17);
               return WorldFx.argb(Theme.lerp(0xFFFFFF, glow, (float)Math.min(1.0, t * 5.0)), alpha * Math.pow(Math.max(0.0, 1.0 - t), 3.0) * ray);
            });
            disc(fx, d, b, 0.0, s, 2, 64, radius, (u, v, r) -> WorldFx.argb(0x020103, alpha));
         }
         case "Planet" -> {
            double s = 0.26 * size;
            int dark = own ? Theme.lerp(tint, 0, 0.5F) : 0x7A3F8C, bright = own ? tint : 0xF2C9A0;
            double tilt = 0.34, ct = Math.cos(tilt), st = Math.sin(tilt);
            halo(fx, d, b, s, 1.5, bright, alpha * 0.35, radius * 1.006);
            ring(fx, d, b, s, ct, st, bright, alpha, radius * 1.003, true);
            disc(fx, d, b, 0.0, s, 14, 56, radius, (u, v, r) -> {
               double q = u * st + v * ct;
               double band = 0.5 + 0.5 * Math.sin(q / s * 11.0 + fbm(u / s * 2.0 + time * 0.01, q / s * 5.0, 3.0, 3) * 4.0);
               double z = Math.sqrt(Math.max(0.0, 1.0 - r * r / (s * s)));
               double sun = Math.max(0.06, Math.min(1.0, z * 0.75 + (-u * 0.55 + v * 0.5) / s * 0.8 + 0.1));
               return WorldFx.argb(Theme.lerp(0x05040A, Theme.lerp(dark, bright, (float)band), (float)sun), alpha);
            });
            ring(fx, d, b, s, ct, st, bright, alpha, radius * 0.997, false);
         }
         case "Mond", "Blutmond" -> {
            boolean blood = body.equals("Blutmond");
            double s = (blood ? 0.17 : 0.09) * size;
            int bright = own ? tint : blood ? 0xE0402C : 0xF4F1E4;
            halo(fx, d, b, s, 3.0, bright, alpha * 0.4, radius * 1.004);
            disc(fx, d, b, 0.0, s, 12, 48, radius, (u, v, r) -> {
               double crater = fbm(u / s * 3.1 + 4.0, v / s * 3.1, 7.0, 4);
               double edge = 0.62 + 0.38 * Math.sqrt(Math.max(0.0, 1.0 - r * r / (s * s)));
               return WorldFx.argb(Theme.lerp(0, bright, (float)(edge * (crater < 0.47 ? 0.72 + crater * 0.35 : 1.0))), alpha);
            });
         }
         case "Synthsonne" -> {
            double s = 0.3 * size;
            int low = own ? tint : 0xFF3D8F, high = own ? Theme.lerp(tint, 0xFFFFFF, 0.5F) : 0xFFE45C;
            halo(fx, d, b, s, 1.7, low, alpha * 0.5, radius * 1.004);
            int strips = 40;
            for (int i = 0; i < strips; i++) {
               double v0 = -s + 2.0 * s * i / strips, v1 = -s + 2.0 * s * (i + 1) / strips;
               double part = (v0 + s) / (2.0 * s);
               if (part < 0.55 && ((part * 9.0 + time * 0.12) % 1.0) < 0.42 - part * 0.6) continue;
               double u0 = Math.sqrt(Math.max(0.0, s * s - v0 * v0)), u1 = Math.sqrt(Math.max(0.0, s * s - v1 * v1));
               int c = WorldFx.argb(Theme.lerp(low, high, (float)part), alpha);
               both(fx, at(d, b, -u0, v0), c, at(d, b, u0, v0), c, at(d, b, u1, v1), c, at(d, b, -u1, v1), c, radius);
            }
         }
         default -> {
            double s = 0.085 * size;
            int bright = own ? tint : 0xFFE9B8;
            halo(fx, d, b, s, 6.0, Theme.lerp(bright, 0xFF8A3C, 0.45F), alpha * 0.55, radius * 1.004);
            disc(fx, d, b, 0.0, s, 3, 48, radius, (u, v, r) -> WorldFx.argb(Theme.lerp(0xFFFFFF, bright, (float)(r / s)), alpha));
         }
      }
   }

   private static void halo(WorldFx fx, double[] d, double[][] b, double size, double reach, int rgb, double alpha, double radius) {
      disc(fx, d, b, size * 0.96, size * reach, 6, 48, radius, (u, v, r) ->
         WorldFx.argb(rgb, alpha * Math.pow(Math.max(0.0, 1.0 - (r - size * 0.96) / (size * (reach - 0.96))), 2.2)));
   }

   private static void ring(WorldFx fx, double[] d, double[][] b, double s, double ct, double st, int rgb, double alpha, double radius, boolean back) {
      int segments = 48;
      for (int i = 0; i < segments; i++) {
         double a = Math.PI * i / segments + (back ? 0.0 : Math.PI), c = Math.PI * (i + 1) / segments + (back ? 0.0 : Math.PI);
         for (int band = 0; band < 4; band++) {
            if (band == 2) continue;
            double r0 = s * (1.35 + band * 0.22), r1 = r0 + s * 0.2;
            int color = WorldFx.argb(Theme.lerp(rgb, 0x8C6BB0, band * 0.25F), alpha * (0.75 - band * 0.14));
            both(fx, tilted(d, b, a, r0, ct, st), color, tilted(d, b, a, r1, ct, st), color, tilted(d, b, c, r1, ct, st), color, tilted(d, b, c, r0, ct, st), color, radius);
         }
      }
   }

   private static double[] tilted(double[] d, double[][] b, double angle, double r, double ct, double st) {
      double u = Math.cos(angle) * r, v = Math.sin(angle) * r * 0.24;
      return at(d, b, u * ct - v * st, u * st + v * ct);
   }

   private static void drawGalaxy(WorldFx fx, SkyVisuals.Look look, double radius, double angle, double alpha, double size) {
      // Leuchtendes Milchstrassen-Band quer ueber den ganzen Himmel.
      double cos = Math.cos(angle), sin = Math.sin(angle);
      int segments = 160, bands = 24;
      double width = 0.42 * size;
      double[][] previous = null;
      int[] previousColor = null;
      for (int i = 0; i <= segments; i++) {
         double a = Math.PI * 2.0 * i / segments;
         double[] middle = {Math.cos(a), Math.sin(a) * 0.86, Math.sin(a) * 0.51};
         double[] across = {0.0, -0.51, 0.86};
         double[][] line = new double[bands + 1][];
         int[] shades = new int[bands + 1];
         for (int j = 0; j <= bands; j++) {
            double v = (j / (double)bands - 0.5) * 2.0;
            double[] p = {middle[0] + across[0] * v * width, middle[1] + across[1] * v * width, middle[2] + across[2] * v * width};
            double length = Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
            for (int k = 0; k < 3; k++) p[k] /= length;
            double n = GALAXY[Math.floorMod(i, segments)][j];
            double core = Math.pow(1.0 - Math.abs(v), 1.8);
            double lane = 0.4 + 0.6 * smooth(Math.abs(v + (n - 0.5) * 0.5) / 0.16);
            int rgb = Theme.lerp(Theme.lerp(look.cloud2(), look.cloud1(), (float)n), 0xFFF3E0, (float)(core * core * 0.7));
            shades[j] = WorldFx.argb(rgb, alpha * core * lane * (0.25 + n * 0.75) * 0.8 * Math.max(0.0, Math.min(1.0, p[1] * 4.0 + 1.0)));
            line[j] = turn(p, cos, sin);
         }
         if (previous != null) {
            for (int j = 0; j < bands; j++) {
               both(fx, previous[j], previousColor[j], line[j], shades[j], line[j + 1], shades[j + 1], previous[j + 1], previousColor[j + 1], radius);
            }
         }
         previous = line;
         previousColor = shades;
      }
   }

   private static final double[][] GALAXY = new double[160][25];

   static {
      for (int i = 0; i < 160; i++) {
         double a = Math.PI * 2.0 * i / 160;
         for (int j = 0; j < 25; j++) GALAXY[i][j] = smooth((fbm(Math.cos(a) * 6.0 + 11.0, j * 0.22, Math.sin(a) * 6.0, 5) - 0.2) * 1.6);
      }
   }

   private static void drawAurora(WorldFx fx, SkyVisuals.Look look, double radius, double time, double alpha) {
      for (int curtain = 0; curtain < 3; curtain++) {
         int segments = 80;
         double[] low0 = null, mid0 = null, high0 = null;
         int cl0 = 0, cm0 = 0, ch0 = 0;
         for (int i = 0; i <= segments; i++) {
            double t = i / (double)segments;
            double a = -1.2 + t * 2.9 + curtain * 1.7 + Math.sin(t * 7.0 + time * 0.12 + curtain) * 0.13;
            double base = 0.20 + curtain * 0.11 + Math.sin(t * 5.0 + time * 0.09 + curtain * 2.0) * 0.06;
            double tall = 0.24 + 0.12 * Math.sin(t * 11.0 - time * 0.2 + curtain);
            double shine = Math.sin(t * Math.PI) * (0.55 + 0.45 * Math.sin(t * 34.0 + time * 0.7 + curtain * 3.0)) * alpha * 0.6;
            int rgb = Theme.lerp(0x3DFFB0, 0x40C8FF, (float)(0.5 + 0.5 * Math.sin(t * 4.0 + time * 0.1 + curtain)));
            double[] low = up(a, base), mid = up(a + 0.01, base + tall * 0.3), high = up(a + 0.03, base + tall);
            int cl = WorldFx.argb(rgb, 0.0), cm = WorldFx.argb(rgb, shine), ch = WorldFx.argb(0xB05CFF, 0.0);
            if (i > 0) {
               both(fx, low0, cl0, low, cl, mid, cm, mid0, cm0, radius);
               both(fx, mid0, cm0, mid, cm, high, ch, high0, ch0, radius);
            }
            low0 = low; mid0 = mid; high0 = high;
            cl0 = cl; cm0 = cm; ch0 = ch;
         }
      }
   }

   private static double[] up(double yaw, double pitch) {
      return new double[]{Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch), Math.sin(yaw) * Math.cos(pitch)};
   }

   private static void drawMeteors(WorldFx fx, SkyVisuals sky, double radius, double dt, double alpha) {
      double chance = sky.meteors.get() / 60.0 * dt / METEORS.length;
      for (int i = 0; i < METEORS.length; i++) {
         Meteor m = METEORS[i];
         if (m == null) {
            if (Math.random() >= chance * METEORS.length) continue;
            m = METEORS[i] = new Meteor();
            m.from = up(Math.random() * Math.PI * 2.0, 0.35 + Math.random() * 0.7);
            double[][] b = basis(m.from);
            double side = Math.random() < 0.5 ? -1.0 : 1.0, fall = 0.35 + Math.random() * 0.5;
            m.direction = new double[]{b[0][0] * side - b[1][0] * fall, b[0][1] * side - b[1][1] * fall, b[0][2] * side - b[1][2] * fall};
            m.life = 0.5 + Math.random() * 0.7;
            break;
         }
         m.age += dt;
         double t = m.age / m.life;
         if (t >= 1.0) {
            METEORS[i] = null;
            continue;
         }
         double head = t * 0.7, tail = Math.max(0.0, head - 0.22), shine = Math.sin(t * Math.PI) * alpha;
         double[] h = along(m, head), e = along(m, tail);
         double[][] b = basis(h);
         double w = 0.0022;
         int bright = WorldFx.argb(0xFFFFFF, shine), none = 0x9CC8FF;
         both(fx, e, none, at(h, b, 0, -w), bright, at(h, b, w, 0), bright, at(h, b, 0, w), bright, radius);
      }
   }

   private static double[] along(Meteor m, double t) {
      double[] p = {m.from[0] + m.direction[0] * t, m.from[1] + m.direction[1] * t, m.from[2] + m.direction[2] * t};
      double length = Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
      return new double[]{p[0] / length, p[1] / length, p[2] / length};
   }

   /** Neon-Gitter unter dem Horizont fuer den Synthwave-Himmel. */
   private static void drawGrid(WorldFx fx, double radius, double time, double alpha) {
      for (int i = 0; i < 72; i++) {
         double a = Math.PI * 2.0 * i / 72.0, w = 0.0016;
         int near = WorldFx.argb(0xFF4FD8, alpha * 0.15), far = WorldFx.argb(0xFF4FD8, alpha * 0.8);
         both(fx, up(a - w, -0.45), near, up(a + w, -0.45), near, up(a + w, -0.01), far, up(a - w, -0.01), far, radius);
      }
      for (int line = 0; line < 9; line++) {
         double depth = (line + time * 0.35 % 1.0) / 9.0;
         double y = -0.01 - depth * depth * 0.44, w = 0.0008 + depth * 0.003;
         int color = WorldFx.argb(0x54E8FF, alpha * (0.8 - depth * 0.6));
         for (int i = 0; i < 64; i++) {
            double a = Math.PI * 2.0 * i / 64.0, c = Math.PI * 2.0 * (i + 1) / 64.0;
            both(fx, up(a, y - w), color, up(c, y - w), color, up(c, y + w), color, up(a, y + w), color, radius);
         }
      }
   }
}
