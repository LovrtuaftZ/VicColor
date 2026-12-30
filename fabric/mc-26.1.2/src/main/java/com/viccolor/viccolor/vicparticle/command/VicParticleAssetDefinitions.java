// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Batch 1–2：explosion / trail / orbit / plane / curve / emitter / model / pointcloud / image / hud 二级命令元数据。 */
public final class VicParticleAssetDefinitions {

    private static final Map<String, VicParticleAssetSubStyleDef> BY_KEY = new LinkedHashMap<>();

    public static final VicParticleAssetSubStyleDef EXPLOSION_SPHERE =
            register(
                    VicParticleAssetCategory.EXPLOSION,
                    "sphere",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.integer("count", 200),
                    VicParticleDedicatedParamDef.dbl("radius", 1.0),
                    VicParticleDedicatedParamDef.dbl("speed", 1.0),
                    VicParticleDedicatedParamDef.dbl("gravity", 0.0),
                    VicParticleDedicatedParamDef.integer("life", 40),
                    VicParticleDedicatedParamDef.dbl("random", 0.2));

    public static final VicParticleAssetSubStyleDef EXPLOSION_RING =
            register(
                    VicParticleAssetCategory.EXPLOSION,
                    "ring",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.integer("count", 300),
                    VicParticleDedicatedParamDef.dbl("radius", 2.0),
                    VicParticleDedicatedParamDef.dbl("thickness", 0.15),
                    VicParticleDedicatedParamDef.dbl("speed", 0.8),
                    VicParticleDedicatedParamDef.integer("life", 50));

    public static final VicParticleAssetSubStyleDef EXPLOSION_HEART =
            register(
                    VicParticleAssetCategory.EXPLOSION,
                    "heart",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.integer("count", 400),
                    VicParticleDedicatedParamDef.dbl("size", 1.5),
                    VicParticleDedicatedParamDef.dbl("speed", 0.5),
                    VicParticleDedicatedParamDef.integer("life", 60),
                    VicParticleDedicatedParamDef.dbl("fill", 0.8));

    public static final VicParticleAssetSubStyleDef EXPLOSION_CUBE =
            register(
                    VicParticleAssetCategory.EXPLOSION,
                    "cube",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.integer("count", 200),
                    VicParticleDedicatedParamDef.dbl("size", 1.0),
                    VicParticleDedicatedParamDef.dbl("speed", 1.0),
                    VicParticleDedicatedParamDef.integer("life", 40));

    public static final VicParticleAssetSubStyleDef EXPLOSION_STAR =
            register(
                    VicParticleAssetCategory.EXPLOSION,
                    "star",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.integer("count", 300),
                    VicParticleDedicatedParamDef.dbl("size", 1.5),
                    VicParticleDedicatedParamDef.integer("points", 5),
                    VicParticleDedicatedParamDef.dbl("speed", 0.8),
                    VicParticleDedicatedParamDef.integer("life", 50));

    public static final VicParticleAssetSubStyleDef EXPLOSION_RANDOM =
            register(
                    VicParticleAssetCategory.EXPLOSION,
                    "random",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.integer("count", 200),
                    VicParticleDedicatedParamDef.dbl("radius", 1.0),
                    VicParticleDedicatedParamDef.dbl("speed", 1.0),
                    VicParticleDedicatedParamDef.dbl("spread", 0.5),
                    VicParticleDedicatedParamDef.integer("life", 40));

    public static final VicParticleAssetSubStyleDef TRAIL_RIBBON =
            register(
                    VicParticleAssetCategory.TRAIL,
                    "ribbon",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("length", 3.0),
                    VicParticleDedicatedParamDef.dbl("width", 0.3),
                    VicParticleDedicatedParamDef.integer("segments", 32),
                    VicParticleDedicatedParamDef.dbl("alpha", 1.0),
                    VicParticleDedicatedParamDef.dbl("uvScroll", 0.0));

    public static final VicParticleAssetSubStyleDef TRAIL_SMOKE =
            register(
                    VicParticleAssetCategory.TRAIL,
                    "smoke",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("length", 3.0),
                    VicParticleDedicatedParamDef.dbl("width", 0.3),
                    VicParticleDedicatedParamDef.integer("density", 32),
                    VicParticleDedicatedParamDef.dbl("fade", 0.5));

