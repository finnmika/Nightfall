package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.module.setting.StringSetting;

/** Einstellungen fuer den eigenen Himmel. Gezeichnet wird er in SkyVisualRenderer. */
public final class SkyVisuals extends Module {
   public static final String CUSTOM = "Eigene Farben";
   public static final String IMAGE = "Eigenes Bild";

   /** Farben und Zutaten eines Stils: oben, Mitte, Horizont, unten, Nebel 1, Nebel 2, Nebelmenge, Sterne, Aurora, Himmelskoerper. */
   public record Look(int top, int middle, int horizon, int ground, int cloud1, int cloud2, double clouds, double stars, double aurora, String body) {
   }

   public final ModeSetting style = this.add(new ModeSetting("Himmel", "Galaxie",
      "Galaxie", "Nebula", "Aurora", "Synthwave", "Eclipse", "Planet", "Blutmond", "Sonnenuntergang", "Kirschblüte", "Tiefsee", "Weltraum", CUSTOM, IMAGE));
   public final StringSetting image = this.add(new StringSetting("Bilddatei (config/nightfall/sky)", "himmel.png", 80));
   public final NumberSetting opacity = this.add(new NumberSetting("Himmel-Deckkraft", 1.0, 0.1, 1.0, 0.05));
   public final NumberSetting brightness = this.add(new NumberSetting("Helligkeit", 1.0, 0.1, 3.0, 0.05));
   public final NumberSetting rotation = this.add(new NumberSetting("Rotation", 1.0, 0.0, 30.0, 0.1));
   public final NumberSetting horizonFade = this.add(new NumberSetting("Horizont-Fade", 0.35, 0.0, 1.0, 0.05));
   public final NumberSetting clouds = this.add(new NumberSetting("Nebel-Stärke", 1.0, 0.0, 3.0, 0.05));
   public final NumberSetting cloudSize = this.add(new NumberSetting("Nebel-Größe", 1.0, 0.2, 5.0, 0.1));
   public final NumberSetting stars = this.add(new NumberSetting("Sterne", 700.0, 0.0, 3000.0, 50.0));
   public final NumberSetting starSize = this.add(new NumberSetting("Stern-Größe", 1.0, 0.2, 5.0, 0.1));
   public final NumberSetting twinkle = this.add(new NumberSetting("Stern-Funkeln", 0.6, 0.0, 1.0, 0.05));
   public final NumberSetting meteors = this.add(new NumberSetting("Sternschnuppen pro Minute", 12.0, 0.0, 120.0, 1.0));
   public final NumberSetting aurora = this.add(new NumberSetting("Aurora-Stärke", 1.0, 0.0, 3.0, 0.05));
   public final ModeSetting body = this.add(new ModeSetting("Himmelskörper", "Vom Stil", "Vom Stil", "Keiner", "Mond", "Planet", "Eclipse", "Sonne"));
   public final NumberSetting bodySize = this.add(new NumberSetting("Himmelskörper-Größe", 1.0, 0.1, 5.0, 0.05));
   public final NumberSetting bodyHeight = this.add(new NumberSetting("Himmelskörper-Höhe (Grad)", 28.0, -10.0, 90.0, 1.0));
   public final NumberSetting bodyAngle = this.add(new NumberSetting("Himmelskörper-Richtung (180 = Norden)", 180.0, 0.0, 360.0, 1.0));
   public final ColorSetting bodyColor = this.add(new ColorSetting("Himmelskörper-Farbe", 0xFFFFFF));
   public final BoolSetting bodyOwnColor = this.add(new BoolSetting("Himmelskörper-Farbe benutzen", false));
   public final ColorSetting top = this.add(new ColorSetting("Eigene Farbe oben", 0x0A0626));
   public final ColorSetting middle = this.add(new ColorSetting("Eigene Farbe Mitte", 0x2B1060));
   public final ColorSetting horizon = this.add(new ColorSetting("Eigene Farbe Horizont", 0xB0479A));
   public final ColorSetting cloud1 = this.add(new ColorSetting("Eigene Nebelfarbe 1", 0x8A3DFF));
   public final ColorSetting cloud2 = this.add(new ColorSetting("Eigene Nebelfarbe 2", 0x37D6FF));
   public final ModeSetting quality = this.add(new ModeSetting("Qualität", "Mittel", "Niedrig", "Mittel", "Hoch", "Ultra"));

