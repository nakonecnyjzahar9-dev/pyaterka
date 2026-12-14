package ru.p5;

import static net.minecraft.util.Formatting.*;
import static ru.p5.City.*;
import static ru.p5.Shop.*;

import java.util.*;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import net.minecraft.world.Difficulty;

final class Wars {
  static String[] tasks = {
    "Отработай смену в любой сети",
    "Встреться с директором",
    "Найди просрочку на полке соперника",
    "Оставь отрицательный отзыв",
    "Перемани 5 покупателей",
    "Сорви рекламную акцию",
    "Перемани сотрудника",
    "Выиграй ценовую войну",
    "Отрази ответный набег",
    "Открой три своих магазина",
    "Защити три разных филиала",
    "Займи 70% рынка",
    "Найди тайный кабинет",
    "Последняя смена",
    "Район под контролем",
    "Сети объединены"
  };
  static String[] help = {
    "Марина • отдел кадров",
    "ПКМ по директору в городском магазине",
    "ПКМ по товарной полке",
    "Книга жалоб в /p5 story",
    "ПКМ по разным покупателям",
    "Снять баннер через /p5 story",
    "ПКМ по охране или Гале",
    "Запусти акцию в своей сети",
    "/p5 raid в союзном магазине",
    "/p5 build • одному или вдвоём (/p5 duo)",
    "/p5 raid внутри каждого",
    "Реклама, цены и отзывы • /p5 market",
    "ПКМ по резной полке у соперника",
    "Выбери концовку у директора",
    "Победа над директором",
    "Мирный финал"
  };
  static String[] waves = {
    "Голодные покупатели",
    "Бабушки наступают",
    "Просрочка ожила",
    "Конкуренты",
    "Региональный директор"
  };

  static class Raid {
    String owner, site;
    int x, y, z, wave, seconds = 240, countdown;
    boolean finale;
    List<String> mobs = new ArrayList<>();
    transient ServerBossBar bar;
  }

  static void reset() {
    for (var r : data.raids.values()) r.bar = null;
  }

  static boolean inRaid(ServerPlayerEntity p) {
    return data.raids.containsKey(p.getUuidAsString());
  }

  static void advance(ServerPlayerEntity p, int stage) {
    var l = account(p).life;
    l.stage = stage;
    say(p, "§6" + tasks[stage] + " • " + help[stage]);
    save();
  }

  static void shift(ServerPlayerEntity p, Branch b) {
    var l = account(p).life;
    l.shifts++;
    if (account(p).job == 2) award(p, 1);
    if (account(p).job == 7) award(p, 10);
    Business.rate(b, 4);
    if (l.stage == 0) {
      l.faction = b.brand;
      l.region = District.nearest(p.getBlockPos()).index;
      advance(p, 1);
      button(p, "Директор приглашает на встречу", "city");
    }
  }

  static boolean rival(ServerPlayerEntity p, Branch b) {
    var l = account(p).life;
    return l.faction >= 0 && b.brand != l.faction && b.special == 0;
  }

  static void damage(ServerPlayerEntity p, Branch b, int stage) {
    Business.rate(b, -7);
    var l = account(p).life;
    var t = data.towns.get(l.region);
    Business.push(t, l.faction, 3);
    l.heat = Math.min(5, l.heat + 1);
    advance(p, stage);
  }

