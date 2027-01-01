package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;

/**
 * Module drehen den Spieler ganz normal, das eigene Bild bleibt dabei stehen. Die Arbeit macht {@link CalmCamera};
 * danach wird der Spieler wieder dorthin gedreht, wo das Bild hinschaut. Reine Anzeige, am Zielen aendert sich nichts.
 */
public final class SilentAim extends Module {
   private final BoolSetting outline = this.add(new BoolSetting("Blockrahmen dabei ausblenden", true));
   private final BoolSetting hand = this.add(new BoolSetting("Hand ruhig halten", true));
   private final NumberSetting release = this.add(new NumberSetting("Danach zurückdrehen nach (Ticks)", 5.0, 2.0, 20.0, 1.0));

   public SilentAim() {
      super("Silent Aim", "Module zielen, setzen und schlagen ganz normal, aber dein Bild und dein Crosshair bewegen sich nicht. Gilt nur für deine Ansicht.", Category.COMBAT);
   }

   private static SilentAim get() {
      return ModuleManager.get(SilentAim.class);
   }

   public static boolean on() {
      SilentAim module = get();
      return module != null && module.isEnabled();
   }

   static int releaseTicks() {
      return get().release.getInt();
   }

   static boolean calmHand() {
      return on() && get().hand.get();
   }

   public static boolean hidesOutline() {
      return on() && get().outline.get() && CalmCamera.active();
   }
}
