package ru.p5;

import static ru.p5.Shop.*;

import java.io.IOException;
import java.util.*;
import net.minecraft.block.*;
import net.minecraft.block.entity.LecternBlockEntity;
import net.minecraft.entity.*;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.nbt.*;
import net.minecraft.registry.Registries;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.*;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.World;

final class Franchise {
  static final int COST = 50000, XP = 40;
  static final int CASHIER = 1, GUARD = 2, LOADER = 4, BANKER = 8, MANAGER = 16;
  static final String[] names = {
    "Галя • Касса №1", "Сергей • Охрана", "Виктор • Грузчик", "Олег • Z-Банк", "Ирина • Управляющая"
  };
  static final String[] perks = {
    "Запускает продажи NPC и красную кассу",
    "Доля с продаж вырастет с 20% до 30%",
    "Пополняет полки каждую минуту",
    "Открывает отделение банка",
    "Следит за запасами и ведёт сетевые заказы"
  };
  static final int[] fees = {1500, 2500, 3500, 5000, 8000};
  static final int[] levels = {7, 7, 9, 12, 7};

  static boolean has(Branch b, int role) {
    return b.radius == 0 || (b.team & role) != 0;
  }

  static int next(int r) {
    return r == 0 ? 7 : r == 7 ? 9 : 12;
  }

  static int cost(int r) {
    return r == 0 ? COST : r == 7 ? 15000 : 30000;
  }

  static String size(int r) {
    return (2 * r + 1) + "×" + (2 * r + 1);
  }

  static String coords(Branch b) {
    return b.x + " " + (b.y + 1) + " " + b.z;
  }

  static void open(ServerPlayerEntity p, Entity e) {
    if (p.getWorld().getRegistryKey() != World.OVERWORLD) {
      say(p, "Франшиза доступна в обычном мире.");
      return;
    }
    p.openHandledScreen(
        new SimpleNamedScreenHandlerFactory(
            (id, inv, u) -> new Desk(id, p, null, e, Staff.Role.HR),
            Text.literal("Франшиза • Моя сеть")));
  }

  static long share(Branch b, int price) {
    return price * (b.radius > 0 && has(b, GUARD) ? 30 : 20) / 100;
  }

  // Personal stores operate while the owner is online, including in unloaded chunks.
  static void trade(Branch b) {
    if (b.tradeAt == now()) return;
    b.tradeAt = now();
    if (b.day != day()) {
      b.day = day();
      Arrays.fill(b.stock, 20);
    }
    if (has(b, MANAGER) && now() % 60 == 0)
      for (int i = 0; i < b.stock.length; i++) if (b.stock[i] < 6) b.stock[i] = 10;
    if (has(b, LOADER) && now() % 60 == 0)
      for (int i = 0; i < b.stock.length; i++) b.stock[i] = Math.min(30, b.stock[i] + 1);
    if (!has(b, CASHIER) || now() % 12 != 0 || event(b) == 4 || Business.closed(b)) return;
    int sales = Business.volume(b);
    for (int j = 0; j < sales; j++) {
      int i = rng.nextInt(goods.length);
      if (b.stock[i] > 0) {
        Business.visit(b, i);
      }
    }
  }

  static void tick() {
    for (var p : server.getPlayerManager().getPlayerList()) {
      var a = account(p);
      var stores = Network.stores(p);
      for (var store : stores) trade(store);
      a.orderPanel = Orders.tick(p, stores);
    }
  }

  static void collect(ServerPlayerEntity p, Branch b) {
    if (!Partners.member(p, b)) return;
    Account a = account(p);
    if (a.rub > Long.MAX_VALUE - Partners.balance(p, b)) {
      say(p, "Слишком большой баланс.");
      return;
    }
    long sum = Partners.balance(p, b);
    a.rub += sum;
    Partners.clear(p, b);
    save();
    say(p, "На счёт поступило " + sum + " ₽.");
  }

  static VillagerEntity employee(ServerWorld w, BlockPos floor, int radius, int i) {
    int x =
        switch (i) {
          case 0 -> 2 - radius;
          case 1 -> radius - 2;
          case 2 -> 3;
          case 4 -> 1 - radius;
          default -> 8;
        };
    int z =
        switch (i) {
          case 0 -> radius - 2;
          case 1 -> radius - 1;
          case 2 -> 2 - radius;
          case 4 -> 0;
          default -> -10;
        };
    var v = EntityType.VILLAGER.create(w);
    if (v == null) return null;
    v.refreshPositionAndAngles(
        floor.getX() + x + .5, floor.getY() + 1, floor.getZ() + z + .5, i < 2 ? 180 : 0, 0);
    v.setAiDisabled(true);
    v.setInvulnerable(true);
    v.setPersistent();
    v.setSilent(true);
    v.setCustomName(Text.literal(names[i]));
    v.setCustomNameVisible(true);
    v.addCommandTag("p5");
    v.addCommandTag(i == 3 ? "bank" : "staff");
    if (i == 0) v.addCommandTag("p5_galya");
    if (i == 2) v.addCommandTag("p5_loader");
    if (i == 4) v.addCommandTag("p5_manager");
    return v;
  }

