package ru.p5;

import static net.minecraft.server.command.CommandManager.*;

import com.google.gson.Gson;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.event.player.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.block.*;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.*;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.server.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.*;

public class Shop implements ModInitializer {
  static final Random rng = new Random();
  static final RegistryKey<World> BACK =
      RegistryKey.of(RegistryKeys.WORLD, Identifier.of("pyaterka", "backrooms"));

  static class Account {
    City.Life life = new City.Life();
    long rub = 350, cash, deposit, loan, lastDay = -1, night = -1, help = -1;
    int points, xp, job = -1, count, time, event, stress, bonus;
    boolean card, black, visited;
    int helped;
    long queueUntil;
    String queueSite = "", personal = "";
    List<String> outlets = new ArrayList<>();
    int completedOrders, networkOrders;
    transient Quest orderPanel;
    String site = "";
    int slot = -1, rx, ry, rz;
    String mode = "survival";
    transient boolean panel;
    Work.State puzzle;
    transient long search = -9999;
  }

  static class Data {
    Map<String, Wars.Raid> raids = new HashMap<>();
    List<District> towns = new ArrayList<>();
    Map<String, City.Flat> flats = new HashMap<>();
    Map<String, String> exotic = new HashMap<>();
    int rate = 5000, pressure, serial;
    long day = -1;
    Map<String, Account> users = new HashMap<>();
    Map<Integer, Maze.Run> runs = new HashMap<>();
    Map<String, Branch> stores = new HashMap<>();
  }

  static class Branch {
    int brand,
        special,
        region = -1,
        rating = 60,
        visitors,
        price = 100,
        incident = -1,
        remaining,
        progress,
        staffLoss;
    long campaign, closed, costsPaid, nextRaid, launched;
    long[] history = new long[60], stamp = new long[60];
    boolean first = true;
    int[] stock = new int[goods.length];
    long day = -1, until, next;
    int event;
    String owner = "", partner = "";
    long partnerIncome;
    boolean odd;
    transient long ordersAt = -1;
    long income, updated, tradeAt;
    int radius, team, x, y, z, number;
    Orders.Order[] orders = new Orders.Order[2];
    int[] cooldown = new int[2];
    long earned, contractsPaid;
    boolean crowd;
    Set<String> helpers = new HashSet<>();
  }

  static Data data;
  static Path file;
  static MinecraftServer server;
  static final Gson gson = new Gson();

  static Account account(ServerPlayerEntity p) {
    return data.users.computeIfAbsent(p.getUuidAsString(), k -> new Account());
  }

  static void save() {
    if (data == null) return;
    try {
      Path tmp = file.resolveSibling("pyaterka.tmp");
      Files.writeString(tmp, gson.toJson(data));
      Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    } catch (Exception e) {
      e.printStackTrace();
    }
  }

  static void say(ServerPlayerEntity p, String s) {
    p.sendMessage(Text.literal("§a⑤ §r" + s), false);
  }

