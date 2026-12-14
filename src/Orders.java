package ru.p5;

import static ru.p5.Franchise.*;
import static ru.p5.Network.*;
import static ru.p5.Shop.*;

import java.util.*;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.server.network.ServerPlayerEntity;

final class Orders {
  static final int GROUP = 3;
  static final int[] baseReward = {12000, 21000, 22000};
  static final String[] titles = {"Ярмарка", "Свадьба", "Срочная поставка", "Три деревни"};
  static final int[][] products = {{1, 0, 5}, {5, 4, 6}, {2, 3, 7}, {1, 0, 5}};
  static final int[][] amounts = {{12, 6, 4}, {6, 10, 8}, {8, 10, 6}, {24, 18, 12}};
  static final int[] seconds = {900, 720, 360, 1200};

  static class Order {
    String[] suppliers = new String[3];
    int kind, reward, left, check = 10;
    int[] need = new int[3], packed = new int[3], source = new int[3], reserve = new int[3];

    int item(int row) {
      return products[kind][row];
    }

    int remaining(int row) {
      return need[row] - packed[row];
    }

    int progress() {
      int n = 0;
      for (int i = 0; i < 3; i++) if (remaining(i) == 0) n++;
      return n;
    }

    String clock() {
      return String.format(Locale.ROOT, "%02d:%02d", left / 60, left % 60);
    }

    String stage() {
      if (progress() < 3) return "Сборка • " + progress() + "/3";
      return check > 0 ? "Галя сверяет • " + check + " с" : "Готово • ПКМ по бочке";
    }
  }

  static int capacity(Branch b) {
    return b.radius == 12 ? 2 : 1;
  }

  static int free(Branch b) {
    for (int i = 0; i < capacity(b); i++) if (b.orders[i] == null && b.cooldown[i] == 0) return i;
    return -1;
  }

  static Order draft(Branch b, int kind, List<Branch> all) {
    var o = new Order();
    o.kind = kind;
    o.left = seconds[kind];
    int tier = b.radius == 7 ? 0 : b.radius == 9 ? 1 : 2;
    o.reward = kind == GROUP ? 35000 : baseReward[tier] + kind * (tier == 0 ? 2000 : 4000);
    for (int i = 0; i < 3; i++) {
      o.need[i] = kind == GROUP ? amounts[kind][i] : amounts[kind][i] * (tier + 2) / 2;
      o.source[i] = kind == GROUP ? 0 : all.indexOf(b) + 1;
    }
    return o;
  }

  static Branch source(List<Branch> all, Order o, int row) {
    if (o.suppliers[row] != null) {
      Branch src = data.stores.get(o.suppliers[row]);
      return all.contains(src) ? src : null;
    }
    int n = o.source[row];
    if (n <= 0 || n > all.size()) return null;
    Branch b = all.get(n - 1);
    return b;
  }

  static String accept(ServerPlayerEntity p, Branch b, Order o) {
    var all = stores(p);
    int slot = free(b);
    if (!owned(p, b) || site(p) == null || branch(site(p)) != b || slot < 0)
      return "Нет свободного места для заказа.";
    if (!has(b, CASHIER)) return "Сначала найми Галю.";
    if (o.kind == GROUP) {
      if (!head(account(p), b)) return "Нужен головной гипермаркет.";
      var chosen = new HashSet<Branch>();
      for (int i = 0; i < 3; i++) {
        Branch src = source(all, o, i);
        if (src == null || !managed(src) || !chosen.add(src))
          return "Выбери три разных магазина с Галей и управляющей.";
      }
      if (!chosen.contains(b)) return "Включи головной магазин в поставку.";
    }
    for (int row = 0; row < 3; row++) o.suppliers[row] = account(p).outlets.get(o.source[row] - 1);
    b.orders[slot] = o;
    b.cooldown[slot] = 1800;
    save();
    return null;
  }

  static int available(Branch src, Order o, int row) {
    return Math.max(0, src.stock[o.item(row)] - o.reserve[row]);
  }

  static int pack(Branch src, Order o, int row, int limit) {
    int n = Math.min(limit, Math.min(o.remaining(row), available(src, o, row)));
    src.stock[o.item(row)] -= n;
    o.packed[row] += n;
    return n;
  }

  static int missing(Branch src, Order o, int row) {
    return Math.max(0, o.remaining(row) - available(src, o, row));
  }

  static int price(List<Branch> all, Order o) {
    int total = 0;
    for (int i = 0; i < 3; i++) {
      var src = source(all, o, i);
      if (src == null) return -1;
      total += missing(src, o, i) * costs[o.item(i)];
    }
    return total;
  }

