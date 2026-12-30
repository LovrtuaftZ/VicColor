// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 轻量 OBJ 解析（顶点、UV、三角面、mtllib / map_Kd）。 */
public final class VicParticleObjParser {

    private VicParticleObjParser() {}

    public record Triangle(int v0, int v1, int v2, int uv0, int uv1, int uv2, String material) {}

    public record ParsedObj(
            List<double[]> vertices,
            List<double[]> uvs,
            List<Triangle> triangles,
            Map<String, float[]> materialDiffuse,
            Map<String, Path> materialTextures) {}

    public static ParsedObj parse(Path objFile) throws Exception {
        Path baseDir = objFile.getParent() != null ? objFile.getParent() : Path.of(".");
        List<double[]> vertices = new ArrayList<>();
        List<double[]> uvs = new ArrayList<>();
        List<Triangle> triangles = new ArrayList<>();
        Map<String, float[]> materialDiffuse = new HashMap<>();
        Map<String, Path> materialTextures = new HashMap<>();
        String currentMaterial = "";

        try (BufferedReader reader = Files.newBufferedReader(objFile, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\\s+");
                if (parts.length == 0) {
                    continue;
                }
                String op = parts[0];
                switch (op) {
                    case "v" -> {
                        if (parts.length >= 4) {
                            vertices.add(
                                    new double[] {
                                        Double.parseDouble(parts[1]),
                                        Double.parseDouble(parts[2]),
                                        Double.parseDouble(parts[3])
                                    });
                        }
                    }
                    case "vt" -> {
                        if (parts.length >= 3) {
                            uvs.add(
                                    new double[] {
                                        Double.parseDouble(parts[1]), Double.parseDouble(parts[2])
                                    });
                        }
                    }
                    case "usemtl" -> {
                        if (parts.length >= 2) {
                            currentMaterial = parts[1];
                        }
                    }
                    case "mtllib" -> {
                        if (parts.length >= 2) {
                            Path mtl = baseDir.resolve(parts[1]);
                            if (Files.isRegularFile(mtl)) {
                                parseMtl(mtl, baseDir, materialDiffuse, materialTextures);
                            }
                        }
                    }
                    case "f" -> addFace(parts, vertices.size(), uvs.size(), triangles, currentMaterial);
                    default -> {}
                }
            }
        }
        return new ParsedObj(vertices, uvs, triangles, materialDiffuse, materialTextures);
    }

    private static void addFace(
            String[] parts,
            int vertexCount,
            int uvCount,
            List<Triangle> triangles,
            String material) {
        if (parts.length < 4) {
            return;
        }
        int[] v = new int[parts.length - 1];
        int[] vt = new int[parts.length - 1];
        for (int i = 1; i < parts.length; i++) {
            String[] seg = parts[i].split("/");
            v[i - 1] = parseIndex(seg[0], vertexCount);
            vt[i - 1] = seg.length > 1 && !seg[1].isEmpty() ? parseIndex(seg[1], uvCount) : -1;
        }
        for (int i = 1; i < v.length - 1; i++) {
            triangles.add(new Triangle(v[0], v[i], v[i + 1], vt[0], vt[i], vt[i + 1], material));
        }
    }

    private static int parseIndex(String token, int count) {
        int idx = Integer.parseInt(token);
        if (idx < 0) {
            idx = count + idx + 1;
        }
        return idx - 1;
    }

    private static void parseMtl(
            Path mtlFile,
            Path baseDir,
            Map<String, float[]> diffuse,
            Map<String, Path> textures)
            throws Exception {
        String current = "";
        try (BufferedReader reader = Files.newBufferedReader(mtlFile, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("newmtl ")) {
                    current = line.substring(7).trim();
                    continue;
                }
                if (current.isEmpty()) {
                    continue;
                }
                if (line.startsWith("Kd ")) {
                    String[] p = line.split("\\s+");
                    if (p.length >= 4) {
                        diffuse.put(
                                current,
                                new float[] {
                                    Float.parseFloat(p[1]),
                                    Float.parseFloat(p[2]),
                                    Float.parseFloat(p[3]),
                                    1f
                                });
                    }
                } else if (line.toLowerCase(Locale.ROOT).startsWith("map_kd ")) {
                    String tex = line.substring(6).trim();
                    if (tex.startsWith("\"") && tex.endsWith("\"")) {
                        tex = tex.substring(1, tex.length() - 1);
                    }
                    Path resolved = baseDir.resolve(tex.replace('\\', '/'));
                    if (Files.isRegularFile(resolved)) {
                        textures.put(current, resolved);
                    }
                }
            }
        }
    }
}
