package dev.nightfall.modules;

import dev.nightfall.combat.Field;
import dev.nightfall.combat.TapBrain;
import dev.nightfall.combat.TapBrain.Cell;
import dev.nightfall.combat.TapBrain.Crystal;
import dev.nightfall.combat.TapBrain.Item;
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
import dev.nightfall.util.Lang;
import dev.nightfall.util.NotificationCenter;
import dev.nightfall.util.PathFinder;
import dev.nightfall.util.Theme;
import dev.nightfall.util.Walker;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.class_1294;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1511;
import net.minecraft.class_1531;
import net.minecraft.class_1569;
import net.minecraft.class_1657;
import net.minecraft.class_1743;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_1893;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_2848;
import net.minecraft.class_332;
import net.minecraft.class_3965;
import net.minecraft.class_3966;
import net.minecraft.class_746;

/**
 * D-Tap und Triple-Tap. Was wann passiert, entscheidet {@link TapBrain}; hier stehen die Augen und Haende dafuer: Welt
 * ansehen, Items nehmen, zielen, laufen. Jeder Schritt schaut sein Ziel zuerst wirklich an und handelt einen Tick spaeter.
 */
abstract class TapCombo extends Module implements TapBrain.Hands {
   private enum Start { HIT, KEY, BOT }

   private static final List<TapCombo> ALL = new ArrayList<>();
   private final boolean triple;
   private final BoolSetting onHit = this.add(new BoolSetting("Bei meinem Schlag starten", true));
   private final KeySetting key;
   private final ModeSetting pick = this.add(new ModeSetting("Ziel mit der Taste", "Wen ich anschaue", "Wen ich anschaue", "Nächster Gegner"));
   private final NumberSetting range = this.add(new NumberSetting("Auswahl-Reichweite", 20.0, 3.0, 48.0, 1.0));
   private final BoolSetting walk = this.add(new BoolSetting("Von selbst hinlaufen", true));
   private final NumberSetting patience = this.add(new NumberSetting("Auf den richtigen Moment warten (Sek.)", 10.0, 1.0, 30.0, 1.0));
   private final NumberSetting goal;
   private final NumberSetting keep = this.add(new NumberSetting("So viele Herzen behalte ich", 3.0, 0.5, 10.0, 0.5));
   private final NumberSetting most = this.add(new NumberSetting("Höchster Schaden an mir pro Kristall (Herzen)", 2.5, 0.5, 20.0, 0.5));
   private final ModeSetting side = this.add(new ModeSetting("Platz für Obsidian", "Beste Stelle", "Beste Stelle", "Rechts vom Gegner", "Links vom Gegner", "Hinter dem Gegner"));
   private final BoolSetting fresh;
   private final BoolSetting axe;
   private final ModeSetting weapon = this.add(new ModeSetting("Waffe für den ersten Schlag", "Automatisch", "Automatisch", "In der Hand"));
   private final NumberSetting lookTicks = this.add(new NumberSetting("Auf den Obsidian-Platz schauen (Ticks)", 3.0, 1.0, 10.0, 1.0));
   private final NumberSetting hitReach = this.add(new NumberSetting("Reichweite beim Schlagen", 3.0, 2.0, 6.0, 0.1));
   private final NumberSetting buildReach = this.add(new NumberSetting("Reichweite beim Setzen", 4.5, 2.0, 6.0, 0.1));
   private final NumberSetting igniteReach = this.add(new NumberSetting("Reichweite beim Zünden", 3.0, 2.0, 6.0, 0.1));
   private final BoolSetting status = this.add(new BoolSetting("Anzeigen, was gerade passiert", true));
   private final BoolSetting mobs = this.add(new BoolSetting("Auch Monster", false));

   private final Walker walker = new Walker();
   private final dev.nightfall.util.MoveKeys digKey = new dev.nightfall.util.MoveKeys();
   private boolean digging;
   private class_1309 target;
   private TapBrain brain;
   private int ticks;
   private int started;
   private int previousSlot = -1;
   private int weaponSlot = -1;
   private boolean keyDown;
   private boolean warned;
   /** Wohin ich in diesem Tick laufen soll. */
   private class_243 way;
   private boolean sprintWay;
   private boolean hop;
   private boolean stand;
   /** Was im vorigen Tick angeschaut wurde. */
   private Cell lookedCell;
   private class_3965 lookedHit;
   private int lastHurt = -100;
   /** Sein letzter Treffer an mir und mein letzter Kristall. */
   private int lastHit = -1;
   private int lastIgnite = -100;
   /** Aufladung des Schlags, so wie der Server sie zaehlt. */
   private net.minecraft.class_1792 lastItem;
   private int lastTicks;
   private int behind;
   private int rested;
   /** Nach einem Sprint-Schlag haelt mich der Server fuer langsam, bis ich einmal kurz nicht gesprintet bin. */
   private boolean resprint;
   private int resprintTicks;
   /** Der Klick, mit dem es losging, war ein ganz normaler Schlag. */
   private boolean normalHit;
   private int calm = 100;
   /** Fliegt er nach einem Schlag gar nicht hoch, rechnet die Kombi nicht mehr damit. */
   private int liftCheck = -1;
   private double liftFrom;
   private double liftBest;
   private int liftFails;
   private String airHit = "keiner";
   private String summary = "";
   private String lastPlan = "";

