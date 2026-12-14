package ru.p5;

import static net.minecraft.util.Formatting.*;
import static ru.p5.Franchise.*;
import static ru.p5.Network.*;
import static ru.p5.Orders.*;
import static ru.p5.Shop.*;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;

final class ChainMenu {
  final Desk d;
  final Account a;
  final ServerPlayerEntity p;
  final Branch local;
  final List<Branch> all;

  ChainMenu(Desk desk) {
    d = desk;
    p = d.user;
    a = d.a;
    local = d.shop == null ? null : branch(d.shop);
    all = stores(p);
  }

  String label(Branch b) {
    return "№"
        + (all.indexOf(b) + 1)
        + " • "
        + size(b.radius)
        + (b.partner.isEmpty() ? "" : " • ½");
  }

  void frame(String title, Runnable back, String... tips) {
    d.frame(false);
    d.set(4, Items.EMERALD_BLOCK, GREEN, title, null, tips);
    d.set(36, Items.ARROW, YELLOW, "Назад", back);
  }

  void message(String err, String ok) {
    d.receipt = err == null ? ok : err;
    d.success = err == null;
    say(p, (d.success ? "§a" : "§c") + d.receipt);
  }

  void list(int page) {
    choose("Моя сеть", page, () -> d.show(d::franchisePage), b -> stock(b, page));
  }

  void choose(String title, int page, Runnable back, Consumer<Branch> select) {
    choose(title, page, back, select, -1);
  }

  void choose(String title, int page, Runnable back, Consumer<Branch> select, int product) {
    d.show(
        () -> {
          int managedCount = (int) all.stream().filter(Network::managed).count();
          frame(
              title + " • " + all.size(),
              back,
              "Кассир и управляющая • " + managedCount + " точек",
              "Заказы • " + a.completedOrders + "   Сетевые • " + a.networkOrders,
              "Для финала выполни «Три деревни»",
              "в первом своём гипермаркете.");
          if (all.isEmpty())
            d.set(
                13,
                Items.BRICKS,
                GREEN,
                "Построй первый магазин",
                null,
                "Встань на площадке и введи /p5 build.");
          for (int i = page * 18; i < Math.min(all.size(), page * 18 + 18); i++) {
            var b = all.get(i);
            var missing = new StringJoiner(", ");
            for (int k = 0; k < names.length; k++)
              if (b.radius >= Franchise.levels[k] && !has(b, 1 << k))
                missing.add(names[k].split(" ")[0]);
            int low = 0;
            for (int n : b.stock) if (n < 6) low++;
            boolean hq = head(a, b);
            d.set(
                9 + i % 18,
                hq ? Items.BEACON : Items.BRICKS,
                hq ? GOLD : GREEN,
                label(b) + (hq ? " • Головной" : ""),
                () -> select.accept(b),
                "Координаты • " + coords(b),
                "К получению • " + Partners.balance(p, b) + " ₽",
                "С продаж • " + b.earned + " ₽   Заказы • " + b.contractsPaid + " ₽",
                product < 0
                    ? "Мало товара • " + low + " из " + goods.length
                    : goods[product] + " • " + b.stock[product] + " шт.",
                missing.length() == 0 ? "Полный штат" : "Нужны • " + missing);
          }
          if (page > 0)
            d.set(
                27,
                Items.ARROW,
                GREEN,
                "Предыдущие",
                () -> choose(title, page - 1, back, select, product));
          if (all.size() > (page + 1) * 18)
            d.set(
                35,
                Items.ARROW,
                GREEN,
                "Следующие",
                () -> choose(title, page + 1, back, select, product));
          if (head(a, local)) {
            d.set(30, Items.WRITABLE_BOOK, GOLD, "Заказы и сетевой контракт", this::board);
            d.set(
                32,
                Items.CHEST,
                GREEN,
                "Собрать доход всей сети",
                () -> {
                  long sum = 0;
                  for (var b : all) {
                    if (Partners.balance(p, b) > Long.MAX_VALUE - a.rub - sum) {
                      message("Слишком большой баланс.", "");
                      return;
                    }
                    sum += Partners.balance(p, b);
                  }
                  a.rub += sum;
                  for (var b : all) Partners.clear(p, b);
                  save();
                  message(null, "Зачислено " + sum + " ₽.");
                  list(page);
                },
                "Накоплено • " + all.stream().mapToLong(b -> Partners.balance(p, b)).sum() + " ₽");
          } else
            d.set(
                31,
                Items.COMPASS,
                YELLOW,
                "Управление из головного магазина",
                null,
                head(a, data.stores.get(a.personal))
                    ? coords(data.stores.get(a.personal))
                    : "Расширь свой магазин до 25×25.");
        });
  }

