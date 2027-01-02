package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.CombatUtil;
import dev.nightfall.util.InvUtil;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.class_1657;
import net.minecraft.class_1890;
import net.minecraft.class_1893;
import net.minecraft.class_1887;
import net.minecraft.class_6880;
import net.minecraft.class_7924;
import net.minecraft.class_1713;
import net.minecraft.class_1799;
import net.minecraft.class_2338;
import net.minecraft.class_243;
import net.minecraft.class_2246;
import net.minecraft.class_3965;
import net.minecraft.class_7923;

public final class SpawnerProtect extends Module {
   private final NumberSetting radius = this.add(new NumberSetting("Spawner-Suchradius", 12.0, 4.0, 24.0, 1.0));
   private final NumberSetting threatRange = this.add(new NumberSetting("Feind-Reichweite", 12.0, 4.0, 128.0, 1.0));
   private final BoolSetting mineOnThreat = this.add(new BoolSetting("Bei fremdem Spieler abbauen", true));
   private final BoolSetting stashInEnderChest = this.add(new BoolSetting("Spawner in Endertruhe lagern", true));
   private final NumberSetting mineReach = this.add(new NumberSetting("Abbau-Reichweite", 4.5, 2.0, 6.0, 0.1));
   private final BoolSetting swapPickaxe = this.add(new BoolSetting("Silk-Touch-Spitzhacke selbst wählen", true));
   private final Set<class_2338> tracked = new HashSet<>();
   private class_2338 miningTarget;
   private boolean ownsSneak;
   private boolean previousSneak;
   private int ticks;
   private boolean ownsAttack;
   private int blockedTicks;
   private final Map<class_2338, Integer> skipUntil = new HashMap<>();

   public SpawnerProtect() {
      super("Spawner Protect", "Erkennt fremde Spieler, baut Spawner mit deiner ausgeruesteten Silk-Touch-Spitzhacke ab und lagert gedroppte Spawner in der Endertruhe.", Category.MISC);
   }

   @Override
   protected void onEnable() {
      this.tracked.clear();
      this.skipUntil.clear();
      this.miningTarget = null;
      this.ticks = 0;
   }

   @Override
   protected void onDisable() {
      this.releaseSneak();
      this.tracked.clear();
      this.skipUntil.clear();
      this.miningTarget = null;
   }

   @Override
   public void onWorldLeave() {
      this.releaseSneak();
      this.tracked.clear();
      this.skipUntil.clear();
      this.miningTarget = null;
      this.ticks = 0;
   }

   private void releaseSneak() {
      if (this.ownsAttack && mc.field_1690 != null) mc.field_1690.field_1886.method_23481(false);
      this.ownsAttack = false;
      this.blockedTicks = 0;
      if (this.ownsSneak && mc.field_1690 != null) {
         mc.field_1690.field_1832.method_23481(this.previousSneak);
      }
      this.ownsSneak = false;
   }

   private static String itemId(class_1799 stack) {
      if (stack == null || stack.method_7960()) return "";
      return class_7923.field_41178.method_10221(stack.method_7909()).toString();
   }

   private boolean hasHeldPickaxe(class_1657 player) {
      if (this.isSilkPickaxe(player.method_6047())) return true;
      if (!this.swapPickaxe.get()) return false;
      for (int i = 0; i < 9; i++) {
         if (this.isSilkPickaxe(InvUtil.hotbarStack(i))) {
            InvUtil.select(i);
            return true;
         }
      }
      return false;
   }

   private boolean isSilkPickaxe(class_1799 held) {
      String id = itemId(held);
      if (!id.endsWith("_pickaxe") || mc.field_1687 == null) return false;
      class_6880<class_1887> silkTouch = mc.field_1687.method_30349()
         .method_46751(class_7924.field_41265)
         .method_46747(class_1893.field_9099);
      return class_1890.method_8225(silkTouch, held) > 0;
   }

   private void scanSpawners(class_2338 center) {
      int r = this.radius.getInt();
      for (int x = -r; x <= r; x++) {
         for (int y = -r; y <= r; y++) {
            for (int z = -r; z <= r; z++) {
               if (x * x + y * y + z * z > r * r) continue;
               class_2338 pos = center.method_10069(x, y, z);
               if (mc.field_1687.method_22340(pos)
                  && mc.field_1687.method_8320(pos).method_27852(class_2246.field_10260)) {
                  this.tracked.add(pos.method_10062());
               }
            }
         }
      }
      this.tracked.removeIf(pos -> !mc.field_1687.method_8320(pos).method_27852(class_2246.field_10260));
   }

