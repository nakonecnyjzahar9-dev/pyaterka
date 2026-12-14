package ru.p5;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public final class Products {
  public static final String[] IDS = {
    "milk",
    "loaf",
    "chicken",
    "potato",
    "apple",
    "cake",
    "cookies",
    "steak",
    "carrot",
    "noodles",
    "kvass",
    "melon",
    "bank_card",
    "black_card",
    "diamond",
    "expired",
    "forever",
    "energy",
    "mystery",
    "summon",
    "satchel",
    "discount",
    "parcel",
    "token",
    "crown",
    "upgrade",
    "magnit",
    "ginger"
  };
  static final int BANK = 12, BLACK = 13, DIAMOND = 14, EXPIRED = 15;
  static final int BASE = 5525100;

  static void mark(ItemStack stack, int id) {
    stack.set(DataComponentTypes.CUSTOM_MODEL_DATA, new CustomModelDataComponent(BASE + id));
  }

  public static int model(ItemStack stack) {
    var value = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
    if (value != null) {
      int id = value.value() - BASE;
      if (id >= 16 && id < IDS.length) return stack.isOf(Bazaar.bases[id - 16]) ? id : -1;
      return id >= 0
              && id < IDS.length
              && stack.isOf(
                  switch (id) {
                    case BANK -> Items.PAPER;
                    case BLACK -> Items.BLACK_DYE;
                    case DIAMOND -> Items.DIAMOND;
                    case EXPIRED -> Items.ROTTEN_FLESH;
                    default -> Shop.items[id];
                  })
          ? id
          : -1;
    }
    // Existing 1.0/1.1 items. Do not write to the inventory during rendering.
    var text = stack.get(DataComponentTypes.CUSTOM_NAME);
    if (text == null) return -1;
    String name = text.getString();
    if (stack.isOf(Items.PAPER) && name.startsWith("§bZ-Банк • ")) return BANK;
    if (stack.isOf(Items.BLACK_DYE) && name.equals("§5Чёрная Выручай-карта")) return BLACK;
    if (stack.isOf(Items.DIAMOND) && name.equals("Алмаз Z-Банка")) return DIAMOND;
    if (stack.isOf(Items.ROTTEN_FLESH) && name.startsWith("Просрочка • ")) return EXPIRED;
    for (int i = 0; i < Shop.items.length; i++)
      if (stack.isOf(Shop.items[i]) && name.equals(Shop.goods[i])) return i;
    return -1;
  }
}
