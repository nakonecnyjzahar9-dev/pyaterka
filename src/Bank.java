package ru.p5;

import static ru.p5.Shop.*;

import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;

final class Bank {
  enum Action {
    OPEN,
    REISSUE,
    SELL,
    BUY,
    LOAN,
    REPAY,
    DEPOSIT,
    WITHDRAW,
    CASH,
    IN,
    SEND
  }

  record Result(boolean ok, String message) {}

  static Result no(String reason) {
    return new Result(false, reason);
  }

  static Result yes(String message) {
    return new Result(true, message);
  }

  // The teller and the chat shortcuts share the same transaction rules.
  static Result apply(
      ServerPlayerEntity p,
      Action op,
      ServerPlayerEntity recipient,
      int amount,
      boolean fullService) {
    Account a = account(p);
    if (!fullService && op != Action.CASH && op != Action.IN && op != Action.SEND)
      return no("Эта услуга доступна только в отделении Z-Банка.");
    switch (op) {
      case OPEN, REISSUE -> {
        if (a.card != (op == Action.REISSUE))
          return no("Статус карты изменился. Выбери услугу ещё раз.");
        int price = a.card ? 50 : 0;
        if (a.rub < price) return no("Для перевыпуска нужно 50 ₽.");
        a.rub -= price;
        a.card = true;
        give(p, Items.PAPER, "§bZ-Банк • " + p.getName().getString());
        return yes(price == 0 ? "Карта открыта бесплатно." : "Карта перевыпущена за 50 ₽.");
      }
      case SELL -> {
        if (p.getInventory().count(Items.DIAMOND) < 1
            || p.getInventory()
                    .remove(
                        st -> st.isOf(Items.DIAMOND), 1, p.playerScreenHandler.getCraftingInput())
                != 1) return no("Нужен один алмаз в инвентаре.");
        a.rub += data.rate;
        data.pressure -= 40;
        return yes("Получено " + data.rate + " ₽ за алмаз.");
      }
      case BUY -> {
        int price = data.rate + 250;
        if (a.rub < price) return no("На счёте не хватает " + (price - a.rub) + " ₽.");
        a.rub -= price;
        give(p, Items.DIAMOND, "Алмаз Z-Банка");
        data.pressure += 40;
        return yes("Куплен алмаз за " + price + " ₽.");
      }
      case LOAN -> {
        if (a.loan != 0) return no("Сначала погаси текущий кредит.");
        a.loan = 2200;
        a.rub += 2000;
        return yes("Зачислено 2000 ₽. Вернуть нужно 2200 ₽.");
      }
      case REPAY -> {
        if (a.loan <= 0) return no("Нет действующего кредита.");
        if (a.rub < a.loan) return no("Не хватает " + (a.loan - a.rub) + " ₽ для погашения.");
        a.rub -= a.loan;
        a.loan = 0;
        return yes("Кредит полностью погашен.");
      }
      case DEPOSIT -> {
        if (a.rub < 1000) return no("Для вклада нужно 1000 ₽ на счёте.");
        a.rub -= 1000;
        a.deposit += 1000;
        return yes("На вклад внесено 1000 ₽.");
      }
      case WITHDRAW -> {
        if (a.deposit <= 0) return no("Вклад пуст.");
        long total = a.deposit;
        a.rub += total;
        a.deposit = 0;
        return yes("Со вклада возвращено " + total + " ₽.");
      }
      case CASH -> {
        if (a.rub < 100) return no("Для снятия нужно 100 ₽ на счёте.");
        a.rub -= 100;
        a.cash += 100;
        return yes("Выдано 100 ₽ наличными.");
      }
      case IN -> {
        if (a.cash < 100) return no("Нужно 100 ₽ наличными.");
        a.cash -= 100;
        a.rub += 100;
        return yes("Внесено 100 ₽ на счёт.");
      }
      case SEND -> {
        if (!a.card) return no("Для перевода открой карту.");
        if (recipient == null) return no("Получатель не в сети.");
        if (recipient == p) return no("Выбери другого игрока.");
        if (amount <= 0) return no("Укажи положительную сумму в рублях.");
        if (a.rub < amount) return no("Недостаточно денег на счёте.");
        a.rub -= amount;
        account(recipient).rub += amount;
        say(recipient, "Перевод от " + p.getName().getString() + " • +" + amount + " ₽");
        return yes("Переведено " + amount + " ₽ игроку " + recipient.getName().getString() + ".");
      }
    }
    throw new IllegalStateException();
  }
}
