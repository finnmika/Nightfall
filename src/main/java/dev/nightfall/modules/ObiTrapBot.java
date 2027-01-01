package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Aim;
import dev.nightfall.util.CombatUtil;
import dev.nightfall.util.InvUtil;
import dev.nightfall.util.MoveKeys;
import dev.nightfall.util.NotificationCenter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.class_1268;
import net.minecraft.class_1269;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1531;
import net.minecraft.class_1657;
import net.minecraft.class_1802;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_3965;
import net.minecraft.class_746;

/**
 * Schliesst das Ziel so eng wie moeglich in Obsidian ein.
 *
 * Innenraum = genau die Bloecke, in denen das Ziel steht (im Idealfall 1 x 2).
 * Steht man selbst direkt daneben, gehoert der eigene Platz mit zum Innenraum.
 * Gebaut werden nur Bloecke, die mit einer Flaeche an den Innenraum grenzen; Kanten und Ecken bleiben frei.
 */
public final class ObiTrapBot extends Module {
   private final ModeSetting trigger = this.add(new ModeSetting("Auslöser", "Schlag", "Schlag", "Nächster Gegner"));
   private final BoolSetting includeSelf = this.add(new BoolSetting("Mich mit einboxen (direkt daneben)", true));
   private final NumberSetting perTick = this.add(new NumberSetting("Blöcke pro Tick", 2.0, 1.0, 20.0, 1.0));
   private final NumberSetting delay = this.add(new NumberSetting("Pause (Ticks)", 0.0, 0.0, 20.0, 1.0));
   private final NumberSetting reach = this.add(new NumberSetting("Bau-Reichweite", 4.5, 2.0, 6.0, 0.1));
   private final BoolSetting realLook = this.add(new BoolSetting("Blöcke wirklich anschauen", true));
   private final NumberSetting lookTicks = this.add(new NumberSetting("Auf jeden Block schauen (Ticks)", 2.0, 1.0, 10.0, 1.0));
   private final BoolSetting onlyVisible = this.add(new BoolSetting("Nur sichtbare Flächen anklicken", false));
   private final BoolSetting restoreView = this.add(new BoolSetting("Blick danach zurück", true));
   private final ModeSetting webs = this.add(new ModeSetting("Cobwebs", "Zuerst", "Zuerst", "Danach", "Aus"));
   private final BoolSetting blockHit = this.add(new BoolSetting("Schlag nicht durchlassen", true));
   private final ModeSetting help = this.add(new ModeSetting("Wenn ein Block nicht geht", "Hüpfen und hinlaufen", "Hüpfen und hinlaufen", "Nur hüpfen", "Nur hinlaufen", "Nichts"));
   private final BoolSetting stayOn = this.add(new BoolSetting("Danach angeschaltet lassen", false));
   private final NumberSetting timeout = this.add(new NumberSetting("Abbruch nach (Sek.)", 8.0, 2.0, 60.0, 1.0));

   private class_1309 target;
   private class_2338 aimedAt;
   private int aimTicks;
   private class_3965 aimedHit;
   private class_2338 webAimed;
   private int webTries;
   private boolean turned;
   private float yaw;
   private float pitch;
   private int previousSlot = -1;
   private int ticks;
   private int wait;
   private int closedTicks;
   private int lastProgress;
   private final Map<class_2338, Integer> lastTry = new HashMap<>();
   private final Map<class_2338, Integer> tries = new HashMap<>();
   private final MoveKeys keys = new MoveKeys();
   private int stuck;
   /** Wie oft gehuepft und wie viele Ticks gelaufen wurde, fuer den Spieltest. */
   public int jumps;
   public int steps;

