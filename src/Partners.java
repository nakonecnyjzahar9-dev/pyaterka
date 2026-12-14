package ru.p5;

import static net.minecraft.util.Formatting.*;
import static ru.p5.Shop.*;

import java.util.*;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

final class Partners {
  record Offer(UUID founder, UUID guest, BlockPos floor, int brand, long expires) {}

  static final Map<UUID, Offer> offers = new HashMap<>();
  static final int HALF = Franchise.COST / 2;

  static boolean member(ServerPlayerEntity p, Branch b) {
    return b != null
        && (p.getUuidAsString().equals(b.owner) || p.getUuidAsString().equals(b.partner));
  }

  static long balance(ServerPlayerEntity p, Branch b) {
    return p.getUuidAsString().equals(b.partner) ? b.partnerIncome : b.income;
  }

  static void clear(ServerPlayerEntity p, Branch b) {
    if (p.getUuidAsString().equals(b.partner)) b.partnerIncome = 0;
    else b.income = 0;
  }

  static void credit(Branch b, long amount) {
    if (b.partner.isEmpty()) {
      b.income += amount;
      return;
    }
    long second = (amount + (b.odd ? 1 : 0)) / 2;
    if (amount % 2 != 0) b.odd = !b.odd;
    b.partnerIncome += second;
    b.income += amount - second;
  }

  static String other(ServerPlayerEntity p, Branch b) {
    if (b.partner.isEmpty()) return "Личный магазин";
    var a = data.users.get(p.getUuidAsString().equals(b.partner) ? b.owner : b.partner);
    return "Партнёр • " + (a == null ? "—" : a.life.nick) + " • 50%";
  }

  static void choose(ServerPlayerEntity p, int page) {
    var d = City.menu(p, "Совместный магазин");
    var people =
        server.getPlayerManager().getPlayerList().stream()
            .filter(q -> q != p && !q.isSpectator() && q.getWorld() == server.getOverworld())
            .toList();
    d.show(
        () -> {
          d.frame(false);
          d.set(
              4,
              Items.EMERALD,
              GOLD,
              "Выбери партнёра",
              null,
              "По 25 000 ₽ и 40 опыта",
              "Прибыль поровну");
          if (people.isEmpty())
            d.set(13, Items.PAPER, GRAY, "Других игроков в Верхнем мире нет", null);
          for (int i = page * 18; i < Math.min(people.size(), page * 18 + 18); i++) {
            var q = people.get(i);
            d.set(
                9 + i % 18, Items.PLAYER_HEAD, GREEN, q.getName().getString(), () -> invite(p, q));
          }
          if (page > 0) d.set(36, Items.ARROW, YELLOW, "Назад", () -> choose(p, page - 1));
          if (people.size() > (page + 1) * 18)
            d.set(43, Items.ARROW, YELLOW, "Дальше", () -> choose(p, page + 1));
          if (offers.containsKey(p.getUuid()))
            d.set(31, Items.BOOK, AQUA, "Входящее приглашение", () -> review(p));
        });
  }

  static boolean eligible(ServerPlayerEntity p) {
    return p != null
        && p.isAlive()
        && !p.isSpectator()
        && p.getWorld() == server.getOverworld()
        && account(p).rub >= HALF
        && account(p).xp >= Franchise.XP;
  }

  static void invite(ServerPlayerEntity p, ServerPlayerEntity q) {
    if (q == null || q == p) {
      say(p, "Укажи ник другого игрока в сети.");
      return;
    }
    if (site(p) != null || !eligible(p)) {
      say(p, "Встань в центре участка. Нужно 25 000 ₽ и 40 опыта.");
      return;
    }
    var floor = p.getBlockPos();
    int brand = account(p).life.faction == 1 ? 1 : 0;
    var d = City.menu(p, "Приглашение");
    d.cityHome = p::closeHandledScreen;
    d.confirm(
        Items.PLAYER_HEAD,
        "Позвать " + q.getName().getString() + "?",
        () -> {
          p.closeHandledScreen();
          offers.values().removeIf(o -> o.expires <= now() || o.founder.equals(p.getUuid()));
          if (offers.containsKey(q.getUuid())) {
            say(p, "У игрока уже есть приглашение.");
            return;
          }
          offers.put(q.getUuid(), new Offer(p.getUuid(), q.getUuid(), floor, brand, now() + 120));
          say(p, "Жди в центре 2 минуты. Отмена • /p5 cancel");
          say(q, p.getName().getString() + " предлагает открыть магазин пополам.");
          button(q, "Посмотреть условия • /p5 join", "join");
        },
        City.brand[brand] + " • " + floor.toShortString(),
        "По 25 000 ₽ и 40 опыта",
        "Общее управление, доход пополам",
        "После согласия магазин сразу откроется");
  }

  static void review(ServerPlayerEntity q) {
    Offer offer = offers.get(q.getUuid());
    if (offer == null || offer.expires <= now()) {
      offers.remove(q.getUuid());
      say(q, "Нет активных приглашений.");
      return;
    }
    var p = server.getPlayerManager().getPlayer(offer.founder);
    if (p == null) {
      say(q, "Инициатор вышел из игры.");
      return;
    }
    var d = City.menu(q, "Совместный магазин");
    d.show(
        () -> {
          d.frame(false);
          d.set(
              13,
              Items.BRICKS,
              GOLD,
              City.brand[offer.brand] + " • " + p.getName().getString(),
              null,
              offer.floor.toShortString(),
              "Каждый платит 25 000 ₽",
              "Нужно 40 опыта каждому",
              "Доход и заказы пополам",
              "Оба управляют магазином",
              "Улучшения оплачивает покупатель");
          d.set(21, Items.LIME_CONCRETE, GREEN, "Открыть за 25 000 ₽", () -> accept(q, offer));
          d.set(
              23,
              Items.RED_CONCRETE,
              RED,
              "Отклонить",
              () -> {
                offers.remove(q.getUuid(), offer);
                q.closeHandledScreen();
                say(p, "Приглашение отклонено.");
              });
        });
  }

  static void accept(ServerPlayerEntity q, Offer o) {
    q.closeHandledScreen();
    var p = server.getPlayerManager().getPlayer(o.founder);
    if (offers.get(q.getUuid()) != o || o.expires <= now()) {
      say(q, "Приглашение устарело.");
      return;
    }
    if (!eligible(p) || !eligible(q)) {
      say(q, "Оба должны быть в Верхнем мире с 25 000 ₽ и 40 опыта.");
      return;
    }
    if (!p.getBlockPos().equals(o.floor) || (account(p).life.faction == 1 ? 1 : 0) != o.brand) {
      say(q, "Инициатор должен вернуться в центр участка с выбранной сетью.");
      return;
    }
    try {
      String error = Franchise.build(p, o.floor, null, 0, q);
      if (error != null) {
        say(p, error);
        say(q, error + " • повторить /p5 join");
        return;
      }
      offers.remove(q.getUuid());
      say(q, "Общий магазин открыт • " + o.floor.toShortString() + " • /p5 network");
      say(p, "Филиал засчитан обоим владельцам.");
    } catch (java.io.IOException ex) {
      say(q, "Не удалось прочитать план магазина.");
    }
  }
}
