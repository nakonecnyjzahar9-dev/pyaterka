package ru.p5;

import static ru.p5.City.*;
import static ru.p5.Shop.*;

import net.minecraft.entity.*;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

final class Incidents {
  static String[] names =
      ("Пенсия пришла|Нашествие крыс|Фура перевернулась|Чёрная пятница|Проверка из Москвы|Корова в"
           + " магазине|Отключение электричества|Просрочка ожила|Инопланетный покупатель|Галя ушла"
           + " на перерыв|Сломалась касса|Пропал директор|День зарплаты|Дождь из продуктов|Тайный"
           + " покупатель|Потоп|Массовый возврат|Скидка 90%|Ошибка ценников|Потерянный"
           + " кошелёк|Сбежавшая тележка|Визит миллионера|Блогер приехал|Забастовка"
           + " сотрудников|Неожиданный аудит|Пропавшая поставка|Сломанный холодильник|День"
           + " бесплатных пакетов|Курьер заблудился|Покупатель требует директора|Гигантский"
           + " арбуз|Сбой банковской системы|Очередь бесконечности|Ночная инвентаризация|Соседний"
           + " магазин закрылся|Праздник района|Бабушка потеряла очки|Неизвестный"
           + " инвестор|Тараканий апокалипсис|Побег пельменей|Секретная распродажа|Мусорный"
           + " кризис|Подозрительная посылка|Проверка пожарной безопасности|Танцевальный"
           + " флешмоб|Нашествие снеговиков|Галя разозлилась|Временная аномалия|Нашествие"
           + " голубей|Конец света по акции")
          .split("\\|");

  static int effect(Branch b) {
    return switch (b.incident) {
      case 0, 9, 32 -> 0;
      case 6, 31 -> 1;
      case 4, 14, 24, 43 -> 2;
      case 3, 17, 40 -> 3;
      case 10, 23, 33 -> 4;
      default -> -1;
    };
  }

  static int stationId(int i) {
    return switch (i) {
      case 1, 2, 11, 13, 19, 25, 28, 36, 38, 39, 41, 42, 48 -> 5;
      case 4, 14, 22, 23, 24, 29, 33, 37, 43 -> 4;
      case 6, 8, 31, 47 -> 1;
      case 5, 7, 15, 20, 30, 44, 45, 46, 49 -> 8;
      case 18, 26, 40 -> 7;
      default -> 3;
    };
  }

  static int need(int i) {
    return switch (i) {
      case 0, 3, 44, 32 -> 5;
      case 1, 38, 39, 45, 48 -> 3;
      default -> clue(i).isEmpty() ? 1 + i % 3 : 1;
    };
  }

  static String hint(Branch b) {
    int i = b.incident;
    if (i < 0) return "";
    if (!clue(i).isEmpty()) return clue(i) + " • " + b.progress + "/" + need(i);
    return points[stationId(i)] + " • /p5 market • " + b.progress + "/" + need(i);
  }

  static void clear(Entity e) {
    String key = "event_" + e.getUuidAsString();
    for (var v :
        e.getWorld()
            .getOtherEntities(
                e, e.getBoundingBox().expand(35), x -> x.getCommandTags().contains(key)))
      v.discard();
  }

