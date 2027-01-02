package dev.nightfall.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.class_2338;
import net.minecraft.class_2680;
import net.minecraft.class_265;
import net.minecraft.class_310;

/** Kurze Wege zu Fuss: eine Stufe hoch, hoechstens drei Bloecke runter, nie durch Lava, Feuer oder Cobwebs. */
public final class PathFinder {
   private static final class_310 MC = class_310.method_1551();
   private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
   private static final Map<Object, Boolean> DANGER = new HashMap<>();

   private PathFinder() {
   }

   private record Node(class_2338 pos, double guess) {
   }

   public static boolean dangerous(class_2338 pos) {
      return DANGER.computeIfAbsent(MC.field_1687.method_8320(pos).method_26204(), block -> {
         String id = block.toString();
         return id.contains("lava") || id.contains("fire}") || id.contains("campfire") || id.contains("cactus") || id.contains("cobweb") || id.contains("magma_block")
            || id.contains("sweet_berry") || id.contains("powder_snow}") || id.contains("wither_rose");
      });
   }

   /** Hoehe, die im Weg steht: 0 ist frei, 1 ein ganzer Block, mehr bei Zaeunen. */
   private static double height(class_2338 pos) {
      class_2680 state = MC.field_1687.method_8320(pos);
      if (state.method_26215()) return 0.0;
      class_265 shape = state.method_26220(MC.field_1687, pos);
      return shape.method_1110() ? 0.0 : shape.method_1107().field_1325;
   }

   public static boolean free(class_2338 pos) {
      return height(pos) <= 0.5 && !dangerous(pos);
   }

   /** Hier kann man stehen. */
   public static boolean standable(class_2338 pos) {
      if (!free(pos) || height(pos.method_10084()) > 0.0 || dangerous(pos.method_10084())) return false;
      double below = height(pos.method_10074());
      return !dangerous(pos.method_10074()) && (height(pos) > 0.0 || below > 0.5 && below <= 1.0);
   }

   /** Der Boden unter dieser Stelle, hoechstens depth Bloecke tiefer, sonst null. */
   public static class_2338 ground(class_2338 pos, int depth) {
      for (int i = 0; i <= depth; i++) {
         class_2338 here = pos.method_10069(0, -i, 0);
         if (standable(here)) return here;
         if (i > 0 && !free(here)) return null;
      }
      return null;
   }

   private static double guess(class_2338 a, class_2338 b) {
      int x = Math.abs(a.method_10263() - b.method_10263()), z = Math.abs(a.method_10260() - b.method_10260());
      return Math.max(x, z) + 0.414 * Math.min(x, z) + Math.abs(a.method_10264() - b.method_10264()) * 0.5;
   }

   /** Weg von start nach goal. Gibt es keinen ganzen, dann so nah heran wie moeglich. Leer, wenn gar nichts geht. */
   public static List<class_2338> find(class_2338 from, class_2338 to, int limit) {
      return find(from, to, limit, 0.8);
   }

   /** up: so viele Bloecke Umweg ist es wert, eine Stufe zu vermeiden. */
   public static List<class_2338> find(class_2338 from, class_2338 to, int limit, double up) {
      class_2338 start = ground(from, 4), goal = ground(to, 6);
      if (start == null) return List.of();
      if (goal == null) goal = to;
      class_2338 end = goal;
      Map<class_2338, class_2338> before = new HashMap<>();
      Map<class_2338, Double> cost = new HashMap<>();
      Set<class_2338> done = new HashSet<>();
      PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::guess));
      cost.put(start, 0.0);
      open.add(new Node(start, guess(start, end)));
      class_2338 best = start;
      double bestGuess = guess(start, end);
      while (!open.isEmpty() && done.size() < limit) {
         class_2338 here = open.poll().pos();
         if (!done.add(here)) continue;
         double left = guess(here, end);
         if (left < bestGuess) {
            bestGuess = left;
            best = here;
         }
         if (left < 1.5) break;
         for (int[] side : SIDES) {
            class_2338 next = here.method_10069(side[0], 0, side[1]);
            boolean slanted = side[0] != 0 && side[1] != 0;
            double price = slanted ? 1.414 : 1.0;
            if (slanted) {
               // Schraeg nur, wenn beide Ecken frei sind, sonst bleibt man haengen.
               class_2338 a = here.method_10069(side[0], 0, 0), b = here.method_10069(0, 0, side[1]);
               if (!free(a) || !free(a.method_10084()) || !free(b) || !free(b.method_10084())) continue;
            }
            class_2338 step = null;
            if (standable(next)) step = next;
            else if (!slanted && standable(next.method_10084()) && height(here.method_10069(0, 2, 0)) == 0.0) {
               step = next.method_10084();
               price += up;
            } else if (free(next) && free(next.method_10084())) {
               step = ground(next, 3);
               if (step != null) price += (here.method_10264() - step.method_10264()) * 0.4;
            }
            if (step == null || done.contains(step)) continue;
            double total = cost.get(here) + price;
            if (total >= cost.getOrDefault(step, Double.MAX_VALUE)) continue;
            cost.put(step, total);
            before.put(step, here);
            open.add(new Node(step, total + guess(step, end)));
         }
      }
      List<class_2338> path = new ArrayList<>();
      for (class_2338 at = best; at != null; at = before.get(at)) path.add(at);
      Collections.reverse(path);
      return path;
   }
}