  static boolean active(Branch b, Order o) {
    return o.left > 0 && (b.orders[0] == o || b.orders[1] == o);
  }

  static String purchase(ServerPlayerEntity p, Branch b, Order o, int quote) {
    var all = stores(p);
    int total = price(all, o);
    if (!owned(p, b) || !active(b, o) || total <= 0 || total > quote)
      return "Остатки изменились. Проверь сумму ещё раз.";
    if (account(p).rub < total) return "Не хватает денег на счёте.";
    account(p).rub -= total;
    for (int i = 0; i < 3; i++) o.packed[i] += missing(source(all, o, i), o, i);
    save();
    return null;
  }

  static int deposit(ServerPlayerEntity p, Order o, int row) {
    var inv = p.getInventory();
    int count = 0;
    for (int i = 0; i < inv.main.size() && o.remaining(row) > 0; i++) {
      var stack = inv.getStack(i);
      if (!stack.isOf(items[o.item(row)])) continue;
      var custom = stack.get(DataComponentTypes.CUSTOM_DATA);
      if (custom != null) {
        var tag = custom.copyNbt();
        if (tag.contains("p5_fresh_until") && day() >= tag.getLong("p5_fresh_until")) continue;
      }
      int n = inv.removeStack(i, o.remaining(row)).getCount();
      o.packed[row] += n;
      count += n;
    }
    inv.markDirty();
    return count;
  }

  static String deliver(ServerPlayerEntity p, Branch b, Order o) {
    var a = account(p);
    var center = site(p);
    if (!owned(p, b) || center == null || branch(center) != b || !active(b, o))
      return "Заказ уже закрыт.";
    var barrel = center.getBlockPos().add(2, 0, 1 - b.radius);
    if (!barrel.isWithinDistance(p.getPos(), 4.5)
        || !p.getWorld().getBlockState(barrel).isOf(net.minecraft.block.Blocks.BARREL))
      return "Подойди к бочке на складе рядом с банкоматом.";
    if (o.check > 0 || o.progress() < 3) return "Дождись проверки Гали.";
    if (a.rub > Long.MAX_VALUE - o.reward) return "Слишком большой баланс.";
    b.orders[b.orders[0] == o ? 0 : 1] = null;
    if (b.partner.isEmpty()) a.rub += o.reward;
    else {
      data.users.get(b.owner).rub += o.reward / 2;
      data.users.get(b.partner).rub += o.reward / 2;
    }
    b.contractsPaid += o.reward;
    a.completedOrders++;
    if (o.kind == GROUP && ++a.networkOrders == 1) {
      run(p, "advancement grant @s only pyaterka:network");
      run(p, "title @s title {\"text\":\"Владелец сети\",\"color\":\"gold\"}");
      say(p, "Три деревни получили товар! Сеть можно расширять дальше.");
    }
    save();
    return null;
  }

  static Quest tick(ServerPlayerEntity p, List<Branch> all) {
    Order urgent = null;
    Branch store = null;
    int count = 0;
    for (var b : all) {
      boolean advance = b.ordersAt != now();
      b.ordersAt = now();
      for (int slot = 0; slot < 2; slot++) {
        if (advance && b.cooldown[slot] > 0) b.cooldown[slot]--;
        Order o = b.orders[slot];
        if (o == null) continue;
        if (advance && --o.left <= 0) {
          say(
              p,
              "№"
                  + (all.indexOf(b) + 1)
                  + " • "
                  + titles[o.kind]
                  + " • срок вышел. Собранные продукты переданы деревне без оплаты.");
          b.orders[slot] = null;
          save();
          continue;
        }
        if (advance && o.progress() < 3 && o.left % 10 == 0) {
          for (int i = 0; i < 3; i++) {
            Branch src =
                o.suppliers[i] == null ? source(all, o, i) : data.stores.get(o.suppliers[i]);
            if (src != null && has(src, LOADER)) pack(src, o, i, 1);
          }
        }
        if (advance && o.progress() == 3 && o.check > 0 && --o.check == 0)
          say(
              p,
              "№"
                  + (all.indexOf(b) + 1)
                  + " • "
                  + titles[o.kind]
                  + " • Галя проверила заказ. Сдай у бочки.");
        count++;
        if (urgent == null || urgent.left > o.left) {
          urgent = o;
          store = b;
        }
      }
    }
    if (urgent == null) return null;
    return new Quest(
        "№" + (all.indexOf(store) + 1) + " • " + urgent.clock(),
        titles[urgent.kind],
        urgent.stage(),
        "Заказов " + count + " • " + urgent.reward + " ₽",
        urgent.progress(),
        1);
  }
}
