// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.viccolor.viccolor.vicparticle.ModelLocalVec3ArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import com.viccolor.viccolor.vicparticle.VicParticleFontArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleTextFacingEntityArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleImageArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleSequenceArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleModelArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticlePointcloudArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleTextArgumentType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/** 二级命令专用参数元数据。 */
public record VicParticleDedicatedParamDef(
        String name,
        VicParticleDedicatedParamKind kind,
        double defaultDouble,
        int defaultInt,
        String defaultString) {

    private static final double REQUIRED_DOUBLE_SENTINEL = Double.NaN;

    public static VicParticleDedicatedParamDef dbl(String name, double defaultValue) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.DOUBLE, defaultValue, 0, null);
    }

    /** 必填 double（如伤害数字），不接受可选参数的横杠占位。 */
    public static VicParticleDedicatedParamDef requiredDbl(String name) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.DOUBLE, REQUIRED_DOUBLE_SENTINEL, 0, null);
    }

    public static VicParticleDedicatedParamDef integer(String name, int defaultValue) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.INTEGER, 0d, defaultValue, null);
    }

    public static VicParticleDedicatedParamDef plane(String name, String defaultPlane) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.PLANE, 0d, 0, defaultPlane);
    }

    public static VicParticleDedicatedParamDef axis(String name, String defaultAxis) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.AXIS, 0d, 0, defaultAxis);
    }

    public static VicParticleDedicatedParamDef spin(String name, String defaultDirection) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.SPIN_DIRECTION, 0d, 0, defaultDirection);
    }

    public static VicParticleDedicatedParamDef localVec3(String name) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.LOCAL_VEC3, 0d, 0, null);
    }

    public static VicParticleDedicatedParamDef text(String name) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.TEXT, 0d, 0, null);
    }

    public static VicParticleDedicatedParamDef font(String name, String defaultFont) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.FONT, 0d, 0, defaultFont);
    }

    public static VicParticleDedicatedParamDef facingEntity(String name) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.FACING_ENTITY, 0d, 0, "-");
    }

    public static VicParticleDedicatedParamDef modelFile(String name) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.MODEL_FILE, 0d, 0, null);
    }

    public static VicParticleDedicatedParamDef pointcloudFile(String name) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.POINTCLOUD_FILE, 0d, 0, null);
    }

    public static VicParticleDedicatedParamDef imageFile(String name) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.IMAGE_FILE, 0d, 0, null);
    }

    public static VicParticleDedicatedParamDef sequenceId(String name) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.SEQUENCE_ID, 0d, 0, null);
    }

    public static VicParticleDedicatedParamDef stringRequired(String name) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.STRING, 0d, 0, null);
    }

    public static VicParticleDedicatedParamDef string(String name, String defaultValue) {
        return new VicParticleDedicatedParamDef(
                name, VicParticleDedicatedParamKind.STRING, 0d, 0, defaultValue);
    }

    public boolean required() {
        return switch (kind) {
            case TEXT, MODEL_FILE, POINTCLOUD_FILE, IMAGE_FILE, SEQUENCE_ID -> true;
            case STRING -> defaultString == null;
            case DOUBLE -> Double.isNaN(defaultDouble);
            default -> false;
        };
    }

    /** 文本类 Asset：在全局前缀中排在 {@code origin} 之后。 */
    public boolean earlyTextInPrefix() {
        if (kind == VicParticleDedicatedParamKind.TEXT && "textContent".equals(name)) {
            return true;
        }
        return kind == VicParticleDedicatedParamKind.DOUBLE && required() && "number".equals(name);
    }

    /** 文本类 Asset：{@code font} 排在 {@code textContent} 之后、{@code scale} 之前。 */
    public boolean earlyFontInPrefix() {
        return kind == VicParticleDedicatedParamKind.FONT && "font".equals(name);
    }

    /** 文本类 Asset：朝向参数紧跟 {@code font}，位于 {@code color} 之前。 */
    public boolean earlyFacingInPrefix() {
        return "facingYaw".equals(name)
                || "facingPitch".equals(name)
                || (kind == VicParticleDedicatedParamKind.FACING_ENTITY && "facingEntity".equals(name));
    }

    /** Tab 补全置顶项。 */
    public String defaultSuggestion() {
        return switch (kind) {
            case DOUBLE ->
                    required()
                            ? "123"
                            : VicParticleSuggestionUtil.formatDoubleDefault(defaultDouble);
            case INTEGER -> Integer.toString(defaultInt);
            case PLANE, AXIS, SPIN_DIRECTION, FONT, STRING, FACING_ENTITY -> defaultString;
            case LOCAL_VEC3 -> "0 0 0";
            case TEXT -> "\"Hello\"";
            case MODEL_FILE -> "dragon";
            case POINTCLOUD_FILE -> "cloud";
            case IMAGE_FILE -> "sprite.png";
            case SEQUENCE_ID -> "demo";
        };
    }

    public ArgumentType<?> argumentType() {
        return switch (kind) {
            case DOUBLE ->
                    required()
                            ? DoubleArgumentType.doubleArg(-1_000_000d, 1_000_000d)
                            : VicParticleOptionalDoubleArgumentType.doubleArg();
            case INTEGER -> VicParticleOptionalIntegerArgumentType.integer();
            case PLANE -> VicParticlePlaneArgumentType.plane();
            case AXIS -> VicParticleAxisArgumentType.axis();
            case SPIN_DIRECTION -> VicParticleSpinDirectionArgumentType.spinDirection();
            case LOCAL_VEC3 -> ModelLocalVec3ArgumentType.modelLocalVec3();
            case TEXT -> VicParticleTextArgumentType.text();
            case FONT -> VicParticleFontArgumentType.font();
            case FACING_ENTITY -> VicParticleTextFacingEntityArgumentType.facingEntity();
            case MODEL_FILE -> VicParticleModelArgumentType.modelFile();
            case POINTCLOUD_FILE -> VicParticlePointcloudArgumentType.pointcloudFile();
            case IMAGE_FILE -> VicParticleImageArgumentType.imageFile();
            case SEQUENCE_ID -> VicParticleSequenceArgumentType.sequenceId();
            case STRING -> VicParticleDedicatedStringArgumentType.stringParam();
        };
    }

    public Collection<String> examples() {
        String def = defaultSuggestion();
        return switch (kind) {
            case DOUBLE -> switch (name) {
                case "fps" -> orderedExamples(def, "20", "24", "30", "60");
                case "number" -> orderedExamples(def, "1", "5", "10", "20");
                case "alphaThreshold", "alpha", "fill", "flatten", "tension" ->
                        orderedExamples(def, "0", "0.25", "0.5", "0.75", "1");
                default -> orderedExamples(def, "1.0", "2.0", "0.5", "1.5");
            };
            case INTEGER -> switch (name) {
                case "crit", "loop", "surfaceOnly" -> orderedExamples(def, "0", "1");
                case "pixelStep", "pointStep", "rowSpacing", "colSpacing" ->
                        orderedExamples(def, "1", "2", "4", "8");
                default -> orderedExamples(def, "32", "64", "100", "200");
            };
            case PLANE -> orderedExamples(def, "xy", "xz", "yz");
            case AXIS -> orderedExamples(def, "y", "x", "z");
            case SPIN_DIRECTION -> orderedExamples(def, "cw", "ccw");
            case LOCAL_VEC3 -> orderedExamples(def, "0 0 0", "~ ~ ~", "1 0 0", "0 1 0");
            case TEXT -> orderedExamples(def, "\"Hello\"", "\"Damage!\"");
            case FONT -> orderedExamples(def, VicParticleCommandDefaults.FONT_DEFAULT);
            case FACING_ENTITY -> orderedExamples(def, "@p", "@s", "@r");
            case MODEL_FILE -> orderedExamples(def, "dragon", "my_model.obj");
            case POINTCLOUD_FILE -> orderedExamples(def, "cloud", "scan.ply");
            case IMAGE_FILE -> orderedExamples(def, "sprite.png", "icon");
            case SEQUENCE_ID -> orderedExamples(def, "demo", "intro", "viccolor:demo");
            case STRING -> orderedExamples(def, "123", "seq_01");
        };
    }

    private static List<String> orderedExamples(String def, String... values) {
        List<String> list = new ArrayList<>();
        list.add(def);
        for (String value : values) {
            if (!value.equals(def)) {
                list.add(value);
            }
        }
        return list;
    }
}
