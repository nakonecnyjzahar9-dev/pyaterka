package ru.p5;

import static net.minecraft.util.Formatting.*;
import static ru.p5.Shop.*;

import java.nio.file.*;
import java.util.*;
import net.minecraft.block.*;
import net.minecraft.entity.*;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.*;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import net.minecraft.world.*;

final class City {
  static int spacing = 1536, delay = 180, limit = 20;
  static final String[] brand = {"Пятёрочка", "Магнит"};
  static final String[] rare = {
    "",
    "Заброшенная Пятёрочка",
    "Подземная Пятёрочка",
    "Советская Пятёрочка",
    "Золотая Пятёрочка",
    "Пятёрочка • Ад",
    "Пятёрочка • Край"
  };
  static final String[] roles = {
    "Бабушка",
    "Гопник",
    "Курьер",
    "Жительница",
    "Дедушка",
    "Предприниматель",
    "Дворник",
    "Строитель",
    "Охранник",
    "Студент",
    "Врач",
    "Полицейский",
    "Продавец",
    "Турист",
    "Таксист",
    "Гость казино",
    "Сосед",
    "Управляющая",
    "Блогер",
    "Директор"
  };
  static final String[] sayings = {
    "Раньше батон по двадцать копеек был!|Где тут акции?|Кто последний за гречкой?|Я с шести утра"
        + " стою!|Купон до вчерашнего числа, всё равно пробейте.|Мне бы сметанки погуще.|Кот Васька"
        + " опять за кассой.|Третий подъезд на субботник вышел.|Сдачу мелочью, милок.|За кем я"
        + " занимала?",
    "Ты с какого района?|Есть мелочь?|Чего такой серьёзный?|Мы тут семечки потеряли.|Мяч на крышу"
        + " улетел.|Мой велик у гаража стоит.|Видал новую площадку?|У нас тут турнир по домино.|Кто"
        + " лавку покрасил?|Встретимся у киоска.",
    "Где этот подъезд?!|Ещё семнадцать заказов!|Опять домофон молчит.|У кого пицца?|Код от калитки"
        + " поменяли!|Я точно в Северном?|Суп надо везти ровно.|Термосумка тяжелее меня.|Заказ за"
        + " углом, а идти два часа.|Лестница теперь мой спортзал.",
    "Лифт опять сломался.|Когда отопление дадут?|За хлебом вышла, три тысячи потратила.|Соседи"
        + " сверлят с утра.|Соседка опять пироги печёт.|Подъезд пахнет краской.|Я ключи в магазине"
        + " забыла.|Кто сегодня за молоком?|Мусор уже вывезли?|На балконе вырос помидор.",
    "Партейку в шахматы?|А у нас во дворе сирень.|Рыба сегодня не клюёт.|Кто газету взял?|У меня"
        + " дача за речкой.|Раньше тут был пустырь.|Внучка научила платить картой.|Уступите место"
        + " чемпиону по шашкам.|Радио передавало дождь.|Пора чинить велосипед.",
    "Открываю третий филиал.|Где здесь банк?|Акции растут!|Пора платить аренду.|Поставщик опять"
        + " поднял цены.|Мой первый магазин был в гараже.|Наценка съела скидку.|Вложусь в новую"
        + " кассу.|Ищу толкового директора.|Деньги любят тишину.",
    "Кто намусорил?|Листья закончились, начался снег.|Моя метла быстрее автобуса.|Газон только"
        + " посадили!|Пакет на берёзе уже неделю.|Не ходите по мокрому!|Сначала двор, потом"
        + " чай.|Веники по акции видели?|Дети опять мелом рисовали.|Где мой оранжевый жилет?",
    "Ещё этаж и на обед.|Где прораб?|Этот дом за ночь построили.|Я же просил уровень!|Кирпича не"
        + " хватило на один этаж.|У кого рулетка?|Балкон по чертежу шире.|Этот подъезд сдаём"
        + " завтра.|Обед привезли?|На крыше отличный вид.",
    "Пакет покажите.|У нас всё спокойно.|Снова кто-то с арбузом.|Вход по одному.|Опять ложное"
        + " срабатывание.|Тут камера на кассу смотрит.|Кто уронил пирамиду банок?|Тележку оставьте"
        + " на месте.|Ночная смена длинная.|Служебный вход за углом.",
    "До стипендии неделя.|Лапша сегодня по акции?|На пару опоздал.|Где тут общежитие?|Сегодня зачёт"
        + " по экономике.|На проезд осталось ровно двадцать.|Нужна розетка для ноутбука.|Шпаргалку"
        + " в чеке забыл.|Никто конспекты не видел?|В общаге опять варят пельмени.",
    "Берегите здоровье.|Срок годности смотрели?|Сегодня дежурю.|Кто потерял бахилы?|Пейте побольше"
        + " воды.|Лестница полезнее лифта.|Кто последний в регистратуру?|Не ешьте зелёную"
        + " колбасу.|Сегодня приём с двух.|Смену сдал, иду за фруктами.",
    "Документы при себе?|Патруль на связи.|Переходите по зебре.|Здесь парковка запрещена.|Дежурный"
        + " слушает.|Найдена связка ключей.|Не перекрывайте дорогу.|Участок возле банка.|Просьба"
        + " сохранять порядок.|Кто видел пропавший кошелёк?",
    "Ценники меняем каждый день.|Галя, отмена!|У меня перерыв.|Подмените на кассе.|Мелочь"
        + " закончилась.|Где скотч для коробок?|Проверьте чек, пожалуйста.|Булочки только из"
        + " печи.|Кто ставит молоко к хлебу?|Ещё один возврат и домой.",
    "Красивый район!|Как пройти к парку?|Сфотографируйте меня.|Где купить сувенир?|Какой красивый"
        + " закат!|Хочу открыть все районы.|Я потерял карту.|Как называется эта площадь?|Мне до"
        + " вокзала далеко?|Пришлю вам открытку.",
    "Вам куда?|Счётчик уже включён.|Пробка до моста.|Жду у первого подъезда.|Багажник полный"
        + " арбузов.|Здесь остановка запрещена.|До Заречного по счётчику.|Дорогу у школы"
        + " перекопали.|Уже третий круг по району.|Ваш адрес на карте есть?",
    "Колесо сегодня крутил?|Где мой счастливый жетон?|Ухожу домой.|Красный ковёр красивый.|Послушаю"
        + " музыку у входа.|Крупье знает меня по имени.|Мой талисман — батон.|Здесь уютные"
        + " кресла.|Друзья уже в зале.|Время проверить ежедневный бонус.",
    "Дрель одолжишь?|Слышал новости?|Кота не видел?|Машину переставьте!|Собрание жильцов в"
        + " семь.|Привет соседям сверху!|Весь двор в самокатах.|Давай посадим сирень.|У нас на"
        + " этаже пропал коврик.|Идите в гости на пирог.",
    "Склад под контролем.|Поставка завтра.|Кому нужен выходной?|Отчёт ещё не готов.|Распределяю"
        + " товар по точкам.|На складе пять пачек риса.|Нам нужен второй грузчик.|Проверяю новый"
        + " график.|Кто подписал накладную?|Сегодня план выполнен.",
    "Всем привет, я в прямом эфире!|Ставлю пять звёзд.|Снимаю обзор района.|Подписчики выбрали"
        + " магазин.|Ставьте лайк за этот двор.|Обзор на самую длинную очередь.|Кто хочет попасть в"
        + " кадр?|Подскажите название ролика.|Микрофон опять сел.|Этот чек войдёт в историю.",
    "План выполнен?|Совещание через минуту.|Квартальная премия близко.|Обходим конкурентов.|Нужен"
        + " отчёт по продажам.|У конкурента открытие.|Запишите идею для рекламы.|Касса номер три"
        + " свободна.|Встречаемся в головном офисе.|Каждому филиалу по управляющему."
  };
  static final String[] contexts = {
    "Утром очередь короче.",
    "Доброе утро!",
    "Пора завтракать.",
    "Опять проспал автобус.",
    "Наконец рассвело.",
    "Какой сегодня день?",
    "Надо успеть до обеда.",
    "Дела сами себя не сделают.",
    "Уже темнеет.",
    "Скоро домой.",
    "Вечером здесь тихо.",
    "Закрываемся!",
    "Доброй ночи.",
    "Где фонари?",
    "Пора спать.",
    "Тише, дети спят."
  };

