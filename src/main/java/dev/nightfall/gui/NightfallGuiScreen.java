package dev.nightfall.gui;

import dev.nightfall.config.Config;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.ModuleNames;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.EntityTypeSetting;
import dev.nightfall.module.setting.KeySetting;
import dev.nightfall.module.setting.ListSetting;
import dev.nightfall.module.setting.MapSetting;
import dev.nightfall.module.setting.MessageListSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.module.setting.Setting;
import dev.nightfall.module.setting.StringSetting;
import dev.nightfall.modules.BlockESP;
import dev.nightfall.modules.EntityEsp;
import dev.nightfall.modules.GUITheme;
import dev.nightfall.util.Keys;
import dev.nightfall.util.Lang;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_310;
import net.minecraft.class_437;

/** Das Menue: links die Bereiche, in der Mitte die Module, rechts die Einstellungen. Die letzte Seite ist das Aussehen. */
public final class NightfallGuiScreen extends ThemedScreen {
   private static final String PAGE = "Config";
   private static final String[] TABS = {"Combat", "Movement", "Visuals", "Player", "World", "Misc", "HUD", PAGE};
   /** Module, bei denen die Feineinstellungen aufgeklappt sind. */
   private static final Set<String> OPEN = new HashSet<>();
   private String tab = "Combat";
   private Module selected;
   /** Das Modul vom letzten Mal. Es steht ganz oben, bis das Menue wieder zugeht. */
   private final Module last;
   private String search = "";
   /** Beim Oeffnen kann man sofort lostippen. */
   private boolean searching = true;
   private boolean favorites;
   private int scroll;
   private int detailScroll;
   private int pageScroll;
   private boolean overDetail;
   private Module bindingModule;
   private KeySetting bindingKey;
   private Setting<?> slider;
   private int sliderX;
   private int sliderW;
   private MenuTheme.Part lightSlider;
   /** Flaeche, auf der die Einstellungen gerade gezeichnet werden. */
   private MenuTheme.Surface on;
   /** Die Taste, mit der das Menue aufging, ist noch gedrueckt. */
   private boolean keyReleased;
   private Module sureReset;
   private long sureUntil;
   private final Map<String, MenuTheme> previews = new HashMap<>();
   private String previewStamp = "";

   public NightfallGuiScreen() {
      super("Nightfall", null);
      Module found = null;
      for (Module module : ModuleManager.all()) if (module.getName().equals(Config.lastModule) && !(module instanceof GUITheme)) found = module;
      this.last = found;
      if (found != null) {
         this.tab = tabOf(found);
         this.selected = found;
      }
   }

   @Override
   public void method_25432() {
      if (this.selected != null) Config.lastModule = this.selected.getName();
      super.method_25432();
   }

   // ---------------------------------------------------------------- Namen

   static String tabOf(Module module) {
      Category category = module.getCategory();
      return switch (category) {
         case COMBAT -> "Combat";
         case MOVEMENT -> "Movement";
         case VISUALS -> "Visuals";
         case PLAYER -> "Player";
         case WORLD, BASEFINDER -> "World";
         case MISC -> "Misc";
         case HUD -> "HUD";
      };
   }

   private static String tabName(String tab) {
      return switch (tab) {
         case "Combat" -> Lang.t("Kampf", "Combat");
         case "Movement" -> Lang.t("Bewegung", "Movement");
         case "Visuals" -> Lang.t("Optik", "Visuals");
         case "Player" -> Lang.t("Spieler", "Player");
         case "World" -> Lang.t("Welt", "World");
         case "Misc" -> Lang.t("Sonstiges", "Misc");
         case "HUD" -> Lang.t("Anzeigen", "Displays");
         default -> Lang.t("Menü", "Menu");
      };
   }

   // ---------------------------------------------------------------- Tastatur

   /** Die gewaehlte Taste oder Maustaste. Esc bricht ab, Entf entfernt sie. */
   private boolean bind(int key) {
      if (this.bindingKey != null) {
         if (key != 256) {
            boolean remove = key == 259 || key == 261;
            this.bindingKey.set(remove ? -1 : key);
            this.say(remove ? Lang.t("Taste entfernt", "Key removed") : Lang.t("Taste: ", "Key: ") + keyName(this.bindingKey.get()));
            Config.save();
         }
         this.bindingKey = null;
         return true;
      }
      if (this.bindingModule != null) {
         if (key == 259 || key == 261) {
            this.bindingModule.setKey(-1);
            this.say(Lang.t("Taste entfernt", "Key removed"));
         } else if (key != 256) {
            String problem = ModuleManager.assignKey(this.bindingModule, key);
            this.say(problem == null ? this.bindingModule.getName() + ": " + keyName(key) : problem);
         }
         Config.save();
         this.bindingModule = null;
         return true;
      }
      return true;
   }

   @Override
   public boolean method_25402(net.minecraft.class_11909 click, boolean doubled) {
      if (this.bindingKey != null || this.bindingModule != null) {
         // Der Linksklick bedient das Menue, alle anderen Maustasten lassen sich belegen.
         if (click.method_74245() > 0) return this.bind(Keys.MOUSE + click.method_74245());
         this.bindingKey = null;
         this.bindingModule = null;
      } else if (Config.guiKey >= Keys.MOUSE && click.method_74245() == Config.guiKey - Keys.MOUSE) {
         if (this.keyReleased) this.method_25419();
         return true;
      }
      return super.method_25402(click, doubled);
   }

   @Override
   public boolean method_25404(class_11908 input) {
      int key = input.comp_4795();
      if (this.bindingKey != null || this.bindingModule != null) return this.bind(key);
      if (key == Config.guiKey) {
         // Die noch gedrueckte Oeffnen-Taste darf das Menue nicht gleich wieder schliessen.
         boolean letter = this.searching && !this.search.isEmpty() && key < 256;
         if (this.keyReleased && !letter) this.method_25419();
         return true;
      }
      if (key == 256) {
         if (this.search.isEmpty()) this.method_25419();
         else this.find("");
      } else if (key == 259 && this.searching) {
         this.find(this.search.isEmpty() || input.method_74240() ? "" : this.search.substring(0, this.search.length() - 1));
      } else if (key == 257 || key == 335) {
         this.searching = false;
      } else if (key == 70 && input.method_74240()) {
         this.searching = true;
      }
      return true;
   }

