// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.joml.Matrix3f;
import org.junit.Test;

public class FxDirectorTest {
    private static FxDraft draft() {
        var c = new FxCurve(List.of(new FxCurve.Key(0,0,FxCurve.Ease.SINE),new FxCurve.Key(40,4)));
        var t = FxSpec.of(FxTemplate.BURST,"life=40t");
        var a = new FxLayer("a",10,t,Map.of("x",c),new FxRepeat(2,5));
        var b = new FxLayer("b",40,FxSpec.of(FxTemplate.SILK,"life=7s"),Map.of("yaw",c),FxRepeat.ONCE);
        var z = new FxLayer("z",12,t,Map.of());
        return new FxDraft(new FxDocument(new FxProject("local:sequence",7,List.of(a,b,z))),null);
    }

    @Test public void movementIsLocalAndUndoableForAWholeGesture() {
        var d=draft();
        var before=d.project();
        var drag=new FxTranslate(d.layer(),75,50,100,new Matrix3f(),0,10,100);
        assertEquals(20,drag.tick());
        assertEquals(d.layer(),drag.at(50,100,false));
        for (int i=1; i<=20; i++) d.replace(drag.at(50+i,85,true),"drag");
        d.endGesture();
        var c=d.layer().curves();
        assertEquals(4,c.get("x").at(20),.001);
        assertEquals(1.5,c.get("y").at(20),.001);
        assertEquals(0,c.get("y").at(0),0);
        assertEquals(FxCurve.Ease.SINE,c.get("x").keys().getFirst().ease());
        assertFalse(c.containsKey("z"));
        d.undo();
        assertEquals(before,d.project());
        assertFalse(d.canUndo());
        assertEquals("off_clip",assertThrows(FxError.class,
                ()->new FxTranslate(d.layer(),52,0,0,new Matrix3f(),0,10,100)).code());
    }

    @Test public void movementUsesInverseCameraRotationAndBounds() {
        var l=draft().project().layers().get(1);
        var drag=new FxTranslate(l,40,0,0,new Matrix3f().rotationY((float)Math.PI/2),0,10,100);
        var z=drag.at(20,0,false).curves().get("z");
        assertEquals(2,z.at(0),.001);
        assertEquals(64,drag.at(10000,0,false).curves().get("z").at(0),0);
        assertEquals(FxChannel.Z,drag.main());
    }

    @Test public void batchPreservesTimingAndRejectsPartialEdits() {
        var d=draft();
        var pick=Set.of("b","a");
        var before=d.document();
        d.batch(before,pick,FxOrchestration.Action.SERIES,1,4,null,false);
        assertEquals(1,d.layer().start());
        assertEquals(90,d.project().layers().get(1).start());
        assertEquals(12,d.project().layers().get(2).start());
        d.undo();
        assertEquals(before.project(),d.project());
        d.batch(before,pick,FxOrchestration.Action.MOTION,0,0,null,false);
        var b=d.project().layers().get(1);
        assertEquals(140,b.curves().get("x").end());
        assertEquals(40,b.curves().get("yaw").end());
        d.undo();
        assertThrows(FxError.class,()->d.batch(before,pick,FxOrchestration.Action.MOVE,7120,0,null,false));
        assertEquals(before.project(),d.project());
        for(int i=0; i<5; i++) d.batch(before,pick,FxOrchestration.Action.MOVE,100+i,0,null,true);
        assertEquals(134,d.project().layers().get(1).start());
        d.endGesture();d.undo();
        assertEquals(before.project(),d.project());
        d.select(1);d.lock();
        assertEquals("locked",assertThrows(FxError.class,()->d.batch(d.document(),pick,
                FxOrchestration.Action.STAGGER,15,16,null,false)).code());
        assertEquals(before.project(),d.project());
    }

    @Test public void thumbnailsUseIndependentPlansAndFitTheSmallGrid() {
        for(var t:FxTemplate.values()){
            var layer=FxProject.single(FxSpec.of(t,"")).layers().getFirst();
            var image=new FxThumbnail(layer);
            assertTrue(image.matches(layer.at(3)));
            int bits=0;
            for(int j=0;j<FxThumbnail.N;j++){
                assertTrue(image.row(j)>=0 && image.row(j)<(1<<FxThumbnail.N));
                bits+=Integer.bitCount(image.row(j));
            }
            assertTrue(t.id(),bits>1);
        }
    }

    @Test public void cinematicFramesRemainReachableByTheExportedCommand() {
        var library=new FxLibrary(java.nio.file.Path.of("unused"));
        for(String name:List.of("orchid","polaris","tempest","morpho")){
            var doc=library.open("studio:"+name).document();
            String[] pos=FxViewport.front(doc.project()).split(" ");
            assertTrue(name,Double.parseDouble(pos[2].substring(1))<24);
            for(FxLayer l:doc.project().layers()){
                var plan=new FxPlan(l);
                for(double t=0;t<=doc.project().duration();t+=.5){
                    assertTrue(plan.sample(t).count()<=l.spec().peak());
                }
            }
        }
    }
}
