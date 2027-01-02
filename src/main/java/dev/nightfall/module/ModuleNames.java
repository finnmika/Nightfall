package dev.nightfall.module;

import java.util.HashMap;
import java.util.Map;

/** Frueher hiessen viele Module anders. Damit Tasten, An/Aus und Positionen erhalten bleiben, kennt der Client die alten Namen noch. */
public final class ModuleNames {
   private static final Map<String, String> RENAMED = new HashMap<>();
   private static final Map<String, String> FORMER = new HashMap<>();

   static {
      String[] pairs = {
         "TriggerBot", "Trigger Bot", "FriendManager", "Friends", "AutoPvP", "Auto PvP", "ObsidianBox", "Obsidian Box", "ElyWeb", "Elytra Web",
         "AutoShield", "Auto Shield", "ShieldBreaker", "Shield Breaker", "CrystalAura", "Crystal Aura", "D-Tap", "Double Tap",
         "Triple-Tap", "Triple Tap", "AutoAnchor", "Auto Anchor", "MaceAssist", "Mace Assist", "KnockDisplacement", "Knockback Direction",
         "AntiKnockback", "Anti Knockback", "Hitbox", "Hitboxes", "GhostHand", "Ghost Hand", "AutoTotem", "Auto Totem", "ElytraFly", "Elytra Fly",
         "BoatFly", "Boat Fly", "LongJump", "Long Jump", "NoFall", "No Fall", "FreeLook", "Free Look", "Privat", "Privacy Mode",
         "PlayerESP", "Player ESP", "LogoutSpots", "Logout Spots", "EntityESP", "Entity ESP", "EntityESP 2D", "Entity ESP 2D", "ItemESP", "Item ESP",
         "DropGlow", "Drop Glow", "SpotifyLyricsHUD", "Spotify Lyrics", "WorldLyrics", "World Lyrics", "StorageESP", "Storage ESP",
         "ClusterESP", "Cluster ESP", "HugoSMP Storage ESP", "Hugo Storage ESP", "ParticleTrail", "Particle Trail", "Trail", "Motion Trail",
         "HitParticles", "Hit Particles", "KillEffect", "Kill Effect", "JumpCircles", "Jump Circles", "MovementParticles", "Movement Particles",
         "PlayerAura", "Player Aura", "SkyVisuals", "Custom Sky", "ChinaHat", "China Hat", "Ruhige Kamera", "Calm Camera", "ViewModel", "View Model",
         "SlowSwing", "Slow Swing", "InvSee", "Inventory Viewer", "GhostSkin", "Ghost Skin", "GUITheme", "Menu Design",
         "CustomCrosshair", "Custom Crosshair", "SpawnerESP", "Spawner ESP", "ChunkESP", "Chunk ESP", "BlockESP", "Block ESP",
         "Ancient Depri", "Ancient Debris ESP", "OreESP", "Ore ESP", "StructureESP", "Structure ESP", "FakeBases", "Fake Bases",
         "SeedCracker", "Seed Cracker", "BaseFinder", "Base Finder", "FastMine", "Fast Mine", "AutoRTP", "Auto RTP", "AutoReconnect", "Auto Reconnect",
         "AutoTPA", "Auto TPA", "AutoText", "Auto Text", "SpawnerProtect", "Spawner Protect", "StaffWatch", "Staff Watch",
         "AntiVanishHints", "Vanish Detector", "AntiCheatMonitor", "Anticheat Monitor", "AutoClicker", "Auto Clicker", "MacroManager", "Macros",
         "ModuleList", "Module List", "ScannerStatus", "Scanner Status", "CombatStatus", "Combat Status", "AutoPvP SMP Fighter", "Axe Warning",
         "ArmorHUD", "Armor HUD", "CooldownHUD", "Cooldown HUD", "LowHealthWarning", "Low Health Warning", "WaypointList", "Waypoint List",
         "Debug", "Debug Info"
      };
      for (int i = 0; i < pairs.length; i += 2) {
         RENAMED.put(pairs[i], pairs[i + 1]);
         FORMER.put(pairs[i + 1], pairs[i]);
      }
   }

   private ModuleNames() {
   }

   /** Heutiger Name zu einem gespeicherten Namen. */
   public static String current(String saved) {
      return RENAMED.getOrDefault(saved, saved);
   }

   /** Frueherer Name, leer, wenn es keinen anderen gab. So findet die Suche das Modul auch unter dem alten Namen. */
   public static String former(String name) {
      return FORMER.getOrDefault(name, "");
   }
}
