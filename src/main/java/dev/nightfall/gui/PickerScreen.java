package dev.nightfall.gui;

import dev.nightfall.config.Config;
import dev.nightfall.util.Lang;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_1299;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2248;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_437;
import net.minecraft.class_7923;

/** Bloecke, Items oder Tiere und Monster aussuchen: einzeln fuer das Menue oder mehrere fuer ein Modul. */
final class PickerScreen extends ThemedScreen {
   private enum Kind { BLOCK, ITEM, ENTITY }

   /** icon: Item, das dafuer steht. Leer: Der Block hat keins, dann zeigt das Feld seine Textur. */
   private record Entry(String id, String name, String icon, String find) {
   }

   private static final Map<Kind, List<Entry>> ALL = new HashMap<>();
   private static String language = "";
   private final String title;
   private final Kind kind;
   /** Mehrere auswaehlen: Ist das ausgewaehlt? Bei einem einzelnen null. */
   private final Predicate<String> has;
   private final Consumer<String> choose;
   private final Runnable clear;
   private final String current;
   private List<Entry> shown = new ArrayList<>();
   private String search = "";
   private boolean onlyChosen;
   private int scroll;
   private Entry hovered;

   private PickerScreen(class_437 parent, String title, Kind kind, Predicate<String> has, Consumer<String> choose, Runnable clear, String current) {
      super(title, parent);
      this.title = title;
      this.kind = kind;
      this.has = has;
      this.choose = choose;
      this.clear = clear;
      this.current = current;
      this.refresh();
   }

   /** Ein Block fuer eine Flaeche im Menue. */
   static PickerScreen block(class_437 parent, String title, String current, Consumer<String> chosen) {
      return new PickerScreen(parent, title, Kind.BLOCK, null, chosen, null, current);
   }

   static PickerScreen items(class_437 parent, String title, Consumer<String> chosen) {
      return new PickerScreen(parent, title, Kind.ITEM, null, chosen, null, "");
   }

   /** Mehrere Bloecke fuer ein Modul. */
   static PickerScreen blocks(class_437 parent, String title, Predicate<String> has, Consumer<String> toggle, Runnable clear) {
      return new PickerScreen(parent, title, Kind.BLOCK, has, toggle, clear, "");
   }

   static PickerScreen entities(class_437 parent, String title, Predicate<String> has, Consumer<String> toggle, Runnable clear) {
      return new PickerScreen(parent, title, Kind.ENTITY, has, toggle, clear, "");
   }

   // ---------------------------------------------------------------- Liste

   private static String plain(String text) {
      return text.toLowerCase(Locale.ROOT).replace('_', ' ');
   }

   private static List<Entry> all(Kind kind) {
      // Die Namen kommen von Minecraft, in der Sprache, die dort eingestellt ist.
      String now = class_310.method_1551().field_1690.field_1883;
      if (!now.equals(language)) ALL.clear();
      language = now;
      return ALL.computeIfAbsent(kind, key -> {
         List<Entry> out = new ArrayList<>();
         switch (key) {
            case BLOCK -> {
               for (class_2248 block : class_7923.field_41175) {
                  class_2960 id = class_7923.field_41175.method_10221(block);
                  if (id == null || block.method_9564().method_26215()) continue;
                  class_1792 item = block.method_8389();
                  out.add(entry(id, block.method_9518().getString(), item == class_1802.field_8162 ? "" : class_7923.field_41178.method_10221(item).toString()));
               }
            }
            case ITEM -> {
               for (class_1792 item : class_7923.field_41178) {
                  class_2960 id = class_7923.field_41178.method_10221(item);
                  if (id != null && item != class_1802.field_8162) out.add(entry(id, new class_1799(item).method_7964().getString(), id.toString()));
               }
            }
            case ENTITY -> {
               for (class_1299<?> type : class_7923.field_41177) {
                  class_2960 id = class_7923.field_41177.method_10221(type);
                  if (id == null) continue;
                  class_2960 egg = class_2960.method_60655(id.method_12836(), id.method_12832() + "_spawn_egg"), same = class_2960.method_60655(id.method_12836(), id.method_12832());
                  String icon = class_7923.field_41178.method_10250(egg) ? egg.toString() : class_7923.field_41178.method_10250(same) ? same.toString() : "minecraft:name_tag";
                  out.add(entry(id, type.method_5897().getString(), icon));
               }
               out.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
            }
         }
         return out;
      });
   }

