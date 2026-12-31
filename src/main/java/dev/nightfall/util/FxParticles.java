package dev.nightfall.util;

import dev.nightfall.module.Module;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;

/** Eigene Partikel in der Welt: weiche Leuchtpunkte, Sterne, Herzen, Funken und mehr, unabhaengig von Minecrafts Partikeln. */
public final class FxParticles {
   private static final int LIMIT = 4000;
   private static final List<Particle> ACTIVE = new ArrayList<>();
   private static final double[][] STAR = outline(8, a -> a % 2 == 0 ? 1.0 : 0.26);
   private static final double[][] FLOWER = outline(20, a -> 0.45 + 0.55 * Math.abs(Math.cos(a * Math.PI / 20.0 * 5.0)));
   private static final double[][] HEART = heart();
   private static boolean registered;
   private static long lastFrame;

   private interface Radius { double at(int index); }

   private FxParticles() {
   }

   public static final class Particle {
      final Module owner;
      final int shape;
      double x, y, z, vx, vy, vz, age, angle;
      final double life, size, gravity, swirl, spin, seed;
      final int from, to;
      final float glow, core, opacity;
      final boolean trail;

      public Particle(Module owner, int shape, double x, double y, double z, double vx, double vy, double vz, double life, double size,
            int from, int to, double gravity, double swirl, double spin, float glow, float core, float opacity, boolean trail) {
         this.owner = owner;
         this.shape = shape;
         this.x = x; this.y = y; this.z = z;
         this.vx = vx; this.vy = vy; this.vz = vz;
         this.life = Math.max(0.05, life);
         this.size = size;
         this.from = from; this.to = to;
         this.gravity = gravity;
         this.swirl = swirl;
         this.spin = spin;
         this.glow = glow; this.core = core; this.opacity = opacity;
         this.trail = trail;
         this.seed = Math.random() * 100.0;
         this.angle = spin == 0.0 ? 0.0 : Math.random() * Math.PI * 2.0;
      }
   }

   public static void add(Particle particle) {
      if (!registered) {
         registered = true;
         WorldFx.register("Partikel", FxParticles::render);
      }
      if (ACTIVE.size() >= LIMIT) ACTIVE.remove(0);
      ACTIVE.add(particle);
   }

   public static void clear(Module owner) {
      ACTIVE.removeIf(p -> p.owner == owner);
   }

   public static int count(Module owner) {
      int n = 0;
      for (Particle p : ACTIVE) if (p.owner == owner) n++;
      return n;
   }

   private static double[][] outline(int points, Radius radius) {
      double[][] shape = new double[points][];
      for (int i = 0; i < points; i++) {
         double a = Math.PI * 2.0 * i / points + Math.PI / 2.0;
         shape[i] = new double[]{Math.cos(a) * radius.at(i), Math.sin(a) * radius.at(i)};
      }
      return shape;
   }

   private static double[][] heart() {
      double[][] shape = new double[20][];
      for (int i = 0; i < 20; i++) {
         double t = -Math.PI * 2.0 * i / 20.0;
         double s = Math.sin(t);
         shape[i] = new double[]{s * s * s,
            (13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) / 16.0};
      }
      return shape;
   }

   private static void render(WorldRenderContext context) {
      long now = System.nanoTime();
      double dt = Math.min(0.1, Math.max(0.0, (now - lastFrame) / 1.0E9));
      lastFrame = now;
      if (ACTIVE.isEmpty()) return;
      WorldFx fx = WorldFx.begin(context);
      if (fx == null) {
         ACTIVE.clear();
         return;
      }
      int kept = 0;
      for (int i = 0; i < ACTIVE.size(); i++) {
         Particle p = ACTIVE.get(i);
         p.age += dt;
         if (p.age >= p.life || !p.owner.isEnabled()) continue;
         ACTIVE.set(kept++, p);
         double drag = Math.exp(-1.2 * dt);
         p.vx *= drag; p.vz *= drag;
         p.vy = p.vy * drag - p.gravity * dt;
         double wave = p.age * 2.2 + p.seed;
         p.x += (p.vx + Math.sin(wave) * p.swirl) * dt;
         p.y += (p.vy + Math.sin(wave * 0.7) * p.swirl * 0.3) * dt;
         p.z += (p.vz + Math.cos(wave * 1.1) * p.swirl) * dt;
         p.angle += p.spin * dt;
         draw(fx, p);
      }
      while (ACTIVE.size() > kept) ACTIVE.remove(ACTIVE.size() - 1);
   }