    public static final VicParticleAssetSubStyleDef TRAIL_MAGIC =
            register(
                    VicParticleAssetCategory.TRAIL,
                    "magic",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("length", 3.0),
                    VicParticleDedicatedParamDef.dbl("width", 0.3),
                    VicParticleDedicatedParamDef.dbl("twist", 2.0),
                    VicParticleDedicatedParamDef.dbl("glow", 0.5));

    public static final VicParticleAssetSubStyleDef TRAIL_LASER =
            register(
                    VicParticleAssetCategory.TRAIL,
                    "laser",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.localVec3("direction"),
                    VicParticleDedicatedParamDef.dbl("length", 10.0),
                    VicParticleDedicatedParamDef.dbl("width", 0.1),
                    VicParticleDedicatedParamDef.dbl("pulse", 0.0));

    public static final VicParticleAssetSubStyleDef TRAIL_BEAM =
            register(
                    VicParticleAssetCategory.TRAIL,
                    "beam",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.localVec3("direction"),
                    VicParticleDedicatedParamDef.dbl("length", 10.0),
                    VicParticleDedicatedParamDef.dbl("width", 0.2),
                    VicParticleDedicatedParamDef.integer("duration", 10));

    public static final VicParticleAssetSubStyleDef TRAIL_LIGHTNING =
            register(
                    VicParticleAssetCategory.TRAIL,
                    "lightning",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.localVec3("target"),
                    VicParticleDedicatedParamDef.integer("branches", 3),
                    VicParticleDedicatedParamDef.dbl("jitter", 0.4),
                    VicParticleDedicatedParamDef.integer("duration", 10));

    public static final VicParticleAssetSubStyleDef ORBIT_CIRCLE =
            register(
                    VicParticleAssetCategory.ORBIT,
                    "circle",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("radius", 1.0),
                    VicParticleDedicatedParamDef.integer("density", 64),
                    VicParticleDedicatedParamDef.plane("plane", "xy"),
                    VicParticleDedicatedParamDef.dbl("phase", 0.0));

    public static final VicParticleAssetSubStyleDef ORBIT_ORBIT =
            register(
                    VicParticleAssetCategory.ORBIT,
                    "orbit",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("radius", 1.0),
                    VicParticleDedicatedParamDef.dbl("angularSpeed", 0.1),
                    VicParticleDedicatedParamDef.dbl("height", 0.0),
                    VicParticleDedicatedParamDef.axis("axis", "y"),
                    VicParticleDedicatedParamDef.spin("direction", "cw"));

    public static final VicParticleAssetSubStyleDef ORBIT_GALAXY =
            register(
                    VicParticleAssetCategory.ORBIT,
                    "galaxy",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("radius", 2.0),
                    VicParticleDedicatedParamDef.integer("arms", 3),
                    VicParticleDedicatedParamDef.integer("density", 200),
                    VicParticleDedicatedParamDef.dbl("spin", 0.5),
                    VicParticleDedicatedParamDef.dbl("flatten", 0.3));

    public static final VicParticleAssetSubStyleDef ORBIT_DNA =
            register(
                    VicParticleAssetCategory.ORBIT,
                    "dna",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("radius", 0.5),
                    VicParticleDedicatedParamDef.dbl("pitch", 0.3),
                    VicParticleDedicatedParamDef.dbl("turns", 2.0),
                    VicParticleDedicatedParamDef.integer("density", 128));

    public static final VicParticleAssetSubStyleDef ORBIT_HELIX =
            register(
                    VicParticleAssetCategory.ORBIT,
                    "helix",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("radius", 1.0),
                    VicParticleDedicatedParamDef.dbl("pitch", 0.2),
                    VicParticleDedicatedParamDef.dbl("height", 2.0),
                    VicParticleDedicatedParamDef.dbl("turns", 2.0),
                    VicParticleDedicatedParamDef.integer("density", 64));

    public static final VicParticleAssetSubStyleDef ORBIT_INFINITY =
            register(
                    VicParticleAssetCategory.ORBIT,
                    "infinity",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("size", 1.5),
                    VicParticleDedicatedParamDef.dbl("thickness", 0.1),
                    VicParticleDedicatedParamDef.dbl("speed", 0.05),
                    VicParticleDedicatedParamDef.integer("density", 128));

    public static final VicParticleAssetSubStyleDef PLANE_SHOCKWAVE =
            register(
                    VicParticleAssetCategory.PLANE,
                    "shockwave",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("radius", 3.0),
                    VicParticleDedicatedParamDef.dbl("thickness", 0.15),
                    VicParticleDedicatedParamDef.dbl("expandSpeed", 0.8),
                    VicParticleDedicatedParamDef.integer("life", 40));

