// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.util.Map;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.objecthunter.exp4j.Expression;

/**
 * All formula variables required by the VicColor particle specification (names and meanings must
 * match the design document exactly).
 */
@SuppressWarnings("unused") // Fields are read via exp4j binding by name
public final class VicParticleBindings {

    // 3.1 全局公共变量
    public double worldTick;
    public double originX;
    public double originY;
    public double originZ;
    public double particleType;
    public double maxAge;
    public double speedScale;

    // 3.2 /particlevic single 专属变量
    public double localT;
    public double startX;
    public double startY;
    public double startZ;
    public double currentX;
    public double currentY;
    public double currentZ;

    // 3.3.1 采样层变量
    public double sampleRate;
    public double sampleStart;
    public double sampleEnd;
    public double sampleStep;
    public double sampleIndex;
    public double t_sample;

    // 3.3.2 形状层变量
    public double shapeX;
    public double shapeY;
    public double shapeZ;

    // 3.3.3 整体变换层变量
    public double wholeOffsetX;
    public double wholeOffsetY;
    public double wholeOffsetZ;
    public double wholeRotX;
    public double wholeRotY;
    public double wholeRotZ;
    /** @deprecated 公式兼容；等同 {@link #selfPivotX} */
    public double rotCenterX;
    /** @deprecated 公式兼容；等同 {@link #selfPivotY} */
    public double rotCenterY;
    /** @deprecated 公式兼容；等同 {@link #selfPivotZ} */
    public double rotCenterZ;

    public double selfPivotX;
    public double selfPivotY;
    public double selfPivotZ;
    public double selfRotX;
    public double selfRotY;
    public double selfRotZ;
    public double selfRotSpeedX;
    public double selfRotSpeedY;
    public double selfRotSpeedZ;
    public double orbitPivotX;
    public double orbitPivotY;
    public double orbitPivotZ;
    public double orbitRotX;
    public double orbitRotY;
    public double orbitRotZ;
    public double orbitRotSpeedX;
    public double orbitRotSpeedY;
    public double orbitRotSpeedZ;
    public double wholeScale;
    public double wholeVelX;
    public double wholeVelY;
    public double wholeVelZ;
    public double rotSpeedX;
    public double rotSpeedY;
    public double rotSpeedZ;

    /** shape 模式：组生命周期时间（生成时 0，每 tick +1）。 */
    public double groupT;

    /** 最终渲染颜色（0~1），由表达式或层混合写入。 */
    public double colorR;
    public double colorG;
    public double colorB;
    public double colorA;

    /** shape 空间基底色（层 1）。 */
    public double spatialR;
    public double spatialG;
    public double spatialB;
    public double spatialA;

    /** shape 全局叠加色（层 2，依赖 groupT）。 */
    public double globalR;
    public double globalG;
    public double globalB;
    public double globalA;

    /** 粒子显示尺寸倍率（相对 spawn 时基准 quadSize）；single 为最终值，shape 为 spatial×global。 */
    public double particleScale;

    /** shape 沿曲线/形状的尺寸倍率（可用 t_sample、shapeX 等）。 */
    public double spatialScale;

    /** shape 整组随时间的尺寸倍率（可用 groupT）。 */
    public double globalScale;

    /** 沿路径/书写顺序的归一化进度 0~1（spawn 时缓存，每粒子固定）。 */
    public double pathProgress;

    /** 路径绘制动画进度 0~1（= groupT / drawDuration，每 tick 更新）。 */
    public double drawProgress;

    /** One registry for compilation, aliases and the binding list of each formula. */
    record Variable(String name, ToDoubleFunction<VicParticleBindings> reader) {
        void bind(Expression expression, VicParticleBindings values) {
            expression.setVariable(name, reader.applyAsDouble(values));
        }
    }

