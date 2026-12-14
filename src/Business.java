package ru.p5;

import static net.minecraft.util.Formatting.*;
import static ru.p5.City.*;
import static ru.p5.Shop.*;

import java.util.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;

final class Business {
  static String[] types = {
    "Бабушка",
    "Скандалист",
    "Миллионер",
    "Вор",
    "Блогер",
    "Любитель арбузов",
    "Студент",
    "Пенсионер",
    "Бизнесмен",
    "Курьер",
    "Коллекционер",
    "Турист",
    "Тайный покупатель",
    "Дипломат",
    "Спортсмен",
    "Оптовик",
    "Недовольный",
    "Охотник за скидками",
    "Незнакомец",
    "Инопланетянин"
  };

  static void rate(Branch b, int delta) {
    b.rating = Math.clamp(b.rating + delta, 0, 100);
    if (b.rating == 0) {
      b.closed = now() + 120;
      b.rating = 10;
    }
  }

  static boolean closed(Branch b) {
    return b.closed > now() || b.special == 1;
  }

  static int share(District t, int team) {
    return team == 1 ? 100 - t.influence : t.influence;
  }

  static void push(District t, int team, int amt) {
    t.influence = Math.clamp(t.influence + (team == 1 ? -amt : amt), 1, 99);
  }

  static int price(Branch b, Account a, int i) {
    int factor = b.price + (b.special == 4 ? 150 : b.special == 3 ? -25 : 0);
    if (b.campaign > now()) factor -= 15;
    if (b.incident == 17) factor = 20;
    if (b.incident == 18) factor = 50 + (i * 37) % 120;
    if (b.incident == 27) factor -= 5;
    if (a.life.card || a.life.discountUntil > now()) factor -= 10;
    if (b.brand == 1 && i % 3 == 0) factor -= 8;
    if (b.brand == 1 && a.life.loyalty) factor -= 5;
    return Math.max(1, costs[i] * factor / 100);
  }

  static int volume(Branch b) {
    if (b.staffLoss > 0) b.staffLoss = Math.max(0, b.staffLoss - 12);
    int n = b.radius == 7 ? 1 : b.radius == 9 ? 2 : 3;
    int chance =
        b.rating
            + (b.campaign > now() ? 40 : 0)
            + 100
            - b.price
            + Integer.bitCount(b.team) * 3
            - 70;
    if (b.region >= 0) chance += share(data.towns.get(b.region), b.brand) - 50;
    if (b.staffLoss > 0) chance -= 50;
    if (b.incident == 3 || b.incident == 12 || b.incident == 34) chance += 100;
    return Math.max(0, n + (rng.nextInt(100) < Math.abs(chance) ? Integer.signum(chance) : 0));
  }

  static void visit(Branch b, int i) {
    int kind = rng.nextInt(20), n = 1, price = b.price;
    if (b.incident == 21 || b.rating >= 90 && rng.nextInt(8) == 0) kind = 2;
    switch (kind) {
      case 0 -> price -= 15;
      case 1 -> rate(b, -1);
      case 2 -> n = 6;
      case 3 -> {
        if (!Franchise.has(b, Franchise.GUARD)) {
          b.stock[i] = Math.max(0, b.stock[i] - 1);
          return;
        }
      }
      case 4 -> rate(b, b.stock[i] > 4 ? 2 : -2);
      case 5 -> {
        i = 11;
        n = 64;
      }
      case 6 -> i = 6;
      case 7 -> price -= 10;
      case 8 -> {
        if (b.staffLoss > 0) return;
        price += 10;
      }
      case 9 -> n = 2;
      case 10 -> i = 8;
      case 11 -> i = 10;
      case 12 -> rate(b, b.rating >= 55 ? 1 : -1);
      case 13 -> price += 50;
      case 14 -> i = 7;
      case 15 -> n = 4;
      case 16 -> rate(b, -1);
      case 17 -> {
        if (b.campaign <= now() && event(b) != 3) return;
      }
      case 18 -> price += 25;
      case 19 -> price += 75;
    }
    n = Math.min(n, b.stock[i]);
    b.visitors++;
    if (n <= 0) {
      if (b.visitors % 12 == 0) rate(b, -1);
      return;
    }
    b.stock[i] -= n;
    if (!b.owner.isEmpty())
      Network.sale(b, costs[i] * n * (b.campaign > now() ? price - 15 : price) / 100);
  }

