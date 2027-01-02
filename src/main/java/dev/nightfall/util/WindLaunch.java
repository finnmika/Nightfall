package dev.nightfall.util;

import net.minecraft.class_1268;
import net.minecraft.class_1802;
import net.minecraft.class_310;
import net.minecraft.class_746;

/** Kurzer Ablauf: nach unten schauen, springen, Windcharge auf den Boden werfen, Blick und Slot zurueckstellen. */
public final class WindLaunch {
   private static int step = -1;
   private static int delay = 1;
   private static int previousSlot = -1;
   private static float yaw;
   private static float pitch;

   private WindLaunch() {
   }

   public static boolean isActive() {
      return step >= 0;
   }

   public static void start(int ticksUntilThrow) {
      class_310 mc = class_310.method_1551();
      class_746 player = mc.field_1724;
      if (isActive() || player == null || mc.field_1761 == null || mc.field_1755 != null) return;
      int slot = InvUtil.ensureHotbar(class_1802.field_49098);
      if (slot < 0) {
         NotificationCenter.push(Lang.t("Windcharge"), Lang.t("Keine Windcharge im Inventar"));
         return;
      }
      previousSlot = InvUtil.selected();
      yaw = player.method_36454();
      pitch = player.method_36455();
      InvUtil.select(slot);
      player.method_36457(90.0F);
      if (player.method_24828()) player.method_6043();
      delay = Math.max(0, ticksUntilThrow);
      step = 0;
      if (delay == 0) throwCharge(mc, player);
   }

   private static void throwCharge(class_310 mc, class_746 player) {
      player.method_36457(90.0F);
      mc.field_1761.method_2919(player, class_1268.field_5808);
      player.method_6104(class_1268.field_5808);
   }

   public static void tick() {
      if (step < 0) return;
      class_310 mc = class_310.method_1551();
      class_746 player = mc.field_1724;
      if (player == null || mc.field_1761 == null || !player.method_5805()) {
         step = -1;
         return;
      }
      step++;
      if (step < delay) {
         player.method_36457(90.0F);
      } else if (step == delay && delay > 0) {
         throwCharge(mc, player);
      } else if (step > delay) {
         player.method_36456(yaw);
         player.method_36457(pitch);
         if (previousSlot >= 0) InvUtil.select(previousSlot);
         step = -1;
      }
   }
}
