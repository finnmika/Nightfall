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

   /** Ein Stoss, den der Server schon ausgerechnet hat und der noch zum Gegner unterwegs ist. */
   private static final class Wave {
      final Push push;
      boolean sent;
      /** true: genau dieses Tempo, sonst kommt es zum eigenen dazu. */
      boolean absolute;
      double x;
      double y;
      double z;

      Wave(Push push) {
         this.push = push;
      }

      Wave copy() {
         Wave w = new Wave(this.push);
         w.sent = this.sent;
         w.absolute = this.absolute;
         w.x = this.x;
         w.y = this.y;
         w.z = this.z;
         return w;
      }
   }

   /** So schnell geht es nach einem Sprung nach oben, einen Tick spaeter. */
   private static final double JUMPED = 0.42;
   private Body body;
   /** Stand, zu dem body gehoert. */
   private int step;
   private double lastX;
   private double lastY;
   private double lastZ;
   private int lastStep = Integer.MIN_VALUE / 2;
   private double walkX;
   private double walkZ;
   /** Wohin er zuletzt gelaufen ist. Im Flug haelt er die Tasten meistens weiter und lenkt damit etwas. */
   private double steerX;
   private double steerZ;
   private List<Wave> waves = new ArrayList<>();
   /** Echte Spieler bewegt ihr eigenes Spiel, der Server rechnet nur daneben mit. */
   private boolean player;
   private int delay;
   /** Um so viele Ticks ist die gemeldete Position ausser dem Ping noch aelter. Wird an den eigenen Treffern abgelesen. */
   private int offset = 1;
   /** Mein letzter Schlag oder Kristall. Bis man davon etwas sieht, vergehen ein paar Ticks. */
   private int lastPush = Integer.MIN_VALUE / 2;
   private final Body scratch = new Body();

   public void kind(boolean player, int delay) {
      this.player = player;
      this.delay = player ? delay : 0;
   }

   public void hit(int now, double fromX, double fromZ, int extra, boolean fresh) {
      this.lastPush = now;
      this.waves.add(new Wave(new Push(now, true, extra, fresh, fromX, 0.0, fromZ)));
   }

   public void blast(int now, double x, double y, double z, boolean fresh) {
      this.lastPush = now;
      this.waves.add(new Wave(new Push(now, false, 0, fresh, x, y, z)));
   }

   /** Der Server rechnet aus, was dieser Stoss mit ihm macht. */
   private void send(Wave w, Body b, Field f) {
      Push p = w.push;
      Body k = this.scratch;
      k.at(b.x, b.y, b.z);
      k.width = b.width;
      k.tall = b.tall;
      k.eye = b.eye;
      k.firm = b.firm;
      k.blastFirm = b.blastFirm;
      w.sent = true;
      if (p.hit) {
         k.vx = this.player ? b.sx : b.vx;
         k.vy = this.player ? b.sy : b.vy;
         k.vz = this.player ? b.sz : b.vz;
         k.ground = this.player ? b.stands : b.ground;
         double dx = b.x - p.x, dz = b.z - p.z;
         if (p.fresh) k.knock(0.4, dx, dz);
         if (p.extra > 0) k.knock(0.5 * p.extra, dx, dz);
         w.absolute = true;
      } else {
         k.vx = k.vy = k.vz = 0.0;
         k.blast(f, p.x, p.y, p.z);
         if (this.player) {
            b.sx += k.vx;
            b.sy += k.vy;
            b.sz += k.vz;
         }
         w.absolute = this.player && p.fresh;
         if (w.absolute) {
            k.vx = b.sx;
            k.vy = b.sy;
            k.vz = b.sz;
         }
      }
      w.x = k.vx;
      w.y = k.vy;
      w.z = k.vz;
   }

   private static void arrive(Wave w, Body b) {
      b.vx = w.absolute ? w.x : b.vx + w.x;
      b.vy = w.absolute ? w.y : b.vy + w.y;
      b.vz = w.absolute ? w.z : b.vz + w.z;
      if (b.vy > 0.0) b.ground = false;
   }

   /** Einen Schritt weiter, mit allen Stoessen, die jetzt ankommen. */
   private void advance(Body b, int at, Field f, List<Wave> all) {
      for (Wave w : all) if (!w.sent && w.push.at == at) this.send(w, b, f);
      for (Wave w : all) if (w.sent && w.push.at + this.delay == at) arrive(w, b);
      boolean stood = b.stands;
      double y = b.y;
      boolean walks = b.ground && (this.walkX != 0.0 || this.walkZ != 0.0);
      b.step(f, walks ? this.walkX - b.vx : b.ground ? 0.0 : this.steerX, walks ? this.walkZ - b.vz : b.ground ? 0.0 : this.steerZ);
      if (!this.player) {
         b.stands = b.ground;
         return;
      }
      // Hebt er ab, haelt der Server das fuer einen Sprung und merkt sich dessen Tempo.
      if (stood && !b.ground && b.y > y + 1.0E-6) {
         b.sy = Math.max(JUMPED, b.sy);
         b.sx += b.dashX;
         b.sz += b.dashZ;
      }
      Body s = this.scratch;
      s.at(b.x, b.y, b.z);
      s.width = b.width;
      s.tall = b.tall;
      s.vx = b.sx;
      s.vy = b.sy;
      s.vz = b.sz;
      s.ground = b.ground;
      s.step(f);
      b.sx = s.vx;
      b.sy = s.vy;
      b.sz = s.vz;
      b.stands = s.ground;
   }

   public static double STEER = 0.022;
   /** So lange darf es dauern, bis man ihn nach einem Treffer wegfliegen sieht. */
   public static int WAIT = 5;

   private void steer(double vx, double vz) {
      double speed = Math.hypot(vx, vz);
      this.steerX = this.player && speed > 0.07 ? vx / speed * STEER : 0.0;
      this.steerZ = this.player && speed > 0.07 ? vz / speed * STEER : 0.0;
   }

   public static double LEARN = 1.0;

   /** Weicht er im Flug von der Rechnung ab, lenkt er gerade: Aus dem Fehler nach n Ticks folgt, wohin. */
   private void learn(double ex, double ez, int n) {
      double part = LEARN * 2.0 / (n * (n + 1));
      this.steerX += ex * part;
      this.steerZ += ez * part;
      double speed = Math.hypot(this.steerX, this.steerZ);
      if (speed > 0.026) {
         this.steerX *= 0.026 / speed;
         this.steerZ *= 0.026 / speed;
      }
   }

   /** Am Anfang gibt es erst eine Position. Wie schnell er ist, zeigt dann das Bild. */
   public void motion(double vx, double vy, double vz) {
      if (this.body == null) return;
      if (this.body.ground) {
         this.walkX = vx;
         this.walkZ = vz;
         this.steer(vx, vz);
      } else {
         this.body.vy = (vy - 0.08) * 0.98;
         this.body.sy = this.body.vy;
         vx *= 0.91;
         vz *= 0.91;
      }
      this.body.vx = vx;
      this.body.vz = vz;
   }

   private List<Wave> copies() {
      List<Wave> all = new ArrayList<>(this.waves.size() + 1);
      for (Wave w : this.waves) all.add(w.copy());
      return all;
   }

   /** Zu welchem Stand passt diese Position am besten? Nur wenn er fliegt, laesst sich das unterscheiden. */
   private int align(Field f, double x, double y, double z, int newest, int expected) {
      boolean moving = !this.body.ground;
      for (Wave w : this.waves) moving |= w.push.at + this.delay <= newest;
      if (!moving) return expected;
      Body b = this.body.copy();
      List<Wave> all = this.copies();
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
         this.advance(b, i, f, all);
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
         this.body.ground = this.body.stands = ground;
         this.body.vy = this.body.sy = -0.0784;
         this.body.sx = this.body.sz = 0.0;
         this.step = at;
         this.lastX = x;
         this.lastY = y;
         this.lastZ = z;
         this.lastStep = at;
         return;
      }
      this.body.firm = like.firm;
      this.body.blastFirm = like.blastFirm;
      this.body.tall = like.tall;
      this.body.width = like.width;
      this.body.eye = like.eye;
      this.body.dashX = like.dashX;
      this.body.dashZ = like.dashZ;
      boolean same = Math.abs(x - this.lastX) + Math.abs(y - this.lastY) + Math.abs(z - this.lastZ) < 1.0E-4;
      // Spieler kommen alle zwei, Mobs alle drei Ticks. Laenger nichts: er steht wirklich.
      int since = at - this.lastPush - this.delay;
      if (same && (at - this.lastStep < 4 || Math.abs(this.body.vy) > 0.1 && at - this.lastStep < 6 || since >= 0 && since < WAIT)) return;
      if (!same) at = this.align(f, x, y, z, now - ping, at);
      int n = Math.max(1, Math.min(4, at - this.lastStep));
      boolean pushed = false;
      for (Wave w : this.waves) pushed |= w.push.at + this.delay >= this.lastStep && w.push.at + this.delay < at;
      boolean flew = !this.body.ground || !ground;
      while (this.step < at) this.advance(this.body, this.step++, f, this.waves);
      int done = at;
      this.waves.removeIf(w -> w.push.at + this.delay < done);
      double ex = x - this.body.x, ey = y - this.body.y, ez = z - this.body.z, off = Math.sqrt(ex * ex + ey * ey + ez * ez);
      Body b = this.body;
      double dx = (x - this.lastX) / n, dy = y - this.lastY, dz = (z - this.lastZ) / n;
      if (same) {
         b.vx = b.vz = 0.0;
         b.vy = b.sy = -0.0784;
         this.walkX = this.walkZ = this.steerX = this.steerZ = 0.0;
      } else if (ground && !flew) {
         this.walkX = dx;
         this.walkZ = dz;
         this.steer(dx, dz);
         b.vx = dx;
         b.vz = dz;
         b.vy = b.sy = -0.0784;
      } else if (pushed || off < 0.35) {
         // Die Rechnung stimmt ungefaehr: nur nachfuehren.
         b.vx += ex / n * 0.5;
         b.vy += ey / n * 0.5;
         b.vz += ez / n * 0.5;
         this.walkX = this.walkZ = 0.0;
         if (this.player && !pushed && !b.ground) this.learn(ex, ez, n);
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
         b.sy = b.vy;
         b.vx = dx * n / air * keep;
         b.vz = dz * n / air * keep;
         this.walkX = this.walkZ = 0.0;
      }
      b.x = x;
      b.y = y;
      b.z = z;
      if (ground && b.vy > 0.0 && !pushed) b.vy = b.sy = -0.0784;
      b.ground = ground && b.vy <= 0.0;
      if (b.ground) b.stands = true;
      this.lastX = x;
      this.lastY = y;
      this.lastZ = z;
      this.lastStep = at;
   }

   /** Der Gegner in den naechsten Ticks: [0] sieht der Server, wenn ich jetzt etwas tue. extra: ein Stoss, den ich nur durchspiele. */
   public Body[] track(Field f, int now, int count, Push extra) {
      Body b = this.body.copy();
      List<Wave> all = this.copies();
      if (extra != null) all.add(new Wave(extra));
      for (int i = this.step; i < now; i++) this.advance(b, i, f, all);
      Body[] out = new Body[count];
      for (int i = 0; i < count; i++) {
         out[i] = b.copy();
         this.advance(b, now + i, f, all);
      }
      return out;
   }

   /** Wie er nach einem Kristall wegfliegt. */
   public Body blown(Body from, Field f, double x, double y, double z, boolean fresh) {
      Body b = from.copy();
      Wave w = new Wave(new Push(0, false, 0, fresh, x, y, z));
      this.send(w, b, f);
      arrive(w, b);
      return b;
   }

   public boolean grounded() {
      return this.body != null && this.body.ground;
   }
}