  static String shopName(Branch b) {
    return b.special > 0 && b.special < rare.length ? rare[b.special] : brand[b.brand];
  }

  static void pace(Entity e) {
    if (!(e instanceof VillagerEntity v)) return;
    var tags = v.getCommandTags();
    if (!tags.contains("p5")) return;
    double rate =
        tags.contains("patrol")
            ? .26
            : tags.contains("buyer") ? .16 : tags.contains("citizen") ? .19 : 0;
    if (rate == 0) return;
    var attr =
        v.getAttributeInstance(
            net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);
    if (attr != null && attr.getBaseValue() != rate) attr.setBaseValue(rate);
  }

  static class Life {
    String nick = "", bag = "", district = "", homeSpawn = "";
    int faction = -1, stage, region, turned, heat, vip, blackjack, dealer, stake, defended, shifts;
    long wheel = -1, lastRent = -1, nextAttack, lootDay = -1, spend, visits, discountUntil;
    Set<String> wins = new HashSet<>(), fans = new HashSet<>(), loot = new HashSet<>();
    boolean card, merged, loyalty;
    transient Quest hud;
  }

  static class Flat {
    String owner = "";
    boolean rented;
    int value, region, house, floor;
  }

  static void load() {
    try {
      var path = file.resolveSibling("pyaterka-city.properties");
      var prop = new Properties();
      if (Files.exists(path)) {
        try (var in = Files.newInputStream(path)) {
          prop.load(in);
        }
      } else Files.writeString(path, "spacing=1536\neventSeconds=180\nresidents=20\n");
      spacing = Math.clamp(Integer.parseInt(prop.getProperty("spacing", "1536")), 512, 8192);
      delay = Math.clamp(Integer.parseInt(prop.getProperty("eventSeconds", "180")), 10, 7200);
      limit = Math.clamp(Integer.parseInt(prop.getProperty("residents", "20")), 4, 60);
    } catch (Exception e) {
      System.err.println("pyaterka city config " + e);
    }
    Wars.reset();
  }