  static String hire(ServerPlayerEntity p, Entity center, int i) {
    var a = account(p);
    var b = branch(center);
    if (site(p) != center || !Partners.member(p, b) || b.radius < levels[i] || has(b, 1 << i))
      return "Вакансия недоступна.";
    if (a.rub < fees[i]) return "Нужно " + fees[i] + " ₽ на счёте.";
    var w = p.getServerWorld();
    var v = employee(w, center.getBlockPos().down(), b.radius, i);
    if (v == null || !w.isSpaceEmpty(v, v.getBoundingBox())) return "Освободи рабочее место.";
    v.addCommandTag("shop_" + center.getUuidAsString());
    if (!w.spawnEntity(v)) return "Не удалось разместить сотрудника.";
    a.rub -= fees[i];
    b.costsPaid += fees[i];
    if (b.brand == 1) {
      v.addCommandTag("magnet");
      Staff.dress(v);
    }
    b.team |= 1 << i;
    save();
    return null;
  }

  // Use the same bundled floor plans as world generation. Keep a stable marker on expansion.
  static NbtCompound plan(int r) throws IOException {
    try (var in =
        Franchise.class.getResourceAsStream("/data/pyaterka/structure/shop" + r + ".nbt")) {
      if (in == null) throw new IOException("Missing shop template");
      return NbtIo.readCompressed(in, NbtSizeTracker.ofUnlimitedBytes());
    }
  }

  static Map<BlockPos, Block> original(BlockPos floor, int r) throws IOException {
    Map<BlockPos, Block> old = new HashMap<>();
    if (r == 0) return old;
    var nbt = plan(r);
    var palette = nbt.getList("palette", 10);
    var cells = nbt.getList("blocks", 10);
    for (int i = 0; i < cells.size(); i++) {
      var cell = cells.getCompound(i);
      var pos = cell.getList("pos", 3);
      old.put(
          floor.add(pos.getInt(0) - r, pos.getInt(1), pos.getInt(2) - r),
          Registries.BLOCK.get(
              Identifier.of(palette.getCompound(cell.getInt("state")).getString("Name"))));
    }
    return old;
  }

  static String check(
      ServerPlayerEntity p,
      BlockPos floor,
      int r,
      int prev,
      Entity marker,
      String tag,
      List<Entity> remove)
      throws IOException {
    var w = p.getServerWorld();
    var from = floor.add(-r, 0, -r);
    var to = floor.add(r, 7, r);
    if (!w.isInBuildLimit(from) || !w.isInBuildLimit(to)) return "Участок за границей мира.";
    var area = new Box(from.toCenterPos(), to.toCenterPos()).expand(.5);
    for (var e : w.getOtherEntities(p, area.expand(64 - r, 400, 64 - r))) {
      if (e == marker) continue;
      var tags = e.getCommandTags();
      if (tags.contains("p5")
          && (tags.contains("center7") || tags.contains("center9") || tags.contains("center12")))
        return "Слишком близко другой магазин. Отойди на 65 блоков от его центра.";
      if (!e.getBoundingBox().intersects(area)) continue;
      if (prev != 0 && (tags.contains(tag) || tags.contains("p5crowd"))) remove.add(e);
      else if (!(e instanceof ItemEntity))
        return "Освободи участок от игроков и существ • " + e.getBlockPos().toShortString();
    }
    for (var b : data.stores.values())
      if (b.radius > 0
          && (marker == null || branch(marker) != b)
          && Math.abs(floor.getX() - b.x) < 65
          && Math.abs(floor.getZ() - b.z) < 65) return "Нужны 65 блоков между центрами магазинов.";
    var old = original(floor, prev);
    if (marker != null && branch(marker).brand == 1) {
      City.magnetFacade(floor, prev, old::put);
    }
    for (var q : BlockPos.iterate(from, to)) {
      if (!w.canPlayerModifyAt(p, q)) return "Здесь нельзя строить • " + q.toShortString();
      var s = w.getBlockState(q);
      var expected = old.get(q);
      if (expected == null
          && q.getY() == floor.getY()
          && !w.getBlockState(q.down()).isSideSolidFullSquare(w, q.down(), Direction.UP))
        return "Выровняй землю. Нужна опора в точке " + q.down().toShortString();
      if (!s.isAir()
          && !s.isOf(Blocks.SHORT_GRASS)
          && !s.isOf(Blocks.SNOW)
          && (s.getBlock() != expected || !s.getFluidState().isEmpty()))
        return "Убери блок • " + q.toShortString();
      if (w.getBlockEntity(q) instanceof Inventory inv && !inv.isEmpty()
          || w.getBlockEntity(q) instanceof LecternBlockEntity l && l.hasBook())
        return "Забери вещи из блока • " + q.toShortString();
    }
    return null;
  }

