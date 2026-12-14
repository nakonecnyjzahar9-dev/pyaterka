package ru.p5;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiecesList;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;

public final class VillageLots {
  // At least 9 chunks between starts along one axis. Each facade is <=52
  // blocks from its start chunk center: 144 - 2*52 - 1 = 39 clear blocks.
  static final int LIMIT = 40;
  static final Identifier MARKET = Identifier.of("pyaterka", "market");
  static final Identifier HYPER = Identifier.of("pyaterka", "hyper");

  public static void finish(
      DynamicRegistryManager registries,
      StructurePlacementCalculator placement,
      Chunk chunk,
      ChunkGenerator generator) {
    var starts = chunk.getStructureStarts();
    if (starts.isEmpty()) return;
    var registry = registries.get(RegistryKeys.STRUCTURE);
    var small = registry.get(MARKET);
    var large = registry.get(HYPER);
    var candidate = starts.getOrDefault(large, starts.get(small));
    if (candidate == null) return;

    // Only keep the candidate when Minecraft actually built a village
    // in the same start chunk. Never query neighbors while generating.
    var result = new HashMap<>(starts);
    result.remove(small);
    result.remove(large);
    for (var entry : result.entrySet()) {
      if (!entry.getValue().hasChildren()
          || !registry.getEntry(entry.getKey()).isIn(StructureTags.VILLAGE)) continue;
      var placed = fit(candidate, entry.getValue(), chunk, generator, placement);
      if (placed != null) result.put(placed.getStructure(), placed);
      break;
    }
    chunk.setStructureStarts(result);
  }

  record Lot(int x, int z, int score) {}

  private static int distance(int x, int z, BlockBox box) {
    return Math.max(
        Math.max(box.getMinX() - x, x - box.getMaxX()),
        Math.max(box.getMinZ() - z, z - box.getMaxZ()));
  }

  private static StructureStart fit(
      StructureStart shop,
      StructureStart village,
      Chunk chunk,
      ChunkGenerator generator,
      StructurePlacementCalculator placement) {
    if (shop.getChildren().size() != 1
        || !(shop.getChildren().getFirst() instanceof PoolStructurePiece piece)) return null;
    BlockBox box = piece.getBoundingBox();
    int r = box.getBlockCountX() / 2;
    if (r > 12 || box.getBlockCountZ() != 2 * r + 1) return null;
    var start = chunk.getPos();
    var villageBox = village.getBoundingBox();
    var plaza = village.getChildren().getFirst().getBoundingBox().getCenter();
    Direction facing = piece.getRotation().rotate(Direction.SOUTH);
    var lots = new ArrayList<Lot>();
    for (int dx = -LIMIT; dx <= LIMIT; dx += 4) {
      next:
      for (int dz = -LIMIT; dz <= LIMIT; dz += 4) {
        int x = start.getCenterX() + dx, z = start.getCenterZ() + dz;
        if (distance(x, z, villageBox) > 0) continue;
        int doorX = x + facing.getOffsetX() * r, doorZ = z + facing.getOffsetZ() * r;
        int gap = 100;
        for (var part : village.getChildren()) {
          BlockBox other = part.getBoundingBox();
          if (distance(x, z, other) <= r + 2) continue next;
          gap = Math.min(gap, distance(doorX, doorZ, other));
        }
        if (gap <= 12)
          lots.add(
              new Lot(x, z, gap * 4 + Math.abs(x - plaza.getX()) + Math.abs(z - plaza.getZ())));
      }
    }
    lots.sort(Comparator.comparingInt(Lot::score));
    for (var lot : lots) {
      int x = lot.x, z = lot.z;
      int y =
          generator.getHeightInGround(
              x, z, Heightmap.Type.WORLD_SURFACE_WG, chunk, placement.getNoiseConfig());
      if (y < generator.getSeaLevel() - 1 || Math.abs(y - plaza.getY()) > 14) continue;
      int front =
          generator.getHeightInGround(
              x + facing.getOffsetX() * (r + 1),
              z + facing.getOffsetZ() * (r + 1),
              Heightmap.Type.OCEAN_FLOOR_WG,
              chunk,
              placement.getNoiseConfig());
      if (Math.abs(front - y) > 2) continue;
      BlockPos center = box.getCenter();
      piece.translate(x - center.getX(), y - box.getMinY(), z - center.getZ());
      return new StructureStart(
          shop.getStructure(), start, 0, new StructurePiecesList(shop.getChildren()));
    }
    return null;
  }
}
