package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.KeySetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Aim;
import dev.nightfall.util.CombatUtil;
import dev.nightfall.util.InvUtil;
import dev.nightfall.util.Keys;
import dev.nightfall.util.MoveKeys;
import dev.nightfall.util.PathFinder;
import dev.nightfall.util.WindLaunch;
import java.util.List;
import net.minecraft.class_1268;
import net.minecraft.class_1294;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1531;
import net.minecraft.class_1569;
import net.minecraft.class_1657;
import net.minecraft.class_1743;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_1890;
import net.minecraft.class_1893;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_304;
import net.minecraft.class_315;
import net.minecraft.class_746;
import net.minecraft.class_7924;

/**
 * Kaempft selbststaendig. Pro Tick faellt genau eine Entscheidung, das Wichtigste zuerst:
 * essen, laufende Kombi, Mace im Fall, Pearl, neue Kombi, sonst hinlaufen, umkreisen und im richtigen Moment schlagen.
 */
public final class AutoPvp extends Module {
   private final ModeSetting style = this.add(new ModeSetting("Kampfstil", "Automatisch", "Automatisch", "Crits", "Sprint-Schläge"));
   private final NumberSetting follow = this.add(new NumberSetting("Verfolgen bis (Bloecke)", 32.0, 4.0, 128.0, 1.0));
   private final NumberSetting hitReach = this.add(new NumberSetting("Schlag-Reichweite", 3.0, 2.0, 6.0, 0.1));
   private final NumberSetting spacing = this.add(new NumberSetting("Kampfabstand", 2.7, 1.5, 4.0, 0.1));
   private final BoolSetting circle = this.add(new BoolSetting("Gegner umkreisen", true));
   private final BoolSetting paths = this.add(new BoolSetting("Wege um Hindernisse suchen", true));
   private final BoolSetting sprintJump = this.add(new BoolSetting("Beim Hinlaufen springen", true));
   private final BoolSetting careful = this.add(new BoolSetting("Nicht runterfallen oder in Lava laufen", true));
   private final ModeSetting combo = this.add(new ModeSetting("Kristall-Kombis", "D-Tap", "Aus", "D-Tap", "Triple-Tap"));
   private final NumberSetting comboHealth = this.add(new NumberSetting("Kombi nur ab so viel Leben", 14.0, 1.0, 40.0, 1.0));
   private final NumberSetting comboPause = this.add(new NumberSetting("Pause zwischen Kombis (Ticks)", 60.0, 0.0, 400.0, 10.0));
   private final BoolSetting useShieldBreak = this.add(new BoolSetting("Schild mit Axt kontern", true));
   private final BoolSetting useMace = this.add(new BoolSetting("Mace beim Fallen", true));
   private final BoolSetting autoWind = this.add(new BoolSetting("Windcharge -> Mace von selbst", false));
   private final KeySetting windKey = this.add(new KeySetting("Mace Windcharge Taste", 82));
   private final BoolSetting useGap = this.add(new BoolSetting("AutoGap", true));
   private final NumberSetting gapHealth = this.add(new NumberSetting("AutoGap Leben", 10.0, 2.0, 19.0, 1.0));
   private final BoolSetting pearl = this.add(new BoolSetting("Pearl zum Gegner", true));
   private final NumberSetting pearlDistance = this.add(new NumberSetting("Pearl ab Distanz", 12.0, 6.0, 48.0, 1.0));
   private final BoolSetting useTotem = this.add(new BoolSetting("AutoTotem integrieren", true));
   private final BoolSetting extraCrystal = this.add(new BoolSetting("CrystalAura zusätzlich laufen lassen", false));
   private final BoolSetting extraAnchor = this.add(new BoolSetting("AutoAnchor zusätzlich laufen lassen", false));
   private final BoolSetting ownWalk = this.add(new BoolSetting("Wenn ich selbst laufe, nicht lenken", false));
   private final BoolSetting mobs = this.add(new BoolSetting("Auch Monster bekämpfen", false));

