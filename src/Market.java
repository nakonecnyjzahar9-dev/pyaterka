package ru.p5;

import static ru.p5.Shop.*;

import java.util.List;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.*;
import net.minecraft.entity.*;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;

class Market {
  static void sellFood(ServerPlayerEntity p, int i) {
    if (i == 6 && branch(site(p)).brand == 1) {
      Bazaar.give(p, 11);
      return;
    }
    ItemStack stack = new ItemStack(items[i]);
    stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(goods[i]));
    Products.mark(stack, i);
    if (i != 5) {
      NbtCompound n = new NbtCompound();
      n.putLong("p5_fresh_until", day() + 4);
      stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(n));
      stack.set(
          DataComponentTypes.LORE,
          new LoreComponent(List.of(Text.literal("Годно до начала дня " + (day() + 4)))));
    }
    p.getInventory().offerOrDrop(stack);
  }

  static void expire(ServerPlayerEntity p) {
    var inv = p.getInventory();
    for (int j = 0; j < inv.size(); j++) {
      ItemStack s = inv.getStack(j);
      NbtComponent component = s.get(DataComponentTypes.CUSTOM_DATA);
      if (component == null) continue;
      NbtCompound tag = component.copyNbt();
      if (tag.contains("p5_fresh_until") && day() >= tag.getLong("p5_fresh_until")) {
        ItemStack stale = new ItemStack(Items.ROTTEN_FLESH, s.getCount());
        Products.mark(stale, Products.EXPIRED);
        stale.set(
            DataComponentTypes.CUSTOM_NAME, Text.literal("Просрочка • " + s.getName().getString()));
        inv.setStack(j, stale);
        say(p, "Истёк срок годности • " + s.getName().getString());
      }
    }
  }

  static void update(Entity center, Branch b) {
    if (b.updated == now()) return;
    b.updated = now();
    Staff.update(center);
    var w = server.getOverworld();
    Box box = center.getBoundingBox().expand(13, 5, 13);
    if (event(b) != 0 && b.crowd) {
      for (VillagerEntity v :
          w.getEntitiesByClass(
              VillagerEntity.class, box.expand(12), v -> v.getCommandTags().contains("p5crowd")))
        v.discard();
      b.crowd = false;
    }
    if (event(b) == 0 && !b.crowd) {
      b.crowd = true;
      for (int i = 0; i < 12; i++) {
        BlockPos pos = center.getBlockPos().add(i % 3 - 1, 0, i / 3 - 2);
        if (!w.isAir(pos) || !w.isAir(pos.up()) || w.isAir(pos.down())) continue;
        VillagerEntity v = EntityType.VILLAGER.create(w);
        if (v == null) continue;
        v.refreshPositionAndAngles(
            pos.getX() + .5, pos.getY(), pos.getZ() + .5, rng.nextInt(360), 0);
        v.setAiDisabled(true);
        v.setInvulnerable(true);
        v.setPersistent();
        v.setCustomName(Text.literal("А кто последний?"));
        v.addCommandTag("p5crowd");
        v.addCommandTag("p5");
        v.addCommandTag("granny");
        w.spawnEntity(v);
      }
    }
    if (b.radius > 0) {
      Franchise.trade(b);
      if (!Franchise.has(b, Franchise.CASHIER)) return;
    }
    if (now() % 12 != 0 || event(b) == 4 || Business.closed(b)) return;
    var line =
        w.getEntitiesByClass(VillagerEntity.class, box, v -> v.getCommandTags().contains("buyer"));
    if (line.size() < 2) return;
    Business.walk(center, line);
    if (b.radius > 0) return;
    int i = rng.nextInt(goods.length);
    if (b.stock[i] > 0) {
      Business.visit(b, i);
    }
  }
}
