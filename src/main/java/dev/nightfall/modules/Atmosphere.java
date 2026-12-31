package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.FxSettings;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.FxParticles;
import dev.nightfall.util.Theme;
import dev.nightfall.util.WorldFx;
import java.awt.Color;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.class_2338;
import net.minecraft.class_332;

/** Stimmung in der Welt: schwebende Partikel, Lichtsaeulen, Bodennebel und ein sanfter Bildrand. */
public final class Atmosphere extends Module {
   private static Atmosphere instance;
   private static boolean registered;
   private final ModeSetting mood = this.add(new ModeSetting("Stimmung", "Glühwürmchen",
      "Glühwürmchen", "Sternenstaub", "Schnee", "Blütenregen", "Glut", "Unterwasser", "Eigene Partikel"));
   private final NumberSetting amount = this.add(new NumberSetting("Partikel gleichzeitig", 160.0, 0.0, 1500.0, 10.0));
   private final NumberSetting radius = this.add(new NumberSetting("Partikel-Umkreis", 14.0, 3.0, 64.0, 1.0));
   private final NumberSetting wind = this.add(new NumberSetting("Wind", 0.4, 0.0, 8.0, 0.1));
   private final BoolSetting ownColors = this.add(new BoolSetting("Eigene Farben statt Stimmung", false));
   private final ColorSetting color = this.add(new ColorSetting("Farbe", 0x7CFFB2));
   private final ColorSetting color2 = this.add(new ColorSetting("Farbe 2", 0x3FA9FF));
   private final BoolSetting rainbow = this.add(new BoolSetting("Regenbogen", false));
   private final NumberSetting rainbowSpeed = this.add(new NumberSetting("Regenbogen-Tempo", 0.25, 0.02, 8.0, 0.01));
   private final NumberSetting ground = this.add(new NumberSetting("Bodennebel", 0.35, 0.0, 1.0, 0.05));
   private final NumberSetting groundHeight = this.add(new NumberSetting("Bodennebel-Höhe", 1.6, 0.2, 10.0, 0.1));
   private final NumberSetting shafts = this.add(new NumberSetting("Lichtsäulen", 7.0, 0.0, 40.0, 1.0));
   private final NumberSetting shaftStrength = this.add(new NumberSetting("Lichtsäulen-Stärke", 0.35, 0.0, 1.0, 0.05));
   private final NumberSetting edge = this.add(new NumberSetting("Bildrand", 0.35, 0.0, 1.0, 0.05));
   private final NumberSetting tint = this.add(new NumberSetting("Farbton über dem Bild", 0.06, 0.0, 0.5, 0.01));
   private final FxSettings fx = new FxSettings(this, "Eigene", "Leuchtkugel", 0x7CFFB2, 0x3FA9FF, 0.07, 6.0, 0.0);

   public Atmosphere() {
      super("Atmosphere", "Stimmung um dich herum: Glühwürmchen, Sternenstaub, Schnee, Blüten oder Glut, dazu Bodennebel und Lichtsäulen.", Category.VISUALS);
      instance = this;
      if (!registered) {
         registered = true;
         WorldFx.register("Atmosphere", Atmosphere::renderWorld);
      }
   }

   private int first() {
      if (this.rainbow.get()) return rainbow(0.0F);
      if (this.ownColors.get()) return this.color.rgb();
      return switch (this.mood.get()) {
         case "Sternenstaub" -> 0xBFA8FF;
         case "Schnee" -> 0xFFFFFF;
         case "Blütenregen" -> 0xFFB7D9;
         case "Glut" -> 0xFFB347;
         case "Unterwasser" -> 0x7FF4FF;
         case "Eigene Partikel" -> this.color.rgb();
         default -> 0xD8FF6B;
      };
   }

   private int second() {
      if (this.rainbow.get()) return rainbow(0.2F);
      if (this.ownColors.get()) return this.color2.rgb();
      return switch (this.mood.get()) {
         case "Sternenstaub" -> 0x5CC8FF;
         case "Schnee" -> 0xBFDFFF;
         case "Blütenregen" -> 0xFF7FB6;
         case "Glut" -> 0xFF3B1F;
         case "Unterwasser" -> 0x2B7BFF;
         case "Eigene Partikel" -> this.color2.rgb();
         default -> 0x5CFF8A;
      };
   }

