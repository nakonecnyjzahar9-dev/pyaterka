package ru.p5.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;

public final class People extends MobEntityRenderer<MobEntity, People.Person> {
  private static Map<String, People> skins = Map.of();
  private final Identifier texture;

  public static void reload(EntityRendererFactory.Context context) {
    var next = new HashMap<String, People>();
    for (String key :
        new String[] {
          "hr", "galya", "night", "guard", "bank", "granny", "buyer0", "buyer1", "buyer2", "buyer3",
          "mhr", "mgalya", "mguard", "chief", "dealer", "boss"
        }) next.put("pyaterka:" + key, new People(context, key));
    skins = Map.copyOf(next);
  }

  public static People get(String key) {
    return skins.get(key);
  }

  private People(EntityRendererFactory.Context context, String key) {
    super(context, new Person(key), .43f);
    texture = Identifier.of("pyaterka", "textures/entity/" + key + ".png");
  }

  @Override
  public Identifier getTexture(MobEntity entity) {
    return texture;
  }

  static final class Person extends BipedEntityModel<MobEntity> {
    final String key;

    Person(String key) {
      super(create(key));
      this.key = key;
    }

    private static ModelPart create(String key) {
      var data = BipedEntityModel.getModelData(Dilation.NONE, 0);
      var root = data.getRoot();
      // No outer skin or vanilla equipment pass. Accessories use spare UVs
      // on the same 64x32 atlas as the face, sleeves and uniform.
      root.addChild("hat", ModelPartBuilder.create(), ModelTransform.NONE);
      var head = ModelPartBuilder.create().uv(0, 0).cuboid(-4, -8, -4, 8, 8, 8);
      switch (key) {
        case "boss" -> head.uv(32, 0).cuboid(-5, -10, -5, 10, 3, 10);
        case "hr", "mhr", "chief" -> {
          head.uv(32, 0).cuboid(-2, -9, 4, 4, 4, 3);
          // Clipboard on the inside of the left hand.
          root.addChild(
              "left_arm",
              ModelPartBuilder.create()
                  .uv(40, 16)
                  .mirrored()
                  .cuboid(-1, -2, -2, 4, 12, 4)
                  .uv(48, 0)
                  .cuboid(-5, 5, -3, 6, 8, 1),
              ModelTransform.pivot(5, 2, 0));
        }
        case "galya", "mgalya" ->
            head.uv(32, 0).cuboid(-4, -6, -7, 8, 1, 3).uv(32, 6).cuboid(-2, -6, 4, 4, 6, 2);
        case "night" -> {
          head.uv(32, 0).cuboid(-4, -6, -7, 8, 1, 3).uv(32, 6).cuboid(-4, -6, 4, 8, 8, 2);
          for (int sign : new int[] {-1, 1})
            root.addChild(
                sign < 0 ? "right_arm" : "left_arm",
                ModelPartBuilder.create()
                    .uv(40, 16)
                    .cuboid(sign < 0 ? -3 : -1, -2, -2, 4, 12, 4)
                    .uv(52, 0)
                    .cuboid(sign < 0 ? -3 : -1, 10, -2, 4, 4, 2),
                ModelTransform.pivot(5 * sign, 2, 0));
        }
        case "granny" -> head.uv(32, 0).cuboid(-2, -7, 4, 4, 4, 3);
        case "guard", "mguard", "dealer" -> head.uv(32, 0).cuboid(-4, -6, -6, 8, 1, 2);
        case "buyer1" -> head.uv(32, 0).cuboid(-4, -6, 4, 8, 8, 2);
      }
      root.addChild("head", head, ModelTransform.NONE);
      return TexturedModelData.of(data, 64, 32).createModel();
    }

    @Override
    public void setAngles(
        MobEntity mob, float phase, float distance, float age, float yaw, float pitch) {
      super.setAngles(mob, phase, distance, age, yaw, pitch);
      if (key.equals("hr")) {
        leftArm.pitch = -.65f;
        leftArm.roll = -.12f;
      } else if (key.equals("night")) {
        leftArm.pitch = -1.24f + .16f * (float) Math.sin(age * .14);
        rightArm.pitch = -1.24f - .16f * (float) Math.sin(age * .14);
      } else if (key.equals("galya")) {
        leftArm.pitch = -.52f;
        rightArm.pitch = -.52f;
      }
    }
  }
}
