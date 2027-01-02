package dev.nightfall.util;

import java.util.Locale;
import org.lwjgl.glfw.GLFW;

public final class Keys {
   /** Maustasten stehen als MOUSE + Nummer in den Einstellungen. */
   public static final int MOUSE = 400;
   public static final int COUNT = MOUSE + 8;

   private Keys() {
   }

   public static boolean down(long h, int key) {
      if (key >= MOUSE) return key < COUNT && GLFW.glfwGetMouseButton(h, key - MOUSE) == 1;
      return key >= 0 && key <= 348 && GLFW.glfwGetKey(h, key) == 1;
   }

   public static String name(int k) {
      if (k < 0) {
         return "-";
      } else if (k >= 290 && k <= 301) {
         return "F" + (k - 290 + 1);
      } else {
         return switch (k) {
            case 32 -> "SPACE";
            case 258 -> Lang.t("TAB");
            case 262 -> "RIGHT";
            case 263 -> "LEFT";
            case 264 -> "DOWN";
            case 265 -> "UP";
            case 340 -> "LSHIFT";
            case 341 -> "LCTRL";
            case 342 -> "LALT";
            case 344 -> "RSHIFT";
            case 345 -> "RCTRL";
            case 346 -> "RALT";
            case MOUSE -> Lang.t("Linksklick", "Left click");
            case MOUSE + 1 -> Lang.t("Rechtsklick", "Right click");
            case MOUSE + 2 -> Lang.t("Mausrad-Klick", "Middle click");
            case MOUSE + 3, MOUSE + 4, MOUSE + 5, MOUSE + 6, MOUSE + 7 -> Lang.t("Maustaste ", "Mouse ") + (k - MOUSE + 1);
            default -> {
               String n = GLFW.glfwGetKeyName(k, 0);
               yield n != null ? n.toUpperCase(Locale.ROOT) : "K" + k;
            }
         };
      }
   }

   /** Wartet auf die naechste Taste oder Maustaste, die neu gedrueckt wird. Der Linksklick zaehlt nicht. */
   public static final class Catcher {
      private final boolean[] before = new boolean[COUNT];

      public Catcher(long h) {
         for (int k = 32; k < COUNT; k++) this.before[k] = down(h, k);
      }

      /** -1: noch nichts. */
      public int next(long h) {
         int found = -1;
         for (int k = 32; k < COUNT; k++) {
            boolean now = k != MOUSE && down(h, k);
            if (now && !this.before[k]) found = k;
            this.before[k] = now;
         }
         return found;
      }
   }
}
