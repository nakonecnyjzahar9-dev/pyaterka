package ru.p5;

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
import net.minecraft.util.math.BlockPos;

/** Per-worker puzzles. The server owns every slot and accounts for completion. */
final class Work extends GenericContainerScreenHandler {
  static class State {
    long seed = rng.nextLong();
    int[] cells = new int[32];
    int round, selected = -1;

    void reset() {
      Arrays.fill(cells, 0);
      selected = -1;
    }
  }

  static void nearby(ServerPlayerEntity p, Entity shop) {
    Account a = account(p);
    for (var pos : BlockPos.iterateOutwards(p.getBlockPos(), 4, 3, 4)) {
      if (pos.isWithinDistance(p.getPos(), 4.5) && valid(shop, pos, target(a))) {
        open(p, shop, pos.toImmutable());
        return;
      }
    }
    say(p, "Подойди ближе. Рабочее место • " + points[target(a)]);
  }

  static boolean valid(Entity shop, BlockPos pos, int type) {
    int r =
        shop.getCommandTags().contains("center12")
            ? 12
            : shop.getCommandTags().contains("center9") ? 9 : 7;
    int dy = pos.getY() - shop.getBlockY();
    return Math.abs(shop.getBlockX() - pos.getX()) < r
        && Math.abs(shop.getBlockZ() - pos.getZ()) < r
        && dy >= -1
        && dy <= 2
        && station(shop.getWorld().getBlockState(pos).getBlock()) == type;
  }

  static void open(ServerPlayerEntity p, Entity shop, BlockPos pos) {
    Account a = account(p);
    if (a.job < 0 || !a.site.equals(shop.getUuidAsString()) || !valid(shop, pos, target(a))) return;
    if (a.puzzle == null) a.puzzle = new State();
    p.openHandledScreen(
        new SimpleNamedScreenHandlerFactory(
            (id, inv, user) -> new Work(id, p, shop, pos),
            Text.literal(titles[a.job]).styled(style -> style.withInsertion("pyaterka:work"))));
  }

  static final String[] titles = {
    "Уборка • смой пятна",
    "Склад • заполни ряды",
    "Касса • выдай сдачу",
    "Заказ • собери по списку",
    "Охрана • найди отличие",
    "Ревизия • проверь полку",
    "Банк • отсчитай сумму",
    "Бюджет • выбери план"
  };
  final Account a;
  final State state;
  final ServerPlayerEntity user;
  final BlockPos stationPos;
  final Entity shop;
  final Runnable[] clicks = new Runnable[54];
  final int[] cells;
  String feedback = "";
  boolean mistake;

  Work(int id, ServerPlayerEntity p, Entity shop, BlockPos pos) {
    super(ScreenHandlerType.GENERIC_9X6, id, p.getInventory(), new SimpleInventory(54), 6);
    this.user = p;
    this.shop = shop;
    this.stationPos = pos;
    a = account(p);
    state = a.puzzle;
    cells = state.cells;
    draw();
  }

  @Override
  public boolean canUse(PlayerEntity p) {
    return p == user
        && p.isAlive()
        && !p.isSpectator()
        && a.puzzle == state
        && a.job >= 0
        && a.time > 0
        && shop.isAlive()
        && shop.getWorld() == p.getWorld()
        && a.site.equals(shop.getUuidAsString())
        && stationPos.isWithinDistance(p.getPos(), 5.5)
        && valid(shop, stationPos, target(a))
        && site(user) == shop;
  }

  @Override
  public ItemStack quickMove(PlayerEntity player, int index) {
    return ItemStack.EMPTY;
  }

  @Override
  public void onSlotClick(int slot, int mouse, SlotActionType type, PlayerEntity player) {
    if (!canUse(player)) {
      user.closeHandledScreen();
      return;
    }
    if (type == SlotActionType.PICKUP
        && (mouse == 0 || mouse == 1)
        && slot >= 0
        && slot < 54
        && clicks[slot] != null) {
      feedback = "";
      mistake = false;
      clicks[slot].run();
    }
    if (user.currentScreenHandler == this) {
      draw();
      syncState();
    }
  }

  void win() {
    if (!canUse(user) || user.currentScreenHandler != this) return;
    user.closeHandledScreen();
    complete(user, a);
  }

