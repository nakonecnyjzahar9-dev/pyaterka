package ru.p5;

import static ru.p5.City.*;
import static ru.p5.Shop.*;

import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.*;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class Bazaar {
  static final String[] names = {
    "Вечная Выручай-карта",
    "Просроченный энергетик",
    "Пакет-сюрприз",
    "Купон Гали",
    "Легендарный пакет",
    "Секретная карта",
    "Загадочная коробка",
    "Коллекционный жетон",
    "Золотая кепка",
    "Улучшение магазина",
    "Магнит • карта",
    "Магнит • пряник"
  };
  static final Item[] bases = {
    Items.PAPER,
    Items.HONEY_BOTTLE,
    Items.RABBIT_HIDE,
    Items.PAPER,
    Items.LEATHER,
    Items.PAPER,
    Items.BRICK,
    Items.PRISMARINE_CRYSTALS,
    Items.GOLDEN_HELMET,
    Items.QUARTZ,
    Items.PAPER,
    Items.COOKIE
  };
  static int[] prices = {40000, 500, 1300, 2500, 100000, 5000, 3500, 1000, 7000, 10000};

  static ItemStack stack(int i) {
    var s = new ItemStack(bases[i]);
    Products.mark(s, i + 16);
    s.set(DataComponentTypes.CUSTOM_NAME, Text.literal(names[i]));
    return s;
  }

  static void give(ServerPlayerEntity p, int i) {
    p.getInventory().offerOrDrop(stack(i));
  }

  static void open(ServerPlayerEntity p) {
    long clock = server.getOverworld().getTimeOfDay() % 24000;
    if (clock < 13000 || clock >= 23000) {
      say(p, "Встречаемся ночью в гаражах.");
      return;
    }
    var d = menu(p, "Ночной рынок");
    d.show(
        () -> {
          d.frame(false);
          for (int j = 0; j < 6; j++) {
            int i = (int) ((day() * 3 + j) % 10);
            transact(
                d,
                10 + j,
                bases[i],
                names[i],
                prices[i],
                () -> {
                  give(p, i);
                  if (i == 4) award(p, 3);
                },
                prices[i] + " ₽ • ПКМ в руке");
            d.getSlot(10 + j)
                .getStack()
                .set(
                    DataComponentTypes.CUSTOM_MODEL_DATA,
                    stack(i).get(DataComponentTypes.CUSTOM_MODEL_DATA));
          }
        });
  }

  static boolean use(ServerPlayerEntity p, ItemStack s) {
    if (Products.model(s) == Products.EXPIRED) {
      s.decrement(1);
      p.getHungerManager().add(1, 0);
      run(p, "effect give @s minecraft:hunger 8 0");
      award(p, 6);
      return true;
    }
    int i = Products.model(s) - 16;
    if (i < 0 || i >= 10 || i == 8 || i == 7) return false;
    var l = account(p).life;
    switch (i) {
      case 0 -> {
        l.card = true;
        say(p, "Постоянная скидка 10%");
        return true;
      }
      case 1 ->
          run(p, "effect give @s minecraft:" + (rng.nextBoolean() ? "speed" : "nausea") + " 30 2");
      case 2, 6 -> {
        if (rng.nextBoolean()) give(p, i == 6 ? 8 : 7);
        else
          p.getInventory()
              .offerOrDrop(
                  new ItemStack(i == 6 ? Items.DIAMOND : Items.EMERALD, 1 + rng.nextInt(4)));
      }
      case 3 -> {
        var e = site(p);
        if (e == null) {
          say(p, "Купон действует в магазине.");
          return true;
        }
        Incidents.begin(e, branch(e), 46);
      }
      case 4 -> {
        Extra.bag(p);
        return true;
      }
      case 5 -> {
        l.discountUntil = now() + 600;
        say(p, "Скидка на 10 минут.");
      }
      case 9 -> {
        var e = site(p);
        if (e == null || !Partners.member(p, branch(e))) return true;
        Business.rate(branch(e), 20);
        say(p, "Рейтинг повышен.");
      }
    }
    s.decrement(1);
    return true;
  }

  static void rare(ServerPlayerEntity p, Entity e) {
    boolean nether = p.getWorld().getRegistryKey() == World.NETHER;
    if (p.getInventory()
            .remove(
                s -> s.isOf(nether ? Items.GOLD_INGOT : Items.ENDER_PEARL),
                1,
                p.playerScreenHandler.getCraftingInput())
        == 1) {
      p.getInventory()
          .offerOrDrop(new ItemStack(nether ? Items.CRYING_OBSIDIAN : Items.SHULKER_SHELL));
      say(p, "Обмен выполнен.");
    } else
      say(p, nether ? "Золотой слиток за плачущий обсидиан" : "Жемчуг Края за панцирь шалкера");
  }

  static void locate(ServerPlayerEntity p) {
    var w = p.getServerWorld();
    if (w == server.getOverworld()) {
      var t = District.nearest(p.getBlockPos());
      say(p, City.rare[1 + t.index % 4] + " • " + t.at(-72, 1, 36).toShortString());
      return;
    }
    boolean nether = w.getRegistryKey() == World.NETHER;
    if (!nether && w.getRegistryKey() != World.END) return;
    String key = nether ? "nether" : "end";
    if (!data.exotic.containsKey(key)) {
      for (int dx : new int[] {18, -18, 30, -30})
        for (int dz : new int[] {18, -18, 30, -30}) {
          if (data.exotic.containsKey(key)) break;
          var q = p.getBlockPos().add(dx, 3, dz);
          if (!w.isInBuildLimit(q.up(6))) continue;
          boolean clear = true;
          for (var pos : BlockPos.iterate(q.add(-5, 0, -5), q.add(5, 6, 5)))
            if (!w.isAir(pos)) {
              clear = false;
              break;
            }
          if (!clear) continue;
          for (int x = -5; x <= 5; x++)
            for (int z = -5; z <= 5; z++)
              for (int h = 0; h <= 5; h++) {
                if (h > 0
                    && h < 5
                    && (Math.abs(x) < 5 && Math.abs(z) < 5 || z == 5 && Math.abs(x) < 2)) continue;
                w.setBlockState(
                    q.add(x, h, z),
                    (h == 4
                            ? Blocks.SHROOMLIGHT
                            : nether ? Blocks.NETHER_BRICKS : Blocks.PURPUR_BLOCK)
                        .getDefaultState(),
                    2);
              }
          w.setBlockState(q.add(0, 1, 0), Blocks.RED_CONCRETE.getDefaultState());
          var v =
              nether
                  ? (net.minecraft.entity.mob.MobEntity) EntityType.PIGLIN.create(w)
                  : EntityType.ENDERMAN.create(w);
          v.setPosition(q.getX() + .5, q.getY() + 1, q.getZ() - .5);
          v.setAiDisabled(true);
          v.setPersistent();
          v.setInvulnerable(true);
          v.addCommandTag("p5");
          v.addCommandTag("rare_shop");
          v.setCustomName(Text.literal(City.rare[nether ? 5 : 6]));
          v.setCustomNameVisible(true);
          w.spawnEntity(v);
          data.exotic.put(key, q.toShortString());
          save();
        }
    }
    say(p, data.exotic.getOrDefault(key, "Нужно больше места. Попробуй /p5 rare в открытой зоне."));
  }
}
