// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.junit.Test;

/** End-exclusive budgets, exact phase and wire compatibility are also required when scrubbing. */
public class FxProductionTest {
    private final FxLibrary library = new FxLibrary(Path.of("test-library"));

    private static FxLayer layer(String id, FxTemplate t, String args) {
        return new FxLayer(id, 0, FxSpec.of(t,args), Map.of());
    }

    @Test public void cappedViewsIncludeTinyLayersAndNeverExceedTheExactLimit() {
        assertEquals(4096, FxFieldBudget.parse("4096"));
        assertEquals(FxFieldBudget.FULL, FxFieldBudget.parse("full"));
        assertThrows(FxError.class, () -> FxFieldBudget.parse("0"));
        assertThrows(FxError.class, () -> FxFieldBudget.parse("3145729"));
        for (int cap : new int[]{4096, 65536, 262144, 1048576, FxFieldBudget.FULL}) {
            int[] sizes = {1, 33, 1048576, 19872, 5, 999998, 777};
            var blocks = new FxFieldPass.Block[sizes.length];
            int total = 0;
            for (int i=0; i<sizes.length; i++) {
                blocks[i] = new FxFieldPass.Block();
                blocks[i].visible = sizes[i];
                blocks[i].seed = i+1701;
                total += sizes[i];
            }
            assertEquals(Math.min(total, cap), FxFieldBudget.constrain(blocks, cap));
            int submitted = 0;
            for (int i=0; i<sizes.length; i++) {
                assertTrue(blocks[i].visible > 0 && blocks[i].visible <= sizes[i]);
                assertEquals(i+1701, blocks[i].seed);
                submitted += blocks[i].visible;
            }
            assertEquals(Math.min(total,cap), submitted);
        }
    }

    @Test public void stationaryIntervalsEndExactlyAtTheFirstFadeOrGap() {
        var plan = new FxPlan(layer("ring",FxTemplate.RING,"life=80t fade=12t reveal=8t copies=6 stagger=4t"));
        assertFalse(plan.steady(27.999));
        assertTrue(plan.steady(28));
        assertTrue(plan.steady(68));
        assertFalse(plan.steady(68.001));
        assertFalse(plan.steady(80));
        assertFalse(plan.steady(101));
        assertEquals(6*64, plan.sample(28).count());
        assertEquals(5*64, plan.sample(80).count());
        assertEquals(6*64, plan.sample(52).count());
        var sigil = new FxPlan(layer("dial",FxTemplate.SIGIL,"life=60t spin=0 flow=0 reveal=2t"));
        assertTrue(sigil.steady(15));
        var moving = new FxPlan(layer("dial",FxTemplate.SIGIL,"life=60t spin=1 flow=0 reveal=2t"));
        assertFalse(moving.steady(15));
        var pulse = new FxPlan(layer("wave", FxTemplate.RING, "copies=8 pulse=1.5"));
        assertFalse(pulse.steady(20));
        float glow = pulse.sample(20).gain;
        assertNotEquals(glow, pulse.sample(22).gain, .0001f);
    }

    @Test public void stagingHintsNeverOverrideEditedGeometry() {
        var doc = library.open("studio:solstice").document();
        assertSame(doc, library.open("studio:solstice").document());
        assertNotNull(FxLibrary.front(doc.project()));
        var layer = doc.project().layers().getFirst();
        var changed = doc.project().replace(0, layer.at(layer.start()+3));
        assertNull(FxLibrary.front(changed));
        assertNotEquals(FxViewport.front(doc.project()), FxViewport.front(changed));
        assertNotEquals(doc.digest(), doc.edit(changed).digest());
    }

    @Test public void everyLargeWorkSurvivesRandomAccessAndACompleteRoundTrip() {
        var failures = new java.util.ArrayList<String>();
        for (var item : FxLibrary.CATALOG) {
            try {
                FxDocument doc = library.open(item.id()).document();
                FxProject p = doc.project();
                if (p.formatVersion() != 4) continue;
                assertEquals(p, FxDocument.read(doc.canonical()).project());
                assertEquals(p, FxDocument.read(doc.saveText()).project());
                assertEquals(item.layers(),p.layers().size());
                assertTrue(p.fieldPoints() <= FxTemplate.MAX_FIELD);
                for (var l : p.layers()) {
                    var plan = new FxPlan(l);
                    for (int k=0;k<=31;k++) {
                        double t = l.start() + ((k*19)%32)*l.span()/31.;
                        FxFrame f = plan.sample(t);
                        assertTrue(f.count() <= l.peak());
                        for (int i=0; i<f.count(); i++)
                            assertTrue(Double.isFinite(f.x[i]+f.y[i]+f.z[i]+f.alpha[i]+f.size[i]));
                    }
                }
            } catch (RuntimeException e) {
                failures.add(item.id() + " " + (e instanceof FxError bad
                        ? bad.key()+"/"+bad.code()+"/"+bad.details() : e.toString()));
            }
        }
        assertTrue(failures.toString(), failures.isEmpty());
    }