  void error(String msg) {
    feedback = msg;
    mistake = true;
    user.playSoundToPlayer(
        net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(),
        net.minecraft.sound.SoundCategory.PLAYERS,
        .45f,
        .8f);
    user.sendMessage(Text.literal(msg).formatted(Formatting.RED), true);
  }

  void put(
      int slot,
      Item icon,
      int count,
      Formatting color,
      String label,
      Runnable click,
      String... lore) {
    ItemStack s = new ItemStack(icon, Math.max(1, count));
    if (count > s.getMaxCount()) s.set(DataComponentTypes.MAX_STACK_SIZE, 64);
    s.set(DataComponentTypes.CUSTOM_NAME, Text.literal(label).formatted(color));
    s.set(DataComponentTypes.HIDE_ADDITIONAL_TOOLTIP, net.minecraft.util.Unit.INSTANCE);
    List<Text> lines = new ArrayList<>();
    for (String line : lore) lines.add(Text.literal(line).formatted(Formatting.GRAY));
    if (!lines.isEmpty()) s.set(DataComponentTypes.LORE, new LoreComponent(lines));
    getSlot(slot).setStack(s);
    clicks[slot] = click;
  }

  void product(int slot, int i, int count, String label, Runnable click, String... lore) {
    put(slot, items[i], count, Formatting.WHITE, label, click, lore);
    Products.mark(getSlot(slot).getStack(), i);
  }

  void priceTag(int slot, int amount) {
    var stack = getSlot(slot).getStack();
    stack.set(
        DataComponentTypes.CUSTOM_NAME,
        stack.getName().copy().styled(style -> style.withInsertion("pyaterka:price:" + amount)));
  }

  void guide(String... lines) {
    put(4, Items.WRITABLE_BOOK, 1, Formatting.YELLOW, tasks[a.job][a.event], null, lines);
  }

  void submit(String label, Runnable check, String... lore) {
    put(52, Items.LIME_CONCRETE, 1, Formatting.GREEN, label, check, lore);
  }

  void draw() {
    Arrays.fill(clicks, null);
    for (int s = 0; s < 54; s++) getSlot(s).setStack(ItemStack.EMPTY);
    put(
        0,
        Desk.badges[a.job],
        1,
        Formatting.GREEN,
        jobs[a.job],
        null,
        "Наведи курсор на книгу для подсказки.",
        "Заданий за смену • " + a.count,
        "Премия • " + a.bonus + " ₽");
    put(
        8,
        Items.BARRIER,
        1,
        Formatting.RED,
        "Закрыть",
        user::closeHandledScreen,
        "Прогресс сохранится.");
    put(
        46,
        Items.ARROW,
        1,
        Formatting.YELLOW,
        "Начать раунд заново",
        state::reset,
        "Задание останется прежним.");
    getSlot(49).setStack(ItemStack.EMPTY);
    if (!feedback.isEmpty())
      put(
          48,
          mistake ? Items.RED_DYE : Items.LIME_DYE,
          1,
          mistake ? Formatting.RED : Formatting.GREEN,
          feedback,
          null);
    Random rand = new Random(state.seed + state.round * 131L);
    var ids = new ArrayList<Integer>();
    for (int i = 0; i < items.length; i++) ids.add(i);
    Collections.shuffle(ids, rand);
    switch (a.job) {
      case 0 -> clean(rand);
      case 1 -> unload(rand);
      case 2 -> cashier(rand, ids);
      case 3 -> pick(rand, ids);
      case 4 -> guard(rand, ids);
      case 5 -> audit(rand, ids);
      case 6 -> bank(rand);
      case 7 -> manage(rand);
    }
  }

  // A stroke also removes neighboring stains. Aim at a clean tile to reach both sides.
  boolean hit(int center, int tile) {
    int x = Math.abs(center % 7 - tile % 7), y = Math.abs(center / 7 - tile / 7);
    return switch (a.event) {
      case 0 -> x + y <= 1;
      case 1 -> y == 0 && x <= 1;
      default -> x == 0 && y <= 1;
    };
  }

