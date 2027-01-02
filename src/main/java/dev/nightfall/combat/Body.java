package dev.nightfall.combat;

/** Ein Koerper, der fliegt und faellt wie in Minecraft. Damit laesst sich vorausrechnen, wo der Gegner gleich ist. */
public final class Body {
   public double x;
   public double y;
   public double z;
   public double vx;
   public double vy;
   public double vz;
   public boolean ground;
   public double width = 0.6;
   public double tall = 1.8;
   public double eye = 1.62;
   /** Rueckstoss-Widerstand: Netherit-Ruestung hat 0,1 pro Teil. */
   public double firm;
   /** Widerstand gegen Explosions-Rueckstoss durch Explosionsschutz. */
   public double blastFirm;
   /**
    * Was der Server ueber einen echten Spieler denkt. Er rechnet dessen Tempo selbst mit, kennt aber nur Stoesse und
    * Spruenge, nicht das Laufen. Trifft ein Schlag, geht es von diesem Tempo aus weiter.
    */
   public double sx;
   public double sy = -0.0784;
   public double sz;
   public boolean stands = true;
   /** Anlauf, den ihm der Server beim Abheben dazurechnet, wenn er gerade sprintet. */
   public double dashX;
   public double dashZ;

   public Body at(double x, double y, double z) {
      this.x = x;
      this.y = y;
      this.z = z;
      return this;
   }

   public Body copy() {
      Body b = new Body();
      b.x = this.x;
      b.y = this.y;
      b.z = this.z;
      b.vx = this.vx;
      b.vy = this.vy;
      b.vz = this.vz;
      b.ground = this.ground;
      b.width = this.width;
      b.tall = this.tall;
      b.eye = this.eye;
      b.firm = this.firm;
      b.blastFirm = this.blastFirm;
      b.sx = this.sx;
      b.sy = this.sy;
      b.sz = this.sz;
      b.stands = this.stands;
      b.dashX = this.dashX;
      b.dashZ = this.dashZ;
      return b;
   }

   public boolean inWeb(Field f) {
      double r = this.width / 2.0 - 0.01;
      for (int by = Field.floor(this.y + 0.01); by <= Field.floor(this.y + this.tall - 0.01); by++)
         for (int bx = Field.floor(this.x - r); bx <= Field.floor(this.x + r); bx++)
            for (int bz = Field.floor(this.z - r); bz <= Field.floor(this.z + r); bz++) if (f.at(bx, by, bz) == Field.WEB) return true;
      return false;
   }

   /** Steht dieser Koerper in dem Quader? */
   public boolean touches(double x1, double y1, double z1, double x2, double y2, double z2) {
      double r = this.width / 2.0;
      return this.x + r > x1 && this.x - r < x2 && this.y + this.tall > y1 && this.y < y2 && this.z + r > z1 && this.z - r < z2;
   }

   private double slide(Field f, int axis, double way) {
      if (way == 0.0) return 0.0;
      double r = this.width / 2.0, e = 1.0E-7;
      double x1 = this.x - r, x2 = this.x + r, y1 = this.y, y2 = this.y + this.tall, z1 = this.z - r, z2 = this.z + r;
      double low = axis == 0 ? x1 : axis == 1 ? y1 : z1, high = axis == 0 ? x2 : axis == 1 ? y2 : z2;
      int from = way > 0 ? Field.floor(high - e) : Field.floor(low + e), to = way > 0 ? Field.floor(high + way) : Field.floor(low + way);
      int step = way > 0 ? 1 : -1;
      int a1 = Field.floor((axis == 0 ? y1 : x1) + e), a2 = Field.floor((axis == 0 ? y2 : x2) - e), b1 = Field.floor((axis == 2 ? y1 : z1) + e), b2 = Field.floor((axis == 2 ? y2 : z2) - e);
      for (int c = from; way > 0 ? c <= to : c >= to; c += step) {
         for (int a = a1; a <= a2; a++) {
            for (int b = b1; b <= b2; b++) {
               boolean wall = axis == 0 ? f.solid(c, a, b) : axis == 1 ? f.solid(a, c, b) : f.solid(a, b, c);
               if (!wall) continue;
               double room = way > 0 ? c - high : c + 1 - low;
               // Steckt er schon im Block, darf er sich frei bewegen.
               if (way > 0 ? room < -e * 10 : room > e * 10) continue;
               return way > 0 ? Math.max(0.0, Math.min(way, room)) : Math.min(0.0, Math.max(way, room));
            }
         }
      }
      return way;
   }

