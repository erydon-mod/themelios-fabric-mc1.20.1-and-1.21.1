package com.oliver.erydonthemelios.client.model;

import net.minecraft.client.render.model.BasicBakedModel;
import net.minecraft.client.render.model.json.JsonUnbakedModel;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

final class StoneInventoryModelTest {
    @Test
    void stockViewsCentreEachShapeAndPreserveNonGuiTransforms() {
        for (String shape : List.of("block", "slab", "layer", "layer_vertical", "slice_horizontal",
                "slice_vertical", "post", "stairs", "wall", "cylinder_small", "cylinder_large",
                "cornice_small", "cornice_large", "herringbone_grout_layer", "herringbone_grout_layer_vertical",
                "tiled_cylinder_small", "aged_tiled_layer", "guilloche_silver_block")) {
            String path = "glacium_" + shape;
            var model = read(new Identifier("themelios", "item/" + path));
            model.setParents(StoneInventoryModelTest::read);
            var original = model.getTransformations();
            var source = new BasicBakedModel(List.of(), Map.of(), true, true, false, null, original, null);
            var result = StoneInventoryModel.fit(path, source);
            assertInstanceOf(StoneInventoryModel.class, result, path);
            assertTrue(result.isSideLit(), path);
            var fitted = result.getTransformation();
            for (var mode : ModelTransformationMode.values()) {
                if (mode != ModelTransformationMode.GUI) {
                    assertSame(original.getTransformation(mode), fitted.getTransformation(mode), path + " " + mode);
                }
            }
            int yaw = shape.startsWith("cornice_") ? 45 : shape.equals("stairs") ? 135 : 225;
            assertEquals(new Vector3f(30, yaw, 0), fitted.gui.rotation, path);
            checkBounds(path, model, fitted);
        }
    }

    @Test
    void leavesCustomDisplayAndOtherItemsAlone() {
        var custom = new BasicBakedModel(List.of(), Map.of(), true, true, false, null, ModelTransformation.NONE, null);
        assertSame(custom, StoneInventoryModel.fit("glacium_block", custom));
        assertSame(custom, StoneInventoryModel.fit("emblem", custom));
    }

    private static void checkBounds(String path, JsonUnbakedModel model, ModelTransformation fitted) {
        var stack = new MatrixStack();
        fitted.gui.apply(false, stack);
        var min = new Vector3f(Float.POSITIVE_INFINITY);
        var max = new Vector3f(Float.NEGATIVE_INFINITY);
        for (var e : model.getElements()) {
            for (int corner = 0; corner < 8; corner++) {
                var p = new Vector3f((corner & 1) == 0 ? e.from.x : e.to.x, (corner & 2) == 0 ? e.from.y : e.to.y,
                        (corner & 4) == 0 ? e.from.z : e.to.z).div(16);
                if (e.rotation != null && e.rotation.angle() != 0) {
                    assertEquals(Direction.Axis.Y, e.rotation.axis(), path);
                    assertFalse(e.rotation.rescale(), path);
                    p.sub(e.rotation.origin()).rotateY((float) Math.toRadians(e.rotation.angle())).add(e.rotation.origin());
                }
                stack.peek().getPositionMatrix().transformPosition(p.sub(0.5F, 0.5F, 0.5F));
                min.min(p);
                max.max(p);
            }
        }
        assertEquals(0, (min.x + max.x) / 2, 0.001, path);
        assertEquals(0, (min.y + max.y) / 2, 0.001, path);
        float span = Math.max(max.x - min.x, max.y - min.y);
        assertTrue(span >= 0.85F && span <= 0.90F, path + " span " + span);
    }

    private static JsonUnbakedModel read(Identifier id) {
        var file = "/assets/" + id.getNamespace() + "/models/" + id.getPath() + ".json";
        var input = StoneInventoryModelTest.class.getResourceAsStream(file);
        assertNotNull(input, file);
        try (var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return JsonUnbakedModel.deserialize(reader);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
