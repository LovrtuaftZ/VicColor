// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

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

    public void bindAll(Expression expression) {
        expression.setVariable("worldTick", worldTick);
        expression.setVariable("originX", originX);
        expression.setVariable("originY", originY);
        expression.setVariable("originZ", originZ);
        expression.setVariable("particleType", particleType);
        expression.setVariable("maxAge", maxAge);
        expression.setVariable("speedScale", speedScale);

        expression.setVariable("localT", localT);
        expression.setVariable("startX", startX);
        expression.setVariable("startY", startY);
        expression.setVariable("startZ", startZ);
        expression.setVariable("currentX", currentX);
        expression.setVariable("currentY", currentY);
        expression.setVariable("currentZ", currentZ);

        expression.setVariable("sampleRate", sampleRate);
        expression.setVariable("sampleStart", sampleStart);
        expression.setVariable("sampleEnd", sampleEnd);
        expression.setVariable("sampleStep", sampleStep);
        expression.setVariable("sampleIndex", sampleIndex);
        expression.setVariable("t_sample", t_sample);

        expression.setVariable("shapeX", shapeX);
        expression.setVariable("shapeY", shapeY);
        expression.setVariable("shapeZ", shapeZ);

        expression.setVariable("wholeOffsetX", wholeOffsetX);
        expression.setVariable("wholeOffsetY", wholeOffsetY);
        expression.setVariable("wholeOffsetZ", wholeOffsetZ);
        expression.setVariable("wholeRotX", selfRotX);
        expression.setVariable("wholeRotY", selfRotY);
        expression.setVariable("wholeRotZ", selfRotZ);
        expression.setVariable("rotCenterX", selfPivotX);
        expression.setVariable("rotCenterY", selfPivotY);
        expression.setVariable("rotCenterZ", selfPivotZ);
        expression.setVariable("selfPivotX", selfPivotX);
        expression.setVariable("selfPivotY", selfPivotY);
        expression.setVariable("selfPivotZ", selfPivotZ);
        expression.setVariable("selfRotX", selfRotX);
        expression.setVariable("selfRotY", selfRotY);
        expression.setVariable("selfRotZ", selfRotZ);
        expression.setVariable("selfRotSpeedX", selfRotSpeedX);
        expression.setVariable("selfRotSpeedY", selfRotSpeedY);
        expression.setVariable("selfRotSpeedZ", selfRotSpeedZ);
        expression.setVariable("orbitPivotX", orbitPivotX);
        expression.setVariable("orbitPivotY", orbitPivotY);
        expression.setVariable("orbitPivotZ", orbitPivotZ);
        expression.setVariable("orbitRotX", orbitRotX);
        expression.setVariable("orbitRotY", orbitRotY);
        expression.setVariable("orbitRotZ", orbitRotZ);
        expression.setVariable("orbitRotSpeedX", orbitRotSpeedX);
        expression.setVariable("orbitRotSpeedY", orbitRotSpeedY);
        expression.setVariable("orbitRotSpeedZ", orbitRotSpeedZ);
        expression.setVariable("wholeScale", wholeScale);
        expression.setVariable("wholeVelX", wholeVelX);
        expression.setVariable("wholeVelY", wholeVelY);
        expression.setVariable("wholeVelZ", wholeVelZ);
        expression.setVariable("rotSpeedX", selfRotSpeedX);
        expression.setVariable("rotSpeedY", selfRotSpeedY);
        expression.setVariable("rotSpeedZ", selfRotSpeedZ);

        expression.setVariable("groupT", groupT);
        expression.setVariable("colorR", colorR);
        expression.setVariable("colorG", colorG);
        expression.setVariable("colorB", colorB);
        expression.setVariable("colorA", colorA);
        expression.setVariable("spatialR", spatialR);
        expression.setVariable("spatialG", spatialG);
        expression.setVariable("spatialB", spatialB);
        expression.setVariable("spatialA", spatialA);
        expression.setVariable("globalR", globalR);
        expression.setVariable("globalG", globalG);
        expression.setVariable("globalB", globalB);
        expression.setVariable("globalA", globalA);
        expression.setVariable("particleScale", particleScale);
        expression.setVariable("spatialScale", spatialScale);
        expression.setVariable("globalScale", globalScale);
        expression.setVariable("pathProgress", pathProgress);
        expression.setVariable("drawProgress", drawProgress);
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
        drawProgress = source.drawProgress;
    }
}