   private int rainbow(float offset) {
      return Color.HSBtoRGB((float)(System.nanoTime() / 1.0E9 * this.rainbowSpeed.get() % 1.0) + offset, 0.8F, 1.0F) & 0xFFFFFF;
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      int missing = this.amount.getInt() - FxParticles.count(this);
      int spawn = Math.min(missing, Math.max(1, this.amount.getInt() / 40));
      double r = this.radius.get();
      double time = System.nanoTime() / 1.0E9;
      double windX = Math.cos(time * 0.03) * this.wind.get(), windZ = Math.sin(time * 0.03) * this.wind.get();
      for (int i = 0; i < spawn; i++) {
         double a = Math.random() * Math.PI * 2.0, d = Math.sqrt(Math.random()) * r;
         double x = mc.field_1724.method_23317() + Math.cos(a) * d, z = mc.field_1724.method_23321() + Math.sin(a) * d;
         double y = mc.field_1724.method_23318() + (Math.random() - 0.25) * Math.min(12.0, r);
         if (!mc.field_1687.method_8320(class_2338.method_49637(x, y, z)).method_26215()) continue;
         this.spawn(x, y, z, windX, windZ);
      }
   }

   private void spawn(double x, double y, double z, double windX, double windZ) {
      int c1 = this.first(), c2 = this.second();
      double mix = Math.random();
      int from = Theme.lerp(c1, c2, (float)mix) & 0xFFFFFF;
      switch (this.mood.get()) {
         case "Sternenstaub" -> this.particle(1, x, y, z, windX * 0.4, 0.05, windZ * 0.4, 5.0, 0.05, from, c2, 0.0, 0.25, 1.0, 0.8F, 0.8F);
         case "Schnee" -> this.particle(8, x, y + 3.0, z, windX, -0.9, windZ, 7.0, 0.07, from, c2, 0.75, 0.35, 0.8, 0.25F, 0.4F);
         case "Blütenregen" -> this.particle(7, x, y + 3.0, z, windX, -0.6, windZ, 7.0, 0.075, from, c2, 0.6, 0.7, 1.6, 0.2F, 0.35F);
         case "Glut" -> this.particle(mix < 0.4 ? 2 : 0, x, y - 1.0, z, windX, 0.9, windZ, 3.5, 0.045, from, c2, -0.6, 0.6, 0.0, 0.9F, 0.7F);
         case "Unterwasser" -> this.particle(5, x, y - 1.0, z, windX * 0.3, 0.4, windZ * 0.3, 5.0, 0.06, from, c2, -0.35, 0.5, 0.0, 0.3F, 0.6F);
         case "Eigene Partikel" -> this.fx.spawn(x, y, z, windX, 0.0, windZ, mix, 1.0);
         default -> this.particle(0, x, y, z, windX * 0.3, 0.05, windZ * 0.3, 5.0, 0.05, from, c2, 0.0, 0.7, 0.0, 1.1F, 0.8F);
      }
   }

   private void particle(int shape, double x, double y, double z, double vx, double vy, double vz, double life, double size, int from, int to,
         double gravity, double swirl, double spin, float glow, float core) {
      FxParticles.add(new FxParticles.Particle(this, shape, x, y, z, vx, vy, vz, life * (0.7 + Math.random() * 0.6), size * (0.6 + Math.random() * 0.8),
         from, to, gravity, swirl, (Math.random() - 0.5) * 3.0 * spin, glow, core, 0.95F, false));
   }

   // ---------------------------------------------------------------- Welt

