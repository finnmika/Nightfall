package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Aim;
import dev.nightfall.util.CombatUtil;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1531;
import net.minecraft.class_1569;
import net.minecraft.class_1657;
import net.minecraft.class_243;
import net.minecraft.class_3966;

/**
 * Module drehen den Spieler ganz normal, das eigene Bild bleibt dabei stehen. Die Arbeit macht {@link CalmCamera};
 * danach wird der Spieler wieder dorthin gedreht, wo das Bild hinschaut. Ein Klick trifft ausserdem den Gegner neben mir, auch wenn das Crosshair woanders ist.
 */
public final class SilentAim extends Module {
   private final BoolSetting outline = this.add(new BoolSetting("Blockrahmen dabei ausblenden", true));
   private final BoolSetting hand = this.add(new BoolSetting("Hand ruhig halten", true));
   private final NumberSetting release = this.add(new NumberSetting("Danach zurückdrehen nach (Ticks)", 5.0, 2.0, 20.0, 1.0));

   private final BoolSetting hit = this.add(new BoolSetting("Beim Klicken Gegner neben mir treffen", true));
   private final NumberSetting angle = this.add(new NumberSetting("Treffer-Winkel um mein Crosshair (Grad)", 180.0, 10.0, 180.0, 5.0));
   private final BoolSetting weaponOnly = this.add(new BoolSetting("Nur mit Waffe in der Hand", true));
   private final BoolSetting mobs = this.add(new BoolSetting("Auch Monster treffen", true));
   private class_1309 target;
   private boolean turned;

   public SilentAim() {
      super("Silent Aim", "Module zielen, setzen und schlagen ganz normal, aber dein Bild und dein Crosshair bewegen sich nicht. Klickst du, wird ein Gegner neben dir auch dann getroffen, wenn du woanders hinschaust.", Category.COMBAT);
      ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
         if (clicks <= 0 || this.target != null) return this.target != null;
         class_1309 found = pick();
         if (found == null) return false;
         // Jetzt hindrehen, im naechsten Tick schlagen, wie bei allen Modulen.
         this.target = found;
         this.turned = false;
         Aim.look(Aim.center(found));
         return true;
      });
   }

   private static SilentAim get() {
      return ModuleManager.get(SilentAim.class);
   }

   public static boolean on() {
      SilentAim module = get();
      return module != null && module.isEnabled();
   }

   /** Gegner, den ein Klick treffen soll, obwohl das Crosshair woanders ist. Sonst null. */
   static class_1309 pick() {
      SilentAim m = get();
      if (m == null || !m.isEnabled() || !m.hit.get() || mc.field_1724 == null || mc.field_1687 == null || mc.field_1755 != null) return null;
      // Was man normal anvisiert, trifft Minecraft selbst.
      if (mc.field_1765 instanceof class_3966 || m.weaponOnly.get() && !weapon(mc.field_1724.method_6047().method_7909().toString())) return null;
      class_243 eye = mc.field_1724.method_33571(), view = CalmCamera.view();
      boolean walls = ModuleManager.get(GhostHand.class).isEnabled();
      class_1309 best = null;
      double bestScore = Double.MAX_VALUE;
      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (entity == mc.field_1724 || !(entity instanceof class_1309 living) || living instanceof class_1531 || !living.method_5805()) continue;
         boolean player = living instanceof class_1657;
         if (player ? ((class_1657)living).method_7325() || CombatUtil.isFriend((class_1657)living) : !m.mobs.get() || !(living instanceof class_1569)) continue;
         double distance = Aim.reachTo(living);
         if (distance > mc.field_1724.method_55755() || !walls && !mc.field_1724.method_6057(living)) continue;
         class_243 way = Aim.center(living).method_1020(eye);
         double off = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, way.method_1026(view) / Math.max(1.0E-6, way.method_1033())))));
         if (off > m.angle.get()) continue;
         // Spieler vor Monstern, dann wer naeher am Crosshair und naeher an mir ist.
         double score = (player ? 0.0 : 1000.0) + off + distance * 20.0;
         if (score >= bestScore) continue;
         bestScore = score;
         best = living;
      }
      return best;
   }

   private static boolean weapon(String id) {
      return id.endsWith("_sword") || id.endsWith("_axe") || id.endsWith("mace") || id.endsWith("trident") || id.endsWith("_spear");
   }

   @Override
   public void onTick() {
      class_1309 enemy = this.target;
      this.target = null;
      if (enemy == null) this.turned = false;
      if (enemy == null || mc.field_1724 == null || mc.field_1687 == null || mc.field_1761 == null || mc.field_1755 != null || TapCombo.anyRunning()) return;
      if (!enemy.method_5805() || enemy.method_31481() || Aim.reachTo(enemy) > mc.field_1724.method_55755()) {
         this.turned = false;
         return;
      }
      if (!this.turned) {
         // Der Klick kam in diesem Tick, der Blick ist noch nicht beim Server.
         this.turned = true;
         this.target = enemy;
         return;
      }
      this.turned = false;
      Aim.look(Aim.center(enemy));
      Aim.attack(enemy);
      CalmCamera.release();
   }

   @Override
   protected void onDisable() {
      this.target = null;
      this.turned = false;
   }

   @Override
   public void onWorldLeave() {
      this.target = null;
      this.turned = false;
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