   private static Entry entry(class_2960 id, String name, String icon) {
      return new Entry(id.toString(), name, icon, plain(name + " " + id.method_12832()));
   }

   private void refresh() {
      this.shown = new ArrayList<>();
      String query = plain(this.search.trim());
      for (Entry entry : all(this.kind)) {
         if (this.onlyChosen && this.has != null && !this.has.test(entry.id)) continue;
         if (query.isEmpty() || entry.find.contains(query)) this.shown.add(entry);
      }
      if (!query.isEmpty()) this.shown.sort((a, b) -> Boolean.compare(!a.find.startsWith(query), !b.find.startsWith(query)));
      this.scroll = 0;
   }

   // ---------------------------------------------------------------- Eingabe

   @Override
   public boolean method_25404(class_11908 input) {
      int key = input.comp_4795();
      if (key == 256) this.method_25419();
      else if (key == 259) this.find(input.method_74240() || this.search.isEmpty() ? "" : this.search.substring(0, this.search.length() - 1));
      else if ((key == 257 || key == 335) && this.has == null && !this.shown.isEmpty() && !this.search.isBlank()) this.take(this.shown.get(0));
      return true;
   }

   @Override
   public boolean method_25400(class_11905 typed) {
      for (char c : typed.method_74226().toCharArray()) if (printable(c) && this.search.length() < 40) this.find(this.search + c);
      return true;
   }

   private void find(String text) {
      this.search = text;
      this.refresh();
   }

   @Override
   public boolean method_25401(double x, double y, double horizontal, double vertical) {
      this.scroll -= (int)Math.round(vertical * 26.0);
      return true;
   }

   private void take(Entry entry) {
      this.choose.accept(entry.id);
      Config.save();
      if (this.has == null) this.method_25419();
   }

   // ---------------------------------------------------------------- Zeichnen

   private void icon(Entry entry, int x, int y, int size) {
      if (!entry.icon.isEmpty()) {
         MenuTheme.drawItem(this.ctx, entry.icon, x, y, size);
         return;
      }
      BlockTexture texture = BlockTexture.of(entry.id, false);
      if (texture != null) texture.draw(this.ctx, x, y, size);
   }

