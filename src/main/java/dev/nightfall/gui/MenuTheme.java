package dev.nightfall.gui;

import dev.nightfall.module.Module;
import java.util.HashMap;
import java.util.List;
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

/**
 * Aussehen des Menues: ein Design und alles, was der Spieler daran geaendert hat. Jede Flaeche kann aus jedem Block sein und
 * jedes Symbol jedes Item. Texturen kommen direkt aus dem installierten Minecraft.
 */
public final class MenuTheme {
   /** Ein fertiges Design. Diese Farben gelten, solange keine eigenen Bloecke gewaehlt sind. */
   private record Design(String name, String back, int backTint, String frame, int frameTint, String logo, int line, int ink, int dim, int high,
         int window, int side, int field, int accent, int tile, int tileInk, int tileOn, int tileOnInk, int hudPanel, int hudText) {
   }

   private static final List<Design> DESIGNS = List.of(
      new Design("Steampunk", "bricks", 0xFF6B5348, "cut_copper", 0xFFFFFFFF, "copper_ingot",
         0x1A100B, 0xF6E7CB, 0xCDB595, 0xFFC24D, 0x2A1C14, 0x352419, 0x1D120C, 0xD9804F, 0x3A291E, 0xCDB595, 0x6B3D28, 0xFFF3DC, 0x2A1C14, 0xF6E7CB),
      new Design("Nether", "nether_bricks", 0xFFB0A0A0, "gold_block", 0xFFFFFFFF, "blaze_powder",
         0x140607, 0xFBE9DC, 0xD3B3A8, 0xFFC23D, 0x1C1214, 0x271A1D, 0x120A0B, 0xF08A1D, 0x2F2124, 0xD3B3A8, 0x6E1F1A, 0xFFF1E3, 0x1C1214, 0xFBE9DC),
      new Design("Deep Dark", "deepslate_tiles", 0xFF5A7A84, "deepslate_bricks", 0xFF6FD3E0, "echo_shard",
         0x030709, 0xDDF1F3, 0x93B4BA, 0x35DCE8, 0x0B161B, 0x101F26, 0x060D11, 0x1C7F8C, 0x14262E, 0x9DB9BE, 0x0E4550, 0xFFFFFF, 0x0B161B, 0xDDF1F3),
      new Design("Das End", "end_stone", 0xFFFFFFFF, "purpur_block", 0xFFFFFFFF, "ender_eye",
         0x24162F, 0x241833, 0x574A68, 0x6B2FA0, 0xECEAC6, 0xDFDCAE, 0xC6C292, 0x6B2FA0, 0xDAD7A8, 0x4A4530, 0xD3B2E6, 0x1D0F2C, 0x1B1226, 0xF1E9FA),
      new Design("Eigenes", "stone_bricks", 0xFF707074, "spruce_planks", 0xFFFFFFFF, "grass_block",
         0x0C0C0D, 0xF3F3F1, 0xB7B7BC, 0xFFD968, 0x202023, 0x29292D, 0x141416, 0x58B368, 0x303036, 0xC9C9CE, 0x2F4F38, 0xF2FFF4, 0x1A1A1D, 0xF3F3F1));

   /** Die Flaechen, die man selbst belegen kann. light: so hell ist ein neu gewaehlter Block dort am Anfang. */
   public enum Part {
      BACK("back", 70), FRAME("frame", 100), WINDOW("window", 40), SIDE("side", 32), TILE("tile", 60), TILE_ON("tileOn", 100), FIELD("field", 28);

      public final String key;
      public final int light;

      Part(String key, int light) {
         this.key = key;
         this.light = light;
      }
   }

   /** Auswahl fuer eine Flaeche: Block, Helligkeit in Prozent, Oberseite statt Vorderseite. */
   public record Choice(String block, int light, boolean top) {
      static Choice parse(String text) {
         if (text == null) return null;
         String[] part = text.split(";");
         try {
            return new Choice(part[0], part.length > 1 ? Math.max(10, Math.min(100, Integer.parseInt(part[1]))) : 100, part.length > 2 && part[2].equals("top"));
         } catch (NumberFormatException broken) {
            return new Choice(part[0], 100, false);
         }
      }

      public String text() {
         return this.block + ";" + this.light + (this.top ? ";top" : "");
      }
   }

