package ru.p5;

import static ru.p5.Shop.*;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public record Quest(String title, String task, String action, String stats, int progress, int mode)
    implements CustomPayload {
  public static final Id<Quest> ID = new Id<>(Identifier.of("pyaterka", "quest"));
  public static final PacketCodec<RegistryByteBuf, Quest> CODEC =
      PacketCodec.tuple(
          PacketCodecs.STRING,
          Quest::title,
          PacketCodecs.STRING,
          Quest::task,
          PacketCodecs.STRING,
          Quest::action,
          PacketCodecs.STRING,
          Quest::stats,
          PacketCodecs.VAR_INT,
          Quest::progress,
          PacketCodecs.VAR_INT,
          Quest::mode,
          Quest::new);

  public Id<Quest> getId() {
    return ID;
  }

  static final Quest EMPTY = new Quest("", "", "", "", 0, 0);

  static void sync(ServerPlayerEntity p) {
    Account a = account(p);
    Quest q = EMPTY;
    if (p.isAlive() && !p.isSpectator()) {
      if (p.getWorld().getRegistryKey() == BACK) {
        Maze.Run r = data.runs.get(a.slot);
        if (r != null) {
          int steps = Integer.bitCount(r.mask);
          String info =
              r.type == 3 ? "Ложных выходов: " + steps + "/3" : "Выполнено: " + steps + "/3";
          q = new Quest("Ночная смена", Maze.titles[r.type], Maze.goal(p, r), info, steps, 2);
        }
      } else if (a.job >= 0) {
        var e = site(p);
        boolean here = e != null && a.site.equals(e.getUuidAsString());
        String action = here ? "ПКМ • " + points[target(a)] : "Пауза • вернись в свой магазин";
        q =
            new Quest(
                jobs[a.job]
                    + "    "
                    + String.format(java.util.Locale.ROOT, "%02d:%02d", a.time / 60, a.time % 60),
                tasks[a.job][a.event],
                action,
                "Заданий " + a.count + (a.count < 3 ? " из 3" : " ✓") + "   •   +" + a.bonus + " ₽",
                Math.min(a.count, 3),
                here ? 1 : 3);
      } else if (a.orderPanel != null) q = a.orderPanel;
      else if (a.life.hud != null) q = a.life.hud;
    }
    if (q == EMPTY && !a.panel) return;
    if (ServerPlayNetworking.canSend(p, ID)) {
      ServerPlayNetworking.send(p, q);
      a.panel = q != EMPTY;
    } else if (q != EMPTY)
      p.sendMessage(Text.literal(q.title + " • " + q.action + " • " + q.stats), true);
  }
}