   private static void renderWorld(WorldRenderContext context) {
      Atmosphere m = instance;
      if (m == null || !m.isEnabled()) return;
      WorldFx fx = WorldFx.begin(context);
      if (fx == null) return;
      double time = System.nanoTime() / 1.0E9 % 100000.0;
      double px = mc.field_1724.method_23317(), py = mc.field_1724.method_23318(), pz = mc.field_1724.method_23321();
      int c1 = m.first(), c2 = m.second();

      if (m.ground.get() > 0.01) {
         // Grosse weiche Nebelflecken, die langsam ueber den Boden ziehen und an der Weltposition haengen.
         double r = Math.min(20.0, m.radius.get()), cell = 4.0;
         int n = (int)Math.ceil(r / cell);
         int baseX = (int)Math.floor(px / cell), baseZ = (int)Math.floor(pz / cell);
         for (int i = -n; i <= n; i++) {
            for (int j = -n; j <= n; j++) {
               double h = hash(baseX + i, baseZ + j);
               double x = (baseX + i + h) * cell + Math.sin(time * 0.11 + h * 40.0) * 1.8, z = (baseZ + j + 1.0 - h) * cell + Math.cos(time * 0.09 + h * 25.0) * 1.8;
               double distance = Math.hypot(x - px, z - pz);
               double fade = Math.max(0.0, 1.0 - distance / (r + cell)) * Math.min(1.0, distance / 2.5);
               if (fade < 0.03) continue;
               double shine = m.ground.get() * fade * (0.6 + 0.4 * Math.sin(time * 0.4 + h * 12.0)) * 0.32;
               fx.glow(x, py + 0.25 + h * m.groundHeight.get(), z, 2.2 + h * 2.4, WorldFx.argb(Theme.lerp(c1, c2, (float)h), shine));
            }
         }
      }
      int count = m.shafts.getInt();
      double strength = m.shaftStrength.get();
      for (int i = 0; i < count && strength > 0.01; i++) {
         double h = hash(i, 77), a = Math.PI * 2.0 * i / count + h + time * 0.01, d = 5.0 + h * Math.max(3.0, m.radius.get() - 4.0);
         double x = Math.floor(px / 24.0) * 24.0 + 12.0 + Math.cos(a) * d * 1.4, z = Math.floor(pz / 24.0) * 24.0 + 12.0 + Math.sin(a) * d * 1.4;
         double shine = strength * (0.5 + 0.5 * Math.sin(time * 0.5 + h * 20.0)) * 0.3;
         int color = WorldFx.argb(Theme.lerp(Theme.lerp(c1, c2, (float)h), 0xFFFFFF, 0.35F), shine);
         double w = 0.5 + h * 1.1;
         // Zwei gekreuzte, zum Rand weich auslaufende Baender.
         for (int k = 0; k < 2; k++) {
            double ux = k == 0 ? w : 0.0, uz = k == 0 ? 0.0 : w, lean = 2.5;
            for (int side = -1; side <= 1; side += 2) {
               shaft(fx, x, z, x + ux * side, z + uz * side, lean, py - 3.0, py + 16.0, color);
            }
         }
      }
   }

   private static void shaft(WorldFx fx, double x0, double z0, double x1, double z1, double lean, double y0, double y1, int color) {
      int none = color & 0xFFFFFF, top = WorldFx.fade(color, 0.15);
      fx.quad(x0, y0, z0, none, x1, y0, z1, none, x1 + lean, y1, z1, none, x0 + lean, y1, z0, top);
      fx.quad(x0 + lean, y1, z0, top, x1 + lean, y1, z1, none, x1, y0, z1, none, x0, y0, z0, none);
      double middle = y0 + (y1 - y0) * 0.45, l = lean * 0.45;
      fx.quad(x0, y0, z0, none, x1, y0, z1, none, x1 + l, middle, z1, none, x0 + l, middle, z0, color);
      fx.quad(x0 + l, middle, z0, color, x1 + l, middle, z1, none, x1, y0, z1, none, x0, y0, z0, none);
      fx.quad(x0 + l, middle, z0, color, x1 + l, middle, z1, none, x1 + lean, y1, z1, none, x0 + lean, y1, z0, top);
      fx.quad(x0 + lean, y1, z0, top, x1 + lean, y1, z1, none, x1 + l, middle, z1, none, x0 + l, middle, z0, color);
   }

   private static double hash(int x, int z) {
      double v = Math.sin(x * 127.1 + z * 311.7) * 43758.5453;
      return v - Math.floor(v);
   }

   // ---------------------------------------------------------------- Bild

   public void renderAtmosphere(class_332 context) {
      if (!this.isEnabled() || mc.field_1724 == null || mc.field_1690.field_1842) return;
      int width = context.method_51421(), height = context.method_51443();
      int c1 = this.first(), c2 = this.second();
      double wash = this.tint.get();
      if (wash > 0.004) context.method_25296(0, 0, width, height, WorldFx.argb(c1, wash), WorldFx.argb(c2, wash));
      double strength = this.edge.get() * 0.6;
      if (strength < 0.01) return;
      int dark1 = Theme.lerp(c1, 0, 0.72F), dark2 = Theme.lerp(c2, 0, 0.72F);
      int bandY = height / 3, bandX = width / 4;
      context.method_25296(0, 0, width, bandY, WorldFx.argb(dark1, strength), dark1 & 0xFFFFFF);
      context.method_25296(0, height - bandY, width, height, dark2 & 0xFFFFFF, WorldFx.argb(dark2, strength));
      int steps = 40;
      for (int i = 0; i < steps; i++) {
         double fade = 1.0 - i / (double)steps;
         double a = strength * fade * fade * 0.8;
         int x0 = i * bandX / steps, x1 = (i + 1) * bandX / steps;
         context.method_25296(x0, 0, x1, height, WorldFx.argb(dark1, a), WorldFx.argb(dark2, a));
         context.method_25296(width - x1, 0, width - x0, height, WorldFx.argb(dark1, a), WorldFx.argb(dark2, a));
      }
   }
}
