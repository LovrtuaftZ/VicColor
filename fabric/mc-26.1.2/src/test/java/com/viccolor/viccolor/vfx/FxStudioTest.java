// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;
import static com.viccolor.viccolor.vfx.FxTemplate.*;
import com.viccolor.viccolor.vicparticle.VicParticleTestSupport;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FxStudioTest extends VicParticleTestSupport {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private FxLibrary library() { return new FxLibrary(temp.getRoot().toPath()); }
    private static FxDraft draft(FxTemplate type, String args) {
        return new FxDraft(new FxDocument(FxProject.single(FxSpec.of(type,args))), null);
    }
    private static FxCurve c(double from, double to) {
        return new FxCurve(List.of(new FxCurve.Key(0,from,FxCurve.Ease.SMOOTH),new FxCurve.Key(40,to)));
    }

    @Test public void savingOnExitReleasesTheSceneThatWasActuallyBound() {
        FxDraft d = draft(RING, "count=75");
        assertTrue(d.edit("count", "96"));
        FxScene original = d.scene();
        original.inWorld = true;
        var binding = new FxStudioScreen.PreviewBinding();
        int before = FxClient.scenes().length;
        try {
            binding.bind(original);
            assertSame(original, FxClient.preview());
            assertEquals(before + 1, FxClient.scenes().length);
            d.save(library(), "local:final", null);
            assertNotSame(original, d.scene());
            binding.release();
            assertNull(FxClient.preview());
            assertEquals(before, FxClient.scenes().length);
            assertEquals(96, library().open("local:final").document().project().layers().getFirst().spec().integer("count"));
        } finally {
            binding.release();
        }
    }

    @Test public void removingAnOlderStudioCannotDropANewerPreview() {
        var first = new FxStudioScreen.PreviewBinding();
        var second = new FxStudioScreen.PreviewBinding();
        var newer = draft(BURST, "").scene();
        try {
            first.bind(draft(RING, "").scene());
            second.bind(newer);
            first.release();
            assertSame(newer, FxClient.preview());
            second.release();
            second.release();
            assertNull(FxClient.preview());
        } finally {
            first.release();
            second.release();
        }
    }

    @Test public void directCommandsEditWithoutExecutingOrLosingPlacementAndTag() {
        String s="/particlevic play burst at ^ ^1.6 ^8 seed=33 tag=\"星火 2\" fade=0.3s";
        FxPresetLink p=FxPresetLink.read(s,library());
        var d=new FxDraft(p.document(),p.saved());
        assertEquals(s,p.write(d));
        assertTrue(d.edit("color","#296EFF"));
        assertEquals("/particlevic play burst at ^ ^1.6 ^8 fade=0.3s color=#296EFF seed=33 tag=\"星火 2\"",p.write(d));
        assertTrue(d.document().saveText().contains("original"));
        assertFalse(d.document().canonical().contains("original"));
        d.setCurve(FxChannel.SCALE,c(0,1),false);
        assertEquals("save_first",assertThrows(FxError.class,()->p.write(d)).code());
        d.save(library(),"local:edit",null);
        assertTrue(p.write(d).startsWith("/particlevic play local:edit at ^ ^1.6 ^8 hash="));
        assertEquals(d.project(),FxPresetLink.read(p.write(d),library()).document().project());
        assertEquals("digest",assertThrows(FxError.class,()->FxPresetLink.read(
                "particlevic play local:edit hash=aaaaaaaaaaaa",library())).code());
        for(String bad:List.of("particlevic play ring at ^ 1 2","particlevic play ring at ^ ^ ^2oops",
                "particlevic play ring\nparticlevic clear","execute run particlevic play ring","particlevic clear"))
            assertThrows(FxError.class,()->FxPresetLink.read(bad,library()));
    }

    @Test public void existingLocalProjectPinsAreStable() throws Exception {
        for (var e : Map.of("polar_gate","4e23d9f803f0","eclipse","f7c6e8320789").entrySet()) {
            var path = Path.of("../../../../examples/projects/local/" + e.getKey() + ".vfx.json");
            FxDocument doc = FxDocument.read(Files.readString(path));
            assertTrue(doc.canonical().startsWith("{\"version\":1,"));
            assertEquals(e.getValue(),doc.digest().substring(0,12));
            assertEquals(doc.digest(), FxDocument.read(doc.saveText()).digest());
        }
    }

    @Test public void editableFadeDoesNotCollapseOrCompoundWhenReopened() {
        FxDraft d = draft(BURST,"fade=6t seed=902 color=#3895FF");
        d.expandFade();
        assertEquals(3,d.layer().curves().get("opacity").keys().size());
        assertEquals(0,d.layer().spec().ticks("fade"));
        assertEquals(.5,d.scene().layers.getFirst().sample(37).alpha[0],1e-6);
        d.setCurve(FxChannel.TINT,c(0xffffff,0x123456),false);
        d.setCurve(FxChannel.YAW,c(-300,240),false);
        d.arrange("冰花",7,40,3,6);
        d.save(library(),"local:flower",null);
        var saved = library().open("local:flower");
        assertTrue(d.document().sameContent(saved.document()));
        assertEquals(3,saved.document().project().layers().getFirst().curves().size());
        String text = saved.document().canonical();
        assertTrue(text.startsWith("{\"version\":2,"));
        assertFalse(text.contains("冰花"));
        assertTrue(text.contains("#123456"));
        assertTrue(text.contains("smooth"));
        assertTrue(d.command("").contains(" hash="));
        assertEquals(d.project(),FxDocument.read(text).project());
        assertEquals(139,d.project().duration());
        assertEquals(902,d.layer().spec().seed());
        for (String bad : List.of(text.replace("smooth","freeze"),text.replace("#123456","#0"),
                text.replace("\"version\":2","\"version\":1"), text.replace("\"plays\":3","\"plays\":0"),
                text.replace("\"gap\":\"6t\"","\"gap\":\"-1t\""))) {
            assertNotEquals(text,bad);
            assertThrows(FxError.class,()->FxDocument.read(bad));
        }
    }

    @Test public void locksVisibilityAndUndoDoNotMutateServerLayers() {
        var d=draft(RING,"");
        d.duplicate();
        d.lock();
        d.mute();
        assertFalse(d.edit("radius","5"));
        assertThrows(FxError.class, d::remove);
        assertThrows(FxError.class, ()->d.delay(17));
        assertFalse(d.scene().shown(1));
        assertTrue(d.scene().shown(0));
        d.solo();
        assertTrue(d.scene().shown(1));
        assertFalse(d.scene().shown(0));
        assertEquals(2,FxDocument.read(d.document().canonical()).project().layers().size());
        assertFalse(d.document().canonical().contains("lock"));
        assertTrue(d.document().saveText().contains("x-viccolor-lock"));
        d.undo();
        assertFalse(d.locked());
        d.undo();
        assertEquals(1,d.project().layers().size());
        assertTrue(d.scene().shown(0));
        assertFalse(d.dirty());
        d.redo();d.redo();
        assertTrue(d.locked());
    }

    @Test public void deleteAndReuseAnIdCannotResurrectExtensionsButExplicitCopiesKeepThem() {
        var doc=FxDocument.read("""
            {"version":1,"id":"local:forest","original":"old root","layers":[
            {"id":"main","template":"burst"},
            {"id":"ring1","template":"ring","original":"old layer","x-vendor":[1,2,null]}]}
            """);
        var d=new FxDraft(doc,null);
        d.select(1);
        d.remove();
        d.add(RING);
        assertEquals("ring1",d.layer().id());
        assertFalse(d.document().saveText().contains("old layer"));
        assertTrue(d.document().saveText().contains("old root"));
        assertTrue(d.dirty());
        d.undo(); d.undo();
        assertFalse(d.dirty());
        d.duplicate();
        assertEquals("ring1_2",d.layer().id());
        assertEquals(3,d.document().saveText().split("old layer").length);
        d.insert(doc,24);
        assertEquals(5,d.project().layers().size());
        assertEquals(24,d.layer().start());
        assertEquals(4,d.document().saveText().split("old layer").length);
        assertTrue(FxDocument.read(d.document().saveText()).sameContent(d.document()));
        assertFalse(d.document().canonical().contains("x-vendor"));
    }

    @Test public void failedGestureIsAtomicAndOneDragIsOneUndoStep() {
        var d=draft(BURST,"");
        var initial=d.document();
        for(int i=0;i<12;i++) d.setCurve(FxChannel.ALPHA,c(1,i/13.0),true);
        d.endGesture();
        var before=d.document();
        assertThrows(FxError.class, ()->d.setCurve(FxChannel.ALPHA,c(1,2),true));
        assertThrows(FxError.class, ()->d.arrange("A",7199,40,2,0));
        assertSame(before,d.document());
        d.undo();
        assertSame(initial,d.document());
        d.redo();
        assertSame(before,d.document());
        assertTrue(d.document().sameContent(FxDocument.read(d.document().saveText())));
        assertFalse(d.edit("life","0.33s"));
        assertThrows(FxError.class,()->d.load(initial,null));
        assertSame(before,d.document());
        d.resetInvalid();
        assertNull(d.error());
    }

    @Test public void reachIsAnInverseControlWithExactSixDecimalBoundsAndNoNewWireField() {
        var d = draft(BURST, "radius=0.123456 speed=0.1");
        String control = FxBurstReach.KEY;
        for (var type : values()) assertFalse(type.fields().containsKey(control));
        assertEquals("0.223456", d.input(control));
        assertTrue(d.edit(control, "4"));
        assertEquals("3.876544", d.input("speed"));
        assertEquals("3.876544", d.layer().spec().get("speed"));
        assertFalse(d.document().saveText().contains(control));
        assertFalse(d.command("").contains(control));
        d.endGesture();
        assertFalse(d.edit(control, "0.123455"));
        assertEquals(control, d.error().key());
        assertFalse(d.edit(control, "64.123457"));
        assertEquals("3.876544", d.layer().spec().get("speed"));
        assertTrue(d.edit(control, "64.123456"));
        assertEquals("64", d.input("speed"));
        d.undo();
        assertEquals("4", d.input(control));
        assertTrue(d.edit("speed", ".25"));
        assertEquals("0.373456", d.input(control));
        assertTrue(d.edit("radius", "1"));
        assertEquals("1.25", d.input(control));
        assertFalse(draft(BOLT, "").edit(control, "1"));
    }

    @Test public void restoredInvalidInputIsLocalAndCannotOverwriteExternalChanges() throws Exception {
        var d=draft(BURST,"");
        d.save(library(),"local:base",null);
        d.setCurve(FxChannel.Y,c(0,4),false);
        d.edit("life","bad");
        var box=new FxRecovery(temp.getRoot().toPath().resolve("studio/drafts"));
        box.store(d,FxChannel.Y);
        box.detach();
        FxRecovery.flushAll();
        assertFalse(box.failed());
        assertEquals(1,box.list().size());
        var snapshot=box.read(box.list().getFirst().file());
        assertEquals(FxChannel.Y,snapshot.channel());
        assertEquals("bad",snapshot.input().get("life"));
        assertTrue(snapshot.doc().sameContent(d.document()));
        assertTrue(snapshot.baseline().sameContent(library().open("local:base").document()));
        assertThrows(FxError.class,()->box.read("../file"));
        var r=draft(RING,"");
        r.recover(snapshot);
        assertTrue(r.dirty());
        assertNotNull(r.error());
        assertEquals("life", r.error().key());
        assertFalse(r.document().sameContent(r.baseline()));
        assertTrue(r.baseline().sameContent(r.saved().document()));
        assertFalse(r.canRedo());
        assertTrue(r.edit("life","40t"));
        String id="local:base";
        var other=library().save(library().open(id).document().lock("main",true),library().open(id).revision());
        assertThrows(FxError.class,()->r.save(library(),id,other.revision()));
        r.save(library(),"local:rescued",null);
        assertFalse(r.dirty());
        assertTrue(library().open(id).document().locked("main"));
        box.store(d,FxChannel.Y);
        box.clear();
        box.detach();
        FxRecovery.flushAll();
        assertEquals(1,box.list().size());
    }

    @Test public void aMaterialChangePreservesTheAuthoredScaleOfAnOutline() {
        var charm = draft(WEAVE,"shape=heart radius=.63 size=.109");
        for (var look : FxLook.values()) {
            look.apply(charm);
            assertEquals(.109,charm.layer().spec().number("size"),1e-9);
        }
    }

    @Test public void looksStayEditableAndAllNewControlsRoundTripInEachTemplate() {
        for(FxTemplate type : values()) {
            var d=draft(type,"");
            for(FxLook look:FxLook.values()) {
                look.apply(d);
                var snapshot=d.document();
                assertEquals(snapshot.project(),FxDocument.read(snapshot.canonical()).project());
                assertTrue(snapshot.sameContent(FxDocument.read(snapshot.saveText())));
                assertNotEquals("rod",d.layer().spec().get("material"));
            }
        }
    }
}
