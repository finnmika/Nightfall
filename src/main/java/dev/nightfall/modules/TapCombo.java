package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.KeySetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Aim;
import dev.nightfall.util.CombatUtil;
import dev.nightfall.util.InvUtil;
import dev.nightfall.util.Keys;
import dev.nightfall.util.NotificationCenter;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1511;
import net.minecraft.class_1531;
import net.minecraft.class_1657;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_1887;
import net.minecraft.class_1890;
import net.minecraft.class_1893;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_3966;
import net.minecraft.class_3965;
import net.minecraft.class_6880;
import net.minecraft.class_746;
import net.minecraft.class_7924;

/**
 * Gemeinsamer Ablauf fuer D-Tap und Triple-Tap. Jeder Schritt schaut sein Ziel zuerst wirklich an und handelt
 * einen Tick spaeter.
 */
abstract class TapCombo extends Module {
   protected enum Step { HIT, OBSIDIAN, CRYSTAL }

   private static final String SPAWN = "spawn";
   private static final List<TapCombo> ALL = new ArrayList<>();
   private final ModeSetting trigger = this.add(new ModeSetting("Auslöser", "Mein Schlag", "Mein Schlag", "Taste"));
   private final KeySetting key = this.add(new KeySetting("Start-Taste", 71));
   private final BoolSetting knockWeapon = this.add(new BoolSetting("Knockback-Waffe wählen", true));
   private final NumberSetting hitReach = this.add(new NumberSetting("Schlag-Reichweite", 3.0, 2.0, 6.0, 0.1));
   private final NumberSetting reach = this.add(new NumberSetting("Bau-Reichweite", 4.5, 2.0, 6.0, 0.1));
   private final ModeSetting side = this.add(new ModeSetting("Obsidian-Platz", "Rechts vom Gegner", "Rechts vom Gegner", "Links vom Gegner", "Hinter dem Gegner"));
   private final BoolSetting onlyVisible = this.add(new BoolSetting("Nur sichtbare Flächen anklicken", true));
   private final NumberSetting minHeight = this.add(new NumberSetting("Mindest-Flughöhe vor dem Kristall", 0.6, 0.0, 1.1, 0.1));
   private final NumberSetting stepDelay = this.add(new NumberSetting("Pause zwischen Schritten (Ticks)", 0.0, 0.0, 10.0, 1.0));
   private final NumberSetting crystalPause = this.add(new NumberSetting("Schadenspause (Ticks)", 10.0, 0.0, 30.0, 1.0));
   private final NumberSetting maxSelfDamage = this.add(new NumberSetting("Höchster Eigenschaden", 12.0, 0.0, 40.0, 1.0));
   private final NumberSetting timeout = this.add(new NumberSetting("Abbruch nach (Ticks pro Schritt)", 30.0, 5.0, 100.0, 1.0));
   private final BoolSetting restoreView = this.add(new BoolSetting("Blick danach zurück", false));
   private final BoolSetting mobs = this.add(new BoolSetting("Auch bei Mobs", false));
   private final NumberSetting pairPause;
   private final List<Step> steps;
   private class_1309 target;
   private int index;
   private int stepTicks;
   private int wait;
   private int sinceDamage;
   private int previousSlot = -1;
   private float yaw;
   private float pitch;
   private class_2338 base;
   private boolean crystalPlaced;
   private int sincePlaced;
   private double startHeight;
   private int sinceStart;
   /** Gerade gezuendeter Kristall. Der Client zeigt ihn noch kurz, auf dem Server ist er schon weg. */
   private class_1511 exploded;
   private int sinceExploded;
   private boolean keyDown;
   /** Worauf im vorigen Tick geschaut wurde. Erst wenn es noch dasselbe ist, wird gehandelt. */
   private Object aimed;
   private class_3965 aimedHit;

