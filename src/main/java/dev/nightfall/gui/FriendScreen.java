package dev.nightfall.gui;

import dev.nightfall.config.Config;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.modules.FriendManager;
import dev.nightfall.util.Lang;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_310;
import net.minecraft.class_437;
import net.minecraft.class_640;
import net.minecraft.class_7532;

/** Freunde verwalten: links alle Freunde, rechts die Spieler auf dem Server, oben suchen oder einen Namen eintippen. */
public final class FriendScreen extends ThemedScreen {
   private static final int LEFT = 40;
   private static final int TOP = 18;
   private static final int WIDTH = 480;
   private static final int HEIGHT = 279;
   private static final int LIST_Y = TOP + 78;
   private static final int LIST_H = 154;
   private static final int ROW = 22;
   private final FriendManager manager = ModuleManager.get(FriendManager.class);
   private String input = "";
   private long confirmUntil;
   /** Zuletzt entfernte Namen, fuer "Rueckgaengig". */
   private final Set<String> removed = new TreeSet<>();
   private int friendScroll;
   private int playerScroll;

   public FriendScreen(class_437 parent) {
      super("Friends", parent);
   }

   // ---------------------------------------------------------------- Daten

   private Map<String, class_640> online() {
      Map<String, class_640> players = new TreeMap<>();
      var network = class_310.method_1551().method_1562();
      if (network == null) return players;
      for (class_640 entry : network.method_45732()) {
         if (entry == null || entry.method_2966() == null || entry.method_2966().name() == null) continue;
         players.put(entry.method_2966().name().toLowerCase(Locale.ROOT), entry);
      }
      return players;
   }

   private boolean matches(String name) {
      return this.input.isEmpty() || name.contains(this.input.toLowerCase(Locale.ROOT));
   }

   private void add(String name) {
      if (name.isEmpty()) return;
      if (this.manager.isFriend(name)) {
         this.say(name + Lang.t(" ist schon dein Freund", " is already your friend"));
      } else if (this.manager.addFriend(name)) {
         Config.save();
         this.say(name + Lang.t(" hinzugefügt", " added"));
         this.input = "";
      } else {
         this.say(Lang.t("Ein Name hat 3 bis 16 Zeichen: Buchstaben, Zahlen und _", "A name has 3 to 16 characters: letters, numbers and _"));
      }
   }

   private void remove(Collection<String> names) {
      this.removed.clear();
      for (String name : List.copyOf(names)) if (this.manager.removeFriend(name)) this.removed.add(name);
      Config.save();
      this.confirmUntil = 0L;
      this.say(this.removed.size() == 1 ? this.removed.iterator().next() + Lang.t(" entfernt", " removed") : this.removed.size() + Lang.t(" Freunde entfernt", " friends removed"));
   }

   private void undo() {
      for (String name : this.removed) this.manager.addFriend(name);
      this.say(this.removed.size() == 1 ? Lang.t("Wieder hinzugefügt", "Added again") : this.removed.size() + Lang.t(" Freunde wieder da", " friends are back"));
      this.removed.clear();
      Config.save();
   }

   // --------------------------------------------------------------- Eingabe

   @Override
   public boolean method_25401(double x, double y, double horizontal, double vertical) {
      int step = (int)Math.round(vertical * ROW);
      if (this.canvasX(x) < LEFT + WIDTH / 2) this.friendScroll -= step;
      else this.playerScroll -= step;
      return true;
   }

   @Override
   public boolean method_25400(class_11905 typed) {
      for (char c : typed.method_74226().toCharArray()) this.type(c);
      return true;
   }

   private void type(char c) {
      boolean ok = c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_';
      if (ok && this.input.length() < 16) this.input += c;
   }

   @Override
   public boolean method_25404(class_11908 key) {
      int code = key.comp_4795();
      if (code == 256) this.method_25419();
      else if (code == 259) this.input = key.method_74240() || this.input.isEmpty() ? "" : this.input.substring(0, this.input.length() - 1);
      else if (code == 257 || code == 335) this.add(this.input);
      else if (key.method_74243()) for (char c : class_310.method_1551().field_1774.method_1460().toCharArray()) this.type(c);
      return true;
   }