  static void award(ServerPlayerEntity p, int n) {
    var l = account(p).life;
    if (l.wins.add("a" + n)) run(p, "advancement grant @s only pyaterka:city" + n);
  }

  static void title(Entity e, String name, String skin) {
    e.setCustomName(Text.literal(name).styled(s -> s.withInsertion("pyaterka:" + skin)));
    e.setCustomNameVisible(true);
  }

  static void facade(ServerWorld w, BlockPos f, int r, int brand) {
    if (brand != 1) return;
    magnetFacade(f, r, (pos, block) -> w.setBlockState(pos, block.getDefaultState(), 2));
    for (var v :
        w.getEntitiesByClass(
            VillagerEntity.class,
            new Box(f).expand(r, 5, r),
            v -> v.getCommandTags().contains("p5"))) {
      v.addCommandTag("magnet");
      Staff.dress(v);
    }
  }

  static void magnetFacade(BlockPos f, int r, java.util.function.BiConsumer<BlockPos, Block> put) {
    for (int x = -r; x <= r; x++)
      for (int z = -r; z <= r; z++)
        if (Math.max(Math.abs(x), Math.abs(z)) == r) {
          put.accept(f.add(x, 5, z), Blocks.RED_CONCRETE);
          put.accept(f.add(x, 6, z), Blocks.WHITE_CONCRETE);
        }
    String[] rows = {"10001", "11011", "10101", "10001", "10001"};
    for (int j = 0; j < 5; j++)
      for (int i = 0; i < 5; i++)
        put.accept(
            f.add(i - 2, 7 - j, r),
            (rows[j].charAt(i) == '1' ? Blocks.SEA_LANTERN : Blocks.RED_CONCRETE));
  }

  static void guide(ServerPlayerEntity p, District d) {
    say(
        p,
        d.name
            + " • "
            + d.x
            + " "
            + (d.y + 1)
            + " "
            + d.z
            + " • "
            + (d.ready() ? "Район открыт" : "Строительство " + d.step * 2 + "%"));
    if (d.ready()) {
      button(p, "Автобус до площади", "bus");
      button(p, "Пустыри под магазины", "plots");
    }
  }

  static void go(ServerPlayerEntity p, BlockPos pos) {
    var w = server.getOverworld();
    if (!w.isAir(pos) || !w.isAir(pos.up()) || w.isAir(pos.down())) {
      say(p, "Проход занят.");
      return;
    }
    p.teleport(w, pos.getX() + .5, pos.getY(), pos.getZ() + .5, 180, 0);
  }

  static Desk menu(ServerPlayerEntity p, String name) {
    var e = site(p);
    p.openHandledScreen(
        new SimpleNamedScreenHandlerFactory(
            (id, inv, u) -> new Desk(id, p, null, e, Staff.Role.CITY), Text.literal(name)));
    return (Desk) p.currentScreenHandler;
  }