  void stock(Branch from, int page) {
    d.show(
        () -> {
          frame("Остатки • " + label(from), () -> list(page), coords(from));
          for (int i = 0; i < goods.length; i++) {
            int id = i;
            d.set(
                10 + i % 6 + (i / 6) * 9,
                items[i],
                from.stock[i] < 6 ? RED : GREEN,
                goods[i] + " • " + from.stock[i] + " шт.",
                head(a, local)
                    ? () ->
                        choose(
                            "Куда отправить?",
                            0,
                            () -> stock(from, page),
                            to -> {
                              if (to == from) {
                                message("Выбери другой магазин.", "");
                                stock(from, page);
                              } else transferPage(from, to, id, page);
                            },
                            id)
                    : null,
                head(a, local)
                    ? "Выбери получателя для перевозки"
                    : "Перевозки из головного магазина");
          }
          if (local == from)
            d.set(31, Items.BELL, YELLOW, "Найм и расширение", () -> d.show(d::franchisePage));
        });
  }

  void transferPage(Branch from, Branch to, int product, int page) {
    d.show(
        () -> {
          frame("Перевозка • " + goods[product], () -> stock(from, page));
          d.set(
              12,
              Items.CHEST,
              YELLOW,
              "Из №" + (all.indexOf(from) + 1) + " • " + from.stock[product],
              null,
              coords(from));
          d.set(
              14,
              Items.BARREL,
              GREEN,
              "В №" + (all.indexOf(to) + 1) + " • " + to.stock[product] + "/30",
              null,
              coords(to));
          int slot = 20;
          for (int n : new int[] {1, 5, 10, 20}) {
            d.set(
                slot++,
                items[product],
                GOLD,
                "Отправить " + n + " шт.",
                () -> {
                  var err = Network.transfer(p, from, to, product, n);
                  message(err, "Доставлено " + n + " шт. в №" + (all.indexOf(to) + 1));
                  transferPage(from, to, product, page);
                },
                "Перевозка бесплатная и мгновенная.");
          }
        });
  }

  void board() {
    if (!owned(p, local)) {
      d.home();
      return;
    }
    d.show(
        () -> {
          frame(
              "Заказы • №" + (all.indexOf(local) + 1),
              () -> d.show(d::franchisePage),
              "На счёте " + a.rub + " ₽",
              "Место обновляется через 30 минут",
              "игры с момента принятия заказа.");
          Item[] icons = {Items.BREAD, Items.CAKE, Items.CLOCK, Items.BEACON};
          for (int i = 0; i < 4; i++) {
            var offer = draft(local, i, all);
            boolean group = i == GROUP;
            boolean allowed = has(local, CASHIER) && (!group || head(a, local)) && free(local) >= 0;
            String reason =
                !has(local, CASHIER)
                    ? "Сначала найми Галю"
                    : group && !head(a, local)
                        ? "В головном гипермаркете"
                        : free(local) < 0 ? "Места заняты" : "Открыть условия и выбор запасов";
            d.set(
                10 + i * 2,
                icons[i],
                allowed ? GOLD : GRAY,
                titles[i] + " • " + offer.reward + " ₽",
                allowed ? () -> details(offer, false) : null,
                "Срок • " + offer.left / 60 + " мин",
                group ? "Головной и два филиала с Галей и Ириной" : "Заказ одной деревни",
                reason);
          }
          for (int i = 0; i < capacity(local); i++) {
            var o = local.orders[i];
            if (o == null) {
              int delay = local.cooldown[i];
              d.set(
                  29 + 4 * i,
                  delay == 0 ? Items.LIME_DYE : Items.CLOCK,
                  YELLOW,
                  delay == 0
                      ? "Свободное место"
                      : "Следующий заказ через " + (delay + 59) / 60 + " мин",
                  null);
            } else {
              boolean ready = o.check == 0 && near(p, 5);
              d.set(
                  29 + 4 * i,
                  ready ? Items.LIME_CONCRETE : Items.CHEST,
                  GREEN,
                  (ready ? "Сдать • " : "") + titles[o.kind] + " • " + o.clock(),
                  ready ? () -> finish(o) : () -> details(o, true),
                  o.stage(),
                  "Выплата • " + o.reward + " ₽");
            }
          }
          d.set(
              22,
              Items.BOOK,
              AQUA,
              "Как отгрузить товар",
              null,
              "Выбери предложение в верхнем ряду.",
              "Текущие заказы расположены внизу.",
              "Галя проверяет партию 10 секунд.",
              "Для сдачи нажми ПКМ по бочке на складе.");
        });
  }

  void finish(Order o) {
    var error = deliver(p, local, o);
    message(
        error, "Заказ выполнен • +" + (local.partner.isEmpty() ? o.reward : o.reward / 2) + " ₽");
    board();
  }