   protected TapCombo(String name, String description, double pairPause, Step... steps) {
      super(name, description, Category.COMBAT);
      this.steps = List.of(steps);
      this.pairPause = this.add(new NumberSetting("Pause zwischen den 2 Kristallen (Ticks)", pairPause, 0.0, 30.0, 1.0));
      if (ALL.isEmpty()) {
         ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
            for (TapCombo combo : ALL) {
               if (!combo.isEnabled()) continue;
               if (combo.target != null) return true;
               if (clicks > 0 && combo.trigger.is("Mein Schlag") && client.field_1765 instanceof class_3966 hit && combo.start(hit.method_17782())) return true;
            }
            return false;
         });
      }
      ALL.add(this);
   }

   public static boolean anyRunning() {
      for (TapCombo combo : ALL) if (combo.target != null) return true;
      return false;
   }

   /** Schritt und Fortschritt, fuer den Spieltest. */
   public String progress() {
      return this.target == null ? "fertig" : this.steps.get(this.index) + " " + (this.index + 1) + "/" + this.steps.size();
   }

   private boolean start(class_1297 entity) {
      // Die ObsidianBox haelt Schlaege zurueck, damit der Gegner stehen bleibt.
      if (dev.nightfall.module.ModuleManager.get(ObiTrapBot.class).isEnabled()) return false;
      if (mc.field_1724 == null || mc.field_1755 != null || anyRunning() || !(entity instanceof class_1309 living) || living instanceof class_1531 || !living.method_5805()) return false;
      if (living instanceof class_1657 player ? CombatUtil.isFriend(player) : !this.mobs.get()) return false;
      int crystals = 0;
      for (Step step : this.steps) if (step == Step.CRYSTAL) crystals++;
      if (this.count(class_1802.field_8301) < crystals || this.count(class_1802.field_8281) < 1) {
         NotificationCenter.push(this.getName(), "Du brauchst Obsidian und " + crystals + " End-Kristalle");
         return false;
      }
      this.target = living;
      this.index = 0;
      this.stepTicks = 0;
      this.wait = 0;
      this.sinceDamage = 100;
      this.exploded = null;
      this.startHeight = living.method_23318();
      this.sinceStart = 0;
      this.base = null;
      this.crystalPlaced = false;
      this.aimed = null;
      this.previousSlot = InvUtil.selected();
      this.yaw = mc.field_1724.method_36454();
      this.pitch = mc.field_1724.method_36455();
      if (this.knockWeapon.get()) this.selectKnockback();
      // Der erste Schlag geht am Ende dieses Ticks raus, das Ziel ist ja schon im Fadenkreuz.
      this.aim(living, Aim.center(living));
      return true;
   }

   private int count(net.minecraft.class_1792 item) {
      int count = mc.field_1724.method_6079().method_31574(item) ? mc.field_1724.method_6079().method_7947() : 0;
      for (int i = 0; i < 36; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (stack.method_31574(item)) count += stack.method_7947();
      }
      return count;
   }

   private void selectKnockback() {
      class_6880<class_1887> knockback = mc.field_1687.method_30349().method_46751(class_7924.field_41265).method_46747(class_1893.field_9121);
      int best = -1, level = class_1890.method_8225(knockback, mc.field_1724.method_6047());
      for (int i = 0; i < 9; i++) {
         int value = class_1890.method_8225(knockback, InvUtil.hotbarStack(i));
         if (value > level) {
            level = value;
            best = i;
         }
      }
      if (best >= 0) InvUtil.select(best);
   }

   private void stop(String message) {
      if (message != null) NotificationCenter.push(this.getName(), message);
      if (this.target != null && mc.field_1724 != null) {
         if (this.previousSlot >= 0) InvUtil.select(this.previousSlot);
         if (this.restoreView.get()) {
            mc.field_1724.method_36456(this.yaw);
            mc.field_1724.method_36457(this.pitch);
         }
      }
      this.target = null;
      this.aimed = null;
      this.base = null;
      this.previousSlot = -1;
   }

   @Override
   protected void onDisable() {
      this.stop(null);
   }

   @Override
   public void onWorldLeave() {
      this.target = null;
      this.aimed = null;
      this.previousSlot = -1;
   }

   /** Schaut hin und meldet, ob dasselbe Ziel schon im vorigen Tick angeschaut wurde. */
   private boolean aim(Object what, class_243 point) {
      boolean ready = what.equals(this.aimed);
      Aim.look(point);
      this.aimed = what;
      return ready;
   }

   private void next() {
      this.index++;
      this.stepTicks = 0;
      this.crystalPlaced = false;
      this.wait = this.stepDelay.getInt();
      // Jeder Obsidian-Schritt sucht einen frischen Platz, passend zur neuen Position des Gegners.
      if (this.index < this.steps.size() && this.steps.get(this.index) == Step.OBSIDIAN) this.base = null;
      if (this.index >= this.steps.size()) this.stop(null);
      // Gleich auf das naechste Ziel schauen, dann geht kein Tick verloren.
      else if (this.wait == 0) this.run();
   }

   @Override
   public void onTick() {
      class_746 me = mc.field_1724;
      if (me == null || mc.field_1687 == null || mc.field_1761 == null) return;
      boolean down = mc.field_1755 == null && this.key.get() >= 32 && Keys.down(mc.method_22683().method_4490(), this.key.get());
      if (this.trigger.is("Taste") && down && !this.keyDown && this.target == null) this.start(mc.field_1692);
      this.keyDown = down;
      if (this.target == null) return;
      this.sinceDamage++;
      this.sinceStart++;
      if (this.exploded != null && ++this.sinceExploded > 20) this.exploded = null;
      if (mc.field_1755 != null || !me.method_5805()) {
         this.stop(null);
         return;
      }
      if (!this.target.method_5805() || this.target.method_31481()) {
         this.stop("Gegner besiegt");
         return;
      }
      if (me.method_5739(this.target) > 14.0F) {
         this.stop("Gegner ist zu weit weg");
         return;
      }
      if (this.wait > 0) {
         this.wait--;
         return;
      }
      if (++this.stepTicks > this.timeout.getInt() + this.crystalPause.getInt()) {
         this.stop("Abgebrochen: " + switch (this.steps.get(this.index)) {
            case HIT -> "Gegner nicht erreichbar";
            case OBSIDIAN -> "kein Platz für Obsidian";
            case CRYSTAL -> "Kristall ging nicht";
         });
         return;
      }
      this.run();
   }

   private void run() {
      switch (this.steps.get(this.index)) {
         case HIT -> this.hit();
         case OBSIDIAN -> this.obsidian();
         case CRYSTAL -> this.crystal();
      }
   }

   private void hit() {
      if (this.index > 0 && this.stepTicks <= 1) {
         // Fuer den Schlag in der Luft wieder die Waffe in die Hand nehmen.
         if (this.previousSlot >= 0) InvUtil.select(this.previousSlot);
         if (this.knockWeapon.get()) this.selectKnockback();
      }
      boolean ready = this.aim(this.target, Aim.center(this.target));
      // Ist der Gegner in der Luft nicht mehr zu erreichen, ohne den Schlag mit Obsidian und Kristallen weitermachen.
      if (this.index > 0 && Aim.reachTo(this.target) > this.hitReach.get() && this.sinceDamage >= this.crystalPause.getInt() + 2) {
         this.next();
         return;
      }
      // Der erste Schlag wartet nie auf die Aufladung: hoch fliegt der Gegner auch ohne.
      // Vor dem zweiten Schlag die Schadenspause abwarten, sonst zaehlt er nicht.
      if (!ready || Aim.reachTo(this.target) > this.hitReach.get() || this.index > 0 && this.sinceDamage < this.crystalPause.getInt()) return;
      class_746 me = mc.field_1724;
      if (!me.method_5624() && mc.field_1690.field_1894.method_1434() && me.method_7344().method_7586() > 6) me.method_5728(true);
      Aim.attack(this.target);
      this.sinceDamage = 0;
      this.next();
   }

   private boolean isBase(class_2338 pos) {
      return mc.field_1687.method_8320(pos).method_27852(class_2246.field_10540) || mc.field_1687.method_8320(pos).method_27852(class_2246.field_9987);
   }

   /** Ueber dem Block muss fuer den Kristall alles frei sein. */
   private boolean roomAbove(class_2338 pos) {
      class_2338 up = pos.method_10084();
      if (!mc.field_1687.method_8320(up).method_26215()) return false;
      class_238 box = new class_238(up.method_10263(), up.method_10264(), up.method_10260(), up.method_10263() + 1.0, up.method_10264() + 2.0, up.method_10260() + 1.0);
      for (class_1297 entity : mc.field_1687.method_8335(null, box)) if (entity != this.exploded) return false;
      return true;
   }

   private boolean free(class_238 box) {
      return mc.field_1687.method_8335(null, box).isEmpty();
   }

   /**
    * Bester Platz: moeglichst genau einen Block neben (oder hinter) dem Gegner, aber nicht in seiner Flugbahn, damit
    * er das Setzen nicht blockiert. Plaetze mit zu viel Eigenschaden fallen weg.
    */
   private class_2338 findBase(boolean existing) {
      class_746 me = mc.field_1724;
      double dx = this.target.method_23317() - me.method_23317(), dz = this.target.method_23321() - me.method_23321();
      double length = Math.max(0.01, Math.hypot(dx, dz));
      dx /= length;
      dz /= length;
      // Rechts und links aus meiner Sicht.
      double sx = this.side.is("Hinter dem Gegner") ? dx : this.side.is("Links vom Gegner") ? dz : -dz;
      double sz = this.side.is("Hinter dem Gegner") ? dz : this.side.is("Links vom Gegner") ? -dx : dx;
      // Ein kleines Stueck in Flugrichtung, dann drueckt die Explosion den Gegner nicht aus der Reichweite.
      double wantX = this.target.method_23317() + sx + dx * 0.6, wantZ = this.target.method_23321() + sz + dz * 0.6;
      class_238 body = this.target.method_5829();
      class_238 path = body.method_18804(new class_243((this.target.method_23317() - this.target.field_6014) * 3.0, 0.0,
         (this.target.method_23321() - this.target.field_5969) * 3.0));
      int cx = (int)Math.floor(this.target.method_23317()), cz = (int)Math.floor(this.target.method_23321());
      int feet = (int)Math.floor(Math.min(this.target.method_23318(), me.method_23318() + 1.0) + 0.01);
      // Ohne Totem nie einen Platz nehmen, der einen selbst toeten wuerde.
      boolean totem = me.method_6047().method_31574(class_1802.field_8288) || me.method_6079().method_31574(class_1802.field_8288);
      class_2338 best = null;
      double bestScore = Double.NEGATIVE_INFINITY;
      for (int x = -3; x <= 3; x++) {
         for (int z = -3; z <= 3; z++) {
            for (int y = 1; y >= -4; y--) {
               class_2338 pos = new class_2338(cx + x, feet + y, cz + z);
               if (existing ? !this.isBase(pos) : !Aim.replaceable(pos) || !Aim.solid(pos.method_10074())) continue;
               if (!existing && !this.free(new class_238(pos))) continue;
               if (!this.roomAbove(pos)) continue;
               class_243 blast = new class_243(pos.method_10263() + 0.5, pos.method_10264() + 1.0, pos.method_10260() + 0.5);
               if (me.method_33571().method_1022(blast) > this.reach.get()) continue;
               double own = CombatUtil.crystalSelfDamage(blast);
               if (own > this.maxSelfDamage.get() || !totem && own >= CombatUtil.effectiveHealth(me) - 1.0) continue;
               double score = CombatUtil.explosionDamage(blast, this.target, 6.0);
               if (score < 3.0) continue;
               score -= Math.hypot(blast.field_1352 - wantX, blast.field_1350 - wantZ) * 25.0;
               if (!existing && path.method_994(new class_238(pos.method_10263(), pos.method_10264(), pos.method_10260(),
                  pos.method_10263() + 1.0, pos.method_10264() + 3.0, pos.method_10260() + 1.0))) score -= 40.0;
               if (score <= bestScore) continue;
               if (existing ? Aim.visibleFace(pos, class_2350.field_11036, this.reach.get()) == null && this.onlyVisible.get()
                  : Aim.placement(pos, this.reach.get(), this.onlyVisible.get()) == null) continue;
               bestScore = score;
               best = pos;
            }
         }
      }
      return best;
   }

   private void obsidian() {
      if (this.base != null && this.isBase(this.base) || this.placeBase()) this.next();
   }

   private double damageAt(class_2338 pos) {
      return CombatUtil.explosionDamage(new class_243(pos.method_10263() + 0.5, pos.method_10264() + 1.0, pos.method_10260() + 0.5), this.target, 6.0);
   }

   /** Der Kristall direkt nach einem Schlag ist staerker als der Schlag und zaehlt deshalb trotz Schadenspause. */
   private boolean followsHit() {
      for (int i = this.index - 1; i >= 0; i--) {
         if (this.steps.get(i) == Step.HIT) return true;
         if (this.steps.get(i) == Step.CRYSTAL) return false;
      }
      return false;
   }

   /** Zweiter von zwei Kristallen direkt hintereinander. */
   private boolean secondOfPair() {
      return this.index > 0 && this.steps.get(this.index - 1) == Step.CRYSTAL;
   }

   /** Schaut den besten Platz an und setzt dort Obsidian. true, sobald ein Block zum Bebauen da ist. */
   private boolean placeBase() {
      // Einen schon gesetzten Block kurz abwarten, sonst jedes Mal neu suchen, weil der Gegner fliegt.
      class_2338 fresh = this.findBase(false);
      if (fresh == null) {
         fresh = this.findBase(true);
         if (fresh != null) this.base = fresh;
         return fresh != null;
      }
      if (this.base == null || !this.base.equals(fresh) && !(this.aimed instanceof class_2338)) this.base = fresh;
      class_3965 hit = Aim.placement(this.base, this.reach.get(), this.onlyVisible.get());
      if (hit == null || !this.free(new class_238(this.base))) {
         this.base = null;
         this.aimed = null;
         return false;
      }
      int slot = InvUtil.ensureHotbar(class_1802.field_8281);
      if (slot < 0) return false;
      InvUtil.select(slot);
      return this.aim(this.base, hit.method_17784()) && Aim.use(hit);
   }

   private class_1511 findCrystal() {
      class_243 middle = new class_243(this.base.method_10263() + 0.5, this.base.method_10264() + 1.0, this.base.method_10260() + 0.5);
      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (entity instanceof class_1511 crystal && crystal != this.exploded && crystal.method_5805()
            && new class_243(crystal.method_23317(), crystal.method_23318(), crystal.method_23321()).method_1025(middle) < 1.0) return crystal;
      }
      return null;
   }

   private void crystal() {
      // Beim schnellen zweiten Kristall nicht erst einen neuen Block setzen, nur weil der Gegner etwas wegfliegt.
      boolean second = this.secondOfPair();
      double enough = second && this.pairPause.getInt() < 5 ? 3.0 : 8.0;
      // Ist der Gegner vom alten Block weggeflogen, naeher an ihm weitermachen.
      if (!this.crystalPlaced && (this.base == null || !this.isBase(this.base) || this.damageAt(this.base) < enough)) {
         class_2338 near = this.findBase(true);
         if (near != null && this.damageAt(near) >= enough) {
            this.base = near;
         } else {
            if (this.base != null && this.isBase(this.base)) this.base = null;
            this.placeBase();
            return;
         }
      }
      if (this.base == null || !this.isBase(this.base)) return;
      class_1511 crystal = this.findCrystal();
      if (crystal != null) {
         this.crystalPlaced = true;
         // Nach dem Setzen wurde schon auf diese Stelle geschaut, dann kostet das Anschauen keinen Tick mehr.
         boolean waiting = SPAWN.equals(this.aimed);
         if (!this.aim(crystal, Aim.center(crystal)) && !waiting) return;
         boolean bonus = this.followsHit();
         // Erster Kristall: erst zuenden, wenn der Gegner hoch genug fliegt. Hebt er nicht ab, geht es nach 12 Ticks weiter.
         boolean first = this.steps.indexOf(Step.CRYSTAL) == this.index;
         if (first && this.sinceStart < 12 && this.target.method_23318() - this.startHeight < this.minHeight.get()) return;
         if (Aim.reachTo(crystal) > this.reach.get() || !bonus && this.sinceDamage < (second ? this.pairPause : this.crystalPause).getInt()) return;
         Aim.attack(crystal);
         this.exploded = crystal;
         this.sinceExploded = 0;
         if (!bonus) this.sinceDamage = 0;
         this.next();
         return;
      }
      if (this.crystalPlaced) {
         if (++this.sincePlaced <= 10) {
            this.lookAtSpawn();
            return;
         }
         this.crystalPlaced = false;
      }
      class_3965 hit = Aim.visibleFace(this.base, class_2350.field_11036, this.reach.get());
      if (hit == null) {
         if (this.onlyVisible.get()) return;
         hit = new class_3965(new class_243(this.base.method_10263() + 0.5, this.base.method_10264() + 1.0, this.base.method_10260() + 0.5), class_2350.field_11036, this.base, false);
      }
      int slot = InvUtil.ensureHotbar(class_1802.field_8301);
      if (slot < 0) return;
      InvUtil.select(slot);
      if (!this.aim(this.base, hit.method_17784()) || !this.roomAbove(this.base)) return;
      // Steht der gezuendete Kristall hier noch, lehnt der Client ab, das Paket geht aber raus und der Server setzt.
      boolean ghost = this.exploded != null && !this.exploded.method_31481();
      if (Aim.use(hit) || ghost) {
         this.crystalPlaced = true;
         this.sincePlaced = 0;
         this.lookAtSpawn();
      }
   }

   /** Schon dorthin schauen, wo der Kristall gleich erscheint. */
   private void lookAtSpawn() {
      Aim.look(new class_243(this.base.method_10263() + 0.5, this.base.method_10264() + 2.2, this.base.method_10260() + 0.5));
      this.aimed = SPAWN;
   }
}
