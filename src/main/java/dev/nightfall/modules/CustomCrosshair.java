package dev.nightfall.modules;

import java.util.ArrayList;
import java.util.List;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import net.minecraft.class_332;

public final class CustomCrosshair extends Module {
   private final ModeSetting style = this.add(new ModeSetting("Stil", "Kreuz", "Kreuz", "Punkt", "X", "Kreis", "T"));
   private final NumberSetting size = this.add(new NumberSetting("Größe", 6.0, 1.0, 60.0, 1.0));
   private final NumberSetting gap = this.add(new NumberSetting("Abstand", 3.0, 0.0, 40.0, 1.0));
   private final NumberSetting thickness = this.add(new NumberSetting("Dicke", 2.0, 1.0, 16.0, 1.0));
   private final ColorSetting color = this.add(new ColorSetting("Farbe", 0x55AAFF));
   private final ColorSetting targetColor = this.add(new ColorSetting("Ziel-Farbe", 0xFF5555));
   private final ColorSetting outlineColor = this.add(new ColorSetting("Kontur-Farbe", 0x101018));
   private final BoolSetting outline = this.add(new BoolSetting("Kontur", true));
   private final BoolSetting targetColorEnabled = this.add(new BoolSetting("Farbe bei Ziel", true));
   private final BoolSetting centerDot = this.add(new BoolSetting("Mittelpunkt", false));

   private final List<int[]> shapes = new ArrayList<>();

   public CustomCrosshair() {
      super("Custom Crosshair", "Erweitertes Fadenkreuz mit mehreren Formen, Kontur und dynamischer Zielfarbe.", Category.VISUALS);
   }

   private void rect(class_332 ctx, int x1, int y1, int x2, int y2, int fill) {
      if (x2 <= x1 || y2 <= y1) return;
      this.shapes.add(new int[]{x1, y1, x2, y2, fill});
   }

   /** Erst alle Konturen, dann alle Flaechen: So uebermalt keine Kontur die Farbe daneben. */
   private void flush(class_332 ctx) {
      if (this.outline.get()) {
         int border = 0xFF000000 | this.outlineColor.rgb();
         for (int[] s : this.shapes) ctx.method_25294(s[0] - 1, s[1] - 1, s[2] + 1, s[3] + 1, border);
      }
      for (int[] s : this.shapes) ctx.method_25294(s[0], s[1], s[2], s[3], s[4]);
      this.shapes.clear();
   }

   private void arm(class_332 ctx, int cx, int cy, int dx, int dy, int length, int thickness, int color) {
      int x1 = cx + dx * (this.gap.getInt() + 1);
      int y1 = cy + dy * (this.gap.getInt() + 1);
      int x2 = cx + dx * (this.gap.getInt() + length + 1);
      int y2 = cy + dy * (this.gap.getInt() + length + 1);
      if (dx != 0) {
         int left = Math.min(x1, x2);
         int right = Math.max(x1, x2) + 1;
         rect(ctx, left, cy - thickness / 2, right, cy - thickness / 2 + thickness, color);
      } else {
         int top = Math.min(y1, y2);
         int bottom = Math.max(y1, y2) + 1;
         rect(ctx, cx - thickness / 2, top, cx - thickness / 2 + thickness, bottom, color);
      }
   }

   @Override
   public void renderHud(class_332 ctx) {
      if (mc.field_1690 == null || mc.field_1690.field_1842 || mc.field_1724 == null || mc.field_1687 == null || mc.field_1755 != null) return;
      int cx = ctx.method_51421() / 2;
      int cy = ctx.method_51443() / 2;
      int s = this.size.getInt();
      int t = this.thickness.getInt();
      int c = this.targetColorEnabled.get() && mc.field_1692 != null
         ? 0xFF000000 | this.targetColor.rgb()
         : 0xFF000000 | this.color.rgb();

      if (this.style.is("Punkt")) {
         rect(ctx, cx - t, cy - t, cx + t + 1, cy + t + 1, c);
      } else if (this.style.is("X")) {
         for (int i = -s; i <= s; i++) {
            rect(ctx, cx + i, cy + i, cx + i + t, cy + i + t, c);
            rect(ctx, cx + i, cy - i, cx + i + t, cy - i + t, c);
         }
      } else if (this.style.is("Kreis")) {
         int radius = s + this.gap.getInt();
         for (int i = 0; i < 48; i++) {
            double a = Math.PI * 2.0 * i / 48.0;
            int x = cx + (int)Math.round(Math.cos(a) * radius);
            int y = cy + (int)Math.round(Math.sin(a) * radius);
            rect(ctx, x - t / 2, y - t / 2, x - t / 2 + t, y - t / 2 + t, c);
         }
      } else if (this.style.is("T")) {
         arm(ctx, cx, cy, -1, 0, s, t, c);
         arm(ctx, cx, cy, 1, 0, s, t, c);
         rect(ctx, cx - t / 2, cy - s - this.gap.getInt(), cx - t / 2 + t, cy + 1, c);
      } else {
         arm(ctx, cx, cy, -1, 0, s, t, c);
         arm(ctx, cx, cy, 1, 0, s, t, c);
         arm(ctx, cx, cy, 0, -1, s, t, c);
         arm(ctx, cx, cy, 0, 1, s, t, c);
      }
      if (this.centerDot.get()) rect(ctx, cx, cy, cx + 1, cy + 1, c);
      this.flush(ctx);
   }
}