   /** Farbe, dazu vielleicht ein Block, und die Schriftfarben, die man darauf gut liest. */
   public record Surface(int color, BlockTexture block, int tint, int ink, int dim) {
      /** So sieht die Flaeche im Durchschnitt aus. */
      int solid() {
         if (this.block == null) return this.color;
         int seen = 0xFF000000 | BlockTexture.multiply(this.block.average(), this.tint);
         return this.block.seeThrough() ? Ui.mix(seen, this.color, 0.5F) : seen;
      }
   }

   private final Design design;
   private final Map<String, String> changes;
   private final int accent;
   private final boolean ownBack;
   public final Surface back, frame, window, side, tile, tileOn, field;
   public final int line;

   private MenuTheme(Design design, Map<String, String> changes, int accent) {
      this.design = design;
      this.changes = new HashMap<>(changes);
      this.accent = 0xFF000000 | (accent < 0 ? design.accent : accent);
      this.line = 0xFF000000 | design.line;
      this.ownBack = this.choice(Part.BACK) != null;
      this.back = this.surface(Part.BACK, design.line, design.ink, design.dim, design.back, design.backTint);
      this.frame = this.surface(Part.FRAME, design.side, design.ink, design.dim, design.frame, design.frameTint);
      this.window = this.surface(Part.WINDOW, design.window, design.ink, design.dim, null, 0);
      this.side = this.surface(Part.SIDE, design.side, design.ink, design.dim, null, 0);
      this.tile = this.surface(Part.TILE, design.tile, design.tileInk, design.tileInk, null, 0);
      this.tileOn = this.surface(Part.TILE_ON, design.tileOn, design.tileOnInk, design.tileOnInk, null, 0);
      this.field = this.surface(Part.FIELD, design.field, design.ink, design.dim, null, 0);
   }

   /** accent -1: die Farbe des Designs. */
   public static MenuTheme build(String design, Map<String, String> changes, int accent) {
      return new MenuTheme(find(design), changes, accent);
   }

   private static Design find(String name) {
      for (Design design : DESIGNS) if (design.name.equals(name)) return design;
      return DESIGNS.get(0);
   }

   public static String[] names() {
      return DESIGNS.stream().map(Design::name).toArray(String[]::new);
   }

   /** Farben fuer die Anzeigen im Spiel: Schrift, Grund und Akzent. */
   public static int[] hud(String design) {
      Design d = find(design);
      return new int[]{d.hudText, d.hudPanel, d.accent};
   }

   public String name() {
      return this.design.name;
   }

   public int accent() {
      return this.accent;
   }

   public Choice choice(Part part) {
      return Choice.parse(this.changes.get(this.design.name + "/" + part.key));
   }

   /** Block, der hier gerade zu sehen ist. Leer: nur eine Farbe. */
   public String blockOf(Part part) {
      Choice own = this.choice(part);
      return own != null ? own.block : part == Part.BACK ? this.design.back : part == Part.FRAME ? this.design.frame : "";
   }

   public Surface surface(Part part) {
      return switch (part) {
         case BACK -> this.back;
         case FRAME -> this.frame;
         case WINDOW -> this.window;
         case SIDE -> this.side;
         case TILE -> this.tile;
         case TILE_ON -> this.tileOn;
         case FIELD -> this.field;
      };
   }

   private Surface surface(Part part, int color, int ink, int dim, String block, int tint) {
      Choice own = this.choice(part);
      BlockTexture texture = BlockTexture.of(own != null ? own.block : block, own != null && own.top);
      if (own != null) tint = 0xFF000000 | own.light * 255 / 100 * 0x010101;
      if (own == null || texture == null) return new Surface(0xFF000000 | color, texture, tint, 0xFF000000 | ink, 0xFF000000 | dim);
      // Auf einem eigenen Block richtet sich die Schrift nach seiner Helligkeit.
      int seen = new Surface(0xFF000000 | color, texture, tint, 0, 0).solid();
      int text = Ui.light(seen) > 0.5 ? 0xFF160F0A : 0xFFFFF8EA;
      // Auf unruhigen Bloecken bekommt die Schrift einen Rand, sonst liest man sie nicht.
      boolean busy = texture.seeThrough() || texture.contrast() * own.light / 100.0 > 0.07;
      int soft = Ui.mix(text, seen, busy ? 0.1F : 0.28F);
      return new Surface(0xFF000000 | color, texture, tint, busy ? Ui.edged(text) : text, busy ? Ui.edged(soft) : soft);
   }