    @Test public void oneDefinitionCanPlaceMoreThanThirtyTwoCopiesAndStartAtTheFinalIndex() {
        FxLayer all = layer("sparks", FxTemplate.BURST,
                "count=128 radius=0 speed=0 gravity=0 life=8t copies=256 layout=line spacing=2 stagger=2t");
        assertEquals(518, all.span());
        assertEquals(512, all.spec().peak());
        FxPlan plan = new FxPlan(all);
        for (double time : new double[] {0, 7.999, 8, 510, 514, 517.99, 518, 32, 66, 2}) {
            FxFrame f = plan.sample(time);
            int expected = 0;
            for (int i = 0; i < 256; i++) {
                if (2*i > time || time >= 2*i+8) continue;
                assertEquals(2*i-255, f.x[expected], 0);
                assertEquals(f.x[expected], f.previousX[expected], 0);
                expected += 128;
            }
            assertEquals(expected, f.count());
        }
        assertThrows(FxError.class, () -> FxSpec.of(FxTemplate.RING,"count=129 copies=256"));
        assertThrows(FxError.class, () -> FxSpec.of(FxTemplate.BURST,"count=257 copies=256 stagger=3t"));
        assertThrows(FxError.class, () -> FxSpec.of(FxTemplate.RING,"copies=256 stagger=600t"));
        assertThrows(FxError.class, () -> FxSpec.of(FxTemplate.RING,"stagger=1t"));
        assertThrows(FxError.class, () -> FxSpec.of(FxTemplate.RIFT,"copies=3"));
        assertThrows(FxError.class, () -> FxSpec.of(FxTemplate.TRAIL,"copies=3"));
    }

    @Test public void staggeredSamplesKeepBreaksAndIndependentAnimatedGain() {
        FxLayer l = layer("ribbons",FxTemplate.WEAVE,"copies=3 stagger=5t layout=wall pulse=1 life=20t reveal=6t");
        FxPlan unit = new FxPlan(FxFormation.unit(l));
        FxFrame f = new FxPlan(l).sample(13);
        FxFormation offsets = new FxFormation(l.spec());
        int k = 0;
        for (int i = 0; i < 3; i++) {
            FxFrame a = unit.sample(13 - i * 5);
            assertEquals(a.gain,f.groupGain(i),0);
            for (int q = 0; q < a.count(); q++, k++) {
                assertEquals(a.kind[q],f.kind[k]);
                assertEquals(a.x[q] + offsets.x(i),f.x[k],0);
                assertEquals(a.y[q] + offsets.y(i),f.y[k],0);
                assertEquals(a.alpha[q],f.alpha[k],0);
                assertEquals(a.color[q],f.color[k]);
            }
            assertEquals(k, f.groupEnd(i));
        }
        assertEquals(k, f.count());
    }

    @Test public void aNamedArrayIsAtomicHashPinnedAndCanRoundTripThroughThePresetEditor() {
        var saved = library.open("studio:blush");
        String hash = saved.document().digest().substring(0,12);
        var options = FxOptions.read("copies=4 layout=wall spacing=3 stagger=2t hash="+hash+" tag=opening");
        var req = FxRequest.play("studio:blush", options, () -> library);
        FxProject p = req.project();
        assertEquals(4, p.formatVersion());
        assertEquals(saved.document().project().duration()+6, p.duration());
        assertEquals(4*saved.document().project().peak(), p.peak());
        assertEquals(p, FxDocument.read(req.definition()).project());
        assertEquals("production", assertThrows(FxError.class, () -> FxDocument.read(
                req.definition().replace("\"version\":4","\"version\":3"))).code());
        var entry = FxPresetLink.read("/particlevic play studio:blush copies=4 layout=wall spacing=3 stagger=2t hash="
                + hash + " tag=opening", library);
        FxDraft draft = new FxDraft(entry.document(), entry.saved());
        assertTrue(draft.dirty());
        assertEquals(p, draft.project());
        assertTrue(draft.command("").contains("hash="+hash));
        assertTrue(draft.command("").contains("copies=4"));
        assertTrue(entry.write(draft).endsWith("tag=opening"));
        assertThrows(FxError.class, () -> FxRequest.named(entry.document(),Map.of("copies","2")));
        assertThrows(FxError.class, () -> FxRequest.named(saved.document(),Map.of("hash","000000000000","copies","4")));
        assertEquals(hash,library.open("studio:blush").document().digest().substring(0,12));
    }

