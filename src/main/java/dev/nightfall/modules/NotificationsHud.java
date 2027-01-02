package dev.nightfall.modules;

import dev.nightfall.gui.HudEditorScreen;
import dev.nightfall.module.HudModule;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Draw;
import dev.nightfall.util.Lang;
import dev.nightfall.util.NotificationCenter;
import dev.nightfall.util.Theme;
import java.util.List;
import net.minecraft.class_332;

public final class NotificationsHud extends HudModule {
   private final NumberSetting maxVisible = this.add(new NumberSetting("Max. Meldungen", 4.0, 1.0, 12.0, 1.0));

   public NotificationsHud() {
      super("Notifications", "Animierte Status- und Warnmeldungen.");
      this.setEnabled(true);
   }

   @Override
   protected int[] defaultPos(int sw, int sh) {
      return new int[]{sw - 198, 8};
   }

   @Override
   protected void draw(class_332 ctx) {
      List<NotificationCenter.Toast> toasts = NotificationCenter.active(System.currentTimeMillis());
      boolean preview = mc.field_1755 instanceof HudEditorScreen;
      int count = Math.min(toasts.size(), this.maxVisible.getInt());
      if (count == 0 && preview) {
         count = 1;
      }

      this.w = 190;
      long now = System.currentTimeMillis();
      int y = 0;
      for (int i = 0; i < count; i++) {
         NotificationCenter.Toast toast = toasts.isEmpty() ? null : toasts.get(toasts.size() - 1 - Math.min(i, toasts.size() - 1));
         float progress = toast == null ? 0.72F : toast.progress(now);
         int offset = Math.round((1.0F - progress) * 8.0F), room = this.w - 16;
         int color = toast == null ? Theme.ACCENT : toast.color;
         // Lange Meldungen brechen um, damit man sie ganz lesen kann.
         List<String> message = Draw.wrap(mc.field_1772, toast == null ? Lang.t("Beispiel-Benachrichtigung") : toast.message, room);
         int height = 21 + message.size() * 10;
         ctx.method_25294(offset, y, this.w, y + height, Theme.HUD_PANEL);
         ctx.method_25294(offset, y, offset + 3, y + height, color);
         Draw.fit(ctx, mc.field_1772, toast == null ? "Nightfall" : toast.title, offset + 8, y + 4, room, Theme.TEXT, true);
         for (int line = 0; line < message.size(); line++) Draw.fit(ctx, mc.field_1772, message.get(line), offset + 8, y + 15 + line * 10, room, Theme.TEXT_DIM, false);
         int barWidth = this.w - offset - 8;
         ctx.method_25294(offset + 4, y + height - 3, offset + 4 + barWidth, y + height - 1, -13619142);
         ctx.method_25294(offset + 4, y + height - 3, offset + 4 + Math.round(barWidth * progress), y + height - 1, color);
         y += height + 4;
      }
      this.h = Math.max(0, y - 4);
   }
}
