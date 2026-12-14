package ru.p5.mixin;

import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.passive.VillagerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.p5.client.People;

@Mixin(EntityRenderDispatcher.class)
abstract class DispatchMixin {
  @Inject(method = "method_3953", at = @At("HEAD"), cancellable = true, remap = false)
  private void p5$renderer(Entity entity, CallbackInfoReturnable<EntityRenderer<?>> ci) {
    if (!(entity instanceof VillagerEntity || entity instanceof HuskEntity)) return;
    var name = entity.getCustomName();
    if (name == null) return;
    String key = name.getStyle().getInsertion();
    if (key == null) return;
    var renderer = People.get(key);
    if (renderer != null) ci.setReturnValue(renderer);
  }
}