    public static final VicParticleAssetSubStyleDef PLANE_MAGIC_CIRCLE =
            register(
                    VicParticleAssetCategory.PLANE,
                    "magic_circle",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("radius", 2.0),
                    VicParticleDedicatedParamDef.dbl("thickness", 0.1),
                    VicParticleDedicatedParamDef.dbl("rotation", 0.0),
                    VicParticleDedicatedParamDef.integer("runes", 8));

    public static final VicParticleAssetSubStyleDef PLANE_WAVE =
            register(
                    VicParticleAssetCategory.PLANE,
                    "wave",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("radius", 2.5),
                    VicParticleDedicatedParamDef.dbl("amplitude", 0.2),
                    VicParticleDedicatedParamDef.dbl("frequency", 4.0),
                    VicParticleDedicatedParamDef.integer("rings", 5));

    public static final VicParticleAssetSubStyleDef PLANE_DISK =
            register(
                    VicParticleAssetCategory.PLANE,
                    "disk",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("radius", 1.5),
                    VicParticleDedicatedParamDef.dbl("thickness", 0.08),
                    VicParticleDedicatedParamDef.dbl("fill", 0.9));

    public static final VicParticleAssetSubStyleDef PLANE_RUNE =
            register(
                    VicParticleAssetCategory.PLANE,
                    "rune",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("radius", 2.0),
                    VicParticleDedicatedParamDef.integer("pattern", 6),
                    VicParticleDedicatedParamDef.dbl("rotation", 0.0));

    public static final VicParticleAssetSubStyleDef CURVE_LINE =
            register(
                    VicParticleAssetCategory.CURVE,
                    "line",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.localVec3("end"),
                    VicParticleDedicatedParamDef.integer("density", 32));

    public static final VicParticleAssetSubStyleDef CURVE_ARC =
            register(
                    VicParticleAssetCategory.CURVE,
                    "arc",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.dbl("radius", 1.0),
                    VicParticleDedicatedParamDef.dbl("startAngle", 0.0),
                    VicParticleDedicatedParamDef.dbl("endAngle", 3.141592653589793),
                    VicParticleDedicatedParamDef.plane("plane", "xy"),
                    VicParticleDedicatedParamDef.integer("density", 32));

    public static final VicParticleAssetSubStyleDef CURVE_BEZIER =
            register(
                    VicParticleAssetCategory.CURVE,
                    "bezier",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.localVec3("control1"),
                    VicParticleDedicatedParamDef.localVec3("control2"),
                    VicParticleDedicatedParamDef.localVec3("end"),
                    VicParticleDedicatedParamDef.integer("density", 32));

    public static final VicParticleAssetSubStyleDef CURVE_SPLINE =
            register(
                    VicParticleAssetCategory.CURVE,
                    "spline",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.localVec3("waypoint1"),
                    VicParticleDedicatedParamDef.localVec3("waypoint2"),
                    VicParticleDedicatedParamDef.localVec3("waypoint3"),
                    VicParticleDedicatedParamDef.integer("density", 32),
                    VicParticleDedicatedParamDef.dbl("tension", 0.5));

    public static final VicParticleAssetSubStyleDef CURVE_POLYLINE =
            register(
                    VicParticleAssetCategory.CURVE,
                    "polyline",
                    VicParticleAssetKind.SHAPE,
                    VicParticleDedicatedParamDef.localVec3("point1"),
                    VicParticleDedicatedParamDef.localVec3("point2"),
                    VicParticleDedicatedParamDef.integer("density", 32),
                    VicParticleDedicatedParamDef.dbl("closed", 0.0));

    public static final VicParticleAssetSubStyleDef EMITTER_POINT =
            register(
                    VicParticleAssetCategory.EMITTER,
                    "point",
                    VicParticleAssetKind.SINGLE,
                    VicParticleDedicatedParamDef.localVec3("start"));

    public static final VicParticleAssetSubStyleDef EMITTER_LINEAR =
            register(
                    VicParticleAssetCategory.EMITTER,
                    "linear",
                    VicParticleAssetKind.SINGLE,
                    VicParticleDedicatedParamDef.localVec3("start"),
                    VicParticleDedicatedParamDef.localVec3("velocity"));

