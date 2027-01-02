package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Aim;
import dev.nightfall.util.CombatUtil;
import dev.nightfall.util.InvUtil;
import dev.nightfall.util.Lang;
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
 * Steht man selbst beim Start direkt daneben, gehoert der eigene Platz mit zum Innenraum. Schraeg daneben oder weiter weg
 * ist nur der eine Gegner drin.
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

   /** Mitte zu Mitte. Nebeneinander sind es 1,0; der Rest ist Spielraum, weil man selten genau mittig steht. */
   private static final double CLOSE = 1.3;

   private class_1309 target;
   /** Wird einmal entschieden, wenn der Bau beginnt. Wer draussen ist, wird danach nie mehr mit eingebaut. */
   private Boolean together;
   private class_2338 aimedAt;
   private int aimTicks;
   private class_3965 aimedHit;
   private boolean aimedHidden;
   private Plan plan;
   private int noWay;
   private final Map<class_2338, Integer> nextPlan = new HashMap<>();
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
   /** Wie oft gehuepft und wie viele Ticks gelaufen wurde, fuer den Spieltest. */
   public int jumps;
   public int steps;

   public ObiTrapBot() {
      super("Obsidian Box", "Hält den Gegner mit Cobwebs fest und schließt ihn so eng wie möglich in Obsidian ein. Dein Schlag geht dabei nicht durch. Nur wenn du höchstens 1 Block daneben stehst, wirst du mit eingeboxt.", Category.COMBAT);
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

   /** Baut gerade. */
   boolean busy() {
      return this.target != null;
   }

   private void begin(class_1309 living) {
      if (this.target == living) return;
      this.reset();
      this.target = living;
      // Beides gleich am Anfang in die Hotbar, jedes in einen eigenen Platz. Spaeter wird nur noch umgeschaltet.
      if (!this.webs.is("Aus")) InvUtil.ensureHotbar(class_1802.field_8786);
      InvUtil.ensureHotbar(class_1802.field_8281);
      NotificationCenter.push("Obsidian Box", Lang.t("Boxe ") + living.method_5477().getString() + Lang.t(" ein"));
   }

   private void reset() {
      if (this.previousSlot >= 0 && mc.field_1724 != null) InvUtil.press(this.previousSlot);
      this.previousSlot = -1;
      this.target = null;
      this.together = null;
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
      this.plan = null;
      this.nextPlan.clear();
      this.noWay = 0;
   }

   private void finish(String message) {
      this.reset();
      NotificationCenter.push("Obsidian Box", message);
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
         this.finish(Lang.t("Ziel ist weg"));
         return;
      }
      this.ticks++;
      if (this.ticks - this.lastProgress > this.timeout.getInt() * 20) {
         this.finish(this.blocker() != null ? Lang.t("Abgebrochen: ") + this.blocker() + Lang.t(" steht im Weg") : Lang.t("Abgebrochen: Box ließ sich nicht schließen"));
         return;
      }
      if (this.wait > 0) {
         this.wait--;
         return;
      }

      // Zuerst festhalten, dann in Ruhe zubauen.
      if (this.webs.is("Zuerst") && this.placeWeb()) {
         this.keys.release();
         return;
      }

      Set<class_2338> inside = this.interior();
      List<class_2338> open = this.openShell(inside);
      if (open.isEmpty()) {
         this.keys.release();
         // Kurz warten: Lehnt der Server einen Block ab, taucht die Luecke wieder auf.
         if (++this.closedTicks < 5) return;
         if (this.webs.is("Danach") && this.placeWeb()) return;
         this.finish(Lang.t("Box ist zu"));
         return;
      }
      this.closedTicks = 0;

      int slot = InvUtil.ensureHotbar(class_1802.field_8281);
      if (slot < 0) {
         this.finish(Lang.t("Kein Obsidian im Inventar"));
         return;
      }
      if (this.previousSlot < 0) this.previousSlot = InvUtil.selected();
      // Noch nicht in der Hand: schon hinschauen geht, gesetzt wird erst danach.
      boolean inHand = InvUtil.press(slot);
      if (!inHand && (!this.realLook.get() || this.aimedAt != null)) return;

      // Stehe ich da, wo eine Wand hin muss, gehe ich zuerst raus, statt mich mit einzubauen.
      if (this.aimedAt == null) {
         List<class_2338> mine = this.blockedByMe(open, inside);
         if (!mine.isEmpty() && this.move(mine, inside)) return;
      }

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
            for (class_2338 helper : this.findHelpers(pos, inside)) {
               if (this.tryPlace(helper)) {
                  placed++;
                  break;
               }
            }
            if (placed > 0) break;
         }
      }
      if (placed == 0) this.move(this.wanted(open, inside), inside);
      if (placed > 0) {
         this.keys.release();
         this.lastProgress = this.ticks;
         this.wait = this.delay.getInt();
      }
   }

   /** Wandplaetze, auf denen ich selbst stehe. Der unterste zuerst, der hat den Boden als Halt. */
   private List<class_2338> blockedByMe(List<class_2338> open, Set<class_2338> inside) {
      if (this.isTogether()) return List.of();
      Set<class_2338> body = cells(mc.field_1724);
      List<class_2338> mine = new ArrayList<>();
      boolean within = false;
      for (class_2338 p : body) within |= inside.contains(p);
      for (class_2338 pos : open) if ((within || body.contains(pos)) && this.hasSupport(pos)) mine.add(pos);
      return mine;
   }

   /** Name des Spielers, der auf einem Wandplatz steht, sonst null. */
   private String blocker() {
      Set<class_2338> walls = this.shell(this.interior());
      for (class_1657 other : mc.field_1687.method_18456()) {
         if (other == this.target || !other.method_5805() || other.method_7325()) continue;
         for (class_2338 cell : cells(other)) if (walls.contains(cell) && this.replaceable(cell)) return other == mc.field_1724 ? "du" : other.method_5477().getString();
      }
      return null;
   }

   private double distanceToTarget() {
      return Math.hypot(mc.field_1724.method_23317() - this.target.method_23317(), mc.field_1724.method_23321() - this.target.method_23321());
   }

   private boolean isTogether() {
      if (this.together == null) this.together = this.includeSelf.get() && this.distanceToTarget() <= CLOSE && !this.diagonal()
         && Math.abs(mc.field_1724.method_23318() - this.target.method_23318()) < 1.5;
      // Bin ich wieder weggegangen, wird nur noch der Gegner eingeboxt.
      else if (this.together && (this.distanceToTarget() > CLOSE + 0.6 || this.diagonal())) this.together = false;
      return this.together;
   }

   /** Ich stehe schraeg neben ihm, also ueber Eck. */
   private boolean diagonal() {
      class_2338 me = mc.field_1724.method_24515(), him = this.target.method_24515();
      return me.method_10263() != him.method_10263() && me.method_10260() != him.method_10260();
   }

   /** Schaut einen Block an, setzt ihn und nimmt dann den naechsten. */
   private void placeLooking(List<class_2338> open, Set<class_2338> inside) {
      if (this.aimedAt != null) {
         class_2338 pos = this.aimedAt;
         boolean possible = this.replaceable(pos) && !this.occupied(pos);
         // Im Sprung oder beim Laufen aendert sich der Blickwinkel, deshalb jedes Mal neu zielen.
         class_3965 seen = possible ? Aim.placement(pos, this.reach.get(), true) : null;
         class_3965 hit = seen != null ? seen : this.aimedHidden ? this.aimedHit : null;
         if (possible && hit != null) {
            int needed = mc.field_1724.method_24828() ? this.lookTicks.getInt() : Math.min(2, this.lookTicks.getInt());
            Aim.lookAtBlock(hit.method_17784(), Math.max(0, needed - this.aimTicks - 1));
            if (++this.aimTicks < needed) return;
            this.aimedAt = null;
            this.lastTry.put(pos, this.ticks);
            this.tries.merge(pos, 1, Integer::sum);
            if (Aim.use(hit)) {
               this.lastProgress = this.ticks;
               this.noWay = 0;
               this.wait = this.delay.getInt();
            }
         } else {
            this.aimedAt = null;
         }
      }
      List<class_2338> wanted = this.wanted(open, inside);
      class_2338 next = null;
      class_3965 nextHit = null;
      boolean hidden = false;
      for (class_2338 pos : wanted) {
         if (this.pending(pos) || this.occupied(pos)) continue;
         nextHit = Aim.placement(pos, this.reach.get(), true);
         if (nextHit == null && this.hiddenAllowed(pos, inside)) {
            nextHit = Aim.placement(pos, this.reach.get(), false);
            hidden = nextHit != null;
         }
         if (nextHit != null) {
            next = pos;
            break;
         }
         // Der beste Stuetzblock ist wichtiger als ein schneller auf der falschen Seite: erst hinlaufen oder huepfen.
         if (pos.method_10264() > top(inside) && this.move(List.of(pos), inside)) return;
      }
      if (next == null) {
         // Gibt es keinen Platz, von dem man eine der Stellen sieht, nicht lange warten.
         if (this.move(wanted, inside)) this.noWay = 0;
         else this.noWay++;
         return;
      }
      this.plan = null;
      this.keys.release();
      this.rememberView();
      Aim.lookAtBlock(nextHit.method_17784(), this.lookTicks.getInt());
      this.aimTicks = 0;
      this.aimedAt = next;
      this.aimedHit = nextHit;
      this.aimedHidden = hidden;
   }

   private static int top(Set<class_2338> inside) {
      int top = Integer.MIN_VALUE;
      for (class_2338 p : inside) top = Math.max(top, p.method_10264());
      return top;
   }

   /** Gerade erst gesetzt: abwarten, ob der Server den Block annimmt. */
   private boolean pending(class_2338 pos) {
      Integer last = this.lastTry.get(pos);
      return last != null && this.ticks - last < 4;
   }

   /**
    * Waende duerfen auch ueber verdeckte Flaechen gesetzt werden, das geht schnell. Die Decke nicht: Sie wird nur gesetzt,
    * wo man sie wirklich sieht. Hat der Server abgelehnt, gilt das fuer jede Stelle. Erst wenn lange nichts geht, doch verdeckt.
    */
   private boolean hiddenAllowed(class_2338 pos, Set<class_2338> inside) {
      if (this.onlyVisible.get()) return false;
      if (this.help.is("Nichts") || this.noWay > 3 || this.ticks - this.lastProgress > 70) return true;
      return pos.method_10264() <= top(inside) && this.tries.getOrDefault(pos, 0) < 2;
   }

   /** Was jetzt gesetzt werden kann. Haengt die Decke in der Luft, kommt zuerst ein Stuetzblock auf der anderen Seite. */
   private List<class_2338> wanted(List<class_2338> open, Set<class_2338> inside) {
      List<class_2338> wanted = new ArrayList<>();
      for (class_2338 pos : open) if (this.hasSupport(pos)) wanted.add(pos);
      if (!wanted.isEmpty()) return wanted;
      for (class_2338 pos : open) {
         // Bei Waenden zaehlt jede Stelle, an der es weitergeht. Bei der Decke nur die Reihenfolge der einen.
         if (pos.method_10264() > top(inside) && !wanted.isEmpty()) break;
         if (this.occupied(pos)) continue;
         for (class_2338 helper : this.findHelpers(pos, inside)) if (!wanted.contains(helper)) wanted.add(helper);
      }
      // Wer schon unterwegs ist, bleibt bei seinem Ziel, auch wenn jetzt eine andere Seite weiter weg ist.
      if (this.plan != null && wanted.remove(this.plan.pos())) wanted.add(0, this.plan.pos());
      return wanted;
   }

   // ---------------------------------------------------------------- Hinlaufen und huepfen

   /** Von dieser Stelle aus (im Stehen oder im Sprung) sieht man, wo der Block hin muss. */
   private record Plan(class_2338 pos, double x, double z, boolean jump, int since) {
   }

   /** Bewegt mich dahin, wo sich eine der Stellen wirklich anklicken laesst. false, wenn es keinen solchen Platz gibt. */
   private boolean move(List<class_2338> places, Set<class_2338> inside) {
      if (this.help.is("Nichts")) return false;
      class_746 me = mc.field_1724;
      if (this.plan != null && (this.ticks - this.plan.since() > 40 || !places.contains(this.plan.pos()) || !this.replaceable(this.plan.pos()))) this.plan = null;
      if (this.plan == null) {
         boolean waiting = false;
         for (class_2338 pos : places) waiting |= this.pending(pos);
         // Mitten im Sprung oder solange der Server noch antwortet, nicht umplanen.
         if (waiting || !me.method_24828()) {
            this.keys.release();
            return true;
         }
         for (class_2338 pos : places) {
            if (this.ticks < this.nextPlan.getOrDefault(pos, 0)) continue;
            this.plan = this.findPlan(pos, inside);
            if (this.plan != null) break;
            this.nextPlan.put(pos, this.ticks + 5);
         }
         if (this.plan == null) {
            this.keys.release();
            return false;
         }
      }
      double dx = this.plan.x() - me.method_23317(), dz = this.plan.z() - me.method_23321();
      double distance = Math.hypot(dx, dz);
      this.rememberView();
      Aim.look(class_243.method_24953(this.plan.pos()));
      this.keys.release();
      if (distance > 0.2) {
         // Seitwaerts oder vorwaerts, der Blick bleibt dabei auf der Box.
         double yaw = Math.toRadians(me.method_36454());
         double ahead = (-Math.sin(yaw) * dx + Math.cos(yaw) * dz) / distance;
         double left = (Math.cos(yaw) * dx + Math.sin(yaw) * dz) / distance;
         if (ahead > 0.38) this.keys.set(mc.field_1690.field_1894, true);
         if (ahead < -0.38) this.keys.set(mc.field_1690.field_1881, true);
         if (left > 0.38) this.keys.set(mc.field_1690.field_1913, true);
         if (left < -0.38) this.keys.set(mc.field_1690.field_1849, true);
         this.steps++;
         if (me.field_5976 && !this.help.is("Nur hinlaufen")) this.keys.set(mc.field_1690.field_1903, true);
      }
      if (this.plan.jump() && distance < 0.45) {
         if (me.method_24828()) this.jumps++;
         this.keys.set(mc.field_1690.field_1903, true);
      }
      return true;
   }

   private Plan findPlan(class_2338 pos, Set<class_2338> inside) {
      class_746 me = mc.field_1724;
      boolean mayJump = !this.help.is("Nur hinlaufen"), mayWalk = !this.help.is("Nur hüpfen");
      boolean together = this.isTogether();
      double eye = me.method_33571().field_1351 - me.method_23318();
      Set<class_2338> enemy = this.standing(this.target);
      List<double[]> spots = new ArrayList<>();
      int range = mayWalk && !together ? 12 : 0;
      for (int x = -range; x <= range; x++) {
         for (int z = -range; z <= range; z++) {
            double way = Math.hypot(x, z) * 0.5;
            if (way > 6.0) continue;
            spots.add(new double[]{x * 0.5, z * 0.5, way, 0.0});
            if (mayJump) spots.add(new double[]{x * 0.5, z * 0.5, way + 0.8, 1.0});
         }
      }
      spots.sort(Comparator.comparingDouble(a -> a[2]));
      for (double[] spot : spots) {
         double x = me.method_23317() + spot[0], z = me.method_23321() + spot[1];
         // Mit Sicherheitsabstand: im Sprung bleiben so ein paar Ticks zum Zielen.
         class_243 from = new class_243(x, me.method_23318() + eye + spot[3] * 1.05, z);
         if (from.method_1022(class_243.method_24953(pos)) > this.reach.get() + 1.0) continue;
         if (!this.canStand(x, z, pos, inside, enemy, together, spot[3] > 0.0)) continue;
         if (Aim.placement(from, pos, this.reach.get() - 0.15, true) == null) continue;
         if (spot[2] >= 1.0 && !this.wayFree(x, z)) continue;
         return new Plan(pos, x, z, spot[3] > 0.0, this.ticks);
      }
      return null;
   }

   private boolean canStand(double x, double z, class_2338 pos, Set<class_2338> inside, Set<class_2338> enemy, boolean together, boolean jump) {
      class_746 me = mc.field_1724;
      class_238 body = new class_238(x - 0.3, me.method_23318(), z - 0.3, x + 0.3, me.method_23318() + 1.8, z + 0.3);
      if (jump && !mc.field_1687.method_8587(me, body.method_1012(0.0, 1.0, 0.0))) return false;
      if (together) return true;
      if (!mc.field_1687.method_8587(me, body)) return false;
      Set<class_2338> mine = new LinkedHashSet<>();
      int feet = (int)Math.floor(me.method_23318() + 0.01);
      for (int cx = (int)Math.floor(x - 0.3); cx <= (int)Math.floor(x + 0.3); cx++)
         for (int cz = (int)Math.floor(z - 0.3); cz <= (int)Math.floor(z + 0.3); cz++)
            for (int y = 0; y < 2; y++) mine.add(new class_2338(cx, feet + y, cz));
      // Nicht dahin, wo noch eine Wand fehlt, und nicht so nah, dass ich selbst mit in die Box komme.
      if (mine.contains(pos)) return false;
      for (class_2338 wall : this.shell(inside)) if (mine.contains(wall)) return false;
      for (class_2338 cell : enemy) if (mine.contains(cell)) return false;
      return true;
   }

   /** Gerader Weg ohne Hindernis und ohne Kante, ueber die man faellt. */
   private boolean wayFree(double x, double z) {
      class_746 me = mc.field_1724;
      double dx = x - me.method_23317(), dz = z - me.method_23321();
      int parts = (int)Math.ceil(Math.hypot(dx, dz) / 0.25);
      for (int i = 1; i <= parts; i++) {
         double px = me.method_23317() + dx * i / parts, pz = me.method_23321() + dz * i / parts;
         class_238 body = new class_238(px - 0.3, me.method_23318() + 0.01, pz - 0.3, px + 0.3, me.method_23318() + 1.8, pz + 0.3);
         if (!mc.field_1687.method_8587(me, body)) return false;
         class_2338 below = class_2338.method_49637(px, me.method_23318() - 0.5, pz);
         if (!this.solid(below)) return false;
      }
      return true;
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
      if (this.isTogether() && beside(inside, self)) {
         inside.addAll(self);
         this.connect(inside, self);
      }
      // Andere Spieler kommen nie mit hinein. Steht einer auf einem Wandplatz, kommt der Block, sobald er weg ist.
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
      // In jeder Hoehe zuerst die hinteren, sonst versperrt die vordere Wand die Sicht.
      class_243 eye = mc.field_1724.method_33571();
      open.sort(Comparator.comparingInt(class_2338::method_10264).thenComparingDouble(p -> -eye.method_1025(class_243.method_24953(p))));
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

   /** Moegliche Stuetzbloecke. Fuer die Decke der hinterste zuerst, damit die Oeffnung zu mir hin frei bleibt, sonst der naechste. */
   private List<class_2338> findHelpers(class_2338 pos, Set<class_2338> inside) {
      List<class_2338> helpers = new ArrayList<>();
      class_243 eye = mc.field_1724.method_33571();
      for (class_2350 side : class_2350.values()) {
         class_2338 helper = pos.method_10093(side);
         if (inside.contains(helper) || !this.replaceable(helper) || this.occupied(helper) || !this.hasSupport(helper)) continue;
         helpers.add(helper);
      }
      double order = pos.method_10264() > top(inside) ? -1.0 : 1.0;
      helpers.sort(Comparator.comparingDouble(helper -> order * Math.hypot(helper.method_10263() + 0.5 - eye.field_1352, helper.method_10260() + 0.5 - eye.field_1350)));
      return helpers;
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
            Aim.lookAtBlock(hit.method_17784(), 1);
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
