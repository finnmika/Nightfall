package dev.nightfall.modules;

import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.module.setting.Setting;
import dev.nightfall.gui.MenuTheme;
import java.util.List;
import dev.nightfall.config.Config;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.util.Theme;
import java.awt.Color;

public final class GUITheme extends Module {
   private final ModeSetting preset = this.add(new ModeSetting("Preset", "Nightfall", "Nightfall", "Violet", "Crimson", "Emerald", "Ocean", "Mono", "Custom"));
   private final ModeSetting design = this.add(new ModeSetting("Design", "Gradient", "Gradient", "Flat", "Glass"));
   private final ColorSetting accent = this.add(new ColorSetting("Akzentfarbe", 3530960));
   private final ColorSetting secondary = this.add(new ColorSetting("Sekundärfarbe", 6898118));
   private final ColorSetting panel = this.add(new ColorSetting("Panel-Farbe", 1315864));
   private final ColorSetting text = this.add(new ColorSetting("Textfarbe", 15263984));
   private final ColorSetting dimText = this.add(new ColorSetting("Sekundärtext", 10132142));
   private final ColorSetting overlay = this.add(new ColorSetting("Overlay-Farbe", 526349));

   private final ModeSetting menuStyle = this.add(new ModeSetting("Menü-Theme", "Steampunk", "Steampunk", "Nether", "Deep Dark", "Das End", "Klassisch"));
   private final ModeSetting menuFont = this.add(new ModeSetting("Schriftart", "Pixel", "Pixel", "Block", "Rund", "Klar", "Technik", "Minecraft"));
   private final NumberSetting textSize = this.add(new NumberSetting("Textgröße (%)", 100.0, 80.0, 140.0, 5.0));
   private final NumberSetting itemSize = this.add(new NumberSetting("Item-Größe (%)", 100.0, 75.0, 150.0, 25.0));
   private final NumberSetting rounding = this.add(new NumberSetting("Rundung", 8.0, 0.0, 12.0, 1.0));
   private final NumberSetting spacing = this.add(new NumberSetting("Abstand", 4.0, 2.0, 10.0, 1.0));
   private final NumberSetting menuSize = this.add(new NumberSetting("Menügröße (%)", 100.0, 70.0, 105.0, 5.0));
   private final NumberSetting menuOpacity = this.add(new NumberSetting("Deckkraft (%)", 100.0, 60.0, 100.0, 5.0));
   private final BoolSetting ownAccent = this.add(new BoolSetting("Eigene Akzentfarbe", false));
   private final ColorSetting menuAccent = this.add(new ColorSetting("Menü-Akzent", 0x2FBF71));
   private final BoolSetting blockFrame = this.add(new BoolSetting("Block-Rahmen", true));
   private final BoolSetting blockBackground = this.add(new BoolSetting("Block-Hintergrund", true));
   private final BoolSetting menuAnimation = this.add(new BoolSetting("Animationen", true));
   private final BoolSetting textShadow = this.add(new BoolSetting("Textschatten", false));

   public GUITheme() {
      super("GUITheme", "ClickGUI-Presets, Design und frei einstellbare RGB-Farben.", Category.VISUALS);
      this.setEnabled(true);
   }

   /** null bedeutet: klassisches Menue. */
   public MenuTheme menuTheme() { return MenuTheme.byName(this.menuStyle.get()); }
   public String menuFont() { return this.menuTheme() == null ? "Minecraft" : this.menuFont.get(); }
   public float textScale() { return this.textSize.get().floatValue() / 100.0F; }
   public float itemScale() { return this.itemSize.get().floatValue() / 100.0F; }
   public int rounding() { return this.rounding.getInt(); }
   public int spacing() { return this.spacing.getInt(); }
   public float menuScale() { return this.menuSize.get().floatValue() / 100.0F; }
   public int menuAlpha() { return Math.round(this.menuOpacity.get().floatValue() * 2.55F); }
   public boolean blockFrame() { return this.blockFrame.get(); }
   public boolean blockBackground() { return this.blockBackground.get(); }
   public boolean menuAnimation() { return this.menuTheme() == null || this.menuAnimation.get(); }
   public boolean textShadow() { return this.textShadow.get(); }