  static void button(ServerPlayerEntity p, String label, String cmd) {
    p.sendMessage(
        Text.literal("§e▸ " + label)
            .styled(
                st ->
                    st.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/p5 " + cmd))),
        false);
  }

  static void run(ServerPlayerEntity p, String cmd) {
    server
        .getCommandManager()
        .executeWithPrefix(p.getCommandSource().withLevel(2).withSilent(), cmd);
  }

  static void give(ServerPlayerEntity p, Item item, String name) {
    ItemStack stack = new ItemStack(item);
    stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name));
    if (item == Items.PAPER) Products.mark(stack, Products.BANK);
    if (item == Items.BLACK_DYE) Products.mark(stack, Products.BLACK);
    if (item == Items.DIAMOND) Products.mark(stack, Products.DIAMOND);
    p.getInventory().offerOrDrop(stack);
  }

  static Entity site(ServerPlayerEntity p) {
    if (p.getWorld().getRegistryKey() != World.OVERWORLD) return null;
    for (Entity e :
        p.getWorld()
            .getOtherEntities(
                p, p.getBoundingBox().expand(14, 8, 14), e -> e.getCommandTags().contains("p5"))) {
      int r =
          e.getCommandTags().contains("center12")
              ? 12
              : e.getCommandTags().contains("center9")
                  ? 9
                  : e.getCommandTags().contains("center7") ? 7 : 0;
      if (r > 0
          && Math.abs(e.getX() - p.getX()) <= r + .5
          && Math.abs(e.getZ() - p.getZ()) <= r + .5
          && p.getY() >= e.getY() - .5
          && p.getY() < e.getY() + 6) return e;
    }
    return null;
  }

  static long day() {
    return server.getOverworld().getTimeOfDay() / 24000;
  }

  static long now() {
    return server.getOverworld().getTime() / 20;
  }

  static Branch branch(Entity e) {
    Branch b = data.stores.computeIfAbsent(e.getUuidAsString(), k -> new Branch());
    if (b.day != day()) {
      b.day = day();
      Arrays.fill(b.stock, 20);
    }
    if (b.first) {
      b.next = now() + City.delay + rng.nextInt(City.delay * 4 / 3);
      b.first = false;
      b.until = 0;
    }
    return b;
  }

  static String[] events = {
    "Пенсионный день • бабушки заняли все кассы",
    "Сбой сети • только наличные",
    "Проверка из Москвы • двойная оплата заданий",
    "Распродажа • скидка 50%",
    "Инвентаризация • кассы закрыты"
  };

  static int event(Branch b) {
    return b.incident >= 0 ? Incidents.effect(b) : now() < b.until ? b.event : -1;
  }

  static int station(Block b) {
    if (b == Blocks.GREEN_CONCRETE) return 1;
    if (b == Blocks.LIGHT_BLUE_CONCRETE) return 2;
    if (b == Blocks.RED_CONCRETE || b == Blocks.DAYLIGHT_DETECTOR) return 3;
    if (b == Blocks.BLUE_GLAZED_TERRACOTTA || b == Blocks.LECTERN) return 4;
    if (b == Blocks.BARREL) return 5;
    if (b == Blocks.YELLOW_CONCRETE) return 6;
    if (b == Blocks.MELON
        || b == Blocks.HAY_BLOCK
        || b == Blocks.BOOKSHELF
        || b == Blocks.PUMPKIN
        || b == Blocks.DRIED_KELP_BLOCK
        || b == Blocks.HONEYCOMB_BLOCK) return 7;
    if (b == Blocks.PEARLESCENT_FROGLIGHT) return 8;
    return 0;
  }

  static boolean near(ServerPlayerEntity p, int id) {
    for (BlockPos pos : BlockPos.iterateOutwards(p.getBlockPos(), 4, 3, 4))
      if (pos.isWithinDistance(p.getPos(), 4.5)
          && station(p.getWorld().getBlockState(pos).getBlock()) == id) return true;
    return false;
  }

  public void onInitialize() {
    PayloadTypeRegistry.playS2C().register(Quest.ID, Quest.CODEC);
    ServerEntityEvents.ENTITY_LOAD.register((e, w) -> Staff.dress(e));
    ServerLifecycleEvents.SERVER_STARTING.register(
        s -> {
          server = s;
          file = s.getSavePath(WorldSavePath.ROOT).resolve("pyaterka.json");
          try {
            data =
                Files.exists(file) ? gson.fromJson(Files.readString(file), Data.class) : new Data();
            Partners.offers.clear();
            Network.migrate();
            City.load();
          } catch (Exception ex) {
            throw new IllegalStateException(ex);
          }
        });
    ServerLifecycleEvents.SERVER_STOPPING.register(
        s -> {
          save();
          // Flush outstanding Overworld chunk writes before the server drops player tickets.
          // Rapid changes of position during district generation can leave unload tasks pending.
          var world = s.getOverworld();
          if (world != null && !world.isSavingDisabled() && data != null && !data.towns.isEmpty()) {
            world.getChunkManager().save(true);
          }
        });
    ServerTickEvents.END_SERVER_TICK.register(
        s -> {
          if (s.getTicks() % 3 == 0) District.generate();
          if (s.getTicks() % 20 == 0) {
            tick();
            for (var player : s.getPlayerManager().getPlayerList()) Quest.sync(player);
          }
        });
    CommandRegistrationCallback.EVENT.register(
        (d, r, t) ->
            d.register(
                literal("p5")
                    .executes(c -> handle(c.getSource().getPlayerOrThrow(), "menu"))
                    .then(
                        literal("xp")
                            .requires(source -> source.hasPermissionLevel(2))
                            .then(
                                argument("player", EntityArgumentType.player())
                                    .then(
                                        argument("amount", IntegerArgumentType.integer(1))
                                            .executes(
                                                c -> {
                                                  var player =
                                                      EntityArgumentType.getPlayer(c, "player");
                                                  int add =
                                                      IntegerArgumentType.getInteger(c, "amount");
                                                  var a = account(player);
                                                  if ((long) a.xp + add > Integer.MAX_VALUE) {
                                                    c.getSource()
                                                        .sendError(
                                                            Text.literal("Слишком много опыта."));
                                                    return 0;
                                                  }
                                                  a.xp += add;
                                                  save();
                                                  say(
                                                      player,
                                                      "Опыт работы +" + add + " • всего " + a.xp);
                                                  c.getSource()
                                                      .sendFeedback(
                                                          () ->
                                                              Text.literal(
                                                                  "Опыт работы • "
                                                                      + player.getName().getString()
                                                                      + " +"
                                                                      + add
                                                                      + " • всего "
                                                                      + a.xp),
                                                          true);
                                                  return 1;
                                                }))))
                    .then(
                        argument("action", StringArgumentType.greedyString())
                            .executes(
                                c ->
                                    handle(
                                        c.getSource().getPlayerOrThrow(),
                                        StringArgumentType.getString(c, "action"))))));
    UseEntityCallback.EVENT.register(
        (player, w, hand, e, hit) -> {
          if (!(player instanceof ServerPlayerEntity p)
              || !e.getCommandTags().contains("p5")
              || p.isSpectator()) return ActionResult.PASS;
          if (hand != Hand.MAIN_HAND) return ActionResult.SUCCESS;
          if (Incidents.interact(p, e) || City.click(p, e) || Wars.persuade(p, e))
            return ActionResult.SUCCESS;
          if (e.getCommandTags().contains("buyer") && site(p) != null) {
            Business.customer(p, e);
            return ActionResult.SUCCESS;
          }
          if (e.getCommandTags().contains("p5_manager")) {
            handle(p, "network");
            return ActionResult.SUCCESS;
          }
          if (Staff.interact(p, e)) return ActionResult.SUCCESS;
          if (e.getCommandTags().contains("granny")) handle(p, "help");
          else if (e.getCommandTags().contains("buyer")) handle(p, "queue");
          else if (e.getCommandTags().contains("staff"))
            say(p, "По поводу работы обратись к Марине у кафедры.");
          else return ActionResult.PASS;
          return ActionResult.SUCCESS;
        });
    UseItemCallback.EVENT.register(
        (player, w, hand) -> {
          var stack = player.getStackInHand(hand);
          if (player instanceof ServerPlayerEntity p && !p.isSpectator() && Bazaar.use(p, stack))
            return TypedActionResult.success(stack);
          return TypedActionResult.pass(stack);
        });
    UseBlockCallback.EVENT.register(
        (player, w, hand, hit) -> {
          if (!(player instanceof ServerPlayerEntity p)
              || p.isSpectator()
              || hand != Hand.MAIN_HAND) return ActionResult.PASS;
          if (w.getRegistryKey() == BACK) return Maze.click(p, hit.getBlockPos());
          if (Transit.click(p, hit.getBlockPos()) || Wars.cabinet(p, hit.getBlockPos()))
            return ActionResult.SUCCESS;
          int id = station(w.getBlockState(hit.getBlockPos()).getBlock());
          if (id == 0 || site(p) == null || branch(site(p)).special == 1 || p.isSneaking())
            return ActionResult.PASS;
          Account a = account(p);
          if (a.job >= 0 && target(a) == id && a.site.equals(site(p).getUuidAsString()))
            Work.open(p, site(p), hit.getBlockPos());
          else
            handle(
                p,
                switch (id) {
                  case 1, 2 -> "bank";
                  case 3, 6, 7 -> "goods";
                  case 4 -> "jobs";
                  case 5 -> Network.owned(p, branch(site(p))) ? "orders" : "menu";
                  default -> "menu";
                });
          return ActionResult.SUCCESS;
        });
  }

  static final String[] goods = {
    "Домик в биоме • молоко",
    "Батон",
    "Курица гриль",
    "Печёная картошка",
    "Фермерское яблоко",
    "Торт",
    "Красная цена • печенье",
    "Стейк",
    "Морковь золотая",
    "Грибная лапша",
    "Квас • мёд",
    "Арбуз"
  };
  static final Item[] items = {
    Items.MILK_BUCKET,
    Items.BREAD,
    Items.COOKED_CHICKEN,
    Items.BAKED_POTATO,
    Items.APPLE,
    Items.CAKE,
    Items.COOKIE,
    Items.COOKED_BEEF,
    Items.GOLDEN_CARROT,
    Items.MUSHROOM_STEW,
    Items.HONEY_BOTTLE,
    Items.MELON_SLICE
  };
  static final int[] costs = {90, 38, 195, 35, 48, 350, 18, 240, 390, 69, 105, 24};

  static int cost(Branch b, Account a, int i) {
    return Math.max(
        1,
        Business.price(b, a, i)
            * (a.black ? 50 : 100)
            * (event(b) == 3 ? 50 : day() % goods.length == i ? 70 : 100)
            / 10000);
  }

  static int handle(ServerPlayerEntity p, String line) {
    if (p.isSpectator() || !p.isAlive()) return 0;
    String[] words = line.trim().split(" +");
    if (words.length == 0) return 0;
    String cmd = words[0];
    Account a = account(p);
    int i = -1;
    try {
      if (words.length > 1) i = Integer.parseInt(words[1]);
    } catch (Exception ignored) {
    }
    if (p.getWorld().getRegistryKey() == BACK) {
      Maze.status(p, a);
      return 1;
    }
    if (City.command(p, words, i)) return 1;
    if (cmd.equals("night")
        && p.hasPermissionLevel(2)
        && p.getWorld().getRegistryKey() == World.OVERWORLD) {
      Maze.enter(List.of(p));
      return 1;
    }
    if ((cmd.equals("find") || cmd.equals("hyper"))
        && p.getWorld().getRegistryKey() == World.OVERWORLD) {
      if (now() - a.search < 20 && a.search > 0) {
        say(p, "Поиск доступен раз в 20 секунд.");
        return 0;
      }
      a.search = now();
      runLocate(p, cmd.equals("find") ? "market" : "hyper");
      return 1;
    }
    if (cmd.equals("xp")) {
      say(p, "Опыт работы: " + a.xp + ". Выдавать опыт может только оператор.");
      return 0;
    }
    Entity e = site(p);
    if (e != null && branch(e).special == 1) e = null;
    if (cmd.equals("network") || cmd.equals("orders")) {
      if (cmd.equals("orders") && (e == null || !Network.owned(p, branch(e)))) {
        say(p, "Доска заказов доступна в своём построенном магазине.");
        return 0;
      }
      Franchise.open(p, e);
      if (p.currentScreenHandler instanceof Desk desk) {
        var menu = new ChainMenu(desk);
        if (cmd.equals("orders")) menu.board();
        else menu.list(0);
      }
      return 1;
    }
    if (cmd.equals("owner") || cmd.equals("build")) {
      Franchise.open(p, e);
      return 1;
    }
    if (cmd.equals("work")) {
      if (a.job < 0) say(p, "Сначала устройся на работу у Марины.");
      else if (e == null || !a.site.equals(e.getUuidAsString())) say(p, "Вернись в свой магазин.");
      else Work.nearby(p, e);
      return 1;
    }
    if (e == null && (cmd.equals("sell") || cmd.equals("resources"))) {
      say(p, "Для продажи подойди к зелёному банкомату или к Олегу в гипермаркете.");
      return 0;
    }
    if (cmd.equals("menu") || e == null) {
      if (p.getWorld() == server.getOverworld()) {
        Dashboard.open(p, e, 0);
        return 1;
      }
      say(
          p,
          "§l"
              + (e == null ? "МОЙ РАЙОН" : City.shopName(branch(e)).toUpperCase(Locale.ROOT))
              + " §r• "
              + a.rub
              + " ₽ на счёте • "
              + a.cash
              + " ₽ наличными • "
              + a.points
              + " баллов • "
              + a.xp
              + " опыта");
      return 1;
    }
    Branch b = branch(e);
    boolean big = e.getCommandTags().contains("center12");
    boolean bank = big && Franchise.has(b, Franchise.BANKER) && near(p, 2), atm = near(p, 1);
    if (cmd.equals("queue")) {
      say(p, "Я за той женщиной, которая отошла за молоком. А что?");
      return 1;
    }
    if (cmd.equals("help")) {
      if (!atm || a.help == day()) say(p, "Помочь можно у банкомата раз в день.");
      else {
        a.help = day();
        if (++a.helped == 10) run(p, "advancement grant @s only pyaterka:help");
        a.cash += 100;
        if (a.xp < Integer.MAX_VALUE) a.xp++;
        say(p, "Спасибо, внучек! Вот тебе 100 ₽ на булочку.");
      }
      return 1;
    }
    if (cmd.equals("jobs") || cmd.equals("job") || cmd.equals("quit")) {
      if (cmd.equals("quit")) {
        if (a.job >= 0 && a.life.shifts == 0) City.award(p, 5);
        endShift(p, a);
        say(p, "Смена прервана.");
        return 1;
      }
      if (a.job >= 0) {
        task(p, a);
        button(p, "Уйти без зарплаты", "quit");
        return 1;
      }
      if (cmd.equals("job") && startShift(p, e, i)) return 1;
      say(p, "Смена 10 минут • минимум 3 задания. Нажимай ПКМ по указанным блокам.");
      for (int j = 0; j < jobs.length; j++)
        if (j != 6 || big)
          button(p, jobs[j] + " • " + pay[j] + " ₽ • нужно опыта " + levels[j], "job " + j);
      return 1;
    }
    if (cmd.equals("claim") || cmd.equals("collect")) {
      if (b.owner.isEmpty()) {
        if (cmd.equals("claim") && a.xp >= Franchise.XP && a.rub >= Franchise.COST) {
          a.rub -= Franchise.COST;
          b.owner = p.getUuidAsString();
          run(p, "advancement grant @s only pyaterka:owner");
          say(p, "Франшиза открыта!");
        } else button(p, "Купить филиал • 50 000 ₽ и 40 опыта", "claim");
      } else if (Partners.member(p, b)) {
        if (cmd.equals("collect")) {
          Franchise.collect(p, b);
        }
        button(p, "Забрать долю с продаж • " + Partners.balance(p, b) + " ₽", "collect");
      } else say(p, "У филиала уже есть владелец.");
      return 1;
    }
    if (cmd.equals("goods")) {
      say(p, "Оплата у красной или жёлтой кассы. Баллы списываются автоматически.");
      for (int j = 0; j < goods.length; j++)
        button(
            p,
            (b.brand == 1 && j == 6 ? "Магнит • пряник" : goods[j])
                + " • "
                + cost(b, a, j)
                + " ₽ • "
                + b.stock[j]
                + " шт.",
            "buy " + j);
      return 1;
    }
    if (cmd.equals("buy") && i >= 0 && i < goods.length) {
      if (!near(p, 3) && !near(p, 6)) {
        say(p, "Подойди к кассе.");
        return 0;
      }
      if (!near(p, 6)) {
        if (!Franchise.has(b, Franchise.CASHIER)) {
          say(p, "Кассир ещё не нанят. Работает жёлтая касса.");
          return 0;
        }
        if (!e.getUuidAsString().equals(a.queueSite) || a.queueUntil + 60 < now()) {
          a.queueSite = e.getUuidAsString();
          a.queueUntil = now() + (event(b) == 0 ? 45 : 12);
        }
        if (now() < a.queueUntil) {
          say(
              p,
              "Очередь • ещё "
                  + (a.queueUntil - now())
                  + " с. Повтори покупку позже или иди к жёлтой кассе.");
          return 0;
        }
      }
      if (Business.closed(b) || event(b) == 4 || b.stock[i] <= 0) {
        say(p, "Продажа сейчас недоступна.");
        return 0;
      }
      int price = cost(b, a, i), discount = Math.min(price / 2, a.points);
      price -= discount;
      if (a.card && event(b) != 1 && a.rub >= price) a.rub -= price;
      else if (a.cash >= price) a.cash -= price;
      else {
        say(p, "Нужны наличные или карта с деньгами. Банкомат — зелёный блок.");
        return 0;
      }
      b.stock[i]--;
      a.points += price / 10 - discount;
      Network.sale(b, price);
      Market.sellFood(p, i);
      a.life.visits++;
      Business.rate(b, 1);
      say(
          p,
          "Чек • "
              + (b.brand == 1 && i == 6 ? "Магнит • пряник" : goods[i])
              + " • "
              + price
              + " ₽. Пакет нужен?");
      return 1;
    }
    if (!bank && !atm) {
      say(p, "Банкомат — зелёный блок. Отделение банка — голубая стойка гипермаркета.");
      return 0;
    }
    if (cmd.equals("sell")
        && words.length > 1
        && !(words.length == 2 && words[1].equals("diamond"))) return Resources.command(p, words);
    Bank.Action op =
        switch (cmd) {
          case "card" -> a.card ? Bank.Action.REISSUE : Bank.Action.OPEN;
          case "sell" -> Bank.Action.SELL;
          case "diamond" -> Bank.Action.BUY;
          case "lend" -> Bank.Action.LOAN;
          case "repay" -> Bank.Action.REPAY;
          case "deposit" -> Bank.Action.DEPOSIT;
          case "withdraw" -> Bank.Action.WITHDRAW;
          case "cash" -> Bank.Action.CASH;
          case "in" -> Bank.Action.IN;
          case "send" -> Bank.Action.SEND;
          default -> null;
        };
    if (op != null) {
      ServerPlayerEntity to =
          cmd.equals("send") && words.length == 3
              ? server.getPlayerManager().getPlayer(words[2])
              : null;
      say(p, Bank.apply(p, op, to, i, bank).message());
    }
    say(
        p,
        "§bZ-БАНК §r• счёт "
            + a.rub
            + " ₽ • наличные "
            + a.cash
            + " ₽ • "
            + (a.card ? "карта активна" : "карта не открыта"));
    for (var r : Resources.values()) {
      button(p, r.label + " • продать 1 за " + r.price + " ₽", "sell " + r.key);
    }
    say(p, "Партия: /p5 sell iron 8 • iron, gold, emerald • число или all");
    button(p, "Снять 100 ₽", "cash");
    button(p, "Внести 100 ₽", "in");
    if (a.card) say(p, "Перевод — /p5 send сумма ник");
    if (bank) {
      button(p, a.card ? "Перевыпустить карту за 50 ₽" : "Открыть карту", "card");
      button(p, "Продать 1 алмаз за " + data.rate + " ₽", "sell");
      button(p, "Купить алмаз за " + (data.rate + 250) + " ₽", "diamond");
      button(p, "Вложить 1000 ₽ под 1% за игровой день", "deposit");
      button(p, "Забрать вклад " + a.deposit + " ₽", "withdraw");
      if (a.loan == 0) button(p, "Кредит 2000 ₽ • вернуть 2200 ₽", "lend");
      else button(p, "Вернуть долг 2200 ₽", "repay");
    } else say(p, "Обмен и открытие карты доступны в отделении Z-Банка.");
    return 1;
  }

  static void runLocate(ServerPlayerEntity p, String type) {
    if (!server.getSaveProperties().getGeneratorOptions().shouldGenerateStructures()) {
      say(p, "Генерация построек отключена.");
      return;
    }
    Entity current = site(p);
    BlockPos pos =
        current != null && current.getCommandTags().contains("center12") == type.equals("hyper")
            ? current.getBlockPos()
            : null;
    if (pos == null) {
      pos =
          server
              .getOverworld()
              .locateStructure(
                  net.minecraft.registry.tag.TagKey.of(
                      RegistryKeys.STRUCTURE, Identifier.of("pyaterka", type)),
                  p.getBlockPos(),
                  6,
                  false);
      if (pos != null) {
        var world = server.getOverworld();
        var key =
            world
                .getRegistryManager()
                .get(RegistryKeys.STRUCTURE)
                .get(Identifier.of("pyaterka", type));
        var start =
            world
                .getChunk(
                    pos.getX() >> 4,
                    pos.getZ() >> 4,
                    net.minecraft.world.chunk.ChunkStatus.STRUCTURE_STARTS)
                .getStructureStart(key);
        if (start != null && start.hasChildren())
          pos = start.getChildren().getFirst().getBoundingBox().getCenter();
      }
    }
    if (pos == null) say(p, "Поблизости ничего не найдено. Попробуй в новых чанках.");
    else
      say(
          p,
          (type.equals("hyper") ? "Гипермаркет" : "Магазин")
              + " • X "
              + pos.getX()
              + " • Z "
              + pos.getZ());
  }

  static String[] jobs = {
    "Уборщик",
    "Грузчик",
    "Кассир",
    "Сборщик",
    "Охранник",
    "Администратор",
    "Сотрудник банка",
    "Директор"
  };
  static int[] pay = {600, 900, 1200, 1300, 1500, 2500, 3000, 5000},
      levels = {0, 0, 0, 0, 0, 6, 8, 20};
  static String[] points = {
    "",
    "зелёный банкомат",
    "голубая стойка банка",
    "красная касса",
    "кафедра администратора",
    "бочка у банкомата",
    "жёлтая касса самообслуживания",
    "любой товар на стеллаже",
    "светящийся блок в центре пола"
  };
  static String[][] tasks = {
    {"Сотри следы крестом", "Смой рассол по горизонтали", "Вымой плитку по вертикали"},
    {"Разложи ящики по 6 мест", "Заполни полки по 7 мест", "Размести груз по 8 мест"},
    {"Выдай сдачу за покупку", "Учти скидку и выдай сдачу", "Убери лишний товар из чека"},
    {"Собери заказ на дом", "Упакуй заказ на самовывоз", "Собери большую корзину"},
    {"Найди товар без чека", "Найди пропажу в пакете", "Сверь количество товаров"},
    {"Убери просрочку", "Исправь неверные ценники", "Закажи недостающие товары"},
    {"Отсчитай деньги для выдачи", "Подготовь размен", "Собери сумму для инкассации"},
    {"Подготовься к часу пик", "Организуй поставку", "Распредели смену к проверке"}
  };
  static final int[] stations = {8, 5, 3, 7, 3, 4, 2, 4};

  static boolean startShift(ServerPlayerEntity p, Entity e, int i) {
    Account a = account(p);
    if (a.job >= 0
        || i < 0
        || i >= jobs.length
        || a.xp < levels[i]
        || (i == 6 && !e.getCommandTags().contains("center12"))) return false;
    a.job = i;
    a.site = e.getUuidAsString();
    a.time = 600;
    a.count = a.bonus = a.stress = 0;
    a.event = rng.nextInt(3);
    a.puzzle = null;
    task(p, a);
    return true;
  }

  static int target(Account a) {
    return stations[a.job];
  }

  static String hint(Account a) {
    return tasks[a.job][a.event]
        + " → "
        + points[target(a)]
        + " • "
        + a.count
        + " (мин. 3) • "
        + a.time
        + " с";
  }

  static void task(ServerPlayerEntity p, Account a) {
    say(p, jobs[a.job] + " • " + hint(a));
    button(p, "Открыть задание у рабочего места", "work");
    Quest.sync(p);
  }

  static void endShift(ServerPlayerEntity p, Account a) {
    a.job = -1;
    a.puzzle = null;
    if (p.currentScreenHandler instanceof Work) p.closeHandledScreen();
    Quest.sync(p);
  }

  static void complete(ServerPlayerEntity p, Account a) {
    a.puzzle = null;
    Business.rate(branch(site(p)), 1);
    a.count++;
    a.stress = 0;
    a.event = (a.event + 1) % 3;
    Branch b = branch(site(p));
    a.bonus += event(b) == 2 ? 100 : 50;
    if (a.job == 2)
      for (ServerPlayerEntity q : server.getPlayerManager().getPlayerList()) {
        Account buyer = account(q);
        if (a.site.equals(buyer.queueSite))
          buyer.queueUntil = Math.max(now(), buyer.queueUntil - 10);
      }
    if (a.job == 1)
      for (int j = 0; j < b.stock.length; j++) b.stock[j] = Math.min(30, b.stock[j] + 1);
    if (a.job == 2 || a.job == 5 || a.job == 7) {
      if (event(b) == 1 || event(b) == 4) b.until = now();
    }
    say(p, "Задание выполнено. Премия за смену " + a.bonus + " ₽");
    run(p, "playsound entity.experience_orb.pickup master @s ~ ~ ~ 0.6");
    task(p, a);
  }

  static void tick() {
    if (day() != data.day) {
      data.rate = Math.clamp(data.rate + rng.nextInt(401) - 200 + data.pressure, 3000, 7500);
      data.pressure = 0;
      data.day = day();
    }
    City.tick();
    Franchise.tick();
    long t = server.getOverworld().getTimeOfDay() % 24000;
    for (ServerPlayerEntity p : new ArrayList<>(server.getPlayerManager().getPlayerList())) {
      Account a = account(p);
      if (a.lastDay != day()) {
        if (a.lastDay >= 0) a.deposit += Math.min(1000, a.deposit / 100);
        a.lastDay = day();
      }
      if (!p.isAlive()) continue;
      if (now() % 5 == 0) Market.expire(p);
      if (p.getWorld().getRegistryKey() == BACK) {
        Maze.tick(p, a);
        continue;
      }
      if (a.slot >= 0) Maze.reset(p, a);
      if (p.isSpectator()) continue;
      Entity e = site(p);
      if (e == null) continue;
      Branch b = branch(e);
      if (b.special == 1) {
        if (b.incident >= 0) {
          Incidents.clear(e);
          b.incident = -1;
          b.helpers.clear();
        }
        p.sendMessage(Text.literal("§7" + City.shopName(b) + " • Торговля закрыта"), true);
        continue;
      }
      Market.update(e, b);
      Incidents.tick(p, e, b);
      if (!a.visited) {
        a.visited = true;
        run(p, "advancement grant @s only pyaterka:visit");
        say(p, "Добро пожаловать! /p5 — меню. Марина у кафедры принимает на работу. Нажми ПКМ.");
      }
      if (t >= 13000 && t < 23000 && a.night != day() && !p.isCreative()) {
        a.night = day();
        if (rng.nextInt(100) == 0) {
          List<ServerPlayerEntity> group = new ArrayList<>();
          for (ServerPlayerEntity q : server.getPlayerManager().getPlayerList())
            if (!q.isSpectator() && !q.isCreative() && q.isAlive() && site(q) == e) group.add(q);
          Maze.enter(group);
          continue;
        }
      }
      String msg =
          (b.brand == 1 ? "§c" : "§a")
              + City.shopName(b)
              + " §f• "
              + (event(b) < 0 ? "/p5 • " + a.rub + " ₽" : events[event(b)]);
      if (event(b) == 0 && now() % 8 == 0)
        run(p, "playsound entity.villager.ambient master @s ~ ~ ~ 0.6 1.4");
      if (a.job >= 0 && a.site.equals(e.getUuidAsString())) {
        a.time--;
        a.stress++;
        if (a.stress >= 90) {
          a.stress = 0;
          a.bonus = Math.max(0, a.bonus - 50);
          say(p, "Клиент не дождался. Премия уменьшена на 50 ₽.");
        }
        if (event(b) < 0) msg = "";
        if (a.time <= 0) {
          if (a.count >= 3) {
            Wars.shift(p, b);
            run(p, "advancement grant @s only pyaterka:work");
            int total = pay[a.job] + a.bonus;
            a.rub += total;
            a.xp = (int) Math.min(Integer.MAX_VALUE, (long) a.xp + Math.min(10, a.count));
            say(p, "Смена закрыта! +" + total + " ₽. Опыт " + a.xp);
          } else say(p, "Смена окончена. Меньше трёх заданий, зарплата не начислена.");
          endShift(p, a);
        }
      }
      if (!msg.isEmpty()) p.sendMessage(Text.literal(msg), true);
    }
    if (now() % 15 == 0) save();
  }
}