   private final MoveKeys keys = new MoveKeys();
   private class_1309 target;
   private TapCombo running;
   private int ticks;
   private int previousSlot = -1;
   private int sinceHit = 100;
   private int sinceSmash = 100;
   private int sinceCombo = 1000;
   private int comboWait;
   private int windPause;
   private boolean windKeyDown;
   private int turn = 1;
   /** Der Platz um mich herum ist sicher genug fuer einen Sprung. */
   private boolean secure = true;
   private boolean leap = true;
   private class_243 lastSafe;
   private int turnTicks;
   private List<class_2338> path = List.of();
   private int pathIndex;
   private int nextPath;
   private boolean eating;
   private boolean chewing;
   private int eatTicks;
   private int eatPause;
   private int eatSlot;
   private float pearlPitch;
   private boolean pearlAimed;
   private int pearlPause;
   private boolean ownsTotem;
   private boolean ownsCrystal;
   private boolean ownsAnchor;
   /** Fuer den Spieltest. */
   public int hits;
   public int crits;
   public int smashes;
   public int combos;
   public int pearls;
   public int eaten;

   public AutoPvp() {
      super("Auto PvP", "Kämpft selbstständig: findet den Weg zum Gegner, umkreist ihn, schlägt Crits, bricht Schilde, zündet D-Tap oder Triple-Tap, nutzt die Mace und isst rechtzeitig.", Category.COMBAT);
   }

   public class_1309 getTarget() {
      return this.target;
   }

   /** Solange die Kombi laeuft, haelt sich die CrystalAura raus. */
   public boolean isCrystalComboEnabled() {
      return this.isEnabled() && this.running != null;
   }

   // ---------------------------------------------------------------- An, aus, andere Module

   @Override
   protected void onEnable() {
      this.sinceCombo = 1000;
      this.sinceHit = 100;
      this.windPause = 40;
      this.syncModules();
   }

   @Override
   protected void onDisable() {
      this.stop();
      this.ownsTotem = disableOwned(AutoTotem.class, this.ownsTotem);
      this.ownsCrystal = disableOwned(CrystalAura.class, this.ownsCrystal);
      this.ownsAnchor = disableOwned(AutoAnchor.class, this.ownsAnchor);
   }

   @Override
   public void onWorldLeave() {
      this.stop();
   }

   private void stop() {
      if (this.running != null && !this.running.isEnabled()) this.running.cancel();
      this.running = null;
      this.idle();
      this.eatPause = 0;
      this.pearlPause = 0;
   }

   /** Kein Gegner: alles loslassen und die alte Waffe wieder nehmen. */
   private void idle() {
      this.keys.release();
      if (this.target != null && this.previousSlot >= 0 && mc.field_1724 != null) InvUtil.press(this.previousSlot);
      this.previousSlot = -1;
      this.target = null;
      this.path = List.of();
      this.lastSafe = null;
      this.eating = false;
      this.pearlAimed = false;
   }

   private void syncModules() {
      this.ownsTotem = sync(AutoTotem.class, this.useTotem.get(), this.ownsTotem);
      this.ownsCrystal = sync(CrystalAura.class, this.extraCrystal.get(), this.ownsCrystal);
      this.ownsAnchor = sync(AutoAnchor.class, this.extraAnchor.get(), this.ownsAnchor);
   }

   private static boolean sync(Class<? extends Module> type, boolean wanted, boolean owned) {
      Module module = ModuleManager.get(type);
      if (!wanted) return disableOwned(type, owned);
      if (module.isEnabled()) return owned;
      module.setEnabled(true);
      return true;
   }

   private static boolean disableOwned(Class<? extends Module> type, boolean owned) {
      Module module = ModuleManager.get(type);
      if (owned && module.isEnabled()) module.setEnabled(false);
      return false;
   }

   // ---------------------------------------------------------------- Ziel

   private boolean allowed(class_1297 entity) {
      if (entity == mc.field_1724 || !(entity instanceof class_1309 living) || living instanceof class_1531 || !living.method_5805() || living.method_31481()) return false;
      if (living instanceof class_1657 player) return !player.method_7325() && !creative(player) && !CombatUtil.isFriend(player);
      return this.mobs.get() && living instanceof class_1569;
   }

   private static boolean creative(class_1657 player) {
      if (mc.method_1562() == null) return false;
      net.minecraft.class_640 entry = mc.method_1562().method_2871(player.method_5667());
      return entry != null && entry.method_2958() == net.minecraft.class_1934.field_9220;
   }