  static void walk(Entity e, List<VillagerEntity> line) {
    int r =
        e.getCommandTags().contains("center12")
            ? 12
            : e.getCommandTags().contains("center9") ? 9 : 7;
    for (var v : line) {
      int id = Math.floorMod(v.getUuid().hashCode(), 20);
      title(v, types[id], "buyer" + id % 4);
      if (Math.abs(e.getX() - v.getX()) > r || Math.abs(e.getZ() - v.getZ()) > r)
        v.requestTeleport(e.getX(), e.getY(), e.getZ());
      pace(v);
      v.setAiDisabled(false);
      int stop = (int) ((now() / 12 + id) % 3);
      v.getNavigation()
          .startMovingTo(
              e.getX() + (stop == 0 ? -2 : stop == 1 ? 3 - r : 0),
              e.getY(),
              e.getZ() + (stop == 0 ? -2 : stop == 1 ? r - 4 : r - 2),
              .85);
    }
  }

  static void customer(ServerPlayerEntity p, Entity e) {
    int i = Math.floorMod(e.getUuid().hashCode(), 20);
    var l = account(p).life;
    say(
        p,
        types[i]
            + " • "
            + new String[] {
                  "Где скидки?",
                  "Директора сюда!",
                  "Беру всё.",
                  "Я просто смотрю.",
                  "Снимаю обзор!",
                  "Мне 64 арбуза.",
                  "Печенье по акции?",
                  "Я ещё считаю.",
                  "Сколько ждать?",
                  "Заказ готов?",
                  "Ищу редкую морковь.",
                  "Квас с собой.",
                  "Я всё вижу.",
                  "Нужна доставка.",
                  "Стейк есть?",
                  "Заберу коробку.",
                  "Опять очередь!",
                  "Где акции?",
                  "Обменяемся?",
                  "За хлеб дам изумруд."
                }
                [i]);
    if ((i == 18 || i == 19) && l.lootDay != day() && p.getInventory().count(Items.BREAD) > 0) {
      var d = City.menu(p, "Обмен");
      d.confirm(
          Items.EMERALD,
          "Хлеб за изумруд",
          () -> {
            if (l.lootDay != day()
                && p.getInventory()
                        .remove(
                            s -> s.isOf(Items.BREAD), 1, p.playerScreenHandler.getCraftingInput())
                    == 1) {
              l.lootDay = day();
              p.getInventory().offerOrDrop(new net.minecraft.item.ItemStack(Items.EMERALD));
            }
            p.closeHandledScreen();
          });
    }
  }

  static void rival(District t) {
    if (now() < t.nextExpansion) return;
    t.nextExpansion = now() + 240;
    int side = rng.nextInt(2);
    var b = data.stores.get(t.shops[side]);
    if (b == null) return;
    b.campaign = now() + 90;
    push(t, side, 2);
    if (t.expansion < 2 && t.ready()) {
      int u = t.expansion == 0 ? -72 : 72;
      if (server.getOverworld().isChunkLoaded(t.at(u, 1, 0))) {
        t.openKiosk(u, t.expansion++);
        save();
      }
    }
  }