  static String build(
      ServerPlayerEntity p, BlockPos floor, Entity existing, int prev, ServerPlayerEntity partner)
      throws IOException {
    var a = account(p);
    int r = next(prev);
    var w = p.getServerWorld();
    if (w != server.getOverworld()
        || p.isSpectator()
        || !p.isAlive()
        || !p.getAbilities().allowModifyWorld
        || p.hasVehicle()
        || p.hasPassengers())
      return "Встань на землю в обычном мире в режиме выживания или творчества.";
    if (prev == 0) {
      if (existing != null || site(p) != null || !p.getBlockPos().equals(floor))
        return "Встань в центре свободного участка и повтори /p5 build.";
      if (a.xp < XP) return "Нужно 40 опыта работы.";
    } else if (existing == null
        || site(p) != existing
        || prev >= 12
        || branch(existing).radius != prev
        || !Partners.member(p, branch(existing))) return "Расширение недоступно.";
    int payment = partner == null ? cost(prev) : Partners.HALF;
    if (a.rub < payment) return "Нужно " + cost(prev) + " ₽ на счёте.";
    Entity center = existing == null ? EntityType.MARKER.create(w) : existing;
    if (center == null) return "Не удалось создать магазин.";
    String tag = "shop_" + center.getUuidAsString();
    var remove = new ArrayList<Entity>();
    var fail = check(p, floor, r, prev, existing, tag, remove);
    if (fail != null) return fail;
    var nbt = plan(r);
    var entities = nbt.getList("entities", 10);
    for (int j = entities.size() - 1; j >= 0; j--) {
      var ent = entities.getCompound(j).getCompound("nbt");
      if ((prev == 0 ? a.life.faction : branch(existing).brand) == 1 && ent.contains("text"))
        ent.putString("text", ent.getString("text").replace("ПЯТЁРОЧКА", "МАГНИТ"));
      var tags = ent.getList("Tags", 8);
      if (ent.getString("id").equals("minecraft:marker")
          || tags.contains(NbtString.of("staff"))
          || tags.contains(NbtString.of("bank"))) {
        entities.remove(j);
        continue;
      }
      tags.add(NbtString.of(tag));
      ent.put("Tags", tags);
    }
    var template = new StructureTemplate();
    template.readNbt(Registries.BLOCK.getReadOnlyWrapper(), nbt);
    var start = floor.add(-r, 0, -r);
    if (existing == null) {
      center.setPosition(floor.getX() + .5, floor.getY() + 1, floor.getZ() + .5);
      center.addCommandTag("p5");
      if (!w.spawnEntity(center)) return "Не удалось открыть магазин.";
    }
    if (!template.place(
        w,
        start,
        start,
        new StructurePlacementData().setIgnoreEntities(false),
        w.random,
        Block.NOTIFY_LISTENERS)) {
      if (existing == null) center.discard();
      return "Не удалось поставить здание.";
    }
    remove.forEach(Entity::discard);
    center.removeCommandTag("center" + prev);
    center.addCommandTag("center" + r);
    var b = branch(center);
    if (prev == 0) b.owner = p.getUuidAsString();
    if (prev == 0) Partners.offers.values().removeIf(o -> o.founder().equals(p.getUuid()));
    if (partner != null) b.partner = partner.getUuidAsString();
    b.radius = r;
    b.crowd = false;
    b.x = floor.getX();
    b.y = floor.getY();
    b.z = floor.getZ();
    if (prev == 0) b.brand = a.life.faction == 1 ? 1 : 0;
    var town = District.nearest(floor);
    if (town != null) b.region = town.index;
    Network.register(data.users.get(b.owner), center.getUuidAsString(), b);
    if (!b.partner.isEmpty())
      Network.register(data.users.get(b.partner), center.getUuidAsString(), b);
    a.rub -= payment;
    if (partner != null) {
      account(partner).rub -= payment;
      run(partner, "advancement grant @s only pyaterka:owner");
    }
    b.costsPaid += cost(prev);
    for (int i = 0; i < names.length; i++)
      if (has(b, 1 << i)) {
        var v = employee(w, floor, r, i);
        if (v != null) v.addCommandTag(tag);
        if (v == null || !w.spawnEntity(v)) {
          b.team &= ~(1 << i);
          a.rub += fees[i];
          say(p, "Стоимость найма возвращена • " + names[i]);
        }
      }
    save();
    City.facade(w, floor, r, b.brand);
    p.teleport(w, b.x + .5, b.y + 1, b.z + .5, 0, 0);
    if (prev == 0) run(p, "advancement grant @s only pyaterka:owner");
    say(p, "Магазин " + size(r) + " открыт! Управление у Марины или /p5 owner.");
    return null;
  }
}
