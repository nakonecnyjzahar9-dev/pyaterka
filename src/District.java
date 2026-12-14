package ru.p5;

import static net.minecraft.block.Blocks.*;
import static ru.p5.Shop.*;

import java.util.*;
import net.minecraft.block.*;
import net.minecraft.entity.*;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.nbt.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.*;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import net.minecraft.world.*;

final class District {
  static final String[] names = {
    "Солнечный",
    "Северный",
    "Заречный",
    "Новая Надежда",
    "Советский",
    "Молодёжный",
    "Центральный",
    "Южный"
  };
  static final String[] services = {
    "Золотой батон", "Z-Банк", "Полиция", "Гаражи", "Парк", "Остановка"
  };
  int x, y, z, index, step, variant;
  String name;
  String[] shops = {"", ""};
  Set<Integer> residents = new HashSet<>();
  int[] height = new int[9];
  int influence = 50;
  int serviced;
  int plotCursor;
  List<Plots.Lot> lots = new ArrayList<>();
  long nextExpansion;
  transient ServerWorld world;

  static District create(int x, int z) {
    District d = new District();
    d.x = x;
    d.z = z;
    d.y = -64;
    d.index = data.towns.size();
    d.name = names[d.index % 8] + " • " + (1 + d.index);
    d.variant = rng.nextInt(6);
    for (int i = 0; i < 9; i++) d.height[i] = (i + d.variant) % 8 < 5 ? 5 : 9 + rng.nextInt(8);
    d.height[8] = 2;
    data.towns.add(d);
    return d;
  }

  static District nearest(BlockPos pos) {
    return data.towns.stream().min(Comparator.comparingDouble(t -> t.distance(pos))).orElse(null);
  }

  double distance(BlockPos pos) {
    return Math.max(Math.abs(pos.getX() - x), Math.abs(pos.getZ() - z));
  }

  BlockPos at(int dx, int dy, int dz) {
    return new BlockPos(x + dx, y + dy, z + dz);
  }

  boolean ready() {
    return step >= 50;
  }

  static void generate() {
    var w = server.getOverworld();
    var spawn = w.getSpawnPos();
    if (data.towns.isEmpty()) create(spawn.getX(), spawn.getZ() + 120);
    for (var p : w.getPlayers()) {
      var pos = p.getBlockPos();
      int size = City.spacing;
      int gx = Math.round((pos.getX() - spawn.getX()) / (float) size) * size + spawn.getX();
      int gz =
          Math.round((pos.getZ() - spawn.getZ() - 120) / (float) size) * size + spawn.getZ() + 120;
      if (Math.abs(pos.getX() - gx) < 190
          && Math.abs(pos.getZ() - gz) < 190
          && nearest(new BlockPos(gx, 0, gz)).distance(new BlockPos(gx, 0, gz)) >= size / 2)
        create(gx, gz);
    }
    if (server.getTicks() % 12 == 0) {
      for (var town : data.towns)
        if (town.ready()
            && Plots.pending(town)
            && w.getPlayers().stream().anyMatch(p -> nearest(p.getBlockPos()) == town)) {
          Plots.prepare(town);
          break;
        }
    }
    // Migrate old districts only when someone is nearby. One loaded parcel per tick budget.
    for (var town : data.towns) {
      if (!town.ready()
          || town.serviced == 0x1ffffff
          || w.getPlayers().stream().noneMatch(p -> town.distance(p.getBlockPos()) < 155)) continue;
      town.world = w;
      if (town.serviceNext()) break;
    }
    for (var town : data.towns)
      if (!town.ready()
          && (town.index == 0
              || w.getPlayers().stream().anyMatch(p -> town.distance(p.getBlockPos()) < 250))) {
        town.world = w;
        town.build();
        break;
      }
  }

  void put(int dx, int dy, int dz, Block block) {
    Maze.set(world, x + dx, y + dy, z + dz, block);
  }