  void clean(Random rand) {
    boolean[] dirty = new boolean[28];
    for (int i = 0; i < 5; i++) {
      int pivot = rand.nextInt(28);
      for (int j = 0; j < 28; j++) if (hit(pivot, j)) dirty[j] = true;
    }
    String shape =
        switch (a.event) {
          case 0 -> "Крест • центр и четыре соседа";
          case 1 -> "Три клетки по горизонтали";
          default -> "Три клетки по вертикали";
        };
    guide(
        shape,
        "Нажми на плитку, чтобы пройтись шваброй.",
        "Можно нажать и на чистую плитку.",
        "Смой все коричневые пятна.");
    int left = 0;
    for (int j = 0; j < 28; j++) {
      int index = j;
      boolean stain = dirty[j] && cells[j] == 0;
      if (stain) left++;
      put(
          10 + j % 7 + j / 7 * 9,
          stain ? Items.BROWN_CONCRETE : Items.LIGHT_BLUE_STAINED_GLASS_PANE,
          1,
          stain ? Formatting.GOLD : Formatting.AQUA,
          stain ? "Пятно • вымыть" : "Чистая плитка",
          () -> {
            int removed = 0, remain = 0;
            for (int t = 0; t < 28; t++)
              if (dirty[t] && cells[t] == 0) {
                if (hit(index, t)) {
                  cells[t] = 1;
                  removed++;
                } else remain++;
              }
            if (remain == 0) win();
            else if (removed == 0) error("Чисто! Выбери участок с пятнами.");
            else feedback = "Смыто: " + removed + " • осталось: " + remain;
          },
          shape);
    }
    put(6, Items.MUD, left, Formatting.GOLD, "Осталось пятен • " + left, null, shape);
  }

  void unload(Random rand) {
    int cap = 6 + a.event;
    var crates = new ArrayList<Integer>();
    for (int i = 0; i < 3; i++) {
      int n = 1 + rand.nextInt(cap - 1);
      crates.add(n);
      crates.add(cap - n);
    }
    Collections.shuffle(crates, rand);
    guide(
        "Выбери ящик в верхнем ряду.",
        "Нажми на полку ниже. Размер указан числом.",
        "Заполни 3 полки ровно по " + cap + " мест.",
        "Клик по серому ящику вернёт его.");
    int[] loads = new int[3];
    for (int j = 0; j < 6; j++) {
      int i = j, n = crates.get(i);
      if (cells[i] != 0) loads[cells[i] - 1] += n;
      boolean chosen = state.selected == j;
      put(
          10 + i,
          cells[i] != 0 ? Items.GRAY_DYE : chosen ? Items.LIME_CONCRETE : Items.CHEST,
          n,
          chosen ? Formatting.GREEN : Formatting.GOLD,
          "Ящик " + (i + 1) + " • мест: " + n,
          () -> {
            if (cells[i] != 0) {
              cells[i] = 0;
              state.selected = -1;
            } else state.selected = i;
          },
          cells[i] != 0
              ? "С полки " + cells[i] + " • вернуть"
              : chosen ? "Теперь выбери полку" : "Выбрать ящик");
    }
    for (int shelf = 0; shelf < 3; shelf++) {
      int k = shelf;
      Runnable place =
          () -> {
            int i = state.selected;
            if (i < 0) {
              error("Сначала выбери ящик.");
              return;
            }
            if (loads[k] + crates.get(i) > cap) {
              error("Ящик не помещается на полку.");
              return;
            }
            cells[i] = k + 1;
            state.selected = -1;
            if (java.util.stream.IntStream.range(0, 6).allMatch(j -> cells[j] > 0)) win();
          };
      for (int j = 0; j <= cap; j++)
        put(
            18 + k * 9 + j,
            j == 0
                ? Items.BARREL
                : j <= loads[k] ? Items.ORANGE_CONCRETE : Items.WHITE_STAINED_GLASS_PANE,
            1,
            Formatting.GOLD,
            "Полка " + (k + 1) + " • " + loads[k] + "/" + cap,
            place,
            "Свободно • " + (cap - loads[k]));
    }
  }

  void nextRound() {
    if (state.round == 2) {
      win();
      return;
    }
    state.round++;
    state.reset();
    feedback = "Верно! Чек " + (state.round + 1) + " из 3";
    user.playSoundToPlayer(
        net.minecraft.sound.SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,
        net.minecraft.sound.SoundCategory.PLAYERS,
        .4f,
        1.3f);
  }

