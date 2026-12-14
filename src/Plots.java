package ru.p5;

import static net.minecraft.block.Blocks.*;
import static net.minecraft.util.Formatting.*;
import static ru.p5.Shop.*;

import java.util.ArrayList;
import net.minecraft.block.Block;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.Heightmap;

final class Plots {
  // Start at the south road. Other edges are alternatives on steep terrain.
  private static final int[][] sites = {
    {-72, 105},
    {0, 105},
    {72, 105},
    {-72, -106},
    {72, -106},
    {-143, 0},
    {143, 0},
    {-143, 72},
    {143, 72},
    {-143, -72},
    {143, -72}
  };

  static final class Lot {
    int x, y, z;

    BlockPos floor() {
      return new BlockPos(x, y, z);
    }
  }

  static boolean near(int x, int z, int otherX, int otherZ) {
    return Math.abs(x - otherX) < 65 && Math.abs(z - otherZ) < 65;
  }

  static boolean taken(Lot lot) {
    return data.stores.values().stream()
        .anyMatch(b -> b.radius > 0 && near(lot.x, lot.z, b.x, b.z));
  }

  static boolean pending(District t) {
    return t.lots.size() < 3 && t.plotCursor < sites.length;
  }

  static void prepare(District t) {
    var w = server.getOverworld();
    int[] offset = sites[t.plotCursor++];
    var lot = new Lot();
    lot.x = t.x + offset[0];
    lot.z = t.z + offset[1];
    if (taken(lot) || t.lots.stream().anyMatch(other -> near(lot.x, lot.z, other.x, other.z)))
      return;
    if (!w.getWorldBorder().contains(new BlockPos(lot.x - 15, t.y, lot.z - 15))
        || !w.getWorldBorder().contains(new BlockPos(lot.x + 15, t.y, lot.z + 15))) return;
    // Keep the entire footprint above existing terrain. Do not clear existing buildings.
    int[][] surface = new int[31][31];
    int level = t.y;
    for (int dx = -15; dx <= 15; dx++)
      for (int dz = -15; dz <= 15; dz++) {
        int ground = w.getTopY(Heightmap.Type.WORLD_SURFACE, lot.x + dx, lot.z + dz);
        surface[dx + 15][dz + 15] = ground;
        level = Math.max(level, ground);
        if (level > w.getTopY() - 9 || level > t.y + 12) return;
      }
    // Avoid roofing over existing bases, storage and other functional buildings.
    for (int cx = (lot.x - 15) >> 4; cx <= (lot.x + 15) >> 4; cx++)
      for (int cz = (lot.z - 15) >> 4; cz <= (lot.z + 15) >> 4; cz++)
        for (var pos : w.getChunk(cx, cz).getBlockEntities().keySet())
          if (Math.abs(pos.getX() - lot.x) <= 15
              && Math.abs(pos.getZ() - lot.z) <= 15
              && pos.getY() >= surface[pos.getX() - lot.x + 15][pos.getZ() - lot.z + 15] - 16)
            return;
    lot.y = level + 1;
    var area = new Box(lot.floor()).expand(64, 400, 64);
    if (!w.getOtherEntities(
            null,
            area,
            e ->
                e.getCommandTags().contains("p5")
                    && (e.getCommandTags().contains("center7")
                        || e.getCommandTags().contains("center9")
                        || e.getCommandTags().contains("center12")))
        .isEmpty()) return;
    if (!w.getOtherEntities(
            null, new Box(lot.floor()).expand(15, 2, 15), e -> e instanceof ServerPlayerEntity)
        .isEmpty()) {
      t.plotCursor--;
      return;
    }
    for (int dx = -15; dx <= 15; dx++)
      for (int dz = -15; dz <= 15; dz++) {
        int edge = Math.max(Math.abs(dx), Math.abs(dz));
        int bottom = surface[dx + 15][dz + 15];
        if (edge == 15 || dx % 7 == 0 && dz % 7 == 0) {
          for (int y = bottom; y < level; y++) Maze.set(w, lot.x + dx, y, lot.z + dz, STONE_BRICKS);
        }
        Block tile = SMOOTH_STONE;
        if (edge <= 12) tile = LIGHT_GRAY_CONCRETE;
        if (edge == 12) tile = YELLOW_CONCRETE;
        if (edge == 7) tile = WHITE_CONCRETE;
        if (edge == 0) tile = LIME_CONCRETE;
        if ((Math.abs(dx) == 14 || Math.abs(dx) == 5) && (Math.abs(dz) == 14 || Math.abs(dz) == 5))
          tile = SEA_LANTERN;
        Maze.set(w, lot.x + dx, level, lot.z + dz, tile);
      }
    t.lots.add(lot);
    save();
  }

  static void open(ServerPlayerEntity p, District t) {
    if (!t.ready()) {
      City.guide(p, t);
      return;
    }
    var d = City.menu(p, "Пустыри • " + t.name);
    d.show(
        () -> {
          d.frame(false);
          d.set(
              4,
              Items.MAP,
              GOLD,
              "Участки под магазин",
              null,
              "Белая линия • 15×15",
              "Жёлтая линия • 25×25",
              "Зелёный блок • центр");
          for (int i = 0; i < 3; i++) {
            int slot = 11 + i * 2;
            String label = "Участок №" + (i + 1);
            if (i >= t.lots.size()) {
              d.set(
                  slot,
                  Items.GRAY_CONCRETE,
                  GRAY,
                  pending(t) ? "Подготовка участка" : "Нет подходящего места",
                  null);
              continue;
            }
            var lot = t.lots.get(i);
            boolean occupied = taken(lot);
            d.set(
                slot,
                occupied ? Items.RED_CONCRETE : Items.LIME_CONCRETE,
                occupied ? RED : GREEN,
                label + (occupied ? " • занят" : " • свободен"),
                occupied ? null : () -> visit(p, lot),
                lot.floor().toShortString(),
                occupied ? "Строительство недоступно" : "Перейти в центр бесплатно",
                "Магазин • 50 000 ₽ и 40 опыта");
          }
        });
  }

  static void visit(ServerPlayerEntity p, Lot lot) {
    p.closeHandledScreen();
    if (taken(lot)) {
      say(p, "Участок уже занят.");
      return;
    }
    if (Wars.inRaid(p) || account(p).life.heat >= 3) {
      say(p, "Поездка недоступна во время набега или розыска от трёх звёзд.");
      return;
    }
    BlockPos pos = lot.floor();
    var w = server.getOverworld();
    if (!w.getBlockState(pos.down()).isOf(LIME_CONCRETE)) {
      say(p, "Метка центра изменена • " + pos.toShortString());
      return;
    }
    try {
      String issue = Franchise.check(p, pos, 12, 0, null, "", new ArrayList<>());
      if (issue != null) {
        say(p, issue);
        return;
      }
    } catch (java.io.IOException ex) {
      say(p, "Не удалось проверить участок.");
      return;
    }
    City.go(p, pos);
    if (p.getBlockPos().equals(pos)) button(p, "Построить магазин здесь • /p5 build", "build");
  }
}
