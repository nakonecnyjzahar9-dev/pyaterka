package ru.p5;

import static ru.p5.City.*;
import static ru.p5.Shop.*;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.*;
import net.minecraft.nbt.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

final class Extra {
  static void bag(ServerPlayerEntity p) {
    var l = account(p).life;
    var inv = new SimpleInventory(27);
    try {
      if (!l.bag.isEmpty())
        inv.readNbtList(StringNbtReader.parse(l.bag).getList("goods", 10), p.getRegistryManager());
    } catch (Exception e) {
      say(p, "Содержимое пакета недоступно.");
      return;
    }
    inv.addListener(
        updated -> {
          var tag = new NbtCompound();
          tag.put("goods", inv.toNbtList(p.getRegistryManager()));
          l.bag = tag.toString();
        });
    p.openHandledScreen(
        new net.minecraft.screen.SimpleNamedScreenHandlerFactory(
            (id, userInv, user) ->
                net.minecraft.screen.GenericContainerScreenHandler.createGeneric9x3(
                    id, userInv, inv),
            Text.literal("Пакет • личные вещи")));
  }

  static void rare(District t, int u, int v, int special) {
    if (special == 1) {
      t.fill(u - 6, 1, v - 6, u - 3, 3, v - 3, Blocks.CRACKED_STONE_BRICKS);
      t.fill(u - 5, 1, v - 5, u - 4, 2, v - 4, Blocks.AIR);
      t.put(u - 4, 1, v - 5, Blocks.BARREL);
      if (t.world.getBlockEntity(t.at(u - 4, 1, v - 5))
          instanceof net.minecraft.inventory.Inventory inv) inv.setStack(0, Bazaar.stack(6));
      var h = net.minecraft.entity.EntityType.HUSK.create(t.world);
      h.setPosition(t.x + u, t.y + 1, t.z + v + 2);
      h.setPersistent();
      t.world.spawnEntity(h);
    }
    if (special == 2) {
      for (int x = -12; x <= 12; x++)
        for (int z = -12; z <= 12; z++) {
          int height = Math.min(9, 13 - Math.max(Math.abs(x), Math.abs(z)) + 4);
          for (int y = 1; y <= height; y++) {
            if (y < 8 && Math.abs(x) <= 7 && Math.abs(z) <= 7
                || z >= 7 && Math.abs(x) <= 1 && y < 4) continue;
            t.put(u + x, y, v + z, y == height ? Blocks.GRASS_BLOCK : Blocks.STONE);
          }
        }
    }
    if (special == 3)
      for (int i = 0; i < 10; i++)
        t.npc(u + i % 2, 1, v + i / 2, "За колбасой • №" + (i + 1), "talk", "granny");
    if (special != 1) t.npc(u + 4, 1, v + 2, City.rare[special], "special" + special, "chief");
  }

  static boolean deal(ServerPlayerEntity p, Entity e) {
    for (int i = 2; i <= 4; i++)
      if (e.getCommandTags().contains("special" + i)) {
        var d = menu(p, City.rare[i]);
        int type = i;
        d.show(
            () -> {
              d.frame(false);
              var reward =
                  type == 2
                      ? Items.AMETHYST_SHARD
                      : type == 3 ? Items.BREAD : Items.ENCHANTED_GOLDEN_APPLE;
              int cost = type == 4 ? 25000 : type == 2 ? 600 : 10;
              transact(
                  d,
                  13,
                  reward,
                  reward.getName().getString(),
                  cost,
                  () -> p.getInventory().offerOrDrop(new ItemStack(reward)),
                  cost + " ₽");
            });
        return true;
      }
    return false;
  }

  static void street(District d, net.minecraft.server.world.ServerWorld w) {
    var box = new net.minecraft.util.math.Box(d.at(0, 1, 0)).expand(100, 16, 100);
    for (var cop : w.getOtherEntities(null, box, e -> e.getCommandTags().contains("patrol"))) {
      if (w.getPlayers().stream()
          .noneMatch(q -> account(q).life.heat >= 3 && q.squaredDistanceTo(cop) < 900))
        cop.discard();
    }
  }
}