   @Override
   public boolean method_25400(class_11905 typed) {
      if (!this.searching || this.bindingKey != null || this.bindingModule != null || !this.keyReleased) return true;
      for (char c : typed.method_74226().toCharArray()) if (printable(c) && this.search.length() < 40) this.find(this.search + c);
      return true;
   }

   private void find(String text) {
      this.search = text;
      this.scroll = 0;
   }

   @Override
   public boolean method_25401(double x, double y, double horizontal, double vertical) {
      int step = (int)Math.round(vertical * 20.0);
      if (this.tab.equals(PAGE) && this.search.isEmpty()) this.pageScroll = Math.max(0, this.pageScroll - step);
      else if (this.overDetail) this.detailScroll = Math.max(0, this.detailScroll - step);
      else this.scroll = Math.max(0, this.scroll - step);
      return true;
   }

   static String keyName(int key) {
      return key < 0 ? Lang.t("keine", "none") : Keys.name(key);
   }

   // ---------------------------------------------------------------- Aufbau

   @Override
   protected void draw() {
      if (!this.keyReleased) this.keyReleased = !Keys.down(class_310.method_1551().method_22683().method_4490(), Config.guiKey);
      final int x = 20, y = 24, w = 520, h = 267;
      int alpha = this.gui.menuAlpha(), navW = this.navWidth(), detailW = Math.round(108.0F + 62.0F * this.t);
      boolean page = this.tab.equals(PAGE) && this.search.isEmpty();
      this.window(x, y, w, h);
      Ui.fill(this.ctx, this.look.side, x, y, navW, h, this.radius, true, false, alpha);
      Ui.fill(this.ctx, this.look.window, x + navW, y, w - navW - (page ? 0 : detailW), h, this.radius, false, page, alpha);
      if (!page) Ui.fill(this.ctx, this.look.side, x + w - detailW, y, detailW, h, this.radius, false, true, alpha);
      this.drawNav(x, y, navW, h);
      if (page) {
         this.overDetail = false;
         this.drawPage(x + navW + 10, y + 9, w - navW - 20, h - 16);
      } else {
         this.drawList(x + navW + 7, y + 7, w - navW - detailW - 14, h - 14);
         this.overDetail = this.over(x + w - detailW, y, detailW, h);
         if (this.selected != null) this.drawDetail(this.selected, x + w - detailW + 8, y + 8, detailW - 16, h - 15);
      }
      if (!this.held) {
         if (this.slider != null || this.lightSlider != null) Config.save();
         this.slider = null;
         this.lightSlider = null;
      }
   }

   private int icon() {
      return Math.round(16.0F * this.gui.itemScale());
   }

   private int navWidth() {
      int name = 0;
      for (String tab : TABS) name = Math.max(name, Ui.width(tabName(tab), this.t));
      return Math.max(8 + 5 + this.icon() + 5 + name + 5 + Ui.width("00", this.t) + 11, 10 + this.icon() + 5 + Ui.width("Nightfall", this.t * 1.25F) + 8);
   }

   private void drawNav(int x, int y, int w, int h) {
      int icon = this.icon(), headH = Math.max(26, icon + 10);
      MenuTheme.drawItem(this.ctx, this.look.logo(), x + 10, y + 4 + (headH - icon) / 2.0F, icon);
      this.text("Nightfall", x + 10 + icon + 5, y + 4 + headH / 2, w - icon - 20, this.t * 1.25F, this.look.side.ink(), 0);
      int rowH = Math.min((h - headH - 12) / TABS.length, Math.max(26, icon + 8)), at = y + headH + 7;
      for (String tab : TABS) {
         boolean active = tab.equals(this.tab) && this.search.isEmpty();
         if (active) Ui.box(this.ctx, x + 5, at, w - 10, rowH - 2, Math.min(6, this.radius), this.look.accent());
         else if (this.over(x + 5, at, w - 10, rowH - 2)) Ui.box(this.ctx, x + 5, at, w - 10, rowH - 2, Math.min(6, this.radius), Ui.alpha(this.look.accent(), 70));
         int color = active ? Ui.onColor(this.look.accent()) : this.look.side.ink(), mid = at + (rowH - 2) / 2, count = Ui.width("00", this.t);
         MenuTheme.drawItem(this.ctx, this.look.tabIcon(tab), x + 10, mid - icon / 2.0F, icon);
         this.text(tabName(tab), x + 10 + icon + 5, mid, w - icon - count - 28, this.t, color, 0);
         int on = 0;
         for (Module module : ModuleManager.all()) if (module.isEnabled() && !(module instanceof GUITheme) && tab.equals(tabOf(module))) on++;
         if (on > 0 && !tab.equals(PAGE)) this.text(String.valueOf(on), x + w - 10 - count, mid, count, this.t, color, 2);
         if (this.hit(x + 5, at, w - 10, rowH - 2)) {
            this.tab = tab;
            this.find("");
            this.searching = false;
            this.pageScroll = 0;
         }
         at += rowH;
      }
   }

   // ---------------------------------------------------------------- Liste der Module

   private static String plain(String text) {
      return text.toLowerCase(Locale.ROOT).replace(" ", "").replace("-", "");
   }

   /** Je kleiner, desto besser passt es. -1: passt nicht. Auch der fruehere Name zaehlt. */
   private static int rank(Module module, String query) {
      String name = plain(module.getName()), former = plain(ModuleNames.former(module.getName()));
      if (name.startsWith(query)) return 0;
      if (!former.isEmpty() && former.startsWith(query)) return 1;
      if (name.contains(query) || former.contains(query)) return 2;
      return plain(module.getDescription()).contains(query) ? 3 : -1;
   }

   private List<Module> shown() {
      List<Module> out = new ArrayList<>();
      String query = plain(this.search);
      for (Module module : ModuleManager.all()) {
         if (this.favorites && !module.isFavorite()) continue;
         if (query.isEmpty() ? !(module instanceof GUITheme) && tabOf(module).equals(this.tab) : rank(module, query) >= 0) out.add(module);
      }
      out.sort((a, b) -> {
         int by = query.isEmpty() ? 0 : rank(a, query) - rank(b, query);
         return by != 0 ? by : a.getName().compareToIgnoreCase(b.getName());
      });
      return out;
   }

