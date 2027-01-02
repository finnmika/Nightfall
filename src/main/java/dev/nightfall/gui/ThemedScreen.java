package dev.nightfall.gui;

import dev.nightfall.config.Config;
import dev.nightfall.modules.GUITheme;
import java.util.List;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_437;

/**
 * Grundlage fuer alle Fenster im Design des Menues. Gezeichnet wird auf einer festen Flaeche von 560 x 315, die dann auf die
 * Fenstergroesse skaliert wird. Klicks kommen als Ereignis und gelten fuer das naechste Bild.
 */
abstract class ThemedScreen extends class_437 {
   static final int CANVAS_W = 560;
   static final int CANVAS_H = 315;
   protected static final int GREEN = 0xFF4FB45F;
   protected static final int RED = 0xFFC8473F;
   protected final class_437 parent;
   protected class_332 ctx;
   protected GUITheme gui;
   protected MenuTheme look;
   /** Schriftgroesse aus den Einstellungen und Rundung der Ecken. */
   protected float t;
   protected int radius;
   protected int mx;
   protected int my;
   /** Linke Maustaste wird gehalten. */
   protected boolean held;
   private boolean left;
   private boolean right;
   private double clickX;
   private double clickY;
   private int clickButton = -1;
   private String tip = "";
   private String message = "";
   private long messageUntil;
   private long opened = System.nanoTime();

   protected ThemedScreen(String title, class_437 parent) {
      super(class_2561.method_43470(title));
      this.parent = parent;
      Ui.gui().refresh();
   }

   @Override
   public boolean method_25421() {
      return false;
   }

   @Override
   public void method_25419() {
      Config.save();
      class_310.method_1551().method_1507(this.parent);
   }

   @Override
   public void method_25432() {
      Config.save();
   }

   // ---------------------------------------------------------------- Maus

   @Override
   public boolean method_25402(class_11909 click, boolean doubled) {
      if (click.method_74245() != 0 && click.method_74245() != 1) return false;
      this.clickX = click.comp_4798();
      this.clickY = click.comp_4799();
      this.clickButton = click.method_74245();
      if (this.clickButton == 0) this.held = true;
      return true;
   }

   @Override
   public boolean method_25406(class_11909 click) {
      if (click.method_74245() == 0) this.held = false;
      return true;
   }

   protected float scale() {
      return Math.min(this.field_22789 / (float)CANVAS_W, this.field_22790 / (float)CANVAS_H) * Ui.gui().menuScale();
   }

   protected int canvasX(double x) {
      return (int)Math.floor((x - (this.field_22789 - CANVAS_W * this.scale()) / 2.0F) / this.scale());
   }

   protected int canvasY(double y) {
      return (int)Math.floor((y - (this.field_22790 - CANVAS_H * this.scale()) / 2.0F) / this.scale());
   }

   protected boolean over(int x, int y, int w, int h) {
      return this.mx >= x && this.mx < x + w && this.my >= y && this.my < y + h;
   }

   /** Linksklick auf diese Flaeche. Jeder Klick zaehlt nur einmal. */
   protected boolean hit(int x, int y, int w, int h) {
      if (!this.left || !this.over(x, y, w, h)) return false;
      this.left = false;
      return true;
   }

   protected boolean hitRight(int x, int y, int w, int h) {
      if (!this.right || !this.over(x, y, w, h)) return false;
      this.right = false;
      return true;
   }

   /** Wurde in diesem Bild ueberhaupt links geklickt und noch nichts getroffen? */
   protected boolean clicked() {
      return this.left;
   }

