package dev.nightfall.modules;

import dev.nightfall.gui.MenuTheme;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.MapSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.module.setting.Setting;
import dev.nightfall.util.Lang;
import dev.nightfall.util.Theme;
import java.util.List;

/** Aussehen und Sprache des Menues. Eingestellt wird alles auf der Seite "Menue". */
public final class GUITheme extends Module {
   private final ModeSetting language = this.own(new ModeSetting("Sprache", "Deutsch", "Deutsch", "English"));
   private final ModeSetting design = this.own(new ModeSetting("Menü-Theme", "Steampunk", MenuTheme.names()));
   private final ModeSetting font = this.own(new ModeSetting("Schriftart", "Pixel", "Pixel", "Block", "Rund", "Klar", "Technik", "Minecraft"));
   private final NumberSetting textSize = this.add(new NumberSetting("Textgröße (%)", 100.0, 80.0, 140.0, 5.0));
   private final NumberSetting itemSize = this.add(new NumberSetting("Item-Größe (%)", 100.0, 75.0, 150.0, 25.0));
   private final NumberSetting rounding = this.add(new NumberSetting("Rundung", 8.0, 0.0, 12.0, 1.0));
   private final NumberSetting spacing = this.add(new NumberSetting("Abstand", 4.0, 2.0, 10.0, 1.0));
   private final NumberSetting menuSize = this.add(new NumberSetting("Menügröße (%)", 100.0, 70.0, 105.0, 5.0));
   private final NumberSetting opacity = this.add(new NumberSetting("Deckkraft (%)", 100.0, 60.0, 100.0, 5.0));
   private final BoolSetting ownAccent = this.add(new BoolSetting("Eigene Akzentfarbe", false));
   private final ColorSetting accent = this.add(new ColorSetting("Menü-Akzent", 0x2FBF71));
   private final BoolSetting frame = this.add(new BoolSetting("Block-Rahmen", true));
   private final BoolSetting background = this.add(new BoolSetting("Block-Hintergrund", true));
   private final BoolSetting decor = this.add(new BoolSetting("Deko im Hintergrund", true));
   private final BoolSetting animation = this.add(new BoolSetting("Animationen", true));
   private final BoolSetting shadow = this.add(new BoolSetting("Textschatten", false));
   /** Eigene Bloecke und Items: "Nether/back" -> Block, "Nether/tab/Combat" und "module/Fly" -> Item. */
   private final MapSetting changes = this.add(new MapSetting("Eigene Blöcke und Items"));
   private MenuTheme look;
   private String stamp = "";

   public GUITheme() {
      super("Menu Design", "Aussehen und Sprache vom Menü.", Category.VISUALS);
      this.setEnabled(true);
   }

   /** So sieht das Menue gerade aus. */
   public MenuTheme look() {
      int own = this.ownAccent.get() ? this.accent.rgb() : -1;
      String now = this.design.get() + "|" + own + "|" + this.changes.get();
      if (this.look == null || !now.equals(this.stamp)) {
         this.stamp = now;
         this.look = MenuTheme.build(this.design.get(), this.changes.get(), own);
      }
      return this.look;
   }

   /** Beim Oeffnen eines Fensters: Vielleicht gilt inzwischen ein anderes Texturenpaket. */
   public void refresh() {
      dev.nightfall.gui.BlockTexture.forget();
      this.look = null;
   }

   /** Ein anderes Design mit seinen eigenen Bloecken, fuer das kleine Bild auf der Menue-Seite. */
   public MenuTheme preview(String name) {
      return MenuTheme.build(name, this.changes.get(), this.ownAccent.get() ? this.accent.rgb() : -1);
   }

   /** Aendert sich, sobald sich irgendetwas am Aussehen aendert. */
   public String stamp() {
      return this.stamp;
   }

   public String menuFont() { return this.font.get(); }
   public float textScale() { return this.textSize.get().floatValue() / 100.0F; }
   public float itemScale() { return this.itemSize.get().floatValue() / 100.0F; }
   public int rounding() { return this.rounding.getInt(); }
   public int spacing() { return this.spacing.getInt(); }
   public float menuScale() { return this.menuSize.get().floatValue() / 100.0F; }
   public int menuAlpha() { return Math.round(this.opacity.get().floatValue() * 2.55F); }
   public boolean blockFrame() { return this.frame.get(); }
   public boolean blockBackground() { return this.background.get(); }
   public boolean decor() { return this.decor.get(); }
   public boolean menuAnimation() { return this.animation.get(); }
   public boolean textShadow() { return this.shadow.get(); }
   public ModeSetting language() { return this.language; }
   public ModeSetting design() { return this.design; }

   // ---------------------------------------------------------------- Eigene Bloecke und Items

   public void choose(MenuTheme.Part part, MenuTheme.Choice choice) {
      this.changes.put(this.design.get() + "/" + part.key, choice == null || choice.block().isEmpty() ? null : choice.text());
   }

   /** key: "logo", "tab/Combat" oder "module/Fly". Modul-Symbole gelten fuer alle Designs. */
   public void icon(String key, String item) {
      this.changes.put(key.startsWith("module/") ? key : this.design.get() + "/" + key, item);
   }

   public boolean changed(String key) {
      return this.changes.get(key.startsWith("module/") ? key : this.design.get() + "/" + key) != null;
   }

   /** Groesse, Schrift und alle eigenen Bloecke dieses Designs zurueck auf Anfang. Sprache und Design bleiben. */
   public void resetMenu() {
      for (Setting<?> setting : this.getSettings()) if (setting != this.language && setting != this.design) setting.reset();
      this.changes.removeAll(this.design.get() + "/");
      this.changes.removeAll("module/");
   }

   /** Einstellungen fuer Schrift, Groesse und Rand, in der Reihenfolge der Seite. */
   public List<Setting<?>> pageSettings() {
      return List.of(this.font, this.textSize, this.itemSize, this.menuSize, this.rounding, this.spacing, this.opacity, this.ownAccent, this.accent,
         this.background, this.decor, this.frame, this.animation, this.shadow);
   }

   // ---------------------------------------------------------------- Anzeigen im Spiel

   @Override
   protected void onEnable() {
      this.apply();
   }

   @Override
   protected void onDisable() {
      // Ohne dieses Modul gaebe es kein Menue, deshalb bleibt es an.
      this.setEnabled(true);
   }

   @Override
   public void onTick() {
      this.apply();
   }

   /** Sprache und Farben gelten auch fuer alle Anzeigen im Spiel. Sie behalten immer einen dunklen Grund. */
   public void apply() {
      Lang.setEnglish(this.language.is("English"));
      int[] hud = MenuTheme.hud(this.design.get());
      Theme.apply(this.ownAccent.get() ? this.accent.rgb() : hud[2], hud[1], hud[0]);
   }
}