   @Override
   protected void draw() {
      int x = 24, y = 22, w = 512, h = 271, sideW = Math.round(96.0F + 26.0F * this.t);
      this.window(x, y, w, h);
      Ui.fill(this.ctx, this.look.window, x, y, w - sideW, h, this.radius, true, false, 255);
      Ui.fill(this.ctx, this.look.side, x + w - sideW, y, sideW, h, this.radius, false, true, 255);
      int left = x + 10, room = w - sideW - 20;
      this.text(this.title, left, y + 15, room, this.t * 1.3F, this.look.window.ink(), 0);
      this.field(this.search, Lang.t("Suchen, zum Beispiel Diamant", "Search, for example diamond"), true, left, y + 27, room, 20);

      boolean list = this.kind == Kind.ENTITY;
      int cell = list ? Math.max(20, Math.round(10.0F * this.t) + 10) : 27, columns = list ? (this.t > 1.15F ? 2 : 3) : (room - 4) / cell, cellW = list ? (room - 4) / columns : cell;
      int top = y + 54, listH = y + h - 9 - top, rows = (this.shown.size() + columns - 1) / columns, content = rows * cell;
      this.scroll = Math.max(0, Math.min(this.scroll, Math.max(0, content - listH)));
      this.hovered = null;
      Entry[] taken = new Entry[1];
      this.inside(left, top, room, listH, () -> {
         for (int i = this.scroll / cell * columns; i < this.shown.size(); i++) {
            int cx = left + i % columns * cellW, cy = top + i / columns * cell - this.scroll;
            if (cy > top + listH) break;
            Entry entry = this.shown.get(i);
            boolean chosen = this.has != null ? this.has.test(entry.id) : entry.id.equals(this.current.indexOf(':') < 0 ? "minecraft:" + this.current : this.current), over = this.over(cx, cy, cellW, cell);
            if (over) this.hovered = entry;
            int fill = chosen ? this.look.accent() : this.look.field.solid();
            Ui.box(this.ctx, cx + 1, cy + 1, cellW - 2, cell - 2, Math.min(4, this.radius), over ? Ui.mix(fill, 0xFFFFFFFF, 0.2F) : fill);
            this.icon(entry, cx + (list ? 4 : (cell - 20) / 2), cy + (cell - (list ? 14 : 20)) / 2, list ? 14 : 20);
            if (list) Ui.block(this.ctx, entry.name, cx + 22, cy + cell / 2, cellW - 27, 2, this.t * 0.95F, chosen ? Ui.onColor(fill) : this.look.field.ink(), 0);
            if (this.hit(cx, cy, cellW, cell)) taken[0] = entry;
         }
         if (this.shown.isEmpty()) this.paragraph(Lang.t("Nichts gefunden", "Nothing found"), left + 4, top + 8, room - 8, this.t, this.look.window.dim());
      });
      Ui.scrollBar(this.ctx, left + room + 3, top, listH, content, this.scroll, this.look.accent());
      if (taken[0] != null) {
         this.take(taken[0]);
         if (this.has == null) return;
      }
      this.drawSide(x + w - sideW + 9, y + 11, sideW - 18, h - 20);
   }

   private void drawSide(int x, int y, int w, int h) {
      int ink = this.look.side.ink(), dim = this.look.side.dim(), bottom = y + h;
      if (this.hovered != null) {
         int at = y;
         if (this.kind == Kind.BLOCK && this.has == null) {
            // So sieht der Block als Flaeche aus.
            BlockTexture texture = BlockTexture.of(this.hovered.id, false);
            int size = Math.min(w, 88);
            this.ctx.method_25294(x - 1, at - 1, x + size + 1, at + size + 1, this.look.line);
            if (texture != null) texture.tile(this.ctx, x, at, size, size, x, at, size / 4, 0xFFFFFFFF);
            at += size + 7;
         } else {
            Ui.fill(this.ctx, this.look.field, x, at, 44, 44, Math.min(6, this.radius));
            this.icon(this.hovered, x + 6, at + 6, 32);
            at += 51;
         }
         this.paragraph(this.hovered.name, x, at, w, this.t * 1.1F, ink);
      } else {
         this.paragraph(this.has == null ? Lang.t("Klick an, was du haben willst.", "Click what you want.") : Lang.t("Klick alles an, was angezeigt werden soll. Noch ein Klick nimmt es wieder weg.", "Click everything you want to see. Another click takes it away again."),
            x, y, w, this.t, dim);
      }
      int line = Math.max(19, Math.round(10.0F * this.t) + 9);
      if (this.has != null) {
         int count = 0;
         for (Entry entry : all(this.kind)) if (this.has.test(entry.id)) count++;
         this.text(count + Lang.t(" ausgewählt", " chosen"), x, bottom - line * 3 - 17, w, this.t, ink, 0);
         if (this.plainButton(this.onlyChosen ? Lang.t("Alle zeigen", "Show all") : Lang.t("Nur ausgewählte", "Only chosen ones"), x, bottom - line * 3 - 8, w, line)) {
            this.onlyChosen = !this.onlyChosen;
            this.refresh();
         }
         if (this.plainButton(Lang.t("Nichts auswählen", "Choose nothing"), x, bottom - line * 2 - 4, w, line)) {
            this.clear.run();
            Config.save();
            this.refresh();
         }
      }
      if (this.strongButton(this.has == null ? Lang.t("Zurück", "Back") : Lang.t("Fertig", "Done"), x, bottom - line, w, line)) this.method_25419();
   }
}