  void fill(int ax, int ay, int az, int bx, int by, int bz, Block block) {
    for (int i = ax; i <= bx; i++)
      for (int j = ay; j <= by; j++) for (int k = az; k <= bz; k++) put(i, j, k, block);
  }

  static Block paving(int i, int k, int u, int v) {
    int edge = Math.max(Math.abs(i), Math.abs(k));
    if ((i == -18 && v % 5 == 0)
        || (k == -18 && u % 5 == 0)
        || edge >= 15 && (Math.abs(i) == 5 || Math.abs(k) == 5)) return WHITE_CONCRETE;
    return edge >= 15 ? GRAY_CONCRETE : edge >= 12 ? SMOOTH_STONE : GRASS_BLOCK;
  }

  static boolean stalk(Block b) {
    return b == BAMBOO
        || b == BAMBOO_SAPLING
        || b == VINE
        || b == CAVE_VINES
        || b == CAVE_VINES_PLANT;
  }

  void clearStalks(int u, int v, int high) {
    for (int h = high; h > 0; h--) {
      var pos = at(u, h, v);
      if (stalk(world.getBlockState(pos).getBlock())) put(u, h, v, AIR);
    }
  }

  boolean serviceNext() {
    for (int n = 0; n < 25; n++) {
      if ((serviced & (1 << n)) != 0) continue;
      int cx = (n % 5 - 2) * 36, cz = (n / 5 - 2) * 36;
      if (!world.isChunkLoaded(at(cx - 18, 0, cz - 18))
          || !world.isChunkLoaded(at(cx + 17, 0, cz + 17))
          || !world.isChunkLoaded(at(cx + 17, 0, cz - 18))
          || !world.isChunkLoaded(at(cx - 18, 0, cz + 17))) continue;
      Transit.install(this, cx, cz);
      // The old stash had a solid cracked-brick ring. Open only its original two-block doorway.
      if (n == 15
          && index % 4 == 0
          && world.getBlockState(at(cx - 4, 1, cz - 5)).isOf(BARREL)
          && world.getBlockState(at(cx - 4, 1, cz - 3)).isOf(CRACKED_STONE_BRICKS)
          && world.getBlockState(at(cx - 4, 2, cz - 3)).isOf(CRACKED_STONE_BRICKS)
          && world.getBlockState(at(cx - 4, 3, cz - 3)).isOf(CRACKED_STONE_BRICKS)
          && world.getBlockState(at(cx - 5, 1, cz - 3)).isOf(CRACKED_STONE_BRICKS))
        fill(cx - 4, 1, cz - 3, cx - 4, 2, cz - 3, AIR);
      for (int i = -18; i < 18; i++)
        for (int k = -18; k < 18; k++) {
          if (Math.max(Math.abs(i), Math.abs(k)) < 12) continue;
          int u = cx + i, v = cz + k;
          Block bottom = world.getBlockState(at(u, 0, v)).getBlock();
          boolean hole = stalk(bottom);
          if (hole
              || bottom == SMOOTH_STONE
              || bottom == WHITE_CONCRETE
              || bottom == GRAY_CONCRETE) {
            clearStalks(u, v, 32);
            if (hole) put(u, 0, v, paving(i, k, u, v));
          }
        }
      serviced |= 1 << n;
      return true;
    }
    return false;
  }