   public int menuAccent() {
      MenuTheme theme = this.menuTheme();
      return this.ownAccent.get() || theme == null ? this.menuAccent.rgb() : theme.accent;
   }

   public List<Setting<?>> menuSettings() {
      return List.of(this.menuStyle, this.menuFont, this.textSize, this.itemSize, this.rounding, this.spacing, this.menuSize,
         this.menuOpacity, this.ownAccent, this.menuAccent, this.blockFrame, this.blockBackground, this.menuAnimation, this.textShadow);
   }

   public void resetMenu() {
      this.menuFont.set("Pixel");
      this.textSize.set(100.0);
      this.itemSize.set(100.0);
      this.rounding.set(8.0);
      this.spacing.set(4.0);
      this.menuSize.set(100.0);
      this.menuOpacity.set(100.0);
      this.ownAccent.set(false);
      this.blockFrame.set(true);
      this.blockBackground.set(true);
      this.menuAnimation.set(true);
      this.textShadow.set(false);
   }

   public boolean prepareColorEdit(ColorSetting selected) {
      if (selected != this.accent
         && selected != this.secondary
         && selected != this.panel
         && selected != this.text
         && selected != this.dimText
         && selected != this.overlay) {
         return false;
      } else {
         this.preset.set("Custom");
         return true;
      }
   }

   public void setAccentHue(float hue) {
      float normalized = (hue % 360.0F + 360.0F) % 360.0F;
      this.accent.set(Color.HSBtoRGB(normalized / 360.0F, 0.78F, 1.0F) & 16777215);
      this.preset.set("Custom");
      this.applyTheme();
   }

   @Override
   protected void onEnable() {
      this.applyTheme();
   }

   @Override
   protected void onDisable() {
      Theme.reset();
   }

   @Override
   public void onTick() {
      this.applyTheme();
   }

   private void applyTheme() {
      MenuTheme menu = this.menuTheme();
      if (menu != null) {
         // HUD und Nebenfenster behalten immer einen dunklen Grund, auch beim hellen End-Theme.
         Theme.apply(this.menuAccent(), menu.hudPanel, menu.hudPanel, menu.hudText, 0xA9A3B0, menu.hudPanel, "Flat");
         return;
      }
      String hue = this.preset.get();
      switch (hue) {
         case "Violet":
            this.overlay.set(525837);
            this.accent.set(11955455);
            this.secondary.set(5977528);
            this.panel.set(1511970);
            this.text.set(15854334);
            this.dimText.set(11707596);
            break;
         case "Crimson":
            this.overlay.set(1050122);
            this.accent.set(16732778);
            this.secondary.set(9184581);
            this.panel.set(1773848);
            this.text.set(16773362);
            this.dimText.set(12953776);
            break;
         case "Emerald":
            this.overlay.set(397323);
            this.accent.set(4843170);
            this.secondary.set(1604450);
            this.panel.set(1055769);
            this.text.set(15335414);
            this.dimText.set(10208949);
            break;
         case "Ocean":
            this.overlay.set(330258);
            this.accent.set(4569599);
            this.secondary.set(2645179);
            this.panel.set(1055015);
            this.text.set(15398655);
            this.dimText.set(10205392);
            break;
         case "Mono":
            this.overlay.set(526344);
            this.accent.set(16777215);
            this.secondary.set(7829367);
            this.panel.set(1381653);
            this.text.set(16777215);
            this.dimText.set(11184810);
            break;
         case "Nightfall":
            this.overlay.set(526349);
            this.accent.set(3530960);
            this.secondary.set(6898118);
            this.panel.set(1315864);
            this.text.set(15263984);
            this.dimText.set(10132142);
      }

      float[] hsb = Color.RGBtoHSB(this.accent.rgb() >> 16 & 0xFF, this.accent.rgb() >> 8 & 0xFF, this.accent.rgb() & 0xFF, null);
      Config.accentHue = hsb[0] * 360.0F;
      Theme.apply(this.accent.rgb(), this.secondary.rgb(), this.panel.rgb(), this.text.rgb(), this.dimText.rgb(), this.overlay.rgb(), this.design.get());
   }
}
