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
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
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
import net.minecraft.class_2848;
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
   private final ModeSetting weapon = this.add(new ModeSetting("Waffe", "Wenig Rückstoß", "Wenig Rückstoß", "Knockback-Waffe", "In der Hand"));
   /** Nur wenn die Kombi einen zweiten Schlag hat. */
   private final ModeSetting airWeapon;
   private final BoolSetting noSprint = this.add(new BoolSetting("Schlag ohne Sprint-Rückstoß", true));
   private final BoolSetting follow = this.add(new BoolSetting("Abstand automatisch halten", true));
   private final NumberSetting hitReach = this.add(new NumberSetting("Schlag-Reichweite", 3.0, 2.0, 6.0, 0.1));
   private final NumberSetting reach = this.add(new NumberSetting("Bau-Reichweite", 4.5, 2.0, 6.0, 0.1));
   private final ModeSetting side;
   /** Je frueher und naeher der erste Kristall zuendet, desto hoeher fliegt der Gegner. */
   private final ModeSetting lift;
   private final BoolSetting onlyVisible = this.add(new BoolSetting("Nur sichtbare Flächen anklicken", true));
   private final NumberSetting minHeight = this.add(new NumberSetting("Mindest-Flughöhe vor dem Kristall", 0.6, 0.0, 1.1, 0.1));
   private final ModeSetting noFlight = this.add(new ModeSetting("Wenn der Gegner nicht hochfliegt", "Nochmal schlagen", "Nochmal schlagen", "Abbrechen", "Trotzdem zünden"));
   private final NumberSetting lookTicks = this.add(new NumberSetting("Auf den Obsidian-Platz schauen (Ticks)", 3.0, 1.0, 10.0, 1.0));
   private final NumberSetting stepDelay = this.add(new NumberSetting("Pause zwischen Schritten (Ticks)", 0.0, 0.0, 10.0, 1.0));
   private final NumberSetting crystalPause = this.add(new NumberSetting("Schadenspause (Ticks)", 10.0, 0.0, 30.0, 1.0));
   private final NumberSetting maxSelfDamage = this.add(new NumberSetting("Höchster Eigenschaden", 12.0, 0.0, 40.0, 1.0));
   private final NumberSetting timeout = this.add(new NumberSetting("Abbruch nach (Ticks pro Schritt)", 30.0, 5.0, 100.0, 1.0));
   private final BoolSetting restoreView = this.add(new BoolSetting("Blick danach zurück", false));
   private final BoolSetting mobs = this.add(new BoolSetting("Auch bei Mobs", false));
   private final List<Step> steps;
   private class_1309 target;
   private int index;
   private int stepTicks;
   private int wait;
   private int sinceDamage;
   private int previousSlot = -1;
   private int weaponSlot = -1;
   private int aimTicks;
   /** In dieser Kombi selbst gesetzte Bloecke. Fuer sie gelten Abstand und Hoehe von vorhandenem Obsidian nicht. */
   private final java.util.Set<class_2338> placed = new java.util.HashSet<>();
   /** Hoehe des Blocks, in dem meine Fuesse stehen. */
   private int myLevel;
   /** Bloecke, auf denen in dieser Kombi schon gezuendet wurde. Der naechste Obsidian-Schritt nimmt immer einen anderen. */
   private final java.util.Set<class_2338> used = new java.util.HashSet<>();
   private float yaw;
   private float pitch;
   private class_2338 base;
   private boolean crystalPlaced;
   private int sincePlaced;
   private double startHeight;
   private int sinceStart;
   private boolean highEnough;
   /** Hoechster Punkt seit dem letzten Schlag und wie oft schon nachgeschlagen wurde. */
   private double rise;
   private int retries;
   private int liftTicks;
   private boolean walking;
   private int hits;
   private String airHit = "keiner";
   /** Gerade gezuendeter Kristall. Der Client zeigt ihn noch kurz, auf dem Server ist er schon weg. */
   private class_1511 exploded;
   private int sinceExploded;
   private boolean keyDown;
   /** Worauf im vorigen Tick geschaut wurde. Erst wenn es noch dasselbe ist, wird gehandelt. */
   private Object aimed;
   private class_3965 aimedHit;

   protected TapCombo(String name, String description, String place, String lift, Step... steps) {
      super(name, description, Category.COMBAT);
      this.steps = List.of(steps);
      this.airWeapon = this.steps.lastIndexOf(Step.HIT) > 0 ? this.add(new ModeSetting("Waffe für den Schlag in der Luft", "Axt", "Axt", "Wie beim ersten Schlag")) : null;
      this.lift = this.add(new ModeSetting("Flughöhe nach dem ersten Kristall", lift, "Niedrig", "Hoch"));
      this.side = this.add(new ModeSetting("Platz für Obsidian", place, "Beste Stelle", "Rechts vom Gegner", "Links vom Gegner", "Hinter dem Gegner"));
      if (ALL.isEmpty()) {
         ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
            for (TapCombo combo : ALL) {
               if (!combo.isEnabled()) continue;
               if (combo.target != null) return true;
               class_1297 aimed = client.field_1765 instanceof class_3966 hit ? hit.method_17782() : clicks > 0 ? throughWeb() : null;
               if (aimed == null && clicks > 0) aimed = SilentAim.pick();
               if (clicks > 0 && aimed != null && combo.trigger.is("Mein Schlag") && combo.start(aimed)) return true;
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

   /** Steckt jemand im Cobweb, sieht das Crosshair nur das Cobweb. Hier zaehlt, wer dahinter oder darin auf meiner Blicklinie steht. */
   private static class_1297 throughWeb() {
      class_746 me = mc.field_1724;
      if (me == null || !(mc.field_1765 instanceof class_3965 seen) || !mc.field_1687.method_8320(seen.method_17777()).method_27852(class_2246.field_10343)) return null;
      class_243 eye = me.method_33571(), end = eye.method_1019(me.method_5828(1.0F).method_1021(me.method_55755()));
      // Nur feste Bloecke halten den Blick auf, Cobwebs nicht.
      class_3965 wall = mc.field_1687.method_17742(new net.minecraft.class_3959(eye, end, net.minecraft.class_3959.class_3960.field_17558, net.minecraft.class_3959.class_242.field_1348, me));
      double best = eye.method_1025(wall.method_17784());
      class_1297 found = null;
      for (class_1297 entity : mc.field_1687.method_8335(me, new class_238(eye, end).method_1014(1.0))) {
         if (!(entity instanceof class_1309) || !entity.method_5805()) continue;
         java.util.Optional<class_243> point = entity.method_5829().method_1014(entity.method_5871()).method_992(eye, end);
         if (point.isEmpty() || eye.method_1025(point.get()) > best) continue;
         best = eye.method_1025(point.get());
         found = entity;
      }
      return found;
   }

   public static boolean inWeb(class_1297 entity) {
      class_238 b = entity.method_5829();
      for (double y = b.field_1322 + 0.05; y < b.field_1325; y += 0.8)
         for (double x : new double[]{b.field_1323 + 0.02, b.field_1320 - 0.02}) for (double z : new double[]{b.field_1321 + 0.02, b.field_1324 - 0.02})
            if (entity.method_73183().method_8320(class_2338.method_49637(x, y, z)).method_27852(class_2246.field_10343)) return true;
      return false;
   }

   public boolean active() {
      return this.target != null;
   }

   /** Startet die Kombi fuer AutoPvP, ohne Meldung, wenn es gerade nicht geht. */
   boolean launch(class_1309 living) {
      return this.start(living, true);
   }

   void cancel() {
      this.stop(null);
   }

   private boolean start(class_1297 entity) {
      return this.start(entity, false);
   }

   private boolean start(class_1297 entity, boolean bot) {
      // Die ObsidianBox haelt Schlaege zurueck, damit der Gegner stehen bleibt.
      if (dev.nightfall.module.ModuleManager.get(ObiTrapBot.class).isEnabled()) return false;
      if (mc.field_1724 == null || mc.field_1755 != null || anyRunning() || !(entity instanceof class_1309 living) || living instanceof class_1531 || !living.method_5805()) return false;
      if (living instanceof class_1657 player ? CombatUtil.isFriend(player) : !bot && !this.mobs.get()) return false;
      int crystals = 0;
      for (Step step : this.steps) if (step == Step.CRYSTAL) crystals++;
      this.used.clear();
      this.placed.clear();
      this.myLevel = groundLevel();
      this.target = living;
      boolean obsidian = this.count(class_1802.field_8281) > 0 || this.readyObsidian() != null || this.findBase(true, true, true) != null;
      this.target = null;
      if (this.count(class_1802.field_8301) < crystals || !obsidian) {
         if (!bot) NotificationCenter.push(this.getName(), "Du brauchst Obsidian und " + crystals + " End-Kristalle");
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
      this.highEnough = false;
      this.rise = 0.0;
      this.retries = 0;
      this.liftTicks = 0;
      this.hits = 0;
      this.airHit = "keiner";
      this.base = null;
      this.crystalPlaced = false;
      this.aimed = null;
      this.previousSlot = InvUtil.selected();
      this.yaw = mc.field_1724.method_36454();
      this.pitch = mc.field_1724.method_36455();
      this.weaponSlot = this.weaponSlot(true);
      InvUtil.press(this.weaponSlot);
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

   /** Waffe fuer den Schlag. Nach oben geht es mit jeder gleich hoch, der Knockback-Zauber schiebt nur weiter weg. */
   private int weaponSlot(boolean firstHit) {
      int own = this.previousSlot;
      if (this.weapon.is("In der Hand")) return own;
      boolean far = this.weapon.is("Knockback-Waffe");
      class_6880<class_1887> knockback = mc.field_1687.method_30349().method_46751(class_7924.field_41265).method_46747(class_1893.field_9121);
      int held = class_1890.method_8225(knockback, InvUtil.hotbarStack(own));
      int best = -1, level = held;
      for (int i = 0; i < 9; i++) {
         class_1799 stack = InvUtil.hotbarStack(i);
         int value = class_1890.method_8225(knockback, stack);
         String id = stack.method_7909().toString();
         if (far ? value <= level : value >= level || !id.endsWith("_sword") && !id.endsWith("_axe")) continue;
         level = value;
         best = i;
      }
      if (best >= 0) return best;
      // Nur eine Knockback-Waffe dabei: der erste Schlag muss bloss hochwerfen, das geht auch mit dem Obsidian.
      if (!far && firstHit && held > 0) {
         int slot = InvUtil.ensureHotbar(class_1802.field_8281);
         if (slot >= 0) return slot;
      }
      return own;
   }

   /** Axt fuer den Schlag in der Luft. Ohne Axt geht es mit der normalen Waffe weiter. */
   private int airSlot() {
      if (this.airWeapon == null || !this.airWeapon.is("Axt")) return this.weaponSlot(false);
      int best = -1, rank = -1;
      boolean empty = false;
      for (int i = 0; i < 9; i++) {
         class_1799 stack = InvUtil.hotbarStack(i);
         empty |= stack.method_7960();
         int value = axeRank(stack);
         if (value <= rank) continue;
         rank = value;
         best = i;
      }
      if (best >= 0) return best;
      // Aus dem Inventar nur auf einen leeren Platz holen, sonst fliegt Schwert oder Obsidian aus der Hotbar.
      class_1799 stored = null;
      for (int i = 9; i < 36; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (axeRank(stack) <= rank) continue;
         rank = axeRank(stack);
         stored = stack;
      }
      if (empty && stored != null) {
         int slot = InvUtil.ensureHotbar(stored.method_7909());
         if (slot >= 0) return slot;
      }
      NotificationCenter.push(this.getName(), stored == null ? "Keine Axt dabei, schlage mit der normalen Waffe" : "Leg die Axt in die Hotbar");
      return this.weaponSlot(false);
   }

   /** Je hoeher, desto staerker. -1: keine Axt. */
   private static int axeRank(class_1799 stack) {
      if (!(stack.method_7909() instanceof net.minecraft.class_1743)) return -1;
      String id = stack.method_7909().toString();
      return id.contains("netherite") ? 5 : id.contains("diamond") ? 4 : id.contains("iron") ? 3 : id.contains("copper") ? 2 : id.contains("stone") ? 1 : 0;
   }

   /** Schlaegt zu. Ohne Sprint fliegt der Gegner genauso hoch, aber nicht so weit weg. */
   private void strike() {
      class_746 me = mc.field_1724;
      boolean sprinting = me.method_5624();
      if (!this.noSprint.get() || !sprinting) {
         Aim.attack(this.target);
         return;
      }
      me.field_3944.method_52787(new class_2848(me, class_2848.class_2849.field_12985));
      me.method_5728(false);
      Aim.attack(this.target);
      me.field_3944.method_52787(new class_2848(me, class_2848.class_2849.field_12981));
      me.method_5728(true);
   }

   /**
    * Laeuft dem Gegner hinterher, damit er in Reichweite bleibt, und haelt rechtzeitig an. Weil die Kombi zum
    * Obsidian schaut, wuerde man mit gedrueckter Vorwaerts-Taste sonst auf den Block laufen und den Kristall blockieren.
    */
   private void chase() {
      if (!this.follow.get()) return;
      boolean hitComing = false;
      for (int i = Math.max(1, this.index); i < this.steps.size(); i++) if (this.steps.get(i) == Step.HIT) hitComing = true;
      double distance = Aim.reachTo(this.target);
      boolean atBlock = this.base != null && Math.hypot(this.base.method_10263() + 0.5 - mc.field_1724.method_23317(),
         this.base.method_10260() + 0.5 - mc.field_1724.method_23321()) < 2.2;
      double keep = hitComing ? 1.8 : 2.5;
      if (atBlock || distance < keep) {
         mc.field_1690.field_1894.method_23481(false);
         this.walking = true;
      } else {
         mc.field_1690.field_1894.method_23481(true);
         this.walking = true;
      }
   }

   private void stopWalking() {
      if (!this.walking) return;
      this.walking = false;
      int code = KeyBindingHelper.getBoundKeyOf(mc.field_1690.field_1894).method_1444();
      mc.field_1690.field_1894.method_23481(code >= 32 && Keys.down(mc.method_22683().method_4490(), code));
   }

   public int retries() {
      return this.retries;
   }

   /** Wie viele Schlaege der letzten Kombi wirklich rausgingen, fuer den Spieltest. */
   public int hits() {
      return this.hits;
   }

   /** Womit der Schlag in der Luft rausging, fuer den Spieltest. */
   public String airHit() {
      return this.airHit;
   }

   private void stop(String message) {
      if (message != null) NotificationCenter.push(this.getName(), message);
      if (this.target != null && mc.field_1724 != null) {
         if (this.previousSlot >= 0) InvUtil.press(this.previousSlot);
         if (this.restoreView.get()) {
            mc.field_1724.method_36456(this.yaw);
            mc.field_1724.method_36457(this.pitch);
         }
      }
      this.stopWalking();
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
      this.stopWalking();
      this.target = null;
      this.aimed = null;
      this.previousSlot = -1;
   }

   /** Schaut hin und meldet, ob dasselbe Ziel schon im vorigen Tick angeschaut wurde. */
   private boolean aim(Object what, class_243 point) {
      boolean ready = what.equals(this.aimed);
      if (what instanceof class_2338) Aim.lookAtBlock(point, Math.max(0, this.lookTicks.getInt() - (ready ? this.aimTicks + 1 : 0)));
      else Aim.look(point);
      this.aimTicks = ready ? this.aimTicks + 1 : 0;
      this.aimed = what;
      return ready;
   }

   private void next() {
      this.index++;
      this.stepTicks = 0;
      this.crystalPlaced = false;
      this.wait = this.stepDelay.getInt();
      // Jeder Obsidian-Schritt sucht einen frischen Platz, passend zur neuen Position des Gegners.
      if (this.index < this.steps.size() && this.steps.get(this.index) == Step.OBSIDIAN) {
         if (this.base != null) this.used.add(this.base.method_10062());
         this.base = null;
      }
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
      if (this.target.method_23318() - this.startHeight >= this.minHeight.get()) this.highEnough = true;
      this.rise = Math.max(this.rise, this.target.method_23318() - this.startHeight);
      this.chase();
      if (this.liftAgain()) return;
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

   /**
    * Der erste Schlag muss ihn hochwerfen, sonst bringt der Kristall kaum etwas. Kommt nichts (Schild, Schadenspause,
    * Treffer abgelehnt), wird noch einmal geschlagen. true, solange das laeuft.
    */
   private boolean liftAgain() {
      if (this.noFlight.is("Trotzdem zünden") || this.minHeight.get() <= 0.0 || this.hits == 0 || this.index == 0 || this.index > this.steps.indexOf(Step.CRYSTAL)) return false;
      // Im Cobweb kann er nicht fliegen, da zuendet die Kombi einfach neben ihm.
      if (this.highEnough || this.rise > 0.3 || inWeb(this.target)) return false;
      if (this.sinceDamage < 6 + ping() / 50) return false;
      if (this.noFlight.is("Abbrechen") || this.retries >= 3) {
         this.stop("Abgebrochen: Gegner fliegt nicht hoch");
         return true;
      }
      // Hinter dem Schild hilft nur die Axt, danach kommt der Schlag wieder durch.
      int axe = -1;
      if (this.target.method_6039()) for (int i = 0; i < 9; i++) if (axeRank(InvUtil.hotbarStack(i)) >= 0) axe = i;
      boolean inHand = InvUtil.press(axe >= 0 ? axe : this.weaponSlot(true));
      boolean ready = this.aim(this.target, Aim.center(this.target));
      if (++this.liftTicks > 40) {
         this.stop("Abgebrochen: Gegner nicht erreichbar");
         return true;
      }
      if (!ready || !inHand || this.sinceDamage < this.crystalPause.getInt() || Aim.reachTo(this.target) > this.hitReach.get()) return true;
      this.strike();
      this.hits++;
      this.retries++;
      this.liftTicks = 0;
      this.sinceDamage = 0;
      this.sinceStart = 0;
      this.stepTicks = 0;
      this.rise = 0.0;
      this.startHeight = this.target.method_23318();
      this.aimed = null;
      return true;
   }

   private static int ping() {
      if (mc.method_1562() == null) return 0;
      net.minecraft.class_640 entry = mc.method_1562().method_2871(mc.field_1724.method_5667());
      return entry == null ? 0 : Math.max(0, Math.min(1000, entry.method_2959()));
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
         this.weaponSlot = this.airSlot();
      }
      boolean inHand = InvUtil.press(this.weaponSlot);
      boolean ready = this.aim(this.target, Aim.center(this.target));
      // Ist der Gegner in der Luft nicht mehr zu erreichen, ohne den Schlag mit Obsidian und Kristallen weitermachen.
      if (this.index > 0 && Aim.reachTo(this.target) > this.hitReach.get() && this.sinceDamage >= this.crystalPause.getInt() + 2) {
         this.next();
         return;
      }
      // Der erste Schlag wartet nie auf die Aufladung: hoch fliegt der Gegner auch ohne.
      // Vor dem zweiten Schlag die Schadenspause abwarten, sonst zaehlt er nicht.
      if (!ready || !inHand || Aim.reachTo(this.target) > this.hitReach.get() || this.index > 0 && this.sinceDamage < this.crystalPause.getInt()) return;
      if (this.index > 0) this.airHit = InvUtil.hotbarStack(InvUtil.selected()).method_7909() + ", Aufladung " + Math.round(mc.field_1724.method_7261(0.5F) * 100.0F) + " %";
      this.strike();
      this.hits++;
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
      return this.findBase(existing, false, false);
   }

   /** Auch im Sprung zaehlt die Hoehe, auf der ich stehe. */
   private static int groundLevel() {
      class_2338 pos = class_2338.method_49637(mc.field_1724.method_23317(), mc.field_1724.method_23318() + 0.01, mc.field_1724.method_23321());
      for (int i = 0; i < 2 && !Aim.solid(pos.method_10074()); i++) pos = pos.method_10074();
      return pos.method_10264();
   }

   /** Fremdes Obsidian nur direkt neben dem Gegner und auf meiner Hoehe. anyHeight: wenn sich sonst nichts setzen laesst. */
   private boolean usable(class_2338 pos, boolean anyHeight) {
      if (this.placed.contains(pos)) return true;
      int dx = Math.abs(pos.method_10263() - (int)Math.floor(this.target.method_23317()));
      int dz = Math.abs(pos.method_10260() - (int)Math.floor(this.target.method_23321()));
      return dx <= 1 && dz <= 1 && (anyHeight || pos.method_10264() == this.myLevel);
   }

   /** Ein Kristall laesst sich an jeder Seite anklicken und steht trotzdem oben drauf. So geht es auch, wenn der Block hoeher liegt als ich. */
   private class_3965 clickable(class_2338 pos) {
      class_3965 top = Aim.visibleFace(pos, class_2350.field_11036, this.reach.get());
      if (top != null) return top;
      class_243 eye = mc.field_1724.method_33571();
      class_3965 best = null;
      for (class_2350 side : class_2350.values()) {
         class_3965 hit = Aim.visibleFace(pos, side, this.reach.get());
         if (hit != null && (best == null || eye.method_1025(hit.method_17784()) < eye.method_1025(best.method_17784()))) best = hit;
      }
      return best;
   }

   private static boolean isObsidian(class_2338 pos) {
      return mc.field_1687.method_8320(pos).method_27852(class_2246.field_10540);
   }

   /** Schon vorhandenes Obsidian, auf dem ein Kristall Platz hat und den Gegner gut trifft. */
   private class_2338 readyObsidian() {
      class_2338 pos = this.findBase(true, true, false);
      return pos != null && this.damageAt(pos) >= 8.0 ? pos : null;
   }

   private class_2338 findBase(boolean existing, boolean onlyObsidian, boolean anyHeight) {
      class_746 me = mc.field_1724;
      double dx = this.target.method_23317() - me.method_23317(), dz = this.target.method_23321() - me.method_23321();
      double length = Math.max(0.01, Math.hypot(dx, dz));
      dx /= length;
      dz /= length;
      // Rechts und links aus meiner Sicht.
      double sx = this.side.is("Hinter dem Gegner") ? dx : this.side.is("Links vom Gegner") ? dz : -dz;
      double sz = this.side.is("Hinter dem Gegner") ? dz : this.side.is("Links vom Gegner") ? -dx : dx;
      // Ein kleines Stueck in Flugrichtung, dann drueckt die Explosion den Gegner nicht aus der Reichweite.
      // Folgt noch ein Schlag, liegt der Block weiter hinten: dann schubst die Explosion den Gegner zu mir zurueck.
      boolean hitLater = this.steps.lastIndexOf(Step.HIT) > this.index;
      double ahead = hitLater ? this.lift.is("Hoch") && !onlyObsidian ? 1.1 : 1.6 : 0.6;
      double wantX = this.target.method_23317() + sx + dx * ahead, wantZ = this.target.method_23321() + sz + dz * ahead;
      class_238 body = this.target.method_5829();
      // Direkt nach dem Schlag weiss der Client noch nichts vom Flug, deshalb mindestens gut einen Block in Schlagrichtung.
      class_238 path = body.method_18804(new class_243(dx * 1.2, 0.0, dz * 1.2)).method_18804(new class_243((this.target.method_23317() - this.target.field_6014) * 3.0, 0.0,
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
               if (existing && this.used.contains(pos)) continue;
               if (existing && !this.usable(pos, anyHeight)) continue;
               if (onlyObsidian && !isObsidian(pos)) continue;
               // Nie Obsidian auf Obsidian stapeln.
               if (!existing && isObsidian(pos.method_10074())) continue;
               if (!existing && !this.free(new class_238(pos))) continue;
               if (!this.roomAbove(pos)) continue;
               class_243 blast = new class_243(pos.method_10263() + 0.5, pos.method_10264() + 1.0, pos.method_10260() + 0.5);
               if (me.method_33571().method_1022(blast) > this.reach.get()) continue;
               double own = CombatUtil.crystalSelfDamage(blast);
               if (own > this.maxSelfDamage.get() || !totem && own >= CombatUtil.effectiveHealth(me) - 1.0) continue;
               double score = CombatUtil.explosionDamage(blast, this.target, 6.0);
               if (score < 3.0) continue;
               if (this.side.is("Beste Stelle")) {
                  // Meisten Schaden dort, wo der Gegner gleich ist. Neben oder hinter ihm ist gleich gut.
                  double ax = this.target.method_23317() + dx * ahead, az = this.target.method_23321() + dz * ahead;
                  score -= Math.hypot(blast.field_1352 - ax, blast.field_1350 - az) * 10.0;
               } else {
                  score -= Math.hypot(blast.field_1352 - wantX, blast.field_1350 - wantZ) * 25.0;
               }
               if (path.method_994(new class_238(pos.method_10263(), pos.method_10264(), pos.method_10260(),
                  pos.method_10263() + 1.0, pos.method_10264() + 3.0, pos.method_10260() + 1.0))) score -= 40.0;
               if (score <= bestScore) continue;
               if (existing ? this.clickable(pos) == null && this.onlyVisible.get()
                  : Aim.placement(pos, this.reach.get(), this.onlyVisible.get()) == null) continue;
               bestScore = score;
               best = pos;
            }
         }
      }
      return best;
   }

   private void obsidian() {
      // Nach dem Schlag in die Luft kurz warten, damit der Block dort steht, wo der Gegner runterkommt.
      // Um die Zeit zum Hinschauen frueher anfangen, damit das Setzen selbst nicht spaeter kommt.
      if (this.index > 1 && this.sinceDamage < this.crystalPause.getInt() - 4 - this.lookTicks.getInt()) {
         Aim.look(Aim.center(this.target));
         return;
      }
      if (this.base != null && this.isBase(this.base)) {
         this.next();
         return;
      }
      // Liegt schon passendes Obsidian da, nichts setzen, sondern gleich dort weitermachen.
      class_2338 ready = this.readyObsidian();
      if (ready != null) {
         this.base = ready;
         this.next();
         return;
      }
      if (this.placeBase()) this.next();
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
         fresh = this.findBase(true, false, true);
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
      boolean inHand = InvUtil.press(slot);
      // So lange hinschauen, dass man es auch sieht. Die Kombi wird dadurch nicht langsamer, der Kristall muss ohnehin warten.
      if (!this.aim(this.base, hit.method_17784()) || this.aimTicks < this.lookTicks.getInt() || !inHand || !Aim.use(hit)) return false;
      this.placed.add(this.base.method_10062());
      return true;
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
      double enough = second ? 3.0 : 8.0;
      // Ist der Gegner vom alten Block weggeflogen, naeher an ihm weitermachen.
      if (!this.crystalPlaced && (this.base == null || !this.isBase(this.base) || this.damageAt(this.base) < enough
         || !this.roomAbove(this.base) && this.findCrystal() == null)) {
         class_2338 near = this.findBase(true);
         if (near != null && this.damageAt(near) >= enough) {
            this.base = near;
         } else {
            if (this.base != null && (this.isBase(this.base) || !this.roomAbove(this.base))) this.base = null;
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
         if (first && this.sinceStart < 12 && !this.highEnough) return;
         // Erst kurz vor dem Ende der Schadenspause zuenden: Der Gegner faellt schon wieder und fliegt nicht so hoch und weit,
         // und der naechste Kristall oder Schlag kommt direkt danach und zaehlt voll.
         // Liegt der Block im Boden statt daneben, schleudert der Kristall ohnehin viel hoeher. Dann spaeter zuenden.
         boolean inFloor = this.base.method_10264() + 1.0 <= this.startHeight + 0.01;
         int early = !first || inFloor || this.lift.is("Niedrig") ? 2 : 4;
         if (bonus && this.sinceDamage < this.crystalPause.getInt() - early) return;
         if (Aim.reachTo(crystal) > this.reach.get() || !bonus && this.sinceDamage < this.crystalPause.getInt()) return;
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
      class_3965 hit = this.clickable(this.base);
      if (hit == null) {
         if (this.onlyVisible.get()) return;
         hit = new class_3965(new class_243(this.base.method_10263() + 0.5, this.base.method_10264() + 1.0, this.base.method_10260() + 0.5), class_2350.field_11036, this.base, false);
      }
      int slot = InvUtil.ensureHotbar(class_1802.field_8301);
      if (slot < 0) return;
      boolean inHand = InvUtil.press(slot);
      if (!this.aim(this.base, hit.method_17784()) || !inHand || !this.roomAbove(this.base)) return;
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
