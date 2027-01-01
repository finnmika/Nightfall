package dev.nightfall.gui;

import dev.nightfall.config.Config;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.modules.FriendManager;
import dev.nightfall.modules.GUITheme;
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
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_437;
import net.minecraft.class_640;
import net.minecraft.class_7532;

/** Freunde verwalten: links alle Freunde, rechts die Spieler auf dem Server, oben suchen oder einen Namen eintippen. */
public final class FriendScreen extends class_437 {
   private static final int LEFT = 40;
   private static final int TOP = 18;
   private static final int WIDTH = 480;
   private static final int HEIGHT = 279;
   private static final int LIST_Y = TOP + 78;
   private static final int LIST_H = 154;
   private static final int ROW = 22;
   private static final int GREEN = 0xFF55D66B;
   private static final int RED = 0xFFE5554F;
   private final class_437 parent;
   private final FriendManager manager = ModuleManager.get(FriendManager.class);
   private String input = "";
   private String message = "";
   private long messageUntil;
   private long confirmUntil;
   /** Zuletzt entfernte Namen, fuer "Rueckgaengig". */
   private final Set<String> removed = new TreeSet<>();
   private int friendScroll;
   private int playerScroll;
   private double pendingX = -1.0;
   private double pendingY = -1.0;
   private boolean clicked;
   private int mx;
   private int my;
   private class_332 ctx;
   private int panel, side, card, slot, ink, dim, cardText, line, accent, radius;

   public FriendScreen(class_437 parent) {
      super(class_2561.method_43470("Freunde"));
      this.parent = parent;
   }

   private static GUITheme gui() {
      return ModuleManager.get(GUITheme.class);
   }

   private float scale() {
      return Math.min(this.field_22789 / 560.0F, this.field_22790 / 315.0F) * (gui().menuTheme() == null ? 1.0F : gui().menuScale());
   }

