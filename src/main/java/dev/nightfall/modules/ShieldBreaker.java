package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Aim;
import dev.nightfall.util.CombatUtil;
import dev.nightfall.util.InvUtil;
import net.minecraft.class_1657;
import net.minecraft.class_1743;
import net.minecraft.class_1799;

/** Nimmt bei blockenden Gegnern sichtbar die Axt in die Hand, bricht den Schild und wechselt danach zurueck. */
public final class ShieldBreaker extends Module {
   private final NumberSetting range = this.add(new NumberSetting("Reichweite", 3.0, 2.0, 6.0, 0.1));
   private final BoolSetting onlyLookedAt = this.add(new BoolSetting("Nur angeschautes Ziel", true));
   private final BoolSetting turn = this.add(new BoolSetting("Gegner anschauen", false));
   private final NumberSetting before = this.add(new NumberSetting("Axt halten vor dem Schlag (Ticks)", 1.0, 1.0, 20.0, 1.0));
   private final NumberSetting after = this.add(new NumberSetting("Axt halten nach dem Schlag (Ticks)", 5.0, 0.0, 40.0, 1.0));
   private final BoolSetting fromInventory = this.add(new BoolSetting("Axt auch aus dem Inventar holen", true));
   private final BoolSetting back = this.add(new BoolSetting("Danach zurückwechseln", true));
   private final NumberSetting delay = this.add(new NumberSetting("Angriffsintervall (Ticks)", 3.0, 1.0, 12.0, 1.0));
   private int previousSlot = -1;
   private int axeSlot = -1;
   private int holding;
   private int cooldown;
   private boolean struck;
   private class_1657 target;

   public ShieldBreaker() {
      super("ShieldBreaker", "Nimmt bei blockenden Gegnern wirklich die Axt in die Hand, bricht den Schild und wechselt danach zurück.", Category.COMBAT);
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1761 == null || mc.field_1755 != null) {
         this.finish();
         return;
      }
      if (this.axeSlot < 0) {
         if (this.cooldown > 0) {
            this.cooldown--;
            return;
         }
         class_1657 found = this.onlyLookedAt.get() ? mc.field_1692 instanceof class_1657 looked ? looked : null : CombatUtil.nearestPlayer(this.range.get() + 2.0);
         if (!this.valid(found)) return;
         int slot = this.findAxe();
         if (slot < 0) return;
         this.target = found;
         this.previousSlot = InvUtil.selected();
         this.axeSlot = slot;
         this.holding = 0;
         this.struck = false;
         // Meldet den Wechsel sofort dem Server: alle sehen die Axt, und der Schlag zaehlt als Axtschlag.
         InvUtil.select(slot);
         if (this.turn.get()) Aim.look(Aim.center(found));
         return;
      }

      if (InvUtil.selected() != this.axeSlot) {
         // Du hast selbst gewechselt, dann bleibt es dabei.
         this.previousSlot = -1;
         this.finish();
         return;
      }
      this.holding++;
      if (!this.struck) {
         if (!this.valid(this.target)) {
            this.finish();
            return;
         }
         if (this.turn.get()) Aim.look(Aim.center(this.target));
         if (this.holding < this.before.getInt()) return;
         Aim.attack(this.target);
         this.struck = true;
         this.holding = 0;
      } else if (this.holding >= this.after.getInt()) {
         this.finish();
      }
   }

   private boolean valid(class_1657 player) {
      return player != null && player != mc.field_1724 && player.method_5805() && player.method_6039() && !CombatUtil.isFriend(player)
         && Aim.reachTo(player) <= this.range.get() && mc.field_1724.method_6057(player);
   }

   private int findAxe() {
      for (int i = 0; i < 9; i++) if (InvUtil.hotbarStack(i).method_7909() instanceof class_1743) return i;
      if (!this.fromInventory.get()) return -1;
      for (int i = 9; i < 36; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (stack.method_7909() instanceof class_1743) return InvUtil.ensureHotbar(stack.method_7909());
      }
      return -1;
   }

   private void finish() {
      if (this.axeSlot >= 0) {
         if (this.back.get() && this.previousSlot >= 0 && mc.field_1724 != null && InvUtil.selected() == this.axeSlot) InvUtil.select(this.previousSlot);
         this.cooldown = this.delay.getInt();
      }
      this.previousSlot = -1;
      this.axeSlot = -1;
      this.target = null;
      this.struck = false;
   }

   @Override
   protected void onDisable() {
      this.finish();
      this.cooldown = 0;
   }

   @Override
   public void onWorldLeave() {
      this.previousSlot = -1;
      this.axeSlot = -1;
      this.target = null;
      this.cooldown = 0;
   }
}
