package dev.nightfall.module;

import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.FxParticles;
import dev.nightfall.util.Theme;
import java.awt.Color;

/** Gemeinsame Einstellungen fuer alle Module mit eigenen Partikeln. */
public final class FxSettings {
   public static final String[] SHAPES = {
      "Leuchtkugel", "Stern", "Funke", "Raute", "Herz", "Ring", "Blitz", "Blüte", "Schneeflocke", "Würfel", "Gemischt"
   };
   private final Module owner;
   private final ModeSetting shape;
   private final ModeSetting colorMode;
   private final ColorSetting color1;
   private final ColorSetting color2;
   private final NumberSetting size;
   private final NumberSetting life;
   private final NumberSetting speed;
   private final NumberSetting gravity;
   private final NumberSetting swirl;
   private final NumberSetting spin;
   private final NumberSetting glow;
   private final NumberSetting core;
   private final NumberSetting opacity;
   private final BoolSetting trail;

   public FxSettings(Module owner, String defaultShape, int rgb1, int rgb2, double size, double life, double gravity) {
      this(owner, "Partikel", defaultShape, rgb1, rgb2, size, life, gravity);
   }

   public FxSettings(Module owner, String prefix, String defaultShape, int rgb1, int rgb2, double size, double life, double gravity) {
      this.owner = owner;
      this.shape = owner.add(new ModeSetting(prefix + "-Form", defaultShape, SHAPES));
      this.colorMode = owner.add(new ModeSetting(prefix + "-Farbmodus", "Verlauf", "Verlauf", "Zufällig", "Einfarbig", "Regenbogen"));
      this.color1 = owner.add(new ColorSetting(prefix + "-Farbe 1", rgb1));
      this.color2 = owner.add(new ColorSetting(prefix + "-Farbe 2", rgb2));
      this.size = owner.add(new NumberSetting(prefix + "-Größe", size, 0.01, 3.0, 0.01));
      this.life = owner.add(new NumberSetting(prefix + "-Dauer (Sek.)", life, 0.1, 15.0, 0.1));
      this.speed = owner.add(new NumberSetting(prefix + "-Tempo", 1.0, 0.0, 10.0, 0.1));
      this.gravity = owner.add(new NumberSetting(prefix + "-Schwerkraft (minus = steigt)", gravity, -10.0, 20.0, 0.1));
      this.swirl = owner.add(new NumberSetting(prefix + "-Wirbel", 0.4, 0.0, 10.0, 0.1));
      this.spin = owner.add(new NumberSetting(prefix + "-Drehung", 1.0, 0.0, 20.0, 0.1));
      this.glow = owner.add(new NumberSetting(prefix + "-Leuchten", 0.6, 0.0, 2.0, 0.05));
      this.core = owner.add(new NumberSetting(prefix + "-Heller Kern", 0.6, 0.0, 1.0, 0.05));
      this.opacity = owner.add(new NumberSetting(prefix + "-Deckkraft", 0.95, 0.05, 1.0, 0.05));
      this.trail = owner.add(new BoolSetting(prefix + "-Schweif", false));
   }

   /** Ein Partikel ausstossen. mix (0 bis 1) waehlt die Stelle im Farbverlauf, Tempo in Bloecken pro Sekunde. */
   public void spawn(double x, double y, double z, double vx, double vy, double vz, double mix, double scale) {
      int from = this.color1.rgb(), to = this.color2.rgb();
      switch (this.colorMode.get()) {
         case "Zufällig" -> from = to = Theme.lerp(from, to, (float)Math.random()) & 0xFFFFFF;
         case "Einfarbig" -> to = from;
         case "Regenbogen" -> {
            float hue = (float)(System.nanoTime() / 4.0E9 % 1.0 + mix * 0.35);
            from = Color.HSBtoRGB(hue, 0.8F, 1.0F) & 0xFFFFFF;
            to = Color.HSBtoRGB(hue + 0.15F, 0.8F, 1.0F) & 0xFFFFFF;
         }
         default -> from = Theme.lerp(from, to, (float)(mix * 0.4)) & 0xFFFFFF;
      }
      int form = 0;
      for (int i = 0; i < SHAPES.length; i++) if (this.shape.is(SHAPES[i])) form = i;
      if (form == SHAPES.length - 1) form = (int)(Math.random() * (SHAPES.length - 1));
      double tempo = this.speed.get();
      FxParticles.add(new FxParticles.Particle(this.owner, form, x, y, z, vx * tempo, vy * tempo, vz * tempo,
         this.life.get() * (0.7 + Math.random() * 0.6), this.size.get() * scale * (0.7 + Math.random() * 0.6), from, to,
         this.gravity.get(), this.swirl.get(), (Math.random() - 0.5) * 6.0 * this.spin.get(),
         this.glow.get().floatValue(), this.core.get().floatValue(), this.opacity.get().floatValue(), this.trail.get()));
   }
}