    @Test public void simultaneousFieldsChargeThePeakOfAllPlaysWithHalfOpenBoundaries() {
        FxLayer a = layer("a",FxTemplate.FIELD,"count=1048576 life=20t");
        FxLayer repeated = new FxLayer("a",0,a.spec(),Map.of(),new FxRepeat(2,20));
        FxLayer b = a.named("b").at(20);
        var ok = new FxProject("local:concert", 1, List.of(repeated,b));
        assertEquals(FxTemplate.MAX_FIELD, ok.fieldPoints());
        assertEquals(8192, ok.peak());
        assertEquals(60, ok.duration());
        for (int t : new int[]{19,21}) assertEquals("field_budget",
                assertThrows(FxError.class, () -> new FxProject("local:concert", 1, List.of(repeated,b.at(t)))).code());
        FxLayer half = layer("half", FxTemplate.FIELD,"count=1048575 quality=half");
        assertEquals(524288, half.spec().fieldPoints());
        assertEquals(1048576, new FxProject("local:split", 1, List.of(half,half.named("half_b"))).fieldPoints());
        assertThrows(FxError.class, () -> FxSpec.of(FxTemplate.FIELD,"count=1048577"));
        assertThrows(FxError.class, () -> FxSpec.of(FxTemplate.FIELD,"copies=2"));
    }

    @Test public void allGlyphBooksRespectCapacityDiscontinuitiesAndSeeks() {
        for (String shape : FxTemplate.SIGIL.fields().get("shape").choices())
            for (String quality : List.of("half","full")) {
                FxLayer l = layer("dial",FxTemplate.SIGIL,"shape="+shape+" quality="+quality+
                        " lobes=16 runes=96 life=40t reveal=15t plane=yz");
                var plan = new FxPlan(l);
                for (double t : new double[]{15.5, 0, 2, 39, 4, 15.5, 40}) {
                    FxFrame f = plan.sample(t);
                    assertTrue(f.count() <= l.spec().peak());
                    if (t == 0 || t == 40) assertEquals(0, f.count());
                    for (int i=0; i<f.count(); i++) {
                        assertEquals(0, f.x[i],0);
                        if (f.kind[i] == FxFrame.LINE) assertTrue(i>0 && f.kind[i-1]!=FxFrame.POINT);
                    }
                }
            }
    }

    @Test public void softwareFieldIsAStablePrefixAndMatchesItsPackedPose() {
        for (String shape : FxTemplate.FIELD.fields().get("shape").choices()) {
            for (String plane : List.of("xy","xz","yz","view")) {
                FxLayer l = layer("field", FxTemplate.FIELD,"shape="+shape+" plane="+plane+
                        " count=1048576 reveal=20t noise=2 seed=-2147483648 size=.06")
                        .withCurve(FxChannel.Y, new FxCurve(List.of(new FxCurve.Key(0,1),new FxCurve.Key(12,4))));
                FxProject p = new FxProject("local:galaxy",7,List.of(l));
                var scene = new FxScene(p,new FxClock(p.duration(),0,0,false),Vec3.ZERO,true,null);
                var layer = scene.layers.getFirst();
                FxField field = layer.plan.field();
                assertTrue(field.at(10));
                assertEquals(524288, field.visible);
                FxFrame f = layer.sample(10);
                assertEquals(2048,f.count());
                double last = f.y[101];
                f = layer.sample(83.875);
                assertEquals(FxTemplate.FIELD_PREVIEW,f.count());
                double bound = field.bound(0,0);
                for (int i=0; i<f.count(); i++)
                    assertTrue(f.x[i]*f.x[i]+f.y[i]*f.y[i]+f.z[i]*f.z[i] <= bound*bound);
                assertEquals(last, layer.sample(10).y[101], 0);
                var block = new FxFieldPass.Block();
                block.set(field, layer, .25, 1, -10, new Matrix3f(), .001f, false);
                var bytes = ByteBuffer.allocate(FxFieldPass.BYTES).order(ByteOrder.nativeOrder());
                block.write(bytes);
                assertEquals(FxFieldPass.BYTES,bytes.position());
                assertEquals(.25,bytes.getFloat(48),0);
                assertEquals(field.pose.y(0,0,0)+1,bytes.getFloat(52),1e-6);
                assertEquals(-10,bytes.getFloat(56),0);
                assertEquals(field.shape,bytes.getInt(64));
                assertEquals(Integer.MIN_VALUE,bytes.getInt(68));
                assertEquals(524288,bytes.getInt(72));
                assertFalse(field.at(300));
                assertEquals(0,field.visible);
            }
        }
    }
}
