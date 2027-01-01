package dev.nightfall.gui;

import dev.nightfall.module.Module;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.class_10799;
import net.minecraft.class_11719;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2561;
import net.minecraft.class_2583;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_7923;

/** Farben, Bloecke und Items der Menue-Themes. Texturen kommen direkt aus dem installierten Minecraft. */
public enum MenuTheme {
   STEAMPUNK("Steampunk", "bricks", 0xFF6B5348, "cut_copper", 0xFFFFFFFF, "copper_ingot",
      0x1A100B, 0xF6E7CB, 0xCDB595, 0xFFC24D, 0x2A1C14, 0x352419, 0x1D120C, 0xD9804F, 0x3A291E, 0xCDB595, 0x6B3D28, 0xFFF3DC, 0x2A1C14, 0xF6E7CB),
   NETHER("Nether", "nether_bricks", 0xFFB0A0A0, "gold_block", 0xFFFFFFFF, "blaze_powder",
      0x140607, 0xFBE9DC, 0xD3B3A8, 0xFFC23D, 0x1C1214, 0x271A1D, 0x120A0B, 0xF08A1D, 0x2F2124, 0xD3B3A8, 0x6E1F1A, 0xFFF1E3, 0x1C1214, 0xFBE9DC),
   DEEP_DARK("Deep Dark", "deepslate_tiles", 0xFF5A7A84, "deepslate_bricks", 0xFF6FD3E0, "echo_shard",
      0x030709, 0xDDF1F3, 0x93B4BA, 0x35DCE8, 0x0B161B, 0x101F26, 0x060D11, 0x1C7F8C, 0x14262E, 0x9DB9BE, 0x0E4550, 0xFFFFFF, 0x0B161B, 0xDDF1F3),
   END("Das End", "end_stone", 0xFFFFFFFF, "purpur_block", 0xFFFFFFFF, "ender_eye",
      0x24162F, 0x241833, 0x574A68, 0x6B2FA0, 0xECEAC6, 0xDFDCAE, 0xC6C292, 0x6B2FA0, 0xDAD7A8, 0x4A4530, 0xD3B2E6, 0x1D0F2C, 0x1B1226, 0xF1E9FA);

   private static final Map<String, String> ICONS = new HashMap<>();
   private static final Map<String, class_1799> STACKS = new HashMap<>();
   public final String display;
   public final int backTint;
   public final int frameTint;
   public final String logo;
   public final int line, ink, dim, high, panel, side, slot, accent, card, cardText, cardOn, cardOnText, hudPanel, hudText;
   private final class_2960 back;
   private final class_2960 frame;

   MenuTheme(String display, String back, int backTint, String frame, int frameTint, String logo, int line, int ink, int dim, int high,
         int panel, int side, int slot, int accent, int card, int cardText, int cardOn, int cardOnText, int hudPanel, int hudText) {
      this.display = display;
      this.back = class_2960.method_12829("minecraft:textures/block/" + back + ".png");
      this.backTint = backTint;
      this.frame = class_2960.method_12829("minecraft:textures/block/" + frame + ".png");
      this.frameTint = frameTint;
      this.logo = logo;
      this.line = 0xFF000000 | line;
      this.ink = 0xFF000000 | ink;
      this.dim = 0xFF000000 | dim;
      this.high = 0xFF000000 | high;
      this.panel = panel;
      this.side = side;
      this.slot = 0xFF000000 | slot;
      this.accent = accent;
      this.card = 0xFF000000 | card;
      this.cardText = 0xFF000000 | cardText;
      this.cardOn = 0xFF000000 | cardOn;
      this.cardOnText = 0xFF000000 | cardOnText;
      this.hudPanel = hudPanel;
      this.hudText = hudText;
   }

   public static MenuTheme byName(String name) {
      for (MenuTheme theme : values()) {
         if (theme.display.equals(name)) return theme;
      }
      return null;
   }

   // ---------------------------------------------------------------- Texturen

   private static void tiles(class_332 ctx, class_2960 texture, int x, int y, int w, int h, int originX, int originY, int size, int tint) {
      for (int py = y; py < y + h; ) {
         int offsetY = Math.floorMod(py - originY, size);
         int partH = Math.min(size - offsetY, y + h - py);
         for (int px = x; px < x + w; ) {
            int offsetX = Math.floorMod(px - originX, size);
            int partW = Math.min(size - offsetX, x + w - px);
            ctx.method_25293(class_10799.field_56883, texture, px, py, offsetX * 16.0F / size, offsetY * 16.0F / size,
               partW, partH, Math.max(1, partW * 16 / size), Math.max(1, partH * 16 / size), 16, 16, tint);
            px += partW;
         }
         py += partH;
      }
   }

