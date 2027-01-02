package dev.nightfall.util;

/** Farben der Anzeigen im Spiel. Sie kommen vom Design des Menues. */
public final class Theme {
   public static int BG_DIM = 0x8C080810;
   public static int PANEL = 0xE62A1C14;
   public static int ACCENT = 0xFFD9804F;
   public static int ACCENT_DIM = 0xFF8C5433;
   public static int TEXT = 0xFFF6E7CB;
   public static int TEXT_DIM = 0xFFA9A3B0;
   public static int MAP_BG = 0x2A1C14;
   public static int HUD_PANEL = 0xD92A1C14;
   public static final int[] PALETTE = new int[]{3530960, 9133302, 15680580, 2278750, 3900150, 16096779, 15485081, 16777215};

   private Theme() {
   }

   public static void apply(int accent, int panel, int text) {
      ACCENT = 0xFF000000 | accent & 0xFFFFFF;
      ACCENT_DIM = 0xFF000000 | lerp(accent & 0xFFFFFF, panel & 0xFFFFFF, 0.45F);
      PANEL = 0xE6000000 | panel & 0xFFFFFF;
      HUD_PANEL = 0xD9000000 | panel & 0xFFFFFF;
      MAP_BG = panel & 0xFFFFFF;
      BG_DIM = 0x8C000000 | lerp(panel & 0xFFFFFF, 0, 0.6F);
      TEXT = 0xFF000000 | text & 0xFFFFFF;
   }

   public static int withAlpha(int rgb, int a) {
      return a << 24 | rgb & 0xFFFFFF;
   }

   public static int lerp(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = (int)((a >> 16 & 0xFF) * (1.0F - t) + (b >> 16 & 0xFF) * t);
      int g = (int)((a >> 8 & 0xFF) * (1.0F - t) + (b >> 8 & 0xFF) * t);
      int bl = (int)((a & 0xFF) * (1.0F - t) + (b & 0xFF) * t);
      return r << 16 | g << 8 | bl;
   }
}
