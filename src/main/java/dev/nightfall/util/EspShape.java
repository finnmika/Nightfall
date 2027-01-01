package dev.nightfall.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_4184;

/**
 * Glas-Form fuer die ESPs: eine einzelne Box oder mehrere Bloecke, die zu einer Form verschmelzen. Innere Waende und
 * Kanten fallen dabei weg, uebrig bleibt nur die Aussenhaut.
 * Richtungen: 0 -x, 1 +x, 2 -y, 3 +y, 4 -z, 5 +z.
 */
public final class EspShape {
   public record Look(boolean corners, boolean glow, double fill, double width) {
   }

   private record Face(double[] min, double[] max, int side) {
   }

   private record Edge(double[] from, double[] to, int a, int b, boolean inner) {
   }

   private final List<Face> faces = new ArrayList<>();
   private final List<Edge> edges = new ArrayList<>();
   public final class_238 bounds;

   private EspShape(class_238 bounds) {
      this.bounds = bounds;
   }

   public static EspShape box(class_238 b) {
      EspShape shape = new EspShape(b);
      double[] min = {b.field_1323, b.field_1322, b.field_1321}, max = {b.field_1320, b.field_1325, b.field_1324};
      for (int side = 0; side < 6; side++) {
         double[] low = min.clone(), high = max.clone();
         int axis = side >> 1;
         if ((side & 1) == 0) high[axis] = low[axis];
         else low[axis] = high[axis];
         shape.faces.add(new Face(low, high, side));
      }
      for (int a = 0; a < 6; a++) for (int c = a + 1; c < 6; c++) {
         if (a >> 1 == c >> 1) continue;
         double[] low = min.clone(), high = max.clone();
         low[a >> 1] = high[a >> 1] = (a & 1) == 0 ? min[a >> 1] : max[a >> 1];
         low[c >> 1] = high[c >> 1] = (c & 1) == 0 ? min[c >> 1] : max[c >> 1];
         shape.edges.add(new Edge(low, high, a, c, false));
      }
      return shape;
   }

   // ---------------------------------------------------------------- Mehrere Bloecke zu einer Form

   private record Cell(int x, int y, int z) {
      private Cell go(int side) {
         int step = (side & 1) == 0 ? -1 : 1, axis = side >> 1;
         return new Cell(this.x + (axis == 0 ? step : 0), this.y + (axis == 1 ? step : 0), this.z + (axis == 2 ? step : 0));
      }

      private double border(int side) {
         int axis = side >> 1;
         return (axis == 0 ? this.x : axis == 1 ? this.y : this.z) + (side & 1);
      }
   }

