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
import net.minecraft.class_1802;
import net.minecraft.class_238;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_3959;
import net.minecraft.class_3965;
import net.minecraft.class_3966;
import net.minecraft.class_746;

/**
 * Springe, falle oder fliege ich gerade auf einen Gegner zu, trifft mein Klick ihn, auch wenn mein Fadenkreuz woanders ist.
 * Hindrehen, schlagen und zurueckdrehen passieren in einem einzigen Tick, dazwischen wird kein Bild gezeichnet.
 * Nach dem Schlag ist es bis zum naechsten Sprung aus. Blick und Bewegung gehoeren davor und danach ganz dem Spieler.
 */
public final class SilentAim extends Module {
   private final NumberSetting near = this.add(new NumberSetting("Abstand beim Zuspringen", 5.0, 3.0, 8.0, 0.5));
   private final BoolSetting dive = this.add(new BoolSetting("Auch im Fall und mit Elytra", true));
   private final NumberSetting early = this.add(new NumberSetting("Zu früher Klick wartet (Ticks)", 10.0, 0.0, 30.0, 1.0));
   private final NumberSetting angle = this.add(new NumberSetting("Treffer-Winkel um mein Crosshair (Grad)", 180.0, 10.0, 180.0, 5.0));
   private final BoolSetting weaponOnly = this.add(new BoolSetting("Nur mit Waffe in der Hand", true));
   private final BoolSetting mobs = this.add(new BoolSetting("Auch Monster treffen", true));

   private class_1309 target;
   /** So viele Ticks gilt der Klick noch. */
   private int waiting;
   private double reach;
   /** Ein Modul hat das Ziel gewaehlt, nicht mein Klick. */
   private boolean ordered;
   private boolean turned;
   /** In diesem Sprung wurde schon geschlagen. */
   private boolean used;
   private double lastUp;
   private float ownYaw;
   private float ownPitch;
   private float turnedYaw;
   private float turnedPitch;
   private float handYaw;
   private float handPitch;
   private float headYaw;