    public static final VicParticleAssetSubStyleDef EMITTER_PROJECTILE =
            register(
                    VicParticleAssetCategory.EMITTER,
                    "projectile",
                    VicParticleAssetKind.SINGLE,
                    VicParticleDedicatedParamDef.localVec3("start"),
                    VicParticleDedicatedParamDef.localVec3("velocity"),
                    VicParticleDedicatedParamDef.dbl("gravity", 0.04));

    public static final VicParticleAssetSubStyleDef EMITTER_FOUNTAIN =
            register(
                    VicParticleAssetCategory.EMITTER,
                    "fountain",
                    VicParticleAssetKind.SINGLE,
                    VicParticleDedicatedParamDef.dbl("spread", 0.3),
                    VicParticleDedicatedParamDef.dbl("upSpeed", 1.0),
                    VicParticleDedicatedParamDef.dbl("gravity", 0.04),
                    VicParticleDedicatedParamDef.integer("rate", 1));

    public static final VicParticleAssetSubStyleDef EMITTER_CONE =
            register(
                    VicParticleAssetCategory.EMITTER,
                    "cone",
                    VicParticleAssetKind.SINGLE,
                    VicParticleDedicatedParamDef.localVec3("direction"),
                    VicParticleDedicatedParamDef.dbl("angle", 30.0),
                    VicParticleDedicatedParamDef.dbl("speed", 1.0),
                    VicParticleDedicatedParamDef.integer("rate", 1));

    public static final VicParticleAssetSubStyleDef EMITTER_SPHERE =
            register(
                    VicParticleAssetCategory.EMITTER,
                    "sphere",
                    VicParticleAssetKind.SINGLE,
                    VicParticleDedicatedParamDef.dbl("radius", 1.0),
                    VicParticleDedicatedParamDef.dbl("speed", 0.5),
                    VicParticleDedicatedParamDef.integer("rate", 1));

    public static final VicParticleAssetSubStyleDef EMITTER_BOX =
            register(
                    VicParticleAssetCategory.EMITTER,
                    "box",
                    VicParticleAssetKind.SINGLE,
                    VicParticleDedicatedParamDef.dbl("size", 1.0),
                    VicParticleDedicatedParamDef.localVec3("direction"),
                    VicParticleDedicatedParamDef.dbl("speed", 0.5),
                    VicParticleDedicatedParamDef.integer("rate", 1));

    public static final VicParticleAssetSubStyleDef EMITTER_CYLINDER =
            register(
                    VicParticleAssetCategory.EMITTER,
                    "cylinder",
                    VicParticleAssetKind.SINGLE,
                    VicParticleDedicatedParamDef.dbl("radius", 1.0),
                    VicParticleDedicatedParamDef.dbl("height", 2.0),
                    VicParticleDedicatedParamDef.axis("axis", "y"),
                    VicParticleDedicatedParamDef.dbl("speed", 0.5),
                    VicParticleDedicatedParamDef.integer("rate", 1));

    public static final VicParticleAssetSubStyleDef MODEL_STATIC =
            register(
                    VicParticleAssetCategory.MODEL,
                    "static",
                    VicParticleAssetKind.POINT_DISPLAY,
                    VicParticleDedicatedParamDef.modelFile("modelFile"),
                    VicParticleDedicatedParamDef.integer(
                            "pointStep", VicParticleCommandDefaults.MODEL_POINT_STEP),
                    VicParticleDedicatedParamDef.integer(
                            "maxPoints", VicParticleCommandDefaults.MODEL_MAX_POINTS));

    public static final VicParticleAssetSubStyleDef MODEL_ANIMATED =
            register(
                    VicParticleAssetCategory.MODEL,
                    "animated",
                    VicParticleAssetKind.POINT_DISPLAY,
                    VicParticleDedicatedParamDef.modelFile("modelFile"),
                    VicParticleDedicatedParamDef.dbl("frameRate", 24.0),
                    VicParticleDedicatedParamDef.integer("loop", 1),
                    VicParticleDedicatedParamDef.integer(
                            "pointStep", VicParticleCommandDefaults.MODEL_POINT_STEP),
                    VicParticleDedicatedParamDef.integer(
                            "maxPoints", VicParticleCommandDefaults.MODEL_MAX_POINTS));

    public static final VicParticleAssetSubStyleDef MODEL_VOXEL =
            register(
                    VicParticleAssetCategory.MODEL,
                    "voxel",
                    VicParticleAssetKind.POINT_DISPLAY,
                    VicParticleDedicatedParamDef.modelFile("modelFile"),
                    VicParticleDedicatedParamDef.dbl("voxelSize", 1.0),
                    VicParticleDedicatedParamDef.integer(
                            "pointStep", VicParticleCommandDefaults.MODEL_POINT_STEP));

