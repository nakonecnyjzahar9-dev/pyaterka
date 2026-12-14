package ru.p5;

import static ru.p5.Franchise.*;
import static ru.p5.Shop.*;

import java.util.*;
import net.minecraft.server.network.ServerPlayerEntity;

final class Network {
  // The legacy personal ID becomes the first store, then the first hypermarket.
  static void migrate() {
    data.users.forEach(
        (owner, a) -> {
          var legacy = data.stores.get(a.personal);
          if (legacy != null
              && legacy.radius > 0
              && legacy.owner.equals(owner)
              && a.outlets.isEmpty()) register(a, a.personal, legacy);
        });
    data.stores.forEach(
        (key, b) -> {
          if (b.radius > 0 && data.users.containsKey(b.owner))
            register(data.users.get(b.owner), key, b);
          if (b.radius > 0 && data.users.containsKey(b.partner))
            register(data.users.get(b.partner), key, b);
        });
  }

  static void register(Account a, String key, Branch store) {
    if (!a.outlets.contains(key)) a.outlets.add(key);
    if (data.users.get(store.owner) == a) store.number = a.outlets.indexOf(key) + 1;
    var current = data.stores.get(a.personal);
    if (current == null || current.radius < 12 && store.radius == 12) a.personal = key;
    store.earned = Math.max(store.earned, store.income);
  }

  static boolean owned(ServerPlayerEntity p, Branch b) {
    return b != null && b.radius > 0 && Partners.member(p, b);
  }

  static List<Branch> stores(ServerPlayerEntity p) {
    var result = new ArrayList<Branch>();
    for (var key : account(p).outlets) {
      var b = data.stores.get(key);
      if (owned(p, b)) result.add(b);
    }
    return result;
  }

  static boolean head(Account a, Branch b) {
    return b != null && b.radius == 12 && data.stores.get(a.personal) == b;
  }

  static boolean managed(Branch b) {
    return has(b, MANAGER) && has(b, CASHIER);
  }

  static String label(Branch b) {
    return "№" + b.number + " • " + size(b.radius);
  }

  static void sale(Branch b, int price) {
    long amount = share(b, price);
    int minute = (int) (now() / 60 % 60);
    if (b.stamp[minute] != now() / 60) {
      b.stamp[minute] = now() / 60;
      b.history[minute] = 0;
    }
    b.history[minute] += amount;
    Partners.credit(b, amount);
    b.earned += amount;
  }

  static String transfer(ServerPlayerEntity p, Branch from, Branch to, int product, int count) {
    var center = site(p);
    if (center == null
        || !head(account(p), branch(center))
        || !owned(p, from)
        || !owned(p, to)
        || from == to) return "Перевозки доступны владельцу в головном магазине.";
    if (count <= 0 || from.stock[product] < count) return "Не хватает товара у отправителя.";
    if (to.stock[product] + count > 30) return "На полках получателя мало места.";
    from.stock[product] -= count;
    to.stock[product] += count;
    save();
    return null;
  }
}
