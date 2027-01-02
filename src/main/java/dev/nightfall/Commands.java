package dev.nightfall;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.nightfall.config.Config;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.ListSetting;
import dev.nightfall.modules.AutoText;
import dev.nightfall.modules.AutoTpa;
import dev.nightfall.modules.BaseFinder;
import dev.nightfall.modules.FriendManager;
import dev.nightfall.modules.StaffWatch;
import dev.nightfall.scanner.Waypoint;
import dev.nightfall.scanner.WaypointManager;
import dev.nightfall.util.Lang;
import dev.nightfall.util.Storage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.class_2561;
import net.minecraft.class_310;

public final class Commands {
   private Commands() {
   }

   private static int say(CommandContext<FabricClientCommandSource> c, String s) {
      ((FabricClientCommandSource)c.getSource()).sendFeedback(class_2561.method_43470("[Nightfall] " + s));
      return 1;
   }

   private static String str(CommandContext<FabricClientCommandSource> c, String n) {
      return StringArgumentType.getString(c, n);
   }

   public static void register(CommandDispatcher<FabricClientCommandSource> d) {
      LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommandManager.literal("nf");
      root.then(
         ((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommandManager.literal("wp")
                  .then(
                     ClientCommandManager.literal("add")
                        .then(
                           ((RequiredArgumentBuilder)ClientCommandManager.argument("name", StringArgumentType.word())
                                 .executes(c -> addWp(c, str(c, "name"), "Default")))
                              .then(
                                 ClientCommandManager.argument("category", StringArgumentType.word())
                                    .executes(c -> addWp(c, str(c, "name"), str(c, "category")))
                              )
                        )
                  ))
               .then(
                  ClientCommandManager.literal("del")
                     .then(
                        ClientCommandManager.argument("name", StringArgumentType.word())
                           .executes(c -> say(c, WaypointManager.remove(str(c, "name")) ? Lang.t("Waypoint geloescht") : Lang.t("Nicht gefunden")))
                     )
               ))
            .then(
               ClientCommandManager.literal("list")
                  .executes(
                     c -> {
                        String dim = Storage.dim();
                        int n = 0;

                        for (Waypoint w : WaypointManager.all()) {
                           say(
                              c,
                              "["
                                 + w.category
                                 + "] "
                                 + w.name
                                 + " "
                                 + w.x
                                 + " "
                                 + w.y
                                 + " "
                                 + w.z
                                 + " ("
                                 + w.dim
                                 + ")"
                                 + (w.dim.equals(dim) ? "" : Lang.t(" - andere Dimension"))
                           );
                           n++;
                        }

                        return say(c, n + Lang.t(" Waypoints"));
                     }
                  )
            )
      );
      AutoTpa tpa = ModuleManager.get(AutoTpa.class);
      root.then(
         ((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommandManager.literal("tpa").then(listCmd("wl", tpa.whitelist, "Whitelist")))
               .then(listCmd("bl", tpa.blacklist, "Blacklist")))
            .then(ClientCommandManager.literal("list").executes(c -> {
               say(c, Lang.t("Whitelist: ") + String.join(", ", tpa.whitelist.get()));
               return say(c, Lang.t("Blacklist: ") + String.join(", ", tpa.blacklist.get()));
            }))
      );
      root.then(
         ((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommandManager.literal("friend")
                  .then(ClientCommandManager.literal("add").then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(c -> {
                     String name = str(c, "name");
                     boolean added = ModuleManager.get(FriendManager.class).addFriend(name);
                     Config.save();
                     return say(c, added ? Lang.t("Freund hinzugefuegt: ") + name : Lang.t("Ungueltiger Name oder bereits vorhanden"));
                  }))))
               .then(ClientCommandManager.literal("del").then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(c -> {
                  String name = str(c, "name");
                  boolean removed = ModuleManager.get(FriendManager.class).removeFriend(name);
                  Config.save();
                  return say(c, removed ? Lang.t("Freund entfernt: ") + name : Lang.t("Freund nicht gefunden"));
               }))))
            .then(ClientCommandManager.literal("list").executes(c -> {
               Set<String> friends = ModuleManager.get(FriendManager.class).friends.get();

               for (String name : friends) {
                  say(c, "• " + name);
               }

               return say(c, friends.size() + Lang.t(" Freund(e)"));
            }))
      );
      AutoText autoText = ModuleManager.get(AutoText.class);
      root.then(
         ((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommandManager.literal("autotext")
                  .then(
                     ClientCommandManager.literal("add")
                        .then(
                           ClientCommandManager.argument("message", StringArgumentType.greedyString())
                              .executes(
                                 c -> {
                                    String msg = str(c, "message");
                                    return say(
                                       c,
                                       autoText.addMessage(msg)
                                          ? Lang.t("AutoText-Nachricht hinzugefuegt (") + autoText.messageList().size() + ")"
                                          : Lang.t("Ungueltige oder bereits vorhandene Nachricht (max. 256 Zeichen)")
                                    );
                                 }
                              )
                        )
                  ))
               .then(ClientCommandManager.literal("del").then(ClientCommandManager.argument("message", StringArgumentType.greedyString()).executes(c -> {
                  String msg = str(c, "message");
                  return say(c, autoText.removeMessage(msg) ? Lang.t("AutoText-Nachricht entfernt") : Lang.t("Nachricht nicht gefunden"));
               }))))
            .then(ClientCommandManager.literal("list").executes(c -> {
               List<String> lines = autoText.messageList();

               for (int i = 0; i < lines.size(); i++) {
                  say(c, i + 1 + ". " + lines.get(i));
               }

               return say(c, lines.size() + Lang.t(" Nachricht(en); Intervall in der ClickGUI einstellen (mind. 5 Sekunden)"));
            }))
      );
      root.then(
         ((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommandManager.literal("profile")
                  .then(
                     ClientCommandManager.literal("save")
                        .then(
                           ClientCommandManager.argument("name", StringArgumentType.word())
                              .executes(c -> say(c, Config.saveProfile(str(c, "name")) ? Lang.t("Profil gespeichert") : Lang.t("Fehler beim Speichern")))
                        )
                  ))
               .then(
                  ClientCommandManager.literal("load")
                     .then(
                        ClientCommandManager.argument("name", StringArgumentType.word())
                           .executes(c -> say(c, Config.loadProfile(str(c, "name")) ? Lang.t("Profil geladen") : Lang.t("Profil nicht gefunden")))
                     )
               ))
            .then(
               ClientCommandManager.literal("list")
                  .executes(
                     c -> {
                        Path dir = Storage.dir().resolve("profiles");

                        try {
                           Files.createDirectories(dir);

                           int var9;
                           try (Stream<Path> stream = Files.list(dir)) {
                              List<String> names = stream.filter(x$0 -> Files.isRegularFile(x$0))
                                 .map(path -> path.getFileName().toString())
                                 .filter(namex -> namex.endsWith(".json"))
                                 .sorted()
                                 .toList();

                              for (String name : names) {
                                 say(c, name.substring(0, name.length() - 5));
                              }

                              var9 = say(c, names.size() + Lang.t(" Profil(e)"));
                           }

                           return var9;
                        } catch (IOException var8) {
                           return say(c, Lang.t("Profilordner konnte nicht gelesen werden"));
                        }
                     }
                  )
            )
      );
      StaffWatch staff = ModuleManager.get(StaffWatch.class);
      root.then(
         ((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommandManager.literal("staff")
                  .then(
                     ClientCommandManager.literal("add")
                        .then(
                           ClientCommandManager.argument("name", StringArgumentType.word())
                              .executes(c -> {
                                 String name = str(c, "name");
                                 boolean added = staff.staffNames.add(name);
                                 if (added) {
                                    Config.save();
                                 }
                                 return say(c, added ? Lang.t("StaffWatch-Name hinzugefügt und gespeichert") : Lang.t("Name bereits eingetragen"));
                              })
                        )
                  ))
               .then(
                  ClientCommandManager.literal("del")
                     .then(
                        ClientCommandManager.argument("name", StringArgumentType.word())
                           .executes(c -> {
                              String name = str(c, "name");
                              boolean removed = staff.staffNames.remove(name);
                              if (removed) {
                                 Config.save();
                              }
                              return say(c, removed ? Lang.t("StaffWatch-Name entfernt und gespeichert") : Lang.t("Name nicht gefunden"));
                           })
                     )
               ))
            .then(ClientCommandManager.literal("list").executes(c -> say(c, Lang.t("Beobachtete Namen: ") + String.join(", ", staff.staffNames.get()))))
      );
      root.then(ClientCommandManager.literal("keysounds").then(ClientCommandManager.argument("state", StringArgumentType.word()).executes(c -> {
         String state = str(c, "state");
         if (!state.equalsIgnoreCase("on") && !state.equalsIgnoreCase("off")) {
            return say(c, Lang.t("Verwendung: /nf keysounds on|off"));
         } else {
            Config.keySounds = state.equalsIgnoreCase("on");
            Config.save();
            return say(c, Lang.t("Tastatur-Klicksounds: ") + (Config.keySounds ? Lang.t("AN") : Lang.t("AUS")));
         }
      })));
      BaseFinder finder = ModuleManager.get(BaseFinder.class);
      root.then(
         ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommandManager.literal("scan")
                     .then(ClientCommandManager.literal("pause").executes(c -> {
                        finder.setPaused(true);
                        return say(c, Lang.t("BaseFinder pausiert. Bereits gesammelte Ergebnisse bleiben erhalten."));
                     })))
                  .then(ClientCommandManager.literal("resume").executes(c -> {
                     finder.setPaused(false);
                     return say(c, Lang.t("BaseFinder fortgesetzt."));
                  })))
               .then(
                  ClientCommandManager.literal("status")
                     .executes(
                        c -> say(
                           c,
                           "BaseFinder "
                              + (finder.isEnabled() ? Lang.t("AN") : Lang.t("AUS"))
                              + (finder.isPaused() ? Lang.t(" (PAUSIERT)") : "")
                              + Lang.t(" | Queue ")
                              + finder.queueSize()
                              + Lang.t(" | gescannt ")
                              + finder.scannedSinceRefill()
                              + "/"
                              + finder.candidatesLastRefill()
                              + Lang.t(" | Ergebnisse ")
                              + finder.resultCount()
                              + Lang.t(" | letztes Budget ")
                              + String.format(Locale.ROOT, "%.2f ms", finder.lastScanMs())
                        )
                     )
               ))
            .then(((LiteralArgumentBuilder)ClientCommandManager.literal("fakes").executes(c -> say((CommandContext<FabricClientCommandSource>)c, Lang.t("Fake-Basen: ") + finder.fakes().fakeLayouts()
               + Lang.t(" Baupläne in ") + finder.fakes().fakeChunks() + Lang.t(" Chunks")))).then(ClientCommandManager.literal("clear").executes(c -> {
               finder.fakes().forget();
               return say(c, Lang.t("Gelernte Fake-Basen vergessen"));
            })))
            .then(ClientCommandManager.literal("clear").executes(c -> {
               finder.clearMarks();
               return say(c, Lang.t("Markierungen dieses Servers/Dimension geloescht"));
            }))
      );
      d.register(root);
   }

   private static LiteralArgumentBuilder<FabricClientCommandSource> listCmd(String lit, ListSetting list, String label) {
      return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)ClientCommandManager.literal(lit)
            .then(
               ClientCommandManager.literal("add")
                  .then(
                     ClientCommandManager.argument("name", StringArgumentType.word())
                        .executes(c -> say(c, list.add(str(c, "name")) ? label + Lang.t(": hinzugefuegt") : Lang.t("Schon vorhanden")))
                  )
            ))
         .then(
            ClientCommandManager.literal("del")
               .then(
                  ClientCommandManager.argument("name", StringArgumentType.word())
                     .executes(c -> say(c, list.remove(str(c, "name")) ? label + Lang.t(": entfernt") : Lang.t("Nicht vorhanden")))
               )
         );
   }

   private static int addWp(CommandContext<FabricClientCommandSource> c, String name, String cat) {
      class_310 mc = class_310.method_1551();
      if (mc.field_1724 == null) {
         return 0;
      } else {
         WaypointManager.add(name, cat, mc.field_1724.method_31477(), mc.field_1724.method_31478(), mc.field_1724.method_31479());
         return say(c, Lang.t("Waypoint '") + name + Lang.t("' gesetzt"));
      }
   }
}