   public ObiTrapBot() {
      super("ObsidianBox", "Hält den Gegner mit Cobwebs fest und schließt ihn so eng wie möglich in Obsidian ein. Dein Schlag geht dabei nicht durch. Stehst du direkt daneben, wirst du mit eingeboxt.", Category.COMBAT);
      AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
         if (this.isEnabled() && world.method_8608() && hand == class_1268.field_5808 && player == mc.field_1724
            && entity instanceof class_1309 living && !(entity instanceof class_1531)
            && !(entity instanceof class_1657 other && CombatUtil.isFriend(other))) {
            if (this.trigger.is("Schlag")) this.begin(living);
            // FAIL schickt den Schlag gar nicht erst an den Server, sonst fliegt der Gegner aus der Box.
            if (this.blockHit.get()) return class_1269.field_5814;
         }
         return class_1269.field_5811;
      });
   }

   private void begin(class_1309 living) {
      if (this.target == living) return;
      this.reset();
      this.target = living;
      NotificationCenter.push("ObsidianBox", "Boxe " + living.method_5477().getString() + " ein");
   }

   private void reset() {
      if (this.previousSlot >= 0 && mc.field_1724 != null) InvUtil.press(this.previousSlot);
      this.previousSlot = -1;
      this.target = null;
      this.aimedAt = null;
      this.aimedHit = null;
      this.webAimed = null;
      this.webTries = 0;
      if (this.turned && this.restoreView.get() && mc.field_1724 != null) {
         mc.field_1724.method_36456(this.yaw);
         mc.field_1724.method_36457(this.pitch);
      }
      this.turned = false;
      this.ticks = 0;
      this.wait = 0;
      this.closedTicks = 0;
      this.lastProgress = 0;
      this.lastTry.clear();
      this.tries.clear();
      this.keys.release();
      this.stuck = 0;
   }

   private void finish(String message) {
      this.reset();
      NotificationCenter.push("ObsidianBox", message);
      if (!this.stayOn.get() || this.trigger.is("Nächster Gegner")) this.setEnabled(false);
   }

   @Override
   protected void onDisable() {
      this.reset();
   }

   @Override
   public void onWorldLeave() {
      this.reset();
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1761 == null) return;
      if (this.target == null) {
         if (this.trigger.is("Nächster Gegner")) {
            class_1657 nearest = CombatUtil.nearestPlayer(this.reach.get() + 1.0);
            if (nearest != null) this.begin(nearest);
         }
         if (this.target == null) return;
      }
      if (!this.target.method_5805() || this.target.method_31481()) {
         this.finish("Ziel ist weg");
         return;
      }
      this.ticks++;
      if (this.ticks - this.lastProgress > this.timeout.getInt() * 20) {
         this.finish("Abgebrochen: Box ließ sich nicht schließen");
         return;
      }
      if (this.wait > 0) {
         this.wait--;
         return;
      }

      // Zuerst festhalten, dann in Ruhe zubauen.
      if (this.webs.is("Zuerst") && this.placeWeb()) return;

      Set<class_2338> inside = this.interior();
      List<class_2338> open = this.openShell(inside);
      if (open.isEmpty()) {
         this.keys.release();
         // Kurz warten: Lehnt der Server einen Block ab, taucht die Luecke wieder auf.
         if (++this.closedTicks < 5) return;
         if (this.webs.is("Danach") && this.placeWeb()) return;
         this.finish("Box ist zu");
         return;
      }
      this.closedTicks = 0;

      int slot = InvUtil.ensureHotbar(class_1802.field_8281);
      if (slot < 0) {
         this.finish("Kein Obsidian im Inventar");
         return;
      }
      if (this.previousSlot < 0) this.previousSlot = InvUtil.selected();
      // Noch nicht in der Hand: schon hinschauen geht, gesetzt wird erst danach.
      boolean inHand = InvUtil.press(slot);
      if (!inHand && (!this.realLook.get() || this.aimedAt != null)) return;

      if (this.realLook.get()) {
         this.placeLooking(open, inside);
         return;
      }
      int placed = 0;
      for (class_2338 pos : open) {
         if (placed >= this.perTick.getInt()) break;
         if (this.tryPlace(pos)) placed++;
      }
      // Decke oder Boden haengen ohne Kanten in der Luft: dann genau einen Stuetzblock setzen.
      if (placed == 0) {
         for (class_2338 pos : open) {
            if (this.hasSupport(pos) || this.occupied(pos)) continue;
            class_2338 helper = this.findHelper(pos, inside);
            if (helper != null && this.tryPlace(helper)) {
               placed++;
               break;
            }
         }
      }
      this.helpOut(open);
      if (placed > 0) {
         this.lastProgress = this.ticks;
         this.wait = this.delay.getInt();
      }
   }

   /** Pro Tick ein Block: den im vorigen Tick angeschauten setzen, dann den naechsten anschauen. */
   private void placeLooking(List<class_2338> open, Set<class_2338> inside) {
      if (this.aimedAt != null) {
         class_2338 pos = this.aimedAt;
         class_3965 hit = this.aimedHit;
         if (++this.aimTicks < this.lookTicks.getInt() && this.replaceable(pos) && !this.occupied(pos)) {
            Aim.lookAtBlock(hit.method_17784());
            return;
         }
         this.aimedAt = null;
         this.aimedHit = null;
         if (this.replaceable(pos) && !this.occupied(pos)) {
            this.lastTry.put(pos, this.ticks);
            this.tries.merge(pos, 1, Integer::sum);
            if (Aim.use(hit)) {
               this.lastProgress = this.ticks;
               this.wait = this.delay.getInt();
            }
         }
      }
      class_2338 next = null;
      class_3965 nextHit = null;
      for (class_2338 pos : open) {
         nextHit = this.canAim(pos);
         if (nextHit != null) {
            next = pos;
            break;
         }
      }
      if (next == null) {
         // Decke oder Boden haengen ohne Kanten in der Luft: dann genau einen Stuetzblock setzen.
         for (class_2338 pos : open) {
            if (this.hasSupport(pos) || this.occupied(pos)) continue;
            class_2338 helper = this.findHelper(pos, inside);
            nextHit = helper == null ? null : this.canAim(helper);
            if (nextHit != null) {
               next = helper;
               break;
            }
         }
      }
      this.helpOut(open);
      if (next == null) return;
      this.rememberView();
      Aim.lookAtBlock(nextHit.method_17784());
      this.aimTicks = 0;
      this.aimedAt = next;
      this.aimedHit = nextHit;
   }

   /**
    * Kommt man an eine Stelle nicht ran (zu weit, zu hoch, ich stehe im Weg oder der Server lehnt sie immer wieder ab),
    * hilft huepfen oder ein Stueck laufen. Sobald wieder ein Block geht, wird losgelassen.
    */
   private void helpOut(List<class_2338> open) {
      class_2338 problem = null;
      for (class_2338 pos : open) {
         boolean refused = this.tries.getOrDefault(pos, 0) >= 3;
         Integer last = this.lastTry.get(pos);
         if (!refused && last != null && this.ticks - last < 4) continue;
         if (!refused && !this.occupied(pos) && Aim.placement(pos, this.reach.get(), this.onlyVisible.get()) != null) {
            // Hier geht noch etwas ohne Hilfe.
            this.stuck = 0;
            this.keys.release();
            return;
         }
         if (problem == null && this.replaceable(pos)) problem = pos;
      }
      if (problem == null || this.help.is("Nichts")) {
         this.keys.release();
         return;
      }
      // Kurz abwarten, oft loest es sich von selbst.
      if (++this.stuck < 3) return;
      class_746 me = mc.field_1724;
      class_243 eye = me.method_33571(), middle = class_243.method_24953(problem);
      double dx = middle.field_1352 - eye.field_1352, dy = middle.field_1351 - eye.field_1351, dz = middle.field_1350 - eye.field_1350;
      double flat = Math.hypot(dx, dz), limit = this.reach.get() - 0.2;
      boolean mayJump = !this.help.is("Nur hinlaufen"), mayWalk = !this.help.is("Nur hüpfen");
      boolean inWay = cells(me).contains(problem);
      boolean tooFar = Math.sqrt(flat * flat + dy * dy) > limit;
      // Am hoechsten Punkt des Sprungs sind die Augen gut 1,2 Bloecke hoeher.
      boolean jumpReaches = Math.hypot(flat, dy - 1.2) <= limit;
      boolean jump = mayJump && (!tooFar && !inWay || tooFar && dy > 0.5 && jumpReaches || !mayWalk || flat < 1.0);
      this.keys.release();
      if (jump) {
         if (me.method_24828()) this.jumps++;
         this.keys.set(mc.field_1690.field_1903, true);
         return;
      }
      if (!mayWalk) return;
      this.rememberView();
      Aim.look(inWay ? this.target.method_33571() : middle);
      // Steh ich selbst im Weg, rueckwaerts vom Gegner weg. Nie ueber eine Kante laufen.
      double turn = inWay ? -1.0 : 1.0;
      double tx = inWay ? this.target.method_23317() - me.method_23317() : dx, tz = inWay ? this.target.method_23321() - me.method_23321() : dz;
      double length = Math.max(0.01, Math.hypot(tx, tz));
      class_2338 ahead = class_2338.method_49637(me.method_23317() + turn * tx / length, me.method_23318() - 0.5, me.method_23321() + turn * tz / length);
      if (!this.solid(ahead) && !this.solid(ahead.method_10074()) && !this.solid(ahead.method_10084())) return;
      this.steps++;
      this.keys.set(inWay ? mc.field_1690.field_1881 : mc.field_1690.field_1894, true);
      if (me.field_5976 && mayJump) this.keys.set(mc.field_1690.field_1903, true);
   }

   private class_3965 canAim(class_2338 pos) {
      if (!this.replaceable(pos) || this.occupied(pos)) return null;
      Integer last = this.lastTry.get(pos);
      if (last != null && this.ticks - last < 4) return null;
      return Aim.placement(pos, this.reach.get(), this.onlyVisible.get());
   }

   // ---------------------------------------------------------------- Form der Box

   /** Alle Bloecke, die der Koerper der Entity beruehrt. */
   private static Set<class_2338> cells(class_1297 entity) {
      class_238 box = entity.method_5829();
      Set<class_2338> cells = new LinkedHashSet<>();
      int minX = (int)Math.floor(box.field_1323 + 1.0E-4), maxX = (int)Math.floor(box.field_1320 - 1.0E-4);
      int minY = (int)Math.floor(box.field_1322 + 1.0E-4), maxY = (int)Math.floor(box.field_1325 - 1.0E-4);
      int minZ = (int)Math.floor(box.field_1321 + 1.0E-4), maxZ = (int)Math.floor(box.field_1324 - 1.0E-4);
      for (int x = minX; x <= maxX; x++)
         for (int y = minY; y <= maxY; y++)
            for (int z = minZ; z <= maxZ; z++) cells.add(new class_2338(x, y, z));
      return cells;
   }

   /** Springt jemand, zaehlt der Platz am Boden, sonst waere die Box einen Block zu hoch. */
   private Set<class_2338> standing(class_1297 entity) {
      Set<class_2338> body = cells(entity);
      if (entity.method_24828()) return body;
      int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
      for (class_2338 p : body) {
         low = Math.min(low, p.method_10264());
         high = Math.max(high, p.method_10264());
      }
      for (int drop = 0; drop <= 2; drop++) {
         for (class_2338 p : body) {
            if (p.method_10264() != low || !this.solid(new class_2338(p.method_10263(), low - drop - 1, p.method_10260()))) continue;
            int height = Math.min(2, high - low + 1);
            Set<class_2338> ground = new LinkedHashSet<>();
            for (class_2338 q : body)
               for (int y = 0; y < height; y++) ground.add(new class_2338(q.method_10263(), low - drop + y, q.method_10260()));
            return ground;
         }
      }
      return body;
   }

   /** Direkt daneben heisst: hoechstens ein Block Abstand, auch schraeg. */
   private static boolean beside(Set<class_2338> a, Set<class_2338> b) {
      for (class_2338 p : a)
         for (class_2338 q : b)
            if (Math.abs(p.method_10263() - q.method_10263()) <= 1
               && Math.abs(p.method_10260() - q.method_10260()) <= 1
               && Math.abs(p.method_10264() - q.method_10264()) <= 1) return true;
      return false;
   }

   private Set<class_2338> interior() {
      Set<class_2338> inside = this.standing(this.target);
      Set<class_2338> self = this.standing(mc.field_1724);
      boolean together = beside(inside, self) && this.includeSelf.get();
      if (together) {
         inside.addAll(self);
         this.connect(inside, self);
      }
      // Steht ein weiterer Spieler genau da, wo eine Wand hin muss, geht es nur mit ihm zusammen.
      for (class_1657 other : mc.field_1687.method_18456()) {
         if (other == mc.field_1724 || other == this.target || !other.method_5805() || other.method_7325()) continue;
         Set<class_2338> body = cells(other);
         for (class_2338 wall : this.shell(inside)) {
            if (body.contains(wall)) {
               inside.addAll(body);
               break;
            }
         }
      }
      return inside;
   }

   /** Steht man schraeg daneben, wird eine freie Ecke geoeffnet, damit beide wirklich in derselben Box sind. */
   private void connect(Set<class_2338> inside, Set<class_2338> self) {
      Set<class_2338> enemy = this.standing(this.target);
      for (class_2338 p : enemy)
         for (class_2338 q : self)
            if (p.equals(q) || Math.abs(p.method_10263() - q.method_10263()) + Math.abs(p.method_10260() - q.method_10260()) <= 1) return;
      for (class_2338 p : enemy) {
         for (class_2338 q : self) {
            if (Math.abs(p.method_10263() - q.method_10263()) != 1 || Math.abs(p.method_10260() - q.method_10260()) != 1) continue;
            for (class_2338 corner : List.of(new class_2338(p.method_10263(), p.method_10264(), q.method_10260()),
               new class_2338(q.method_10263(), p.method_10264(), p.method_10260()))) {
               if (this.free(corner) && this.free(corner.method_10084())) {
                  inside.add(corner);
                  inside.add(corner.method_10084());
                  return;
               }
            }
         }
      }
   }

   /** Nur Nachbarn mit gemeinsamer Flaeche, keine Kanten und keine Ecken. */
   private Set<class_2338> shell(Set<class_2338> inside) {
      Set<class_2338> walls = new LinkedHashSet<>();
      for (class_2338 cell : inside) {
         if (!this.free(cell)) continue;
         for (class_2350 side : class_2350.values()) {
            class_2338 wall = cell.method_10093(side);
            if (!inside.contains(wall)) walls.add(wall);
         }
      }
      return walls;
   }

   /** Noch offene Stellen; vorhandene feste Bloecke zaehlen als Wand. Von unten nach oben, Decke zuletzt. */
   private List<class_2338> openShell(Set<class_2338> inside) {
      List<class_2338> open = new ArrayList<>();
      for (class_2338 wall : this.shell(inside)) {
         if (this.replaceable(wall)) open.add(wall);
      }
      open.sort(Comparator.comparingInt(class_2338::method_10264));
      return open;
   }

   private boolean free(class_2338 pos) {
      class_2680 state = mc.field_1687.method_8320(pos);
      return state.method_26215() || state.method_45474() || state.method_26220(mc.field_1687, pos).method_1110();
   }

   private boolean replaceable(class_2338 pos) {
      class_2680 state = mc.field_1687.method_8320(pos);
      return state.method_26215() || state.method_45474();
   }

   private boolean occupied(class_2338 pos) {
      for (class_1657 player : mc.field_1687.method_18456()) {
         if (player.method_5805() && !player.method_7325() && cells(player).contains(pos)) return true;
      }
      return cells(this.target).contains(pos);
   }

   // ---------------------------------------------------------------- Bauen

   private boolean solid(class_2338 pos) {
      return !mc.field_1687.method_8320(pos).method_26220(mc.field_1687, pos).method_1110();
   }

   private boolean hasSupport(class_2338 pos) {
      for (class_2350 side : class_2350.values()) {
         if (this.solid(pos.method_10093(side))) return true;
      }
      return false;
   }

   private class_2338 findHelper(class_2338 pos, Set<class_2338> inside) {
      class_2338 best = null;
      double bestDistance = Double.MAX_VALUE;
      class_243 eye = mc.field_1724.method_33571();
      for (class_2350 side : class_2350.values()) {
         class_2338 helper = pos.method_10093(side);
         if (inside.contains(helper) || !this.replaceable(helper) || this.occupied(helper) || !this.hasSupport(helper)) continue;
         double distance = eye.method_1025(class_243.method_24953(helper));
         if (distance < bestDistance) {
            bestDistance = distance;
            best = helper;
         }
      }
      return best;
   }

   private boolean tryPlace(class_2338 pos) {
      if (!this.replaceable(pos) || this.occupied(pos)) return false;
      Integer last = this.lastTry.get(pos);
      if (last != null && this.ticks - last < 4) return false;
      double maxDistance = this.reach.get() * this.reach.get();
      for (class_2350 side : class_2350.values()) {
         class_2338 neighbor = pos.method_10093(side);
         if (!this.solid(neighbor)) continue;
         class_2350 clicked = side.method_10153();
         class_243 hit = class_243.method_24953(neighbor).method_1031(
            clicked.method_10148() * 0.5, clicked.method_10164() * 0.5, clicked.method_10165() * 0.5);
         if (mc.field_1724.method_33571().method_1025(hit) > maxDistance) continue;
         this.lastTry.put(pos, this.ticks);
         this.tries.merge(pos, 1, Integer::sum);
         class_1269 result = mc.field_1761.method_2896(mc.field_1724, class_1268.field_5808, new class_3965(hit, clicked, neighbor, false));
         if (result.method_23665()) {
            mc.field_1724.method_6104(class_1268.field_5808);
            return true;
         }
         return false;
      }
      return false;
   }

   /**
    * Cobwebs an Fuesse und Koerper des Gegners, damit er festhaengt. Liefert true, solange noch welche gesetzt werden.
    */
   private boolean placeWeb() {
      if (this.webTries >= 6) return false;
      Set<class_2338> body = this.standing(this.target);
      int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
      for (class_2338 p : body) {
         low = Math.min(low, p.method_10264());
         high = Math.max(high, p.method_10264());
      }
      // Genau die Saeule, in der die Mitte des Gegners steht.
      int x = (int)Math.floor(this.target.method_23317()), z = (int)Math.floor(this.target.method_23321());
      Set<class_2338> mine = cells(mc.field_1724);
      for (int y = low; y <= Math.min(high, low + 1); y++) {
         class_2338 pos = new class_2338(x, y, z);
         if (!this.replaceable(pos) || mine.contains(pos)) continue;
         Integer last = this.lastTry.get(pos);
         if (last != null && this.ticks - last < 4) continue;
         class_3965 hit = this.webPlacement(pos);
         if (hit == null) continue;
         int slot = InvUtil.ensureHotbar(class_1802.field_8786);
         if (slot < 0) return false;
         if (this.previousSlot < 0) this.previousSlot = InvUtil.selected();
         boolean inHand = InvUtil.press(slot);
         if (this.realLook.get() && !pos.equals(this.webAimed)) {
            // Erst anschauen, im naechsten Tick setzen.
            this.rememberView();
            Aim.lookAtBlock(hit.method_17784());
            this.webAimed = pos;
            return true;
         }
         if (!inHand) return true;
         this.webAimed = null;
         this.webTries++;
         this.lastTry.put(pos, this.ticks);
         if (Aim.use(hit)) this.lastProgress = this.ticks;
         return true;
      }
      return false;
   }

   /** Das obere Cobweb wird an das untere geklickt, dafuer braucht es noch keine Wand. */
   private class_3965 webPlacement(class_2338 pos) {
      class_2338 below = pos.method_10074();
      if (mc.field_1687.method_8320(below).method_27852(class_2246.field_10343)) {
         class_3965 onWeb = Aim.visibleFace(below, class_2350.field_11036, this.reach.get());
         if (onWeb != null) return onWeb;
      }
      return Aim.placement(pos, this.reach.get(), this.onlyVisible.get());
   }

   private void rememberView() {
      if (this.turned) return;
      this.turned = true;
      this.yaw = mc.field_1724.method_36454();
      this.pitch = mc.field_1724.method_36455();
   }
}
