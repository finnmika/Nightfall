package dev.nightfall.modules;

import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.BoolSetting;

/** Ein Anker auf Tastendruck. */
public final class AutoAnchor extends AnchorCombo {
   private final BoolSetting always = this.add(new BoolSetting("Ohne Taste von allein", false));

   public AutoAnchor() {
      super("Auto Anchor", "Setzt auf Tastendruck einen Anker neben den Gegner, stellt Glowstone als Schutz zwischen dich und den Anker, lädt ihn und zündet ihn.", 1, 66);
   }

   @Override
   protected boolean alone() {
      return this.always.get() || ModuleManager.get(AutoPvp.class).runsAnchor();
   }
}