  static void transact(
      Desk d, int slot, Item icon, String name, long cost, Runnable action, String... lore) {
    d.set(
        slot,
        icon,
        GOLD,
        name,
        () ->
            d.confirm(
                icon,
                name,
                () -> {
                  if (d.a.rub < cost) {
                    d.result(false, "Нужно " + cost + " ₽");
                    return;
                  }
                  d.user.closeHandledScreen();
                  d.a.rub -= cost;
                  d.a.life.spend += cost;
                  action.run();
                  save();
                },
                "Списать " + cost + " ₽?"),
        lore);
  }

  static boolean command(ServerPlayerEntity p, String[] words, int arg) {
    String c = words[0];
    var a = account(p);
    var l = a.life;
    if (c.equals("rare")) {
      Bazaar.locate(p);
      return true;
    }
    if (p.getWorld() != server.getOverworld() || data.towns.isEmpty()) return false;
    var d = District.nearest(p.getBlockPos());
    var e = site(p);
    if (e != null && branch(e).special == 1 && Set.of("market", "raid", "event").contains(c)) {
      say(p, "Этот магазин заброшен. Бочки можно открыть правой кнопкой.");
      return true;
    }
    switch (c) {
      case "city" -> guide(p, d);
      case "duo" -> {
        if (words.length == 1) Partners.choose(p, 0);
        else Partners.invite(p, server.getPlayerManager().getPlayer(words[1]));
      }
      case "join" -> Partners.review(p);
      case "cancel" -> {
        Partners.offers
            .values()
            .removeIf(o -> o.founder().equals(p.getUuid()) || o.guest().equals(p.getUuid()));
        say(p, "Приглашения отменены.");
      }
      case "plots" -> Plots.open(p, d);
      case "bus" -> {
        if (d.ready() && l.heat < 3 && !Wars.inRaid(p)) go(p, d.at(0, 1, 13));
        else say(p, "Автобус временно недоступен.");
      }
      case "homes" -> Estate.list(p);
      case "story" -> Wars.story(p);
      case "top" -> Business.top(p);
      case "market" -> Business.menu(p, e);
      case "raid" -> Wars.start(p, e, false);
      case "event" -> {
        if (p.hasPermissionLevel(2) && e != null && arg >= 1 && arg <= 50)
          Incidents.begin(e, branch(e), arg - 1);
        else say(p, "Оператор в магазине • /p5 event 1–50");
      }
      case "chapter" -> {
        if (p.hasPermissionLevel(2) && arg >= 0 && arg <= 15) {
          l.stage = arg;
          l.region = d.index;
          if (l.faction < 0) l.faction = 0;
          Wars.story(p);
        }
      }
      default -> {
        return false;
      }
    }
    return true;
  }

  static boolean click(ServerPlayerEntity p, Entity e) {
    var tags = e.getCommandTags();
    if (Extra.deal(p, e)) return true;
    if (tags.contains("rare_shop")) {
      Bazaar.rare(p, e);
      return true;
    }
    if (!tags.contains("town")) return false;
    if (p.squaredDistanceTo(e) > 36) return true;
    var d = District.nearest(e.getBlockPos());
    if (tags.contains("casino") || tags.contains("vip")) Casino.open(p, tags.contains("vip"));
    else if (tags.contains("fine")) Wars.fine(p);
    else if (tags.contains("director")) Wars.director(p);
    else if (tags.contains("dealer")) Bazaar.open(p);
    else if (tags.contains("teller")) Estate.bank(p);
    else if (tags.contains("citizen")) say(p, line(e));
    else if (tags.contains("talk")) say(p, "За стойкой можно крутить колесо раз в день.");
    else for (int i = 0; i < 9; i++) if (tags.contains("home" + i)) Estate.purchase(p, d, i);
    return true;
  }

  static int role(Entity v) {
    for (int i = 0; i < 20; i++) if (v.getCommandTags().contains("role" + i)) return i;
    return 0;
  }

  static String line(Entity e) {
    int i = role(e);
    if (e.getWorld().isRaining()) return roles[i] + " • Опять дождь, где мой зонт?";
    var lines = sayings[i].split("\\|");
    int time = (int) (server.getOverworld().getTimeOfDay() % 24000);
    return roles[i]
        + " • "
        + lines[rng.nextInt(lines.length)]
        + " "
        + contexts[(time < 5000 ? 0 : time < 11000 ? 4 : time < 14000 ? 8 : 12) + rng.nextInt(4)];
  }