   private static void draw(WorldFx fx, Particle p) {
      double t = p.age / p.life;
      double alpha = p.opacity * Math.min(1.0, t * 8.0) * Math.min(1.0, (1.0 - t) * 2.2);
      if (alpha < 0.01) return;
      int rgb = Theme.lerp(p.from, p.to, (float)t) & 0xFFFFFF;
      int color = WorldFx.argb(rgb, alpha);
      int bright = WorldFx.argb(Theme.lerp(rgb, 0xFFFFFF, p.core), alpha);
      double s = p.size * (0.55 + 0.45 * Math.min(1.0, t * 6.0)) * (1.0 - 0.45 * t);
      if (p.glow > 0.0F) fx.glow(p.x, p.y, p.z, s * 3.2, WorldFx.argb(rgb, alpha * 0.45 * p.glow));
      if (p.trail) {
         double k = 0.09;
         fx.line(p.x - p.vx * k, p.y - p.vy * k, p.z - p.vz * k, p.x, p.y, p.z, s * 0.7, rgb, WorldFx.fade(color, 0.6));
      }
      double cos = Math.cos(p.angle), sin = Math.sin(p.angle);
      switch (p.shape) {
         case 1 -> fan(fx, p, cos, sin, s * 1.5, STAR, bright, color);
         case 2 -> {
            double speed = Math.sqrt(p.vx * p.vx + p.vy * p.vy + p.vz * p.vz);
            double k = speed < 0.05 ? 0.0 : s * 4.0 / speed;
            if (k == 0.0) fan(fx, p, cos, sin, s, STAR, bright, color);
            else fx.line(p.x - p.vx * k, p.y - p.vy * k, p.z - p.vz * k, p.x, p.y, p.z, s * 0.55, rgb, bright);
         }
         case 3 -> fx.billboard(p.x, p.y, p.z, cos, sin, s, 0, -1.3, color, 0.8, 0, bright, 0, 1.3, color, -0.8, 0, bright);
         case 4 -> fan(fx, p, Math.cos(p.angle * 0.12), Math.sin(p.angle * 0.12), s, HEART, bright, color);
         case 5 -> {
            for (int i = 0; i < 12; i++) {
               double a = Math.PI * 2.0 * i / 12.0, b = Math.PI * 2.0 * (i + 1) / 12.0;
               fx.billboard(p.x, p.y, p.z, 1.0, 0.0, s * (0.7 + t), Math.cos(a) * 0.78, Math.sin(a) * 0.78, bright, Math.cos(a), Math.sin(a), color,
                  Math.cos(b), Math.sin(b), color, Math.cos(b) * 0.78, Math.sin(b) * 0.78, bright);
            }
         }
         case 6 -> {
            fx.billboard(p.x, p.y, p.z, cos, sin, s, -0.15, -0.1, bright, 0.45, -0.1, bright, 0.6, 1.4, color, 0.05, 1.4, color);
            fx.billboard(p.x, p.y, p.z, cos, sin, s, -0.55, -1.4, color, -0.4, -1.4, color, 0.2, 0.1, bright, -0.45, 0.1, bright);
         }
         case 7 -> fan(fx, p, cos, sin, s * 1.2, FLOWER, bright, color);
         case 8 -> {
            for (int i = 0; i < 3; i++) {
               double a = p.angle + i * Math.PI / 3.0;
               double c = Math.cos(a), n = Math.sin(a);
               fx.billboard(p.x, p.y, p.z, c, n, s, -1.3, -0.11, color, 1.3, -0.11, color, 1.3, 0.11, bright, -1.3, 0.11, bright);
               for (int side = -1; side <= 1; side += 2) {
                  fx.billboard(p.x, p.y, p.z, c, n, s, side * 0.75 - 0.08, -0.42, color, side * 0.75 + 0.08, -0.42, color,
                     side * 0.75 + 0.08, 0.42, color, side * 0.75 - 0.08, 0.42, color);
               }
            }
         }
         case 9 -> cube(fx, p, s * 0.75, rgb, alpha);
         default -> {
            fx.glow(p.x, p.y, p.z, s * 1.4, color);
            fx.glow(p.x, p.y, p.z, s * 0.75, bright);
         }
      }
   }

   private static void fan(WorldFx fx, Particle p, double cos, double sin, double scale, double[][] shape, int middle, int edge) {
      int n = shape.length;
      for (int i = 1; i < n; i += 2) {
         double[] a = shape[i], b = shape[(i + 1) % n], c = shape[(i + 2) % n];
         fx.billboard(p.x, p.y, p.z, cos, sin, scale, 0.0, 0.0, middle, a[0], a[1], edge, b[0], b[1], edge, c[0], c[1], edge);
      }
   }

   private static void cube(WorldFx fx, Particle p, double h, int rgb, double alpha) {
      double[][] e = new double[4][];
      for (int i = 0; i < 4; i++) {
         double a = p.angle + i * Math.PI / 2.0;
         e[i] = new double[]{p.x + Math.cos(a) * h * 1.41, p.z + Math.sin(a) * h * 1.41};
      }
      int top = WorldFx.argb(Theme.lerp(rgb, 0xFFFFFF, 0.45F), alpha), dark = WorldFx.argb(Theme.lerp(rgb, 0, 0.35F), alpha);
      int side = WorldFx.argb(rgb, alpha);
      double y0 = p.y - h, y1 = p.y + h;
      fx.quad(e[3][0], y1, e[3][1], top, e[2][0], y1, e[2][1], top, e[1][0], y1, e[1][1], top, e[0][0], y1, e[0][1], top);
      fx.quad(e[0][0], y0, e[0][1], dark, e[1][0], y0, e[1][1], dark, e[2][0], y0, e[2][1], dark, e[3][0], y0, e[3][1], dark);
      for (int i = 0; i < 4; i++) {
         double[] a = e[(i + 1) % 4], b = e[i];
         fx.quad(a[0], y0, a[1], dark, b[0], y0, b[1], dark, b[0], y1, b[1], side, a[0], y1, a[1], side);
      }
   }
}
