package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.FxSettings;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import java.awt.Color;

/** Ersetzt den eigenen Skin komplett durch einen leuchtenden Geist. Gezeichnet wird in GhostSkinFeatureRenderer. */
public final class GhostSkin extends Module {
   private final ModeSetting style = this.add(new ModeSetting("Geist-Stil", "Geist", "Geist", "Skelett", "Plasma", "Galaxie", "Eigener Skin"));
   private final ColorSetting color = this.add(new ColorSetting("Farbe", 0x5CFFC4));
   private final ColorSetting eyeColor = this.add(new ColorSetting("Augenfarbe", 0xFFFFFF));
   private final NumberSetting eyes = this.add(new NumberSetting("Augen-Leuchten", 1.0, 0.0, 1.0, 0.05));
   private final NumberSetting alpha = this.add(new NumberSetting("Geist-Deckkraft", 0.9, 0.05, 1.0, 0.05));
   private final BoolSetting hideSkin = this.add(new BoolSetting("Normalen Skin ersetzen", true));
   private final NumberSetting shells = this.add(new NumberSetting("Leucht-Schichten", 3.0, 0.0, 12.0, 1.0));
   private final NumberSetting shellSpread = this.add(new NumberSetting("Schicht-Abstand", 0.05, 0.005, 0.4, 0.005));
   private final NumberSetting shellAlpha = this.add(new NumberSetting("Schicht-Licht", 0.20, 0.0, 1.0, 0.02));
   private final NumberSetting wave = this.add(new NumberSetting("Wabern", 0.8, 0.0, 5.0, 0.05));
   private final NumberSetting pulse = this.add(new NumberSetting("Pulsieren", 0.15, 0.0, 1.0, 0.01));
   private final NumberSetting afterimage = this.add(new NumberSetting("Nachziehen", 0.5, 0.0, 3.0, 0.1));
   private final BoolSetting rainbow = this.add(new BoolSetting("Regenbogen", false));
   private final NumberSetting rainbowSpeed = this.add(new NumberSetting("Regenbogen-Tempo", 0.25, 0.02, 8.0, 0.01));
   private final NumberSetting mist = this.add(new NumberSetting("Geisternebel (pro Sek.)", 14.0, 0.0, 200.0, 1.0));
   private final FxSettings fx = new FxSettings(this, "Nebel", "Leuchtkugel", 0x5CFFC4, 0x1B6BFF, 0.11, 1.4, -0.5);
   private double pending;

   public GhostSkin() {
      super("Ghost Skin", "Ersetzt deinen ganzen Skin durch einen leuchtenden Geist mit einstellbarer Farbe. Nur du siehst ihn.", Category.VISUALS);
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1690.method_31044().method_31034()) return;
      this.pending = Math.min(50.0, this.pending + this.mist.get() / 20.0);
      while (this.pending >= 1.0) {
         this.pending--;
         double a = Math.random() * Math.PI * 2.0, r = 0.12 + Math.random() * 0.28;
         this.fx.spawn(mc.field_1724.method_23317() + Math.cos(a) * r, mc.field_1724.method_23318() + Math.random() * 0.55,
            mc.field_1724.method_23321() + Math.sin(a) * r, Math.cos(a) * 0.25, 0.1, Math.sin(a) * 0.25, Math.random(), 1.0);
      }
   }

   public int color(float offset) {
      if (!this.rainbow.get()) return this.color.rgb();
      double time = System.nanoTime() / 1_000_000_000.0;
      return Color.HSBtoRGB((float)(time * this.rainbowSpeed.get() % 1.0 + offset), 0.8F, 1.0F) & 0xFFFFFF;
   }

   /** Name der Textur oder null, wenn der eigene Skin durchscheinen soll. */
   public String texture() {
      return switch (this.style.get()) {
         case "Skelett" -> "skelett";
         case "Plasma" -> "plasma";
         case "Galaxie" -> "galaxie";
         case "Eigener Skin" -> null;
         default -> "geist";
      };
   }

   public boolean replacesSkin() { return this.isEnabled() && this.hideSkin.get(); }
   public int eyeColor() { return this.eyeColor.rgb(); }
   public float eyes() { return this.eyes.get().floatValue(); }
   public float alpha() { return this.alpha.get().floatValue(); }
   public float pulse() { return this.pulse.get().floatValue(); }
   public int shells() { return this.shells.getInt(); }
   public float shellSpread() { return this.shellSpread.get().floatValue(); }
   public float shellAlpha() { return this.shellAlpha.get().floatValue(); }
   public float wave() { return this.wave.get().floatValue(); }
   public float afterimage() { return this.afterimage.get().floatValue(); }
}