    static final Map<String, Variable> VARIABLES = Stream.of(
            new Variable("worldTick", b -> b.worldTick),
            new Variable("originX", b -> b.originX),
            new Variable("originY", b -> b.originY),
            new Variable("originZ", b -> b.originZ),
            new Variable("particleType", b -> b.particleType),
            new Variable("maxAge", b -> b.maxAge),
            new Variable("speedScale", b -> b.speedScale),
            new Variable("localT", b -> b.localT),
            new Variable("startX", b -> b.startX),
            new Variable("startY", b -> b.startY),
            new Variable("startZ", b -> b.startZ),
            new Variable("currentX", b -> b.currentX),
            new Variable("currentY", b -> b.currentY),
            new Variable("currentZ", b -> b.currentZ),
            new Variable("sampleRate", b -> b.sampleRate),
            new Variable("sampleStart", b -> b.sampleStart),
            new Variable("sampleEnd", b -> b.sampleEnd),
            new Variable("sampleStep", b -> b.sampleStep),
            new Variable("sampleIndex", b -> b.sampleIndex),
            new Variable("t_sample", b -> b.t_sample),
            new Variable("shapeX", b -> b.shapeX),
            new Variable("shapeY", b -> b.shapeY),
            new Variable("shapeZ", b -> b.shapeZ),
            new Variable("wholeOffsetX", b -> b.wholeOffsetX),
            new Variable("wholeOffsetY", b -> b.wholeOffsetY),
            new Variable("wholeOffsetZ", b -> b.wholeOffsetZ),
            new Variable("wholeRotX", b -> b.selfRotX),
            new Variable("wholeRotY", b -> b.selfRotY),
            new Variable("wholeRotZ", b -> b.selfRotZ),
            new Variable("rotCenterX", b -> b.selfPivotX),
            new Variable("rotCenterY", b -> b.selfPivotY),
            new Variable("rotCenterZ", b -> b.selfPivotZ),
            new Variable("selfPivotX", b -> b.selfPivotX),
            new Variable("selfPivotY", b -> b.selfPivotY),
            new Variable("selfPivotZ", b -> b.selfPivotZ),
            new Variable("selfRotX", b -> b.selfRotX),
            new Variable("selfRotY", b -> b.selfRotY),
            new Variable("selfRotZ", b -> b.selfRotZ),
            new Variable("selfRotSpeedX", b -> b.selfRotSpeedX),
            new Variable("selfRotSpeedY", b -> b.selfRotSpeedY),
            new Variable("selfRotSpeedZ", b -> b.selfRotSpeedZ),
            new Variable("orbitPivotX", b -> b.orbitPivotX),
            new Variable("orbitPivotY", b -> b.orbitPivotY),
            new Variable("orbitPivotZ", b -> b.orbitPivotZ),
            new Variable("orbitRotX", b -> b.orbitRotX),
            new Variable("orbitRotY", b -> b.orbitRotY),
            new Variable("orbitRotZ", b -> b.orbitRotZ),
            new Variable("orbitRotSpeedX", b -> b.orbitRotSpeedX),
            new Variable("orbitRotSpeedY", b -> b.orbitRotSpeedY),
            new Variable("orbitRotSpeedZ", b -> b.orbitRotSpeedZ),
            new Variable("wholeScale", b -> b.wholeScale),
            new Variable("wholeVelX", b -> b.wholeVelX),
            new Variable("wholeVelY", b -> b.wholeVelY),
            new Variable("wholeVelZ", b -> b.wholeVelZ),
            new Variable("rotSpeedX", b -> b.selfRotSpeedX),
            new Variable("rotSpeedY", b -> b.selfRotSpeedY),
            new Variable("rotSpeedZ", b -> b.selfRotSpeedZ),
            new Variable("groupT", b -> b.groupT),
            new Variable("colorR", b -> b.colorR),
            new Variable("colorG", b -> b.colorG),
            new Variable("colorB", b -> b.colorB),
            new Variable("colorA", b -> b.colorA),
            new Variable("spatialR", b -> b.spatialR),
            new Variable("spatialG", b -> b.spatialG),
            new Variable("spatialB", b -> b.spatialB),
            new Variable("spatialA", b -> b.spatialA),
            new Variable("globalR", b -> b.globalR),
            new Variable("globalG", b -> b.globalG),
            new Variable("globalB", b -> b.globalB),
            new Variable("globalA", b -> b.globalA),
            new Variable("particleScale", b -> b.particleScale),
            new Variable("spatialScale", b -> b.spatialScale),
            new Variable("globalScale", b -> b.globalScale),
            new Variable("pathProgress", b -> b.pathProgress),
            new Variable("drawProgress", b -> b.drawProgress))
            .collect(Collectors.toUnmodifiableMap(Variable::name, variable -> variable));