   private void drawList(int x, int y, int w, int h) {
      int fieldH = Math.max(20, Math.round(9.0F * this.t) + 10), gap = this.gui.spacing();
      this.field(this.search, Lang.t("Modul suchen", "Search modules"), this.searching, x, y, w - fieldH - 4, fieldH);
      Ui.box(this.ctx, x + w - fieldH, y, fieldH, fieldH, Math.min(6, this.radius), this.favorites ? this.look.accent() : this.look.field.solid());
      MenuTheme.drawItem(this.ctx, "nether_star", x + w - fieldH + (fieldH - 14) / 2.0F, y + (fieldH - 14) / 2.0F, 14);
      if (this.over(x + w - fieldH, y, fieldH, fieldH)) this.tip(Lang.t("Nur Favoriten zeigen", "Only show favorites"));
      if (this.hit(x + w - fieldH, y, fieldH, fieldH)) {
         this.favorites = !this.favorites;
         this.scroll = 0;
      } else if (this.hit(x, y, w - fieldH - 4, fieldH)) {
         this.searching = true;
      } else if (this.clicked()) {
         this.searching = false;
      }

      List<Module> modules = this.shown();
      boolean marked = this.last != null && this.search.isEmpty() && !this.favorites;
      if (marked) modules.remove(this.last);
      if (!modules.isEmpty() && (this.selected == null || !modules.contains(this.selected) && !(marked && this.selected == this.last))) {
         this.select(marked && tabOf(this.last).equals(this.tab) ? this.last : modules.get(0));
      }
      int listY = y + fieldH + 6, listH = y + h - listY, slot = this.icon() + 6, cardH = Math.max(32, slot + 8);
      int columns = (w - 4 - gap) / 2 >= slot + 36 + Math.round(44.0F * this.t) ? 2 : 1, cardW = (w - 4 - gap * (columns - 1)) / columns;
      int top = marked ? cardH + gap : 0, rows = (modules.size() + columns - 1) / columns, content = top + Math.max(0, rows * (cardH + gap) - gap);
      this.scroll = Math.max(0, Math.min(this.scroll, Math.max(0, content - listH)));
      this.inside(x, listY, w, listH, () -> {
         if (marked) this.card(this.last, x, listY - this.scroll, w - 4, cardH, true);
         for (int i = 0; i < modules.size(); i++) {
            int cx = x + i % columns * (cardW + gap), cy = listY + top + i / columns * (cardH + gap) - this.scroll;
            if (cy + cardH >= listY && cy <= listY + listH) this.card(modules.get(i), cx, cy, cardW, cardH, false);
         }
         if (modules.isEmpty()) {
            this.paragraph(this.favorites ? Lang.t("Hier sind noch keine Favoriten. Rechts kannst du ein Modul als Favorit markieren.", "No favorites here yet. You can mark a module as a favorite on the right.")
               : Lang.t("Nichts gefunden", "Nothing found"), x + 4, listY + top + 8, w - 10, this.t, this.look.window.dim());
         }
      });
      Ui.scrollBar(this.ctx, x + w - 2, listY, listH, content, this.scroll, this.look.accent());
   }

   private void select(Module module) {
      if (module instanceof GUITheme) {
         this.tab = PAGE;
         this.find("");
         return;
      }
      if (this.selected != module) this.detailScroll = 0;
      this.selected = module;
   }

