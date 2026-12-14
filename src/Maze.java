package ru.p5;

import static ru.p5.Shop.*;

import java.util.*;
import net.minecraft.block.*;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.GameMode;

class Maze {
  static final int N = 7, W = 42, Y = 80;
  static final String[] titles = {
    "Галя, отмена!", "Закрытие смены", "Последний покупатель", "Эвакуация"
  };
  static final String[][] labels = {
    {"ключ №1", "ключ №2", "ключ №3"},
    {"карта", "генератор", "компьютер"},
    {"арбуз", "тыква", "сено"},
    {"выход", "выход", "выход"}
  };
  static final Block[][] types = {
    {Blocks.GOLD_BLOCK, Blocks.GOLD_BLOCK, Blocks.GOLD_BLOCK},
    {Blocks.LAPIS_BLOCK, Blocks.REDSTONE_BLOCK, Blocks.IRON_BLOCK},
    {Blocks.MELON, Blocks.PUMPKIN, Blocks.HAY_BLOCK},
    {Blocks.EMERALD_BLOCK, Blocks.EMERALD_BLOCK, Blocks.EMERALD_BLOCK}
  };
  static final String[] phrases = {
    "КАРТА МАГАЗИНА ЕСТЬ?!",
    "Вы не оплатили!",
    "Пакет нужен?!",
    "Отмена невозможна!",
    "Следующий покупатель…"
  };

  static class Run {
    int x, type, mask, members;
    int[] spots = new int[4];
    String boss = "";
    long stun, last, opened;
  }

  static int cx(int cell) {
    return cell % N * 6 + 3;
  }

  static int cz(int cell) {
    return cell / N * 6 + 3;
  }