  void cashier(Random rand, List<Integer> ids) {
    int first = ids.get(0), last = ids.get(1);
    int subtotal = costs[first] + costs[last];
    int deduction = a.event == 1 ? 10 : a.event == 2 ? costs[last] : 0;
    int paid = ((subtotal + 99) / 100 + 1 + rand.nextInt(3)) * 100;
    int change = paid - subtotal + deduction;

    put(
        1,
        Items.PAPER,
        state.round + 1,
        Formatting.GOLD,
        "Чек " + (state.round + 1) + " из 3",
        null);
    product(11, first, 1, goods[first] + " • " + costs[first] + " ₽", null);
    product(
        12,
        last,
        1,
        goods[last] + " • " + costs[last] + " ₽",
        null,
        a.event == 2 ? "Покупатель отказался" : "В чеке");
    String note =
        a.event == 1 ? "Скидка 10 ₽" : a.event == 2 ? "Отмена • " + goods[last] : "Без скидки";
    guide(
        "Чек " + (state.round + 1) + " из 3",
        goods[first] + " • " + costs[first] + " ₽",
        goods[last] + " • " + costs[last] + " ₽",
        note,
        "Покупатель дал " + paid + " ₽",
        "Выбери сдачу в нижнем ряду.");
    put(
        14,
        Items.PAPER,
        1,
        Formatting.YELLOW,
        note,
        null,
        "До изменений • " + subtotal + " ₽",
        "Вычесть • " + deduction + " ₽");
    put(16, Items.EMERALD, 1, Formatting.AQUA, "Покупатель дал " + paid + " ₽", null, note);
    var opts = new ArrayList<>(List.of(change, change - 10, change + 20, change + 50));
    Collections.shuffle(opts, rand);
    for (int i = 0; i < 4; i++) {
      int amount = opts.get(i);
      put(
          28 + i * 2,
          Items.GOLD_NUGGET,
          1,
          Formatting.GOLD,
          "Сдача • " + amount + " ₽",
          () -> {
            if (amount == change) nextRound();
            else error("Проверь сумму и сдачу ещё раз.");
          },
          "Дали • " + paid + " ₽",
          "По ценникам • " + subtotal + " ₽",
          note);
      priceTag(28 + i * 2, amount);
    }
  }

  void pick(Random rand, List<Integer> ids) {
    int n = 3 + a.event;
    int[] want = new int[12];
    guide(
        "Вверху список заказа, ниже товары.",
        "Клик по товару кладёт одну штуку в пакет.",
        "Клик по списку убирает одну штуку.",
        "В конце нажми зелёную кнопку.");
    for (int i = 0; i < n; i++) {
      int id = ids.get(i);
      want[id] = 1 + rand.nextInt(3);
      String text = goods[id] + " • " + cells[id] + "/" + want[id];
      if (cells[id] == want[id])
        put(
            11 + i,
            Items.LIME_DYE,
            1,
            Formatting.GREEN,
            text,
            () -> cells[id]--,
            "Убрать одну штуку");
      else
        product(
            11 + i,
            id,
            want[id] - cells[id],
            text,
            () -> {
              if (cells[id] > 0) cells[id]--;
            },
            "Осталось добавить • " + (want[id] - cells[id]));
    }
    Collections.shuffle(ids, rand);
    for (int i = 0; i < 12; i++) {
      int id = ids.get(i);
      product(
          28 + i % 6 + 9 * (i / 6),
          id,
          1,
          goods[id],
          () -> {
            if (cells[id] >= want[id])
              error(want[id] == 0 ? "Этого товара нет в заказе." : "Уже достаточно.");
            else cells[id]++;
          },
          "Добавить в пакет");
    }
    submit(
        "Упаковать заказ",
        () -> {
          for (int i = 0; i < 12; i++)
            if (cells[i] != want[i]) {
              error("Собери заказ полностью.");
              return;
            }
          win();
        });
  }