   protected TapCombo(String name, String description, boolean triple, int startKey) {
      super(name, description, Category.COMBAT);
      this.triple = triple;
      this.key = this.add(new KeySetting("Start-Taste", startKey));
      this.goal = this.add(new NumberSetting("Totems knacken", triple ? 3.0 : 2.0, 1.0, 10.0, 1.0));
      this.fresh = triple ? this.add(new BoolSetting("Zweites Obsidian setzen", true)) : null;
      this.axe = triple ? this.add(new BoolSetting("In der Luft mit der Axt schlagen", true)) : null;
      if (ALL.isEmpty()) {
         ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
            // Waehrend der Kombi zaehlen eigene Klicks nicht. Nur das Cobweb baut Minecraft selbst ab, mit gehaltener Taste.
            for (TapCombo combo : ALL) if (combo.target != null && combo.isEnabled()) return !combo.digging;
            if (clicks <= 0) return false;
            class_1297 aimed = client.field_1765 instanceof class_3966 hit ? hit.method_17782() : throughWeb();
            if (aimed == null) aimed = SilentAim.pick();
            if (!(aimed instanceof class_1309 living)) return false;
            for (TapCombo combo : ALL) if (combo.isEnabled() && combo.onHit.get() && combo.start(living, Start.HIT)) return !combo.normalHit;
            return false;
         });
      }
      ALL.add(this);
   }

   // ------------------------------------------------------------------ Von aussen

   public static boolean anyRunning() {
      for (TapCombo combo : ALL) if (combo.target != null) return true;
      return false;
   }

   public boolean active() {
      return this.target != null;
   }

   /** Startet die Kombi fuer AutoPvP, ohne Meldung, wenn es gerade nicht geht. */
   boolean launch(class_1309 living) {
      return this.start(living, Start.BOT);
   }

   void cancel() {
      this.stop(null);
   }

   /** Der Server meldet: Dieser hier hat gerade ein Totem verbraucht. */
   public static void popped(class_1297 entity) {
      for (TapCombo combo : ALL) if (combo.target == entity && combo.brain != null) combo.brain.popped();
   }

   /** Fuer den Spieltest. */
   public String progress() {
      return this.target == null ? "fertig" : this.brain.pops() + "/" + this.goal.getInt() + " " + this.brain.current();
   }

   public String summary() {
      return this.summary;
   }

   public int hits() {
      return this.brain == null ? 0 : this.brain.hits();
   }

   public int pops() {
      return this.brain == null ? 0 : this.brain.pops();
   }

   public String airHit() {
      return this.airHit;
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

   // ------------------------------------------------------------------ Start und Ende

   private boolean allowed(class_1297 entity, boolean bot) {
      if (entity == mc.field_1724 || !(entity instanceof class_1309 living) || living instanceof class_1531 || !living.method_5805()) return false;
      if (living instanceof class_1657 player) return !player.method_7325() && !CombatUtil.isFriend(player);
      return bot || this.mobs.get();
   }

   private boolean start(class_1309 living, Start how) {
      class_746 me = mc.field_1724;
      // Die ObsidianBox haelt Schlaege zurueck, damit der Gegner stehen bleibt.
      if (ModuleManager.get(ObiTrapBot.class).isEnabled()) return false;
      if (me == null || mc.field_1687 == null || mc.field_1755 != null || anyRunning() || !this.allowed(living, how == Start.BOT)) return false;
      int crystals = count(class_1802.field_8301);
      if (crystals < 1) {
         if (how == Start.KEY || how == Start.HIT && !this.warned) NotificationCenter.push(this.getName(), Lang.t("Du hast keine End-Kristalle dabei"));
         this.warned = true;
         return false;
      }
      if (count(class_1802.field_8281) < 1 && me.method_5739(living) < 9.0F && !field(me, living).anyBase((int)Math.floor(me.method_23318()) - 4)) {
         if (how == Start.KEY || how == Start.HIT && !this.warned) NotificationCenter.push(this.getName(), Lang.t("Du hast kein Obsidian dabei, und hier liegt auch keins", "You have no obsidian with you, and there is none here either"));
         this.warned = true;
         return false;
      }
      this.warned = false;
      this.summary = "nicht gestartet";
      this.brain = new TapBrain(this.rules());
      this.target = living;
      this.previousSlot = InvUtil.selected();
      this.weaponSlot = this.weaponSlot();
      this.ticks = 0;
      this.started = -1;
      this.lastHurt = -100;
      this.lastHit = -1;
      this.lastIgnite = -100;
      this.normalHit = false;
      this.liftFails = 0;
      this.liftCheck = -1;
      this.airHit = "keiner";
      this.lastPlan = "";
      this.lookedCell = null;
      this.calm = 100;
      if (me.method_5739(living) < 9.0F) {
         TapBrain.View view = this.view();
         this.sample(view, 0);
         this.brain.tracker().motion(living.method_23317() - living.field_6014, living.method_23318() - living.field_6036, living.method_23321() - living.field_5969);
         if (how != Start.KEY) {
            if (mc.field_1765 instanceof class_3966 hit && hit.method_17782() == living) this.brain.aimedAtEnemy();
            this.normalHit = false;
            if (!this.brain.promising(view)) {
               if (how == Start.BOT) {
                  this.target = null;
                  return false;
               }
               // Gerade geht nichts Gutes: Der Klick bleibt ein normaler Schlag, und die Kombi wartet auf den richtigen Moment.
               this.normalHit = true;
               if (mc.field_1765 instanceof class_3966 hit && hit.method_17782() == living) {
                  boolean full = this.brain.struck();
                  if (full && me.method_5624()) this.resprint = true;
               }
            }
         }
      }
      return true;
   }

   private TapBrain.Rules rules() {
      TapBrain.Rules r = new TapBrain.Rules();
      r.pops = this.goal.getInt();
      r.keep = this.keep.get() * 2.0;
      r.most = this.most.get() * 2.0;
      r.hitReach = this.hitReach.get();
      r.buildReach = this.buildReach.get();
      r.igniteReach = this.igniteReach.get();
      r.lookTicks = this.lookTicks.getInt();
      r.airHit = this.axe != null && this.axe.get();
      r.side = this.side.is("Rechts vom Gegner") ? 1 : this.side.is("Links vom Gegner") ? 2 : this.side.is("Hinter dem Gegner") ? 3 : 0;
      r.secondBase = this.fresh != null && this.fresh.get();
      r.walks = this.walk.get();
      r.longest = Integer.MAX_VALUE;
      return r;
   }

   private void stop(String message) {
      if (this.target != null && mc.field_1724 != null) {
         if (this.previousSlot >= 0) InvUtil.press(this.previousSlot);
         this.summary = (message == null ? "abgebrochen" : message) + ", " + this.brain.pops() + Lang.t(" Pops, ") + this.ticks + Lang.t(" Ticks: ") + this.brain.log();
         if (message != null) NotificationCenter.push(this.getName(), message);
      }
      this.walker.release();
      this.digKey.release();
      this.target = null;
      this.lookedCell = null;
      this.previousSlot = -1;
   }

   @Override
   protected void onDisable() {
      this.stop(null);
   }

   @Override
   public void onWorldLeave() {
      this.walker.release();
      this.digKey.release();
      this.target = null;
      this.previousSlot = -1;
   }

   // ------------------------------------------------------------------ Ziel waehlen

   private class_1309 choose() {
      class_746 me = mc.field_1724;
      class_243 eye = me.method_33571(), look = CalmCamera.view();
      boolean nearest = this.pick.is("Nächster Gegner");
      class_1309 best = null;
      double bestScore = Double.MAX_VALUE;
      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (!this.allowed(entity, false)) continue;
         double far = me.method_5739(entity);
         if (far > this.range.get()) continue;
         if (!(entity instanceof class_1657) && !(entity instanceof class_1569) && far > 6.0) continue;
         class_243 to = Aim.center(entity).method_1020(eye);
         double off = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, to.method_1026(look) / Math.max(1.0E-6, to.method_1033())))));
         // Mit dem Blick muss man nicht genau treffen, auf Entfernung sind Gegner klein.
         if (!nearest && off > 30.0) continue;
         double score = nearest ? far : off + far * 0.3;
         if (score >= bestScore) continue;
         bestScore = score;
         best = (class_1309)entity;
      }
      return best;
   }

   // ------------------------------------------------------------------ Jeder Tick

   @Override
   public void onTick() {
      class_746 me = mc.field_1724;
      if (me == null || mc.field_1687 == null || mc.field_1761 == null) return;
      this.watchHand(me);
      boolean down = mc.field_1755 == null && this.key.get() >= 32 && Keys.down(mc.method_22683().method_4490(), this.key.get());
      if (down && !this.keyDown) this.startByKey();
      this.keyDown = down;
      if (this.target == null) return;
      this.ticks++;
      if (mc.field_1755 != null || !me.method_5805()) {
         this.stop(null);
         return;
      }
      if (!this.target.method_5805() || this.target.method_31481()) {
         this.stop(this.brain.pops() > 0 ? Lang.t("Gegner besiegt, ") + this.brain.pops() + Lang.t(" Totems geknackt") : Lang.t("Gegner besiegt"));
         return;
      }
      double far = me.method_5739(this.target);
      if (far > Math.max(14.0, this.range.get() * 1.3)) {
         this.stop(Lang.t("Gegner ist zu weit weg"));
         return;
      }
      if (this.started < 0 && this.ticks > this.patience.get() * 20.0) {
         this.stop(this.why(Lang.t("Kein guter Moment gekommen")));
         return;
      }
      if (far >= 9.0) {
         this.approach(me);
         return;
      }
      TapBrain.View view = this.view();
      this.sample(view, this.brain.time() + 1);
      this.watchLift();
      this.way = null;
      this.hop = false;
      this.stand = false;
      this.digging = false;
      boolean running = this.brain.tick(view, this);
      if (!this.digging) this.digKey.release();
      String plan = this.brain.current();
      this.lastPlan = plan;
      if (this.started < 0 && (this.brain.hits() > 0 || this.brain.ignitions() > 0)) this.started = this.ticks;
      if (!running) {
         boolean weak = this.brain.note().equals("zu wenig Leben");
         this.stop(this.brain.note().equals("zu gefaehrlich") ? this.why("") : weak ? Lang.t("Abgebrochen: Du hast zu wenig Leben für noch einen Kristall", "Stopped: you have too little health for another crystal") : this.brain.pops() + Lang.t(" Totems geknackt"));
         return;
      }
      if (this.walk.get()) {
         if (this.way != null) this.walker.go(this.way.field_1352, this.target.method_23318(), this.way.field_1350, this.sprintWay && !this.resprint, true, this.hop);
         else this.walker.hold();
      }
      if (this.started >= 0 && this.brain.idle() > this.patience.get() * 20.0 || this.ticks - Math.max(0, this.started) > 600) {
         this.stop(this.brain.pops() > 0 ? this.brain.pops() + Lang.t(" Totems geknackt, dann war er außer Reichweite") : this.why(Lang.t("Abgebrochen, keine gute Stelle mehr")));
      } else if (count(class_1802.field_8301) == 0 && view.crystals.isEmpty() && this.brain.idle() > 10) {
         this.stop(Lang.t("Keine End-Kristalle mehr"));
      }
   }

   /**
    * Zaehlt mit, wie weit mein Schlag auf dem Server aufgeladen ist. Mein Bild ist dabei etwas voraus: nach einem Wechsel zwei
    * Ticks, nach einem Schlag einen. Und im ersten Moment nach dem Wechsel zeigt es noch das Tempo der alten Waffe.
    */
   private void watchHand(class_746 me) {
      net.minecraft.class_1792 item = me.method_6047().method_7909();
      int now = ((dev.nightfall.mixin.AttackTicksAccessor)me).nightfall$attackTicks();
      if (item != this.lastItem) this.behind = 2;
      else if (now < this.lastTicks) this.behind = 1;
      this.lastItem = item;
      this.lastTicks = now;
      this.rested = now - this.behind;
      if (!this.resprint) {
         this.resprintTicks = 0;
      } else if (!me.method_5624()) {
         this.resprint = false;
      } else if (++this.resprintTicks > 2) {
         // Ein anderes Modul laesst mich dauernd sprinten: Dann erfaehrt es der Server so.
         me.field_3944.method_52787(new class_2848(me, class_2848.class_2849.field_12985));
         me.field_3944.method_52787(new class_2848(me, class_2848.class_2849.field_12981));
         this.resprint = false;
      }
   }

   /** Lag es daran, dass mich jeder Kristall zu viel gekostet haette, soll man das wissen. */
   private String why(String otherwise) {
      double own = this.brain.tooHard() / 2.0;
      if (own > 50.0) return otherwise;
      String hearts = String.format(Lang.english() ? Locale.ROOT : Locale.GERMANY, "%.1f", own);
      return Lang.t("Abgebrochen: Jeder Kristall hätte dich mindestens " + hearts + " Herzen gekostet. Bessere Rüstung hilft, oder du erlaubst in den Einstellungen mehr Schaden an dir.",
         "Stopped: every crystal would have cost you at least " + hearts + " hearts. Better armor helps, or allow more damage to yourself in the settings.");
   }

   /** Start-Taste gedrueckt: Ziel suchen und loslegen. */
   public void startByKey() {
      // Noch einmal druecken bricht ab.
      if (this.target != null) {
         this.stop(Lang.t("Abgebrochen"));
         return;
      }
      if (anyRunning()) return;
      class_1309 found = this.choose();
      if (found == null) NotificationCenter.push(this.getName(), this.pick.is("Nächster Gegner") ? Lang.t("Niemand in der Nähe") : Lang.t("Schau den Gegner an"));
      else this.start(found, Start.KEY);
   }

   /** Noch weit weg: einfach hinlaufen und ihn im Blick behalten. */
   private void approach(class_746 me) {
      this.hold(Item.WEAPON);
      Aim.look(Aim.center(this.target));
      if (this.walk.get()) this.walker.go(this.target.method_23317(), this.target.method_23318(), this.target.method_23321(), true, false, true);
      if (this.brain.time() > 0) {
         // Was bis hierher gemerkt war, stimmt nicht mehr, wenn er wieder nah ist.
         TapBrain old = this.brain;
         this.brain = new TapBrain(this.rules());
         for (int i = 0; i < old.pops(); i++) this.brain.popped();
      }
   }

   private void sample(TapBrain.View view, int now) {
      class_1309 e = this.target;
      var shape = this.brain.shape();
      shape.width = e.method_17681();
      shape.tall = e.method_17682();
      shape.eye = e.method_5751();
      shape.firm = this.liftFails >= 2 ? 1.0 : CombatUtil.firmness(e);
      shape.blastFirm = Math.min(1.0, 0.15 * CombatUtil.enchantment(e, class_1893.field_9107));
      double yaw = Math.toRadians(e.method_36454());
      shape.dashX = e.method_5624() ? -Math.sin(yaw) * 0.2 : 0.0;
      shape.dashZ = e.method_5624() ? Math.cos(yaw) * 0.2 : 0.0;
      this.brain.tracker().kind(e instanceof class_1657, view.enemyPing);
      class_243 at = e.method_43389().method_60933();
      // Hat der Server noch keine Position geschickt, zaehlt die im Bild.
      if (at.method_1022(new class_243(e.method_23317(), e.method_23318(), e.method_23321())) > 8.0) at = new class_243(e.method_23317(), e.method_23318(), e.method_23321());
      this.brain.tracker().sample(view.field, shape, at.field_1352, at.field_1351, at.field_1350, e.method_24828(), now, view.ping);
   }

   /** Merkt, wenn er nach einem Schlag am Boden bleibt: Dann hilft noch mehr Schlagen auch nicht. */
   private void watchLift() {
      if (this.liftCheck < 0) return;
      this.liftBest = Math.max(this.liftBest, this.target.method_23318() - this.liftFrom);
      if (++this.liftCheck < 9 + ping(mc.field_1724) + ping(this.target)) return;
      this.liftCheck = -1;
      this.liftFails = this.liftBest < 0.15 && !inWeb(this.target) ? this.liftFails + 1 : 0;
   }

   // ------------------------------------------------------------------ Augen

   private static int ping(class_1297 entity) {
      if (mc.method_1562() == null || !(entity instanceof class_1657)) return 0;
      net.minecraft.class_640 entry = mc.method_1562().method_2871(entity.method_5667());
      return entry == null ? 0 : (int)Math.round(Math.max(0, Math.min(400, entry.method_2959())) / 50.0);
   }

   private static dev.nightfall.combat.Body body(class_1309 e) {
      var b = new dev.nightfall.combat.Body().at(e.method_23317(), e.method_23318(), e.method_23321());
      class_243 v = e.method_18798();
      b.vx = v.field_1352;
      b.vy = v.field_1351;
      b.vz = v.field_1350;
      b.ground = e.method_24828();
      b.width = e.method_17681();
      b.tall = e.method_17682();
      b.eye = e.method_5751();
      return b;
   }

   private TapBrain.View view() {
      class_746 me = mc.field_1724;
      TapBrain.View v = new TapBrain.View();
      v.field = field(me, this.target);
      v.me = body(me);
      v.myArmor = CombatUtil.armor(me);
      v.myHealth = CombatUtil.effectiveHealth(me);
      v.enemyArmor = CombatUtil.armor(this.target);
      v.enemyHealth = CombatUtil.effectiveHealth(this.target);
      v.immune = this.target.field_6008;
      v.ping = ping(me);
      v.enemyPing = ping(this.target);
      for (class_1297 entity : mc.field_1687.method_8335(null, new class_238(me.method_23317() - 7.0, me.method_23318() - 7.0, me.method_23321() - 7.0,
         me.method_23317() + 7.0, me.method_23318() + 9.0, me.method_23321() + 7.0))) {
         if (entity.method_31481()) continue;
         boolean crystal = entity instanceof class_1511;
         if (crystal) v.crystals.add(new Crystal(entity.method_5628(), entity.method_23317(), entity.method_23318(), entity.method_23321()));
         class_238 b = entity.method_5829();
         v.boxes.add(new TapBrain.Box(crystal ? entity.method_5628() : -1, b.field_1323, b.field_1322, b.field_1321, b.field_1320, b.field_1325, b.field_1324, !crystal && !(entity instanceof class_1309)));
      }
      v.obsidian = count(class_1802.field_8281);
      v.crystalCount = count(class_1802.field_8301);
      boolean mayRun = me.method_7344().method_7586() > 6 && !me.method_6115() && !me.method_6059(class_1294.field_5919);
      v.sprintIn = me.method_5624() && !this.resprint ? 0 : mayRun && this.walk.get() ? this.resprint ? 2 : 1 : 99;
      class_1799 first = InvUtil.hotbarStack(this.weaponSlot);
      v.weaponDamage = CombatUtil.weaponDamage(first);
      v.weaponPush = first.method_7960() ? 0 : CombatUtil.level(first, class_1893.field_9121);
      int axeSlot = this.axeSlot();
      v.hasAxe = axeSlot >= 0;
      v.onlyAxe = axeSlot == this.weaponSlot;
      v.weaponPeriod = CombatUtil.attackPeriod(first);
      v.axePeriod = CombatUtil.attackPeriod(InvUtil.hotbarStack(axeSlot >= 0 ? axeSlot : this.weaponSlot));
      int slot = InvUtil.selected();
      class_1799 inHand = InvUtil.hotbarStack(slot);
      v.held = slot == this.weaponSlot ? Item.WEAPON : slot == axeSlot ? Item.AXE : inHand.method_31574(class_1802.field_8281) ? Item.OBSIDIAN : inHand.method_31574(class_1802.field_8301) ? Item.CRYSTAL : null;
      // Im echten Netz kommen Pakete auch einmal einen Tick spaeter an.
      v.rested = this.rested - (v.ping > 0 ? 1 : 0);
      v.axeDamage = CombatUtil.weaponDamage(InvUtil.hotbarStack(axeSlot >= 0 ? axeSlot : this.weaponSlot));
      v.shield = this.target.method_6039() && facing(this.target, me);
      // Werde ich getroffen oder rennt er, zaehlt jeder Tick.
      if (me.field_6235 > 8) this.lastHurt = this.ticks;
      // Nach dem eigenen Kristall werde ich auch rot, das war aber nicht er.
      if (me.field_6235 == 10 && this.ticks - this.lastIgnite > v.ping + 3) this.lastHit = this.ticks;
      v.sinceHurt = this.lastHit < 0 ? 999 : this.ticks - this.lastHit + v.ping + 1;
      double speed = Math.hypot(this.target.method_23317() - this.target.field_6014, this.target.method_23321() - this.target.field_5969);
      this.calm = speed > 0.09 && this.target.method_24828() ? 0 : this.calm + 1;
      v.moving = this.calm < 20;
      v.hectic = this.calm < 20 || this.ticks - this.lastHurt < 40 && this.lastHurt >= 0;
      return v;
   }

   private static boolean facing(class_1309 e, class_746 me) {
      double yaw = Math.toRadians(e.method_5791()), dx = me.method_23317() - e.method_23317(), dz = me.method_23321() - e.method_23321();
      return -Math.sin(yaw) * dx + Math.cos(yaw) * dz > 0.0;
   }

   /** Die Bloecke rund um uns beide, vereinfacht. */
   private static Field field(class_746 me, class_1309 enemy) {
      int size = 27, height = 24;
      int x0 = (int)Math.floor((me.method_23317() + enemy.method_23317()) / 2.0) - size / 2, z0 = (int)Math.floor((me.method_23321() + enemy.method_23321()) / 2.0) - size / 2;
      int y0 = (int)Math.floor(Math.min(me.method_23318(), enemy.method_23318())) - 7;
      Field f = new Field(x0, y0, z0, size, height);
      class_2338.class_2339 pos = new class_2338.class_2339();
      for (int y = y0; y < y0 + height; y++) for (int z = z0; z < z0 + size; z++) for (int x = x0; x < x0 + size; x++) {
         class_2680 state = mc.field_1687.method_8320(pos.method_10103(x, y, z));
         if (!state.method_26215()) f.set(x, y, z, kind(state, pos));
      }
      return f;
   }

   private static byte kind(class_2680 state, class_2338 pos) {
      if (state.method_27852(class_2246.field_10540) || state.method_27852(class_2246.field_9987)) return Field.BASE;
      if (state.method_27852(class_2246.field_10343)) return Field.WEB;
      var shape = state.method_26220(mc.field_1687, pos);
      if (shape.method_1110() || shape.method_1107().field_1325 < 0.3) return state.method_45474() ? PathFinder.dangerous(pos) ? Field.DANGER : Field.SOFT : Field.DECOR;
      return Field.SOLID;
   }

   public static int count(net.minecraft.class_1792 item) {
      int count = mc.field_1724.method_6079().method_31574(item) ? mc.field_1724.method_6079().method_7947() : 0;
      for (int i = 0; i < 36; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (stack.method_31574(item)) count += stack.method_7947();
      }
      return count;
   }

   // ------------------------------------------------------------------ Haende

   /** Staerkste Waffe ohne Rueckstoss-Zauber: Der wirft nur weiter weg, nicht hoeher. */
   private int weaponSlot() {
      int own = InvUtil.selected();
      if (this.weapon.is("In der Hand")) return own;
      int best = -1;
      double most = 0.0;
      for (int i = 0; i < 9; i++) {
         class_1799 stack = InvUtil.hotbarStack(i);
         String id = stack.method_7909().toString();
         if (!id.endsWith("_sword") && !id.endsWith("_axe") && !id.endsWith("trident") && !id.endsWith("mace")) continue;
         // Schwerter laden schneller auf als Aexte.
         double value = CombatUtil.weaponDamage(stack) + (id.endsWith("_sword") ? 4.0 : 0.0) - 6.0 * CombatUtil.level(stack, class_1893.field_9121) + (i == own ? 0.5 : 0.0);
         if (best >= 0 && value <= most) continue;
         most = value;
         best = i;
      }
      return best >= 0 ? best : own;
   }

   /** Beste Axt in der Hotbar, sonst -1. Liegt sie im Inventar und ist ein Platz frei, kommt sie dorthin. */
   private int axeSlot() {
      int best = -1, rank = -1;
      boolean empty = false;
      for (int i = 0; i < 9; i++) {
         class_1799 stack = InvUtil.hotbarStack(i);
         empty |= stack.method_7960();
         if (axeRank(stack) <= rank) continue;
         rank = axeRank(stack);
         best = i;
      }
      if (best >= 0 || !empty) return best;
      for (int i = 9; i < 36; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (axeRank(stack) >= 0) return InvUtil.ensureHotbar(stack.method_7909());
      }
      return -1;
   }

   /** Je hoeher, desto staerker. -1: keine Axt. */
   private static int axeRank(class_1799 stack) {
      if (!(stack.method_7909() instanceof class_1743)) return -1;
      String id = stack.method_7909().toString();
      return id.contains("netherite") ? 5 : id.contains("diamond") ? 4 : id.contains("iron") ? 3 : id.contains("copper") ? 2 : id.contains("stone") ? 1 : 0;
   }

   @Override
   public boolean hold(Item item) {
      int axeSlot = item == Item.AXE ? this.axeSlot() : -1;
      int slot = switch (item) {
         case WEAPON -> this.weaponSlot;
         case AXE -> axeSlot >= 0 ? axeSlot : this.weaponSlot;
         case OBSIDIAN -> InvUtil.ensureHotbar(class_1802.field_8281);
         case CRYSTAL -> InvUtil.ensureHotbar(class_1802.field_8301);
      };
      return slot >= 0 && InvUtil.press(slot);
   }

   /** Geklickt wird erst im naechsten Tick, und dann stehe ich schon ein Stueck weiter. Gezielt wird deshalb von dort aus. */
   private static class_243 fromNext(class_243 point) {
      class_746 me = mc.field_1724;
      return point.method_1031(me.field_6014 - me.method_23317(), me.method_24828() ? 0.0 : -me.method_18798().field_1351, me.field_5969 - me.method_23321());
   }

   private static class_243 middle(class_1309 enemy) {
      return Aim.center(enemy).method_1031(enemy.method_23317() - enemy.field_6014, enemy.method_23318() - enemy.field_6036, enemy.method_23321() - enemy.field_5969);
   }

   @Override
   public void lookEnemy() {
      Aim.look(fromNext(middle(this.target)));
      this.lookedCell = null;
   }

   @Override
   public void lookCrystal(Crystal crystal) {
      Aim.look(fromNext(new class_243(crystal.x(), crystal.y() + 1.0, crystal.z())));
      this.lookedCell = null;
   }

   @Override
   public void lookSpawn(Cell cell) {
      Aim.look(fromNext(new class_243(cell.cx(), cell.cy() + 1.0, cell.cz())));
      this.lookedCell = null;
   }

   private static class_2338 pos(Cell cell) {
      return new class_2338(cell.x(), cell.y(), cell.z());
   }

   /** Ein Kristall laesst sich an jeder Seite anklicken und steht trotzdem oben drauf. So geht es auch, wenn der Block hoeher liegt als ich. */
   private static class_3965 clickable(class_2338 pos, double reach) {
      class_3965 top = Aim.visibleFace(pos, class_2350.field_11036, reach);
      if (top != null) return top;
      class_243 eye = mc.field_1724.method_33571();
      class_3965 best = null;
      for (class_2350 side : class_2350.values()) {
         class_3965 hit = Aim.visibleFace(pos, side, reach);
         if (hit != null && (best == null || eye.method_1025(hit.method_17784()) < eye.method_1025(best.method_17784()))) best = hit;
      }
      return best;
   }

   private class_3965 hitFor(Cell cell, boolean crystal, double reach) {
      return crystal ? clickable(pos(cell), reach) : Aim.placement(pos(cell), reach, true);
   }

   @Override
   public boolean lookBlock(Cell cell, boolean crystal, int ticks) {
      class_3965 hit = this.hitFor(cell, crystal, this.buildReach.get());
      // Noch etwas zu weit weg: schon einmal hinschauen.
      if (hit == null) hit = this.hitFor(cell, crystal, this.buildReach.get() + 2.5);
      if (hit == null) return false;
      Aim.lookAtBlock(fromNext(hit.method_17784()), ticks);
      this.lookedCell = cell;
      this.lookedHit = hit;
      return true;
   }

   /** Der Punkt, auf den ich gerade schaue, wenn er noch in Reichweite ist, sonst ein neuer. */
   private class_3965 clickPoint(Cell cell, boolean crystal) {
      class_3965 seen = this.lookedHit;
      if (seen != null && cell.equals(this.lookedCell) && seen.method_17777().equals(pos(cell)) == crystal
         && mc.field_1724.method_33571().method_1022(seen.method_17784()) <= this.buildReach.get()) return seen;
      return this.hitFor(cell, crystal, this.buildReach.get());
   }

   @Override
   public boolean strike(boolean sprint) {
      class_746 me = mc.field_1724;
      boolean ground = this.target.method_24828(), running = me.method_5624();
      String held = InvUtil.hotbarStack(InvUtil.selected()).method_7909() + Lang.t(", Aufladung ") + Math.round(me.method_7261(0.5F) * 100.0F) + " %";
      if (!sprint && running) {
         // Ohne Sprint fliegt er genauso hoch, aber nicht so weit weg.
         me.field_3944.method_52787(new class_2848(me, class_2848.class_2849.field_12985));
         me.method_5728(false);
         Aim.attack(this.target);
         me.field_3944.method_52787(new class_2848(me, class_2848.class_2849.field_12981));
         me.method_5728(true);
      } else {
         Aim.attack(this.target);
         if (sprint) this.resprint = true;
      }
      if (ground) {
         this.liftCheck = 0;
         this.liftFrom = this.target.method_23318();
         this.liftBest = 0.0;
      } else {
         this.airHit = held;
      }
      return true;
   }

   @Override
   public boolean ignite(Crystal crystal) {
      class_1297 entity = mc.field_1687.method_8469(crystal.id());
      if (entity == null || entity.method_31481()) return false;
      this.lastIgnite = this.ticks;
      Aim.attack(entity);
      return true;
   }

   @Override
   public boolean build(Cell cell) {
      class_3965 hit = this.clickPoint(cell, false);
      return hit != null && Aim.use(hit);
   }

   @Override
   public boolean put(Cell cell) {
      class_3965 hit = this.clickPoint(cell, true);
      if (hit == null) return false;
      // Zeigt der Client hier noch den eben gezuendeten Kristall, lehnt er ab. Das Paket geht trotzdem raus und der Server setzt.
      boolean ghost = !mc.field_1687.method_8335(null, new class_238(cell.x(), cell.y() + 1.0, cell.z(), cell.x() + 1.0, cell.y() + 3.0, cell.z() + 1.0)).isEmpty();
      return Aim.use(hit) || ghost;
   }

   /** Haelt die Angriffstaste, waehrend ich auf das Cobweb schaue. Den Rest macht Minecraft selbst, wie beim Abbauen von Hand. */
   @Override
   public void dig(Cell cell) {
      class_243 eye = mc.field_1724.method_33571(), middle = new class_243(cell.x() + 0.5, cell.y() + 0.5, cell.z() + 0.5);
      Aim.look(middle.method_1019(eye.method_1020(middle).method_1029().method_1021(0.3)));
      this.lookedCell = null;
      this.digKey.set(mc.field_1690.field_1886, true);
      this.digging = true;
   }

   @Override
   public double selfDamage(double x, double y, double z) {
      return CombatUtil.crystalSelfDamage(new class_243(x, y, z));
   }

   @Override
   public void walk(double x, double z, boolean sprint) {
      this.way = new class_243(x, 0.0, z);
      this.sprintWay = sprint;
   }

   @Override
   public void stay() {
      this.way = null;
   }

   @Override
   public void hop() {
      this.hop = true;
   }

   // ------------------------------------------------------------------ Anzeige

   private String phase() {
      double far = mc.field_1724.method_5739(this.target);
      if (far >= 9.0) return String.format(Locale.ROOT, Lang.t("läuft hin, noch %.0f Blöcke"), far);
      String plan = this.lastPlan;
      if (plan.equals("-")) return far > 4.5 ? Lang.t("läuft hin") : Lang.t("wartet auf den richtigen Moment");
      String first = plan.substring(0, Math.max(0, plan.indexOf(' ') < 0 ? plan.length() : plan.indexOf(' '))).replace(",", "");
      return switch (first) {
         case "Schlag" -> this.target.method_24828() ? Lang.t("schlägt ihn hoch") : Lang.t("trifft ihn in der Luft");
         case "Obsidian" -> Lang.t("setzt Obsidian");
         case "Kristall" -> Lang.t("setzt den Kristall");
         default -> Lang.t("zündet gleich");
      };
   }

   @Override
   public void renderHud(class_332 ctx) {
      if (this.target == null || !this.status.get() || mc.field_1724 == null) return;
      int goal = this.goal.getInt(), pops = Math.min(goal, this.brain.pops());
      String title = this.target.method_5477().getString(), text = this.phase();
      int x = ctx.method_51421() / 2, y = ctx.method_51443() / 2 + 16;
      int w = Math.max(goal * 9, Math.max(mc.field_1772.method_1727(title), mc.field_1772.method_1727(text))) + 14;
      ctx.method_25294(x - w / 2, y, x + w / 2, y + 35, Theme.HUD_PANEL);
      ctx.method_51433(mc.field_1772, title, x - mc.field_1772.method_1727(title) / 2, y + 4, Theme.TEXT, false);
      for (int i = 0; i < goal; i++) ctx.method_25294(x - goal * 9 / 2 + i * 9 + 1, y + 15, x - goal * 9 / 2 + i * 9 + 8, y + 20, i < pops ? Theme.ACCENT : 0xFF3A3A44);
      ctx.method_51433(mc.field_1772, text, x - mc.field_1772.method_1727(text) / 2, y + 24, Theme.TEXT_DIM, false);
   }
}