  static void menu(ServerPlayerEntity p, Entity e) {
    var d = City.menu(p, "Рынок района");
    var t = District.nearest(p.getBlockPos());
    d.show(
        () -> {
          d.frame(false);
          d.set(
              4,
              Items.MAP,
              GOLD,
              t.name,
              null,
              "Пятёрочка " + t.influence + "% • Магнит " + (100 - t.influence) + "%");
          if (e == null || branch(e).special == 1) {
            d.set(13, Items.COMPASS, YELLOW, "Зайди в магазин", null);
            return;
          }
          var b = branch(e);
          long hour = 0;
          for (int i = 0; i < 60; i++) if (now() / 60 - b.stamp[i] < 60) hour += b.history[i];
          if (b.brand == 1 && !d.a.life.loyalty)
            d.set(
                27,
                Items.PAPER,
                GOLD,
                "Карта Магнита • бесплатно",
                () -> {
                  if (!d.a.life.loyalty) {
                    d.a.life.loyalty = true;
                    Bazaar.give(p, 10);
                    save();
                    d.view.run();
                  }
                },
                "Скидка 5% в Магните");
          d.set(
              11,
              Items.NETHER_STAR,
              GREEN,
              shopName(b) + " • " + b.rating / 20.0 + " ★",
              null,
              "Доход за час " + hour + " ₽ • всего " + b.earned + " ₽",
              "Расходы " + b.costsPaid + " ₽ • чеков " + b.visitors,
              "Сотрудники " + (b.radius == 0 ? "штат" : 1 + Integer.bitCount(b.team)),
              "Цены " + b.price + "% • " + (closed(b) ? "Закрыто" : "Открыто"));
          if (b.incident >= 0) {
            String key = p.getUuidAsString();
            boolean helping = b.helpers.contains(key);
            int offered = b.incident;
            d.set(
                13,
                Items.BELL,
                YELLOW,
                (helping ? "Продолжить • " : "Помочь • ") + Incidents.names[b.incident],
                () -> {
                  if (b.incident == offered) Incidents.solve(p, e, b);
                },
                Incidents.hint(b),
                b.remaining + " с",
                helping ? "Нажми у нужного блока" : "Участие добровольное");
            if (helping)
              d.set(
                  22,
                  Items.RED_DYE,
                  RED,
                  "Перестать помогать",
                  () -> {
                    b.helpers.remove(key);
                    p.closeHandledScreen();
                  },
                  "Личное задание исчезнет");
          }
          if (Partners.member(p, b) || b.owner.isEmpty() && d.a.life.faction == b.brand) {
            d.set(
                15,
                Items.GOLD_NUGGET,
                GREEN,
                "Цены • " + b.price + "%",
                () -> {
                  b.price = b.price == 100 ? 80 : b.price == 80 ? 120 : 100;
                  d.view.run();
                },
                "80%, 120% или 100%");
            transact(
                d,
                21,
                Items.PAPER,
                "Реклама и скидка 15%",
                1500,
                () -> {
                  b.campaign = now() + 180;
                  b.costsPaid += 1500;
                  push(t, b.brand, 6);
                  if (d.a.life.stage == 7 && d.a.life.faction == b.brand) {
                    b.price = 80;
                    Wars.advance(p, 8);
                  }
                  say(p, "Реклама на 3 минуты. Доля " + share(t, b.brand) + "%");
                },
                "1 500 ₽ • +6% рынка");
            transact(
                d,
                23,
                Items.BRUSH,
                "Уборка и сервис",
                500,
                () -> {
                  rate(b, 5);
                  b.costsPaid += 500;
                  say(p, "Рейтинг " + b.rating / 20.0);
                },
                "500 ₽ • +0,25 ★");
          }
          d.set(
              31,
              Items.SHIELD,
              RED,
              "Защитить магазин",
              () -> {
                p.closeHandledScreen();
                Wars.start(p, e, false);
              });
        });
  }

  static long stat(Account a, int i) {
    var l = a.life;
    var all = a.outlets.stream().map(data.stores::get).filter(Objects::nonNull).toList();
    long land =
        data.flats.values().stream()
            .filter(f -> data.users.get(f.owner) == a)
            .mapToLong(f -> f.value)
            .sum();
    return switch (i) {
      case 0 -> a.rub + a.cash + a.deposit - a.loan;
      case 1 -> all.size();
      case 2 -> all.stream().mapToInt(b -> b.rating).max().orElse(0);
      case 3 -> a.xp;
      case 4 -> land;
      case 5 -> l.faction < 0 ? 0 : share(data.towns.get(l.region), l.faction);
      default ->
          all.stream().mapToLong(b -> b.radius == 7 ? 50000 : b.radius == 9 ? 65000 : 95000).sum()
              + land;
    };
  }

  static void top(ServerPlayerEntity p) {
    var d = City.menu(p, "Лидеры");
    d.show(
        () -> {
          d.frame(false);
          String[] names = {
            "Капитал",
            "Филиалы",
            "Рейтинг из 100",
            "Рабочий опыт",
            "Недвижимость",
            "Доля рынка",
            "Оценка имущества"
          };
          for (int i = 0; i < 7; i++) {
            int k = i;
            var rows =
                data.users.values().stream()
                    .filter(a -> !a.life.nick.isEmpty())
                    .sorted(Comparator.comparingLong((Account a) -> stat(a, k)).reversed())
                    .limit(10)
                    .map(a -> a.life.nick + " • " + stat(a, k))
                    .toArray(String[]::new);
            d.set(10 + i, Items.GOLD_INGOT, GOLD, names[i], null, rows);
          }
        });
  }
}