  void guard(Random rand, List<Integer> ids) {
    int diff = rand.nextInt(6);
    guide(
        "Проверка " + (state.round + 1) + " из 3",
        "Верхний ряд — чек, нижний — пакет.",
        "Сравни количество под каждым товаром.",
        "Нажми на несовпадающий товар.",
        "Проверь троих покупателей.");
    put(
        1,
        Items.PAPER,
        state.round + 1,
        Formatting.GOLD,
        "Проверка " + (state.round + 1) + " из 3",
        null);
    put(10, Items.PAPER, 1, Formatting.AQUA, "Чек", null);
    put(28, Items.BUNDLE, 1, Formatting.GOLD, "В пакете", null);
    for (int i = 0; i < 6; i++) {
      int id = ids.get(i), col = i, receipt = 2 + rand.nextInt(4), bag = receipt;
      if (i == diff) bag += a.event == 0 ? 1 : a.event == 1 ? -1 : rand.nextBoolean() ? 2 : -1;
      Runnable choose =
          () -> {
            if (col == diff) nextRound();
            else error("Здесь всё совпало. Проверь другие позиции.");
          };
      product(11 + i, id, receipt, goods[id] + " • в чеке " + receipt, choose);
      product(29 + i, id, bag, goods[id] + " • в пакете " + bag, choose);
    }
  }

