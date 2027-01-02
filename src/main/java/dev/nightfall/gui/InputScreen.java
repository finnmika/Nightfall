package dev.nightfall.gui;

import dev.nightfall.util.Lang;
import java.util.function.Predicate;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_310;
import net.minecraft.class_437;

/** Einen Text oder eine Zahl eintippen. */
final class InputScreen extends ThemedScreen {
   private final String title;
   private final String help;
   private final int longest;
   /** false: Diese Eingabe geht nicht. */
   private final Predicate<String> done;
   private String value;
   /** Der alte Wert ist noch markiert: Wer lostippt, ersetzt ihn. */
   private boolean marked;

   InputScreen(class_437 parent, String title, String help, String value, int longest, Predicate<String> done) {
      super(title, parent);
      this.title = title;
      this.help = help;
      this.value = value;
      this.longest = longest;
      this.done = done;
      this.marked = !value.isEmpty();
   }

   private void finish() {
      if (this.done.test(this.value)) this.method_25419();
      else this.say(Lang.t("Das geht so nicht, bitte prüf die Eingabe", "That does not work, please check what you typed"));
   }

   @Override
   public boolean method_25404(class_11908 input) {
      int key = input.comp_4795();
      if (key == 256) this.method_25419();
      else if (key == 257 || key == 335) this.finish();
      else if (key == 259) {
         this.value = this.marked || input.method_74240() || this.value.isEmpty() ? "" : this.value.substring(0, this.value.length() - 1);
         this.marked = false;
      } else if (key == 262 || key == 263 || key == 268 || key == 269) this.marked = false;
      else if (input.method_74241()) this.marked = !this.value.isEmpty();
      else if (input.method_74243()) this.type(class_310.method_1551().field_1774.method_1460());
      return true;
   }

   @Override
   public boolean method_25400(class_11905 typed) {
      this.type(typed.method_74226());
      return true;
   }

   private void type(String text) {
      if (this.marked && !text.isEmpty() && printable(text.charAt(0))) {
         this.value = "";
         this.marked = false;
      }
      for (char c : text.toCharArray()) if (printable(c) && this.value.length() < this.longest) this.value += c;
   }

   @Override
   protected void draw() {
      int w = 320, room = w - 24, x = (CANVAS_W - w) / 2, title = Ui.wrap(this.title, room, this.t * 1.15F).size() * Math.round(10.5F * this.t * 1.15F);
      int help = this.help.isEmpty() ? 0 : Ui.wrap(this.help, room, this.t * 0.92F).size() * Math.round(10.5F * this.t * 0.92F) + 4, h = title + help + 80, y = (CANVAS_H - h) / 2;
      this.window(x, y, w, h);
      Ui.fill(this.ctx, this.look.window, x, y, w, h, this.radius);
      int at = this.paragraph(this.title, x + 12, y + 11, room, this.t * 1.15F, this.look.window.ink()) + 2;
      if (help > 0) at = this.paragraph(this.help, x + 12, at, room, this.t * 0.92F, this.look.window.dim()) + 4;
      this.field(this.value, Lang.t("hier tippen", "type here"), !this.marked, x + 12, at, room, 22);
      if (this.marked) {
         int width = Ui.width(this.value, this.t);
         Ui.box(this.ctx, x + 18, at + 5, Math.min(room - 12, width + 4), 12, 2, this.look.accent());
         Ui.line(this.ctx, this.value, x + 20, at + 11, room - 16, this.t, Ui.onColor(this.look.accent()), 0);
      }
      if (this.strongButton(Lang.t("Fertig", "Done"), x + w - 12 - 90, y + h - 30, 90, 20)) this.finish();
      else if (this.plainButton(Lang.t("Abbrechen", "Cancel"), x + 12, y + h - 30, 90, 20)) this.method_25419();
   }
}