   public SkyVisuals() {
      super("Custom Sky", "Eigener Himmel mit Verlauf, Nebeln, Sternen, Aurora, Sternschnuppen und Planeten. Auch eigene Farben und eigene Bilder.", Category.VISUALS);
   }

   @Override
   protected void onEnable() {
      // Einschalten laedt auch ein ausgetauschtes eigenes Bild neu.
      dev.nightfall.render.SkyVisualRenderer.invalidate();
   }

   public Look look() {
      return switch (this.style.get()) {
         case "Nebula" -> new Look(0x07021C, 0x1B0A44, 0x3A1550, 0x05030F, 0xC23BFF, 0x3FA9FF, 1.0, 1.0, 0.0, "Keiner");
         case "Aurora" -> new Look(0x020817, 0x06182E, 0x0D3A44, 0x02070D, 0x1B6B6B, 0x23407A, 0.35, 0.9, 1.0, "Mond");
         case "Synthwave" -> new Look(0x0B0326, 0x3A0B5C, 0xFF4FA0, 0x12031F, 0xFF3FB4, 0x5B2BFF, 0.35, 0.6, 0.0, "Synthsonne");
         case "Eclipse" -> new Look(0x05040A, 0x140B14, 0x5A2413, 0x050305, 0x7A2A12, 0x2A1020, 0.45, 0.8, 0.0, "Eclipse");
         case "Planet" -> new Look(0x030512, 0x0B1636, 0x27406E, 0x04060D, 0x3C5FD0, 0x8A4BD0, 0.45, 1.0, 0.0, "Planet");
         case "Blutmond" -> new Look(0x0A0204, 0x2A060B, 0x7A1414, 0x080203, 0x8E1515, 0x3A0A24, 0.6, 0.7, 0.0, "Blutmond");
         case "Sonnenuntergang" -> new Look(0x2A3B78, 0xB4558A, 0xFFB35C, 0x3A2433, 0xFF8A6B, 0xFFD9A0, 0.7, 0.12, 0.0, "Sonne");
         case "Kirschblüte" -> new Look(0x6F7FD6, 0xE8A0D0, 0xFFE0E8, 0x6A4560, 0xFFFFFF, 0xFFB6DC, 0.75, 0.1, 0.0, "Mond");
         case "Tiefsee" -> new Look(0x010A18, 0x03304A, 0x0A7C8C, 0x010610, 0x12B5B5, 0x0B4F9E, 0.8, 0.35, 0.45, "Keiner");
         case "Weltraum" -> new Look(0x000003, 0x02030A, 0x05070F, 0x000002, 0x1A2140, 0x2A1838, 0.35, 1.8, 0.0, "Planet");
         case CUSTOM -> new Look(this.top.rgb(), this.middle.rgb(), this.horizon.rgb(), dark(this.horizon.rgb()), this.cloud1.rgb(), this.cloud2.rgb(), 1.0, 1.0, 0.0, "Keiner");
         case IMAGE -> new Look(0, 0, 0, 0, 0x6B5BFF, 0x37D6FF, 0.0, 0.0, 0.0, "Keiner");
         default -> new Look(0x03010F, 0x120A33, 0x2A1746, 0x04020B, 0xE08BFF, 0x5E8CFF, 0.6, 1.4, 0.0, "Galaxie");
      };
   }

   private static int dark(int rgb) {
      return (rgb >> 16 & 255) / 6 << 16 | (rgb >> 8 & 255) / 6 << 8 | (rgb & 255) / 6;
   }

   /** Aendert sich dieser Text, muss die Kuppel neu berechnet werden. */
   public String signature() {
      Look look = this.look();
      return this.style.get() + '|' + look + '|' + this.image.get() + '|' + this.brightness.get() + '|' + this.clouds.get() + '|'
         + this.cloudSize.get() + '|' + this.quality.get();
   }

   public int columns() {
      return switch (this.quality.get()) {
         case "Niedrig" -> 64;
         case "Hoch" -> 160;
         case "Ultra" -> 224;
         default -> 112;
      };
   }
}
