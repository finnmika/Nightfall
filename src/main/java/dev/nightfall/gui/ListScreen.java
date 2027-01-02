package dev.nightfall.gui;

import dev.nightfall.config.Config;
import dev.nightfall.util.Lang;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_310;
import net.minecraft.class_437;

/** Eine Liste eigener Texte oder Namen: oben eintippen, unten entfernen. */
final class ListScreen extends ThemedScreen {
   private final String title;
   private final Supplier<List<String>> all;
   private final Predicate<String> add;
   private final Predicate<String> remove;
   private String value = "";
   private int scroll;

   ListScreen(class_437 parent, String title, Supplier<List<String>> all, Predicate<String> add, Predicate<String> remove) {
      super(title, parent);
      this.title = title;
      this.all = all;
      this.add = add;
      this.remove = remove;
   }

   private void enter() {
      String text = this.value.trim();
      if (text.isEmpty()) {
         this.say(Lang.t("Tipp oben erst etwas ein", "Type something at the top first"));
      } else if (this.add.test(text)) {
         this.value = "";
         Config.save();
      } else {
         this.say(Lang.t("Das steht schon in der Liste", "That is already on the list"));
      }
   }

   @Override
   public boolean method_25404(class_11908 input) {
      int key = input.comp_4795();
      if (key == 256) this.method_25419();
      else if (key == 257 || key == 335) this.enter();
      else if (key == 259) this.value = input.method_74240() || this.value.isEmpty() ? "" : this.value.substring(0, this.value.length() - 1);
      else if (input.method_74243()) this.type(class_310.method_1551().field_1774.method_1460());
      return true;
   }

   @Override
   public boolean method_25400(class_11905 typed) {
      this.type(typed.method_74226());
      return true;
   }

   private void type(String text) {
      for (char c : text.toCharArray()) if (printable(c) && this.value.length() < 256) this.value += c;
   }

   @Override
   public boolean method_25401(double x, double y, double horizontal, double vertical) {
      this.scroll -= (int)Math.round(vertical * 20.0);
      return true;
   }

   @Override
   protected void draw() {
      int w = 380, h = 230, x = (CANVAS_W - w) / 2, y = (CANVAS_H - h) / 2, room = w - 24;
      this.window(x, y, w, h);
      Ui.fill(this.ctx, this.look.window, x, y, w, h, this.radius);
      int at = this.paragraph(this.title, x + 12, y + 11, room, this.t * 1.2F, this.look.window.ink()) + 3;
      int addW = this.buttonWidth(Lang.t("Hinzufügen", "Add"));
      this.field(this.value, Lang.t("Neuen Eintrag eintippen", "Type a new entry"), true, x + 12, at, room - addW - 5, 20);
      if (this.strongButton(Lang.t("Hinzufügen", "Add"), x + w - 12 - addW, at, addW, 20)) this.enter();
      int listY = at + 27, listH = y + h - 34 - listY;
      List<String> entries = this.all.get();
      int content = 0;
      for (String entry : entries) content += this.height(entry, room) + 4;
      this.scroll = Math.max(0, Math.min(this.scroll, Math.max(0, content - listH)));
      String[] gone = new String[1];
      this.inside(x + 12, listY, room, listH, () -> {
         int row = listY - this.scroll;
         for (String entry : entries) {
            int rowH = this.height(entry, room);
            Ui.fill(this.ctx, this.look.tile, x + 12, row, room - 5, rowH, Math.min(6, this.radius));
            this.paragraph(entry, x + 20, row + 6, room - 46, this.t, this.look.tile.ink());
            if (this.button("X", x + 12 + room - 5 - 22, row + rowH / 2 - 8, 17, 16, RED, 0xFFFFFFFF)) gone[0] = entry;
            row += rowH + 4;
         }
         if (entries.isEmpty()) this.paragraph(Lang.t("Hier steht noch nichts.", "Nothing here yet."), x + 16, listY + 6, room - 10, this.t, this.look.window.dim());
      });
      Ui.scrollBar(this.ctx, x + 12 + room - 2, listY, listH, content, this.scroll, this.look.accent());
      if (gone[0] != null) {
         this.remove.test(gone[0]);
         Config.save();
      }
      if (this.strongButton(Lang.t("Fertig", "Done"), x + w - 12 - 90, y + h - 28, 90, 20)) this.method_25419();
   }

   private int height(String entry, int room) {
      return Math.max(21, Ui.wrap(entry, room - 46, this.t).size() * Math.round(10.5F * this.t) + 11);
   }
}