  static void begin(Entity e, Branch b, int i) {
    clear(e);
    b.helpers.clear();
    b.incident = i;
    b.remaining = 60 + 30 * (i % 3);
    b.progress = 0;
    b.next = now() + delay + rng.nextInt(delay * 4 / 3 + 1);
    var w = e.getWorld();
    int n =
        switch (i) {
          case 0 -> 50;
          case 3, 32, 44 -> 15;
          case 1, 7, 38, 39, 45, 48, 49 -> 5;
          case 5, 8, 11, 19, 20, 21, 22, 28, 29, 30, 36, 37, 41, 46 -> 1;
          default -> 0;
        };
    for (int j = 0; j < n; j++) {
      Entity v =
          switch (i) {
            case 5 -> EntityType.COW.create(w);
            case 1, 38 -> EntityType.SILVERFISH.create(w);
            case 7, 46, 49 -> EntityType.HUSK.create(w);
            case 39 -> EntityType.SLIME.create(w);
            case 45 -> EntityType.SNOW_GOLEM.create(w);
            case 48 -> EntityType.CHICKEN.create(w);
            case 20 -> EntityType.MINECART.create(w);
            case 30 -> EntityType.MAGMA_CUBE.create(w);
            default -> EntityType.VILLAGER.create(w);
          };
      if (v == null) continue;
      v.addCommandTag("p5");
      v.addCommandTag("event_" + e.getUuidAsString());
      v.setPosition(e.getX() + j % 3 - 1, e.getY(), e.getZ() + j / 3 % 5 - 2);
      if (i == 11 || i == 28 || i == 19 || i == 36 || i == 41) {
        v.setPosition(e.getX() + rng.nextInt(5) - 2, e.getY(), e.getZ() - 4);
        if (i == 19 || i == 36 || i == 41) {
          var stand = EntityType.ARMOR_STAND.create(w);
          stand.setPosition(v.getPos());
          stand.setInvulnerable(true);
          stand.setNoGravity(true);
          stand.setCustomName(
              Text.literal(i == 19 ? "Кошелёк" : i == 36 ? "Очки" : "Пакет мусора"));
          stand.setCustomNameVisible(true);
          stand.equipStack(
              EquipmentSlot.HEAD,
              new net.minecraft.item.ItemStack(i == 41 ? Items.COAL_BLOCK : Items.CHEST));
          stand.addCommandTag("event_" + e.getUuidAsString());
          stand.addCommandTag("p5");
          w.spawnEntity(stand);
          continue;
        }
      }
      if (v instanceof VillagerEntity q) {
        q.setAiDisabled(true);
        q.setInvulnerable(true);
        title(q, names[i], i == 0 ? "granny" : i == 11 ? "chief" : "buyer" + j % 4);
      } else if (i == 46) {
        v.addCommandTag("war");
        title(v, "Галя", "night");
      } else v.setCustomName(Text.literal(names[i]));
      if (i == 30 && v instanceof net.minecraft.entity.mob.MagmaCubeEntity cube) {
        cube.setSize(4, true);
        cube.setAiDisabled(true);
      }
      w.spawnEntity(v);
    }
    if (i == 2 || i == 13 || i == 25 || i == 42) {
      for (int j = 0; j < 8; j++) {
        var s = new net.minecraft.item.ItemStack(i == 13 ? items[rng.nextInt(12)] : Items.PAPER);
        s.set(
            net.minecraft.component.DataComponentTypes.CUSTOM_NAME,
            Text.literal(i == 13 ? "Небесный обед" : "Накладная поставки"));
        w.spawnEntity(
            new ItemEntity(
                w, e.getX() + rng.nextInt(9) - 4, e.getY() + 4, e.getZ() + rng.nextInt(9) - 4, s));
      }
    }
    if (i == 23 || i == 9) b.staffLoss = 90;
    if (i == 16) {
      b.income = Math.max(0, b.income - (b.partner.isEmpty() ? 200 : 100));
      b.partnerIncome = Math.max(0, b.partnerIncome - 100);
    }
    if (i == 26) b.stock[0] /= 2;
    for (var p : server.getOverworld().getPlayers())
      if (p.squaredDistanceTo(e) < 900) {
        say(p, "Событие магазина • " + names[i] + ". Участие по желанию.");
        button(p, "Посмотреть предложение", "market");
        if (i == 6) run(p, "effect give @s minecraft:darkness 25 0 true");
        if (i == 47) run(p, "effect give @s minecraft:jump_boost 30 4 true");
        if (i == 15) run(p, "effect give @s minecraft:slowness 30 1 true");
      }
  }

