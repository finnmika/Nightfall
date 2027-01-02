package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.CombatUtil;
import dev.nightfall.util.InvUtil;
import net.minecraft.class_1713;
import net.minecraft.class_1799;
import net.minecraft.class_239;
import net.minecraft.class_3489;
import net.minecraft.class_3965;
import net.minecraft.class_1657;
import net.minecraft.class_1802;
import net.minecraft.class_746;

public final class AutoShield extends Module {
   private final NumberSetting range = this.add(new NumberSetting("Nur bei Gegner in (Blöcke, 0 = immer)", 6.0, 0.0, 64.0, 1.0));
   private final BoolSetting equip = this.add(new BoolSetting("Schild in die Nebenhand legen", false));
   private boolean ownsUseKey;
   private boolean previousUsePressed;

   public AutoShield() {
      super("Auto Shield", "Hält den Schild in der Nebenhand hoch, sobald ein Gegner nah ist. Nur mit Schwert, Axt, Streitkolben oder leerer Hand.", Category.COMBAT);
   }

   /** Compatibility hook for the existing network mixin; blocking is now continuous. */
   public void onAttackAnimation(class_1657 attacker) {
   }

   private boolean hasOffhandShield(class_746 player) {
      return player.method_6079().method_31574(class_1802.field_8255);
   }

   /** Die Benutzen-Taste gilt zuerst fuer die Haupthand: Essen, Bloecke oder Perlen duerfen dabei nicht benutzt werden. */
   private boolean mainHandIsSafe(class_746 player) {
      class_1799 main = player.method_6047();
      if (mc.field_1765 instanceof class_3965 hit && hit.method_17783() == class_239.class_240.field_1332 && mc.field_1687 != null
         && player.method_33571().method_1025(hit.method_17784()) < 36.0) return main.method_31573(class_3489.field_42611) || main.method_31574(class_1802.field_49814);
      return main.method_7960() || main.method_31573(class_3489.field_42611) || main.method_31573(class_3489.field_42612)
         || main.method_31574(class_1802.field_49814);
   }

   private boolean threatened() {
      return this.range.get() <= 0.0 || CombatUtil.nearestPlayer(this.range.get()) != null;
   }

   private void equipShield(class_746 player) {
      if (mc.field_1761 == null || player.field_7512 != player.field_7498 || !player.method_6079().method_7960()) return;
      int slot = InvUtil.findInventory(class_1802.field_8255);
      if (slot < 0) return;
      // 40 ist im Spieler-Inventar die Nebenhand; Hotbar-Plaetze liegen dort bei 36 bis 44.
      mc.field_1761.method_2906(player.field_7498.field_7763, slot < 9 ? slot + 36 : slot, 40, class_1713.field_7791, player);
   }

   @Override
   public void onTick() {
      class_746 player = mc.field_1724;
      if (player != null && this.equip.get() && mc.field_1755 == null && !this.hasOffhandShield(player)) this.equipShield(player);
      if (player != null && mc.field_1690 != null && mc.field_1755 == null && this.hasOffhandShield(player)
         && this.mainHandIsSafe(player) && this.threatened()) {
         if (!this.ownsUseKey) {
            this.previousUsePressed = mc.field_1690.field_1904.method_1434();
            this.ownsUseKey = true;
         }
         mc.field_1690.field_1904.method_23481(true);
      } else {
         this.release();
      }
   }

   private void release() {
      if (this.ownsUseKey && mc.field_1690 != null) {
         mc.field_1690.field_1904.method_23481(this.previousUsePressed);
      }

      this.ownsUseKey = false;
   }

   private void resetState() {
      this.release();
   }

   @Override
   protected void onDisable() {
      this.resetState();
   }

   @Override
   public void onWorldLeave() {
      this.resetState();
   }
}
