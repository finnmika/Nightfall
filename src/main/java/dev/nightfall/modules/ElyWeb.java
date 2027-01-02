package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Aim;
import dev.nightfall.util.CombatUtil;
import dev.nightfall.util.InvUtil;
import dev.nightfall.util.Lang;
import dev.nightfall.util.NotificationCenter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1802;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_3965;
import net.minecraft.class_640;
import net.minecraft.class_746;

/**
 * Faengt Elytra-Angreifer mit der Mace ab: rechnet die Flugbahn voraus und setzt zwei Cobwebs uebereinander hinein, nie in den eigenen Koerper.
 * Im Cobweb wird er stark gebremst und verliert die Fallhoehe, von der der Mace-Schaden kommt.
 */
public final class ElyWeb extends Module {
   /** Der Client zeigt andere Spieler etwa drei Ticks spaeter, als sie wirklich sind. */
   private static final int VIEW_DELAY = 3;
   private static final int LOOK_AHEAD = 40;
   /** So lange schaut man auf den Platz, bevor gesetzt wird. */
   private static final int LOOK_TICKS = 2;

   private final BoolSetting onlyMace = this.add(new BoolSetting("Nur Gegner mit Mace", true));
   private final BoolSetting falling = this.add(new BoolSetting("Auch im Sturzflug ohne Elytra", true));
   private final NumberSetting lead = this.add(new NumberSetting("Setzen ab (Ticks vor dem Einschlag)", 14.0, 5.0, 30.0, 1.0));
   private final NumberSetting nearMiss = this.add(new NumberSetting("Anflug zählt ab Abstand (Blöcke)", 4.0, 1.0, 8.0, 0.5));
   private final NumberSetting reach = this.add(new NumberSetting("Bau-Reichweite", 4.5, 2.0, 6.0, 0.1));
   private final BoolSetting restoreView = this.add(new BoolSetting("Blick danach zurück", true));
   private final NumberSetting pause = this.add(new NumberSetting("Pause nach einem Anflug (Ticks)", 40.0, 0.0, 200.0, 5.0));

   /** Nur fuer den Spieltest: dort fliegen Zombies statt Spieler. */
   public boolean mobsToo;

   private final Map<Integer, Track> tracks = new HashMap<>();
   private final Set<class_2338> placed = new LinkedHashSet<>();
   private class_2338 aimed;
   private class_2338 last;
   private int aimTicks;
   private int aimNeeded;
   private int previousSlot = -1;
   private boolean turned;
   private float yaw;
   private float pitch;
   private int cooldown;
   private int idle;
   private int ticks;
   private boolean warned;

   /** Die letzten Positionen eines Spielers. */
   private static final class Track {
      private final ArrayDeque<class_243> points = new ArrayDeque<>();
      private int seen;
      private int maceSeen = -1000;
      private int glideSeen = -1000;
      private int fastFallSeen = -1000;

      private class_243 speed() {
         if (this.points.size() < 2) return class_243.field_1353;
         class_243 first = this.points.peekFirst(), end = this.points.peekLast();
         return end.method_1020(first).method_1021(1.0 / (this.points.size() - 1));
      }
   }

   /** Wann die Flugbahn einen Block trifft und wie mittig. */
   private record Touch(double arrival, double miss) {
   }

   private record Threat(class_1309 entity, List<class_243> flight, double arrival) {
   }

   public ElyWeb() {
      super("Elytra Web", "Fliegt jemand mit Elytra und Mace auf dich zu, landen zwei Cobwebs übereinander genau in seiner Flugbahn, aber nie in dir. Darin wird er gebremst und verliert den Mace-Schaden.", Category.COMBAT);
   }

   /** Setzt gerade Cobwebs. */
   boolean busy() {
      return this.isEnabled() && this.turned;
   }

   private static boolean holdsMace(class_1309 entity) {
      return entity.method_6047().method_7909().toString().endsWith("mace") || entity.method_6079().method_7909().toString().endsWith("mace");
   }

   private boolean watches(class_1297 entity) {
      if (entity == mc.field_1724 || !(entity instanceof class_1309 living) || !living.method_5805()) return false;
      if (living instanceof class_1657 player) return !player.method_7325() && !CombatUtil.isFriend(player);
      return this.mobsToo;
   }