   /** Nur innerhalb dieser Flaeche zaehlt die Maus, zum Beispiel in einer Liste mit halb verdeckten Zeilen. */
   protected void inside(int x, int y, int w, int h, Runnable draw) {
      int oldX = this.mx, oldY = this.my;
      boolean oldLeft = this.left, oldRight = this.right, in = this.over(x, y, w, h);
      if (!in) {
         this.mx = this.my = -10000;
         this.left = this.right = false;
      }
      this.ctx.method_44379(x, y, x + w, y + h);
      try {
         draw.run();
      } finally {
         this.ctx.method_44380();
         this.mx = oldX;
         this.my = oldY;
         if (!in) {
            this.left = oldLeft;
            this.right = oldRight;
         }
      }
   }

   // ---------------------------------------------------------------- Zeichnen

   protected abstract void draw();

   @Override
   public void method_25394(class_332 graphics, int mouseX, int mouseY, float delta) {
      this.ctx = graphics;
      this.gui = Ui.gui();
      this.look = this.gui.look();
      this.t = this.gui.textScale();
      this.radius = this.gui.rounding();
      if (this.gui.blockBackground()) this.look.drawBackground(graphics, this.field_22789, this.field_22790, this.gui.decor(), this.gui.menuAnimation());
      else graphics.method_25294(0, 0, this.field_22789, this.field_22790, 0x73000000);
      this.left = this.clickButton == 0;
      this.right = this.clickButton == 1;
      boolean click = this.clickButton >= 0;
      this.clickButton = -1;
      this.mx = this.canvasX(click ? this.clickX : mouseX);
      this.my = this.canvasY(click ? this.clickY : mouseY);
      this.tip = "";
      float scale = this.scale();
      // Beim Oeffnen kommt das Fenster ganz kurz heran.
      float age = (System.nanoTime() - this.opened) / 1.4E8F, pop = this.gui.menuAnimation() && age < 1.0F ? 0.965F + 0.035F * (1.0F - (1.0F - age) * (1.0F - age)) : 1.0F;
      var matrices = graphics.method_51448();
      matrices.pushMatrix();
      try {
         matrices.translate((this.field_22789 - CANVAS_W * scale * pop) / 2.0F, (this.field_22790 - CANVAS_H * scale * pop) / 2.0F);
         matrices.scale(scale * pop, scale * pop);
         this.draw();
         this.drawTip();
         this.drawMessage();
      } finally {
         matrices.popMatrix();
      }
   }

   /** Fenster mit Rahmen. */
   protected void window(int x, int y, int w, int h) {
      int outer = this.radius == 0 ? 0 : this.radius + 8;
      Ui.box(this.ctx, x - 9, y - 9, w + 18, h + 18, outer == 0 ? 0 : outer + 1, this.look.line);
      if (this.gui.blockFrame()) this.look.drawFrame(this.ctx, x - 8, y - 8, w + 16, h + 16, 8, outer);
      else Ui.fill(this.ctx, this.look.side, x - 8, y - 8, w + 16, h + 16, outer);
   }

   protected void text(String value, int x, int centerY, int room, float scale, int color, int align) {
      Ui.line(this.ctx, value, x, centerY, room, scale, color, align);
   }

   /** Absatz mit Umbruch. Liefert die Hoehe, bei der es weitergeht. */
   protected int paragraph(String value, int x, int y, int room, float scale, int color) {
      for (String part : Ui.wrap(value, room, scale)) {
         Ui.label(this.ctx, part, x, y, Ui.fitted(part, room, scale), color);
         y += Math.round(10.5F * scale);
      }
      return y;
   }

   protected boolean button(String text, int x, int y, int w, int h, int fill, int color) {
      int seen = this.over(x, y, w, h) ? Ui.mix(fill, 0xFFFFFFFF, 0.14F) : fill;
      Ui.box(this.ctx, x, y, w, h, Math.min(6, this.radius), seen);
      Ui.block(this.ctx, text, x + 5, y + h / 2, w - 10, h > 24 ? 2 : 1, this.t, color, 1);
      return this.hit(x, y, w, h);
   }

   /** Knopf in der Akzentfarbe. */
   protected boolean strongButton(String text, int x, int y, int w, int h) {
      return this.button(text, x, y, w, h, this.look.accent(), Ui.onColor(this.look.accent()));
   }