   private void colors() {
      MenuTheme t = gui().menuTheme();
      this.accent = 0xFF000000 | gui().menuAccent();
      this.radius = t == null ? 4 : Math.min(8, gui().rounding());
      this.panel = t == null ? 0xFF151320 : 0xFF000000 | t.panel;
      this.side = t == null ? 0xFF100E18 : 0xFF000000 | t.side;
      this.card = t == null ? 0xFF1E1B2A : t.card;
      this.slot = t == null ? 0xFF0C0A13 : t.slot;
      // Auf hellen Flaechen (Das End) braucht es dunkle Schrift.
      this.ink = t == null ? 0xFFEDEBF5 : t.ink;
      this.dim = t == null ? 0xFF8D8A99 : t.dim;
      this.cardText = t == null ? 0xFFEDEBF5 : t.cardText;
      this.line = t == null ? 0xFF2C2840 : t.line;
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
         this.say(name + " ist schon dein Freund");
      } else if (this.manager.addFriend(name)) {
         Config.save();
         this.say(name + " hinzugefügt");
         this.input = "";
      } else {
         this.say("Ein Name hat 3 bis 16 Zeichen: Buchstaben, Zahlen und _");
      }
   }

   private void remove(Collection<String> names) {
      this.removed.clear();
      for (String name : List.copyOf(names)) if (this.manager.removeFriend(name)) this.removed.add(name);
      Config.save();
      this.confirmUntil = 0L;
      this.say(this.removed.size() == 1 ? this.removed.iterator().next() + " entfernt" : this.removed.size() + " Freunde entfernt");
   }

   private void undo() {
      for (String name : this.removed) this.manager.addFriend(name);
      this.say(this.removed.size() == 1 ? "Wieder hinzugefügt" : this.removed.size() + " Freunde wieder da");
      this.removed.clear();
      Config.save();
   }

   private void say(String text) {
      this.message = text;
      this.messageUntil = System.currentTimeMillis() + 3500L;
   }

   // --------------------------------------------------------------- Eingabe

   @Override
   public boolean method_25402(class_11909 click, boolean doubled) {
      if (click.method_74245() != 0) return false;
      this.pendingX = click.comp_4798();
      this.pendingY = click.comp_4799();
      return true;
   }

   @Override
   public boolean method_25401(double x, double y, double horizontal, double vertical) {
      int step = (int)Math.round(vertical * ROW);
      if (this.toCanvasX(x) < LEFT + WIDTH / 2) this.friendScroll -= step;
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
      if (code == 256) {
         this.method_25419();
      } else if (code == 259) {
         this.input = key.method_74240() || this.input.isEmpty() ? "" : this.input.substring(0, this.input.length() - 1);
      } else if (code == 257 || code == 335) {
         this.add(this.input);
      } else if (key.method_74243()) {
         for (char c : class_310.method_1551().field_1774.method_1460().toCharArray()) this.type(c);
      } else {
         return false;
      }
      return true;
   }

   @Override
   public void method_25419() {
      Config.save();
      class_310.method_1551().method_1507(this.parent);
   }

   @Override
   public boolean method_25421() {
      return false;
   }

   private double toCanvasX(double x) {
      return (x - (this.field_22789 - 560.0F * this.scale()) / 2.0F) / this.scale();
   }

   private double toCanvasY(double y) {
      return (y - (this.field_22790 - 315.0F * this.scale()) / 2.0F) / this.scale();
   }

   // -------------------------------------------------------------- Zeichnen

   private boolean over(int x, int y, int w, int h) {
      return this.mx >= x && this.mx < x + w && this.my >= y && this.my < y + h;
   }

   private boolean hit(int x, int y, int w, int h) {
      if (!this.clicked || !this.over(x, y, w, h)) return false;
      this.clicked = false;
      return true;
   }

   private static int mix(int a, int b, float amount) {
      int r = Math.round((a >> 16 & 255) * (1 - amount) + (b >> 16 & 255) * amount);
      int g = Math.round((a >> 8 & 255) * (1 - amount) + (b >> 8 & 255) * amount);
      int blue = Math.round((a & 255) * (1 - amount) + (b & 255) * amount);
      return 0xFF000000 | r << 16 | g << 8 | blue;
   }

   private boolean button(String text, int x, int y, int w, int h, int fill, int color) {
      NightfallGuiScreen.box(this.ctx, x, y, w, h, this.radius, this.over(x, y, w, h) ? mix(fill, 0xFFFFFFFF, 0.14F) : fill);
      int width = Math.min(w - 8, NightfallGuiScreen.textWidth(text, 1.0F));
      NightfallGuiScreen.fitLabel(this.ctx, text, x + (w - width) / 2, y + h / 2, width + 1, 1.0F, color, false);
      return this.hit(x, y, w, h);
   }

   private void face(class_640 entry, int x, int y) {
      if (entry != null) class_7532.method_52722(this.ctx, entry.method_52810(), x, y, 14);
      else MenuTheme.drawItem(this.ctx, "player_head", x - 1, y - 1, 16);
   }

   @Override
   public void method_25394(class_332 graphics, int mouseX, int mouseY, float delta) {
      this.ctx = graphics;
      this.colors();
      MenuTheme theme = gui().menuTheme();
      if (theme != null && gui().blockBackground()) theme.drawBackground(graphics, this.field_22789, this.field_22790);
      else graphics.method_25294(0, 0, this.field_22789, this.field_22790, 0xAA000000);
      this.clicked = this.pendingX >= 0.0;
      this.mx = (int)Math.floor(this.toCanvasX(this.clicked ? this.pendingX : mouseX));
      this.my = (int)Math.floor(this.toCanvasY(this.clicked ? this.pendingY : mouseY));
      this.pendingX = -1.0;
      float scale = this.scale();
      var matrices = graphics.method_51448();
      matrices.pushMatrix();
      try {
         matrices.translate((this.field_22789 - 560.0F * scale) / 2.0F, (this.field_22790 - 315.0F * scale) / 2.0F);
         matrices.scale(scale, scale);
         this.drawPanel(theme);
      } finally {
         matrices.popMatrix();
      }
   }

   private void drawPanel(MenuTheme theme) {
      if (theme != null) theme.drawFrame(this.ctx, LEFT - 6, TOP - 6, WIDTH + 12, HEIGHT + 12, 6, this.radius);
      NightfallGuiScreen.box(this.ctx, LEFT, TOP, WIDTH, HEIGHT, this.radius, this.panel);
      Map<String, class_640> online = this.online();
      List<String> friends = new ArrayList<>(this.manager.friends.get());
      int total = friends.size();
      int here = (int)friends.stream().filter(online::containsKey).count();
      // Wer gerade da ist, steht oben.
      friends.sort((a, b) -> online.containsKey(a) != online.containsKey(b) ? online.containsKey(a) ? -1 : 1 : a.compareTo(b));
      friends.removeIf(name -> !this.matches(name));

      MenuTheme.drawItem(this.ctx, "player_head", LEFT + 10, TOP + 8, 18);
      NightfallGuiScreen.label(this.ctx, "Freunde", LEFT + 34, TOP + 11, 1.4F, this.ink);
      String count = total + (total == 1 ? " Freund, " : " Freunde, ") + here + " online";
      NightfallGuiScreen.fitLabel(this.ctx, count, LEFT + WIDTH - 190, TOP + 17, 180, 1.0F, this.dim, true);

      // Suchen und hinzufuegen in einem Feld.
      int fieldY = TOP + 34;
      NightfallGuiScreen.box(this.ctx, LEFT + 10, fieldY, WIDTH - 120, 20, this.radius, this.slot);
      boolean blink = System.currentTimeMillis() / 500L % 2L == 0L;
      int fieldText = theme == MenuTheme.END ? this.cardText : this.ink;
      NightfallGuiScreen.fitLabel(this.ctx, this.input.isEmpty() ? (blink ? "_ " : "") + "Name suchen oder eintippen" : this.input + (blink ? "_" : ""),
         LEFT + 18, fieldY + 10, WIDTH - 136, 1.0F, this.input.isEmpty() ? this.dim : fieldText, false);
      if (this.button("Hinzufügen", LEFT + WIDTH - 104, fieldY, 94, 20, this.accent, NightfallGuiScreen.onAccent(this.accent))) this.add(this.input);

      int half = (WIDTH - 30) / 2;
      int rightX = LEFT + 20 + half;
      NightfallGuiScreen.label(this.ctx, "Deine Freunde", LEFT + 12, LIST_Y - 12, 1.0F, this.dim);
      NightfallGuiScreen.label(this.ctx, "Auf dem Server", rightX + 2, LIST_Y - 12, 1.0F, this.dim);
      this.drawFriends(friends, online, LEFT + 10, half, total);

      String self = class_310.method_1551().field_1724 == null ? "" : class_310.method_1551().field_1724.method_5477().getString().toLowerCase(Locale.ROOT);
      List<String> others = new ArrayList<>();
      for (String name : online.keySet()) if (!name.equals(self) && !this.manager.isFriend(name) && this.matches(name)) others.add(name);
      this.drawPlayers(others, online, rightX, half);
      this.drawFooter(total);
   }

   private int drawList(int x, int w, int rows, int scroll) {
      NightfallGuiScreen.box(this.ctx, x, LIST_Y, w, LIST_H, this.radius, this.side);
      int content = rows * ROW + 4;
      int clamped = Math.max(0, Math.min(scroll, content - LIST_H));
      NightfallGuiScreen.scrollBar(this.ctx, x + w - 4, LIST_Y + 2, LIST_H - 4, content, clamped, this.accent);
      return clamped;
   }

   private void empty(String text, int x, int w) {
      int y = LIST_Y + LIST_H / 2 - 6;
      for (String part : NightfallGuiScreen.wrap(text, w - 30, 1.0F)) {
         NightfallGuiScreen.label(this.ctx, part, x + (w - NightfallGuiScreen.textWidth(part, 1.0F)) / 2.0F, y, 1.0F, this.dim);
         y += 11;
      }
   }

   private void drawFriends(List<String> names, Map<String, class_640> online, int x, int w, int total) {
      this.friendScroll = this.drawList(x, w, names.size(), this.friendScroll);
      if (names.isEmpty()) {
         this.empty(total == 0 ? "Noch keine Freunde. Tippe oben einen Namen ein." : "Kein Freund mit diesem Namen", x, w);
         return;
      }
      String remove = null;
      this.ctx.method_44379(x, LIST_Y + 2, x + w, LIST_Y + LIST_H - 2);
      for (int i = 0; i < names.size(); i++) {
         int y = LIST_Y + 3 + i * ROW - this.friendScroll;
         if (y + ROW < LIST_Y || y > LIST_Y + LIST_H) continue;
         String key = names.get(i);
         class_640 entry = online.get(key);
         NightfallGuiScreen.box(this.ctx, x + 3, y, w - 10, ROW - 2, this.radius, this.card);
         this.face(entry, x + 7, y + 3);
         NightfallGuiScreen.fitLabel(this.ctx, entry == null ? key : entry.method_2966().name(), x + 26, y + 10, w - 112, 1.0F, this.cardText, false);
         NightfallGuiScreen.box(this.ctx, x + w - 82, y + 8, 5, 5, 2, entry == null ? this.dim : GREEN);
         NightfallGuiScreen.fitLabel(this.ctx, entry == null ? "offline" : "online", x + w - 74, y + 10, 36, 0.85F, this.cardText, false);
         if (this.inList() && this.button("X", x + w - 30, y + 3, 20, 14, RED, 0xFFFFFFFF)) remove = key;
         else if (!this.inList()) this.still("X", x + w - 30, y + 3, 20, 14, RED, 0xFFFFFFFF);
      }
      this.ctx.method_44380();
      if (remove != null) this.remove(List.of(remove));
   }

   private void drawPlayers(List<String> names, Map<String, class_640> online, int x, int w) {
      this.playerScroll = this.drawList(x, w, names.size(), this.playerScroll);
      if (names.isEmpty()) {
         this.empty(this.input.isEmpty() ? "Hier ist sonst niemand, den du hinzufügen kannst" : "Niemand hier heißt so. Mit Enter fügst du den Namen trotzdem hinzu.", x, w);
         return;
      }
      String add = null;
      this.ctx.method_44379(x, LIST_Y + 2, x + w, LIST_Y + LIST_H - 2);
      for (int i = 0; i < names.size(); i++) {
         int y = LIST_Y + 3 + i * ROW - this.playerScroll;
         if (y + ROW < LIST_Y || y > LIST_Y + LIST_H) continue;
         class_640 entry = online.get(names.get(i));
         NightfallGuiScreen.box(this.ctx, x + 3, y, w - 10, ROW - 2, this.radius, this.card);
         this.face(entry, x + 7, y + 3);
         NightfallGuiScreen.fitLabel(this.ctx, entry.method_2966().name(), x + 26, y + 10, w - 64, 1.0F, this.cardText, false);
         if (this.inList() && this.button("+", x + w - 30, y + 3, 20, 14, this.accent, NightfallGuiScreen.onAccent(this.accent))) add = entry.method_2966().name();
         else if (!this.inList()) this.still("+", x + w - 30, y + 3, 20, 14, this.accent, NightfallGuiScreen.onAccent(this.accent));
      }
      this.ctx.method_44380();
      if (add != null) this.add(add);
   }

   /** Halb verdeckte Zeilen am Rand sollen nicht auf Klicks ausserhalb der Liste reagieren. */
   private boolean inList() {
      return this.my >= LIST_Y + 2 && this.my < LIST_Y + LIST_H - 2;
   }

   private void still(String text, int x, int y, int w, int h, int fill, int color) {
      NightfallGuiScreen.box(this.ctx, x, y, w, h, this.radius, fill);
      NightfallGuiScreen.label(this.ctx, text, x + (w - NightfallGuiScreen.textWidth(text, 1.0F)) / 2, y + h / 2 - 4, 1.0F, color);
   }

   private void drawFooter(int total) {
      int y = TOP + HEIGHT - 28;
      long now = System.currentTimeMillis();
      int x = LEFT + 10;
      if (total > 0) {
         boolean sure = now < this.confirmUntil;
         if (this.button(sure ? "Wirklich alle " + total + " entfernen?" : "Alle entfernen", x, y, sure ? 160 : 100, 20, sure ? RED : this.card, sure ? 0xFFFFFFFF : this.cardText)) {
            if (sure) this.remove(this.manager.friends.get());
            else this.confirmUntil = now + 4000L;
         }
         x += sure ? 168 : 108;
      }
      if (!this.removed.isEmpty()) {
         if (this.button("Rückgängig", x, y, 84, 20, this.card, this.cardText)) this.undo();
         x += 92;
      }
      int doneX = LEFT + WIDTH - 80;
      if (now < this.messageUntil) NightfallGuiScreen.fitLabel(this.ctx, this.message, x, y + 10, doneX - x - 8, 1.0F, this.ink, false);
      if (this.button("Fertig", doneX, y, 70, 20, this.accent, NightfallGuiScreen.onAccent(this.accent))) this.method_25419();
   }
}
