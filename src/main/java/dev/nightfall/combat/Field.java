package dev.nightfall.combat;

/**
 * Ausschnitt der Welt rund um einen Kampf, ohne Minecraft-Klassen. So laesst sich in einem Tick durchrechnen, wo ein
 * Kristall am meisten bringt und wie viel er mir selbst schadet.
 */
public final class Field {
   public static final byte AIR = 0;
   /** Gras, Schnee, Wasser: wird beim Setzen ersetzt und haelt nichts auf. */
   public static final byte SOFT = 1;
   public static final byte SOLID = 2;
   /** Obsidian oder Bedrock, darauf haelt ein Kristall. */
   public static final byte BASE = 3;
   public static final byte WEB = 4;
   /** Lava und Feuer. */
   public static final byte DANGER = 5;
   /** Fackel, Teppich und Aehnliches: haelt nichts auf, laesst sich aber auch nicht ersetzen. */
   public static final byte DECOR = 6;
   public final int x0;
   public final int y0;
   public final int z0;
   public final int size;
   public final int height;
   private final byte[] cells;

   public Field(int x0, int y0, int z0, int size, int height) {
      this.x0 = x0;
      this.y0 = y0;
      this.z0 = z0;
      this.size = size;
      this.height = height;
      this.cells = new byte[size * height * size];
   }

   private int index(int x, int y, int z) {
      x -= this.x0;
      y -= this.y0;
      z -= this.z0;
      return x < 0 || y < 0 || z < 0 || x >= this.size || y >= this.height || z >= this.size ? -1 : (y * this.size + z) * this.size + x;
   }

   public void set(int x, int y, int z, byte what) {
      int i = this.index(x, y, z);
      if (i >= 0) this.cells[i] = what;
   }

   /** Ausserhalb ist oben und seitlich Luft, darunter Boden. */
   public byte at(int x, int y, int z) {
      int i = this.index(x, y, z);
      return i >= 0 ? this.cells[i] : y < this.y0 ? SOLID : AIR;
   }

   public boolean solid(int x, int y, int z) {
      byte what = this.at(x, y, z);
      return what == SOLID || what == BASE;
   }

   public boolean base(int x, int y, int z) {
      return this.at(x, y, z) == BASE;
   }

   /** Liegt hier irgendwo Obsidian oder Bedrock, auf das ein Kristall passt? */
   public boolean anyBase(int fromY) {
      for (int y = Math.max(0, fromY - this.y0); y < this.height - 1; y++) for (int i = y * this.size * this.size; i < (y + 1) * this.size * this.size; i++)
         if (this.cells[i] == BASE && this.cells[i + this.size * this.size] == AIR) return true;
      return false;
   }

   public static int floor(double v) {
      int i = (int)v;
      return v < i ? i - 1 : i;
   }

