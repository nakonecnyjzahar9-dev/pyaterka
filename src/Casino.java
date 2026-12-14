package ru.p5;

import static net.minecraft.util.Formatting.*;
import static ru.p5.City.*;
import static ru.p5.Shop.*;

import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;

final class Casino {
  static void open(ServerPlayerEntity p, boolean vip) {
    var a = account(p);
    var l = a.life;
    if (vip && l.vip < 10) {
      say(p, "VIP-зал откроется после 10 партий. Сыграно " + l.vip);
      return;
    }
    if (vip && p.getZ() > District.nearest(p.getBlockPos()).z - 6)
      go(p, District.nearest(p.getBlockPos()).at(0, 1, -8));
    var d = menu(p, "Золотой батон");
    d.show(() -> page(d, vip));
  }

  static void page(Desk d, boolean vip) {
    var l = d.a.life;
    int bet = vip ? 1000 : 100;
    d.frame(false);
    d.set(
        4,
        Items.GOLD_INGOT,
        GOLD,
        "Баланс " + d.a.rub + " ₽",
        null,
        "Ставка " + bet + " ₽ • партий " + l.vip);
    if (l.stake > 0) {
      d.set(
          13,
          Items.PAPER,
          GOLD,
          "Ты " + l.blackjack + " • крупье " + l.dealer,
          null,
          "Ставка " + l.stake + " ₽");
      d.set(
          21,
          Items.LIME_CONCRETE,
          GREEN,
          "Ещё карту",
          () -> {
            l.blackjack += card();
            if (l.blackjack > 21) finish(d, "Перебор • " + l.blackjack, 0);
            else {
              save();
              page(d, vip);
            }
          });
      d.set(
          23,
          Items.RED_CONCRETE,
          RED,
          "Хватит",
          () -> {
            while (l.dealer < 17) l.dealer += card();
            finish(
                d,
                l.blackjack + " против " + l.dealer,
                l.dealer > 21 || l.blackjack > l.dealer ? 2 : l.blackjack == l.dealer ? 1 : 0);
          });
      return;
    }
    String[] games = {"Автомат", "Рулетка • красное", "Рулетка • чёрное", "Блэкджек"};
    for (int i = 0; i < 4; i++) {
      int j = i;
      d.set(
          10 + i * 2,
          new net.minecraft.item.Item[] {Items.LEVER, Items.RED_WOOL, Items.BLACK_WOOL, Items.PAPER}
              [i],
          YELLOW,
          games[i] + " • " + bet + " ₽",
          () -> {
            if (d.a.rub < bet) {
              say(d.user, "Недостаточно денег.");
              return;
            }
            d.a.rub -= bet;
            l.stake = bet;
            if (j == 0) {
              int a = rng.nextInt(6), b = rng.nextInt(6), c = rng.nextInt(6);
              finish(
                  d,
                  a + " | " + b + " | " + c,
                  a == b && b == c ? 10 : a == b || b == c || a == c ? 1 : 0);
            } else if (j < 3) {
              int ball = rng.nextInt(37);
              boolean red =
                  java.util.Set.of(
                          1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36)
                      .contains(ball);
              finish(
                  d,
                  ball + (ball == 0 ? " • зеро" : red ? " • красное" : " • чёрное"),
                  ball != 0 && red == (j == 1) ? 2 : 0);
            } else {
              l.blackjack = card() + card();
              l.dealer = card();
              save();
              page(d, vip);
            }
          },
          "Игровые рубли",
          i == 0
              ? "Пара ×1, тройка ×10"
              : i == 3 ? "Набери до 21. Карты от 1 до 10." : "Выигрыш ×2, зеро проигрывает");
    }
    d.set(
        30,
        Items.CLOCK,
        GREEN,
        "Колесо удачи",
        () -> {
          if (l.wheel >= day()) {
            say(d.user, "Приходи завтра.");
            return;
          }
          l.wheel = day();
          int prize = 100 * (1 + rng.nextInt(10));
          d.a.rub += prize;
          if (rng.nextInt(10) == 0) Bazaar.give(d.user, 8);
          save();
          say(d.user, "Колесо • +" + prize + " ₽");
        },
        "Бесплатно раз в игровые сутки");
    if (vip)
      d.set(
          32,
          Items.OAK_DOOR,
          GREEN,
          "Выйти из VIP",
          () -> {
            d.user.closeHandledScreen();
            go(d.user, District.nearest(d.user.getBlockPos()).at(0, 1, 3));
          });
  }

  static int card() {
    return Math.min(10, 1 + rng.nextInt(13));
  }

  static void finish(Desk d, String label, int factor) {
    var l = d.a.life;
    int win = l.stake * factor;
    d.a.rub += win;
    l.stake = 0;
    l.vip++;
    if (factor == 10) Bazaar.give(d.user, 8);
    say(d.user, label + " • выплата " + win + " ₽");
    save();
    d.receipt = label + " • " + win + " ₽";
    d.success = factor > 0;
    d.view.run();
  }
}
