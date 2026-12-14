package ru.p5;

import static ru.p5.Shop.*;

import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;

enum Resources {
  IRON("iron", "Железный слиток", Items.IRON_INGOT, 100),
  GOLD("gold", "Золотой слиток", Items.GOLD_INGOT, 250),
  EMERALD("emerald", "Изумруд", Items.EMERALD, 500);
  final String key, label;
  final Item icon;
  final int price;

  Resources(String key, String label, Item icon, int price) {
    this.key = key;
    this.label = label;
    this.icon = icon;
    this.price = price;
  }

  Bank.Result sell(ServerPlayerEntity p, int quantity) {
    var inv = p.getInventory();
    if (quantity <= 0 || inv.count(icon) < quantity)
      return Bank.no(label + " • в инвентаре " + inv.count(icon) + " шт.");
    var a = account(p);
    long amount = (long) quantity * price;
    if (a.rub > Long.MAX_VALUE - amount) return Bank.no("Слишком большой баланс.");
    int left = quantity;
    for (int slot = 0; slot < inv.size() && left > 0; slot++) {
      if (inv.getStack(slot).isOf(icon)) left -= inv.removeStack(slot, left).getCount();
    }
    inv.markDirty();
    a.rub += amount;
    return Bank.yes(label + " × " + quantity + " • на счёт +" + amount + " ₽.");
  }

  static int command(ServerPlayerEntity p, String[] words) {
    if (words.length == 2 || words.length == 3)
      for (var r : values()) {
        if (!r.key.equalsIgnoreCase(words[1])) continue;
        int amount = 1;
        if (words.length == 3) {
          if (words[2].equalsIgnoreCase("all")) amount = p.getInventory().count(r.icon);
          else {
            try {
              amount = Integer.parseInt(words[2]);
            } catch (NumberFormatException e) {
              break;
            }
            if (amount <= 0) break;
          }
        }
        var result = r.sell(p, amount);
        say(p, result.message());
        return result.ok() ? 1 : 0;
      }
    say(p, "Пример: /p5 sell iron 8 • iron, gold или emerald • количество или all");
    return 0;
  }
}
