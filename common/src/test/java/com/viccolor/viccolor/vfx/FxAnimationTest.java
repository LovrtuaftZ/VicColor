// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;
import static com.viccolor.viccolor.vfx.FxTemplate.*;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class FxAnimationTest {
    private static FxCurve curve(int length, double first, double last) {
        return new FxCurve(List.of(new FxCurve.Key(0, first), new FxCurve.Key(length, last)));
    }

    @Test public void outgoingInterpolationHoldsAtInteriorKeysAndBinarySearchHandlesFractionalTicks() {
        for (var ease : FxCurve.Ease.values()) {
            var c = new FxCurve(List.of(new FxCurve.Key(0,0,ease), new FxCurve.Key(20,1), new FxCurve.Key(30,0)));
            assertEquals(0, c.at(-1), 0);
            assertEquals(ease.apply(6.25/20), c.at(6.25), 1e-12);
            assertEquals(1, c.at(20), 0);
            assertEquals(.5,c.at(25),0);
            assertEquals(0,c.at(31),0);
            assertEquals(ease,FxCurve.Ease.parse(ease.id()));
        }
        assertEquals(.333333, new FxCurve.Key(1, 1.0/3).value(), 1e-12);
        assertThrows(FxError.class, () -> new FxCurve.Key(1, Double.NaN));
        assertThrows(FxError.class, () -> FxCurve.Ease.parse("bad"));
        var c=curve(40,1,0).put(new FxCurve.Key(7,.5)).put(new FxCurve.Key(7,.3));
        assertEquals(3,c.keys().size());
        assertEquals(.3,c.at(7),0);
        assertThrows(FxError.class,()->c.move(1,new FxCurve.Key(40,.5)));
    }

    @Test public void transformsAnimateStaticRingsAndColorsMixInSeparateComponents() {
        FxSpec s = FxSpec.of(RING,"count=4 radius=2 plane=xy size=1 color=#FFFFFF");
        FxLayer layer = new FxLayer("r",4,s,Map.of("scale",curve(20,1,2),"roll",curve(20,0,180),
                "x",curve(20,0,4),"alpha",curve(20,0,1),"size",curve(20,1,.5),
                "glow",curve(20,1,3),"tint",curve(20,0xff0000,0x0000ff)),FxRepeat.ONCE);
        FxPlan plan = new FxPlan(layer);
        assertEquals(0,plan.sample(4).count());
        var f = plan.sample(14);
        assertEquals(4,f.count());
        assertEquals(2,f.x[0],1e-6);
        assertEquals(3,f.y[0],1e-6);
        assertEquals(.5,f.alpha[0],1e-6);
        assertEquals(1.125,f.size[0],1e-6);
        assertEquals(2,f.gain,1e-6);
        assertEquals(0xff800080,f.color[0]);
        assertEquals(0,plan.sample(24).x[0],1e-6);
        assertEquals(3,plan.sample(14).y[0],1e-6);
        assertEquals(0,plan.sample(84).count());
    }

    @Test public void repeatedClipsHaveNoPhantomLastGapAndNeverOverlap() {
        var l = new FxLayer("clip",5,FxSpec.of(BURST,"life=8t"),Map.of(),new FxRepeat(3,4));
        assertEquals(37,l.end());
        var p = new FxPlan(l);
        double before = p.sample(9.25).x[0];
        for (int t : new int[]{0,4,13,16,25,28,37,50}) assertEquals(0,p.sample(t).count());
        for (int t : new int[]{5,17,29}) {
            assertEquals(200,p.sample(t).count());
            assertEquals(before,p.sample(t+4.25).x[0],0);
        }
        assertFalse(new FxProject("test:clips",7,List.of(l.at(0))).inline());
        assertThrows(FxError.class, () -> new FxRepeat(1,1));
        assertThrows(FxError.class, () -> l.at(Integer.MAX_VALUE));
        assertThrows(FxError.class, () -> l.withSpec(FxSpec.of(TRAIL,"")));
        assertThrows(FxError.class, () -> new FxProject("test:repeat",7,List.of(
                new FxLayer("big",0,FxSpec.of(RING,"count=16384"),Map.of(),new FxRepeat(5,0)))));
    }

    @Test public void layerAlphaAndParticleAgeMultiplyAndSeekFollowsEmitterBirths() {
        var s = FxSpec.of(FOUNTAIN,"rate=20 emit=10t life=10t color=#FFFFFF");
        var l = new FxLayer("mist",0,s,Map.of("alpha",curve(20,0,1),"opacity",curve(10,1,0)),FxRepeat.ONCE);
        var p = new FxPlan(l);
        var f = p.sample(10);
        assertEquals(10,f.count());
        assertEquals(.05,f.alpha[0],1e-6);
        assertEquals(.5,f.alpha[9],1e-6);
        var r = l.stretch(5);
        assertEquals(5,r.curves().get("opacity").end());
        assertEquals(15,r.curves().get("alpha").end());
        assertThrows(FxError.class,()->l.withCurve(FxChannel.WIDTH,curve(10,0,1)));
        assertThrows(FxError.class,()->l.withCurve(FxChannel.OPACITY,curve(10,0,2)));
        assertThrows(FxError.class,()->l.withCurve(FxChannel.TINT,curve(10,.2,5)));
    }

    @Test public void stretchNeverDropsCrowdedKeysAndDoesNotAlterFadeTwice() {
        var c = curve(40,1,0).put(new FxCurve.Key(34,1)).put(new FxCurve.Key(39,.5));
        FxLayer l = new FxLayer("b",0,FxSpec.of(BURST,"streak=12t fade=6t"),Map.of("scale",c),FxRepeat.ONCE);
        FxLayer shortClip = l.stretch(3);
        assertEquals(4,shortClip.curves().get("scale").keys().size());
        assertEquals(3,shortClip.curves().get("scale").end());
        assertThrows(FxError.class,()->l.stretch(2));
        var fade = new FxLayer("b",0,FxSpec.of(BURST,""),Map.of("opacity",
                curve(40,1,0).put(new FxCurve.Key(34,1))),FxRepeat.ONCE);
        assertTrue(fade.modern());
        assertEquals(0,fade.spec().ticks("fade"));
        assertEquals(.5,new FxPlan(fade).sample(37).alpha[0],1e-6);
    }

    @Test public void allSurfacesKnotsAndLightningStayBoundedAndSeekableInEveryPlane() {
        for (var type : List.of(WEAVE,SILK,BOLT)) {
            for (String shape : type==BOLT ? List.of("") : type.fields().get("shape").choices()) {
                for (String plane : List.of("xy","xz","yz","view")) {
                    String params = (shape.isEmpty()?"":"shape="+shape+" ")+"plane="+plane+" reveal=8t";
                    var l = FxProject.single(FxSpec.of(type,params)).layers().get(0);
                    var p = new FxPlan(l);
                    assertEquals(0,p.sample(0).count());
                    FxFrame f=p.sample(26.75);
                    assertTrue(f.count()<=l.spec().peak());
                    double[] reference = f.x.clone();
                    int bands=0;
                    for(int i=0;i<f.count();i++){
                        assertTrue(Double.isFinite(f.x[i]+f.y[i]+f.z[i]+f.alpha[i]+f.size[i]));
                        if(f.kind[i]==FxFrame.BAND) {
                            assertTrue(i>=3);
                            assertEquals(FxFrame.EDGE,f.kind[i-1]);
                            bands++;
                        }
                    }
                    if(type==SILK) assertEquals(8*64*FxSilk.SLICES,bands);
                    p.sample(37); p.sample(2); p.sample(26.75);
                    assertArrayEquals(reference,f.x,0);
                    assertEquals(0,p.sample(l.end()).count());
                }
            }
        }
        assertThrows(FxError.class,()->FxSpec.of(SILK,"count=240 lobes=24"));
    }
}
