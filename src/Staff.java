package ru.p5;

import static ru.p5.Shop.*;

import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

final class Staff {
  enum Role {
    CITY,
    HR,
    BANK
  }

  static Role role(Entity e) {
    if (!(e instanceof VillagerEntity) || !e.getCommandTags().contains("p5")) return null;
    var tags = e.getCommandTags();
    if (tags.contains("bank")) return Role.BANK;
    if (tags.contains("p5_hr")) return Role.HR;
    // Administrators in 1.0.0 shared a tag with guards and cashiers.
    if (tags.contains("staff")
        && e.hasCustomName()
        && e.getCustomName().getString().equals("Администратор")) {
      e.addCommandTag("p5_hr");
      return Role.HR;
    }
    return null;
  }

  // Command tags stay server-side. The insertion field travels with the name
  // and lets the client select a skin without changing the displayed text.
  static void dress(Entity e) {
    City.pace(e);
    if (!e.hasCustomName()) return;
    var tags = e.getCommandTags();
    String key;
    if (tags.contains("town") || tags.contains("war")) return;
    if (e instanceof net.minecraft.entity.mob.HuskEntity
        && (tags.contains("p5_boss")
            || (e.getWorld().getRegistryKey() == BACK
                && e.getCustomName().getString().equals("§c§lГАЛЯ • КАССА №9")))) {
      key = "night";
    } else if (e instanceof VillagerEntity && tags.contains("p5")) {
      Role job = role(e);
      if (job != null) {
        boolean bank = job == Role.BANK;
        key = bank ? "bank" : "hr";
        var label =
            Text.literal(bank ? "Олег • Z-Банк" : "Марина • Отдел кадров")
                .formatted(bank ? Formatting.AQUA : Formatting.GREEN);
        City.title(e, label.getString(), tags.contains("magnet") && !bank ? "mhr" : key);
        return;
      }
      if (tags.contains("granny")) key = "granny";
      else if (tags.contains("buyer")) key = "buyer" + customer(e);
      else if (tags.contains("p5_manager")) key = "hr";
      else if (tags.contains("p5_loader")) key = "buyer2";
      else if (tags.contains("staff"))
        key =
            tags.contains("p5_galya") || e.getCustomName().getString().contains("Галя")
                ? "galya"
                : "guard";
      else return;
    } else return;
    City.title(
        e,
        e.getCustomName().getString(),
        tags.contains("magnet") && (key.equals("guard") || key.equals("galya")) ? "m" + key : key);
  }

  private static int customer(Entity e) {
    var name = e.getCustomName().getString();
    int index = name.lastIndexOf('№');
    if (index >= 0) {
      try {
        return Math.floorMod(Integer.parseInt(name.substring(index + 1)) - 1, 4);
      } catch (NumberFormatException ignored) {
      }
    }
    return Math.floorMod(e.getUuid().hashCode(), 4);
  }

  static void update(Entity center) {
    for (var v :
        center
            .getWorld()
            .getEntitiesByClass(
                VillagerEntity.class,
                center.getBoundingBox().expand(13, 5, 13),
                e -> e.getCommandTags().contains("p5"))) {
      if (v.getCommandTags().contains("buyer")) continue;
      var visitor = v.getWorld().getClosestPlayer(v, 5);
      if (visitor != null) {
        float yaw =
            (float) Math.toDegrees(Math.atan2(visitor.getZ() - v.getZ(), visitor.getX() - v.getX()))
                - 90;
        v.setHeadYaw(yaw);
        v.setBodyYaw(yaw);
        v.setYaw(yaw);
      }
    }
  }

  static boolean interact(ServerPlayerEntity p, Entity npc) {
    Role role = role(npc);
    if (role == null) return false;
    Entity shop = site(p);
    if (shop == null
        || (role == Role.BANK && !shop.getCommandTags().contains("center12"))
        || npc.squaredDistanceTo(p) > 25) {
      say(p, "Подойди к сотруднику внутри магазина.");
      return true;
    }
    if (p.currentScreenHandler instanceof Desk desk && desk.npc == npc) return true;
    p.openHandledScreen(
        new SimpleNamedScreenHandlerFactory(
            (id, inv, user) -> new Desk(id, p, npc, shop, role),
            Text.literal(role == Role.HR ? "Марина • Отдел кадров" : "Олег • Z-Банк")));
    return true;
  }
}