  static boolean cabinet(ServerPlayerEntity p, BlockPos pos) {
    if (p.getWorld() == server.getOverworld()
        && p.getWorld().getBlockState(pos).isOf(Blocks.CHISELED_BOOKSHELF)) {
      var life = account(p).life;
      if (life.stage != 12) return false;
      for (var marker :
          p.getWorld()
              .getOtherEntities(
                  p,
                  new Box(pos).expand(13, 3, 13),
                  m ->
                      m.getCommandTags().contains("p5")
                          && (m.getCommandTags().contains("center12")
                              || m.getCommandTags().contains("center7")))) {
        var center = marker.getBlockPos();
        boolean small = marker.getCommandTags().contains("center7");
        if (!pos.equals(center.add(-4, 0, -10)) && !(small && pos.equals(center.add(-4, 0, -5))))
          continue;
        var store = branch(marker);
        if (!store.owner.isEmpty() || !rival(p, store)) continue;
        say(p, "Тайный кабинет найден! В реестре есть адрес запасного филиала.");
        advance(p, 13);
        return true;
      }
      say(
          p,
          "Нужен городской гипермаркет соперника «"
              + brand[life.faction == 0 ? 1 : 0]
              + "». Нажми ПКМ по резной полке у задней стены за стеллажами.");
      return true;
    }
    var e = site(p);
    if (e == null) return false;
    var b = branch(e);
    var l = account(p).life;
    if (!rival(p, b)) return false;
    var block = p.getWorld().getBlockState(pos).getBlock();
    if (l.stage == 2 && station(block) == 7) {
      damage(p, b, 3);
      return true;
    }
    return false;
  }

  static boolean persuade(ServerPlayerEntity p, Entity e) {
    var center = site(p);
    if (center == null) return false;
    var b = branch(center);
    if (!rival(p, b)) return false;
    var l = account(p).life;
    if (l.stage == 4 && e.getCommandTags().contains("buyer")) {
      l.fans.add(e.getUuidAsString());
      say(p, "Покупатели • " + l.fans.size() + "/5");
      if (l.fans.size() >= 5) {
        award(p, 14);
        damage(p, b, 5);
      }
      return true;
    }
    if (l.stage == 6
        && e.getCommandTags().contains("staff")
        && !e.getCommandTags().contains("p5_manager")) {
      b.staffLoss = 180;
      damage(p, b, 7);
      say(p, "Сотрудник сменил сторону на три минуты.");
      return true;
    }
    return false;
  }

  static void director(ServerPlayerEntity p) {
    var l = account(p).life;
    if (l.stage == 1 || l.stage == 13) {
      var d = menu(p, "Региональный директор");
      d.show(
          () -> {
            d.frame(false);
            if (l.stage == 1) {
              for (int i = 0; i < 2; i++) {
                int team = i;
                d.set(
                    12 + i * 2,
                    i == 0 ? Items.LIME_CONCRETE : Items.RED_CONCRETE,
                    GOLD,
                    brand[i],
                    () -> {
                      l.faction = team;
                      l.region = District.nearest(p.getBlockPos()).index;
                      p.closeHandledScreen();
                      advance(p, 2);
                    },
                    "Выбрать сторону и начать кампанию");
              }
            } else {
              var t = data.towns.get(l.region);
              if (t.distance(p.getBlockPos()) > 90) {
                d.set(13, Items.COMPASS, YELLOW, "Вернись в " + t.name, null, t.x + " " + t.z);
                return;
              }
              d.set(
                  12,
                  Items.RED_CONCRETE,
                  RED,
                  "Последняя смена",
                  () ->
                      d.confirm(
                          Items.BELL,
                          "Эвакуировать филиал?",
                          () -> {
                            p.closeHandledScreen();
                            start(p, site(p), true);
                          },
                          "Финальный бой на востоке района"));
              transact(
                  d,
                  14,
                  Items.GOLD_BLOCK,
                  "Объединить сети",
                  500000,
                  () -> {
                    l.merged = true;
                    t.influence = l.faction == 0 ? 95 : 5;
                    for (var id : t.shops) {
                      var b = data.stores.get(id);
                      if (b != null && b.owner.isEmpty()) b.owner = p.getUuidAsString();
                    }
                    advance(p, 15);
                    award(p, 4);
                    award(p, 19);
                  },
                  "Выкуп свободных точек • 500 000 ₽");
            }
          });
    } else story(p);
  }