   /** Freie Sicht von a nach b. Das Ende selbst zaehlt nicht, sonst stuende der Kristall immer in seinem eigenen Block. */
   public boolean clear(double ax, double ay, double az, double bx, double by, double bz) {
      double dx = bx - ax, dy = by - ay, dz = bz - az;
      int x = floor(ax), y = floor(ay), z = floor(az);
      if (this.solid(x, y, z)) return false;
      double end = 1.0 - 1.0E-6;
      int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
      double stepX = dx == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dx), stepY = dy == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dy), stepZ = dz == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dz);
      double nextX = dx == 0 ? Double.MAX_VALUE : (dx > 0 ? x + 1 - ax : ax - x) * stepX;
      double nextY = dy == 0 ? Double.MAX_VALUE : (dy > 0 ? y + 1 - ay : ay - y) * stepY;
      double nextZ = dz == 0 ? Double.MAX_VALUE : (dz > 0 ? z + 1 - az : az - z) * stepZ;
      for (int i = 0; i < 64; i++) {
         double t;
         if (nextX <= nextY && nextX <= nextZ) {
            t = nextX;
            x += sx;
            nextX += stepX;
         } else if (nextY <= nextZ) {
            t = nextY;
            y += sy;
            nextY += stepY;
         } else {
            t = nextZ;
            z += sz;
            nextZ += stepZ;
         }
         if (t >= end) return true;
         if (this.solid(x, y, z)) return false;
      }
      return true;
   }

   private final double[] walls = new double[3 * 48];

   /** Wie viel von diesem Koerper die Explosion sieht, 0 bis 1. Rechnet genau wie Minecraft. */
   public double exposure(double cx, double cy, double cz, double x, double y, double z, double width, double tall) {
      double d = 1.0 / (width * 2.0 + 1.0), e = 1.0 / (tall * 2.0 + 1.0), r = width / 2.0;
      double side = (1.0 - Math.floor(1.0 / d) * d) / 2.0;
      // Erst alle Bloecke zwischen Kristall und Koerper suchen. Meistens sind es nur ein oder zwei, dann geht der Rest schnell.
      int lx = floor(Math.min(cx, x - r)), hx = floor(Math.max(cx, x + r + side)), ly = floor(Math.min(cy, y)), hy = floor(Math.max(cy, y + tall)),
         lz = floor(Math.min(cz, z - r)), hz = floor(Math.max(cz, z + r + side)), n = 0;
      for (int j = ly; j <= hy && n <= 48; j++) for (int k = lz; k <= hz && n <= 48; k++) for (int i = lx; i <= hx; i++) {
         if (!this.solid(i, j, k)) continue;
         if (n < 48) {
            this.walls[n * 3] = i;
            this.walls[n * 3 + 1] = j;
            this.walls[n * 3 + 2] = k;
         }
         if (++n > 48) break;
      }
      if (n == 0) return 1.0;
      int seen = 0, all = 0;
      for (double k = 0.0; k <= 1.0; k += d) {
         for (double l = 0.0; l <= 1.0; l += e) {
            for (double m = 0.0; m <= 1.0; m += d) {
               double ax = x - r + k * width + side, ay = y + l * tall, az = z - r + m * width + side;
               if (n > 48 ? this.clear(ax, ay, az, cx, cy, cz) : this.open(n, ax, ay, az, cx - ax, cy - ay, cz - az)) seen++;
               all++;
            }
         }
      }
      return (double)seen / all;
   }

   /** Geht diese Linie an allen gemerkten Bloecken vorbei? */
   private boolean open(int n, double ax, double ay, double az, double dx, double dy, double dz) {
      for (int i = 0; i < n * 3; i += 3) {
         double from = 0.0, to = 1.0 - 1.0E-6, low = this.walls[i] - ax;
         if (dx > 1.0E-12 || dx < -1.0E-12) {
            double a = low / dx, b = (low + 1.0) / dx;
            from = Math.max(from, a < b ? a : b);
            to = Math.min(to, a < b ? b : a);
         } else if (low > 0.0 || low + 1.0 <= 0.0) continue;
         low = this.walls[i + 1] - ay;
         if (dy > 1.0E-12 || dy < -1.0E-12) {
            double a = low / dy, b = (low + 1.0) / dy;
            from = Math.max(from, a < b ? a : b);
            to = Math.min(to, a < b ? b : a);
         } else if (low > 0.0 || low + 1.0 <= 0.0) continue;
         low = this.walls[i + 2] - az;
         if (dz > 1.0E-12 || dz < -1.0E-12) {
            double a = low / dz, b = (low + 1.0) / dz;
            from = Math.max(from, a < b ? a : b);
            to = Math.min(to, a < b ? b : a);
         } else if (low > 0.0 || low + 1.0 <= 0.0) continue;
         if (to - from > 1.0E-9) return false;
      }
      return true;
   }

   /** Mehr als diesen Anteil sieht die Explosion nie: Alles unterhalb des Kristalls verdeckt der Block, auf dem er steht. */
   public static double ceiling(double feet, double tall, double cy) {
      double e = 1.0 / (tall * 2.0 + 1.0);
      int seen = 0, all = 0;
      for (double l = 0.0; l <= 1.0; l += e) {
         if (feet + l * tall >= cy - 1.0E-9) seen++;
         all++;
      }
      return (double)seen / all;
   }
}