    public static final VicParticleAssetSubStyleDef MODEL_MESH =
            register(
                    VicParticleAssetCategory.MODEL,
                    "mesh",
                    VicParticleAssetKind.POINT_DISPLAY,
                    VicParticleDedicatedParamDef.modelFile("modelFile"),
                    VicParticleDedicatedParamDef.integer("surfaceOnly", 0),
                    VicParticleDedicatedParamDef.integer(
                            "pointStep", VicParticleCommandDefaults.MODEL_POINT_STEP),
                    VicParticleDedicatedParamDef.integer(
                            "maxPoints", VicParticleCommandDefaults.MODEL_MAX_POINTS));

    public static final VicParticleAssetSubStyleDef POINTCLOUD_FILE =
            register(
                    VicParticleAssetCategory.POINTCLOUD,
                    "file",
                    VicParticleAssetKind.POINT_DISPLAY,
                    VicParticleDedicatedParamDef.pointcloudFile("pointcloudFile"),
                    VicParticleDedicatedParamDef.integer(
                            "pointStep", VicParticleCommandDefaults.MODEL_POINT_STEP),
                    VicParticleDedicatedParamDef.integer(
                            "maxPoints", VicParticleCommandDefaults.MODEL_MAX_POINTS));

    public static final VicParticleAssetSubStyleDef POINTCLOUD_PLY =
            register(
                    VicParticleAssetCategory.POINTCLOUD,
                    "ply",
                    VicParticleAssetKind.POINT_DISPLAY,
                    VicParticleDedicatedParamDef.pointcloudFile("plyFile"),
                    VicParticleDedicatedParamDef.integer(
                            "pointStep", VicParticleCommandDefaults.MODEL_POINT_STEP),
                    VicParticleDedicatedParamDef.integer(
                            "maxPoints", VicParticleCommandDefaults.MODEL_MAX_POINTS));

    public static final VicParticleAssetSubStyleDef POINTCLOUD_XYZ =
            register(
                    VicParticleAssetCategory.POINTCLOUD,
                    "xyz",
                    VicParticleAssetKind.POINT_DISPLAY,
                    VicParticleDedicatedParamDef.pointcloudFile("xyzFile"),
                    VicParticleDedicatedParamDef.integer(
                            "pointStep", VicParticleCommandDefaults.MODEL_POINT_STEP),
                    VicParticleDedicatedParamDef.integer(
                            "maxPoints", VicParticleCommandDefaults.MODEL_MAX_POINTS));

    public static final VicParticleAssetSubStyleDef IMAGE_SPRITE =
            register(
                    VicParticleAssetCategory.IMAGE,
                    "sprite",
                    VicParticleAssetKind.IMAGE,
                    VicParticleDedicatedParamDef.imageFile("imageFile"),
                    VicParticleDedicatedParamDef.dbl(
                            "alphaThreshold", VicParticleCommandDefaults.ALPHA_THRESHOLD),
                    VicParticleDedicatedParamDef.integer(
                            "rowSpacing", VicParticleCommandDefaults.IMAGE_ROW_SPACING),
                    VicParticleDedicatedParamDef.integer(
                            "colSpacing", VicParticleCommandDefaults.IMAGE_COL_SPACING));

    public static final VicParticleAssetSubStyleDef IMAGE_ICON =
            register(
                    VicParticleAssetCategory.IMAGE,
                    "icon",
                    VicParticleAssetKind.IMAGE,
                    VicParticleDedicatedParamDef.imageFile("imageFile"),
                    VicParticleDedicatedParamDef.dbl(
                            "alphaThreshold", VicParticleCommandDefaults.ALPHA_THRESHOLD));

    public static final VicParticleAssetSubStyleDef IMAGE_SEQUENCE =
            register(
                    VicParticleAssetCategory.IMAGE,
                    "sequence",
                    VicParticleAssetKind.IMAGE,
                    VicParticleDedicatedParamDef.sequenceId("sequenceId"),
                    VicParticleDedicatedParamDef.dbl(
                            "fps", VicParticleCommandDefaults.SEQUENCE_FPS),
                    VicParticleDedicatedParamDef.integer(
                            "loop", VicParticleCommandDefaults.SEQUENCE_LOOP));