  static void set(ServerWorld w, int x, int y, int z, Block block) {
    w.setBlockState(
        new BlockPos(x, y, z), block.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
  }

  static void build(ServerWorld w, Run r) {
    boolean[][] wall = new boolean[W + 1][W + 1];
    for (int x = 0; x <= W; x++) for (int z = 0; z <= W; z++) wall[x][z] = x % 6 == 0 || z % 6 == 0;
    boolean[] seen = new boolean[N * N];
    seen[0] = true;
    Deque<Integer> todo = new ArrayDeque<>();
    todo.push(0);
    List<Integer> cells = new ArrayList<>();
    while (!todo.isEmpty()) {
      int c = todo.peek();
      List<Integer> opts = new ArrayList<>();
      for (int d : new int[] {1, -1, N, -N}) {
        int q = c + d;
        if (q >= 0 && q < seen.length && !seen[q] && Math.abs(cx(q) - cx(c)) <= 6) opts.add(q);
      }
      if (opts.isEmpty()) {
        todo.pop();
        continue;
      }
      int q = opts.get(rng.nextInt(opts.size()));
      seen[q] = true;
      todo.push(q);
      cells.add(q);
      for (int i = -2; i <= 2; i++)
        wall[(cx(c) + cx(q)) / 2 + (cx(c) == cx(q) ? i : 0)][
                (cz(c) + cz(q)) / 2 + (cz(c) == cz(q) ? i : 0)] =
            false;
    }
    for (int x = 1; x < W; x++)
      for (int z = 1; z < W; z++)
        if ((x % 6 == 0 && z % 6 == 3 || z % 6 == 0 && x % 6 == 3) && rng.nextInt(4) == 0)
          for (int k = -2; k <= 2; k++)
            wall[x + (z % 6 == 0 ? k : 0)][z + (x % 6 == 0 ? k : 0)] = false;
    for (int x = 0; x <= W; x++)
      for (int z = 0; z <= W; z++) {
        set(
            w,
            r.x + x,
            Y - 1,
            z,
            (x + z) % 2 == 0 ? Blocks.SMOOTH_SANDSTONE : Blocks.END_STONE_BRICKS);
        set(
            w,
            r.x + x,
            Y + 6,
            z,
            x % 6 == 3 && z % 6 == 3 ? Blocks.SEA_LANTERN : Blocks.YELLOW_TERRACOTTA);
        if (wall[x][z])
          for (int j = 0; j < 6; j++)
            set(
                w,
                r.x + x,
                Y + j,
                z,
                j == 4
                    ? Blocks.RED_TERRACOTTA
                    : j == 1 || j == 2 ? Blocks.BOOKSHELF : Blocks.YELLOW_CONCRETE);
      }
    cells.removeIf(i -> cx(i) + cz(i) < 18);
    Collections.shuffle(cells);
    for (int j = 0; j < 4; j++) {
      int c = r.spots[j] = cells.get(j);
      set(w, r.x + cx(c), Y, cz(c), j == 3 ? Blocks.EMERALD_BLOCK : types[r.type][j]);
      set(w, r.x + cx(c), Y + 1, cz(c), Blocks.SEA_LANTERN);
    }
    HuskEntity h = EntityType.HUSK.create(w);
    if (h != null) {
      int spawn =
          cells.stream().skip(4).filter(c -> cx(c) + cz(c) > 42).findFirst().orElse(cells.get(4));
      h.refreshPositionAndAngles(r.x + cx(spawn) + .5, Y, cz(spawn) + .5, 0, 0);
      h.setCustomName(Text.literal("§c§lГАЛЯ • КАССА №9"));
      h.setCustomNameVisible(true);
      h.addCommandTag("p5_boss");
      h.setBaby(false);
      h.setPersistent();
      h.getAttributeInstance(EntityAttributes.GENERIC_SCALE).setBaseValue(2.5);
      h.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(500);
      h.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(.31);
      h.getAttributeInstance(EntityAttributes.GENERIC_FOLLOW_RANGE).setBaseValue(70);
      h.setHealth(500);
      ItemStack uniform = new ItemStack(Items.LEATHER_CHESTPLATE);
      uniform.set(
          net.minecraft.component.DataComponentTypes.DYED_COLOR,
          new net.minecraft.component.type.DyedColorComponent(0xb41521, false));
      h.equipStack(EquipmentSlot.CHEST, uniform);
      h.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.PAPER));
      w.spawnEntity(h);
      r.boss = h.getUuidAsString();
    }
  }

  static void enter(List<ServerPlayerEntity> group) {
    ServerWorld w = server.getWorld(BACK);
    if (w == null || group.isEmpty()) return;
    Run r = new Run();
    int id = ++data.serial;
    r.x = id * 96;
    r.type = rng.nextInt(4);
    r.members = group.size();
    data.runs.put(id, r);
    build(w, r);
    for (ServerPlayerEntity p : group) {
      Account a = account(p);
      run(p, "advancement grant @s only pyaterka:night");
      a.slot = id;
      a.rx = p.getBlockX();
      a.ry = p.getBlockY();
      a.rz = p.getBlockZ();
      a.night = day();
      a.mode = p.interactionManager.getGameMode().getName();
      p.changeGameMode(GameMode.ADVENTURE);
      p.teleport(w, r.x + 3.5, Y, 3.5, -45, 0);
      run(p, "playsound ambient.cave master @s ~ ~ ~ 1 0.6");
      run(p, "title @s title {\"text\":\"УРОВЕНЬ −5\",\"color\":\"gold\"}");
      say(p, "Магазин закрывается… навсегда. " + titles[r.type]);
      say(
          p,
          switch (r.type) {
            case 0 -> "Нажми ПКМ по трём золотым блокам, затем по изумрудному выходу.";
            case 1 -> "ПКМ по блокам по порядку — лазурит, редстоун, железо. Затем изумруд.";
            case 2 ->
                "Список покупок — арбуз, тыква, сено. Нажми ПКМ по каждому, затем по изумруду.";
            default -> "Из четырёх изумрудных выходов настоящий только один. ПКМ для проверки.";
          });
      say(p, "Попадание по Гале задерживает её. /p5 подскажет расстояние до цели.");
    }
    save();
  }

  static void status(ServerPlayerEntity p, Account a) {
    Run r = data.runs.get(a.slot);
    if (r == null) return;
    say(p, "Ближайшая цель • " + goal(p, r));
  }

  static String goal(ServerPlayerEntity p, Run r) {
    int best = Integer.MAX_VALUE;
    String goal = "";
    for (int j = 0; j < 4; j++) {
      if ((r.mask & (1 << j)) != 0
          || j == 3 && r.mask != 7 && r.type != 3
          || r.type == 1 && Integer.bitCount(r.mask) != j) continue;
      int c = r.spots[j], d = (int) Math.hypot(p.getX() - r.x - cx(c), p.getZ() - cz(c));
      if (d < best) {
        best = d;
        goal =
            j == 3 || r.type == 3
                ? "Изумрудный выход"
                : r.type == 1
                    ? new String[] {"Лазурит", "Редстоун", "Железо"}[j]
                    : r.type == 0 ? "Золотой блок" : labels[r.type][j];
      }
    }
    return "ПКМ • " + goal + " • " + best + " м";
  }

  static ActionResult click(ServerPlayerEntity p, BlockPos pos) {
    Account a = account(p);
    Run r = data.runs.get(a.slot);
    if (r == null) return ActionResult.PASS;
    for (int j = 0; j < 4; j++) {
      int c = r.spots[j];
      if (pos.getX() != r.x + cx(c) || pos.getZ() != cz(c) || pos.getY() < Y || pos.getY() > Y + 1)
        continue;
      if (j == 3) {
        if (r.type != 3 && r.mask != 7) {
          say(p, "Сначала выполни задание.");
          return ActionResult.SUCCESS;
        }
        if (r.opened == 0) r.opened = now();
        if (now() - r.opened > 45) {
          r.opened = 0;
          say(p, "Дверь закрылась. Повтори попытку.");
          return ActionResult.SUCCESS;
        }
        p.teleport(server.getOverworld(), a.rx + .5, a.ry, a.rz + .5, 0, 0);
        reset(p, a);
        a.black = true;
        run(p, "advancement grant @s only pyaterka:escape");
        a.rub += 1500;
        give(p, Items.BLACK_DYE, "§5Чёрная Выручай-карта");
        say(p, "Что-то вы сегодня рано вернулись… Скидка 50% и 1500 ₽.");
        save();
      } else if (r.type == 1 && Integer.bitCount(r.mask) != j)
        say(p, "Сначала предыдущий терминал.");
      else if ((r.mask & (1 << j)) == 0) {
        r.mask |= 1 << j;
        set(p.getServerWorld(), pos.getX(), Y, pos.getZ(), Blocks.GRAY_CONCRETE);
        if (r.type == 3) {
          say(p, "Ложный выход!");
          p.teleport(p.getServerWorld(), r.x + 3.5, Y, 3.5, 0, 0);
        } else say(p, "Готово • " + labels[r.type][j]);
        run(p, "playsound block.bell.use master @s ~ ~ ~ 1 0.7");
      }
      return ActionResult.SUCCESS;
    }
    return ActionResult.PASS;
  }

  static void reset(ServerPlayerEntity p, Account a) {
    p.changeGameMode(GameMode.byName(a.mode));
    Run r = data.runs.get(a.slot);
    if (r != null && --r.members <= 0) {
      ServerWorld w = server.getWorld(BACK);
      if (w != null && !r.boss.isEmpty()) {
        Entity h = w.getEntity(UUID.fromString(r.boss));
        if (h != null) h.discard();
      }
      data.runs.remove(a.slot);
    }
    a.slot = -1;
  }

  static List<ItemEntity> wDrops(HuskEntity h) {
    return h.getWorld()
        .getEntitiesByClass(
            ItemEntity.class,
            h.getBoundingBox().expand(14),
            item -> item.getStack().isOf(Items.COOKIE) || item.getStack().isOf(Items.BREAD));
  }

  static void tick(ServerPlayerEntity p, Account a) {
    Run r = data.runs.get(a.slot);
    if (r == null) {
      BlockPos s = server.getOverworld().getSpawnPos();
      p.teleport(server.getOverworld(), s.getX() + .5, s.getY(), s.getZ() + .5, 0, 0);
      reset(p, a);
      return;
    }
    if (!r.boss.isEmpty()
        && p.getServerWorld().getEntity(UUID.fromString(r.boss)) instanceof HuskEntity h) {
      if ((h.hurtTime > 0 || h.timeUntilRegen > 0) && now() - r.stun >= 5) {
        r.stun = now();
        h.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 8));
      }
      if (r.last != now()) {
        r.last = now();
        ServerPlayerEntity closest = p;
        for (ServerPlayerEntity q : server.getPlayerManager().getPlayerList())
          if (account(q).slot == a.slot
              && q.isAlive()
              && q.squaredDistanceTo(h) < closest.squaredDistanceTo(h)) closest = q;
        List<ItemEntity> drops = wDrops(h);
        if (!drops.isEmpty()) {
          ItemEntity drop = drops.get(0);
          h.setTarget(null);
          h.getNavigation().startMovingTo(drop, 1.1);
          if (h.distanceTo(drop) < 2.5) {
            h.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 8));
            drop.discard();
          }
        } else if (!closest.isSneaking() || h.canSee(closest)) {
          h.setTarget(closest);
          h.getNavigation().startMovingTo(closest, r.mask == 7 ? 1.25 : 1.0);
        } else if (!h.canSee(closest)) h.setTarget(null);
      }
      if (h.distanceTo(p) < 13 && now() % 5 == 0) {
        say(p, "§cГаля • " + phrases[rng.nextInt(phrases.length)]);
        run(p, "playsound entity.warden.heartbeat master @s ~ ~ ~ 1 0.7");
      }
    }
  }
}