  void audit(Random rand, List<Integer> ids) {
    int limit = 5 + rand.nextInt(6);
    String rule =
        switch (a.event) {
          case 0 -> "Срок истёк, если день ≤ " + limit;
          case 1 -> "Сравни цену в базе с ценником";
          default -> "Закажи товары с остатком < " + limit;
        };
    guide(
        rule,
        "Наведи курсор на каждую позицию.",
        "Нажми, чтобы отметить или снять метку.",
        "Подтверди зелёной кнопкой.");
    put(2, Items.PAPER, limit, Formatting.AQUA, rule, null);
    var positions = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5, 6, 7, 8));
    Collections.shuffle(positions, rand);
    int flags = 0;
    for (int i = 0; i < 9; i++) {
      int j = i, id = ids.get(i);
      boolean fail = i < 3;
      int datum =
          switch (a.event) {
            case 0 -> limit + (fail ? -rand.nextInt(4) : 1 + rand.nextInt(4));
            case 1 -> costs[id] + (fail ? 10 + rand.nextInt(30) : 0);
            default -> limit + (fail ? -1 - rand.nextInt(4) : rand.nextInt(5));
          };
      int col = positions.get(i);
      if (fail) flags |= 1 << j;
      String detail =
          switch (a.event) {
            case 0 -> "Годно до начала дня " + datum;
            case 1 -> "В базе " + costs[id] + " ₽ • на полке " + datum + " ₽";
            default -> "Остаток • " + datum + " шт.";
          };
      Runnable toggle = () -> cells[j] ^= 1;
      product(18 + col, id, 1, goods[id], toggle, detail, rule);
      put(
          27 + col,
          cells[j] == 1 ? Items.ORANGE_CONCRETE : Items.LIGHT_GRAY_STAINED_GLASS_PANE,
          1,
          Formatting.GOLD,
          cells[j] == 1 ? "Отмечено" : "Отметить",
          toggle,
          detail,
          rule);
    }
    int solution = flags;
    submit(
        "Завершить ревизию",
        () -> {
          for (int i = 0; i < 9; i++)
            if (cells[i] != ((solution >> i) & 1)) {
              error("Есть ошибка в списке. Проверь полку.");
              return;
            }
          win();
        },
        rule);
  }

  void bank(Random rand) {
    int[] notes = {10, 50, 100, 200, 500, 1000};
    int sum = 0, goal = 0;
    int first = a.event == 2 ? 2 : 0, last = a.event == 1 ? 4 : 6;

    for (int i = first; i < last; i++) {
      int j = i;
      int available = 2 + rand.nextInt(4);
      int needed = 1 + rand.nextInt(available);
      goal += notes[i] * needed;
      sum += notes[i] * cells[i];
      put(
          19 + i,
          available > cells[i] ? Items.PAPER : Items.GRAY_DYE,
          available - cells[i],
          Formatting.GREEN,
          "Добавить " + notes[i] + " ₽",
          () -> {
            if (cells[j] < available) cells[j]++;
            else error("Эти купюры закончились.");
          },
          "В кассе • " + (available - cells[i]) + " шт.");
      put(
          28 + i,
          cells[i] > 0 ? Items.MAP : Items.GRAY_STAINED_GLASS_PANE,
          cells[i],
          Formatting.YELLOW,
          "Убрать " + notes[i] + " ₽",
          () -> {
            if (cells[j] > 0) cells[j]--;
          },
          "В пачке • " + cells[i] + " шт.");
      priceTag(28 + i, notes[i]);
    }
    put(
        13,
        Items.EMERALD,
        1,
        Formatting.AQUA,
        "Заявка • " + goal + " ₽",
        null,
        "Набрано • " + sum + " ₽");
    int delta = goal - sum;
    guide(
        "Заявка на " + goal + " ₽",
        "В пачке " + sum + " ₽",
        delta < 0 ? "Убери " + (-delta) + " ₽" : "Осталось " + delta + " ₽",
        "Верхний ряд добавляет купюру, нижний убирает.",
        "Собери сумму и нажми «Выдать».");
    submit(
        "Выдать " + sum + " из " + goal + " ₽",
        () -> {
          if (delta == 0) win();
          else error(delta > 0 ? "Сумма меньше заявки." : "В пачке лишние деньги.");
        },
        "Разница • " + Math.abs(delta) + " ₽");
  }

  static final String[] plans = {
    "Вторая касса", "Доставка", "Обучение", "Ночная разгрузка", "Экспресс-касса", "Помощь в зале"
  };
  static final Item[] planIcons = {
    Items.RED_CONCRETE,
    Items.CHEST_MINECART,
    Items.BOOK,
    Items.BARREL,
    Items.YELLOW_CONCRETE,
    Items.BELL
  };
  static final int[][] effects = {{4, 0, 1}, {0, 4, 1}, {1, 0, 4}, {0, 3, 2}, {3, 2, 0}, {2, 1, 2}};
  static final String[] metrics = {"Кассы", "Запасы", "Сервис"};

  void manage(Random rand) {
    // Construct a feasible budget from an actual three-project plan.
    int[] goal = new int[3], total = new int[3], price = new int[6];
    int budget = 0, spent = 0;
    var sample = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5));
    sample.remove(Integer.valueOf(a.event));
    Collections.shuffle(sample, rand);

    for (int i = 0; i < 6; i++) {
      int id = i;
      price[i] = 200 + 100 * rand.nextInt(5);
      boolean reference = i == a.event || sample.indexOf(i) >= 0 && sample.indexOf(i) < 2;
      if (reference) budget += price[i];
      spent += cells[i] * price[i];
      for (int j = 0; j < 3; j++) {
        if (reference) goal[j] += effects[i][j];
        total[j] += cells[i] * effects[i][j];
      }
      Runnable toggle = () -> cells[id] ^= 1;
      String title = plans[i] + " • " + price[i] + " ₽";
      String details =
          "Кассы +" + effects[i][0] + " • Запасы +" + effects[i][1] + " • Сервис +" + effects[i][2];
      put(28 + i, planIcons[i], 1, Formatting.GOLD, title, toggle, details);
      put(
          37 + i,
          cells[i] == 1 ? Items.LIME_CONCRETE : Items.GRAY_STAINED_GLASS_PANE,
          1,
          Formatting.YELLOW,
          cells[i] == 1 ? "Отменить проект" : "Включить проект",
          toggle,
          title,
          details);
    }
    for (int i = 0; i < 3; i++) {
      boolean ok = total[i] >= goal[i];
      put(
          11 + i * 2,
          ok ? Items.LIME_DYE : Items.ORANGE_DYE,
          Math.max(1, goal[i] - total[i]),
          ok ? Formatting.GREEN : Formatting.GOLD,
          metrics[i] + " • " + total[i] + "/" + goal[i],
          null,
          ok ? "Цель достигнута" : "Не хватает " + (goal[i] - total[i]));
    }
    int remaining = budget - spent;
    guide(
        "Расход " + spent + " из " + budget + " ₽",
        metrics[0] + " • " + total[0] + "/" + goal[0],
        metrics[1] + " • " + total[1] + "/" + goal[1],
        metrics[2] + " • " + total[2] + "/" + goal[2],
        "Набери все показатели в рамках бюджета.",
        "Клик по проекту включает или отменяет его.");
    put(
        6,
        Items.GOLD_INGOT,
        1,
        Formatting.YELLOW,
        "Расход • " + spent + " из " + budget + " ₽",
        null,
        "Остаток • " + remaining + " ₽");
    submit(
        "Утвердить план",
        () -> {
          if (remaining < 0) {
            error("Бюджет превышен.");
            return;
          }
          for (int j = 0; j < 3; j++)
            if (total[j] < goal[j]) {
              error("Не выполнена цель • " + metrics[j]);
              return;
            }
          win();
        },
        "Расход • " + spent + " из " + budget + " ₽");
  }
}