    public static final VicParticleAssetSubStyleDef HUD_TEXT =
            register(
                    VicParticleAssetCategory.HUD,
                    "text",
                    VicParticleAssetKind.TEXT,
                    VicParticleDedicatedParamDef.text("textContent"),
                    VicParticleDedicatedParamDef.font(
                            "font", VicParticleCommandDefaults.FONT_DEFAULT),
                    VicParticleTextFacingParams.FACING_YAW,
                    VicParticleTextFacingParams.FACING_PITCH,
                    VicParticleTextFacingParams.FACING_ENTITY,
                    VicParticleDedicatedParamDef.dbl(
                            "glyphScale", VicParticleCommandDefaults.GLYPH_SCALE),
                    VicParticleDedicatedParamDef.integer(
                            "pixelStep", VicParticleCommandDefaults.PIXEL_STEP),
                    VicParticleDedicatedParamDef.dbl(
                            "charSpacing", VicParticleCommandDefaults.CHAR_SPACING),
                    VicParticleDedicatedParamDef.dbl(
                            "lineSpacing", VicParticleCommandDefaults.LINE_SPACING));

    public static final VicParticleAssetSubStyleDef HUD_FLOATING_TEXT =
            register(
                    VicParticleAssetCategory.HUD,
                    "floating_text",
                    VicParticleAssetKind.TEXT,
                    VicParticleDedicatedParamDef.text("textContent"),
                    VicParticleDedicatedParamDef.font(
                            "font", VicParticleCommandDefaults.FONT_DEFAULT),
                    VicParticleTextFacingParams.FACING_YAW,
                    VicParticleTextFacingParams.FACING_PITCH,
                    VicParticleTextFacingParams.FACING_ENTITY,
                    VicParticleDedicatedParamDef.dbl("floatHeight", 1.0),
                    VicParticleDedicatedParamDef.dbl("floatSpeed", 0.05));

    public static final VicParticleAssetSubStyleDef HUD_DAMAGE_NUMBER =
            register(
                    VicParticleAssetCategory.HUD,
                    "damage_number",
                    VicParticleAssetKind.TEXT,
                    VicParticleDedicatedParamDef.requiredDbl("number"),
                    VicParticleDedicatedParamDef.font(
                            "font", VicParticleCommandDefaults.FONT_DEFAULT),
                    VicParticleTextFacingParams.FACING_YAW,
                    VicParticleTextFacingParams.FACING_PITCH,
                    VicParticleTextFacingParams.FACING_ENTITY,
                    VicParticleDedicatedParamDef.integer("crit", 0));

    public static final VicParticleAssetSubStyleDef HUD_SUBTITLE =
            register(
                    VicParticleAssetCategory.HUD,
                    "subtitle",
                    VicParticleAssetKind.TEXT,
                    VicParticleDedicatedParamDef.text("textContent"),
                    VicParticleDedicatedParamDef.font(
                            "font", VicParticleCommandDefaults.FONT_DEFAULT),
                    VicParticleTextFacingParams.FACING_YAW,
                    VicParticleTextFacingParams.FACING_PITCH,
                    VicParticleTextFacingParams.FACING_ENTITY,
                    VicParticleDedicatedParamDef.integer("duration", 60),
                    VicParticleDedicatedParamDef.integer("fadeIn", 10),
                    VicParticleDedicatedParamDef.integer("fadeOut", 10));

    private VicParticleAssetDefinitions() {}

    private static VicParticleAssetSubStyleDef register(
            VicParticleAssetCategory category,
            String id,
            VicParticleAssetKind kind,
            VicParticleDedicatedParamDef... dedicated) {
        String key = category.id() + "/" + id;
        VicParticleAssetSubStyleDef def =
                new VicParticleAssetSubStyleDef(
                        category,
                        id,
                        kind,
                        "commands.viccolor.vicparticle." + category.id() + "." + id + "_ok",
                        dedicated);
        BY_KEY.put(key, def);
        return def;
    }

    public static Optional<VicParticleAssetSubStyleDef> find(
            VicParticleAssetCategory category, String id) {
        return Optional.ofNullable(BY_KEY.get(category.id() + "/" + id));
    }

    public static List<VicParticleAssetSubStyleDef> substylesOf(VicParticleAssetCategory category) {
        return BY_KEY.values().stream().filter(d -> d.category() == category).toList();
    }

    public static List<String> subStyleIds(VicParticleAssetCategory category) {
        return substylesOf(category).stream().map(VicParticleAssetSubStyleDef::id).toList();
    }
}