   // -------------------------------------------------------------- Zeichnen

   private void face(class_640 entry, int x, int y) {
      if (entry != null) class_7532.method_52722(this.ctx, entry.method_52810(), x, y, 14);
      else MenuTheme.drawItem(this.ctx, "player_head", x - 1, y - 1, 16);
   }

   @Override
   protected void draw() {
      this.window(LEFT, TOP, WIDTH, HEIGHT);
      Ui.fill(this.ctx, this.look.window, LEFT, TOP, WIDTH, HEIGHT, this.radius);
      Map<String, class_640> online = this.online();
      List<String> friends = new ArrayList<>(this.manager.friends.get());
      int total = friends.size(), here = (int)friends.stream().filter(online::containsKey).count();
      // Wer gerade da ist, steht oben.
      friends.sort((a, b) -> online.containsKey(a) != online.containsKey(b) ? online.containsKey(a) ? -1 : 1 : a.compareTo(b));
      friends.removeIf(name -> !this.matches(name));

      MenuTheme.drawItem(this.ctx, "player_head", LEFT + 10, TOP + 8, 18);
      this.text(Lang.t("Freunde", "Friends"), LEFT + 34, TOP + 17, 200, this.t * 1.4F, this.look.window.ink(), 0);
      String count = total + (total == 1 ? Lang.t(" Freund, ", " friend, ") : Lang.t(" Freunde, ", " friends, ")) + here + " online";
      this.text(count, LEFT + WIDTH - 190, TOP + 17, 180, this.t, this.look.window.dim(), 2);

      // Suchen und hinzufuegen in einem Feld.
      int fieldY = TOP + 34;
      this.field(this.input, Lang.t("Name suchen oder eintippen", "Search or type a name"), true, LEFT + 10, fieldY, WIDTH - 120, 20);
      if (this.strongButton(Lang.t("Hinzufügen", "Add"), LEFT + WIDTH - 104, fieldY, 94, 20)) this.add(this.input);

      int half = (WIDTH - 30) / 2, rightX = LEFT + 20 + half;
      this.text(Lang.t("Deine Freunde", "Your friends"), LEFT + 12, LIST_Y - 8, half, this.t, this.look.window.dim(), 0);
      this.text(Lang.t("Auf dem Server", "On the server"), rightX + 2, LIST_Y - 8, half, this.t, this.look.window.dim(), 0);
      this.drawFriends(friends, online, LEFT + 10, half, total);

      String self = class_310.method_1551().field_1724 == null ? "" : class_310.method_1551().field_1724.method_5477().getString().toLowerCase(Locale.ROOT);
      List<String> others = new ArrayList<>();
      for (String name : online.keySet()) if (!name.equals(self) && !this.manager.isFriend(name) && this.matches(name)) others.add(name);
      this.drawPlayers(others, online, rightX, half);
      this.drawFooter(total);
   }

   private int list(int x, int w, int rows, int scroll) {
      Ui.fill(this.ctx, this.look.side, x, LIST_Y, w, LIST_H, Math.min(6, this.radius));
      int content = rows * ROW + 4, clamped = Math.max(0, Math.min(scroll, content - LIST_H));
      Ui.scrollBar(this.ctx, x + w - 4, LIST_Y + 2, LIST_H - 4, content, clamped, this.look.accent());
      return clamped;
   }

   private void empty(String text, int x, int w) {
      int y = LIST_Y + LIST_H / 2 - 6;
      for (String part : Ui.wrap(text, w - 30, this.t)) {
         this.text(part, x + 15, y, w - 30, this.t, this.look.side.dim(), 1);
         y += Math.round(11.0F * this.t);
      }
   }