  static void story(ServerPlayerEntity p) {
    var l = account(p).life;
    var t = data.towns.get(l.region);
    var e = site(p);
    var b = e == null ? null : branch(e);
    var d = menu(p, "Война за район");
    d.show(
        () -> {
          d.frame(false);
          d.set(
              4,
              Items.WRITTEN_BOOK,
              GOLD,
              tasks[l.stage],
              null,
              help[l.stage],
              t.name,
              "Пятёрочка • " + (t.x - 36) + " " + (t.z - 36),
              "Магнит • " + (t.x + 36) + " " + (t.z - 36));
          d.set(
              10,
              Items.COMPASS,
              YELLOW,
              "Район",
              () -> {
                p.closeHandledScreen();
                guide(p, t);
              });
          d.set(12, Items.EMERALD, GREEN, "Рынок", () -> Business.menu(p, e));
          d.set(14, Items.IRON_HELMET, RED, "Розыск • " + l.heat, () -> fine(p));
          d.set(
              16,
              Items.BELL,
              RED,
              "Начать защиту",
              () -> {
                p.closeHandledScreen();
                start(p, e, false);
              });
          if (b != null && rival(p, b) && (l.stage == 3 || l.stage == 5)) {
            d.set(
                31,
                Items.PAPER,
                GOLD,
                l.stage == 3 ? "Подать жалобу" : "Снять рекламный баннер",
                () -> {
                  if (l.stage == 5) b.campaign = 0;
                  p.closeHandledScreen();
                  damage(p, b, l.stage + 1);
                });
          }
        });
  }

  static void fine(ServerPlayerEntity p) {
    var l = account(p).life;
    var d = menu(p, "Полиция");
    d.show(
        () -> {
          d.frame(false);
          d.set(
              4,
              Items.IRON_HELMET,
              YELLOW,
              "Розыск • " + l.heat + " из 5",
              null,
              "Штраф 200 ₽ за звезду");
          if (l.heat == 0) {
            d.set(13, Items.LIME_DYE, GREEN, "Штрафов нет", null, "Ты не в розыске");
            return;
          }
          transact(
              d,
              13,
              Items.GOLD_NUGGET,
              "Штраф • " + l.heat * 200 + " ₽",
              l.heat * 200,
              () -> l.heat = 0,
              "Снять розыск");
        });
  }

  static void tick(ServerPlayerEntity p) {
    var a = account(p);
    var l = a.life;
    var t = data.towns.get(l.region);
    int score = Business.share(t, l.faction);
    if (l.stage == 9 && a.outlets.size() >= 3) {
      award(p, 17);
      advance(p, 10);
    }
    if (l.stage == 11 && score >= 70) {
      advance(p, 12);
      award(p, 16);
    }
    if (l.stage >= 7 && l.stage < 14 && now() >= l.nextAttack && site(p) != null) {
      var b = branch(site(p));
      l.nextAttack = now() + 300;
      if (b.brand == l.faction) {
        b.staffLoss = 90;
        Business.rate(b, -3);
        say(p, "Конкуренты переманили сотрудника и прислали жалобу.");
        if (l.stage >= 8) start(p, site(p), false);
      }
    }
    if (l.heat >= 3 && !l.district.isEmpty() && now() % 5 == 0 && !inRaid(p)) {
      var w = p.getServerWorld();
      var police =
          w.getEntitiesByClass(
              VillagerEntity.class,
              p.getBoundingBox().expand(24),
              v -> v.getCommandTags().contains("role11"));
      if (police.size() < l.heat - 2) {
        t = District.nearest(p.getBlockPos());
        t.world = w;
        var officer =
            t.npc(
                p.getBlockX() - t.x + 5,
                p.getBlockY() - t.y,
                p.getBlockZ() - t.z,
                "Патруль",
                "role11",
                "guard");
        officer.addCommandTag("patrol");
        pace(officer);
        officer.setAiDisabled(false);
      }
      for (var cop : police) {
        cop.getNavigation().startMovingTo(p, 1.15);
        if (cop.squaredDistanceTo(p) < 4) {
          long cost = Math.min(a.rub, l.heat * 200);
          a.rub -= cost;
          l.heat = 0;
          go(p, t.at(36, 1, 6));
          say(p, "Задержание • штраф " + cost + " ₽");
          break;
        }
      }
    }
    if (l.stage > 0 && l.stage < 14 || l.heat > 0)
      l.hud =
          new Quest(
              "Война за район • " + "★".repeat(l.heat),
              tasks[l.stage],
              help[l.stage],
              (l.faction < 0 ? "" : brand[l.faction] + " • " + score + "%") + " • /p5 story",
              Math.min(3, l.stage / 4),
              l.heat > 2 ? 2 : 1);
  }

