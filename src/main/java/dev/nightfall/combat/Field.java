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

   /** Wie viel von diesem Koerper die Explosion sieht, 0 bis 1. Rechnet genau wie Minecraft. */
   public double exposure(double cx, double cy, double cz, double x, double y, double z, double width, double tall) {
      double d = 1.0 / (width * 2.0 + 1.0), e = 1.0 / (tall * 2.0 + 1.0);
      double side = (1.0 - Math.floor(1.0 / d) * d) / 2.0;
      int seen = 0, all = 0;
      for (double k = 0.0; k <= 1.0; k += d) {
         for (double l = 0.0; l <= 1.0; l += e) {
            for (double m = 0.0; m <= 1.0; m += d) {
               if (this.clear(x - width / 2.0 + k * width + side, y + l * tall, z - width / 2.0 + m * width + side, cx, cy, cz)) seen++;
               all++;
            }
         }
      }
      return (double)seen / all;
   }
}