   public SilentAim() {
      super("Silent Aim", "Springst, fällst oder fliegst du auf einen Gegner zu, trifft dein Klick ihn, auch wenn du woanders hinschaust. Danach ist es sofort wieder aus.", Category.COMBAT);
      ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
         if (clicks <= 0 || this.turned || this.target != null && !this.ordered) return this.target != null;
         class_1309 found = pick();
         if (found == null) return false;
         // Hoert eine Kombi auf meinen Schlag, macht sie ihn selbst.
         if (TapCombo.clicked(found)) return true;
         this.target = found;
         this.ordered = false;
         this.waiting = this.early.getInt();
         this.reach = player.method_55755();
         if (this.due()) this.turn();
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

   // ------------------------------------------------------------------ Wann es gilt

   private static boolean inAir() {
      class_746 me = mc.field_1724;
      return !me.method_24828() && !me.method_5799() && !me.method_6101() && !me.method_5765() && !me.method_31549().field_7479;
   }

   private static class_243 motion(class_1297 entity) {
      return new class_243(entity.method_23317() - entity.field_6014, entity.method_23318() - entity.field_6036, entity.method_23321() - entity.field_5969);
   }

   /** Bewege ich mich in der Luft auf ihn zu? */
   private boolean heading(class_1309 enemy) {
      class_746 me = mc.field_1724;
      class_243 speed = me.method_18798().method_1020(motion(enemy)), way = Aim.center(enemy).method_1020(me.method_33571());
      double distance = Aim.reachTo(enemy), flat = Math.max(0.3, Math.hypot(way.field_1352, way.field_1350));
      double closing = (speed.field_1352 * way.field_1352 + speed.field_1350 * way.field_1350) / flat;
      // Gesprungen: Er ist nah, und es geht zu ihm hin. Direkt neben ihm reicht, dass ich nicht wegspringe.
      if (distance <= this.near.get() && closing > (distance <= 3.0 ? -0.06 : 0.06)) return true;
      if (!this.dive.get()) return false;
      // Im Fall oder Flug: Wo bin ich ihm am naechsten, und komme ich dort an ihn heran?
      double square = speed.method_1027();
      if (square < 0.25) return false;
      double time = way.method_1026(speed) / square;
      if (time < -1.0 || time > 25.0) return false;
      return way.method_1020(speed.method_1021(Math.max(0.0, time))).method_1033() < 5.5;
   }

   /** Der Gegner, auf den ich gerade zuspringe, zufalle oder zufliege, wenn mein Fadenkreuz nicht auf ihm ist. Sonst null. */
   static class_1309 pick() {
      SilentAim m = get();
      if (m == null || !m.isEnabled() || m.used || mc.field_1724 == null || mc.field_1687 == null || mc.field_1755 != null) return null;
      if (!inAir() || FreecamController.isActive() || TapCombo.anyRunning()) return null;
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
         if (!m.heading(living) || !walls && !mc.field_1724.method_6057(living)) continue;
         class_243 way = Aim.center(living).method_1020(eye);
         double off = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, way.method_1026(view) / Math.max(1.0E-6, way.method_1033())))));
         if (off > m.angle.get()) continue;
         // Spieler vor Monstern, dann wer naeher am Crosshair und naeher an mir ist.
         double score = (player ? 0.0 : 1000.0) + off + Aim.reachTo(living) * 20.0;
         if (score >= bestScore) continue;
         bestScore = score;
         best = living;
      }
      return best;
   }

   private static boolean weapon(String id) {
      return id.endsWith("_sword") || id.endsWith("_axe") || id.endsWith("mace") || id.endsWith("trident") || id.endsWith("_spear");
   }

   // ------------------------------------------------------------------ Fuer andere Module

   /** Ein Modul zielt auf ihn, waehrend ich auf ihn zuspringe: Dann dreht es sich nicht selbst, sondern nimmt strike. */
   static boolean covers(class_1309 enemy) {
      return on() && mc.field_1724 != null && inAir() && get().heading(enemy);
   }

   /** Trifft ihn, sobald ich nah genug bin. Muss jeden Tick wiederholt werden. */
   static void strike(class_1309 enemy, double reach) {
      SilentAim m = get();
      if (m.used || m.turned || m.target != null && !m.ordered) return;
      m.target = enemy;
      m.ordered = true;
      m.waiting = 1;
      m.reach = reach;
   }

   // ------------------------------------------------------------------ Der Schlag

   /** Abstand vom Auge zu seiner Hitbox in so vielen Ticks. */
   private double reachIn(int ticks) {
      class_746 me = mc.field_1724;
      class_243 feet = new class_243(me.method_23317(), me.method_23318(), me.method_23321()), next = feet.method_1019(me.method_18798().method_1021(ticks));
      // Auf dem Boden ist Schluss.
      class_3965 ground = mc.field_1687.method_17742(new class_3959(feet, next, class_3959.class_3960.field_17558, class_3959.class_242.field_1348, me));
      if (ground.method_17783() == class_239.class_240.field_1332) next = ground.method_17784();
      class_243 eye = me.method_33571().method_1019(next.method_1020(feet));
      class_238 b = this.target.method_5829().method_997(motion(this.target).method_1021(ticks));
      double dx = Math.max(0.0, Math.max(b.field_1323 - eye.field_1352, eye.field_1352 - b.field_1320));
      double dy = Math.max(0.0, Math.max(b.field_1322 - eye.field_1351, eye.field_1351 - b.field_1325));
      double dz = Math.max(0.0, Math.max(b.field_1321 - eye.field_1350, eye.field_1350 - b.field_1324));
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   /** Bin ich nach der Bewegung dieses Ticks nah genug? */
   private boolean due() {
      if (this.reachIn(1) > this.reach) return false;
      class_746 me = mc.field_1724;
      // Beim Gleiten zaehlt der Fall fuer die Mace nicht. Dann wartet der Schlag, bis die Elytra aus ist, oder bis zur letzten Gelegenheit.
      return !me.method_6128() || !me.method_6047().method_31574(class_1802.field_49814) || this.reachIn(2) > this.reach;
   }

   private void turn() {
      class_746 me = mc.field_1724;
      this.ownYaw = me.method_36454();
      this.ownPitch = me.method_36455();
      this.handYaw = me.field_3932;
      this.handPitch = me.field_3916;
      this.headYaw = me.field_6241;
      // Nach der Bewegung soll der Blick genau auf ihm liegen.
      Aim.look(Aim.center(this.target).method_1019(motion(this.target)).method_1020(me.method_18798()));
      this.turnedYaw = me.method_36454();
      this.turnedPitch = me.method_36455();
      this.turned = true;
   }

   /** Alles steht wieder so, als haette ich mich nie gedreht. */
   private void back(class_746 me) {
      // Hat inzwischen ein anderes Modul gezielt, gehoert der Blick ihm.
      if (Math.abs(me.method_36454() - this.turnedYaw) > 0.01F || Math.abs(me.method_36455() - this.turnedPitch) > 0.01F) return;
      me.method_36456(this.ownYaw);
      me.method_36457(this.ownPitch);
      me.field_5982 = this.ownYaw;
      me.field_6004 = this.ownPitch;
      me.field_6241 = this.ownYaw;
      me.field_6259 = this.headYaw;
      // Die Hand schwingt sonst der Drehung hinterher.
      me.field_3931 = this.handYaw;
      me.field_3932 = this.handYaw + (this.ownYaw - this.handYaw) * 0.5F;
      me.field_3914 = this.handPitch;
      me.field_3916 = this.handPitch + (this.ownPitch - this.handPitch) * 0.5F;
   }

   /** Vor der Bewegung des Spielers. */
   public static void beforeTick() {
      SilentAim m = get();
      if (m == null || !m.isEnabled()) return;
      m.turned = false;
      if (m.target == null) return;
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1755 != null || !m.target.method_5805()) m.target = null;
      else if (m.due()) m.turn();
   }

   @Override
   public void onTick() {
      class_746 me = mc.field_1724;
      if (me == null || mc.field_1687 == null || mc.field_1761 == null) {
         this.clear();
         return;
      }
      if (this.turned) {
         this.turned = false;
         boolean close = this.target != null && this.target.method_5805() && !this.target.method_31481() && Aim.reachTo(this.target) <= this.reach;
         if (close) Aim.attack(this.target);
         this.back(me);
         if (close) {
            this.used = true;
            this.target = null;
         }
      }
      // Gelandet oder wieder hochgeschleudert: Der naechste Sprung zaehlt neu.
      double up = me.method_18798().field_1351;
      if (me.method_24828() || up > 0.1 && this.lastUp < 0.0) this.used = false;
      this.lastUp = up;
      if (this.target != null && (--this.waiting < 0 || !this.target.method_5805() || !inAir() || !this.ordered && !this.heading(this.target))) this.target = null;
   }

   private void clear() {
      this.target = null;
      this.turned = false;
      this.used = false;
   }

   @Override
   protected void onDisable() {
      this.clear();
   }

   @Override
   public void onWorldLeave() {
      this.clear();
   }
}