  static void start(ServerPlayerEntity p, Entity e, boolean finale) {
    if (e == null || inRaid(p)) {
      say(p, "Начни защиту внутри свободного филиала.");
      return;
    }
    var l = account(p).life;
    var b = branch(e);
    if (b.special == 1) {
      say(p, "Магазин заброшен.");
      return;
    }
    if (p.getWorld().getDifficulty() == Difficulty.PEACEFUL) {
      say(p, "Для рейда выбери сложность выше мирной.");
      return;
    }
    if (!finale
        && (!b.owner.isEmpty() && !Partners.member(p, b)
            || b.nextRaid > now()
            || l.faction >= 0 && l.faction != b.brand && !Network.owned(p, b))) {
      say(p, "Нужен союзный филиал без недавнего рейда.");
      return;
    }
    for (var other : data.raids.values())
      if (other.site.equals(e.getUuidAsString()) || finale && other.finale) return;
    Raid r = new Raid();
    r.owner = p.getUuidAsString();
    r.site = e.getUuidAsString();
    r.x = e.getBlockX();
    r.y = e.getBlockY();
    r.z = e.getBlockZ();
    r.finale = finale;
    if (finale) {
      var t = data.towns.get(l.region);
      r.x = t.x + 72;
      r.y = t.y + 1;
      r.z = t.z + 36;
      r.countdown = 10;
      r.wave = 4;
      if (t.ruined) {
        t.world = server.getOverworld();
        t.stage(false);
      }
      go(p, t.at(72, 1, 49));
      say(p, "Эвакуация! До смены декораций 10 секунд.");
    }
    data.raids.put(r.owner, r);
    save();
  }