   /** Farbe fuer Werte und Markierungen, die auf dieser Flaeche auffaellt. */
   public int high(Surface on) {
      int high = 0xFF000000 | this.design.high;
      return Math.abs(Ui.light(high) - Ui.light(on.solid())) < 0.28 ? on.ink : Ui.isEdged(on.ink) ? Ui.edged(high) : high;
   }

   // ---------------------------------------------------------------- Hintergrund und Rahmen

   /** decor: Zahnraeder, Lava oder Sterne des Designs. moving: sie bewegen sich. */
   public void drawBackground(class_332 ctx, int width, int height, boolean decor, boolean moving) {
      if (this.design.name.equals("Das End") && !this.ownBack && decor) {
         ctx.method_25294(0, 0, width, height, 0xFF150E20);
         for (int i = 0; i < 70; i++) {
            int x = Math.floorMod(i * 7919 + 131, Math.max(1, width));
            int y = Math.floorMod(i * 5407 + 77, Math.max(1, height));
            ctx.method_25294(x, y, x + 2, y + 2, i % 3 == 0 ? 0xFF5B4778 : 0xFF3B2C52);
         }
         int ground = height / 5;
         this.back.block().tile(ctx, 0, height - ground, width, ground, 0, height - ground, 32, this.back.tint());
         return;
      }
      ctx.method_25294(0, 0, width, height, this.back.color());
      if (this.back.block() != null) this.back.block().tile(ctx, 0, 0, width, height, 0, 0, 32, this.back.tint());
      if (!decor || this.ownBack) return;
      if (this.design.name.equals("Nether")) {
         for (int x = 0; x < width; x += 16) {
            int top = height - 18 - Math.floorMod(x / 16 * 37, 3) * 2;
            ctx.method_25294(x, top, x + 16, height, 0xFFF08A1D);
            ctx.method_25294(x, top + 9, x + 16, height, 0xFFFFC23D);
         }
      } else if (this.design.name.equals("Steampunk")) {
         gear(ctx, "gear_copper", 0.0F, height * 0.85F, 128, moving ? 1.0F : 0.0F);
         gear(ctx, "gear_patina", width, 0.0F, 128, moving ? -1.0F : 0.0F);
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

   /** Rahmen aus Bloecken mit runden Ecken. */
   public void drawFrame(class_332 ctx, int x, int y, int w, int h, int rim, int radius) {
      BlockTexture block = this.frame.block();
      int r = Math.max(rim, radius), tint = this.frame.tint();
      if (block == null) return;
      if (block.seeThrough()) Ui.box(ctx, x, y, w, h, radius, this.frame.color());
      block.tile(ctx, x + r, y, w - r * 2, rim, x, y, 16, tint);
      block.tile(ctx, x + r, y + h - rim, w - r * 2, rim, x, y, 16, tint);
      block.tile(ctx, x, y + r, rim, h - r * 2, x, y, 16, tint);
      block.tile(ctx, x + w - rim, y + r, rim, h - r * 2, x, y, 16, tint);
      for (int row = 0; row < r; row++) {
         int inset = 0;
         if (row < radius) {
            double dy = radius - row - 0.5;
            inset = (int)Math.round(radius - Math.sqrt(Math.max(0.0, radius * radius - dy * dy)));
         }
         int part = r - inset;
         if (part <= 0) continue;
         int bottom = y + h - 1 - row;
         block.tile(ctx, x + inset, y + row, part, 1, x, y, 16, tint);
         block.tile(ctx, x + w - r, y + row, part, 1, x, y, 16, tint);
         block.tile(ctx, x + inset, bottom, part, 1, x, y, 16, tint);
         block.tile(ctx, x + w - r, bottom, part, 1, x, y, 16, tint);
      }
   }

   // ---------------------------------------------------------------- Items

   private static final Map<String, String> ICONS = new HashMap<>();
   private static final Map<String, class_1799> STACKS = new HashMap<>();

   private static class_1799 stack(String itemId) {
      return STACKS.computeIfAbsent(itemId, id -> {
         class_2960 key = class_2960.method_12829(id.indexOf(':') < 0 ? "minecraft:" + id : id);
         class_1792 item = key == null ? null : (class_1792)class_7923.field_41178.method_63535(key);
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

   private String icon(String key, String usual) {
      String own = this.changes.get(key);
      return own == null ? usual : own;
   }

   public String logo() {
      return this.icon(this.design.name + "/logo", this.design.logo);
   }

   public String tabIcon(String tab) {
      return this.icon(this.design.name + "/tab/" + tab, switch (tab) {
         case "Combat" -> "diamond_sword";
         case "Movement" -> "diamond_boots";
         case "Visuals" -> "spyglass";
         case "Player" -> "name_tag";
         case "World" -> "grass_block";
         case "Misc" -> "chest";
         case "HUD" -> "filled_map";
         default -> "redstone";
      });
   }

   public String moduleIcon(Module module) {
      return this.icon("module/" + module.getName(), ICONS.getOrDefault(module.getName(), switch (module.getCategory()) {
         case COMBAT -> "iron_sword";
         case MOVEMENT -> "feather";
         case VISUALS -> "ender_eye";
         case PLAYER -> "name_tag";
         case WORLD, BASEFINDER -> "compass";
         case HUD -> "filled_map";
         default -> "paper";
      }));
   }

   static {
      String[] pairs = {
         "Safe Mode", "barrier", "Anti Knockback", "netherite_chestplate", "Calm Camera", "spyglass", "Trigger Bot", "bow",
         "Knockback Direction", "wind_charge", "Double Tap", "end_crystal", "Triple Tap", "respawn_anchor", "Friends", "name_tag",
         "Auto PvP", "netherite_sword", "Obsidian Box", "obsidian", "Auto Shield", "shield", "Shield Breaker", "iron_axe", "Crystal Aura", "end_crystal",
         "Auto Anchor", "respawn_anchor", "Mace Assist", "mace", "Fast Mine", "golden_pickaxe", "Elytra Web", "cobweb", "Cluster ESP", "amethyst_cluster",
         "Silent Aim", "ender_eye", "Hitboxes", "target", "Ghost Hand", "ender_chest", "Auto Totem", "totem_of_undying", "Fly", "feather",
         "Elytra Fly", "elytra", "Boat Fly", "oak_boat", "Speed", "sugar", "Long Jump", "rabbit_foot", "Freecam", "ender_eye", "No Fall", "hay_block",
         "Free Look", "spyglass", "Privacy Mode", "carved_pumpkin", "Player ESP", "player_head", "Logout Spots", "red_bed", "Entity ESP", "armor_stand",
         "Entity ESP 2D", "item_frame", "Item ESP", "diamond", "Drop Glow", "glow_ink_sac", "Spotify Lyrics", "jukebox", "World Lyrics", "music_disc_cat",
         "Storage ESP", "chest", "Hugo Storage ESP", "deepslate", "Particle Trail", "enchanted_book", "Motion Trail", "firework_rocket",
         "Hit Particles", "nether_star", "Kill Effect", "diamond_sword", "Jump Circles", "slime_ball", "Movement Particles", "soul_torch",
         "Player Aura", "blaze_powder", "Atmosphere", "glowstone_dust", "Custom Sky", "clock", "China Hat", "leather_helmet", "View Model", "stick",
         "Slow Swing", "cobweb", "Inventory Viewer", "ender_chest", "Item Glow", "glow_berries", "Fog", "white_wool", "Ghost Skin", "phantom_membrane",
         "Menu Design", "painting", "Custom Crosshair", "target", "Spawner ESP", "spawner", "Chunk ESP", "map", "Block ESP", "diamond_ore",
         "Light ESP", "torch", "Ancient Debris ESP", "ancient_debris", "Ore ESP", "emerald_ore", "Structure ESP", "mossy_cobblestone",
         "Waypoints", "lodestone", "Fake Bases", "oak_door", "Seed Cracker", "wheat_seeds", "Base Finder", "compass", "Auto RTP", "ender_pearl",
         "Auto Reconnect", "repeater", "Auto TPA", "ender_pearl", "Auto Text", "writable_book", "Spawner Protect", "iron_door", "Staff Watch", "bell",
         "Vanish Detector", "glass", "Anticheat Monitor", "observer", "Auto Clicker", "lever", "Macros", "command_block", "Watermark", "name_tag",
         "Coordinates", "compass", "Module List", "book", "Minimap", "filled_map", "Scanner Status", "observer", "Combat Status", "iron_sword",
         "Axe Warning", "iron_axe", "Armor HUD", "diamond_chestplate", "Cooldown HUD", "clock", "Low Health Warning", "golden_apple", "Notifications", "bell",
         "Waypoint List", "lodestone", "Debug Info", "comparator", "FPS", "redstone", "Ping", "repeater", "Clock", "clock", "Direction", "compass",
         "Biome", "oak_sapling"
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