   /** Verschmilzt Boxen, die in benachbarten Bloecken stehen. Jede behaelt aussen ihren echten Abstand zum Blockrand. */
   public static EspShape union(List<class_238> boxes) {
      if (boxes.size() == 1) return box(boxes.get(0));
      Map<Cell, double[]> cells = new HashMap<>();
      class_238 bounds = boxes.get(0);
      for (class_238 b : boxes) {
         bounds = bounds.method_991(b);
         int x0 = (int)Math.floor(b.field_1323 + 0.01), x1 = (int)Math.floor(b.field_1320 - 0.01), y0 = (int)Math.floor(b.field_1322 + 0.01), y1 = (int)Math.floor(b.field_1325 - 0.01),
            z0 = (int)Math.floor(b.field_1321 + 0.01), z1 = (int)Math.floor(b.field_1324 - 0.01);
         for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++)
            cells.put(new Cell(x, y, z), new double[]{Math.max(0.0, b.field_1323 - x), Math.max(0.0, x + 1 - b.field_1320), Math.max(0.0, b.field_1322 - y),
               Math.max(0.0, y + 1 - b.field_1325), Math.max(0.0, b.field_1321 - z), Math.max(0.0, z + 1 - b.field_1324)});
      }
      EspShape shape = new EspShape(bounds);
      List<Edge> raw = new ArrayList<>();
      for (Map.Entry<Cell, double[]> entry : cells.entrySet()) {
         Cell cell = entry.getKey();
         double[] inset = entry.getValue();
         for (int a = 0; a < 6; a++) {
            boolean open = !cells.containsKey(cell.go(a));
            if (open) {
               double[] min = new double[3], max = new double[3];
               min[a >> 1] = max[a >> 1] = face(cell, inset, a);
               for (int e = 0; e < 6; e++) {
                  if (e >> 1 == a >> 1) continue;
                  Cell beside = cell.go(e);
                  double end = !cells.containsKey(beside) ? face(cell, inset, e) : cell.border(e) + (cells.containsKey(beside.go(a)) ? sign(e) * inset[e ^ 1] : 0.0);
                  ((e & 1) == 0 ? min : max)[e >> 1] = end;
               }
               shape.faces.add(new Face(min, max, a));
            }
            for (int b = a + 1; b < 6; b++) {
               if (b >> 1 == a >> 1) continue;
               boolean openB = !cells.containsKey(cell.go(b));
               boolean inner = !open && !openB && !cells.containsKey(cell.go(a).go(b));
               if (!(open && openB) && !inner) continue;
               double[] from = new double[3], to = new double[3];
               from[a >> 1] = to[a >> 1] = face(cell, inset, a);
               from[b >> 1] = to[b >> 1] = face(cell, inset, b);
               int axis = 3 - (a >> 1) - (b >> 1);
               for (int e = axis * 2; e <= axis * 2 + 1; e++) {
                  Cell next = cell.go(e);
                  double end;
                  if (!cells.containsKey(next)) end = face(cell, inset, e);
                  else {
                     boolean na = cells.containsKey(next.go(a)), nb = cells.containsKey(next.go(b));
                     if (inner) end = na && nb ? cell.border(e) + (cells.containsKey(next.go(a).go(b)) ? sign(e) * inset[e ^ 1] : 0.0) : face(cell, inset, e);
                     else end = cell.border(e) + (na || nb ? sign(e) * inset[e ^ 1] : 0.0);
                  }
                  ((e & 1) == 0 ? from : to)[axis] = end;
               }
               raw.add(new Edge(from, to, a, b, inner));
            }
         }
      }
      shape.join(raw);
      return shape;
   }

   private static double sign(int side) {
      return (side & 1) == 0 ? -1.0 : 1.0;
   }

   private static double face(Cell cell, double[] inset, int side) {
      return cell.border(side) - sign(side) * inset[side];
   }

   /** Stuecke in einer Linie werden eine Kante, sonst sieht man an jedem Block einen Punkt. */
   private void join(List<Edge> raw) {
      Map<String, List<Edge>> lines = new HashMap<>();
      for (Edge e : raw) {
         int axis = 3 - (e.a >> 1) - (e.b >> 1);
         StringBuilder key = new StringBuilder().append(e.a).append(e.b).append(e.inner);
         for (int i = 0; i < 3; i++) if (i != axis) key.append('|').append(Math.round(e.from[i] * 1000.0));
         lines.computeIfAbsent(key.toString(), k -> new ArrayList<>()).add(e);
      }
      for (List<Edge> line : lines.values()) {
         int axis = 3 - (line.get(0).a >> 1) - (line.get(0).b >> 1);
         line.sort(Comparator.comparingDouble(e -> e.from[axis]));
         Edge open = null;
         for (Edge e : line) {
            if (open != null && e.from[axis] <= open.to[axis] + 0.001) {
               double[] to = open.to.clone();
               to[axis] = Math.max(to[axis], e.to[axis]);
               open = new Edge(open.from, to, e.a, e.b, e.inner);
               continue;
            }
            if (open != null) this.edges.add(open);
            open = e;
         }
         this.edges.add(open);
      }
   }

   // ---------------------------------------------------------------- Zeichnen

   private static boolean faces(WorldFx fx, int side, double at) {
      double eye = side < 2 ? fx.camX : side < 4 ? fx.camY : fx.camZ;
      return (side & 1) == 0 ? eye < at : eye > at;
   }

   public double distance(WorldFx fx) {
      double dx = Math.max(0.0, Math.max(this.bounds.field_1323 - fx.camX, fx.camX - this.bounds.field_1320));
      double dy = Math.max(0.0, Math.max(this.bounds.field_1322 - fx.camY, fx.camY - this.bounds.field_1325));
      double dz = Math.max(0.0, Math.max(this.bounds.field_1321 - fx.camZ, fx.camZ - this.bounds.field_1324));
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   public void draw(WorldFx fx, int rgb, double alpha, Look look, double distance) {
      if (look.fill > 0.0) {
         // Glas: unten kraeftig, nach oben heller. Nur die Seiten, die man von hier sieht.
         double low = this.bounds.field_1322, tall = Math.max(0.01, this.bounds.field_1325 - low);
         int lid = WorldFx.argb(Theme.lerp(rgb, 0xFFFFFF, 0.35F), alpha * look.fill * 0.8);
         for (Face f : this.faces) {
            if (!faces(fx, f.side, f.min[f.side >> 1])) continue;
            double x0 = f.min[0], y0 = f.min[1], z0 = f.min[2], x1 = f.max[0], y1 = f.max[1], z1 = f.max[2];
            int down = tint(rgb, alpha * look.fill, (y0 - low) / tall), up = tint(rgb, alpha * look.fill, (y1 - low) / tall);
            switch (f.side) {
               case 0 -> fx.quad(x0, y0, z0, down, x0, y0, z1, down, x0, y1, z1, up, x0, y1, z0, up);
               case 1 -> fx.quad(x1, y0, z1, down, x1, y0, z0, down, x1, y1, z0, up, x1, y1, z1, up);
               case 2 -> fx.quad(x0, y0, z0, down, x1, y0, z0, down, x1, y0, z1, down, x0, y0, z1, down);
               case 3 -> fx.quad(x0, y1, z0, lid, x0, y1, z1, lid, x1, y1, z1, lid, x1, y1, z0, lid);
               case 4 -> fx.quad(x1, y0, z0, down, x0, y0, z0, down, x0, y1, z0, up, x1, y1, z0, up);
               default -> fx.quad(x0, y0, z1, down, x1, y0, z1, down, x1, y1, z1, up, x0, y1, z1, up);
            }
         }
      }
      // Hintere Kanten zuerst, damit sie nie ueber den vorderen liegen.
      for (int pass = 0; pass < 2; pass++) {
         for (Edge e : this.edges) {
            boolean a = faces(fx, e.a, e.from[e.a >> 1]), b = faces(fx, e.b, e.from[e.b >> 1]);
            boolean front = e.inner ? a && b : a || b;
            if (front != (pass == 1) || !front && (e.inner || distance > 40.0 || look.corners)) continue;
            this.line(fx, e, front, rgb, alpha, look, distance);
         }
      }
   }

   private static int tint(int rgb, double alpha, double height) {
      double h = Math.max(0.0, Math.min(1.0, height));
      return WorldFx.argb(Theme.lerp(rgb, 0xFFFFFF, (float)(0.25 * h)), alpha * (1.0 - 0.55 * h));
   }

   private void line(WorldFx fx, Edge e, boolean front, int rgb, double alpha, Look look, double distance) {
      int core = WorldFx.argb(Theme.lerp(rgb, 0xFFFFFF, front ? 0.18F : 0.0F), alpha * (front ? 1.0 : 0.25)), soft = WorldFx.argb(rgb, alpha * 0.16);
      // Ferne Boxen bekommen duennere Linien, sonst werden sie zu Klecksen.
      double width = look.width * (distance > 24.0 ? Math.max(0.45, 24.0 / distance) : 1.0);
      boolean glow = front && look.glow && distance < 48.0;
      double length = Math.abs(e.to[0] - e.from[0]) + Math.abs(e.to[1] - e.from[1]) + Math.abs(e.to[2] - e.from[2]);
      if (look.corners) {
         double part = Math.min(0.5, 0.26 / length);
         if (glow) {
            piece(fx, e, 0.0, part, width * 4.0, soft);
            piece(fx, e, 1.0 - part, 1.0, width * 4.0, soft);
         }
         piece(fx, e, 0.0, part, width * 1.35, core);
         piece(fx, e, 1.0 - part, 1.0, width * 1.35, core);
         return;
      }
      // Lange Kanten in Stuecken, damit die Dicke ueberall stimmt.
      int parts = distance > 16.0 ? 1 : Math.max(1, (int)Math.ceil(length / 2.0));
      for (int i = 0; i < parts; i++) {
         if (glow) piece(fx, e, (double)i / parts, (i + 1.0) / parts, width * 3.4, soft);
         piece(fx, e, (double)i / parts, (i + 1.0) / parts, width, core);
      }
   }

   private static void piece(WorldFx fx, Edge e, double from, double to, double width, int color) {
      double dx = e.to[0] - e.from[0], dy = e.to[1] - e.from[1], dz = e.to[2] - e.from[2];
      fx.screenLine(e.from[0] + dx * from, e.from[1] + dy * from, e.from[2] + dz * from, e.from[0] + dx * to, e.from[1] + dy * to, e.from[2] + dz * to, width, color);
   }

   // ---------------------------------------------------------------- Anschauen

   /** Zeigt das Crosshair auf diese Box, auch weit weg und durch Waende? Winkel bis zur Mitte in Grad, sonst -1. */
   public static double lookedAt(class_238 box) {
      class_4184 camera = class_310.method_1551().field_1773.method_19418();
      if (camera == null || !camera.method_19332()) return -1.0;
      class_243 eye = camera.method_71156(), look = class_243.method_1030(camera.method_19329(), camera.method_19330());
      class_243 way = new class_243((box.field_1323 + box.field_1320) * 0.5, (box.field_1322 + box.field_1325) * 0.5, (box.field_1321 + box.field_1324) * 0.5).method_1020(eye);
      double distance = Math.max(0.01, way.method_1033());
      // Ferne Boxen sind auf dem Bild winzig, deshalb etwas Spielraum.
      Optional<class_243> hit = box.method_1014(0.03 + distance * 0.01).method_992(eye, eye.method_1019(look.method_1021(distance + 24.0)));
      if (hit.isEmpty() && !box.method_1006(eye)) return -1.0;
      return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, way.method_1026(look) / distance))));
   }

   public int edgeCount() {
      return this.edges.size();
   }

   public int faceCount() {
      return this.faces.size();
   }
}
