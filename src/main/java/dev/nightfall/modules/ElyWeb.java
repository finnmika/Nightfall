package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Aim;
import dev.nightfall.util.CombatUtil;
import dev.nightfall.util.InvUtil;
import dev.nightfall.util.NotificationCenter;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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
 * Faengt Elytra-Angreifer mit der Mace ab: rechnet die Flugbahn voraus und setzt zwei Cobwebs genau hinein.
 * Im Cobweb wird er stark gebremst und verliert die Fallhoehe, von der der Mace-Schaden kommt.
 */
public final class ElyWeb extends Module {
   /** Der Client zeigt andere Spieler etwa drei Ticks spaeter, als sie wirklich sind. */
   private static final int VIEW_DELAY = 3;
   private static final int LOOK_AHEAD = 40;
   /** So lange schaut man auf den Platz, bevor gesetzt wird. */
   private static final int LOOK_TICKS = 2;

   private final NumberSetting amount = this.add(new NumberSetting("Cobwebs pro Anflug", 2.0, 1.0, 4.0, 1.0));
   private final BoolSetting onlyMace = this.add(new BoolSetting("Nur Gegner mit Mace", true));
   private final BoolSetting falling = this.add(new BoolSetting("Auch im Sturzflug ohne Elytra", true));
   private final NumberSetting lead = this.add(new NumberSetting("Setzen ab (Ticks vor dem Einschlag)", 14.0, 5.0, 30.0, 1.0));
   private final NumberSetting nearMiss = this.add(new NumberSetting("Anflug zählt ab Abstand (Blöcke)", 4.0, 1.0, 8.0, 0.5));
   private final NumberSetting reach = this.add(new NumberSetting("Bau-Reichweite", 4.5, 2.0, 6.0, 0.1));
   private final BoolSetting ownPlace = this.add(new BoolSetting("Notfalls auf meinem eigenen Platz", true));
   private final BoolSetting restoreView = this.add(new BoolSetting("Blick danach zurück", true));
   private final NumberSetting pause = this.add(new NumberSetting("Pause nach einem Anflug (Ticks)", 40.0, 0.0, 200.0, 5.0));

   /** Nur fuer den Spieltest: dort fliegen Zombies statt Spieler. */
   public boolean mobsToo;

   private final Map<Integer, Track> tracks = new HashMap<>();
   private final Set<class_2338> placed = new LinkedHashSet<>();
   private class_2338 aimed;
   private class_2338 last;
   private int aimTicks;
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

   private record Threat(class_1309 entity, class_243 position, class_243 speed, double arrival) {
   }

