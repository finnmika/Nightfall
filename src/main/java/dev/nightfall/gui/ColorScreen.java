package dev.nightfall.gui;

import dev.nightfall.config.Config;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.util.Lang;
import java.awt.Color;
import java.util.Locale;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_310;
import net.minecraft.class_437;

/** Farbe aussuchen: Farbton, Saettigung und Helligkeit, eine der fertigen Farben oder ein Farbcode. */
final class ColorScreen extends ThemedScreen {
   private static final int[] READY = {0xFF4F4F, 0xFF8A3C, 0xFFC93C, 0xF4F06A, 0x7BE04E, 0x2FBF71, 0x2BE3D0, 0x4FB7FF, 0x4568FF, 0x8B5CFF, 0xD65CFF, 0xFF5FB4, 0xFFFFFF, 0xB8B8C0, 0x6B6B74, 0x1C1C22};
   private final String title;
   private final ColorSetting color;
   private final int before;
   private final float[] hsb;
   private int slider = -1;
   private String code;

   ColorScreen(class_437 parent, String title, ColorSetting color) {
      super(title, parent);
      this.title = title;
      this.color = color;
      this.before = color.rgb();
      this.hsb = Color.RGBtoHSB(this.before >> 16 & 255, this.before >> 8 & 255, this.before & 255, null);
      this.code = hex(this.before);
   }

   private static String hex(int rgb) {
      return String.format(Locale.ROOT, "%06X", rgb);
   }

   private void set(int rgb) {
      this.color.set(rgb);
      this.code = hex(this.color.rgb());
      float[] now = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
      System.arraycopy(now, 0, this.hsb, 0, 3);
   }

   @Override
   public boolean method_25404(class_11908 input) {
      int key = input.comp_4795();
      if (key == 256 || key == 257 || key == 335) this.method_25419();
      else if (key == 259) this.code = input.method_74240() || this.code.isEmpty() ? "" : this.code.substring(0, this.code.length() - 1);
      else if (input.method_74243()) this.type(class_310.method_1551().field_1774.method_1460());
      return true;
   }

   @Override
   public boolean method_25400(class_11905 typed) {
      this.type(typed.method_74226());
      return true;
   }

   private void type(String text) {
      for (char c : text.toUpperCase(Locale.ROOT).toCharArray()) {
         if (Character.digit(c, 16) < 0) continue;
         this.code = this.code.length() >= 6 ? String.valueOf(c) : this.code + c;
      }
      if (this.code.length() == 6) this.set(Integer.parseInt(this.code, 16));
   }

   private int shade(int which, float at) {
      return 0xFF000000 | Color.HSBtoRGB(which == 0 ? at : this.hsb[0], which == 0 ? 1.0F : which == 1 ? at : this.hsb[1], which == 2 ? at : which == 0 ? 1.0F : this.hsb[2]);
   }

   @Override
   protected void draw() {
      int w = 300, h = 206, x = (CANVAS_W - w) / 2, y = (CANVAS_H - h) / 2, room = w - 24;
      this.window(x, y, w, h);
      Ui.fill(this.ctx, this.look.window, x, y, w, h, this.radius);
      int at = this.paragraph(this.title, x + 12, y + 11, room - 62, this.t * 1.2F, this.look.window.ink()) + 4;
      Ui.box(this.ctx, x + w - 62, y + 10, 50, 22, Math.min(6, this.radius), this.look.window.ink());
      Ui.box(this.ctx, x + w - 61, y + 11, 48, 20, Math.min(5, this.radius), 0xFF000000 | this.color.rgb());
      at = Math.max(at, y + 38);
      String[] names = {Lang.t("Farbton", "Hue"), Lang.t("Sättigung", "Saturation"), Lang.t("Helligkeit", "Brightness")};
      if (!this.held) this.slider = -1;
      for (int i = 0; i < 3; i++) {
         this.text(names[i], x + 12, at + 5, room, this.t * 0.92F, this.look.window.dim(), 0);
         int bar = at + 12;
         for (int k = 0; k < 46; k++) this.ctx.method_25294(x + 12 + k * room / 46, bar, x + 12 + (k + 1) * room / 46, bar + 8, this.shade(i, k / 45.0F));
         int knob = x + 12 + Math.round(this.hsb[i] * (room - 5));
         Ui.box(this.ctx, knob - 1, bar - 3, 7, 14, 2, 0xFF101010);
         Ui.box(this.ctx, knob, bar - 2, 5, 12, 2, 0xFFFFFFFF);
         if (this.hit(x + 10, bar - 4, room + 4, 16)) this.slider = i;
         if (this.slider == i) {
            this.hsb[i] = Math.max(0.0F, Math.min(1.0F, (this.mx - x - 14) / (float)(room - 5)));
            this.color.set(Color.HSBtoRGB(this.hsb[0], this.hsb[1], this.hsb[2]) & 0xFFFFFF);
            this.code = hex(this.color.rgb());
         }
         at += 25;
      }
      at += 2;
      int cell = (room + 4) / 16;
      for (int i = 0; i < READY.length; i++) {
         int cx = x + 12 + i * cell;
         Ui.box(this.ctx, cx, at, cell - 4, 13, Math.min(3, this.radius), this.over(cx, at, cell - 4, 13) ? 0xFFFFFFFF : this.look.line);
         Ui.box(this.ctx, cx + 1, at + 1, cell - 6, 11, Math.min(2, this.radius), 0xFF000000 | READY[i]);
         if (this.hit(cx, at, cell - 4, 13)) this.set(READY[i]);
      }
      at += 20;
      this.text(Lang.t("Farbcode", "Color code"), x + 12, at + 10, 70, this.t, this.look.window.ink(), 0);
      this.field("#" + this.code, "", true, x + 84, at, 76, 20);
      if (this.strongButton(Lang.t("Fertig", "Done"), x + w - 12 - 80, y + h - 27, 80, 19)) {
         Config.save();
         this.method_25419();
      } else if (this.plainButton(Lang.t("Wie vorher", "As before"), x + 12, y + h - 27, 90, 19)) {
         this.set(this.before);
      }
   }
}
