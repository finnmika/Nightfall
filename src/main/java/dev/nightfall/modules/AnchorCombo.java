package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.KeySetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Aim;
import dev.nightfall.util.CombatUtil;
import dev.nightfall.util.InvUtil;
import dev.nightfall.util.Keys;
import dev.nightfall.util.Lang;
import dev.nightfall.util.NotificationCenter;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1511;
import net.minecraft.class_1569;
import net.minecraft.class_1747;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_3959;
import net.minecraft.class_3965;
import net.minecraft.class_4969;
import net.minecraft.class_746;

/**
 * Anker setzen, Glowstone als Schutz zwischen mich und den Anker, laden, zuenden. Auf Tastendruck.
 * Der Schutzblock haelt die Explosion ab: Minecraft rechnet den Schaden aus, bevor er zerstoert wird.
 */
public abstract class AnchorCombo extends Module {
   private enum Step { PLACE, SHIELD, CHARGE, FIRE, AFTER }

   private final int rounds;
   private final KeySetting key;
   private final NumberSetting targetRange = this.add(new NumberSetting("Ziel-Reichweite", 8.0, 3.0, 24.0, 1.0));
   private final NumberSetting reach = this.add(new NumberSetting("Reichweite", 4.5, 2.0, 6.0, 0.5));
   private final BoolSetting guard = this.add(new BoolSetting("Glowstone als Schutz", true));
   private final BoolSetting mobs = this.add(new BoolSetting("Auch Monster", false));
   private final NumberSetting delay = this.add(new NumberSetting("Delay (Ticks)", 1.0, 1.0, 20.0, 1.0));
   private boolean keyDown;
   private boolean running;
   private class_1309 target;
   private class_2338 anchor;
   private class_2338 shield;
   private Step step = Step.PLACE;
   private int done;
   private int ticks;
   private int wait;
   private int sinceBlast;
   private int previousSlot = -1;
   private String aimed = "";
   private String log = "";

   protected AnchorCombo(String name, String description, int rounds, int key) {
      super(name, description, Category.COMBAT);
      this.rounds = rounds;
      this.key = this.add(new KeySetting("Start-Taste", key));
   }

   /** Startet von allein, sobald ein Gegner da ist. */
   protected boolean alone() {
      return false;
   }

   public boolean active() {
      return this.running;
   }

   /** Fuer den Spieltest. */
   public String log() {
      return this.log;
   }

   // ------------------------------------------------------------------ Start und Ende

   public void start(boolean say) {
      if (this.running || mc.field_1724 == null || mc.field_1687 == null || TapCombo.anyRunning()) return;
      String problem = mc.field_1687.method_27983().method_29177().method_12832().equals("the_nether") ? Lang.t("Im Nether explodieren Anker nicht", "Anchors do not explode in the Nether")
         : InvUtil.findInventory(class_1802.field_23141) < 0 ? Lang.t("Du hast keinen Seelenanker dabei", "You have no respawn anchor with you")
         : InvUtil.findInventory(class_1802.field_8801) < 0 ? Lang.t("Du hast kein Glowstone dabei", "You have no glowstone with you") : null;
      if (problem == null) {
         this.target = this.enemy();
         this.anchor = this.target != null ? this.spot() : this.looked();
         if (this.anchor == null) problem = Lang.t("Hier passt gerade kein Anker hin", "No anchor fits here right now");
      }
      if (problem != null) {
         if (say) NotificationCenter.push(this.getName(), problem);
         return;
      }
      this.running = true;
      this.previousSlot = InvUtil.selected();
      this.done = 0;
      this.sinceBlast = 100;
      this.log = "";
      this.next(Step.PLACE);
   }

   private void stop(String message) {
      if (this.running && mc.field_1724 != null) {
         if (this.previousSlot >= 0) InvUtil.press(this.previousSlot);
         if (message != null) NotificationCenter.push(this.getName(), message);
      }
      this.running = false;
      this.target = null;
      this.anchor = this.shield = null;
      this.aimed = "";
   }

   private void next(Step step) {
      this.step = step;
      this.ticks = 0;
      this.wait = 0;
      this.aimed = "";
      this.log += step + " ";
   }

   @Override
   protected void onDisable() {
      this.stop(null);
   }

   @Override
   public void onWorldLeave() {
      this.running = false;
      this.stop(null);
   }

   // ------------------------------------------------------------------ Platz waehlen

