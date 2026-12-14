package ru.p5.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.util.Identifier;
import ru.p5.Products;

public final class Client implements ClientModInitializer {
  public static final Identifier[] MODELS =
      java.util.Arrays.stream(Products.IDS)
          .map(s -> Identifier.of("pyaterka", "item/" + s))
          .toArray(Identifier[]::new);

  public void onInitializeClient() {
    QuestHud.init();
    ModelLoadingPlugin.register(ctx -> ctx.addModels(MODELS));
  }
}
