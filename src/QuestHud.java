package ru.p5.client;

import java.util.ArrayList;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Items;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import ru.p5.Quest;

final class QuestHud {
  private static Quest quest;

  static void init() {
    ClientPlayNetworking.registerGlobalReceiver(
        Quest.ID, (value, ctx) -> quest = value.mode() == 0 ? null : value);
    ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> quest = null);
    ScreenEvents.AFTER_INIT.register(
        (client, screen, width, height) -> {
          if (screen instanceof GenericContainerScreen inventory
              && "pyaterka:work".equals(screen.getTitle().getStyle().getInsertion()))
            ScreenEvents.afterRender(screen)
                .register((current, draw, x, y, dt) -> instructions(draw, inventory));
        });
    HudRenderCallback.EVENT.register((draw, counter) -> render(draw));
  }

  static void instructions(DrawContext draw, GenericContainerScreen screen) {
    var handler = screen.getScreenHandler();
    if (handler.getRows() != 6) return;
    var book = handler.getSlot(4).getStack();
    var lore = book.get(DataComponentTypes.LORE);
    if (lore == null || !book.isOf(Items.WRITABLE_BOOK)) return;
    var client = MinecraftClient.getInstance();
    var font = client.textRenderer;
    // Row five is reserved for the values of the cash and bank buttons.
    for (int i = 28; i <= 34; i++) {
      var name = handler.getSlot(i).getStack().get(DataComponentTypes.CUSTOM_NAME);
      String key = name == null ? null : name.getStyle().getInsertion();
      if (key == null || !key.startsWith("pyaterka:price:")) continue;
      String amount = key.substring("pyaterka:price:".length());
      if (amount.length() > 4) continue;
      int x = (draw.getScaledWindowWidth() - 176) / 2 + handler.getSlot(i).x + 8;
      int y = (draw.getScaledWindowHeight() - 222) / 2 + handler.getSlot(i).y + 25;
      boolean cash = handler.getSlot(i).getStack().isOf(Items.GOLD_NUGGET);
      String label = amount + (cash ? "₽" : "");
      float zoom = Math.min(1f, (cash ? 29f : 16f) / Math.max(1, font.getWidth(label)));
      var matrix = draw.getMatrices();
      matrix.push();
      matrix.translate(x, y, 0);
      matrix.scale(zoom, zoom, 1);
      draw.drawText(font, label, -font.getWidth(label) / 2, -4, 0xff152326, false);
      matrix.pop();
    }
    int margin = (draw.getScaledWindowWidth() - 176) / 2 - 10;
    if (margin < 55) return;
    int w = Math.clamp(margin, 110, 174);
    var lines = new ArrayList<OrderedText>();
    for (var text : lore.lines())
      lines.addAll(font.wrapLines(Text.literal(text.getString()), w - 14));
    int status = lines.size();
    var msg = handler.getSlot(48).getStack();
    if (msg.isOf(Items.RED_DYE) || msg.isOf(Items.LIME_DYE))
      lines.addAll(font.wrapLines(Text.literal(msg.getName().getString()), w - 14));
    var title = font.wrapLines(Text.literal(book.getName().getString()), w - 14);
    int h = 31 + title.size() * 11 + lines.size() * 11;
    float scale =
        Math.min(1f, Math.min(margin / (float) w, (draw.getScaledWindowHeight() - 14f) / h));
    var m = draw.getMatrices();
    m.push();
    m.translate(5, 6, 0);
    m.scale(scale, scale, 1);
    draw.fill(0, 0, w, h, 0xee101c20);
    draw.fill(0, 0, 2, h, 0xff88e29b);
    int y = 6;
    if (quest != null)
      draw.drawTextWithShadow(font, font.trimToWidth(quest.title(), w - 14), 7, y, 0xff88e29b);
    y += 14;
    for (var line : title) {
      draw.drawTextWithShadow(font, line, 7, y, 0xffffde8e);
      y += 11;
    }
    y += 4;
    for (int i = 0; i < lines.size(); i++) {
      int color = i < status ? 0xffedf5f6 : msg.isOf(Items.RED_DYE) ? 0xffff867e : 0xff88e29b;
      draw.drawTextWithShadow(font, lines.get(i), 7, y, color);
      y += 11;
    }
    m.pop();
  }

  static void render(DrawContext draw) {
    var c = MinecraftClient.getInstance();
    Quest q = quest;
    if (q == null
        || c.player == null
        || c.world == null
        || !c.player.isAlive()
        || c.options.hudHidden
        || c.getDebugHud().shouldShowDebugHud()
        || c.currentScreen != null) return;
    var font = c.textRenderer;
    int accent =
        switch (q.mode()) {
          case 2 -> 0xffff7169;
          case 3 -> 0xffffcc65;
          default -> 0xff88e29b;
        };
    int width =
        Math.max(
            164,
            Math.max(
                    Math.max(font.getWidth(q.title()), font.getWidth(q.action())),
                    Math.max(font.getWidth(q.task()), font.getWidth(q.stats())))
                + 18);
    float scale = Math.min(1f, (draw.getScaledWindowWidth() * .48f - 6) / width);
    var m = draw.getMatrices();
    m.push();
    m.translate(6, 6, 0);
    m.scale(scale, scale, 1);
    draw.fill(0, 0, width, 62, 0xd411181b);
    draw.fill(0, 0, 2, 62, accent);
    draw.fill(2, 0, width, 15, 0x552f4747);
    draw.drawTextWithShadow(font, q.title(), 8, 4, accent);
    draw.drawTextWithShadow(font, q.task(), 8, 19, 0xffffffff);
    draw.drawTextWithShadow(font, q.action(), 8, 31, 0xffffde8e);
    draw.drawTextWithShadow(font, q.stats(), 8, 43, 0xffd5e0e1);
    for (int i = 0; i < 3; i++)
      draw.fill(
          8 + i * (width - 14) / 3,
          55,
          6 + (i + 1) * (width - 14) / 3,
          58,
          i < q.progress() ? accent : 0xff4a5a61);
    m.pop();
  }
}