   /** Nah, sichtbar und schwach geht vor. Das bisherige Ziel hat einen Vorsprung, sonst springt der Bot hin und her. */
   private class_1309 choose() {
      class_746 me = mc.field_1724;
      class_1309 best = null;
      double bestScore = Double.MAX_VALUE;
      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (!this.allowed(entity)) continue;
         class_1309 living = (class_1309)entity;
         double distance = me.method_5739(living);
         if (distance > this.follow.get()) continue;
         double score = distance + Math.min(40.0, CombatUtil.effectiveHealth(living)) * 0.12 + (me.method_6057(living) ? 0.0 : 6.0) - (living == this.target ? 3.0 : 0.0)
            + (living instanceof class_1657 ? 0.0 : 8.0);
         if (score >= bestScore) continue;
         bestScore = score;
         best = living;
      }
      return best;
   }

   // ---------------------------------------------------------------- Waffen

   private static String id(class_1799 stack) {
      return stack.method_7909().toString();
   }

   private static double material(String id) {
      return id.contains("netherite") ? 4.0 : id.contains("diamond") ? 3.0 : id.contains("iron") ? 2.0 : id.contains("copper") || id.contains("stone") ? 1.0 : 0.0;
   }

   private double power(class_1799 stack) {
      int sharp = class_1890.method_8225(mc.field_1687.method_30349().method_46751(class_7924.field_41265).method_46747(class_1893.field_9118), stack);
      return material(id(stack)) + (sharp > 0 ? 0.5 * sharp + 0.5 : 0.0);
   }

   /** Beste Waffe dieser Art in der Hotbar, sonst -1. */
   private int best(String ending) {
      int slot = -1;
      double most = -1.0;
      for (int i = 0; i < 9; i++) {
         class_1799 stack = InvUtil.hotbarStack(i);
         if (stack.method_7960() || !id(stack).endsWith(ending)) continue;
         double value = this.power(stack);
         if (value <= most) continue;
         most = value;
         slot = i;
      }
      return slot;
   }

   private int weapon() {
      int axe = this.best("_axe");
      if (this.useShieldBreak.get() && this.target.method_6039() && axe >= 0) return axe;
      int sword = this.best("_sword");
      if (sword < 0 && axe < 0) sword = InvUtil.findBestSword();
      if (sword >= 0) return sword;
      if (axe >= 0) return axe;
      int mace = InvUtil.findHotbar(class_1802.field_49814);
      return mace >= 0 ? mace : InvUtil.selected();
   }

   /** Nimmt den Slot in die Hand und merkt sich, was vorher drin war. */
   private boolean hold(int slot) {
      if (this.previousSlot < 0) this.previousSlot = InvUtil.selected();
      return InvUtil.press(slot);
   }

   // ---------------------------------------------------------------- Ablauf

   @Override
   public void onTick() {
      class_746 me = mc.field_1724;
      this.syncModules();
      if (me == null || mc.field_1687 == null || mc.field_1761 == null) return;
      this.ticks++;
      this.sinceHit++;
      this.sinceCombo++;
      this.sinceSmash++;
      if (this.windPause > 0) this.windPause--;
      if (this.eatPause > 0) this.eatPause--;
      if (this.pearlPause > 0) this.pearlPause--;
      if (mc.field_1755 != null || !me.method_5805() || FreecamController.isActive()) {
         if (this.target != null || this.eating) this.idle();
         return;
      }
      boolean down = this.windKey.get() >= 32 && Keys.down(mc.method_22683().method_4490(), this.windKey.get());
      if (down && !this.windKeyDown) WindLaunch.start(1);
      this.windKeyDown = down;
      // Waehrend des Windcharge-Sprungs darf nichts anderes die Blickrichtung aendern.
      if (WindLaunch.isActive()) {
         this.keys.release();
         return;
      }
      if (this.runCombo()) return;
      // Box und ElyWeb steuern gerade selbst.
      if (ModuleManager.get(ObiTrapBot.class).busy() || ModuleManager.get(ElyWeb.class).busy()) {
         this.keys.release();
         return;
      }
      class_1309 next = this.choose();
      if (next == null) {
         if (this.target != null || this.eating) this.idle();
         return;
      }
      if (next != this.target) {
         this.path = List.of();
         this.nextPath = 0;
      }
      this.target = next;
      this.keys.release();
      if (this.eat(me)) return;
      if (this.smash(me)) return;
      if (this.throwPearl(me)) return;
      if (this.startCombo(me)) return;
      this.fight(me);
   }

   private boolean runCombo() {
      if (this.running != null) {
         if (this.running.active()) {
            this.keys.release();
            // Ist das Modul selbst aus, treibt AutoPvP die Kombi an.
            if (!this.running.isEnabled()) this.running.onTick();
            this.sinceCombo = 0;
            return true;
         }
         this.running = null;
         this.sinceHit = 0;
      }
      if (!TapCombo.anyRunning()) return false;
      this.keys.release();
      return true;
   }

   /** Kombi moeglich und hoechstens zwei Sekunden darauf warten, dass beide am Boden stehen. */
   private boolean comboDue(class_746 me) {
      int pause = this.comboPause.getInt();
      return !this.combo.is("Aus") && this.sinceCombo >= pause && this.comboWait < 40 && CombatUtil.effectiveHealth(me) >= this.comboHealth.get() && !this.target.method_6039()
         && InvUtil.findInventory(class_1802.field_8281) >= 0 && InvUtil.findInventory(class_1802.field_8301) >= 0;
   }

   private boolean startCombo(class_746 me) {
      if (!this.comboDue(me)) {
         // Hat es zu lange gedauert, erst einmal normal weiterkaempfen.
         if (this.comboWait >= 40) this.sinceCombo = Math.max(0, this.comboPause.getInt() - 60);
         this.comboWait = 0;
         return false;
      }
      if (me.method_5739(this.target) < 4.5F) this.comboWait++;
      if (!me.method_24828() || !this.target.method_24828() && !TapCombo.inWeb(this.target) || this.target.method_6039() || Aim.reachTo(this.target) > 2.9 || !me.method_6057(this.target)) return false;
      TapCombo module = this.combo.is("D-Tap") ? ModuleManager.get(DTap.class) : ModuleManager.get(TripleTap.class);
      if (!module.launch(this.target)) {
         // Gerade kein Platz oder kein Material: etwas spaeter wieder versuchen.
         this.sinceCombo = this.comboPause.getInt() - 20;
         return false;
      }
      this.running = module;
      this.comboWait = 0;
      this.combos++;
      return true;
   }

   // ---------------------------------------------------------------- Essen

   private boolean eat(class_746 me) {
      class_315 options = mc.field_1690;
      if (this.eating) {
         this.eatTicks++;
         if (me.method_6115()) this.chewing = true;
         boolean finished = this.chewing && !me.method_6115();
         if (finished || this.eatTicks > 60) {
            if (finished) this.eaten++;
            this.eating = false;
            this.eatPause = 30;
            return false;
         }
         if (InvUtil.press(this.eatSlot)) this.keys.set(options.field_1904, true);
      } else {
         double health = CombatUtil.effectiveHealth(me);
         if (!this.useGap.get() || this.eatPause > 0 || health > this.gapHealth.get()) return false;
         int normal = InvUtil.ensureHotbar(class_1802.field_8463), strong = InvUtil.findInventory(class_1802.field_8367) >= 0 ? InvUtil.ensureHotbar(class_1802.field_8367) : -1;
         // Der verzauberte ist fuer den Notfall.
         int slot = normal >= 0 && (health > 6.0 || strong < 0) ? normal : strong;
         if (slot < 0) return false;
         this.hold(slot);
         this.eating = true;
         this.chewing = false;
         this.eatTicks = 0;
         this.eatSlot = slot;
      }
      // Weiter im Blick behalten und dabei weggehen.
      Aim.look(Aim.center(this.target));
      this.steer(me, 7.0);
      return true;
   }

   // ---------------------------------------------------------------- Mace

   private boolean smash(class_746 me) {
      if (!this.useMace.get() || this.sinceSmash < 15 || InvUtil.findInventory(class_1802.field_49814) < 0) return false;
      double above = me.method_23318() - this.target.method_23318();
      double flat = Math.hypot(me.method_23317() - this.target.method_23317(), me.method_23321() - this.target.method_23321());
      if (me.method_24828() || me.method_5799() || me.method_6128() || me.method_6101() || flat > 9.0) return this.launch(me, flat);
      boolean falling = me.method_18798().field_1351 < 0.0 && me.field_6017 > 1.4;
      if (!falling && above < 2.2) return this.launch(me, flat);
      // In der Luft ueber ihn steuern, die Mace schon in der Hand.
      int slot = InvUtil.ensureHotbar(class_1802.field_49814);
      boolean ready = slot >= 0 && this.hold(slot);
      Aim.look(Aim.center(this.target));
      double dx = this.target.method_23317() + (this.target.method_23317() - this.target.field_6014) * 4.0 - me.method_23317() - me.method_18798().field_1352 * 5.0;
      double dz = this.target.method_23321() + (this.target.method_23321() - this.target.field_5969) * 4.0 - me.method_23321() - me.method_18798().field_1350 * 5.0;
      if (Math.hypot(dx, dz) > 0.4) this.walk(me, dx, dz, false);
      if (falling && ready && Aim.reachTo(this.target) <= Math.min(2.8, this.hitReach.get()) && this.sees(me)) {
         Aim.attack(this.target);
         this.smashes++;
         this.sinceSmash = 0;
         this.hits++;
         this.sinceHit = 0;
      }
      return true;
   }

   /** Mit der Windcharge hoch, damit die Mace Fallhoehe hat. */
   private boolean launch(class_746 me, double flat) {
      if (!this.autoWind.get() || this.windPause > 0 || flat > 5.0 || flat < 0.8 || !me.method_24828() || !this.target.method_24828()
         || InvUtil.findInventory(class_1802.field_49098) < 0 || CombatUtil.effectiveHealth(me) < 10.0) return false;
      class_2338 feet = me.method_24515();
      for (int y = 2; y < 11; y++) if (Aim.solid(feet.method_10086(y))) return false;
      this.windPause = 160;
      WindLaunch.start(1);
      return true;
   }

   // ---------------------------------------------------------------- Pearl

   private boolean throwPearl(class_746 me) {
      double distance = me.method_5739(this.target);
      if (!this.pearl.get() || this.pearlPause > 0 || distance < this.pearlDistance.get() || distance > 45.0 || !me.method_24828() || !this.target.method_24828()
         || CombatUtil.effectiveHealth(me) < 10.0) {
         this.pearlAimed = false;
         return false;
      }
      int slot = InvUtil.ensureHotbar(class_1802.field_8634);
      if (slot < 0 || me.method_7357().method_7905(InvUtil.hotbarStack(slot), 0.0F) > 0.001F) return false;
      class_243 eye = me.method_33571(), goal = new class_243(this.target.method_23317(), this.target.method_23318() + 0.2, this.target.method_23321());
      float yaw = (float)Math.toDegrees(Math.atan2(-(goal.field_1352 - eye.field_1352), goal.field_1350 - eye.field_1350));
      if (!this.pearlAimed) {
         float pitch = pearlPitch(eye, goal);
         if (Float.isNaN(pitch)) {
            // Kein freier Wurf von hier: weiterlaufen und spaeter wieder pruefen.
            this.pearlPause = 15;
            return false;
         }
         this.pearlPitch = pitch;
      }
      boolean ready = this.hold(slot) && this.pearlAimed;
      double flat = Math.cos(Math.toRadians(this.pearlPitch));
      Aim.look(eye.method_1031(-Math.sin(Math.toRadians(yaw)) * flat * 10.0, -Math.sin(Math.toRadians(this.pearlPitch)) * 10.0, Math.cos(Math.toRadians(yaw)) * flat * 10.0));
      this.pearlAimed = true;
      if (!ready) return true;
      mc.field_1761.method_2919(me, class_1268.field_5808);
      me.method_6104(class_1268.field_5808);
      this.pearls++;
      this.pearlAimed = false;
      this.pearlPause = 60;
      return true;
   }

   /** Rechnet den Wurf Tick fuer Tick durch. NaN, wenn etwas im Weg steht oder er nicht weit genug geht. */
   private static float pearlPitch(class_243 eye, class_243 goal) {
      double far = Math.hypot(goal.field_1352 - eye.field_1352, goal.field_1350 - eye.field_1350);
      double ux = (goal.field_1352 - eye.field_1352) / far, uz = (goal.field_1350 - eye.field_1350) / far;
      float best = Float.NaN;
      double bestMiss = 1.3;
      for (float pitch = 25.0F; pitch >= -50.0F; pitch -= 0.5F) {
         double vh = Math.cos(Math.toRadians(pitch)) * 1.5, vy = -Math.sin(Math.toRadians(pitch)) * 1.5, along = 0.0, y = eye.field_1351 - 0.1;
         for (int t = 0; t < 90 && along < far + 2.0; t++) {
            double miss = Math.hypot(along - far, y - goal.field_1351);
            if (miss < bestMiss) {
               bestMiss = miss;
               best = pitch;
            }
            boolean hit = false;
            for (int part = 1; part <= 3 && !hit; part++) {
               double a = along + vh * part / 3.0, h = y + vy * part / 3.0;
               if (Math.hypot(a - far, h - goal.field_1351) < bestMiss) {
                  bestMiss = Math.hypot(a - far, h - goal.field_1351);
                  best = pitch;
               }
               hit = Aim.solid(class_2338.method_49637(eye.field_1352 + ux * a, h, eye.field_1350 + uz * a));
            }
            if (hit) break;
            along += vh;
            y += vy;
            vh *= 0.99;
            vy = vy * 0.99 - 0.03;
         }
      }
      return best;
   }

   // ---------------------------------------------------------------- Kaempfen

   private boolean sees(class_746 me) {
      return me.method_6057(this.target) || ModuleManager.get(GhostHand.class).isEnabled();
   }

   private void fight(class_746 me) {
      boolean inHand = this.hold(this.weapon());
      double reach = Aim.reachTo(this.target), distance = me.method_5739(this.target);
      boolean sees = this.sees(me), inReach = sees && reach <= this.hitReach.get();
      boolean near = sees && distance < this.spacing.get() + 1.6 && Math.abs(me.method_23318() - this.target.method_23318()) < 2.5;
      if (near) {
         Aim.look(Aim.center(this.target));
         this.steer(me, this.spacing.get());
      } else {
         this.approach(me, distance, sees);
      }
      if (!inHand) return;

      // Gleich kommt eine Kombi: am Boden bleiben und nicht schlagen, sonst fliegt er vorher weg.
      if (near && this.comboDue(me)) return;
      float charge = me.method_7261(0.5F);
      // Mit Schild zaehlt nur, dass die Axt trifft: Das Schild faellt auch ohne volle Aufladung.
      if (this.target.method_6039() && InvUtil.hotbarStack(InvUtil.selected()).method_7909() instanceof class_1743) {
         if (inReach && this.sinceHit > 3) this.strike(me, false);
         return;
      }
      boolean mayCrit = !this.style.is("Sprint-Schläge") && this.canCrit(me);
      if (!mayCrit) {
         if (inReach && charge >= 0.92F) this.strike(me, false);
         return;
      }
      double speedY = me.method_18798().field_1351;
      if (me.method_24828()) {
         // Komme ich gar nicht zum Springen, wenigstens normal schlagen.
         if (this.style.is("Automatisch") && inReach && charge >= 0.92F && !this.leap) {
            this.strike(me, false);
            return;
         }
         // Erst springen, wenn der Schlag beim Runterfallen wieder voll aufgeladen ist.
         float left = (0.92F - charge) * me.method_7279();
         if (this.leap && left <= 6.0F && reach <= this.hitReach.get() + 1.2 && sees) this.keys.set(mc.field_1690.field_1903, true);
         return;
      }
      // Ein Crit zaehlt nur ohne Sprint. Den hoere ich kurz vor dem hoechsten Punkt auf.
      if (speedY < 0.16) {
         this.keys.set(mc.field_1690.field_1867, false);
         if (me.method_5624()) {
            me.method_5728(false);
            return;
         }
      }
      boolean crit = speedY < 0.0 && me.field_6017 > 0.0;
      if (inReach && charge >= 0.92F && crit) this.strike(me, true);
   }

   private boolean canCrit(class_746 me) {
      if (me.method_5799() || me.method_5771() || me.method_6101() || me.method_5765() || me.method_6128()
         || me.method_6059(class_1294.field_5919) || me.method_6059(class_1294.field_5906)) return false;
      if (!me.method_24828()) return true;
      // Fuer den Sprung muss ueber dem Kopf Platz sein.
      class_238 up = me.method_5829().method_989(0.0, 1.0, 0.0);
      return mc.field_1687.method_8587(me, up);
   }

   private void strike(class_746 me, boolean crit) {
      Aim.look(Aim.center(this.target));
      Aim.attack(this.target);
      this.hits++;
      if (crit) this.crits++;
      this.sinceHit = 0;
   }

   // ---------------------------------------------------------------- Laufen

   private boolean userWalks() {
      if (!this.ownWalk.get()) return false;
      long window = mc.method_22683().method_4490();
      class_315 o = mc.field_1690;
      for (class_304 key : new class_304[]{o.field_1894, o.field_1881, o.field_1913, o.field_1849}) {
         int code = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(key).method_1444();
         if (code >= 32 && Keys.down(window, code)) return true;
      }
      return false;
   }

   /** Drueckt die Tasten, die mich in diese Richtung bringen, egal wohin ich gerade schaue. */
   private void walk(class_746 me, double dx, double dz, boolean sprint) {
      if (this.userWalks()) return;
      double length = Math.hypot(dx, dz);
      if (length < 1.0E-4) return;
      double yaw = Math.toRadians(me.method_36454());
      double ahead = (-Math.sin(yaw) * dx + Math.cos(yaw) * dz) / length, left = (Math.cos(yaw) * dx + Math.sin(yaw) * dz) / length;
      class_315 o = mc.field_1690;
      this.keys.set(o.field_1894, ahead > 0.38);
      this.keys.set(o.field_1881, ahead < -0.38);
      this.keys.set(o.field_1913, left > 0.38);
      this.keys.set(o.field_1849, left < -0.38);
      if (sprint) this.keys.set(o.field_1867, true);
   }

   /** Kann ich dort stehen, ohne zu fallen, zu brennen oder haengen zu bleiben? */
   private boolean safe(class_746 me, double x, double z) {
      class_238 body = new class_238(x - 0.28, me.method_23318() + 0.05, z - 0.28, x + 0.28, me.method_23318() + 1.75, z + 0.28);
      if (!mc.field_1687.method_8587(me, body)) return false;
      class_2338 feet = class_2338.method_49637(x, me.method_23318() + 0.1, z);
      if (PathFinder.dangerous(feet) || PathFinder.dangerous(feet.method_10084())) return false;
      if (!this.careful.get()) return true;
      int depth = this.target.method_23318() < me.method_23318() - 0.9 ? 3 : 1;
      if (!me.method_24828()) depth++;
      return PathFinder.ground(feet, depth) != null;
   }

   /** Geht es hier tief runter oder in etwas Gefaehrliches? Eine Wand zaehlt nicht, die faengt mich auf. */
   private boolean edge(class_746 me, double x, double z) {
      class_2338 feet = class_2338.method_49637(x, me.method_23318() + 0.1, z);
      if (Aim.solid(feet) || Aim.solid(feet.method_10084())) return false;
      return PathFinder.ground(feet, me.method_24828() ? 2 : 3) == null;
   }

   /** Wie viele Bloecke ich von hier weggestossen werden kann, bevor es gefaehrlich wird. Hoechstens 4. */
   private double roomBehind(class_746 me, double x, double z) {
      if (!this.careful.get()) return 4.0;
      double dx = x - this.target.method_23317(), dz = z - this.target.method_23321(), length = Math.max(0.01, Math.hypot(dx, dz));
      for (double push = 0.5; push <= 4.0; push += 0.5) if (this.edge(me, x + dx / length * push, z + dz / length * push)) return push - 0.5;
      return 4.0;
   }

   /** Ist der ganze Weg bis dahin sicher? */
   private boolean safeWay(class_746 me, double dx, double dz) {
      int parts = Math.max(1, (int)Math.ceil(Math.hypot(dx, dz) / 0.45));
      for (int i = 1; i <= parts; i++) if (!this.safe(me, me.method_23317() + dx * i / parts, me.method_23321() + dz * i / parts)) return false;
      return true;
   }

   /** Im Nahkampf: Abstand halten und umkreisen. Probiert acht Richtungen und nimmt die beste sichere. */
   private void steer(class_746 me, double wanted) {
      if (--this.turnTicks <= 0 || me.field_5976) {
         this.turn = -this.turn;
         this.turnTicks = 25 + me.method_59922().method_43048(35);
      }
      double tx = this.target.method_23317(), tz = this.target.method_23321();
      double vx = me.method_18798().field_1352, vz = me.method_18798().field_1350;
      double ox = me.method_23317() - tx, oz = me.method_23321() - tz, far = Math.max(0.01, Math.hypot(ox, oz));
      // Im Sprung traegt mich der Schwung weiter, dann muss ich frueher gegenlenken.
      double drift = me.method_24828() ? 4.0 : 7.0;
      double room = this.roomBehind(me, me.method_23317(), me.method_23321());
      boolean bestSafe = this.safeWay(me, vx * drift, vz * drift);
      double bestScore = -Math.abs(far - wanted) * 3.0 - (bestSafe ? (4.0 - room) * 3.5 : 50.0), bx = 0.0, bz = 0.0, side = 0.0;
      for (int i = 0; i < 16; i++) {
         double a = i * Math.PI / 8.0, dx = Math.cos(a), dz = Math.sin(a);
         double x = me.method_23317() + vx * 3.0 + dx, z = me.method_23321() + vz * 3.0 + dz;
         boolean fine = this.safeWay(me, vx * drift + dx * 1.1, vz * drift + dz * 1.1) && this.safeWay(me, dx * 0.6, dz * 0.6);
         // Anteil quer zum Gegner, positiv in der Richtung, in der ich gerade kreise.
         double across = (-oz * dx + ox * dz) / far * this.turn;
         double score = -Math.abs(Math.hypot(x - tx, z - tz) - wanted) * 3.0 + (this.circle.get() ? across * 2.5 : 0.0) - (fine ? 0.0 : 50.0);
         // Trifft er mich, fliege ich von ihm weg: dort darf kein Abgrund und keine Lava sein.
         if (fine) score -= (4.0 - this.roomBehind(me, x, z)) * 3.5;
         if (score <= bestScore) continue;
         bestScore = score;
         bx = dx;
         bz = dz;
         side = across;
      }
      // Auf dieser Seite geht es nicht weiter: andersherum kreisen.
      if (side < -0.5) this.turn = -this.turn;
      this.secure = bestScore > -40.0;
      // Im Sprung fliege ich bei einem Treffer weit. Direkt an der Kante lieber am Boden bleiben.
      this.leap = this.secure && room >= 3.0;
      if (me.method_24828() && this.secure) this.lastSafe = new class_243(me.method_23317(), me.method_23318(), me.method_23321());
      // Ueber der Kante: zurueck dahin, wo ich zuletzt sicher stand.
      if (!this.secure && this.careful.get() && this.lastSafe != null && Math.hypot(this.lastSafe.field_1352 - me.method_23317(), this.lastSafe.field_1350 - me.method_23321()) < 6.0) {
         this.walk(me, this.lastSafe.field_1352 - me.method_23317() - vx * 4.0, this.lastSafe.field_1350 - me.method_23321() - vz * 4.0, false);
         return;
      }
      if (bx == 0.0 && bz == 0.0) return;
      this.walk(me, bx, bz, true);
   }

   private void approach(class_746 me, double distance, boolean sees) {
      if (this.paths.get() && (this.ticks >= this.nextPath || this.path.isEmpty()) && (me.method_24828() || this.path.isEmpty())) {
         this.nextPath = this.ticks + (distance > 12.0 ? 20 : 8);
         this.path = PathFinder.find(me.method_24515(), this.target.method_24515(), 2500);
         this.pathIndex = Math.min(1, Math.max(0, this.path.size() - 1));
      }
      double gx = this.target.method_23317(), gz = this.target.method_23321();
      boolean up = false;
      if (this.path.size() > 1) {
         while (this.pathIndex < this.path.size() - 1) {
            class_2338 node = this.path.get(this.pathIndex);
            if (Math.hypot(node.method_10263() + 0.5 - me.method_23317(), node.method_10260() + 0.5 - me.method_23321()) > 0.6) break;
            this.pathIndex++;
         }
         class_2338 node = this.path.get(this.pathIndex);
         gx = node.method_10263() + 0.5;
         gz = node.method_10260() + 0.5;
         up = node.method_10264() > me.method_23318() + 0.55 && Math.hypot(gx - me.method_23317(), gz - me.method_23321()) < 1.7;
      }
      double dx = gx - me.method_23317(), dz = gz - me.method_23321();
      // Nah und sichtbar: den Gegner ansehen. Sonst in Laufrichtung, denn nur vorwaerts kann man sprinten.
      if (sees && distance < 6.0) Aim.look(Aim.center(this.target));
      else Aim.look(new class_243(gx, me.method_33571().field_1351, gz));
      double length = Math.max(0.01, Math.hypot(dx, dz));
      if (this.path.size() <= 1 && this.careful.get() && !this.safe(me, me.method_23317() + dx / length * 1.2, me.method_23321() + dz / length * 1.2)) return;
      this.walk(me, dx, dz, true);
      if (me.method_24828() && (up || me.field_5976 || this.mayLeap(me, dx / length, dz / length, distance))) this.keys.set(mc.field_1690.field_1903, true);
      if (me.method_5799()) this.keys.set(mc.field_1690.field_1903, true);
   }

   /** Auf freier gerader Strecke ist Springen schneller. */
   private boolean mayLeap(class_746 me, double ux, double uz, double distance) {
      if (!this.sprintJump.get() || distance < 7.0 || !me.method_5624() || !mc.field_1687.method_8587(me, me.method_5829().method_989(0.0, 1.0, 0.0))) return false;
      for (int i = this.pathIndex; i < Math.min(this.path.size(), this.pathIndex + 5); i++) {
         class_2338 node = this.path.get(i);
         if (node.method_10264() != (int)Math.floor(me.method_23318() + 0.01)) return false;
         double nx = node.method_10263() + 0.5 - me.method_23317(), nz = node.method_10260() + 0.5 - me.method_23321();
         if (Math.abs(nx * uz - nz * ux) > 0.9) return false;
      }
      for (double step = 1.0; step <= 4.5; step += 0.7) if (!this.safe(me, me.method_23317() + ux * step, me.method_23321() + uz * step)) return false;
      return true;
   }
}