  static String skin(int i) {
    return switch (i) {
      case 0 -> "granny";
      case 11, 8 -> "guard";
      case 1 -> "dealer";
      case 19 -> "chief";
      default -> "buyer" + i % 4;
    };
  }

  static void street(District d) {
    var w = server.getOverworld();
    d.world = w;
    Extra.street(d, w);
    var list =
        w.getEntitiesByClass(
            VillagerEntity.class,
            new Box(d.at(0, 1, 0)).expand(105, 12, 105),
            e -> e.getCommandTags().contains("citizen"));
    int time = (int) (w.getTimeOfDay() % 24000);
    for (int i = 0; i < limit; i++) {
      int id = i;
      if (d.residents.contains(i)) continue;
      int u = (i % 5 - 2) * 36, v = (i / 5 % 4 - 2) * 36 + 13;
      if (!w.isChunkLoaded(d.at(u, 1, v))) continue;
      var actor = d.npc(u, 1, v, roles[i % 20], "citizen", skin(i % 20));
      d.residents.add(id);
      actor.addCommandTag("resident" + i);
      actor.addCommandTag("role" + i % 20);
      pace(actor);
      actor.setAiDisabled(false);
    }
    for (var v : list) {
      int i = role(v);
      if ((now() + v.getId()) % 12 == 0) title(v, line(v), skin(i));
      else if ((now() + v.getId()) % 12 == 4) title(v, roles[i], skin(i));
      var near = w.getClosestPlayer(v, 14);
      if (i == 11 && near instanceof ServerPlayerEntity q && account(q).life.heat > 1) {
        v.getNavigation().startMovingTo(q, 1.05);
        continue;
      }
      if ((now() + v.getId()) % 4 != 0) continue;
      int period = (int) ((now() / 40 + i) % 5);
      int a = i % 8;
      BlockPos dest =
          time > 13500 && time < 23000
              ? d.at(d.hx(a), 1, d.hz(a) + 5)
              : switch (period) {
                case 0 -> d.at((i % 2 == 0 ? 36 : -36), 1, -30);
                case 1 -> d.at(0, 1, 3);
                case 2 -> d.at(d.hx(a) + 12, 1, d.hz(a) + 9);
                case 3 -> d.at((i % 2 == 0 ? 36 : -36), 1, 6);
                default -> d.at((i % 5 - 2) * 36, 1, -22);
              };
      if (near instanceof ServerPlayerEntity q && Wars.inRaid(q)) dest = d.at(0, 1, 50);
      if (!w.isChunkLoaded(dest)) continue;
      if (v.squaredDistanceTo(dest.toCenterPos()) > 36 * 36)
        dest = BlockPos.ofFloored(v.getPos().lerp(dest.toCenterPos(), .25));
      v.getNavigation().startMovingTo(dest.getX() + .5, d.y + 1, dest.getZ() + .5, 1.0);
    }
  }

  static void tick() {
    if (data.towns.isEmpty()) return;
    Set<District> touched = new HashSet<>();
    for (var p : server.getPlayerManager().getPlayerList()) {
      var a = account(p);
      var l = a.life;
      l.nick = p.getName().getString();
      l.hud = null;
      if (!p.isAlive() || p.isSpectator()) continue;
      if (p.getWorld() != server.getOverworld()) {
        if ((p.getWorld().getRegistryKey() == World.NETHER
                || p.getWorld().getRegistryKey() == World.END)
            && now() % 30 == 0
            && !data.exotic.containsKey(
                p.getWorld().getRegistryKey() == World.NETHER ? "nether" : "end")) Bazaar.locate(p);
        continue;
      }
      var d = District.nearest(p.getBlockPos());
      if (d.ready() && d.distance(p.getBlockPos()) < 92 && Math.abs(p.getY() - d.y) < 75) {
        if (!l.district.equals(d.name)) {
          l.district = d.name;
          run(p, "title @s title {\"text\":\"" + d.name + "\",\"color\":\"yellow\"}");
          award(p, 0);
        }
        if (touched.add(d)) {
          street(d);
          Business.rival(d);
        }
      } else l.district = "";
      if (a.rub >= 1000000) award(p, 9);
      if (a.rub >= 10000000) award(p, 13);
      Estate.rent(p);
      Wars.tick(p);
      if (l.heat > 0 && now() % 5 == 0)
        p.sendMessage(Text.literal("§cРозыск " + "★".repeat(l.heat)), true);
    }
    Wars.raids();
  }
}
