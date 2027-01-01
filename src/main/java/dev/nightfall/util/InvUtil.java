package dev.nightfall.util;

import net.minecraft.class_1713;
import net.minecraft.class_1792;
import net.minecraft.class_2868;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_310;
import net.minecraft.class_746;

public final class InvUtil {
   private InvUtil() {
   }

   public static int findHotbar(class_1792 item) {
      class_746 p = class_310.method_1551().field_1724;
      if (p == null) {
         return -1;
      } else {
         for (int i = 0; i < 9; i++) {
            if (p.method_31548().method_5438(i).method_31574(item)) {
               return i;
            }
         }

         return -1;
      }
   }

   public static int findInventory(class_1792 item) {
      class_746 p = class_310.method_1551().field_1724;
      if (p == null) {
         return -1;
      } else {
         for (int i = 0; i < 36; i++) {
            if (p.method_31548().method_5438(i).method_31574(item)) {
               return i;
            }
         }

         return -1;
      }
   }

   /** Wann zuletzt etwas aus dem Inventar in diesen Platz kam. Bis der Server das weiss, darf man es nicht benutzen. */
   private static final long[] FETCHED = new long[9];

   /** Platz in der Hotbar, holt das Item noetigenfalls aus dem Inventar. -1, wenn keins da ist. */
   public static int ensureHotbar(class_1792 item) {
      class_310 client = class_310.method_1551();
      class_746 p = client.field_1724;
      if (p == null || client.field_1761 == null || p.field_7512 != p.field_7498) return -1;
      int existing = findHotbar(item);
      if (existing >= 0) return existing;
      int source = findInventory(item);
      if (source < 9) return -1;
      int destination = freeSlot(p);
      // Inventar-Index 9-35 entspricht im Spieler-Inventar genau Slot 9-35.
      client.field_1761.method_2906(p.field_7498.field_7763, source, destination, class_1713.field_7791, p);
      FETCHED[destination] = System.nanoTime();
      return destination;
   }

   /**
    * Leerer Platz, sonst der unwichtigste. Nie der in der Hand und moeglichst keiner mit Kampf-Items: Sonst verdraengt das
    * Obsidian die Cobwebs und umgekehrt, und bei Ping stimmt dann nicht mehr, was Client und Server in der Hand sehen.
    */
   private static int freeSlot(class_746 p) {
      int selected = p.method_31548().method_67532(), best = -1, least = Integer.MAX_VALUE;
      long now = System.nanoTime();
      for (int i = 8; i >= 0; i--) {
         class_1799 stack = p.method_31548().method_5438(i);
         int value = stack.method_7960() ? 0 : useful(stack) ? 100 : 10;
         if (i == selected) value += 50;
         if (FETCHED[i] != 0L && now - FETCHED[i] < 10_000_000_000L) value += 60;
         if (value >= least) continue;
         least = value;
         best = i;
      }
      return best;
   }

   private static boolean useful(class_1799 stack) {
      String id = stack.method_7909().toString();
      for (String end : new String[]{"obsidian", "cobweb", "end_crystal", "_sword", "_axe", "mace", "ender_pearl", "totem_of_undying", "golden_apple", "shield", "wind_charge",
         "respawn_anchor", "glowstone", "bow", "trident", "firework_rocket", "_spear"}) if (id.endsWith(end)) return true;
      return false;
   }

   /** Kennt der Server dieses Item in diesem Platz schon? Hin und zurueck dauert einen Ping. */
   private static boolean confirmed(int slot) {
      if (FETCHED[slot] == 0L) return true;
      class_310 mc = class_310.method_1551();
      int ping = 0;
      if (mc.method_1562() != null) {
         net.minecraft.class_640 entry = mc.method_1562().method_2871(mc.field_1724.method_5667());
         if (entry != null) ping = Math.max(0, Math.min(1000, entry.method_2959()));
      }
      return System.nanoTime() - FETCHED[slot] > (ping + 100L) * 1_000_000L;
   }

   public static int findBestSword() {
      class_1792[] priority = new class_1792[]{
         class_1802.field_22022, class_1802.field_8802, class_1802.field_8371, class_1802.field_8528, class_1802.field_8845, class_1802.field_8091
      };

      for (class_1792 item : priority) {
         int slot = ensureHotbar(item);
         if (slot >= 0) {
            return slot;
         }
      }

      return -1;
   }

   public static class_1799 hotbarStack(int slot) {
      class_746 p = class_310.method_1551().field_1724;
      return p != null && slot >= 0 && slot <= 8 ? p.method_31548().method_5438(slot) : class_1799.field_8037;
   }

   public static int selected() {
      class_746 p = class_310.method_1551().field_1724;
      return p == null ? 0 : p.method_31548().method_67532();
   }

   /**
    * Drueckt die Hotbar-Taste fuer diesen Slot. Minecraft wechselt dann selbst, im naechsten Tick und mit der normalen
    * Hand-Animation. Liefert true, sobald der Slot wirklich in der Hand ist und der Server das Item dort kennt; vorher darf nichts benutzt werden.
    */
   public static boolean press(int slot) {
      class_310 mc = class_310.method_1551();
      if (mc.field_1724 == null || slot < 0 || slot > 8) return false;
      if (selected() == slot) return confirmed(slot);
      // Mit offenem Fenster verarbeitet Minecraft keine Tasten.
      if (mc.field_1755 != null) return select(slot);
      net.minecraft.class_304[] keys = mc.field_1690.field_1852;
      for (int i = 0; i < keys.length; i++) {
         ((dev.nightfall.mixin.KeyBindingAccessor)(Object)keys[i]).nightfall$setTimesPressed(i == slot ? 1 : 0);
      }
      dev.nightfall.modules.CalmCamera.selected();
      return false;
   }

   public static boolean select(int slot) {
      dev.nightfall.modules.CalmCamera.selected();
      class_746 p = class_310.method_1551().field_1724;
      if (p != null && slot >= 0 && slot <= 8) {
         if (p.method_31548().method_67532() != slot) {
            p.method_31548().method_61496(slot);
            // Send the held-slot change before an interaction is sent in the same tick.
            // Otherwise interactBlock can reach the server while the old slot is still active.
            if (p.field_3944 != null) p.field_3944.method_52787(new class_2868(slot));
         }

         return true;
      } else {
         return false;
      }
   }

   public static boolean swapWithOffhand(int index) {
      class_310 client = class_310.method_1551();
      class_746 player = client.field_1724;
      if (player != null && client.field_1761 != null && player.field_7512 == player.field_7498 && index >= 0 && index <= 35) {
         int slotId = index < 9 ? 36 + index : index;
         client.field_1761.method_2906(player.field_7498.field_7763, slotId, 40, class_1713.field_7791, player);
         return true;
      } else {
         return false;
      }
   }
}
