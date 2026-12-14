package ru.p5.mixin;

import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.p5.VillageLots;

@Mixin(ChunkGenerator.class)
abstract class VillageMixin {
  // 1.21.1 intermediary name for ChunkGenerator.setStructureStarts.
  @Inject(method = "method_16129", at = @At("TAIL"), remap = false)
  private void p5$finish(
      DynamicRegistryManager registries,
      StructurePlacementCalculator placement,
      StructureAccessor accessor,
      Chunk chunk,
      StructureTemplateManager templates,
      CallbackInfo ci) {
    VillageLots.finish(registries, placement, chunk, (ChunkGenerator) (Object) this);
  }
}