   private class_1309 enemy() {
      class_1309 best = CombatUtil.nearestPlayer(this.targetRange.get());
      if (best != null || !this.mobs.get()) return best;
      double least = this.targetRange.get();
      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (!(entity instanceof class_1309 living) || !(entity instanceof class_1569) || !living.method_5805()) continue;
         double far = mc.field_1724.method_5739(living);
         if (far >= least) continue;
         least = far;
         best = living;
      }
      return best;
   }

   private static boolean free(class_2338 pos) {
      if (!Aim.replaceable(pos)) return false;
      for (class_1297 entity : mc.field_1687.method_8335(null, new class_238(pos))) if (entity instanceof class_1309 || entity instanceof class_1511) return false;
      return true;
   }

   private boolean open(class_243 from, class_243 to) {
      return mc.field_1687.method_17742(new class_3959(from, to, class_3959.class_3960.field_17558, class_3959.class_242.field_1348, mc.field_1724)).method_17783() == class_239.class_240.field_1333;
   }

   /** Ohne Gegner: dort, wo ich hinschaue. */
   private class_2338 looked() {
      if (!(mc.field_1765 instanceof class_3965 hit) || hit.method_17783() != class_239.class_240.field_1332) return null;
      class_2338 pos = Aim.replaceable(hit.method_17777()) ? hit.method_17777() : hit.method_17777().method_10093(hit.method_17780());
      return free(pos) && Aim.placement(pos, this.reach.get(), false) != null ? pos.method_10062() : null;
   }

   /** So nah wie moeglich am Gegner, ohne Wand dazwischen und nicht direkt vor meinen Fuessen. */
   private class_2338 spot() {
      class_2338 feet = this.target.method_24515(), best = null;
      class_243 body = Aim.center(this.target), me = Aim.center(mc.field_1724);
      double least = Double.MAX_VALUE;
      for (int x = -3; x <= 3; x++) for (int y = -2; y <= 2; y++) for (int z = -3; z <= 3; z++) {
         class_2338 pos = feet.method_10069(x, y, z);
         class_243 middle = class_243.method_24953(pos);
         double far = middle.method_1022(body), mine = middle.method_1022(me), price = far + Math.max(0.0, 3.2 - mine) * 0.8;
         if (price >= least || mine < 1.6 || !free(pos)) continue;
         class_3965 hit = Aim.placement(pos, this.reach.get(), true);
         if (hit == null) continue;
         if (!this.open(middle, body)) price += 3.0;
         if (price >= least) continue;
         least = price;
         best = pos.method_10062();
      }
      return best;
   }

   /** Der Platz, an dem ein Block die Explosion am besten von mir fernhaelt, ohne den Gegner zu schuetzen oder mir die Sicht zu nehmen. */
   private class_2338 cover() {
      class_243 middle = class_243.method_24953(this.anchor), eye = mc.field_1724.method_33571(), click = middle.method_1031(0.0, 0.5, 0.0);
      class_238 me = mc.field_1724.method_5829();
      class_2338 best = null;
      int most = 4;
      for (int x = -2; x <= 2; x++) for (int y = -1; y <= 1; y++) for (int z = -2; z <= 2; z++) {
         class_2338 pos = this.anchor.method_10069(x, y, z);
         if (pos.equals(this.anchor)) continue;
         class_238 block = new class_238(pos);
         int held = 0;
         for (double a = 0.0; a <= 1.0; a += 0.5) for (double b = 0.0; b <= 1.0; b += 0.25) for (double c = 0.0; c <= 1.0; c += 0.5) {
            class_243 point = new class_243(me.field_1323 + (me.field_1320 - me.field_1323) * a, me.field_1322 + (me.field_1325 - me.field_1322) * b, me.field_1321 + (me.field_1324 - me.field_1321) * c);
            if (block.method_992(point, middle).isPresent()) held++;
         }
         if (held <= most || block.method_992(eye, click).isPresent() || !free(pos)) continue;
         if (this.target != null && block.method_992(Aim.center(this.target), middle).isPresent()) continue;
         if (this.against(pos) == null) continue;
         most = held;
         best = pos.method_10062();
      }
      return best;
   }

   // ------------------------------------------------------------------ Ablauf

   /** Woran ich den Schutzblock setze. Nie am Anker: Der Klick wuerde ihn laden statt den Block hinzustellen. */
   private class_3965 against(class_2338 pos) {
      for (class_2350 side : class_2350.values()) {
         class_2338 beside = pos.method_10093(side);
         if (beside.equals(this.anchor) || !Aim.solid(beside)) continue;
         class_3965 seen = Aim.visibleFace(beside, side.method_10153(), this.reach.get());
         if (seen != null) return seen;
      }
      return null;
   }

   private boolean loaded() {
      class_2680 state = mc.field_1687.method_8320(this.anchor);
      return state.method_27852(class_2246.field_23152) && (Integer)state.method_11654(class_4969.field_23153) > 0;
   }

   private boolean standing() {
      return mc.field_1687.method_8320(this.anchor).method_27852(class_2246.field_23152);
   }

   private class_3965 face() {
      for (class_2350 side : new class_2350[]{class_2350.field_11036, class_2350.field_11043, class_2350.field_11035, class_2350.field_11034, class_2350.field_11039, class_2350.field_11033}) {
         class_3965 seen = Aim.visibleFace(this.anchor, side, this.reach.get());
         if (seen != null) return seen;
      }
      return new class_3965(class_243.method_24953(this.anchor).method_1031(0.0, 0.5, 0.0), class_2350.field_11036, this.anchor, false);
   }

   /** Erst hinschauen und das Item nehmen, im naechsten Tick klicken. true, wenn geklickt wurde. */
   private boolean click(String what, int slot, class_3965 hit) {
      if (slot < 0 || hit == null) return false;
      boolean inHand = InvUtil.press(slot), ready = inHand && this.aimed.equals(what);
      Aim.lookAtBlock(hit.method_17784(), ready ? 0 : 1);
      this.aimed = what;
      return ready && Aim.use(hit);
   }

   private static int slot(class_1792 item) {
      return InvUtil.ensureHotbar(item);
   }

   /** Zum Zuenden darf kein Glowstone und moeglichst kein Block in der Hand sein. */
   private int fireSlot() {
      if (this.previousSlot >= 0 && lights(InvUtil.hotbarStack(this.previousSlot))) return this.previousSlot;
      for (int i = 0; i < 9; i++) if (lights(InvUtil.hotbarStack(i))) return i;
      return slot(class_1802.field_23141);
   }

   private static boolean lights(class_1799 stack) {
      return stack.method_7960() || !(stack.method_7909() instanceof class_1747);
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1761 == null) return;
      boolean down = mc.field_1755 == null && Keys.down(mc.method_22683().method_4490(), this.key.get());
      if (down && !this.keyDown) this.start(true);
      this.keyDown = down;
      if (!this.running && this.alone()) this.start(false);
      if (!this.running || mc.field_1755 != null) return;
      if (TapCombo.anyRunning() || mc.field_1724.method_29504()) {
         this.stop(null);
         return;
      }
      this.sinceBlast++;
      if (++this.ticks > 50) {
         this.stop(Lang.t("Abgebrochen: Der Anker ließ sich nicht setzen oder zünden", "Stopped: The anchor could not be placed or exploded"));
         return;
      }
      if (this.wait > 0) {
         this.wait--;
         return;
      }
      switch (this.step) {
         case PLACE -> this.place();
         case SHIELD -> {
            if (this.shield == null || !Aim.replaceable(this.shield) || this.ticks > 10) this.next(Step.CHARGE);
            else if (this.click("shield", slot(class_1802.field_8801), this.against(this.shield))) this.wait = this.delay.getInt();
         }
         case CHARGE -> {
            if (this.loaded()) this.next(Step.FIRE);
            else if (!this.standing()) this.next(Step.AFTER);
            else if (this.click("charge", slot(class_1802.field_8801), this.face())) this.wait = this.delay.getInt() + 2;
         }
         case FIRE -> {
            if (!this.standing()) this.next(Step.AFTER);
            // Kurz nach der ersten Explosion zaehlt Schaden noch nicht voll.
            else if (this.sinceBlast >= 11 && this.click("fire", this.fireSlot(), this.face())) {
               this.sinceBlast = 0;
               this.wait = this.delay.getInt();
            }
         }
         case AFTER -> {
            if (++this.done >= this.rounds) {
               this.stop(null);
               return;
            }
            if (InvUtil.findInventory(class_1802.field_23141) < 0 || InvUtil.findInventory(class_1802.field_8801) < 0) this.stop(Lang.t("Für den zweiten fehlt ein Anker oder Glowstone", "An anchor or glowstone is missing for the second one"));
            else this.next(Step.PLACE);
         }
      }
   }

   private void place() {
      if (this.standing()) {
         this.shield = this.guard.get() && InvUtil.findInventory(class_1802.field_8801) >= 0 ? this.cover() : null;
         this.next(this.loaded() ? Step.FIRE : Step.SHIELD);
         return;
      }
      class_3965 hit = free(this.anchor) ? Aim.placement(this.anchor, this.reach.get(), false) : null;
      if (hit == null) {
         // Der alte Platz geht nicht mehr, zum Beispiel weil der Boden weggesprengt ist.
         class_2338 other = this.target != null && this.target.method_5805() ? this.spot() : null;
         if (other != null && this.ticks > 3) this.anchor = other;
         return;
      }
      if (this.click("place" + this.anchor.method_10063(), slot(class_1802.field_23141), hit)) this.wait = this.delay.getInt() + 2;
   }
}
