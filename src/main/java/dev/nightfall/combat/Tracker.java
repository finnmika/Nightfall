package dev.nightfall.combat;

import java.util.ArrayList;
import java.util.List;

/**
 * Weiss, wo der Gegner auf dem Server wirklich ist. Das Bild im Spiel hinkt ein paar Ticks hinterher. Deshalb rechnet der
 * Tracker selbst weiter: mit der letzten Position vom Server, der Geschwindigkeit und allem, was ich ihm gerade angetan
 * habe. Kommt eine neue Position, wird die Rechnung daran korrigiert.
 *
 * Zeit wird in "Schritten" gezaehlt: Was ich in Tick n tue, sieht der Server beim Stand n.
 */
public final class Tracker {
   /** Ein Stoss: Schlag von dieser Stelle aus oder Kristall an dieser Stelle. extra: Sprint und Rueckstoss-Zauber. */
   public record Push(int at, boolean hit, int extra, boolean fresh, double x, double y, double z) {
   }

   private Body body;
   /** Stand, zu dem body gehoert. */
   private int step;
   private double lastX;
   private double lastY;
   private double lastZ;
   private int lastStep = Integer.MIN_VALUE / 2;
   private int seen;
   private double walkX;
   private double walkZ;
   private final List<Push> pushes = new ArrayList<>();
   /** Echte Spieler bewegt ihr eigenes Spiel, der Server merkt sich nur die Stoesse. */
   private boolean player;
   private int delay;
   private double serverX;
   private double serverY;
   private double serverZ;
   /** Um so viele Ticks ist die gemeldete Position ausser dem Ping noch aelter. Wird an den eigenen Treffern abgelesen. */
   private int offset = 1;

   public void kind(boolean player, int delay) {
      this.player = player;
      this.delay = player ? delay : 0;
   }

   public void hit(int now, double fromX, double fromZ, int extra, boolean fresh) {
      this.pushes.add(new Push(now, true, extra, fresh, fromX, 0.0, fromZ));
   }

   public void blast(int now, double x, double y, double z, boolean fresh) {
      this.pushes.add(new Push(now, false, 0, fresh, x, y, z));
   }

   private static final class Sum {
      double x;
      double y;
      double z;
   }

   private void apply(Body b, Push p, Field f, Sum server) {
      if (p.hit) {
         double dx = b.x - p.x, dz = b.z - p.z;
         if (this.player) {
            b.vx = server.x;
            b.vy = server.y;
            b.vz = server.z;
         }
         if (p.fresh) b.knock(0.4, dx, dz);
         if (p.extra > 0) b.knock(0.5 * p.extra, dx, dz);
         if (b.vy > 0.0) b.ground = false;
         return;
      }
      double x = b.vx, y = b.vy, z = b.vz;
      b.vx = b.vy = b.vz = 0.0;
      b.blast(f, p.x, p.y, p.z);
      if (this.player) {
         server.x += b.vx;
         server.y += b.vy;
         server.z += b.vz;
      }
      if (this.player && p.fresh) {
         b.vx = server.x;
         b.vy = server.y;
         b.vz = server.z;
      } else {
         b.vx += x;
         b.vy += y;
         b.vz += z;
      }
      if (b.vy > 0.0) b.ground = false;
   }

   /** Einen Schritt weiter, mit allen Stoessen, die jetzt ankommen. */
   private void advance(Body b, int at, Field f, List<Push> all, Sum server) {
      for (Push p : all) if (p.at + this.delay == at) this.apply(b, p, f, server);
      boolean walks = b.ground && (this.walkX != 0.0 || this.walkZ != 0.0);
      b.step(f, walks ? this.walkX - b.vx : 0.0, walks ? this.walkZ - b.vz : 0.0);
      server.x *= 0.98;
      server.y *= 0.98;
      server.z *= 0.98;
   }

   /** Am Anfang gibt es erst eine Position. Wie schnell er ist, zeigt dann das Bild. */
   public void motion(double vx, double vy, double vz) {
      if (this.body == null) return;
      if (this.body.ground) {
         this.walkX = vx;
         this.walkZ = vz;
      } else {
         this.body.vy = (vy - 0.08) * 0.98;
         vx *= 0.91;
         vz *= 0.91;
      }
      this.body.vx = vx;
      this.body.vz = vz;
   }

   private Sum sum() {
      Sum s = new Sum();
      s.x = this.serverX;
      s.y = this.serverY;
      s.z = this.serverZ;
      return s;
   }

   /** Zu welchem Stand passt diese Position am besten? Nur wenn er fliegt, laesst sich das unterscheiden. */
   private int align(Field f, double x, double y, double z, int newest, int expected) {
      boolean moving = !this.body.ground;
      for (Push p : this.pushes) moving |= p.at + this.delay <= newest;
      if (!moving) return expected;
      Body b = this.body.copy();
      Sum server = this.sum();
      int best = expected;
      double least = Double.MAX_VALUE;
      for (int i = this.step; i <= newest; i++) {
         if (i > this.step || i == expected) {
            double off = Math.sqrt((b.x - x) * (b.x - x) + (b.y - y) * (b.y - y) * 2.0 + (b.z - z) * (b.z - z)) + (i == expected ? 0.0 : 0.06);
            if (off < least) {
               least = off;
               best = i;
            }
         }
         this.advance(b, i, f, this.pushes, server);
      }
      if (least < 0.3) this.offset = Math.max(0, Math.min(3, newest - best));
      else best = expected;
      return Math.max(this.step, best);
   }