    public void bindAll(Expression expression) {
        for (Variable variable : VARIABLES.values()) {
            variable.bind(expression, this);
        }
    }

    /** 并行 tick 时从组级 bindings 复制快照到线程本地副本。 */
    public void copyFrom(VicParticleBindings source) {
        worldTick = source.worldTick;
        originX = source.originX;
        originY = source.originY;
        originZ = source.originZ;
        particleType = source.particleType;
        maxAge = source.maxAge;
        speedScale = source.speedScale;
        localT = source.localT;
        startX = source.startX;
        startY = source.startY;
        startZ = source.startZ;
        currentX = source.currentX;
        currentY = source.currentY;
        currentZ = source.currentZ;
        sampleRate = source.sampleRate;
        sampleStart = source.sampleStart;
        sampleEnd = source.sampleEnd;
        sampleStep = source.sampleStep;
        wholeOffsetX = source.wholeOffsetX;
        wholeOffsetY = source.wholeOffsetY;
        wholeOffsetZ = source.wholeOffsetZ;
        wholeRotX = source.wholeRotX;
        wholeRotY = source.wholeRotY;
        wholeRotZ = source.wholeRotZ;
        rotCenterX = source.rotCenterX;
        rotCenterY = source.rotCenterY;
        rotCenterZ = source.rotCenterZ;
        selfPivotX = source.selfPivotX;
        selfPivotY = source.selfPivotY;
        selfPivotZ = source.selfPivotZ;
        selfRotX = source.selfRotX;
        selfRotY = source.selfRotY;
        selfRotZ = source.selfRotZ;
        selfRotSpeedX = source.selfRotSpeedX;
        selfRotSpeedY = source.selfRotSpeedY;
        selfRotSpeedZ = source.selfRotSpeedZ;
        orbitPivotX = source.orbitPivotX;
        orbitPivotY = source.orbitPivotY;
        orbitPivotZ = source.orbitPivotZ;
        orbitRotX = source.orbitRotX;
        orbitRotY = source.orbitRotY;
        orbitRotZ = source.orbitRotZ;
        orbitRotSpeedX = source.orbitRotSpeedX;
        orbitRotSpeedY = source.orbitRotSpeedY;
        orbitRotSpeedZ = source.orbitRotSpeedZ;
        wholeScale = source.wholeScale;
        wholeVelX = source.wholeVelX;
        wholeVelY = source.wholeVelY;
        wholeVelZ = source.wholeVelZ;
        rotSpeedX = source.rotSpeedX;
        rotSpeedY = source.rotSpeedY;
        rotSpeedZ = source.rotSpeedZ;
        groupT = source.groupT;
        colorR = source.colorR;
        colorG = source.colorG;
        colorB = source.colorB;
        colorA = source.colorA;
        spatialR = source.spatialR;
        spatialG = source.spatialG;
        spatialB = source.spatialB;
        spatialA = source.spatialA;
        globalR = source.globalR;
        globalG = source.globalG;
        globalB = source.globalB;
        globalA = source.globalA;
        particleScale = source.particleScale;
        spatialScale = source.spatialScale;
        globalScale = source.globalScale;
        pathProgress = source.pathProgress;
        drawProgress = source.drawProgress;
    }
}
