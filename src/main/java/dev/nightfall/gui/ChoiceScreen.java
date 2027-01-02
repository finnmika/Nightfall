package dev.nightfall.gui;

import dev.nightfall.config.Config;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.util.Lang;
import net.minecraft.class_11908;
import net.minecraft.class_437;

/** Alle Moeglichkeiten einer Auswahl auf einen Blick. */
final class ChoiceScreen extends ThemedScreen {
   private final String title;
   private final Module module;
   private final ModeSetting mode;

   ChoiceScreen(class_437 parent, String title, Module module, ModeSetting mode) {
      super(title, parent);
      this.title = title;
      this.module = module;
      this.mode = mode;
   }

   @Override
   public boolean method_25404(class_11908 input) {
      if (input.comp_4795() == 256) this.method_25419();
      return true;
   }

   @Override
   protected void draw() {
      String[] modes = this.mode.modes();
      int columns = modes.length > 8 ? 3 : modes.length > 4 ? 2 : 1, cell = columns == 1 ? 220 : 150, rows = (modes.length + columns - 1) / columns, rowH = Math.max(22, Math.round(20.0F * this.t) + 4);
      int w = columns * (cell + 6) + 18, title = Ui.wrap(this.title, w - 24, this.t * 1.2F).size() * Math.round(10.5F * this.t * 1.2F), h = title + rows * (rowH + 5) + 48;
      int x = (CANVAS_W - w) / 2, y = (CANVAS_H - h) / 2;
      this.window(x, y, w, h);
      Ui.fill(this.ctx, this.look.window, x, y, w, h, this.radius);
      int at = this.paragraph(this.title, x + 12, y + 11, w - 24, this.t * 1.2F, this.look.window.ink()) + 4;
      for (int i = 0; i < modes.length; i++) {
         int cx = x + 12 + i % columns * (cell + 6), cy = at + i / columns * (rowH + 5);
         boolean active = this.mode.is(modes[i]);
         int fill = active ? this.look.accent() : this.look.tile.solid(), seen = this.over(cx, cy, cell, rowH) ? Ui.mix(fill, 0xFFFFFFFF, 0.14F) : fill;
         Ui.box(this.ctx, cx, cy, cell, rowH, Math.min(6, this.radius), seen);
         Ui.block(this.ctx, Lang.value(this.module, modes[i]), cx + 6, cy + rowH / 2, cell - 12, 2, this.t, active ? Ui.onColor(fill) : this.look.tile.ink(), 1);
         if (this.hit(cx, cy, cell, rowH)) {
            this.mode.set(modes[i]);
            Config.save();
            this.method_25419();
            return;
         }
      }
      if (this.plainButton(Lang.t("Zurück", "Back"), x + w - 12 - 80, y + h - 27, 80, 19)) this.method_25419();
   }
}