   private void follow() {
      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (!this.watches(entity)) continue;
         class_1309 living = (class_1309)entity;
         Track track = this.tracks.computeIfAbsent(entity.method_5628(), id -> new Track());
         class_243 now = new class_243(entity.method_23317(), entity.method_23318(), entity.method_23321());
         // Teleport oder lange nicht gesehen: von vorne anfangen.
         if (this.ticks - track.seen > 2 || !track.points.isEmpty() && track.points.peekLast().method_1022(now) > 12.0) track.points.clear();
         track.points.addLast(now);
         if (track.points.size() > 3) track.points.removeFirst();
         track.seen = this.ticks;
         if (holdsMace(living)) track.maceSeen = this.ticks;
         if (living.method_6128()) track.glideSeen = this.ticks;
         if (track.speed().field_1351 < -0.6) track.fastFallSeen = this.ticks;
      }
      this.tracks.values().removeIf(track -> this.ticks - track.seen > 100);
   }

   /**
    * Fliegt Tick fuer Tick voraus, mit denselben Formeln wie Minecraft: Mit Elytra zieht ihn sein Blick, ohne faellt er.
    * Eintrag t ist seine Position in t Ticks.
    */
   private static List<class_243> fly(class_1309 entity, class_243 at, class_243 speed) {
      List<class_243> points = new ArrayList<>();
      points.add(at);
      class_243 v = speed, look = entity.method_5828(1.0F);
      double pitch = Math.toRadians(entity.method_36455()), flatLook = Math.hypot(look.field_1352, look.field_1350), lift = Math.cos(pitch) * Math.cos(pitch);
      boolean glides = entity.method_6128(), floats = entity.method_5740();
      class_746 me = mc.field_1724;
      class_243 body = new class_243(me.method_23317(), me.method_23318() + 0.9, me.method_23321());
      // Schaut er ungefaehr zu mir, zielt er auf mich und dreht im Flug immer weiter nach.
      class_243 first = body.method_1020(at.method_1031(0.0, 1.0, 0.0));
      boolean aims = first.method_1026(look) > 0.85 * Math.max(0.01, first.method_1033());
      for (int t = 1; t <= LOOK_AHEAD; t++) {
         double x = v.field_1352, y = v.field_1351, z = v.field_1350;
         if (glides && aims) {
            class_243 to = body.method_1020(points.get(points.size() - 1).method_1031(0.0, 1.0, 0.0));
            if (to.method_1033() > 1.5) {
               look = to.method_1029();
               pitch = -Math.asin(Math.max(-1.0, Math.min(1.0, look.field_1351)));
               flatLook = Math.hypot(look.field_1352, look.field_1350);
               lift = Math.cos(pitch) * Math.cos(pitch);
            }
         }
         if (glides) {
            double fast = Math.hypot(x, z);
            if (!floats) y += 0.08 * (-1.0 + lift * 0.75);
            if (y < 0.0 && flatLook > 0.0) {
               double gain = y * -0.1 * lift;
               x += look.field_1352 * gain / flatLook;
               y += gain;
               z += look.field_1350 * gain / flatLook;
            }
            if (pitch < 0.0 && flatLook > 0.0) {
               double climb = fast * -Math.sin(pitch) * 0.04;
               x -= look.field_1352 * climb / flatLook;
               y += climb * 3.2;
               z -= look.field_1350 * climb / flatLook;
            }
            if (flatLook > 0.0) {
               x += (look.field_1352 / flatLook * fast - x) * 0.1;
               z += (look.field_1350 / flatLook * fast - z) * 0.1;
            }
            v = new class_243(x * 0.99, y * 0.98, z * 0.99);
         } else {
            v = new class_243(x * 0.91, (floats ? y : y - 0.08) * 0.98, z * 0.91);
         }
         class_243 next = points.get(points.size() - 1).method_1019(v);
         points.add(next);
         // Boden oder Wand: weiter fliegt er nicht.
         if (Aim.solid(class_2338.method_49637(next.field_1352, next.field_1351 + 0.1, next.field_1350))) break;
      }
      return points;
   }

   /** Der Angreifer, der als erster bei mir ist. */
   private Threat threat() {
      class_746 me = mc.field_1724;
      class_243 body = new class_243(me.method_23317(), me.method_23318() + 0.9, me.method_23321());
      Threat best = null;
      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (!this.watches(entity)) continue;
         Track track = this.tracks.get(entity.method_5628());
         if (track == null || track.points.size() < 2) continue;
         // Die Mace wird oft erst kurz vor dem Schlag genommen, deshalb zaehlen auch die letzten 10 Sekunden.
         if (this.onlyMace.get() && this.ticks - track.maceSeen > 200) continue;
         boolean flying = this.ticks - track.glideSeen <= 10 || this.falling.get() && this.ticks - track.fastFallSeen <= 3;
         if (!flying && !(this.mobsToo && !(entity instanceof class_1657))) continue;
         class_243 speed = track.speed();
         if (speed.method_1033() < 0.4) continue;
         class_1309 living = (class_1309)entity;
         List<class_243> flight = fly(living, track.points.peekLast(), speed);
         double half = living.method_17682() * 0.5, miss = Double.MAX_VALUE, time = 0.0;
         for (int t = 0; t < flight.size(); t++) {
            double distance = flight.get(t).method_1031(0.0, half, 0.0).method_1022(body);
            if (distance >= miss) continue;
            miss = distance;
            time = t;
         }
         // Er lenkt ja noch: Zeigt seine Flugrichtung ziemlich genau auf mich, kommt er auch an.
         class_243 way = body.method_1020(flight.get(0).method_1031(0.0, half, 0.0));
         double angle = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, way.method_1026(speed) / Math.max(1.0E-6, way.method_1033() * speed.method_1033())))));
         if (miss > this.nearMiss.get()) {
            if (angle > 10.0 || way.method_1033() > speed.method_1033() * LOOK_AHEAD) continue;
            time = way.method_1033() / speed.method_1033();
         }
         if (time < 0.5) continue;
         if (best == null || time < best.arrival()) best = new Threat(living, flight, time);
      }
      return best;
   }

   /**
    * Alle Bloecke, durch die der Koerper bis zum Einschlag fliegt. homing biegt die Bahn zum Ende hin auf mich, weil er bis
    * zuletzt zielt. grow macht ihn dicker, falls die genaue Bahn nirgends Halt bietet.
    */
   private Map<class_2338, Touch> path(Threat threat, boolean homing, double grow) {
      Map<class_2338, Touch> touched = new HashMap<>();
      class_746 me = mc.field_1724;
      List<class_243> flight = threat.flight();
      double half = threat.entity().method_17681() * 0.5 + grow, height = threat.entity().method_17682(), end = threat.arrival();
      class_243 bend = homing ? new class_243(me.method_23317(), me.method_23318(), me.method_23321()).method_1020(at(flight, end)) : class_243.field_1353;
      double range = this.reach.get() + 2.0 + height;
      for (double t = 0.0; t <= end; t += 0.1) {
         class_243 p = at(flight, t).method_1019(bend.method_1021(t / end * (t / end)));
         if (p.method_1022(me.method_33571()) > range) continue;
         if (Aim.solid(class_2338.method_49637(p.field_1352, p.field_1351 + 0.2, p.field_1350))) break;
         for (int x = floor(p.field_1352 - half); x <= floor(p.field_1352 + half); x++)
            for (int y = floor(p.field_1351 - grow); y <= floor(p.field_1351 + height + grow); y++)
               for (int z = floor(p.field_1350 - half); z <= floor(p.field_1350 + half); z++) {
                  class_2338 pos = new class_2338(x, y, z);
                  double miss = Math.hypot(x + 0.5 - p.field_1352, z + 0.5 - p.field_1350);
                  Touch before = touched.get(pos);
                  touched.put(pos, new Touch(before == null ? t : before.arrival(), before == null ? miss : Math.min(miss, before.miss())));
               }
      }
      return touched;
   }

   /** Position zwischen zwei Ticks. Ueber das Ende hinaus geht es gerade weiter. */
   private static class_243 at(List<class_243> flight, double t) {
      int last = flight.size() - 1;
      if (last == 0) return flight.get(0);
      int i = Math.min(last - 1, (int)t);
      class_243 a = flight.get(i), b = flight.get(i + 1);
      return a.method_1019(b.method_1020(a).method_1021(t - i));
   }

   private static int floor(double value) {
      return (int)Math.floor(value);
   }

   /** Hier stehe ich oder bin ich gleich. Da kommt nie ein Cobweb hin. */
   private boolean mine(class_2338 pos) {
      class_746 me = mc.field_1724;
      class_238 body = me.method_5829().method_1014(0.05), block = new class_238(pos);
      if (body.method_994(block)) return true;
      double vx = me.method_23317() - me.field_6014, vz = me.method_23321() - me.field_5969;
      for (int t = 2; t <= 6; t += 2) if (body.method_989(vx * t, 0.0, vz * t).method_994(block)) return true;
      return false;
   }

   private static boolean isWeb(class_2338 pos) {
      return mc.field_1687.method_8320(pos).method_27852(class_2246.field_10343);
   }

   /** Womit sich hier ein Cobweb setzen laesst. Auf ein vorhandenes Cobweb darf man auch klicken. */
   private class_3965 placement(class_2338 pos) {
      if (!Aim.replaceable(pos) || isWeb(pos)) return null;
      class_2338 below = pos.method_10074();
      if (isWeb(below)) {
         class_3965 onWeb = Aim.visibleFace(below, class_2350.field_11036, this.reach.get());
         if (onWeb != null) return onWeb;
      }
      return Aim.placement(pos, this.reach.get(), true);
   }

   private int ping() {
      if (mc.method_1562() == null) return 0;
      class_640 entry = mc.method_1562().method_2871(mc.field_1724.method_5667());
      return entry == null ? 0 : Math.max(0, entry.method_2959());
   }

   /**
    * Der beste Platz fuer einen Turm aus zwei Cobwebs: unten eins mit Halt, direkt darauf das zweite. Bewertet wird mit zwei
    * Flugbahnen, der berechneten und der, bei der er bis zuletzt auf mich zulenkt.
    */
   private Map.Entry<class_2338, Double> choose(Threat threat) {
      double soonest = VIEW_DELAY + this.ping() / 50.0 + LOOK_TICKS + 1.0;
      class_746 me = mc.field_1724;
      for (double grow : new double[]{0.0, 0.5, 1.1}) {
         Map<class_2338, Touch> straight = this.path(threat, false, grow), homing = this.path(threat, true, grow);
         Set<class_2338> places = new LinkedHashSet<>();
         for (Map<class_2338, Touch> path : List.of(homing, straight)) for (class_2338 pos : path.keySet()) {
            places.add(pos);
            places.add(pos.method_10074());
         }
         class_2338 best = null;
         double bestScore = Double.NEGATIVE_INFINITY, arrival = 0.0;
         for (class_2338 pos : places) {
            class_2338 up = pos.method_10084();
            if (this.mine(pos) || this.mine(up) || !Aim.replaceable(up) || isWeb(up)) continue;
            double score = 0.0, first = Double.MAX_VALUE;
            for (class_2338 cell : List.of(pos, up)) {
               Touch a = homing.get(cell), b = straight.get(cell);
               if (a != null) score += 65.0 - a.miss() * 16.0;
               if (b != null) score += 35.0 - b.miss() * 9.0;
               if (a != null) first = Math.min(first, a.arrival());
               if (b != null) first = Math.min(first, b.arrival());
            }
            if (first == Double.MAX_VALUE) continue;
            // Je weiter vor mir er haengen bleibt, desto weniger kommt er zum Schlagen.
            score += Math.min(4.0, Math.hypot(pos.method_10263() + 0.5 - me.method_23317(), pos.method_10260() + 0.5 - me.method_23321())) * 7.0;
            if (first < soonest) score -= 150.0;
            if (score <= bestScore || this.placement(pos) == null) continue;
            bestScore = score;
            best = pos;
            arrival = first;
         }
         if (best != null) return Map.entry(best, arrival);
      }
      return null;
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1761 == null) return;
      this.ticks++;
      this.follow();
      if (this.cooldown > 0) this.cooldown--;
      // Die anderen Kombis steuern gerade selbst Blick und Hotbar.
      if (mc.field_1755 != null || !mc.field_1724.method_5805() || TapCombo.anyRunning()) {
         this.stop();
         return;
      }
      if (this.cooldown > 0) return;
      if (this.aimed != null) this.place();
      if (this.placed.size() >= 2) {
         this.finish();
         return;
      }
      // Das zweite kommt immer direkt auf das erste, egal was er inzwischen macht.
      if (this.last != null) {
         class_2338 up = this.last.method_10084();
         if (this.aimed != null) return;
         if (!this.mine(up) && this.placement(up) != null) {
            this.look(up, 1);
            this.idle = 0;
         } else if (++this.idle > 20) this.finish();
         return;
      }
      Threat threat = this.threat();
      if (threat == null) {
         if (++this.idle > 6) {
            if (this.placed.isEmpty()) this.stop();
            else this.finish();
         }
         return;
      }
      this.idle = 0;
      if (this.aimed != null) return;
      Map.Entry<class_2338, Double> next = this.choose(threat);
      if (next == null || next.getValue() > this.lead.get() + 10.0) return;
      int slot = InvUtil.ensureHotbar(class_1802.field_8786);
      if (slot < 0) {
         if (!this.warned) NotificationCenter.push("Elytra Web", Lang.t("Anflug! Aber keine Cobwebs dabei"));
         this.warned = true;
         return;
      }
      if (this.previousSlot < 0) this.previousSlot = InvUtil.selected();
      // Cobwebs schon vorher in die Hand nehmen, dann geht spaeter kein Tick verloren.
      InvUtil.press(slot);
      if (next.getValue() > this.lead.get()) return;
      this.look(next.getKey(), LOOK_TICKS);
   }

   /** Hinschauen, gesetzt wird zwei Ticks spaeter. */
   private void look(class_2338 pos, int needed) {
      class_3965 hit = this.placement(pos);
      if (hit == null) return;
      if (!this.turned) {
         this.turned = true;
         this.yaw = mc.field_1724.method_36454();
         this.pitch = mc.field_1724.method_36455();
      }
      Aim.lookAtBlock(hit.method_17784(), needed);
      this.aimed = pos;
      this.aimNeeded = needed;
      this.aimTicks = 0;
   }

   private void place() {
      class_3965 hit = this.placement(this.aimed);
      int slot = InvUtil.ensureHotbar(class_1802.field_8786);
      if (hit == null || slot < 0 || this.mine(this.aimed)) {
         this.aimed = null;
         return;
      }
      this.aimTicks++;
      Aim.lookAtBlock(hit.method_17784(), Math.max(0, this.aimNeeded - this.aimTicks));
      if (!InvUtil.press(slot) || this.aimTicks < this.aimNeeded) return;
      if (Aim.use(hit)) {
         this.placed.add(this.aimed);
         this.last = this.aimed;
      }
      this.aimed = null;
   }

   private void finish() {
      NotificationCenter.push("Elytra Web", this.placed.size() == 2 ? Lang.t("2 Cobwebs übereinander in die Flugbahn gesetzt") : Lang.t("1 Cobweb gesetzt, für das zweite war kein Platz"));
      this.stop();
      this.cooldown = this.pause.getInt();
   }

   private void stop() {
      if (mc.field_1724 != null) {
         if (this.previousSlot >= 0) InvUtil.press(this.previousSlot);
         if (this.turned && this.restoreView.get()) {
            mc.field_1724.method_36456(this.yaw);
            mc.field_1724.method_36457(this.pitch);
         }
      }
      this.previousSlot = -1;
      this.turned = false;
      this.aimed = null;
      this.last = null;
      this.placed.clear();
      this.idle = 0;
      this.warned = false;
   }

   @Override
   protected void onDisable() {
      this.stop();
      this.tracks.clear();
      this.cooldown = 0;
   }

   @Override
   public void onWorldLeave() {
      this.previousSlot = -1;
      this.turned = false;
      this.stop();
      this.tracks.clear();
      this.cooldown = 0;
   }
}