   public ElyWeb() {
      super("ElyWeb", "Fliegt jemand mit Elytra und Mace auf dich zu, landen zwei Cobwebs genau in seiner Flugbahn. Darin wird er gebremst und verliert den Mace-Schaden.", Category.COMBAT);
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
         class_243 at = track.points.peekLast(), middle = at.method_1031(0.0, entity.method_17682() * 0.5, 0.0);
         class_243 way = body.method_1020(middle);
         double time = way.method_1026(speed) / speed.method_1027();
         if (time < 0.0 || time > LOOK_AHEAD) continue;
         if (middle.method_1019(speed.method_1021(time)).method_1022(body) > this.nearMiss.get()) continue;
         if (best == null || time < best.arrival()) best = new Threat((class_1309)entity, at, speed, time);
      }
      return best;
   }

   /** Alle Bloecke, durch die der Koerper fliegt. grow macht ihn dicker, falls die genaue Bahn nirgends Halt bietet. */
   private Map<class_2338, Touch> path(Threat threat, double grow) {
      Map<class_2338, Touch> touched = new LinkedHashMap<>();
      class_243 speed = threat.speed();
      double half = threat.entity().method_17681() * 0.5 + grow, height = threat.entity().method_17682();
      double step = Math.min(1.0, 0.2 / speed.method_1033());
      double range = this.reach.get() + 2.0;
      // Er lenkt bis zuletzt auf mich zu: Die gerade Bahn wird deshalb zum Ende hin auf mich gebogen. Danach ist es zu spaet.
      class_746 me = mc.field_1724;
      double end = Math.max(0.5, threat.arrival());
      class_243 bend = new class_243(me.method_23317(), me.method_23318(), me.method_23321()).method_1020(threat.position().method_1019(speed.method_1021(end)));
      for (double t = 0.0; t <= end; t += step) {
         class_243 p = threat.position().method_1019(speed.method_1021(t)).method_1019(bend.method_1021(t / end * (t / end)));
         if (p.method_1022(mc.field_1724.method_33571()) > range + height) continue;
         // Boden oder Wand: weiter fliegt er nicht.
         class_2338 core = class_2338.method_49637(p.field_1352, p.field_1351 + 0.2, p.field_1350);
         if (Aim.solid(core)) break;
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

   private static int floor(double value) {
      return (int)Math.floor(value);
   }

   private boolean mine(class_2338 pos) {
      return mc.field_1724.method_5829().method_994(new class_238(pos));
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

   /** Der Block, der jetzt am meisten bringt. Kommen noch zwei, zaehlt auch der Platz darueber mit. */
   private Map.Entry<class_2338, Double> choose(Threat threat) {
      int left = this.amount.getInt() - this.placed.size();
      double soonest = VIEW_DELAY + this.ping() / 50.0 + LOOK_TICKS + 1.0;
      for (double grow : new double[]{0.0, 0.5, 1.1}) {
         Map<class_2338, Touch> path = this.path(threat, grow);
         Set<class_2338> places = new LinkedHashSet<>(path.keySet());
         // Mitten in der Luft haelt kein Cobweb: Dann kommt eins darunter und das zweite oben drauf in die Flugbahn.
         if (left > 1) for (class_2338 pos : path.keySet()) places.add(pos.method_10074());
         class_2338 best = null;
         double bestScore = Double.NEGATIVE_INFINITY, arrival = 0.0;
         for (class_2338 pos : places) {
            boolean own = this.mine(pos);
            if (own && !this.ownPlace.get()) continue;
            Touch here = path.get(pos), above = left > 1 && Aim.replaceable(pos.method_10084()) && !isWeb(pos.method_10084()) ? path.get(pos.method_10084()) : null;
            if (here == null && above == null) continue;
            if (this.placement(pos) == null) continue;
            double score = 0.0, first = Double.MAX_VALUE;
            for (Touch touch : new Touch[]{here, above}) {
               if (touch == null) continue;
               first = Math.min(first, touch.arrival());
               score += 100.0 - touch.miss() * 25.0;
            }
            // So frueh wie moeglich abfangen, aber nicht dort, wo er schon vorbei ist, bis das Cobweb steht.
            score -= first * 3.0;
            if (first < soonest) score -= 150.0;
            if (own) score -= 250.0;
            if (score <= bestScore) continue;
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
      if (this.placed.size() >= this.amount.getInt()) {
         this.finish();
         return;
      }
      Threat threat = this.threat();
      if (threat == null) {
         // Er haengt schon im ersten Cobweb: das zweite kommt direkt darueber.
         if (this.last != null && this.placement(this.last.method_10084()) != null) this.look(this.last.method_10084());
         else if (++this.idle > 6) {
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
         if (!this.warned) NotificationCenter.push("ElyWeb", "Anflug! Aber keine Cobwebs dabei");
         this.warned = true;
         return;
      }
      if (this.previousSlot < 0) this.previousSlot = InvUtil.selected();
      // Cobwebs schon vorher in die Hand nehmen, dann geht spaeter kein Tick verloren.
      InvUtil.press(slot);
      if (next.getValue() > this.lead.get()) return;
      this.look(next.getKey());
   }

   /** Hinschauen, gesetzt wird zwei Ticks spaeter. */
   private void look(class_2338 pos) {
      class_3965 hit = this.placement(pos);
      if (hit == null) return;
      if (!this.turned) {
         this.turned = true;
         this.yaw = mc.field_1724.method_36454();
         this.pitch = mc.field_1724.method_36455();
      }
      Aim.lookAtBlock(hit.method_17784(), LOOK_TICKS);
      this.aimed = pos;
      this.aimTicks = 0;
   }

   private void place() {
      class_3965 hit = this.placement(this.aimed);
      int slot = InvUtil.ensureHotbar(class_1802.field_8786);
      if (hit == null || slot < 0) {
         this.aimed = null;
         return;
      }
      this.aimTicks++;
      Aim.lookAtBlock(hit.method_17784(), Math.max(0, LOOK_TICKS - this.aimTicks));
      if (!InvUtil.press(slot) || this.aimTicks < LOOK_TICKS) return;
      if (Aim.use(hit)) {
         this.placed.add(this.aimed);
         this.last = this.aimed;
      }
      this.aimed = null;
   }

   private void finish() {
      NotificationCenter.push("ElyWeb", this.placed.size() + (this.placed.size() == 1 ? " Cobweb" : " Cobwebs") + " in die Flugbahn gesetzt");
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
