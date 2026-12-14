package ru.p5;

import static ru.p5.Bank.Action.*;
import static ru.p5.Shop.*;

import java.util.*;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.*;
import net.minecraft.screen.*;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

final class Desk extends GenericContainerScreenHandler {
  static final int SIZE = 45;
  final ServerPlayerEntity user;
  final Entity npc, shop;
  final Staff.Role role;
  final Account a;
  final net.minecraft.util.math.BlockPos origin;
  final Runnable[] clicks = new Runnable[SIZE];
  static final Item[] badges = {
    Items.BRUSH,
    Items.CHEST_MINECART,
    Items.GOLD_NUGGET,
    Items.BUNDLE,
    Items.SHIELD,
    Items.WRITABLE_BOOK,
    Items.DIAMOND,
    Items.GOLDEN_HELMET
  };
  static final int[] seats = {11, 12, 14, 15, 20, 21, 23, 24};
  static final int[] amounts = {1, 10, 100, 1000, 10000};
  long painted;
  Runnable view;
  String receipt;
  boolean success;

  Desk(int id, ServerPlayerEntity p, Entity npc, Entity shop, Staff.Role role) {
    super(ScreenHandlerType.GENERIC_9X5, id, p.getInventory(), new SimpleInventory(SIZE), 5);
    this.user = p;
    this.npc = npc;
    this.shop = shop;
    this.role = role;
    a = account(p);
    origin = p.getBlockPos();
    cityPage = role == Staff.Role.CITY;
    if (!cityPage) home();
  }

  @Override
  public boolean canUse(PlayerEntity p) {
    if (npc == null)
      return p == user
          && p.isAlive()
          && !p.isSpectator()
          && p.getWorld() == server.getOverworld()
          && (shop == null ? p.getBlockPos().equals(origin) : shop.isAlive() && site(user) == shop);
    return p == user
        && p.isAlive()
        && !p.isSpectator()
        && npc.isAlive()
        && p.getWorld() == npc.getWorld()
        && npc.squaredDistanceTo(p) <= 25
        && shop.isAlive()
        && p.getWorld() == shop.getWorld()
        && Math.abs(p.getX() - shop.getX()) <= 12.5
        && Math.abs(p.getZ() - shop.getZ()) <= 12.5;
  }

  @Override
  public ItemStack quickMove(PlayerEntity p, int slot) {
    return ItemStack.EMPTY;
  }

  @Override
  public void onSlotClick(int slot, int mouse, SlotActionType action, PlayerEntity p) {
    // Button icons are display-only. Never pass a click through to the container.
    if (!canUse(p) || site(user) != shop) {
      user.closeHandledScreen();
      return;
    }
    if (action == SlotActionType.PICKUP
        && (mouse == 0 || mouse == 1)
        && slot >= 0
        && slot < SIZE
        && clicks[slot] != null) clicks[slot].run();
    if (user.currentScreenHandler == this) syncState();
  }

  @Override
  public void sendContentUpdates() {
    if (view != null && painted != now()) view.run();
    super.sendContentUpdates();
  }

