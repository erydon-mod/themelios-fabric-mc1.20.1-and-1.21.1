package com.oliver.erydonthemelios.client.model;

import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BakedQuadFactory;
import net.minecraft.client.render.model.BasicBakedModel;
import net.minecraft.client.render.model.ModelRotation;
import net.minecraft.client.render.model.json.JsonUnbakedModel;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.texture.SpriteDimensions;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class StoneMeshModelTest {
    private static Identifier id(String suffix) {
        return new Identifier("themelios", "aganite_" + suffix);
    }

    private static SpriteContents stock(int size) {
        return new SpriteContents(id("block"), new SpriteDimensions(size, size),
                new NativeImage(size, size, false), net.minecraft.client.resource.metadata.AnimationResourceMetadata.EMPTY);
    }

    @Test
    void nativeBakesMatchTemplatesForEveryRotationAndWallCombination() throws IOException {
        try (var image = stock(16)) {
            var sprite = new Sprite(id("block"), image, 64, 64, 16, 16) { };
            for (int y = 0; y < 360; y += 90) {
                for (int x : new int[]{0, 180}) {
                    for (String stair : List.of("stairs", "inner_stairs", "outer_stairs")) {
                        new Source(sprite).add(stair, x, y).verify("stairs", false);
                    }
                }
                for (String name : List.of("cornice_small", "cornice_large")) {
                    var run = new Source(sprite).add("cornice/" + name, 0, y);
                    run.verify(name, false);
                    run.add("cornice/" + name, 0, (y + 90) % 360).verify(name, false);
                }
            }
            new Source(sprite).add("wall_inventory", 0, 0).verify("wall", true);
            for (int mask = 1; mask < 81; mask++) {
                var wall = new Source(sprite);
                for (int bits = mask, yaw = 0; bits > 0; bits /= 3, yaw += 90) {
                    if (bits % 3 == 1) wall.add("template_wall_side", 0, yaw);
                    if (bits % 3 == 2) wall.add("template_wall_side_tall", 0, yaw);
                }
                wall.verify("wall", false);
                wall.add("template_wall_post", 0, 0).verify("wall", false);
            }
        }
    }

    @Test
    void replacementGeometryAndAlternateMaterialsKeepTheirBakedModel() throws IOException {
        try (var image = stock(16)) {
            var sprite = new Sprite(id("block"), image, 64, 64, 16, 16) { };
            var source = new Source(sprite).add("stairs", 0, 0);
            var loader = new StoneMeshModel.Loader();
            BakedModel original = source.build();
            assertSame(original, loader.apply(id("wall"), original, false));
            int[] vertices = source.free.get(0).getVertexData();
            vertices[0] = Float.floatToRawIntBits(0.005F);
            var replacement = source.build();
            assertSame(replacement, loader.apply(id("stairs"), replacement, false));
            var custom = new Source(sprite).add("cornice/cornice_small", 0, 0);
            var face = custom.free.get(0);
            custom.free.set(0, new BakedQuad(face.getVertexData(), 3, face.getFace(), sprite, true));
            var tinted = custom.build();
            assertSame(tinted, loader.apply(id("cornice_small"), tinted, false));
            var replacementSprite = new Sprite(id("block"), image, 64, 64, 32, 16) { };
            custom.free.set(0, new BakedQuad(face.getVertexData(), -1, face.getFace(), replacementSprite, true));
            var mixed = custom.build();
            assertSame(mixed, loader.apply(id("cornice_small"), mixed, false));
        }
    }

    @Test
    void cylindersShareVerticesAcrossCapsAndSidesAndKeepTheOutsideUvs() throws IOException {
        for (int width : new int[]{16, 32, 64}) try (var image = stock(width)) {
            var sprite = new Sprite(id("block"), image, 256, 256, width, width) { };
            for (String name : List.of("cylinder_large", "cylinder_small")) {
                var source = new Source(sprite).add("cylinder/" + name, 0, 0);
                var original = source.build();
                var model = CylinderCapGeometry.repair(id(name), original);
                assertNotSame(original, model);
                assertSame(model, CylinderCapGeometry.repair(id(name), model));
                var random = Random.create(0);
                var sides = model.getQuads(null, null, random);
                assertEquals(16, sides.size());
                assertEquals(32, original.getQuads(null, null, random).size());
                var ring = new HashSet<CylinderCapGeometry.Point>();
                for (var quad : sides) {
                    int[] data = quad.getVertexData();
                    assertTrue(source.free.stream().anyMatch(q -> sameUV(q.getVertexData(), data)));
                    for (int i = 0; i < 32; i += 8) ring.add(point(data, i));
                }
                assertEquals(16, ring.size());
                for (var face : List.of(Direction.UP, Direction.DOWN)) {
                    var cap = model.getQuads(null, face, random);
                    assertEquals(8, cap.size());
                    var corners = new HashSet<CylinderCapGeometry.Point>();
                    for (var quad : cap) {
                        int[] data = quad.getVertexData();
                        for (int i = 0; i < 32; i += 8) {
                            var p = point(data, i);
                            if (i != 0) corners.add(p);
                            assertEquals(face == Direction.UP ? 1 : 0, Float.intBitsToFloat(data[i + 1]));
                            assertEquals(p.x(), (Float.intBitsToFloat(data[i + 4]) - sprite.getMinU())
                                    / (sprite.getMaxU() - sprite.getMinU()), 1.0e-6);
                            assertEquals(face == Direction.UP ? p.z() : 1 - p.z(),
                                    (Float.intBitsToFloat(data[i + 5]) - sprite.getMinV())
                                            / (sprite.getMaxV() - sprite.getMinV()), 1.0e-6);
                        }
                    }
                    assertEquals(ring, corners);
                }
                source.free.remove(0);
                var override = source.build();
                assertSame(override, CylinderCapGeometry.repair(id(name), override));
            }
        }
    }

    private static boolean sameUV(int[] a, int[] b) {
        for (int i = 0; i < 32; i += 8) if (a[i + 4] != b[i + 4] || a[i + 5] != b[i + 5]) return false;
        return true;
    }

    private static CylinderCapGeometry.Point point(int[] data, int i) {
        return new CylinderCapGeometry.Point(Float.intBitsToFloat(data[i]), Float.intBitsToFloat(data[i + 2]));
    }

    private static final class Source {
        final Sprite sprite;
        final EnumMap<Direction, List<BakedQuad>> faces = new EnumMap<>(Direction.class);
        final List<BakedQuad> free = new ArrayList<>();
        final List<String> parts = new ArrayList<>();

        Source(Sprite sprite) {
            this.sprite = sprite;
            for (Direction d : Direction.values()) faces.put(d, new ArrayList<>());
        }

        Source add(String name, int x, int y) throws IOException {
            parts.add(name + "/" + x + "/" + y);
            var rotation = ModelRotation.get(x, y);
            try (var reader = name.contains("/")
                    ? Files.newBufferedReader(Path.of("src/main/resources/assets/erydon/models/block/" + name + ".json"))
                    : new InputStreamReader(getClass().getResourceAsStream("/assets/minecraft/models/block/" + name + ".json"),
                            StandardCharsets.UTF_8)) {
                for (var e : JsonUnbakedModel.deserialize(reader).getElements()) {
                    for (var entry : e.faces.entrySet()) {
                        var face = entry.getValue();
                        var quad = new BakedQuadFactory().bake(e.from, e.to, face, sprite, entry.getKey(),
                                rotation, e.rotation, e.shade, id("block"));
                        Direction cull = face.cullFace;
                        if (cull == null) free.add(quad);
                        else faces.get(Direction.transform(rotation.getRotation().getMatrix(), cull)).add(quad);
                    }
                }
            }
            return this;
        }

        BasicBakedModel build() {
            return new BasicBakedModel(free, faces, true, true, true, sprite, null, null);
        }

        void verify(String name, boolean inventory) {
            var loader = new StoneMeshModel.Loader();
            var original = build();
            var result = loader.apply(id(name), original, inventory);
            assertNotSame(original, result, parts.toString());
            assertSame(result, loader.apply(id(name), original, inventory));
            var random = Random.create(0);
            var drawn = new HashSet<Tile>();
            for (var quad : result.getQuads(null, null, random)) checkFace(quad, null, drawn);
            for (Direction side : Direction.values()) {
                for (var quad : result.getQuads(null, side, random)) checkFace(quad, side, drawn);
            }
            assertFalse(drawn.isEmpty());
        }

        private record Tile(Direction normal, int plane, int u, int v) {}

        // Only these stock rectangular shells are authored on the sixteenth grid.
        // Inspect baked vertices, independently of the shell construction logic.
        private void checkFace(BakedQuad quad, Direction cull, HashSet<Tile> drawn) {
            assertSame(sprite, quad.getSprite());
            int[] data = quad.getVertexData();
            Direction side = quad.getFace();
            assertEquals(side, BakedQuadFactory.decodeDirection(data));
            int n = side.getAxis().ordinal();
            int u = n == 0 ? 2 : 0;
            int v = n == 1 ? 2 : 1;
            int[][] vertex = new int[4][3];
            for (int i = 0; i < 4; i++) {
                for (int axis = 0; axis < 3; axis++) {
                    float value = Float.intBitsToFloat(data[i * 8 + axis]) * 16;
                    vertex[i][axis] = Math.round(value);
                    assertEquals((float) vertex[i][axis], value, parts.toString());
                }
                assertEquals(vertex[0][n], vertex[i][n]);
            }
            int plane = vertex[0][n];
            int left = Math.min(vertex[0][u], vertex[2][u]), right = Math.max(vertex[0][u], vertex[2][u]);
            int bottom = Math.min(vertex[0][v], vertex[2][v]), top = Math.max(vertex[0][v], vertex[2][v]);
            assertTrue(left < right && bottom < top);
            boolean boundary = plane == (side.getDirection() == Direction.AxisDirection.POSITIVE ? 16 : 0);
            assertEquals(boundary && left >= 0 && bottom >= 0 && right <= 16 && top <= 16 ? side : null, cull);
            for (int x = left; x < right; x++) for (int y = bottom; y < top; y++) {
                Tile tile = new Tile(side, plane, x, y);
                if (!drawn.add(tile)) fail("Duplicate visible area " + tile + " for " + parts);
            }
            for (int i = 0; i < 4; i++) {
                float a = vertex[i][u] / 16F - Math.floorDiv(left, 16);
                float b = vertex[i][v] / 16F - Math.floorDiv(bottom, 16);
                if (side == Direction.NORTH || side == Direction.EAST) a = 1 - a;
                if (side != Direction.UP) b = 1 - b;
                assertTrue(a >= 0 && a <= 1 && b >= 0 && b <= 1);
                assertEquals(a, (Float.intBitsToFloat(data[8 * i + 4]) - sprite.getMinU())
                        / (sprite.getMaxU() - sprite.getMinU()), 1.0e-6);
                assertEquals(b, (Float.intBitsToFloat(data[8 * i + 5]) - sprite.getMinV())
                        / (sprite.getMaxV() - sprite.getMinV()), 1.0e-6);
            }
        }
    }
}
