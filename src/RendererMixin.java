package ru.p5.mixin;

import java.util.Map;
import net.minecraft.client.render.entity.*;
import net.minecraft.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.p5.client.People;

@Mixin(EntityRenderers.class)
abstract class RendererMixin {
  @Inject(method = "method_32176", at = @At("RETURN"), remap = false)
  private static void p5$reload(
      EntityRendererFactory.Context context,
      CallbackInfoReturnable<Map<EntityType<?>, EntityRenderer<?>>> info) {
    People.reload(context);
  }
}