   public void drawBackground(class_332 ctx, int width, int height) {
      if (this == END) {
         ctx.method_25294(0, 0, width, height, 0xFF150E20);
         for (int i = 0; i < 70; i++) {
            int x = Math.floorMod(i * 7919 + 131, Math.max(1, width));
            int y = Math.floorMod(i * 5407 + 77, Math.max(1, height));
            ctx.method_25294(x, y, x + 2, y + 2, i % 3 == 0 ? 0xFF5B4778 : 0xFF3B2C52);
         }
         int ground = height / 5;
         tiles(ctx, this.back, 0, height - ground, width, ground, 0, height - ground, 32, this.backTint);
         return;
      }
      tiles(ctx, this.back, 0, 0, width, height, 0, 0, 32, this.backTint);
      if (this == NETHER) {
         for (int x = 0; x < width; x += 16) {
            int top = height - 18 - Math.floorMod(x / 16 * 37, 3) * 2;
            ctx.method_25294(x, top, x + 16, height, 0xFFF08A1D);
            ctx.method_25294(x, top + 9, x + 16, height, 0xFFFFC23D);
         }
      } else if (this == STEAMPUNK) {
         gear(ctx, "gear_copper", 0.0F, height * 0.85F, 128, 1.0F);
         gear(ctx, "gear_patina", width, 0.0F, 128, -1.0F);
      }
   }

   private static void gear(class_332 ctx, String name, float centerX, float centerY, int size, float direction) {
      var matrices = ctx.method_51448();
      matrices.pushMatrix();
      try {
         matrices.translate(centerX, centerY);
         matrices.rotate((float)(System.currentTimeMillis() % 24000L / 24000.0 * Math.PI * 2.0) * direction);
         ctx.method_25302(class_10799.field_56883, class_2960.method_60655("nightfall", "textures/gui/" + name + ".png"),
            -size / 2, -size / 2, 0.0F, 0.0F, size, size, 32, 32, 32, 32);
      } finally {
         matrices.popMatrix();
      }
   }

   /** Block-Rahmen mit runden Ecken. */
   public void drawFrame(class_332 ctx, int x, int y, int w, int h, int rim, int radius) {
      int r = Math.max(rim, radius);
      tiles(ctx, this.frame, x + r, y, w - r * 2, rim, x, y, 16, this.frameTint);
      tiles(ctx, this.frame, x + r, y + h - rim, w - r * 2, rim, x, y, 16, this.frameTint);
      tiles(ctx, this.frame, x, y + r, rim, h - r * 2, x, y, 16, this.frameTint);
      tiles(ctx, this.frame, x + w - rim, y + r, rim, h - r * 2, x, y, 16, this.frameTint);
      for (int row = 0; row < r; row++) {
         int inset = 0;
         if (row < radius) {
            double dy = radius - row - 0.5;
            inset = (int)Math.round(radius - Math.sqrt(Math.max(0.0, radius * radius - dy * dy)));
         }
         int part = r - inset;
         if (part <= 0) continue;
         int bottom = y + h - 1 - row;
         tiles(ctx, this.frame, x + inset, y + row, part, 1, x, y, 16, this.frameTint);
         tiles(ctx, this.frame, x + w - r, y + row, part, 1, x, y, 16, this.frameTint);
         tiles(ctx, this.frame, x + inset, bottom, part, 1, x, y, 16, this.frameTint);
         tiles(ctx, this.frame, x + w - r, bottom, part, 1, x, y, 16, this.frameTint);
      }
   }

   // ---------------------------------------------------------------- Items

   private static class_1799 stack(String itemId) {
      return STACKS.computeIfAbsent(itemId, id -> {
         class_1792 item = (class_1792)class_7923.field_41178.method_63535(class_2960.method_12829("minecraft:" + id));
         return new class_1799(item == null || item == class_1802.field_8162 ? class_1802.field_8449 : item);
      });
   }

   public static void drawItem(class_332 ctx, String itemId, float x, float y, float size) {
      var matrices = ctx.method_51448();
      matrices.pushMatrix();
      try {
         matrices.translate(x, y);
         matrices.scale(size / 16.0F, size / 16.0F);
         ctx.method_51427(stack(itemId), 0, 0);
      } finally {
         matrices.popMatrix();
      }
   }

   public static String tabIcon(String tab) {
      return switch (tab) {
         case "Combat" -> "diamond_sword";
         case "Movement" -> "diamond_boots";
         case "Visuals" -> "spyglass";
         case "Player" -> "name_tag";
         case "World" -> "grass_block";
         case "Misc" -> "chest";
         case "HUD" -> "filled_map";
         default -> "redstone";
      };
   }