   private class_2338 nearestTracked(class_2338 center) {
      class_2338 best = null;
      double bestDistance = Double.MAX_VALUE;
      for (class_2338 pos : this.tracked) {
         Integer skip = this.skipUntil.get(pos);
         if (skip != null && this.ticks < skip) continue;
         // Nur Spawner, die man wirklich erreicht, sonst haengt das Modul an einem fernen fest.
         double distance = mc.field_1724.method_33571().method_1025(class_243.method_24953(pos));
         if (distance < bestDistance && distance <= this.mineReach.get() * this.mineReach.get()) {
            best = pos;
            bestDistance = distance;
         }
      }
      return best;
   }

   private void mine(class_1657 player, class_2338 pos) {
      if (!this.ownsSneak) {
         this.previousSneak = mc.field_1690.field_1832.method_1434();
         this.ownsSneak = true;
      }
      mc.field_1690.field_1832.method_23481(true);

      class_243 eye = player.method_33571();
      class_243 center = new class_243(pos.method_10263() + 0.5, pos.method_10264() + 0.5, pos.method_10260() + 0.5);
      double dx = center.field_1352 - eye.field_1352;
      double dy = center.field_1351 - eye.field_1351;
      double dz = center.field_1350 - eye.field_1350;
      float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
      float pitch = (float)(-Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
      player.method_36456(yaw);
      player.method_36457(pitch);

      this.miningTarget = pos.method_10062();
      // Abgebaut wird ueber die Angriffstaste: Minecraft setzt den Fortschritt sonst in jedem Tick zurueck.
      boolean aimed = mc.field_1765 instanceof class_3965 hit && hit.method_17777().equals(this.miningTarget);
      if (aimed) {
         this.blockedTicks = 0;
         this.ownsAttack = true;
         mc.field_1690.field_1886.method_23481(true);
      } else {
         if (this.ownsAttack) mc.field_1690.field_1886.method_23481(false);
         this.ownsAttack = false;
         if (++this.blockedTicks > 10) {
            // Etwas steht davor: diesen Spawner kurz auslassen und den naechsten nehmen.
            this.skipUntil.put(this.miningTarget, this.ticks + 60);
            this.miningTarget = null;
            this.blockedTicks = 0;
         }
      }
   }

   private void moveSpawnerItemsToEnderChest(class_1657 player) {
      if (!this.stashInEnderChest.get() || mc.field_1755 == null || player.field_7512 == player.field_7498) return;
      String title = mc.field_1755.method_25440().getString().toLowerCase(Locale.ROOT);
      if (!title.contains("ender")) return;
      for (int slot = 27; slot < player.field_7512.field_7761.size(); slot++) {
         class_1799 stack = player.field_7512.method_7611(slot).method_7677();
         if (itemId(stack).equals("minecraft:spawner")) {
            mc.field_1761.method_2906(player.field_7512.field_7763, slot, 0, class_1713.field_7794, player);
         }
      }
   }

   @Override
   public void onTick() {
      class_1657 player = mc.field_1724;
      if (player == null || mc.field_1687 == null || mc.field_1761 == null || mc.field_1690 == null) return;
      this.moveSpawnerItemsToEnderChest(player);

      if (++this.ticks % 10 == 0) this.scanSpawners(player.method_24515());
      class_1657 threat = CombatUtil.nearestPlayer(this.threatRange.get());
      if (!this.mineOnThreat.get() || threat == null || mc.field_1755 != null || !this.hasHeldPickaxe(player)) {
         this.releaseSneak();
         this.miningTarget = null;
         return;
      }

      if (this.miningTarget != null
         && !mc.field_1687.method_8320(this.miningTarget).method_27852(class_2246.field_10260)) {
         this.tracked.remove(this.miningTarget);
         this.miningTarget = null;
      }
      if (this.miningTarget == null) this.miningTarget = this.nearestTracked(player.method_24515());
      if (this.miningTarget == null) {
         this.releaseSneak();
         return;
      }
      this.mine(player, this.miningTarget);
   }
}