  static void tick(ServerPlayerEntity p, Entity e, Branch b) {
    if (b.launched != now()) {
      b.launched = now();
      if (b.incident < 0 && now() >= b.next) begin(e, b, rng.nextInt(50));
      if (b.incident >= 0) {
        if (--b.remaining <= 0) {
          if (!b.helpers.isEmpty()) Business.rate(b, -3);
          clear(e);
          b.incident = -1;
        } else {
          if ((b.incident == 1 || b.incident == 38 || b.incident == 39) && now() % 4 == 0) {
            int k = rng.nextInt(12);
            b.stock[k] = Math.max(0, b.stock[k] - 1);
          }
          if (b.incident == 15) run(p, "particle minecraft:splash ~ ~ ~ 3 0.2 3 0.1 90");
          if (b.incident == 44 || b.incident == 20)
            for (var v :
                e.getWorld()
                    .getOtherEntities(
                        e,
                        e.getBoundingBox().expand(14),
                        v -> v.getCommandTags().contains("event_" + e.getUuidAsString())))
              v.requestTeleport(
                  e.getX() + rng.nextInt(5) - 2,
                  e.getY() + rng.nextDouble(),
                  e.getZ() + rng.nextInt(5) - 2);
        }
      }
    }
    if (!b.helpers.contains(p.getUuidAsString())) return;
    if ((b.incident == 7 || b.incident == 46 || b.incident == 49)
        && e.getWorld()
            .getOtherEntities(
                e,
                e.getBoundingBox().expand(35),
                x -> x.isAlive() && x.getCommandTags().contains("event_" + e.getUuidAsString()))
            .isEmpty()) success(p, e, b, b.incident);
    if (b.incident >= 0)
      account(p).life.hud =
          new Quest(
              names[b.incident],
              hint(b),
              "Осталось " + b.remaining + " с",
              "Рейтинг " + b.rating / 20.0 + " ★",
              b.progress * 3 / need(b.incident),
              3);
  }

  static void solve(ServerPlayerEntity p, Entity e, Branch b) {
    int i = b.incident;
    if (i < 0) return;
    if (b.helpers.add(p.getUuidAsString())) {
      p.closeHandledScreen();
      say(p, "Ты помогаешь магазину • " + hint(b));
      return;
    }
    if (!clue(i).isEmpty()) {
      say(p, clue(i));
      p.closeHandledScreen();
      return;
    }
    if (!near(p, stationId(i))) {
      say(p, "Подойди • " + hint(b));
      p.closeHandledScreen();
      return;
    }
    if (stationId(i) != 3) {
      puzzle(p, e, b, i);
      return;
    }
    int target = 1 + rng.nextInt(8), other = 2 + rng.nextInt(10);
    var d = menu(p, names[i]);
    d.show(
        () -> {
          d.frame(false);
          d.set(
              13,
              Items.PAPER,
              net.minecraft.util.Formatting.GOLD,
              "Заявки • " + target + " + " + other + " = ?",
              null,
              "Выбери суммарное количество");
          int correct = (target + other) % 3;
          for (int k = 0; k < 3; k++) {
            int choice = k;
            d.set(
                20 + k,
                Items.EMERALD,
                net.minecraft.util.Formatting.GREEN,
                "" + (target + other + choice - correct),
                () -> {
                  p.closeHandledScreen();
                  if (i != b.incident) return;
                  if (choice != correct) {
                    b.remaining = Math.max(1, b.remaining - 10);
                    say(p, "Ошибка • минус 10 секунд");
                    return;
                  }
                  success(p, e, b, i);
                });
          }
        });
  }

  static String clue(int i) {
    return switch (i) {
      case 1, 5, 20, 30, 38, 39, 45, 48 -> "ПКМ по нарушителям";
      case 7, 46, 49 -> "Победи всех незваных гостей";
      case 11, 19, 28, 36, 41 -> "Найди объект • ПКМ";
      case 0, 3, 8, 21, 22, 29, 32, 44 -> "ПКМ по посетителям события";
      default -> "";
    };
  }