   /** Jeden Tick aufrufen, auch wenn nichts Neues kam. */
   public void sample(Field f, Body like, double x, double y, double z, boolean ground, int now, int ping) {
      int at = now - ping - this.offset;
      if (this.body == null || at - this.lastStep > 40) {
         this.body = like.copy().at(x, y, z);
         this.body.ground = ground;
         this.body.vy = -0.0784;
         this.step = at;
         this.lastX = x;
         this.lastY = y;
         this.lastZ = z;
         this.lastStep = at;
         this.seen = at;
         return;
      }
      boolean same = Math.abs(x - this.lastX) + Math.abs(y - this.lastY) + Math.abs(z - this.lastZ) < 1.0E-4;
      // Spieler kommen alle zwei, Mobs alle drei Ticks. Laenger nichts: er steht wirklich.
      if (same && (at - this.lastStep < 4 || Math.abs(this.body.vy) > 0.1 && at - this.lastStep < 6)) return;
      if (!same) at = this.align(f, x, y, z, now - ping, at);
      int n = Math.max(1, Math.min(4, at - this.lastStep));
      Sum server = this.sum();
      boolean pushed = false;
      for (Push p : this.pushes) pushed |= p.at + this.delay >= this.lastStep && p.at + this.delay < at;
      boolean flew = !this.body.ground || !ground;
      while (this.step < at) this.advance(this.body, this.step++, f, this.pushes, server);
      this.serverX = server.x;
      this.serverY = server.y;
      this.serverZ = server.z;
      int done = at;
      this.pushes.removeIf(p -> p.at + this.delay < done);
      double ex = x - this.body.x, ey = y - this.body.y, ez = z - this.body.z, off = Math.sqrt(ex * ex + ey * ey + ez * ez);
      Body b = this.body;
      double dx = (x - this.lastX) / n, dy = y - this.lastY, dz = (z - this.lastZ) / n;
      if (same) {
         b.vx = b.vz = 0.0;
         b.vy = -0.0784;
         this.walkX = this.walkZ = 0.0;
      } else if (ground && !flew) {
         this.walkX = dx;
         this.walkZ = dz;
         b.vx = dx;
         b.vz = dz;
         b.vy = -0.0784;
      } else if (pushed || off < 0.35) {
         // Die Rechnung stimmt ungefaehr: nur nachfuehren.
         b.vx += ex / n * 0.5;
         b.vy += ey / n * 0.5;
         b.vz += ez / n * 0.5;
         this.walkX = this.walkZ = 0.0;
      } else {
         // Etwas anderes ist passiert, zum Beispiel ein Sprung: Tempo aus den letzten beiden Positionen.
         double sum = 0.0, fixed = 0.0, part = 1.0, drop = 0.0, air = 0.0, keep = 1.0;
         for (int i = 0; i < n; i++) {
            sum += part;
            fixed += drop;
            part *= 0.98;
            drop = (drop - 0.08) * 0.98;
            air += keep;
            keep *= 0.91;
         }
         double v = (dy - fixed) / sum;
         for (int i = 0; i < n; i++) v = (v - 0.08) * 0.98;
         b.vy = Math.max(-3.0, Math.min(1.5, v));
         b.vx = dx * n / air * keep;
         b.vz = dz * n / air * keep;
         this.walkX = this.walkZ = 0.0;
      }
      b.x = x;
      b.y = y;
      b.z = z;
      if (ground && b.vy > 0.0 && !pushed) b.vy = -0.0784;
      b.ground = ground && b.vy <= 0.0;
      this.lastX = x;
      this.lastY = y;
      this.lastZ = z;
      this.lastStep = at;
      this.seen = at;
   }

   /** Der Gegner in den naechsten Ticks: [0] sieht der Server, wenn ich jetzt etwas tue. extra: ein Stoss, den ich nur durchspiele. */
   public Body[] track(Field f, Body like, int now, int count, Push extra) {
      Body b = this.body.copy();
      b.firm = like.firm;
      b.blastFirm = like.blastFirm;
      b.tall = like.tall;
      b.width = like.width;
      b.eye = like.eye;
      Sum server = this.sum();
      List<Push> all = this.pushes;
      if (extra != null) {
         all = new ArrayList<>(this.pushes);
         all.add(extra);
      }
      for (int i = this.step; i < now; i++) this.advance(b, i, f, all, server);
      Body[] out = new Body[count];
      for (int i = 0; i < count; i++) {
         out[i] = b.copy();
         this.advance(b, now + i, f, all, server);
      }
      return out;
   }

   /** Wie er nach einem Kristall wegfliegt. */
   public Body blown(Body from, Field f, double x, double y, double z, boolean fresh) {
      Body b = from.copy();
      Sum server = new Sum();
      server.x = this.serverX * 0.9;
      server.y = this.serverY * 0.9;
      server.z = this.serverZ * 0.9;
      this.apply(b, new Push(0, false, 0, fresh, x, y, z), f, server);
      return b;
   }

   public boolean grounded() {
      return this.body != null && this.body.ground;
   }
}
