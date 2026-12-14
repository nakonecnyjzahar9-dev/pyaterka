package ru.p5.mixin;

import net.fabricmc.fabric.api.client.model.loading.v1.FabricBakedModelManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.p5.Products;
import ru.p5.client.Client;

@Mixin(ItemRenderer.class)
abstract class ItemMixin {
  @Inject(method = "method_4019", at = @At("HEAD"), cancellable = true, remap = false)
  private void p5$product(
      ItemStack stack,
      World world,
      LivingEntity entity,
      int seed,
      CallbackInfoReturnable<BakedModel> ci) {
    int index = Products.model(stack);
    if (index < 0) return;
    var manager = MinecraftClient.getInstance().getBakedModelManager();
    var model = ((FabricBakedModelManager) manager).getModel(Client.MODELS[index]);
    if (model != null && model != manager.getMissingModel()) ci.setReturnValue(model);
  }
}