   public static String moduleIcon(Module module) {
      String icon = ICONS.get(module.getName());
      if (icon != null) return icon;
      return switch (module.getCategory()) {
         case COMBAT -> "iron_sword";
         case MOVEMENT -> "feather";
         case VISUALS -> "ender_eye";
         case PLAYER -> "name_tag";
         case WORLD, BASEFINDER -> "compass";
         case HUD -> "filled_map";
         default -> "paper";
      };
   }

   static {
      String[] pairs = {
         "Safe Mode", "barrier", "AntiKnockback", "netherite_chestplate", "Ruhige Kamera", "spyglass", "TriggerBot", "bow", "KnockDisplacement", "wind_charge", "D-Tap", "end_crystal", "Triple-Tap", "respawn_anchor", "FriendManager", "name_tag", "AutoPvP", "netherite_sword", "ObsidianBox", "obsidian",
         "AutoShield", "shield", "ShieldBreaker", "iron_axe", "CrystalAura", "end_crystal", "AutoAnchor", "respawn_anchor", "MaceAssist", "mace", "FastMine", "golden_pickaxe",
         "ElyWeb", "cobweb", "ClusterESP", "amethyst_cluster", "Silent Aim", "ender_eye", "Hitbox", "target", "GhostHand", "ender_chest", "AutoTotem", "totem_of_undying", "Fly", "feather", "ElytraFly", "elytra", "BoatFly", "oak_boat", "Speed", "sugar",
         "LongJump", "rabbit_foot", "Freecam", "ender_eye", "NoFall", "hay_block", "FreeLook", "spyglass", "Privat", "carved_pumpkin",
         "PlayerESP", "player_head", "LogoutSpots", "red_bed", "EntityESP", "armor_stand", "EntityESP 2D", "item_frame", "ItemESP", "diamond",
         "DropGlow", "glow_ink_sac", "SpotifyLyricsHUD", "jukebox", "WorldLyrics", "music_disc_cat", "StorageESP", "chest",
         "HugoSMP Storage ESP", "deepslate", "ParticleTrail", "enchanted_book", "Trail", "firework_rocket", "HitParticles", "nether_star",
         "KillEffect", "diamond_sword", "JumpCircles", "slime_ball", "MovementParticles", "soul_torch", "PlayerAura", "blaze_powder",
         "Atmosphere", "glowstone_dust", "SkyVisuals", "clock", "ChinaHat", "leather_helmet", "ViewModel", "stick", "SlowSwing", "cobweb",
         "InvSee", "ender_chest", "Item Glow", "glow_berries", "Fog", "white_wool", "GhostSkin", "phantom_membrane", "GUITheme", "painting",
         "CustomCrosshair", "target", "SpawnerESP", "spawner", "ChunkESP", "map", "BlockESP", "diamond_ore", "Light ESP", "torch",
         "Ancient Depri", "ancient_debris", "OreESP", "emerald_ore", "StructureESP", "mossy_cobblestone", "Waypoints", "lodestone",
         "FakeBases", "oak_door", "SeedCracker", "wheat_seeds", "BaseFinder", "compass", "AutoRTP", "ender_pearl", "AutoReconnect", "repeater",
         "AutoTPA", "ender_pearl", "AutoText", "writable_book", "SpawnerProtect", "iron_door", "StaffWatch", "bell",
         "AntiVanishHints", "glass", "AntiCheatMonitor", "observer", "AutoClicker", "lever", "MacroManager", "command_block",
         "Watermark", "name_tag", "Coordinates", "compass", "ModuleList", "book", "Minimap", "filled_map", "ScannerStatus", "observer",
         "CombatStatus", "iron_sword", "AutoPvP SMP Fighter", "iron_axe", "ArmorHUD", "diamond_chestplate", "CooldownHUD", "clock",
         "LowHealthWarning", "golden_apple", "Notifications", "bell", "WaypointList", "lodestone", "Debug", "comparator",
         "FPS", "redstone", "Ping", "repeater", "Clock", "clock", "Direction", "compass", "Biome", "oak_sapling"
      };
      for (int i = 0; i < pairs.length; i += 2) ICONS.put(pairs[i], pairs[i + 1]);
   }

   // ---------------------------------------------------------------- Schrift

   private static class_2583 fontStyle(String font) {
      String id = switch (font) {
         case "Pixel" -> "pixel";
         case "Block" -> "block";
         case "Rund" -> "rund";
         case "Klar" -> "klar";
         case "Technik" -> "technik";
         default -> null;
      };
      return id == null ? class_2583.field_24360
         : class_2583.field_24360.method_27704(new class_11719.class_11721(class_2960.method_60655("nightfall", id)));
   }

   public static class_2561 text(String value, String font) {
      return class_2561.method_43470(value).method_10862(fontStyle(font));
   }

   public static int width(String value, String font) {
      return class_310.method_1551().field_1772.method_27525(text(value, font));
   }
}