   protected boolean plainButton(String text, int x, int y, int w, int h) {
      return this.button(text, x, y, w, h, this.look.tile.solid(), this.look.tile.ink());
   }

   /** So breit muss ein Knopf fuer diesen Text sein. */
   protected int buttonWidth(String text) {
      return Ui.width(text, this.t) + 16;
   }

   /** Eingabefeld mit blinkendem Strich. */
   protected void field(String value, String hint, boolean active, int x, int y, int w, int h) {
      Ui.fill(this.ctx, this.look.field, x, y, w, h, Math.min(6, this.radius));
      boolean blink = active && System.currentTimeMillis() / 500L % 2L == 0L;
      int room = w - 14;
      if (value.isEmpty()) {
         if (blink) this.ctx.method_25294(x + 7, y + 4, x + 8, y + h - 4, this.look.field.ink());
         this.text(hint, x + 10, y + h / 2, room - 3, this.t, this.look.field.dim(), 0);
      } else {
         float scale = Ui.fitted(value, room - 3, this.t);
         this.text(value, x + 7, y + h / 2, room - 3, this.t, this.look.field.ink(), 0);
         if (blink) {
            int end = x + 8 + Ui.width(value, scale);
            this.ctx.method_25294(end, y + 4, end + 1, y + h - 4, this.look.field.ink());
         }
      }
   }

   /** Erklaerung neben der Maus, fuer dieses Bild. */
   protected void tip(String text) {
      if (text != null && !text.isBlank()) this.tip = text;
   }

   private void drawTip() {
      if (this.tip.isEmpty() || this.held) return;
      float scale = 0.95F * this.t;
      List<String> lines = Ui.wrap(this.tip, 180, scale);
      int w = 0;
      for (String line : lines) w = Math.max(w, Ui.width(line, scale));
      int h = lines.size() * Math.round(10.5F * scale) + 9, x = Math.min(this.mx + 10, CANVAS_W - w - 22), y = this.my + 12;
      if (y + h > CANVAS_H - 4) y = this.my - h - 6;
      Ui.box(this.ctx, x - 1, y - 1, w + 16, h + 2, Math.min(5, this.radius), this.look.accent());
      Ui.box(this.ctx, x, y, w + 14, h, Math.min(5, this.radius), 0xFF14110F);
      int at = y + 5;
      for (String line : lines) {
         Ui.label(this.ctx, line, x + 7, at, scale, 0xFFF7EFE0, false);
         at += Math.round(10.5F * scale);
      }
   }

   /** Kurze Meldung unten in der Mitte. */
   protected void say(String text) {
      this.message = text;
      this.messageUntil = System.currentTimeMillis() + 2600L;
   }

   private void drawMessage() {
      if (System.currentTimeMillis() >= this.messageUntil || this.message.isEmpty()) return;
      List<String> lines = Ui.wrap(this.message, 340, this.t);
      int w = 0;
      for (String line : lines) w = Math.max(w, Ui.width(line, this.t));
      int step = Math.round(10.5F * this.t), h = lines.size() * step + 9, x = (CANVAS_W - w) / 2 - 10, y = CANVAS_H - h - 10;
      Ui.box(this.ctx, x - 1, y - 1, w + 22, h + 2, Math.min(6, this.radius), this.look.accent());
      Ui.box(this.ctx, x, y, w + 20, h, Math.min(6, this.radius), 0xFF14110F);
      int at = y + 5;
      for (String line : lines) {
         Ui.label(this.ctx, line, x + 10 + (w - Ui.width(line, this.t)) / 2.0F, at, this.t, 0xFFF7EFE0, false);
         at += step;
      }
   }

   /** Buchstaben, Ziffern und alles andere, was man sehen kann. */
   protected static boolean printable(char c) {
      return c >= 32 && c != 127 && c != '§';
   }
}
