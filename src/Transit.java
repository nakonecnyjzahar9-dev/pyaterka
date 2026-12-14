package ru.p5;

import static net.minecraft.block.Blocks.*;
import static net.minecraft.util.Formatting.*;
import static ru.p5.City.*;
import static ru.p5.Shop.*;

import net.minecraft.block.*;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

final class Transit {
  // The two shelters face south. The other two terminals are by the square and southern park.
  static final int[] sx = {-72, 72, 5, 5}, sz = {-33, -33, 12, 48};
  static final String[] stops = {"Западная", "Восточная", "Площадь", "Южный парк"};

  static void panel(District t, BlockPos base, String title, String subtitle, boolean stop) {
    var w = t.world;
    if (!w.isAir(base.up()) || !w.isAir(base.south()) || !w.isAir(base.up().south())) return;
    if (stop) {
      if (!w.isAir(base) || w.isAir(base.down())) return;
      w.setBlockState(base, BLUE_CONCRETE.getDefaultState(), 2);
    } else if (!w.getBlockState(base).isOf(GOLD_BLOCK) && !w.getBlockState(base).isOf(IRON_BLOCK))
      return;
    w.setBlockState(base.up(), (stop ? BLUE_CONCRETE : POLISHED_DEEPSLATE).getDefaultState(), 2);
    w.setBlockState(
        base.south(),
        STONE_BUTTON
            .getDefaultState()
            .with(ButtonBlock.FACE, BlockFace.WALL)
            .with(ButtonBlock.FACING, Direction.SOUTH),
        2);
    var sign = base.up().south();
    w.setBlockState(
        sign, BIRCH_WALL_SIGN.getDefaultState().with(WallSignBlock.FACING, Direction.SOUTH), 2);
    if (w.getBlockEntity(sign) instanceof SignBlockEntity be) {
      be.setText(
          be.getFrontText()
              .withMessage(0, Text.literal(title).formatted(BOLD))
              .withMessage(1, Text.literal(subtitle))
              .withMessage(2, Text.literal(stop ? "Маршруты" : "Выбор этажа"))
              .withMessage(3, Text.literal("↓ ПКМ ↓")),
          true);
      be.setWaxed(true);
      be.markDirty();
    }
  }

  static void install(District t, int cx, int cz) {
    for (int h = 0; h < 9; h++)
      if (t.hx(h) == cx && t.hz(h) == cz)
        for (int f = 0; f < t.height[h]; f++)
          panel(t, t.at(cx, 1 + f * 4, cz + 4), "ЛИФТ", "Этаж " + (f + 1), false);
    for (int i = 0; i < stops.length; i++)
      if (Math.abs(sx[i] - cx) < 18 && Math.abs(sz[i] - cz) < 18)
        panel(t, t.at(sx[i], 1, sz[i]), "АВТОБУС", stops[i], true);
  }

  static boolean click(ServerPlayerEntity p, BlockPos pos) {
    if (data.towns.isEmpty() || p.getWorld() != server.getOverworld()) return false;
    District t = District.nearest(pos);
    if (!t.ready() || t.distance(pos) > 90) return false;
    var state = p.getWorld().getBlockState(pos);
    int dy = pos.getY() - t.y;
    if (dy <= 0) return false;
    if (state.isOf(STONE_BUTTON) || state.isOf(BIRCH_WALL_SIGN)) {
      if (state.isOf(BIRCH_WALL_SIGN)) pos = pos.down();
      pos = pos.north();
      dy = pos.getY() - t.y;
      state = p.getWorld().getBlockState(pos);
    }
    if (dy == 1 && state.isOf(BLUE_CONCRETE)) {
      for (int i = 0; i < stops.length; i++)
        if (pos.equals(t.at(sx[i], 1, sz[i]))) {
          routes(p, t, i, 0);
          return true;
        }
    }
    if (dy <= 0 || dy % 4 != 1 || (!state.isOf(GOLD_BLOCK) && !state.isOf(IRON_BLOCK)))
      return false;
    int floor = dy / 4;
    for (int i = 0; i < 9; i++) {
      if (floor >= t.height[i] || !pos.equals(t.at(t.hx(i), dy, t.hz(i) + 4))) continue;
      int h = i;
      var d = menu(p, "Лифт • дом " + (i + 1));
      d.show(
          () -> {
            d.frame(false);
            d.set(
                4,
                Items.IRON_DOOR,
                AQUA,
                "Сейчас этаж " + (floor + 1),
                null,
                "Выбери этаж по номеру");
            for (int j = 0; j < t.height[h]; j++) {
              int f = j;
              d.set(
                  9 + j,
                  j == floor ? Items.LIME_CONCRETE : Items.LIGHT_BLUE_CONCRETE,
                  j == floor ? GREEN : AQUA,
                  "Этаж " + (j + 1) + (j == floor ? " • ты здесь" : ""),
                  () -> {
                    p.closeHandledScreen();
                    if (f != floor) go(p, t.at(t.hx(h), 1 + 4 * f, t.hz(h) + 6));
                  });
              d.getSlot(9 + j).getStack().setCount(j + 1);
            }
          });
      return true;
    }
    return false;
  }

  static void ride(ServerPlayerEntity p, District t, int to) {
    p.closeHandledScreen();
    if (!t.ready() || account(p).life.heat >= 3 || Wars.inRaid(p)) {
      say(p, "Автобус недоступен во время набега или розыска от трёх звёзд.");
      return;
    }
    go(p, t.at(sx[to], 1, sz[to] + 2));
  }

  static void routes(ServerPlayerEntity p, District t, int current, int page) {
    var d = menu(p, "Автобус • " + stops[current]);
    d.show(
        () -> {
          d.frame(false);
          d.set(4, Items.MINECART, AQUA, t.name, null, "Проезд бесплатный");
          for (int i = 0; i < stops.length; i++) {
            int dest = i;
            d.set(
                10 + i * 2,
                i == current ? Items.LIME_CONCRETE : Items.MINECART,
                i == current ? GREEN : YELLOW,
                stops[i] + (i == current ? " • ты здесь" : ""),
                i == current ? null : () -> ride(p, t, dest),
                new String[] {"Пятёрочка", "Магнит", "Банк, полиция и казино", "Парк и жилые дома"}
                    [i]);
          }
          var others = data.towns.stream().filter(a -> a != t && a.ready()).toList();
          for (int i = page * 9; i < Math.min(others.size(), page * 9 + 9); i++) {
            var dest = others.get(i);
            d.set(
                27 + i % 9,
                Items.MAP,
                AQUA,
                dest.name,
                () -> ride(p, dest, 2),
                "До площади другого района");
          }
          if (page > 0)
            d.set(36, Items.ARROW, YELLOW, "Назад", () -> routes(p, t, current, page - 1));
          if ((page + 1) * 9 < others.size())
            d.set(43, Items.ARROW, YELLOW, "Дальше", () -> routes(p, t, current, page + 1));
        });
  }
}