  void set(int i, Item item, Formatting color, String name, Runnable action, String... tips) {
    ItemStack s = new ItemStack(item);
    s.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name).formatted(color));
    if (role == Staff.Role.HR) {
      for (int k = 0; k < items.length; k++)
        if (item == items[k] && name.startsWith(goods[k])) Products.mark(s, k);
    }
    if (item == Items.PAPER && name.contains("карту")) Products.mark(s, Products.BANK);
    if (item == Items.DIAMOND && role == Staff.Role.BANK) Products.mark(s, Products.DIAMOND);
    s.set(DataComponentTypes.HIDE_ADDITIONAL_TOOLTIP, net.minecraft.util.Unit.INSTANCE);
    if (tips.length > 0) {
      List<Text> lore = new ArrayList<>();
      for (String t : tips) lore.add(Text.literal(t).formatted(Formatting.GRAY));
      s.set(DataComponentTypes.LORE, new LoreComponent(lore));
    }
    getSlot(i).setStack(s);
    clicks[i] = action;
  }

  boolean cityPage;
  Runnable cityHome;

  void show(Runnable page) {
    if (cityPage && cityHome == null) cityHome = page;
    view = page;
    page.run();
  }

  boolean teller;

  void home() {
    if (cityHome != null) {
      show(cityHome);
      return;
    }
    if (teller) {
      show(this::bankPage);
      return;
    }
    if (npc == null) {
      show(this::franchisePage);
      return;
    }
    show(role == Staff.Role.HR ? this::jobsPage : this::bankPage);
  }

  void frame(boolean back) {
    painted = now();
    Arrays.fill(clicks, null);
    boolean bank = role == Staff.Role.BANK || teller;
    for (int i = 0; i < SIZE; i++) getSlot(i).setStack(ItemStack.EMPTY);
    if (back) set(36, Items.ARROW, Formatting.YELLOW, "Назад", this::home);
    set(44, Items.BARRIER, Formatting.RED, "Закрыть", user::closeHandledScreen);
    if (bank)
      set(
          4,
          Items.GOLD_INGOT,
          Formatting.GOLD,
          "На счёте " + a.rub + " ₽",
          null,
          "Наличные • " + a.cash + " ₽",
          "Вклад • " + a.deposit + " ₽",
          "Долг • " + a.loan + " ₽",
          a.card ? "Карта активна" : "Карта ещё не открыта");
    else if (!cityPage && npc != null)
      set(
          4,
          Items.EXPERIENCE_BOTTLE,
          Formatting.GREEN,
          "Опыт • " + a.xp,
          null,
          "Смена длится 10 минут в магазине.",
          "Заверши не меньше трёх заданий.");
    if (receipt != null)
      set(
          40,
          success ? Items.LIME_DYE : Items.RED_DYE,
          success ? Formatting.GREEN : Formatting.RED,
          success ? "Готово" : "Операция отменена",
          null,
          receipt);
  }

  void result(boolean ok, String message) {
    receipt = message;
    success = ok;
    say(user, (ok ? "§a" : "§c") + message);
    user.sendMessage(Text.literal(message).formatted(ok ? Formatting.GREEN : Formatting.RED), true);
    run(
        user,
        "playsound "
            + (ok ? "entity.villager.yes" : "entity.villager.no")
            + " master @s ~ ~ ~ 0.6");
    home();
  }

  void confirm(Item item, String description, Runnable yes, String... lines) {
    show(
        () -> {
          frame(true);
          set(13, item, Formatting.GOLD, description, null, lines);
          set(21, Items.LIME_CONCRETE, Formatting.GREEN, "Подтвердить", yes, description);
          set(23, Items.RED_CONCRETE, Formatting.RED, "Отмена", this::home);
        });
  }

  void franchisePage() {
    frame(npc != null);
    var b = shop == null ? null : branch(shop);
    var personal = data.stores.get(a.personal);
    set(
        24,
        Items.GRASS_BLOCK,
        Formatting.GREEN,
        "Свободные участки",
        () -> handle(user, "plots"),
        "Перейти на ровную площадку 25×25",
        "/p5 plots");
    var chain = new ChainMenu(this);
    set(
        22,
        Items.MAP,
        Formatting.AQUA,
        "Моя сеть • " + a.outlets.size(),
        () -> chain.list(0),
        "Филиалы, доход, запасы и перевозки");
    boolean owned = b != null && Partners.member(user, b);
    set(
        4,
        Items.EMERALD_BLOCK,
        Formatting.GREEN,
        "Франшиза • " + a.rub + " ₽",
        null,
        "Рабочий опыт • " + a.xp,
        personal == null
            ? "Личного магазина пока нет"
            : "Мой магазин • " + Franchise.coords(personal));
    if (personal == null || shop == null) {
      set(
          11,
          Items.BRICKS,
          Formatting.GREEN,
          (a.life.faction == 1 ? "Построить Магнит" : "Построить Пятёрочку") + " • 50 000 ₽",
          () -> {
            if (shop == null) construction(null, 0);
            else {
              user.closeHandledScreen();
              say(
                  user,
                  "Встань в центре ровной площадки 15×15 вне магазина. Оставь 8 блоков высоты. Вход"
                      + " будет на юге (+Z).");
              button(user, "На участке нажми сюда или введи /p5 build", "build");
            }
          },
          "Нужно 40 опыта работы. Опыт сохранится.",
          "На свободном участке введи /p5 build.",
          "15×15 • для всех расширений нужно 25×25.",
          "Марина входит в стоимость. Кассир стоит 1 500 ₽.");
    } else if (personal != b) {
      set(
          11,
          Items.COMPASS,
          Formatting.GREEN,
          "Мой магазин • " + Franchise.size(personal.radius),
          () -> {
            user.closeHandledScreen();
            say(user, "Твой магазин • " + Franchise.coords(personal) + ". Внутри введи /p5 owner.");
          },
          "Координаты • " + Franchise.coords(personal),
          "К получению • " + Partners.balance(user, personal) + " ₽",
          "Управление внутри магазина.");
    }
    if (b == null) {
      set(
          15,
          Items.PLAYER_HEAD,
          Formatting.AQUA,
          "Открыть вдвоём",
          () -> Partners.choose(user, 0),
          "По 25 000 ₽ и 40 опыта",
          "Встань в центре площадки");
      return;
    }
    if (!owned) {
      if (b.owner.isEmpty())
        set(
            15,
            Items.GOLD_BLOCK,
            Formatting.GOLD,
            "Выкупить этот филиал • 50 000 ₽",
            () ->
                confirm(
                    Items.GOLD_BLOCK,
                    "Купить готовый филиал?",
                    () -> {
                      if (a.rub < 50000 || a.xp < 40 || !b.owner.isEmpty()) {
                        result(false, "Проверь баланс, опыт и владельца.");
                        return;
                      }
                      handle(user, "claim");
                      save();
                      show(this::franchisePage);
                    },
                    "Нужно 40 опыта. Доля с продаж 20%.",
                    "Штат и здание фиксированы."),
            "Доля с продаж 20%. Нужно 40 опыта.",
            "Расширять можно только свой новый магазин.");
      else set(15, Items.OAK_SIGN, Formatting.YELLOW, "У филиала есть владелец", null);
      return;
    }
    set(
        15,
        Items.CHEST,
        Formatting.GOLD,
        "Забрать доход • " + Partners.balance(user, b) + " ₽",
        () -> {
          Franchise.collect(user, b);
          show(this::franchisePage);
        },
        "Нажми для зачисления на счёт.");
    if (b.radius == 0) return;
    set(
        20,
        Items.WRITABLE_BOOK,
        Formatting.GOLD,
        "Заказы деревень",
        chain::board,
        "Ярмарка, свадьба, срочная поставка",
        "Сетевой контракт в головном магазине");
    int r = b.radius;
    set(
        11,
        Items.BRICKS,
        Formatting.GREEN,
        City.shopName(b) + " • " + Franchise.size(r),
        null,
        "В штате • " + Integer.bitCount(b.team) + " из 5",
        "Доля • " + (Franchise.has(b, Franchise.GUARD) ? 30 : 20) + "%",
        "С кассиром до " + (r == 7 ? 1 : r == 9 ? 2 : 3) + " продаж каждые 12 с,",
        "пока ты онлайн или в магазине есть игрок.");
    if (r < 12)
      set(
          13,
          Items.SCAFFOLDING,
          Formatting.GREEN,
          "Расширить до " + Franchise.size(Franchise.next(r)),
          () -> construction(b, r),
          "Цена • " + Franchise.cost(r) + " ₽",
          r == 7 ? "Откроется найм грузчика" : "Откроется найм банкира",
          "Персонал и доход сохранятся.");
    else set(13, Items.BEACON, Formatting.AQUA, "Гипермаркет • максимальный размер", null);
    set(
        31,
        Items.PLAYER_HEAD,
        Formatting.AQUA,
        "Сотрудники",
        () -> show(() -> team(b)),
        Partners.other(user, b),
        "Найм и условия работы");
  }

  void team(Branch b) {
    frame(true);
    set(4, Items.PLAYER_HEAD, Formatting.AQUA, "Сотрудники", null, Partners.other(user, b));
    set(36, Items.ARROW, Formatting.YELLOW, "Назад", () -> show(this::franchisePage));
    int r = b.radius;
    Item[] icons = {
      Items.GOLD_NUGGET, Items.SHIELD, Items.CHEST_MINECART, Items.DIAMOND, Items.BELL
    };
    for (int k = 0; k < icons.length; k++) {
      int i = k;
      boolean hired = Franchise.has(b, 1 << i), locked = r < Franchise.levels[i];
      String name = Franchise.names[i];
      set(
          9 + i * 2,
          icons[i],
          hired ? Formatting.GREEN : locked ? Formatting.GRAY : Formatting.GOLD,
          (hired ? "В штате • " : locked ? "Недоступен • " : "Нанять • ") + name,
          hired || locked
              ? null
              : () ->
                  confirm(
                      icons[i],
                      "Нанять за " + Franchise.fees[i] + " ₽?",
                      () -> {
                        String err = Franchise.hire(user, shop, i);
                        result(err == null, err == null ? "Принят в штат • " + name : err);
                        show(() -> team(b));
                      },
                      name,
                      Franchise.perks[i],
                      "Разовый платёж."),
          Franchise.perks[i],
          hired
              ? "Сотрудник работает"
              : locked
                  ? "Нужен размер " + Franchise.size(Franchise.levels[i])
                  : "Разовый платёж • " + Franchise.fees[i] + " ₽");
    }
  }

  void construction(Branch b, int r) {
    var floor = r == 0 ? origin : shop.getBlockPos().down();
    var size = Franchise.size(Franchise.next(r));
    confirm(
        Items.BRICKS,
        (r == 0 ? "Построить " : "Расширить до ") + size + " за " + Franchise.cost(r) + " ₽?",
        () -> {
          user.closeHandledScreen();
          try {
            String err = Franchise.build(user, floor, shop, r, null);
            if (err != null) say(user, "§c" + err);
          } catch (java.io.IOException ex) {
            say(user, "Не удалось прочитать план магазина.");
          }
        },
        "Центр пола • " + floor.toShortString(),
        "Участок " + size + " • высота 8 • вход на юг (+Z)",
        r == 0
            ? "Нужно 40 опыта. Пол появится у ног."
            : "Освободи бочку. Магазин будет перестроен.",
        "Баланс • " + a.rub + " ₽");
  }

  void jobsPage() {
    frame(false);
    set(28, Items.COMPASS, Formatting.YELLOW, "Торговые войны", () -> Wars.story(user));
    set(
        34,
        Items.NETHER_STAR,
        Formatting.GOLD,
        "Репутация и события",
        () -> Business.menu(user, shop));
    set(
        32,
        Items.EMERALD_BLOCK,
        Formatting.GREEN,
        "Франшиза • Моя сеть",
        () -> show(this::franchisePage),
        "Строительство, персонал и расширение",
        "Получить доход или купить филиал");
    if (a.job >= 0) {
      int id = a.job;
      boolean here = shop.getUuidAsString().equals(a.site);
      set(
          13,
          badges[id],
          Formatting.GOLD,
          "Смена • " + jobs[id],
          null,
          "Осталось "
              + a.time / 60
              + " мин "
              + a.time % 60
              + " с • выполнено "
              + a.count
              + " (мин. 3)",
          "Оклад " + pay[id] + " ₽ • премия " + a.bonus + " ₽",
          here ? "Смена идёт" : "Вернись в свой филиал");
      set(
          21,
          Items.COMPASS,
          Formatting.GREEN,
          "Текущее задание",
          () -> {
            user.closeHandledScreen();
            if (a.job >= 0) task(user, a);
          },
          tasks[id][a.event],
          "ПКМ • " + points[target(a)]);
      set(
          23,
          Items.RED_BED,
          Formatting.RED,
          "Прервать смену",
          () -> {
            String branch = a.site;
            confirm(
                Items.RED_BED,
                "Уйти без зарплаты?",
                () -> {
                  if (a.job != id || !a.site.equals(branch)) {
                    result(false, "Смена уже изменилась.");
                    return;
                  }
                  endShift(user, a);
                  result(true, "Смена прервана без оплаты.");
                },
                "Оклад и премия за смену не начислятся.");
          },
          "Зарплата за смену не начислится.");
      return;
    }
    for (int i = 0; i < jobs.length; i++) {
      int id = i;
      boolean local = i != 6 || shop.getCommandTags().contains("center12");
      boolean open = local && a.xp >= levels[i];
      String why =
          !local
              ? "Только в гипермаркете"
              : !open ? "Нужно опыта • " + levels[i] : "Нажми для трудоустройства";
      set(
          seats[i],
          badges[i],
          open ? Formatting.GREEN : Formatting.RED,
          jobs[i],
          open
              ? () -> {
                confirm(
                    badges[id],
                    jobs[id] + " • " + pay[id] + " ₽",
                    () -> {
                      if (!startShift(user, shop, id)) {
                        result(false, "Вакансия недоступна.");
                        return;
                      }
                      user.closeHandledScreen();
                      say(user, "Марина • Добро пожаловать! Задание слева вверху.");
                      run(user, "playsound entity.villager.yes master @s ~ ~ ~ 0.6");
                    },
                    "Смена 10 минут • минимум 3 задания",
                    "За задание от 50 ₽ премии.",
                    "Начать смену сейчас?");
              }
              : null,
          "Оклад • " + pay[i] + " ₽",
          why,
          "Пример задания • " + tasks[i][0]);
    }
    set(
        30,
        Items.BOOK,
        Formatting.YELLOW,
        "Как работать",
        null,
        "Выбери должность и подтверди выход.",
        "Следи за заданием в левом верхнем углу.",
        "ПКМ по рабочему месту или /p5 work рядом.",
        "Зарплата придёт на счёт в конце смены.");
  }

  void operation(int slot, Item icon, String label, Bank.Action op, String... lines) {
    int quote = data.rate;
    long deposit = a.deposit;
    set(
        slot,
        icon,
        Formatting.AQUA,
        label,
        () ->
            confirm(
                icon,
                label,
                () -> {
                  if (((op == BUY || op == SELL) && data.rate != quote)
                      || (op == WITHDRAW && deposit != a.deposit)) {
                    result(false, "Сумма изменилась. Проверь новые условия.");
                    return;
                  }
                  Bank.Result r = Bank.apply(user, op, null, 0, true);
                  result(r.ok(), r.message());
                },
                lines),
        lines);
  }

  void bankPage() {
    frame(false);
    set(
        22,
        Items.EMERALD,
        Formatting.GREEN,
        "Обмен и продажа",
        () -> show(this::exchange),
        "Слитки, изумруды и алмазы");
    operation(
        10,
        Items.PAPER,
        a.card ? "Перевыпустить карту • 50 ₽" : "Открыть карту бесплатно",
        a.card ? REISSUE : OPEN,
        "Карта для покупок и переводов",
        "Привязана к твоему персонажу.");
    operation(12, Items.GOLD_NUGGET, "Снять 100 ₽", CASH, "Со счёта в наличные");
    operation(13, Items.GOLD_BLOCK, "Внести 100 ₽", IN, "Из наличных на счёт");
    set(
        16,
        Items.ENDER_PEARL,
        Formatting.AQUA,
        "Перевести игроку",
        () -> {
          if (!a.card) {
            result(false, "Сначала открой карту.");
            return;
          }
          recipients(0);
        },
        "Выбери игрока в сети и сумму.",
        "Для перевода нужна карта.");
    operation(
        28,
        Items.CHEST,
        "На вклад • 1000 ₽",
        DEPOSIT,
        "Ставка 1% за игровой день.",
        "До 1000 ₽ за начисление.");
    operation(
        30,
        Items.MINECART,
        "Забрать вклад • " + a.deposit + " ₽",
        WITHDRAW,
        "Весь вклад вернётся на счёт.");
    if (a.loan == 0)
      operation(
          34,
          Items.WRITABLE_BOOK,
          "Взять кредит • 2000 ₽",
          LOAN,
          "Вернуть нужно 2200 ₽.",
          "Погашение одним платежом.");
    else
      operation(
          34,
          Items.BOOK,
          "Погасить кредит • " + a.loan + " ₽",
          REPAY,
          "Деньги будут списаны со счёта.");
  }

  void exchange() {
    frame(true);
    for (var r : Resources.values()) {
      int slot =
          switch (r) {
            case IRON -> 11;
            case GOLD -> 13;
            case EMERALD -> 15;
          };
      set(
          slot,
          r.icon,
          Formatting.GREEN,
          "Продать • " + r.label,
          () -> sale(r),
          "За штуку • " + r.price + " ₽",
          "С собой • " + user.getInventory().count(r.icon),
          "Выбери количество и подтверди.");
    }
    operation(
        20,
        Items.DIAMOND,
        "Продать алмаз • " + data.rate + " ₽",
        SELL,
        "Банк заберёт один алмаз.",
        "В инвентаре • " + user.getInventory().count(Items.DIAMOND));
    operation(
        24,
        Items.DIAMOND_ORE,
        "Купить алмаз • " + (data.rate + 250) + " ₽",
        BUY,
        "Получишь один алмаз.");
    set(
        22,
        Items.CLOCK,
        Formatting.YELLOW,
        "Курс на сегодня",
        null,
        "Банк покупает за " + data.rate + " ₽",
        "Банк продаёт за " + (data.rate + 250) + " ₽",
        "Курс меняется раз в игровой день.");
  }

  void sale(Resources r) {
    show(
        () -> {
          frame(true);
          int have = user.getInventory().count(r.icon);
          set(
              13,
              r.icon,
              Formatting.GOLD,
              r.label + " • " + r.price + " ₽",
              null,
              "С собой • " + have);
          int[] choices = {1, 8, 16, 64, have};
          for (int j = 0; j < choices.length; j++) {
            int count = choices[j];
            String label =
                (j == 4 ? "Всё • " : "") + count + " шт. за " + ((long) count * r.price) + " ₽";
            boolean ok = count > 0 && count <= have;
            set(
                20 + j,
                r.icon,
                ok ? Formatting.GREEN : Formatting.GRAY,
                label,
                !ok
                    ? null
                    : () ->
                        confirm(
                            r.icon,
                            label,
                            () -> {
                              var result = r.sell(user, count);
                              result(result.ok(), result.message());
                            },
                            r.label,
                            "Деньги поступят на счёт."),
                ok ? "Перейти к подтверждению" : "Недостаточно предметов");
          }
        });
  }

  void recipients(int page) {
    // Keep the list still while the player is choosing a name.
    var people =
        server.getPlayerManager().getPlayerList().stream()
            .filter(q -> q != user)
            .sorted(Comparator.comparing(q -> q.getGameProfile().getName()))
            .toList();
    int n = Math.min(page, Math.max(0, (people.size() - 1) / 27));
    show(
        () -> {
          frame(true);
          if (people.isEmpty())
            set(
                22,
                Items.PAPER,
                Formatting.YELLOW,
                "Нет других игроков",
                null,
                "Подожди, пока кто-нибудь войдёт.");
          for (int i = n * 27; i < Math.min(people.size(), n * 27 + 27); i++) {
            var q = people.get(i);
            UUID id = q.getUuid();
            String name = q.getGameProfile().getName();
            set(
                9 + i % 27,
                Items.PLAYER_HEAD,
                Formatting.AQUA,
                name,
                () -> amount(id, name, 0),
                "Выбрать получателя");
          }
          if (n > 0)
            set(38, Items.ARROW, Formatting.YELLOW, "Предыдущая страница", () -> recipients(n - 1));
          if ((n + 1) * 27 < people.size())
            set(42, Items.ARROW, Formatting.YELLOW, "Следующая страница", () -> recipients(n + 1));
          set(40, Items.SPYGLASS, Formatting.AQUA, "Обновить список", () -> recipients(n));
        });
  }

  void amount(UUID target, String name, int rub) {
    show(
        () -> {
          frame(true);
          set(
              13,
              Items.PLAYER_HEAD,
              Formatting.GOLD,
              name + " • " + rub + " ₽",
              null,
              "Нажимай на суммы, чтобы сложить их.");
          for (int i = 0; i < amounts.length; i++) {
            int add = amounts[i];
            boolean ok = (long) rub + add <= Math.min(a.rub, Integer.MAX_VALUE);
            set(
                20 + i,
                Items.GOLD_NUGGET,
                ok ? Formatting.GREEN : Formatting.GRAY,
                "+" + add + " ₽",
                ok ? () -> amount(target, name, rub + add) : null);
          }
          set(
              29,
              Items.RED_DYE,
              Formatting.YELLOW,
              "Сбросить сумму",
              () -> amount(target, name, 0));
          set(
              33,
              Items.LIME_DYE,
              Formatting.GREEN,
              "Перевести " + rub + " ₽",
              rub == 0
                  ? null
                  : () -> {
                    confirm(
                        Items.PLAYER_HEAD,
                        "Перевод " + rub + " ₽",
                        () -> {
                          var q = server.getPlayerManager().getPlayer(target);
                          var r = Bank.apply(user, SEND, q, rub, true);
                          result(r.ok(), r.message());
                        },
                        "Получатель • " + name,
                        "Сумма • " + rub + " ₽");
                  },
              "Получатель • " + name);
          set(36, Items.ARROW, Formatting.YELLOW, "К выбору игрока", () -> recipients(0));
        });
  }
}
