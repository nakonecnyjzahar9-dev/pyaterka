package ru.p5;

import static net.minecraft.util.Formatting.*;
import static ru.p5.Shop.*;

import net.minecraft.entity.Entity;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;

final class Dashboard {
  static void link(Desk d, int slot, Item icon, String text, String action) {
    d.set(
        slot,
        icon,
        GREEN,
        text,
        () -> {
          d.user.closeHandledScreen();
          handle(d.user, action);
        });
  }

  static void open(ServerPlayerEntity p, Entity e, int page) {
    var d =
        City.menu(
            p,
            page == 1
                ? "Район"
                : page == 2 ? "В магазине" : e == null ? "Мой район" : City.shopName(branch(e)));
    d.show(
        () -> {
          d.frame(false);
          d.set(
              4,
              Items.GOLD_INGOT,
              GOLD,
              d.a.rub + " ₽",
              null,
              "Наличные • " + d.a.cash + " ₽",
              "Опыт • " + d.a.xp,
              "Баллы • " + d.a.points);
          if (page != 0) d.set(36, Items.ARROW, YELLOW, "Назад", () -> open(p, e, 0));
          if (page == 1) {
            link(d, 11, Items.COMPASS, "Карта района", "city");
            link(d, 13, Items.MINECART, "На площадь", "bus");
            link(d, 15, Items.OAK_DOOR, "Жильё", "homes");
            link(d, 21, Items.MAP, "Найти магазин", "find");
            link(d, 23, Items.BEACON, "Найти гипермаркет", "hyper");
          } else if (page == 2) {
            link(d, 11, Items.BREAD, "Покупки", "goods");
            link(d, 13, Items.GOLD_BLOCK, "Банк", "bank");
            link(d, 15, Items.BOOK, "Работа", "jobs");
            link(d, 21, Items.EMERALD, "Продажа ресурсов", "resources");
            link(d, 23, Items.BELL, "Рынок и события", "market");
            if (d.a.job >= 0) link(d, 31, Items.CLOCK, "К заданию", "work");
          } else {
            d.set(11, Items.COMPASS, AQUA, "Район", () -> open(p, e, 1));
            link(d, 13, Items.WRITTEN_BOOK, "Сюжет", "story");
            if (e == null) link(d, 15, Items.GRASS_BLOCK, "Пустыри", "plots");
            else d.set(15, Items.CHEST, GREEN, "Магазин", () -> open(p, e, 2));
            link(d, 20, Items.BRICKS, "Франшиза", "owner");
            link(d, 22, Items.MAP, "Моя сеть", "network");
            link(d, 24, Items.NETHER_STAR, "Лидеры", "top");
            if (Partners.offers.containsKey(p.getUuid()))
              link(d, 31, Items.PAPER, "Приглашение", "join");
          }
        });
  }
}
