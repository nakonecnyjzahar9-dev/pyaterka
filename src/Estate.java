package ru.p5;

import static net.minecraft.util.Formatting.*;
import static ru.p5.City.*;
import static ru.p5.Shop.*;

import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class Estate {
  static String key(District d, int i, int f) {
    return d.index + "/" + i + "/" + f;
  }

  static int price(District t, int i, int f) {
    if (i == 8) return 10000000;
    if (i == 0 && f == 0) return 30000;
    return t.height[i] == 5 ? 150000 : f == t.height[i] - 1 ? 2000000 : 500000;
  }

  static String kind(int value) {
    return switch (value) {
      case 30000 -> "Комната";
      case 150000 -> "Хрущёвка";
      case 500000 -> "Новостройка";
      case 2000000 -> "Пентхаус";
      default -> "Дом";
    };
  }

  static void purchase(ServerPlayerEntity p, District t, int i) {
    var d = menu(p, "Дом " + (i + 1) + " • квартиры");
    d.show(
        () -> {
          d.frame(false);
          for (int j = 0; j < (i == 8 ? 1 : t.height[i]); j++) {
            int f = j, price = price(t, i, f);
            String k = key(t, i, f);
            var flat = data.flats.get(k);
            String label = kind(price) + " • этаж " + (f + 1);
            if (flat != null) d.set(9 + j, Items.IRON_DOOR, GRAY, label, null, "Продано");
            else
              transact(
                  d,
                  9 + j,
                  Items.OAK_DOOR,
                  label,
                  price,
                  () -> {
                    if (data.flats.containsKey(k)) {
                      d.a.rub += price;
                      d.a.life.spend -= price;
                      say(p, "Уже продано. Деньги возвращены.");
                      return;
                    }
                    var unit = new Flat();
                    unit.house = i;
                    unit.floor = f;
                    unit.region = t.index;
                    unit.owner = p.getUuidAsString();
                    unit.value = price;
                    data.flats.put(k, unit);
                    award(p, 11);
                    if (price >= 500000) award(p, 12);
                    say(p, "Ключи получены • /p5 homes");
                  },
                  "Стоимость " + price + " ₽",
                  "Доход от аренды за день " + price / 100 + " ₽");
          }
          d.set(31, Items.BOOK, GOLD, "Моя недвижимость", () -> list(p));
        });
  }

  static BlockPos door(Flat unit) {
    var d = data.towns.get(unit.region);
    return d.at(d.hx(unit.house) + 4, unit.floor * 4 + 1, d.hz(unit.house) + 2);
  }

  static void list(ServerPlayerEntity p) {
    list(p, 0);
  }

  static void list(ServerPlayerEntity p, int page) {
    var d = menu(p, "Моя недвижимость");
    var keys =
        data.flats.keySet().stream()
            .filter(k -> data.flats.get(k).owner.equals(p.getUuidAsString()))
            .sorted()
            .toList();
    d.show(
        () -> {
          d.frame(false);
          if (keys.isEmpty())
            d.set(13, Items.MAP, YELLOW, "Риелторы у подъездов", null, "Комната от 30 000 ₽");
          for (int i = page * 18; i < Math.min(keys.size(), page * 18 + 18); i++) {
            String key = keys.get(i);
            var unit = data.flats.get(key);
            if (unit == null) continue;
            d.set(
                9 + i % 18,
                Items.OAK_DOOR,
                GREEN,
                kind(unit.value) + " • " + data.towns.get(unit.region).name,
                () -> manage(d, key, unit),
                "Дом " + (unit.house + 1) + " • этаж " + (unit.floor + 1),
                door(unit).toShortString(),
                unit.rented ? "Сдаётся" : "Свободно");
          }
          if (page > 0) d.set(28, Items.ARROW, GREEN, "Назад", () -> list(p, page - 1));
          if (keys.size() > (page + 1) * 18)
            d.set(34, Items.ARROW, GREEN, "Далее", () -> list(p, page + 1));
        });
  }

  static void manage(Desk d, String k, Flat u) {
    var p = d.user;
    d.show(
        () -> {
          d.frame(false);
          d.set(
              11,
              Items.GOLD_INGOT,
              GOLD,
              u.rented ? "Прекратить аренду" : "Сдать жильё",
              () -> {
                if (k.equals(d.a.life.homeSpawn)) {
                  say(p, "Сначала смени точку возрождения.");
                  return;
                }
                u.rented = !u.rented;
                save();
                manage(d, k, u);
              },
              "Арендатор • " + roles[(u.house + u.floor) % 20],
              "За сутки " + u.value / 100 + " ₽");
          d.set(
              13,
              Items.RED_BED,
              GREEN,
              k.equals(d.a.life.homeSpawn) ? "Снять привязку" : "Точка возрождения",
              () -> {
                if (u.rented) {
                  say(p, "Сначала прекрати аренду.");
                  return;
                }
                boolean reset = k.equals(d.a.life.homeSpawn);
                p.setSpawnPoint(World.OVERWORLD, reset ? null : door(u), 0, true, true);
                d.a.life.homeSpawn = reset ? "" : k;
                save();
                p.closeHandledScreen();
              },
              door(u).toShortString());
          d.set(
              15,
              Items.EMERALD,
              YELLOW,
              "Продать за " + u.value * 8 / 10 + " ₽",
              () ->
                  d.confirm(
                      Items.EMERALD,
                      "Продать жильё?",
                      () -> {
                        if (data.flats.get(k) != u || k.equals(d.a.life.homeSpawn)) {
                          say(p, "Сначала сними привязку.");
                          return;
                        }
                        data.flats.remove(k);
                        d.a.rub += u.value * 8 / 10;
                        save();
                        p.closeHandledScreen();
                        say(p, "Недвижимость продана.");
                      },
                      "Забери свои вещи до продажи."));
          d.set(31, Items.ARROW, GREEN, "Вся недвижимость", () -> list(p));
        });
  }

  static void rent(ServerPlayerEntity p) {
    var a = account(p);
    var life = a.life;
    if (life.lastRent >= day()) return;
    life.lastRent = day();
    long sum = 0;
    for (var f : data.flats.values())
      if (f.rented && f.owner.equals(p.getUuidAsString())) sum += f.value / 100;
    if (sum > 0) {
      a.rub += sum;
      say(p, "Аренда • +" + sum + " ₽");
    }
  }

  static void bank(ServerPlayerEntity p) {
    var d = menu(p, "Z-Банк");
    d.teller = true;
    d.show(d::bankPage);
  }
}