   private void drawFriends(List<String> names, Map<String, class_640> online, int x, int w, int total) {
      this.friendScroll = this.list(x, w, names.size(), this.friendScroll);
      if (names.isEmpty()) {
         this.empty(total == 0 ? Lang.t("Noch keine Freunde. Tippe oben einen Namen ein.", "No friends yet. Type a name at the top.") : Lang.t("Kein Freund mit diesem Namen", "No friend with this name"), x, w);
         return;
      }
      String[] remove = new String[1];
      this.inside(x, LIST_Y + 2, w, LIST_H - 4, () -> {
         for (int i = 0; i < names.size(); i++) {
            int y = LIST_Y + 3 + i * ROW - this.friendScroll;
            if (y + ROW < LIST_Y || y > LIST_Y + LIST_H) continue;
            String key = names.get(i);
            class_640 entry = online.get(key);
            Ui.fill(this.ctx, this.look.tile, x + 3, y, w - 10, ROW - 2, Math.min(5, this.radius));
            this.face(entry, x + 7, y + 3);
            this.text(entry == null ? key : entry.method_2966().name(), x + 26, y + 10, w - 112, this.t, this.look.tile.ink(), 0);
            Ui.box(this.ctx, x + w - 82, y + 8, 5, 5, 2, entry == null ? this.look.tile.dim() : GREEN);
            this.text(entry == null ? "offline" : "online", x + w - 74, y + 10, 38, this.t * 0.85F, this.look.tile.ink(), 0);
            if (this.button("X", x + w - 30, y + 2, 20, 16, RED, 0xFFFFFFFF)) remove[0] = key;
         }
      });
      if (remove[0] != null) this.remove(List.of(remove[0]));
   }

   private void drawPlayers(List<String> names, Map<String, class_640> online, int x, int w) {
      this.playerScroll = this.list(x, w, names.size(), this.playerScroll);
      if (names.isEmpty()) {
         this.empty(this.input.isEmpty() ? Lang.t("Hier ist sonst niemand, den du hinzufügen kannst", "There is nobody else here to add")
            : Lang.t("Niemand hier heißt so. Mit Enter fügst du den Namen trotzdem hinzu.", "Nobody here has this name. Press Enter to add it anyway."), x, w);
         return;
      }
      String[] add = new String[1];
      this.inside(x, LIST_Y + 2, w, LIST_H - 4, () -> {
         for (int i = 0; i < names.size(); i++) {
            int y = LIST_Y + 3 + i * ROW - this.playerScroll;
            if (y + ROW < LIST_Y || y > LIST_Y + LIST_H) continue;
            class_640 entry = online.get(names.get(i));
            Ui.fill(this.ctx, this.look.tile, x + 3, y, w - 10, ROW - 2, Math.min(5, this.radius));
            this.face(entry, x + 7, y + 3);
            this.text(entry.method_2966().name(), x + 26, y + 10, w - 64, this.t, this.look.tile.ink(), 0);
            if (this.strongButton("+", x + w - 30, y + 2, 20, 16)) add[0] = entry.method_2966().name();
         }
      });
      if (add[0] != null) this.add(add[0]);
   }

   private void drawFooter(int total) {
      int y = TOP + HEIGHT - 28, x = LEFT + 10;
      if (total > 0) {
         boolean sure = System.currentTimeMillis() < this.confirmUntil;
         String text = sure ? Lang.t("Wirklich alle " + total + " entfernen?", "Really remove all " + total + "?") : Lang.t("Alle entfernen", "Remove all");
         int w = this.buttonWidth(text);
         if (this.button(text, x, y, w, 20, sure ? RED : this.look.tile.solid(), sure ? 0xFFFFFFFF : this.look.tile.ink())) {
            if (sure) this.remove(this.manager.friends.get());
            else this.confirmUntil = System.currentTimeMillis() + 4000L;
         }
         x += w + 8;
      }
      if (!this.removed.isEmpty() && this.plainButton(Lang.t("Rückgängig", "Undo"), x, y, this.buttonWidth(Lang.t("Rückgängig", "Undo")), 20)) this.undo();
      if (this.strongButton(Lang.t("Fertig", "Done"), LEFT + WIDTH - 90, y, 80, 20)) this.method_25419();
   }
}