  void details(Order o, boolean live) {
    d.show(
        () -> {
          if (live && !active(local, o)) {
            board();
            return;
          }
          int quote = price(all, o);
          frame(
              titles[o.kind] + " • " + o.clock(),
              this::board,
              "Выплата " + o.reward + " ₽ • счёт " + a.rub + " ₽",
              quote < 0 ? "Укажи поставщиков" : "Докупить недостающее • " + quote + " ₽",
              live ? o.stage() : "Срок идёт только пока ты онлайн.",
              "При просрочке собранное уйдёт без оплаты.");
          for (int i = 0; i < 3; i++) line(o, i, live);
          if (!live) {
            d.set(
                31,
                Items.LIME_CONCRETE,
                GREEN,
                "Принять заказ • " + o.reward + " ₽",
                () -> {
                  var err = accept(p, local, o);
                  message(err, "Заказ принят. Отгрузка у бочки.");
                  details(o, err == null);
                },
                "Срок • " + o.left / 60 + " мин",
                quote < 0 ? "Сначала выбери магазины." : "Цена недостачи сейчас • " + quote + " ₽",
                "При просрочке собранные продукты",
                "уйдут деревне без выплаты.");
          } else {
            d.set(
                41,
                Items.BARREL,
                o.check == 0 ? GREEN : YELLOW,
                o.stage(),
                () -> finish(o),
                "Сдача у бочки • " + o.reward + " ₽");
            if (quote > 0)
              d.set(
                  39,
                  Items.GOLD_INGOT,
                  GOLD,
                  "Докупить недостачу • " + quote + " ₽",
                  () ->
                      d.confirm(
                          Items.GOLD_INGOT,
                          "Докупить до " + quote + " ₽?",
                          () -> {
                            var err = purchase(p, local, o, quote);
                            message(err, "Недостача оплачена. На счёте " + a.rub + " ₽.");
                            details(o, true);
                          },
                          "Закупка по базовым ценам прямо в заказ.",
                          "Остаток собери с полок."));
          }
          d.set(
              43,
              Items.BOOK,
              AQUA,
              "Сборка заказа",
              null,
              "Товар • взять с полок. Сундук • из рюкзака.",
              "Кнопка под товаром меняет запас для розницы.",
              "Грузчик берёт по единице каждые 10 с.",
              "Приёмка у бочки рядом с банкоматом.");
        });
  }

  void line(Order o, int i, boolean live) {
    int slot = 10 + 3 * i;
    Branch src = source(all, o, i);
    int id = o.item(i);
    if (!live && o.kind == GROUP) {
      d.set(
          slot,
          Items.MAP,
          AQUA,
          goods[id] + " × " + o.need[i],
          () ->
              choose(
                  "Поставщик • " + goods[id],
                  0,
                  () -> details(o, false),
                  b -> {
                    if (!managed(b)) message("Здесь нужны Галя и управляющая.", "");
                    else {
                      for (int j = 0; j < 3; j++)
                        if (o.source[j] == (all.indexOf(b) + 1)) o.source[j] = 0;
                      o.source[i] = (all.indexOf(b) + 1);
                    }
                    details(o, false);
                  },
                  id),
          src == null ? "Выбери магазин" : label(src) + " • на полках " + src.stock[id],
          "Нужны три разных магазина с Галей",
          "и управляющей, включая головной.");
    } else if (src != null) {
      d.set(
          slot,
          items[id],
          GREEN,
          goods[id] + " • " + o.packed[i] + "/" + o.need[i],
          live
              ? () -> {
                if (!active(local, o)) return;
                int taken = pack(src, o, i, Integer.MAX_VALUE);
                if (taken > 0) save();
                message(taken > 0 ? null : "Нет доступного остатка.", "Взято с полок • " + taken);
                details(o, true);
              }
              : null,
          "Магазин №" + (all.indexOf(src) + 1) + " • в наличии " + src.stock[id],
          "Не хватает • " + missing(src, o, i) + " шт.",
          live ? "Нажми для сборки с полок" : "Настрой запас ниже");
    }
    d.set(
        slot + 9,
        Items.OAK_SIGN,
        YELLOW,
        "Оставить на полке • " + o.reserve[i],
        () -> {
          o.reserve[i] = (o.reserve[i] + 5) % 25;
          if (live) save();
          details(o, live);
        },
        goods[id],
        "Нажимай для выбора от 0 до 20 шт.",
        "Ограничение действует на сборку заказа.");
    if (live)
      d.set(
          slot + 18,
          Items.CHEST,
          AQUA,
          "Из рюкзака • " + goods[id],
          () -> {
            if (!active(local, o)) return;
            int count = deposit(p, o, i);
            if (count > 0) save();
            message(
                count > 0 ? null : "Нет товара или строка уже собрана.",
                "Из рюкзака • " + count + " шт.");
            details(o, true);
          },
          "Передать до " + o.remaining(i) + " шт. в заказ");
  }
}