   public void step(Field f) {
      this.step(f, 0.0, 0.0);
   }

   /** Ein Tick. push: was er selbst in diese Richtung laeuft, in Bloecken pro Tick Beschleunigung. */
   public void step(Field f, double pushX, double pushZ) {
      double drag = this.ground ? 0.546 : 0.91;
      this.vx += pushX;
      this.vz += pushZ;
      double mx = this.vx, my = this.vy, mz = this.vz;
      boolean web = this.inWeb(f);
      if (web) {
         mx *= 0.25;
         my *= 0.05;
         mz *= 0.25;
         this.vx = this.vy = this.vz = 0.0;
      }
      double dy = this.slide(f, 1, my);
      this.y += dy;
      double dx, dz;
      if (Math.abs(mx) >= Math.abs(mz)) {
         dx = this.slide(f, 0, mx);
         this.x += dx;
         dz = this.slide(f, 2, mz);
         this.z += dz;
      } else {
         dz = this.slide(f, 2, mz);
         this.z += dz;
         dx = this.slide(f, 0, mx);
         this.x += dx;
      }
      boolean hitY = Math.abs(dy - my) > 1.0E-9;
      this.ground = hitY && my < 0.0;
      if (hitY) this.vy = 0.0;
      if (Math.abs(dx - mx) > 1.0E-9) this.vx = 0.0;
      if (Math.abs(dz - mz) > 1.0E-9) this.vz = 0.0;
      this.vy = (this.vy - 0.08) * 0.98;
      this.vx *= drag;
      this.vz *= drag;
   }

   /** Rueckstoss eines Schlags in diese Richtung. Nach oben geht es nur vom Boden aus. */
   public void knock(double strength, double dx, double dz) {
      strength *= 1.0 - this.firm;
      double length = Math.hypot(dx, dz);
      if (strength <= 0.0 || length < 1.0E-6) return;
      this.vx = this.vx / 2.0 + dx / length * strength;
      this.vz = this.vz / 2.0 + dz / length * strength;
      if (this.ground) this.vy = Math.min(0.4, Math.max(0.0, this.vy) / 2.0 + strength);
   }

   /** Ein Schlag mit oder ohne Sprint. Knockback-Zauber zaehlt wie weitere Sprint-Stufen. */
   public void hit(double dx, double dz, int extra) {
      this.knock(0.4, dx, dz);
      if (extra > 0) this.knock(extra * 0.5, dx, dz);
   }

   /** Druckwelle eines Kristalls. */
   public void blast(Field f, double cx, double cy, double cz) {
      double far = Math.sqrt((this.x - cx) * (this.x - cx) + (this.y - cy) * (this.y - cy) + (this.z - cz) * (this.z - cz)) / 12.0;
      if (far > 1.0) return;
      double push = (1.0 - far) * f.exposure(cx, cy, cz, this.x, this.y, this.z, this.width, this.tall) * (1.0 - this.blastFirm);
      double dx = this.x - cx, dy = this.y + this.eye - cy, dz = this.z - cz, length = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (length < 1.0E-6) return;
      this.vx += dx / length * push;
      this.vy += dy / length * push;
      this.vz += dz / length * push;
      if (this.vy > 0.0) this.ground = false;
   }
}