   private void card(Module module, int x, int y, int w, int h, boolean marked) {
      boolean on = module.isEnabled(), chosen = module == this.selected, page = module instanceof GUITheme;
      MenuTheme.Surface tile = on ? this.look.tileOn : this.look.tile;
      int r = Math.min(6, this.radius), slot = this.icon() + 6, mid = y + h / 2;
      if (chosen || marked) {
         Ui.box(this.ctx, x, y, w, h, r, chosen ? this.look.high(tile) : this.look.accent());
         Ui.fill(this.ctx, tile, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1));
      } else {
         Ui.fill(this.ctx, tile, x, y, w, h, r);
      }
      if (this.over(x, y, w, h)) Ui.box(this.ctx, x, y, w, h, r, Ui.alpha(this.look.accent(), 46));
      Ui.fill(this.ctx, this.look.field, x + 4, mid - slot / 2, slot, slot, Math.min(4, this.radius));
      MenuTheme.drawItem(this.ctx, this.look.moduleIcon(module), x + 4 + (slot - this.icon()) / 2.0F, mid - slot / 2 + (slot - this.icon()) / 2.0F, this.icon());
      if (!on) Ui.box(this.ctx, x + 4, mid - slot / 2, slot, slot, Math.min(4, this.radius), Ui.alpha(this.look.field.solid(), 130));
      int textX = x + slot + 9, room = w - slot - 9 - (page ? 5 : 27);
      if (marked) {
         int move = Math.round(5.0F * this.t);
         this.text(module.getName(), textX, mid - move, room, this.t, tile.ink(), 0);
         this.text(Lang.t("Zuletzt geöffnet", "Last opened"), textX, mid + move, room, this.t * 0.85F, Ui.mix(tile.ink(), tile.solid(), 0.25F), 0);
      } else {
         Ui.block(this.ctx, module.getName(), textX, mid, room, 2, this.t, tile.ink(), 0);
      }
      if (!page) Ui.toggle(this.ctx, this.look, x + w - 23, mid, on, this.radius);
      if (!page && (this.hit(x + w - 27, y, 27, h) || this.hitRight(x, y, w, h))) {
         module.toggle();
         Config.save();
      } else if (this.hit(x, y, w, h)) {
         this.select(module);
      }
   }

   // ---------------------------------------------------------------- Einstellungen eines Moduls

   private void drawDetail(Module module, int x, int y, int w, int h) {
      this.on = this.look.side;
      int slot = 36;
      Ui.fill(this.ctx, this.look.field, x, y, slot, slot, Math.min(6, this.radius));
      MenuTheme.drawItem(this.ctx, this.look.moduleIcon(module), x + 4, y + 4, 28);
      String key = "module/" + module.getName();
      if (this.over(x, y, slot, slot)) this.tip(Lang.t("Anklicken: anderes Bild für dieses Modul. Rechtsklick: normales Bild.", "Click: another picture for this module. Right click: normal picture."));
      if (this.hit(x, y, slot, slot)) {
         this.open(PickerScreen.items(this, Lang.t("Bild für ", "Picture for ") + module.getName(), id -> this.gui.icon(key, id)));
      } else if (this.hitRight(x, y, slot, slot)) {
         this.gui.icon(key, null);
      }
      Ui.block(this.ctx, module.getName(), x + slot + 7, y + 11, w - slot - 7, 2, this.t * 1.15F, this.look.side.ink(), 0);
      boolean on = module.isEnabled();
      Ui.toggle(this.ctx, this.look, x + slot + 7, y + 29, on, this.radius);
      this.text(on ? Lang.t("an", "on") : Lang.t("aus", "off"), x + slot + 31, y + 29, w - slot - 34, this.t, this.look.side.dim(), 0);
      if (this.hit(x + slot + 4, y + 22, w - slot - 4, 14)) {
         module.toggle();
         Config.save();
      }

      int top = y + slot + 6, room = y + h - top;
      int[] end = new int[1];
      this.inside(x - 4, top, w + 8, room, () -> {
         int at = this.paragraph(module.getDescription(), x, top - this.detailScroll, w, this.t * 0.92F, this.look.side.dim()) + 4;
         at = this.keyRow(module, x, at, w);
         at = this.boolRow(Lang.t("Favorit", "Favorite"), module.isFavorite(), x, at, w, () -> module.setFavorite(!module.isFavorite()));
         this.ctx.method_25294(x, at + 1, x + w, at + 2, Ui.alpha(this.look.side.dim(), 90));
         at += 5;
         List<Setting<?>> fine = new ArrayList<>();
         for (Setting<?> setting : module.getSettings()) {
            if (setting instanceof MapSetting || !Lang.useful(module, setting)) continue;
            if (Lang.fine(module, setting)) fine.add(setting);
            else at = this.row(module, setting, x, at, w);
         }
         if (fine.size() == 1) at = this.row(module, fine.get(0), x, at, w);
         else if (!fine.isEmpty()) {
            boolean open = OPEN.contains(module.getName());
            int lineH = Math.round(10.0F * this.t) + 8;
            if (this.plainButton(open ? Lang.t("Weniger anzeigen", "Show less") : Lang.t("Feineinstellungen", "Fine tuning") + " (" + fine.size() + ")", x, at + 2, w, lineH)) {
               if (!OPEN.remove(module.getName())) OPEN.add(module.getName());
            }
            at += lineH + 6;
            if (open) for (Setting<?> setting : fine) at = this.row(module, setting, x, at, w);
         }
         boolean changed = false;
         for (Setting<?> setting : module.getSettings()) changed |= resettable(setting) && !setting.isDefault();
         if (changed) {
            int lineH = Math.round(10.0F * this.t) + 8;
            boolean sure = this.sureReset == module && System.currentTimeMillis() < this.sureUntil;
            if (this.button(sure ? Lang.t("Wirklich zurücksetzen?", "Really reset?") : Lang.t("Auf Standard zurücksetzen", "Reset to default"), x, at + 4, w, lineH,
               sure ? RED : this.look.tile.solid(), sure ? 0xFFFFFFFF : this.look.tile.ink())) {
               if (sure) {
                  for (Setting<?> setting : module.getSettings()) if (resettable(setting)) setting.reset();
                  this.sureReset = null;
                  Config.save();
               } else {
                  this.sureReset = module;
                  this.sureUntil = System.currentTimeMillis() + 3500L;
               }
            }
            at += lineH + 8;
         }
         end[0] = at;
      });
      int content = end[0] + this.detailScroll - top;
      this.detailScroll = Math.max(0, Math.min(this.detailScroll, Math.max(0, content - room)));
      Ui.scrollBar(this.ctx, x + w + 4, top, room, content, this.detailScroll, this.look.accent());
   }

   /** Listen, Texte und Tasten bleiben beim Zuruecksetzen stehen. */
   private static boolean resettable(Setting<?> setting) {
      return setting instanceof BoolSetting || setting instanceof NumberSetting || setting instanceof ModeSetting || setting instanceof ColorSetting;
   }

   private void open(class_437 screen) {
      class_310.method_1551().method_1507(screen);
   }

   private int step() {
      return Math.round(10.0F * this.t);
   }

   /** Beschriftung ueber beliebig viele Zeilen. Liefert ihre Hoehe. */
   private int labels(String text, int x, int y, int room, int color, boolean draw) {
      List<String> lines = Ui.wrap(text, room, this.t);
      if (draw) for (int i = 0; i < lines.size(); i++) this.text(lines.get(i), x, y + this.step() * i + this.step() / 2 + 1, room, this.t, color, 0);
      return lines.size() * this.step();
   }

   private void hover(int x, int y, int w, int h) {
      if (this.over(x, y, w, h)) Ui.box(this.ctx, x - 3, y, w + 6, h, Math.min(4, this.radius), Ui.alpha(this.look.accent(), 42));
   }

   private int keyRow(Module module, int x, int y, int w) {
      String value = this.bindingModule == module ? Lang.t("Taste oder Maustaste", "Key or mouse button") : keyName(module.getKey());
      int h = this.valueRow(Lang.t("Taste zum Ein- und Ausschalten", "Key to turn it on and off"), value, x, y, w, this.bindingModule == module);
      if (this.over(x, y, w, h)) this.tip(Lang.t("Anklicken und dann eine Taste oder Maustaste drücken. Rechtsklick entfernt die Taste.", "Click and then press a key or mouse button. Right click removes the key."));
      if (this.hit(x, y, w, h)) {
         this.bindingModule = module;
         this.searching = false;
      } else if (this.hitRight(x, y, w, h)) {
         module.setKey(-1);
         Config.save();
      }
      return y + h;
   }

   private int boolRow(String label, boolean on, int x, int y, int w, Runnable toggle) {
      int text = this.labels(label, x, 0, w - 25, 0, false), h = Math.max(15, text + 5);
      this.hover(x, y, w, h);
      this.labels(label, x, y + (h - text) / 2, w - 25, this.on.ink(), true);
      Ui.toggle(this.ctx, this.look, x + w - 19, y + h / 2, on, this.radius);
      if (this.hit(x, y, w, h)) {
         toggle.run();
         Config.save();
      }
      return y + h;
   }

   /** Beschriftung mit einem Wert im farbigen Feld: in einer Zeile oder, wenn es nicht passt, darunter. */
   private int valueRow(String label, String value, int x, int y, int w, boolean active) {
      int valueW = Math.min(w, Ui.width(value, this.t) + 10), line = this.step() + 6;
      boolean below = Ui.width(label, this.t) + valueW + 6 > w;
      int text = this.labels(label, x, 0, below ? w : w - valueW - 6, 0, false), h = below ? text + line + 4 : Math.max(line, text) + 2;
      this.hover(x, y, w, h);
      this.labels(label, x, y + (below ? 1 : (h - text) / 2), below ? w : w - valueW - 6, this.on.ink(), true);
      int at = below ? y + text + 3 : y + (h - line) / 2 + 1, fill = active ? GREEN : this.look.accent();
      Ui.box(this.ctx, x + w - valueW, at, valueW, line - 2, Math.min(4, this.radius), fill);
      this.text(value, x + w - valueW + 5, at + line / 2 - 1, valueW - 10, this.t, Ui.onColor(fill), 1);
      return h;
   }

   private String valueOf(Module module, Setting<?> setting) {
      if (setting instanceof ModeSetting mode) return Lang.value(module, mode.get());
      if (setting instanceof KeySetting key) return this.bindingKey == key ? Lang.t("Taste oder Maustaste", "Key or mouse button") : keyName(key.get());
      int count = setting instanceof ListSetting list ? list.get().size() : setting instanceof MessageListSetting list ? list.get().size() : setting instanceof EntityTypeSetting list ? list.get().size() : 0;
      return count == 0 ? Lang.t("auswählen", "choose") : count == 1 ? Lang.t("1 Eintrag", "1 entry") : count + Lang.t(" Einträge", " entries");
   }

   private static String numberOf(Module module, NumberSetting number) {
      String unit = Lang.unit(module, number), text = number.display();
      return unit.isEmpty() ? text : unit.equals("%") || unit.equals("x") ? text + (unit.equals("x") ? "x" : " %") : text + " " + unit;
   }

   private int row(Module module, Setting<?> setting, int x, int y, int w) {
      String label = Lang.label(module, setting);
      int h;
      if (setting instanceof BoolSetting bool) {
         h = this.boolRow(label, bool.get(), x, y, w, bool::toggle) - y;
      } else if (setting instanceof NumberSetting number) {
         h = this.numberRow(module, number, label, x, y, w);
      } else if (setting instanceof ColorSetting color) {
         h = this.colorRow(module, color, label, x, y, w);
      } else if (setting instanceof StringSetting text) {
         h = this.labels(label, x, y + 2, w, this.on.ink(), true) + this.step() + 14;
         this.field(text.get(), Lang.t("leer", "empty"), false, x, y + h - this.step() - 11, w, this.step() + 8);
         if (this.hit(x, y, w, h)) this.open(new InputScreen(this, label, Lang.help(module, setting), text.get(), text.maxLength(), value -> {
            text.set(value);
            return true;
         }));
      } else {
         h = this.valueRow(label, this.valueOf(module, setting), x, y, w, setting == this.bindingKey);
         if (this.hit(x, y, w, h)) this.choose(module, setting, label, true);
         else if (this.hitRight(x, y, w, h)) this.choose(module, setting, label, false);
      }
      if (this.over(x, y, w, h)) this.tip(Lang.help(module, setting));
      return y + h + 2;
   }

   private int numberRow(Module module, NumberSetting number, String label, int x, int y, int w) {
      String value = numberOf(module, number);
      int valueW = Math.min(w / 2 + 10, Ui.width(value, this.t) + 2);
      int text = this.labels(label, x, 0, w - valueW - 5, 0, false), h = text + 15;
      this.hover(x, y, w, h);
      this.labels(label, x, y + 2, w - valueW - 5, this.on.ink(), true);
      this.text(value, x + w - valueW, y + 2 + this.step() / 2 + 1, valueW, this.t, this.look.high(this.on), 2);
      int track = y + text + 6, fill = (int)Math.round((w - 7) * number.fraction());
      Ui.box(this.ctx, x, track, w, 4, Math.min(2, this.radius), this.look.field.solid());
      if (fill > 1) Ui.box(this.ctx, x, track, fill + 3, 4, Math.min(2, this.radius), this.look.accent());
      Ui.box(this.ctx, x + fill, track - 2, 7, 8, Math.min(3, this.radius), this.on.ink());
      if (this.slider == number) number.setFraction((this.mx - this.sliderX) / (double)Math.max(1, this.sliderW));
      if (this.hit(x - 2, track - 4, w + 4, 12)) {
         this.slider = number;
         this.sliderX = x + 3;
         this.sliderW = w - 7;
         number.setFraction((this.mx - this.sliderX) / (double)Math.max(1, this.sliderW));
      } else if (this.hit(x, y, w, h)) {
         this.type(number, label);
      } else if (this.hitRight(x, y, w, h)) {
         number.reset();
         Config.save();
      }
      return h;
   }

   private int colorRow(Module module, ColorSetting color, String label, int x, int y, int w) {
      int text = this.labels(label, x, 0, w - 22, 0, false), h = Math.max(14, text + 5);
      this.hover(x, y, w, h);
      this.labels(label, x, y + (h - text) / 2, w - 22, this.on.ink(), true);
      Ui.box(this.ctx, x + w - 17, y + h / 2 - 5, 17, 10, Math.min(3, this.radius), this.on.ink());
      Ui.box(this.ctx, x + w - 16, y + h / 2 - 4, 15, 8, Math.min(2, this.radius), 0xFF000000 | color.rgb());
      if (this.hit(x, y, w, h)) this.open(new ColorScreen(this, label, color));
      else if (this.hitRight(x, y, w, h)) {
         color.reset();
         Config.save();
      }
      return h;
   }

   /** Zeigt ein Modul und oeffnet gleich das Fenster zu einer seiner Einstellungen. */
   public void edit(Module module, Setting<?> setting) {
      this.tab = tabOf(module);
      this.select(module);
      String label = Lang.label(module, setting);
      if (setting instanceof ColorSetting color) this.open(new ColorScreen(this, label, color));
      else if (setting instanceof NumberSetting number) this.type(number, label);
      else this.choose(module, setting, label, true);
   }

   private void type(NumberSetting number, String label) {
      String range = Lang.t("Von ", "From ") + number.text(number.min) + Lang.t(" bis ", " to ") + number.text(number.max);
      this.open(new InputScreen(this, label, range, number.display(), 12, number::setText));
   }

   private void choose(Module module, Setting<?> setting, String label, boolean leftClick) {
      if (setting instanceof ModeSetting mode) {
         if (leftClick && mode.modes().length > 3) this.open(new ChoiceScreen(this, label, module, mode));
         else {
            mode.cycle(leftClick ? 1 : -1);
            Config.save();
         }
      } else if (setting instanceof KeySetting key) {
         if (leftClick) {
            this.bindingKey = key;
            this.searching = false;
         } else {
            key.set(-1);
            Config.save();
         }
      } else if (!leftClick) {
         return;
      } else if (setting instanceof EntityTypeSetting types) {
         this.open(PickerScreen.entities(this, label, types::has, id -> {
            if (!types.remove(id)) types.add(id);
         }, () -> types.get().clear()));
      } else if (setting instanceof MessageListSetting messages) {
         this.open(new ListScreen(this, label, () -> new ArrayList<>(messages.get()), messages::addMessage, messages::removeMessage));
      } else if (setting instanceof ListSetting list) {
         switch (list.getName()) {
            case "Freunde" -> this.open(new FriendScreen(this));
            case "Eigene Block-IDs" -> {
               BlockESP esp = ModuleManager.get(BlockESP.class);
               this.open(PickerScreen.blocks(this, label, esp::isBlockSelected, esp::toggleBlock, esp::clearBlockSelection));
            }
            case "Entity-Index öffnen" -> {
               EntityEsp esp = ModuleManager.get(EntityEsp.class);
               this.open(PickerScreen.entities(this, label, esp::isEntitySelected, esp::toggleEntity, esp::clearEntitySelection));
            }
            default -> this.open(new ListScreen(this, label, () -> new ArrayList<>(list.get()), list::add, list::remove));
         }
      }
   }

   // ---------------------------------------------------------------- Seite "Menue": Aussehen und Sprache

   private static String partName(MenuTheme.Part part) {
      return switch (part) {
         case BACK -> Lang.t("Hintergrund", "Background");
         case FRAME -> Lang.t("Rand", "Border");
         case WINDOW -> Lang.t("Fenster in der Mitte", "Window in the middle");
         case SIDE -> Lang.t("Leisten links und rechts", "Bars left and right");
         case TILE -> Lang.t("Module, die aus sind", "Modules that are off");
         case TILE_ON -> Lang.t("Module, die an sind", "Modules that are on");
         case FIELD -> Lang.t("Felder hinter den Items", "Slots behind the items");
      };
   }

   private int headline(String text, int x, int y, int w) {
      this.text(text, x, y + 6, w, this.t * 1.15F, this.look.window.ink(), 0);
      return y + Math.round(12.0F * this.t) + 3;
   }

   private void drawPage(int x, int y, int w, int h) {
      // Kopf: Sprache und Zuruecksetzen bleiben immer sichtbar.
      int headH = Math.max(18, Math.round(10.0F * this.t) + 8);
      ModeSetting language = this.gui.language();
      String reset = System.currentTimeMillis() < this.sureUntil && this.sureReset == this.gui ? Lang.t("Wirklich?", "Really?") : Lang.t("Zurücksetzen", "Reset");
      int resetW = this.buttonWidth(Lang.t("Zurücksetzen", "Reset")), langW = Math.max(this.buttonWidth("Deutsch"), this.buttonWidth("English"));
      this.text(Lang.t("Menü", "Menu"), x, y + headH / 2, w - resetW - langW * 2 - 24, this.t * 1.4F, this.look.window.ink(), 0);
      int at = x + w - resetW;
      boolean sure = System.currentTimeMillis() < this.sureUntil && this.sureReset == this.gui;
      if (this.button(reset, at, y, resetW, headH, sure ? RED : this.look.tile.solid(), sure ? 0xFFFFFFFF : this.look.tile.ink())) {
         if (sure) {
            this.gui.resetMenu();
            this.sureReset = null;
            Config.save();
         } else {
            this.sureReset = this.gui;
            this.sureUntil = System.currentTimeMillis() + 3500L;
         }
      }
      if (this.over(at, y, resetW, headH)) this.tip(Lang.t("Schrift, Größen und alle eigenen Blöcke und Items dieses Designs auf Anfang.", "Resets the font, sizes and all your own blocks and items of this design."));
      for (String name : new String[]{"English", "Deutsch"}) {
         at -= langW + 4;
         boolean active = language.is(name);
         if (this.button(name, at, y, langW, headH, active ? this.look.accent() : this.look.tile.solid(), active ? Ui.onColor(this.look.accent()) : this.look.tile.ink())) {
            language.set(name);
            this.gui.apply();
            Config.save();
         }
      }

      int top = y + headH + 7, room = y + h - top;
      int[] end = new int[1];
      this.inside(x - 3, top, w + 6, room, () -> end[0] = this.pageBody(x, top - this.pageScroll, w - 6));
      int content = end[0] + this.pageScroll - top;
      this.pageScroll = Math.max(0, Math.min(this.pageScroll, Math.max(0, content - room)));
      Ui.scrollBar(this.ctx, x + w + 1, top, room, content, this.pageScroll, this.look.accent());
   }

   private int pageBody(int x, int y, int w) {
      this.on = this.look.window;
      y = this.headline(Lang.t("Design", "Design"), x, y, w);
      y = this.designs(x, y, w) + 9;
      y = this.headline(Lang.t("Woraus das Menü gebaut ist", "What the menu is built from"), x, y, w);
      y = this.paragraph(Lang.t("Klick auf eine Fläche und such dir irgendeinen Block aus. Rechtsklick nimmt wieder den normalen.", "Click a surface and pick any block. Right click brings back the normal one."),
         x, y, w, this.t * 0.92F, this.look.window.dim()) + 3;
      int gap = 6, half = (w - gap) / 2, row = Math.max(38, Math.round(22.0F * this.t) + 16), i = 0;
      for (MenuTheme.Part part : MenuTheme.Part.values()) {
         this.partRow(part, x + i % 2 * (half + gap), y + i / 2 * (row + 5), half, row);
         i++;
      }
      y += (i + 1) / 2 * (row + 5) + 5;
      y = this.headline(Lang.t("Items", "Items"), x, y, w);
      y = this.paragraph(Lang.t("Klick auf ein Item und such dir ein anderes aus. Das Bild eines Moduls änderst du rechts bei seinen Einstellungen.", "Click an item and pick another one. You change the picture of a module on the right next to its settings."),
         x, y, w, this.t * 0.92F, this.look.window.dim()) + 3;
      y = this.icons(x, y, w) + 9;
      y = this.headline(Lang.t("Schrift, Größe und Rand", "Font, size and border"), x, y, w);
      int[] column = {y, y};
      int wide = (w - 16) / 2;
      for (Setting<?> setting : this.gui.pageSettings()) {
         if (!Lang.useful(this.gui, setting)) continue;
         int c = column[1] < column[0] ? 1 : 0;
         column[c] = this.row(this.gui, setting, x + 3 + c * (wide + 12), column[c], wide) + 3;
      }
      y = Math.max(column[0], column[1]) + 7;
      y = this.headline(Lang.t("Tasten", "Keys"), x, y, w);
      int third = (w - 24) / 3;
      int a = this.openKey(Lang.t("Menü öffnen", "Open the menu"), this.menuKey, x + 3, y, third), b = this.openKey(Lang.t("Anzeigen verschieben", "Move the displays"), this.hudKey, x + 12 + third, y, third),
         c = this.openKey(Lang.t("Karte öffnen", "Open the map"), this.mapKey, x + 21 + third * 2, y, third);
      y = Math.max(a, Math.max(b, c)) + 4;
      y = this.boolRow(Lang.t("Klick-Geräusch beim Tippen", "Click sound while typing"), Config.keySounds, x + 3, y, wide, () -> Config.keySounds = !Config.keySounds);
      return y + 6;
   }

   private final KeySetting menuKey = new Opener("Menü öffnen", 0), hudKey = new Opener("Anzeigen verschieben", 1), mapKey = new Opener("Karte öffnen", 2);

   /** Tasten, die nicht zu einem Modul gehoeren. Die Menue-Taste laesst sich nicht entfernen, sonst kaeme man nie wieder hierher. */
   private static final class Opener extends KeySetting {
      private final int which;

      private Opener(String name, int which) {
         super(name, which == 0 ? Config.guiKey : which == 1 ? Config.hudKey : Config.mapKey);
         this.which = which;
      }

      @Override
      public void set(int key) {
         // Ohne Menue-Taste kaeme man nie wieder hierher, und der Rechtsklick wird im Menue gebraucht.
         if (this.which == 0 && (key < 0 || key == Keys.MOUSE + 1)) return;
         super.set(key);
         if (this.which == 0) Config.guiKey = key;
         else if (this.which == 1) Config.hudKey = key;
         else Config.mapKey = key;
      }
   }

   private int openKey(String label, KeySetting key, int x, int y, int w) {
      int h = this.valueRow(label, this.bindingKey == key ? Lang.t("Taste oder Maustaste", "Key or mouse button") : keyName(key.get()), x, y, w, this.bindingKey == key);
      if (this.hit(x, y, w, h)) this.bindingKey = key;
      else if (this.hitRight(x, y, w, h)) key.set(-1);
      return y + h;
   }

   private int designs(int x, int y, int w) {
      String[] names = MenuTheme.names();
      int gap = 5, cardW = (w - gap * (names.length - 1)) / names.length, labelH = Math.round(20.0F * this.t), cardH = 40 + labelH;
      if (!this.gui.stamp().equals(this.previewStamp)) this.previews.clear();
      this.previewStamp = this.gui.stamp();
      for (int i = 0; i < names.length; i++) {
         String name = names[i];
         MenuTheme look = this.previews.computeIfAbsent(name, this.gui::preview);
         int cx = x + i * (cardW + gap);
         boolean active = this.gui.design().is(name);
         Ui.box(this.ctx, cx - 1, y - 1, cardW + 2, cardH + 2, Math.min(5, this.radius), active ? this.look.accent() : this.look.line);
         // Kleines Bild des Designs: Hintergrund, Rahmen, Fenster und zwei Module.
         if (look.back.block() != null) look.back.block().tile(this.ctx, cx, y, cardW, 40, cx, y, 16, look.back.tint());
         else this.ctx.method_25294(cx, y, cx + cardW, y + 40, look.back.color());
         int wx = cx + 9, ww = cardW - 18;
         if (look.frame.block() != null) look.frame.block().tile(this.ctx, wx - 3, y + 4, ww + 6, 32, wx, y, 16, look.frame.tint());
         Ui.fill(this.ctx, look.window, wx, y + 7, ww, 26, 0);
         Ui.fill(this.ctx, look.side, wx, y + 7, 16, 26, 0);
         MenuTheme.drawItem(this.ctx, look.logo(), wx + 3, y + 14, 11);
         Ui.fill(this.ctx, look.tileOn, wx + 19, y + 10, ww - 22, 9, 2);
         Ui.fill(this.ctx, look.tile, wx + 19, y + 21, ww - 22, 9, 2);
         int fill = active ? this.look.accent() : this.look.tile.solid();
         this.ctx.method_25294(cx, y + 40, cx + cardW, y + cardH, this.over(cx, y, cardW, cardH) ? Ui.mix(fill, 0xFFFFFFFF, 0.14F) : fill);
         Ui.block(this.ctx, Lang.value(this.gui, name), cx + 3, y + 40 + labelH / 2, cardW - 6, 2, this.t * 0.95F, active ? Ui.onColor(fill) : this.look.tile.ink(), 1);
         if (this.hit(cx, y, cardW, cardH)) {
            this.gui.design().set(name);
            this.gui.apply();
            Config.save();
         }
      }
      return y + cardH;
   }

   private void partRow(MenuTheme.Part part, int x, int y, int w, int h) {
      MenuTheme.Choice own = this.look.choice(part);
      boolean over = this.over(x, y, w, h);
      Ui.box(this.ctx, x, y, w, h, Math.min(6, this.radius), over ? Ui.mix(this.look.tile.solid(), this.look.accent(), 0.22F) : this.look.tile.solid());
      int size = h - 8, ink = this.look.tile.ink();
      MenuTheme.Surface surface = this.look.surface(part);
      Ui.box(this.ctx, x + 3, y + 3, size + 2, size + 2, 2, this.look.line);
      this.ctx.method_25294(x + 4, y + 4, x + 4 + size, y + 4 + size, surface.color());
      if (surface.block() != null) surface.block().tile(this.ctx, x + 4, y + 4, size, size, x + 4, y + 4, Math.max(8, size / 2), surface.tint());
      int tx = x + size + 11, room = w - size - 16, step = this.step();
      this.text(partName(part), tx, y + 5 + step / 2, room, this.t, ink, 0);
      String block = this.look.blockOf(part);
      this.text(block.isEmpty() ? Lang.t("nur Farbe", "only a color") : BlockTexture.block(block).method_9518().getString(), tx, y + 5 + step + step / 2, room, this.t * 0.9F, Ui.mix(ink, this.look.tile.solid(), 0.3F), 0);
      if (own == null) {
         if (over) this.tip(Lang.t("Anklicken: Block aussuchen.", "Click: pick a block."));
      } else {
         // Helligkeit und welche Seite des Blocks man sieht.
         String side = own.top() ? Lang.t("oben", "top") : Lang.t("vorne", "front");
         int sideW = Ui.width(side, this.t * 0.85F) + 8, sy = y + h - 11, track = room - sideW - 6;
         if (this.lightSlider == part) this.light(part, own, tx, track);
         int fill = Math.round((track - 6) * (own.light() - 10) / 90.0F);
         Ui.box(this.ctx, tx, sy + 2, track, 4, Math.min(2, this.radius), this.look.field.solid());
         Ui.box(this.ctx, tx, sy + 2, fill + 3, 4, Math.min(2, this.radius), this.look.accent());
         Ui.box(this.ctx, tx + fill, sy, 6, 8, Math.min(3, this.radius), ink);
         Ui.box(this.ctx, x + w - sideW - 4, sy - 2, sideW, 11, Math.min(3, this.radius), this.look.field.solid());
         this.text(side, x + w - sideW - 2, sy + 4, sideW - 4, this.t * 0.85F, this.look.field.ink(), 1);
         if (this.over(tx - 2, sy - 3, track + 4, 13)) this.tip(Lang.t("Helligkeit: ", "Brightness: ") + own.light() + " %");
         else if (this.over(x + w - sideW - 4, sy - 3, sideW, 13)) this.tip(Lang.t("Welche Seite vom Block man sieht", "Which side of the block you see"));
         else if (over) this.tip(Lang.t("Anklicken: anderen Block aussuchen. Rechtsklick: wieder normal.", "Click: pick another block. Right click: back to normal."));
         if (this.hit(tx - 2, sy - 3, track + 4, 13)) {
            this.lightSlider = part;
            this.light(part, own, tx, track);
            return;
         }
         if (this.hit(x + w - sideW - 4, sy - 3, sideW, 13)) {
            this.gui.choose(part, new MenuTheme.Choice(own.block(), own.light(), !own.top()));
            Config.save();
            return;
         }
      }
      if (this.hit(x, y, w, h)) {
         this.open(PickerScreen.block(this, partName(part), block, id -> this.gui.choose(part, new MenuTheme.Choice(id, own == null ? part.light : own.light(), own != null && own.top()))));
      } else if (this.hitRight(x, y, w, h)) {
         this.gui.choose(part, null);
         Config.save();
      }
   }

   private void light(MenuTheme.Part part, MenuTheme.Choice own, int x, int w) {
      float at = Math.max(0.0F, Math.min(1.0F, (this.mx - x - 3) / (float)Math.max(1, w - 6)));
      this.gui.choose(part, new MenuTheme.Choice(own.block(), 10 + Math.round(90.0F * at), own.top()));
   }

   private int icons(int x, int y, int w) {
      int count = TABS.length + 1, gap = 4, size = (w - gap * (count - 1)) / count, slot = Math.min(size, 30), labelH = Math.round(20.0F * this.t);
      for (int i = 0; i < count; i++) {
         String key = i == 0 ? "logo" : "tab/" + TABS[i - 1], name = i == 0 ? Lang.t("Zeichen oben", "Sign at the top") : tabName(TABS[i - 1]);
         int cx = x + i * (size + gap), sx = cx + (size - slot) / 2;
         Ui.fill(this.ctx, this.look.field, sx, y, slot, slot, Math.min(6, this.radius));
         if (this.over(cx, y, size, slot + labelH)) Ui.box(this.ctx, sx, y, slot, slot, Math.min(6, this.radius), Ui.alpha(this.look.accent(), 80));
         MenuTheme.drawItem(this.ctx, i == 0 ? this.look.logo() : this.look.tabIcon(TABS[i - 1]), sx + (slot - 20) / 2.0F, y + (slot - 20) / 2.0F, 20);
         Ui.block(this.ctx, name, cx, y + slot + labelH / 2, size, 2, this.t * 0.88F, this.look.window.ink(), 1);
         if (this.hit(cx, y, size, slot + labelH)) this.open(PickerScreen.items(this, name, id -> this.gui.icon(key, id)));
         else if (this.hitRight(cx, y, size, slot + labelH)) {
            this.gui.icon(key, null);
            Config.save();
         }
      }
      return y + slot + labelH;
   }
}