  void build() {
    int n = step % 25, cx = (n % 5 - 2) * 36, cz = (n / 5 - 2) * 36;
    if (step < 25) {
      for (int i = cx - 18; i < cx + 18; i++)
        for (int k = cz - 18; k < cz + 18; k++)
          y = Math.max(y, world.getTopY(Heightmap.Type.WORLD_SURFACE, i + x, k + z));
      step++;
      if (step == 25 && y > world.getTopY() - 70) {
        x += 200;
        step = 0;
        y = -64;
      }
      return;
    }
    for (int i = -18; i < 18; i++)
      for (int k = -18; k < 18; k++) {
        int u = cx + i, v = cz + k;
        int ground = world.getTopY(Heightmap.Type.WORLD_SURFACE, x + u, z + v);
        if (ground > y) {
          // A bamboo shoot may have grown between surveying the lot and paving it.
          clearStalks(u, v, Math.min(ground - y, 40));
          if (stalk(world.getBlockState(at(u, 0, v)).getBlock())) put(u, 0, v, AIR);
          ground = world.getTopY(Heightmap.Type.WORLD_SURFACE, x + u, z + v);
          if (ground > y) continue;
        }
        int base =
            (Math.abs(u) % 8 == 0 && Math.abs(v) % 8 == 0)
                    || u == -90
                    || u == 89
                    || v == -90
                    || v == 89
                ? ground
                : y - 1;
        for (int h = base; h < y; h++) put(u, h - y, v, STONE_BRICKS);
        put(u, 0, v, paving(i, k, u, v));
      }
    for (int side : new int[] {-1, 1}) {
      int u = cx + side * 13;
      fill(u, 1, cz - 12, u, 4, cz - 12, IRON_BARS);
      put(u, 5, cz - 12, SEA_LANTERN);
      fill(u, 1, cz + 8, u, 1, cz + 10, SPRUCE_STAIRS);
      put(u, 1, cz + 6, GREEN_CONCRETE);
      fill(cx + side * 11, 1, cz + 11, cx + side * 11, 3, cz + 11, OAK_LOG);
      fill(cx + side * 11 - 1, 4, cz + 10, cx + side * 11 + 1, 5, cz + 12, FLOWERING_AZALEA_LEAVES);
    }
    if (n == 2) {
      int bottom = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z - 91);
      for (int i = 0; i < y - bottom + 1 && i < 64; i++)
        for (int a = -1; a <= 1; a++)
          if (world.isAir(at(a, -i, -91 - i))) put(a, -i, -91 - i, STONE_BRICKS);
    }
    if (n < 4) house(n, cx, cz);
    else if (n >= 20 && n < 24) house(n - 16, cx, cz);
    else if (n == 24) house(8, cx, cz);
    else if (n == 6 || n == 8) store(cx, cz, n == 6 ? 0 : 1, 0);
    else if (n == 12) hall(cx, cz, 0);
    else if (n == 11 || n == 13) hall(cx, cz, n == 11 ? 1 : 2);
    else if (n == 16 || n == 18) garages(cx, cz);
    else if (n == 17 || n == 4) park(cx, cz);
    else if (n == 5 || n == 9) stop(cx, cz);
    else if (n == 19) stage(false);
    else if (n == 10 || n == 14) label(cx, 2, cz + 10, "Скоро открытие");
    else if (n == 15) store(cx, cz, 0, 1 + index % 4);
    else parking(cx, cz);
    Transit.install(this, cx, cz);
    step++;
    if (ready()) {
      save();
      for (var p : world.getPlayers()) if (distance(p.getBlockPos()) < 250) City.guide(p, this);
    }
  }

  int hx(int i) {
    return (i % 4 - 2) * 36 + (i == 8 ? 144 : 0);
  }

  int hz(int i) {
    return i < 4 ? -72 : 72;
  }

  void house(int id, int u, int v) {
    boolean modern = height[id] > 5;
    Block accent =
        new Block[] {CYAN_TERRACOTTA, ORANGE_TERRACOTTA, RED_TERRACOTTA, BLUE_TERRACOTTA}
            [(id + variant) % 4];
    Block wall = modern ? WHITE_CONCRETE : (id % 2 == 0 ? BRICKS : SMOOTH_SANDSTONE);
    for (int f = 0; f < height[id]; f++) {
      int h = f * 4;
      fill(u - 10, h, v - 7, u + 10, h, v + 7, modern ? SMOOTH_QUARTZ : POLISHED_ANDESITE);
      for (int a = -10; a <= 10; a++)
        for (int k = -7; k <= 7; k++) {
          boolean outer = Math.abs(a) == 10 || Math.abs(k) == 7;
          if (!outer && Math.abs(a) != 2) continue;
          if ((k == 7 && Math.abs(a) <= 1 && f == 0) || (Math.abs(a) == 2 && k == 2)) continue;
          for (int j = 1; j <= 3; j++) {
            int col = Math.abs(k) == 7 ? Math.abs(a) : Math.abs(k);
            boolean window = outer && col % 4 >= 1 && col % 4 <= 2 && j >= 2;
            put(
                u + a,
                h + j,
                v + k,
                window
                    ? (modern ? LIGHT_BLUE_STAINED_GLASS : GLASS)
                    : outer && (col == 0 || j == 1 && modern) ? accent : wall);
          }
        }
      for (int s : new int[] {-1, 1}) {
        int q = u + 6 * s;
        fill(q - 1, h, v + 8, q + 1, h, v + 9, SMOOTH_STONE);
        fill(q - 1, h + 1, v + 9, q + 1, h + 1, v + 9, IRON_BARS);
        fill(q, h + 1, v + 7, q, h + 2, v + 7, AIR);
        put(q, h + 1, v - 4, BARREL);
        put(q + s, h + 1, v - 4, CRAFTING_TABLE);
        fill(q, h + 1, v, q + s, h + 1, v, RED_WOOL);
        put(q + 2 * s, h + 1, v, WHITE_WOOL);
        put(q, h + 1, v + 4, BOOKSHELF);
        put(q, h + 4, v, SEA_LANTERN);
      }
      put(u, h + 1, v + 4, modern ? GOLD_BLOCK : IRON_BLOCK);
      put(u, h + 3, v + 4, SEA_LANTERN);
      if (f > 0) for (int j = 0; j < 4; j++) put(u, h, v - 4 + j, AIR);
      for (int j = 0; j < 4; j++) put(u, h + j, v - 4 + j, STONE_BRICKS);
    }
    fill(u - 10, height[id] * 4, v - 7, u + 10, height[id] * 4, v + 7, GRAY_CONCRETE);
    fill(u - 2, 3, v + 8, u + 2, 3, v + 9, accent);
    npc(u, 1, v + 9, "Риелтор • Дом " + (id + 1), "home" + id, "bank");
  }

  void hall(int u, int v, int type) {
    Block color = new Block[] {MAGENTA_CONCRETE, LIGHT_BLUE_CONCRETE, BLUE_CONCRETE}[type];
    fill(u - 10, 0, v - 9, u + 10, 0, v + 9, type == 0 ? RED_WOOL : SMOOTH_STONE);
    for (int j = 1; j <= 6; j++)
      for (int i = -10; i <= 10; i++)
        for (int k = -9; k <= 9; k++) {
          if (j != 6 && Math.abs(i) != 10 && Math.abs(k) != 9) continue;
          if (k == 9 && Math.abs(i) < 3 && j < 4) continue;
          put(
              u + i,
              j,
              v + k,
              j == 5 && i % 3 == 0
                  ? SEA_LANTERN
                  : j == 6 ? BLACK_CONCRETE : j == 1 || j == 5 ? color : TINTED_GLASS);
        }
    for (int i = -8; i <= 8; i += 4) {
      put(u + i, 1, v - 3, type == 0 ? GOLD_BLOCK : color);
      put(u + i, 2, v - 3, SEA_LANTERN);
      put(u + i, 1, v, SPRUCE_STAIRS);
      put(u + i, 5, v, GLOWSTONE);
    }
    if (type == 0) {
      fill(u - 9, 1, v - 6, u + 9, 5, v - 6, PURPLE_STAINED_GLASS);
      npc(u, 1, v - 7, "VIP • выход", "vip", "dealer");
      npc(u - 5, 1, v + 3, "Охрана • VIP", "vip", "guard");
      npc(u + 4, 1, v + 1, "Посетитель", "talk", "buyer0");
    }
    if (type == 1) put(u + 1, 1, v + 4, LIGHT_BLUE_CONCRETE);
    npc(
        u,
        1,
        v + 5,
        services[type],
        new String[] {"casino", "teller", "fine"}[type],
        type == 2 ? "guard" : "bank");
    label(u, 6, v + 10, services[type]);
  }

  void garages(int u, int v) {
    for (int i = -10; i < 10; i += 5) {
      fill(u + i, 1, v - 4, u + i + 4, 4, v + 3, BRICKS);
      fill(u + i + 1, 1, v - 3, u + i + 3, 3, v + 2, AIR);
      fill(u + i + 1, 1, v + 3, u + i + 3, 3, v + 3, GRAY_CONCRETE);
    }
    npc(u, 1, v + 6, "Паша • после 19:00", "dealer", "dealer");
  }

  void park(int u, int v) {
    fill(u - 6, 0, v - 5, u + 6, 0, v + 5, SAND);
    for (int i : new int[] {-4, 4}) fill(u + i, 1, v, u + i, 5, v, RED_CONCRETE);
    fill(u - 4, 5, v, u + 4, 5, v, YELLOW_CONCRETE);
    for (int i : new int[] {-1, 1}) fill(u + i, 2, v, u + i, 4, v, CHAIN);
    fill(u - 1, 2, v, u + 1, 2, v, BLUE_CONCRETE);
    for (int i = 0; i < 5; i++) put(u + 6, i + 1, v + i, LIME_CONCRETE);
  }

  void stop(int u, int v) {
    fill(u - 5, 1, v, u + 5, 3, v, GLASS);
    fill(u - 5, 4, v, u + 5, 4, v + 4, BLUE_CONCRETE);
    fill(u - 4, 1, v + 1, u + 4, 1, v + 1, SPRUCE_STAIRS);
    label(u, 3, v + 4, name);
  }

  void parking(int u, int v) {
    fill(u - 10, 0, v - 10, u + 10, 0, v + 10, GRAY_CONCRETE);
    for (int i = -8; i <= 8; i += 4) {
      fill(u + i, 0, v - 9, u + i, 0, v + 9, WHITE_CONCRETE);
      if (i == 0) continue;
      fill(u + i + 1, 1, v - 5, u + i + 3, 1, v, BLACK_CONCRETE);
      fill(u + i + 1, 2, v - 5, u + i + 3, 2, v, i > 0 ? RED_CONCRETE : BLUE_CONCRETE);
      fill(u + i + 1, 3, v - 4, u + i + 3, 3, v - 2, GLASS);
      fill(u + i + 1, 4, v - 4, u + i + 3, 4, v - 2, GRAY_CONCRETE);
    }
  }

  void label(int u, int h, int v, String title) {
    var e = EntityType.ARMOR_STAND.create(world);
    e.setPosition(x + u + .5, y + h, z + v + .5);
    e.setInvisible(true);
    e.setNoGravity(true);
    e.setInvulnerable(true);
    e.setCustomName(Text.literal(title));
    e.setCustomNameVisible(true);
    world.spawnEntity(e);
  }

  VillagerEntity npc(int u, int h, int v, String name, String tag, String skin) {
    var e = EntityType.VILLAGER.create(world);
    e.setPosition(x + u + .5, y + h, z + v + .5);
    e.setAiDisabled(true);
    e.setInvulnerable(true);
    e.setPersistent();
    e.setSilent(true);
    e.addCommandTag("p5");
    e.addCommandTag("town");
    e.addCommandTag(tag);
    City.title(e, name, skin);
    world.spawnEntity(e);
    return e;
  }

  void store(int u, int v, int brand, int special) {
    try {
      int r = special == 0 ? 12 : 7;
      var nbt = Franchise.plan(r);
      var actors = nbt.getList("entities", 10);
      for (int j = actors.size() - 1; j >= 0; j--) {
        var ent = actors.getCompound(j).getCompound("nbt");
        if (ent.getString("id").equals("minecraft:marker")) {
          actors.remove(j);
          continue;
        }
        var tags = ent.getList("Tags", 8);
        if (brand == 1) {
          tags.add(NbtString.of("magnet"));
          if (ent.contains("text"))
            ent.putString("text", ent.getString("text").replace("ПЯТЁРОЧКА", "МАГНИТ"));
        }
        if (special == 1
            && (ent.getString("id").equals("minecraft:villager")
                || ent.getString("id").equals("minecraft:text_display"))) actors.remove(j);
      }
      var t = new StructureTemplate();
      t.readNbt(net.minecraft.registry.Registries.BLOCK.getReadOnlyWrapper(), nbt);
      var start = at(u - r, 0, v - r);
      t.place(
          world,
          start,
          start,
          new StructurePlacementData().setIgnoreEntities(false),
          world.random,
          Block.NOTIFY_LISTENERS);
      var marker = EntityType.MARKER.create(world);
      marker.setPosition(x + u + .5, y + 1, z + v + .5);
      marker.addCommandTag("p5");
      marker.addCommandTag("center" + r);
      world.spawnEntity(marker);
      var b = branch(marker);
      b.brand = brand;
      b.special = special == 7 ? 0 : special;
      b.region = index;
      if (special == 0 || special == 7) {
        shops[brand] = marker.getUuidAsString();
        City.facade(world, marker.getBlockPos().down(), r, brand);
        npc(u - 3, 1, v + 6, "Региональный директор", "director", "chief");
        put(u - 4, 1, v - (r - 2), CHISELED_BOOKSHELF);
      } else {
        Extra.rare(this, u, v, special);
        label(u, 5, v + r + 1, City.rare[special]);
        if (special == 1) {
          fill(u - 4, 1, v + r, u - 2, 3, v + r, AIR);
          put(u + 3, 1, v - 4, COBWEB);
          fill(u - 4, 1, v - 3, u - 4, 2, v - 3, AIR);
        }
        if (special == 4) fill(u - r, 6, v + r, u + r, 6, v + r, GOLD_BLOCK);
      }
    } catch (java.io.IOException ex) {
      throw new IllegalStateException(ex);
    }
  }

  int expansion;

  void openKiosk(int u, int side) {
    for (int dx = -7; dx <= 7; dx++)
      for (int dz = -7; dz <= 7; dz++)
        for (int h = 1; h <= 7; h++) if (!world.isAir(at(u + dx, h, dz))) return;
    String old = shops[side];
    store(u, 0, side, 7);
    shops[side] = old;
    Business.push(this, side, 3);
  }

  boolean ruined;

  void stage(boolean rubble) {
    for (int i = -8; i <= 8; i++)
      for (int j = -7; j <= 7; j++)
        for (int h = 1; h <= 6; h++) {
          if (Math.abs(i) != 8 && Math.abs(j) != 7 && h != 6) continue;
          if (j == 7 && Math.abs(i) < 2 && h < 4) continue;
          if (!rubble
              && ruined
              && !world.isAir(at(72 + i, h, 36 + j))
              && !world.getBlockState(at(72 + i, h, 36 + j)).isOf(CRACKED_STONE_BRICKS)) continue;
          if (!rubble) put(72 + i, h, 36 + j, h == 5 ? RED_CONCRETE : LIGHT_GRAY_CONCRETE);
          else {
            Block b = world.getBlockState(at(72 + i, h, 36 + j)).getBlock();
            if (b == RED_CONCRETE || b == LIGHT_GRAY_CONCRETE)
              put(72 + i, h, 36 + j, h <= 1 + Math.floorMod(i + j, 3) ? CRACKED_STONE_BRICKS : AIR);
          }
        }
    if (!rubble && !ruined) {
      label(72, 6, 44, "Резервный филиал");
      npc(72, 1, 38, "Сотрудник", "talk", "buyer0");
    }
    ruined = rubble;
  }
}
