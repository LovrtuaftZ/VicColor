package com.viccolor.viccolor.vicparticle.cpu;

/** 主线程创建只读帧，工作线程只更新分配到的索引。结束后才允许压实和回收。 */
public interface VicParticleTickGroup {
    boolean beginGroupTick();
    int liveParticleCount();
    void tickGroupParticle(int index);
    boolean endGroupTick();
    boolean isEmptyGroup();
    void releaseToPool();
}