  static void raids() {
    var w = server.getOverworld();
    for (var r : new ArrayList<>(data.raids.values())) {
      var p = server.getPlayerManager().getPlayer(UUID.fromString(r.owner));
      var b = data.stores.get(r.site);
      var pos = new BlockPos(r.x, r.y, r.z);
      if (r.bar == null)
        r.bar = new ServerBossBar(Text.literal("Набег"), BossBar.Color.RED, BossBar.Style.PROGRESS);
      r.bar.clearPlayers();
      for (var q : w.getPlayers()) if (pos.isWithinDistance(q.getPos(), 35)) r.bar.addPlayer(q);
      if (p == null
          || p.getWorld() != w
          || !p.isAlive()
          || !pos.isWithinDistance(p.getPos(), 48)
          || --r.seconds <= 0) {
        for (var key : r.mobs) {
          var m = w.getEntity(UUID.fromString(key));
          if (m != null) m.discard();
        }
        b.closed = now() + 60;
        Business.rate(b, -8);
        for (int i = 0; i < b.stock.length; i++) b.stock[i] /= 2;
        r.bar.clearPlayers();
        data.raids.remove(r.owner);
        if (p != null) say(p, "Набег проигран. Кассы закрыты на минуту.");
        continue;
      }
      if (r.countdown > 0) {
        r.bar.setName(Text.literal("Эвакуация • " + r.countdown));
        r.bar.setPercent(r.countdown / 10f);
        for (var v :
            w.getEntitiesByClass(
                VillagerEntity.class,
                new Box(pos).expand(9),
                v -> v.getCommandTags().contains("town")))
          v.requestTeleport(r.x + 11.5, r.y, r.z + 10.5);
        if (--r.countdown == 0) {
          run(
              p,
              "particle minecraft:explosion_emitter "
                  + r.x
                  + " "
                  + (r.y + 2)
                  + " "
                  + r.z
                  + " 3 1 3 0 8 force");
          run(p, "playsound minecraft:entity.generic.explode master @a[distance=..40] ~ ~ ~ 1 1");
          var t = data.towns.get(account(p).life.region);
          t.world = w;
          t.stage(true);
        }
        continue;
      }
      r.mobs.removeIf(
          id -> {
            var m = w.getEntity(UUID.fromString(id));
            return m == null || !m.isAlive();
          });
      if (r.mobs.isEmpty()) {
        if (r.wave == 5) {
          r.bar.clearPlayers();
          data.raids.remove(r.owner);
          b.nextRaid = now() + 180;
          Business.rate(b, 12);
          for (var q : w.getPlayers())
            if (!q.isSpectator() && q.isAlive() && pos.isWithinDistance(q.getPos(), 35)) {
              var a = account(q);
              a.rub += r.finale ? 50000 : 5000;
              a.xp = (int) Math.min(Integer.MAX_VALUE, (long) a.xp + 5);
              Bazaar.give(q, 8);
              award(q, 15);
            }
          var l = account(p).life;
          if (r.finale) {
            advance(p, 14);
            award(p, 8);
            award(p, 18);
            award(p, 19);
            if (l.faction == 0) award(p, 7);
            Business.push(data.towns.get(l.region), l.faction, 35);
          } else if (l.stage == 8) advance(p, 9);
          if (!r.finale)
            for (var q : w.getPlayers()) {
              if (!Network.owned(q, b)
                  || q.isSpectator()
                  || !q.isAlive()
                  || q != p && !pos.isWithinDistance(q.getPos(), 35)) continue;
              var progress = account(q).life;
              if (progress.stage != 10) continue;
              progress.wins.add(r.site);
              progress.defended =
                  (int) progress.wins.stream().filter(k -> k.length() == 36).count();
              say(q, "Защищено " + progress.defended + "/3");
              if (progress.defended >= 3) advance(q, 11);
            }
          save();
          continue;
        }
        int n =
            r.wave == 4
                ? 1
                : 2 + r.wave + (b.radius == 12 ? 1 : 0) + (account(p).rub >= 500000 ? 1 : 0);
        for (int i = 0; i < n; i++) {
          var mob = EntityType.HUSK.create(w);
          mob.refreshPositionAndAngles(r.x + .5 + i % 3 - 1, r.y, r.z + .5 + i / 3, 0, 0);
          mob.setBaby(false);
          mob.addCommandTag("war");
          mob.setTarget(p);
          title(
              mob,
              waves[r.wave],
              new String[] {"buyer1", "granny", "night", "mguard", "boss"}[r.wave]);
          if (r.wave == 4) {
            mob.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(75);
            mob.setHealth(75);
            mob.getAttributeInstance(EntityAttributes.GENERIC_SCALE).setBaseValue(1.45);
          }
          if (w.spawnEntity(mob)) r.mobs.add(mob.getUuidAsString());
        }
        if (!r.mobs.isEmpty()) r.wave++;
      }
      if (r.wave > 0)
        r.bar.setName(
            Text.literal(waves[r.wave - 1] + " • " + r.wave + "/5 • " + r.seconds + " с"));
      r.bar.setPercent(r.seconds / 240f);
      if (!r.mobs.isEmpty() && Franchise.has(b, Franchise.GUARD) && now() % 4 == 0) {
        var mob = w.getEntity(UUID.fromString(r.mobs.getFirst()));
        if (mob != null) mob.damage(w.getDamageSources().magic(), 3);
      }
    }
  }
}