  static boolean interact(ServerPlayerEntity p, Entity v) {
    var center = site(p);
    if (center == null || !v.getCommandTags().contains("event_" + center.getUuidAsString()))
      return false;
    var b = branch(center);
    int i = b.incident;
    if (i < 0 || clue(i).isEmpty() || i == 7 || i == 46 || i == 49) return false;
    if (!v.isAlive()) return true;
    if (!b.helpers.contains(p.getUuidAsString())) {
      button(p, "Принять участие • /p5 market", "market");
      return true;
    }
    v.discard();
    success(p, center, b, i);
    return true;
  }

  static void success(ServerPlayerEntity p, Entity e, Branch b, int i) {
    if (i != b.incident || i < 0 || !b.helpers.contains(p.getUuidAsString())) return;
    if (++b.progress < need(i)) {
      say(p, hint(b));
      return;
    }
    clear(e);
    b.incident = -1;
    b.until = 0;
    Business.rate(b, 5);
    int prize = i == 37 ? 5000 : 500 + need(i) * 250;
    account(p).rub += prize;
    if (i == 0) award(p, 2);
    if (i == 8 || i == 40 || i == 42) Bazaar.give(p, rng.nextInt(10));
    if (i == 8) p.getInventory().offerOrDrop(new net.minecraft.item.ItemStack(Items.EMERALD, 3));
    if (i == 2 || i == 25) java.util.Arrays.fill(b.stock, 30);
    if (i == 22 || i == 14) Business.rate(b, 6);
    if (i == 23 || i == 9) b.staffLoss = 0;
    say(p, "Событие завершено • +" + prize + " ₽");
  }

  static void puzzle(ServerPlayerEntity p, Entity e, Branch b, int i) {
    var d = menu(p, names[i]);
    int correct = rng.nextInt(9);
    if (i == 6 || i == 10 || i == 31 || i == 47) {
      boolean[] switches = new boolean[9];
      switches[correct] = true;
      switches[(correct + 4) % 9] = true;
      d.show(
          () -> {
            d.frame(false);
            d.set(
                13,
                Items.REDSTONE,
                net.minecraft.util.Formatting.YELLOW,
                "Выключи красные узлы",
                null,
                "Нажатие переключает узел и соседа справа.");
            for (int j = 0; j < 9; j++) {
              int slot = j;
              d.set(
                  18 + j,
                  switches[j] ? Items.RED_CONCRETE : Items.GREEN_CONCRETE,
                  net.minecraft.util.Formatting.GOLD,
                  "Узел " + (j + 1),
                  () -> {
                    switches[slot] = !switches[slot];
                    switches[(slot + 1) % 9] = !switches[(slot + 1) % 9];
                    for (boolean on : switches)
                      if (on) {
                        d.view.run();
                        return;
                      }
                    p.closeHandledScreen();
                    success(p, e, b, i);
                  });
            }
          });
    } else {
      boolean goodsTask = i == 2 || i == 13 || i == 25 || i == 18 || i == 26 || i == 40 || i == 42;
      int target = rng.nextInt(12);
      d.show(
          () -> {
            d.frame(false);
            d.set(
                13,
                goodsTask ? items[target] : Items.BOOK,
                net.minecraft.util.Formatting.YELLOW,
                goodsTask ? "Найди • " + goods[target] : "Найди ошибку в ведомости",
                null,
                "Нажми подходящий значок.");
            for (int j = 0; j < 9; j++) {
              int slot = j;
              int id = (target + Math.floorMod(j - correct, 9)) % 12;
              d.set(
                  18 + j,
                  goodsTask ? items[id] : Items.PAPER,
                  net.minecraft.util.Formatting.YELLOW,
                  goodsTask
                      ? goods[id]
                      : "По базе " + (20 + j) + " • по факту " + (20 + j + (j == correct ? 1 : 0)),
                  () -> {
                    p.closeHandledScreen();
                    if (b.incident != i) return;
                    if (slot == correct) success(p, e, b, i);
                    else {
                      b.remaining = Math.max(1, b.remaining - 10);
                      say(p, "Ошибка • минус 10 секунд");
                    }
                  });
            }
          });
    }
  }
}
