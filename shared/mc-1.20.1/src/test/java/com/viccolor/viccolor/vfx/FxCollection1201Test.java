// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import org.junit.Test;

public class FxCollection1201Test {
    private final FxLibrary library = new FxLibrary(Path.of("test-library"));

    @Test public void catalogueMatchesTheEditableResourceFiles() throws Exception {
        var seen = new HashSet<String>();
        for (var item : FxLibrary.CATALOG) {
            assertTrue(item.id(), seen.add(item.id()));
            assertSame(item, FxLibrary.builtin(item.id()));
            String cover = "/assets/viccolor/textures/gui/projects/"+item.name()+".png";
            try (var in = getClass().getResourceAsStream(cover)) {
                assertNotNull(cover,in);
                var img = javax.imageio.ImageIO.read(in);
                assertNotNull(cover,img);
                assertEquals(cover,img.getWidth()*9,img.getHeight()*16);
            }
            var d = library.open(item.id()).document();
            var p = d.project();
            assertEquals(item.id(), p.layers().size(), item.layers());
            assertTrue(item.id(), p.peak() <= FxTemplate.MAX_POINTS);
            if (p.formatVersion() == 3) {
                assertEquals("silhouette", assertThrows(FxError.class,
                        () -> FxDocument.read(d.saveText().replace("\"version\": 3", "\"version\": 2"))).code());
            }
            var fit = new FxPreviewBounds(p);
            assertTrue(Double.isFinite(fit.center()));
            assertTrue(fit.distance(1) >= fit.distance(1.78));
        }
        assertEquals(seen.size(), FxLibrary.BUILTINS.size());
        assertTrue(FxLibrary.RANGES.containsAll(List.of("tiny","near","field","vista")));
        assertNull(FxLibrary.builtin("local:blush"));
    }

    @Test public void allClipsProduceVisibleFramesAtArbitrarySeekPositions() {
        for (var item : FxLibrary.CATALOG) {
            var p = library.open(item.id()).document().project();
            for (var l : p.layers()) {
                var plan = new FxPlan(l);
                boolean visible = false;
                String label = p.id() + "/" + l.id();
                for (int j = 0; j < 13; j++) {
                    double time = l.start()+l.spec().duration()*(((j*7)%13)+.5)/13;
                    if (plan.path() != null) plan.path().rehearse(l.localTime(time),l.spec().life());
                    FxFrame f = plan.sample(time);
                    assertTrue(label, f.count() <= l.peak());
                    for (int i=0; i<f.count(); i++) {
                        assertTrue(label,Double.isFinite(f.x[i]+f.y[i]+f.z[i]+f.alpha[i]+f.size[i]));
                        visible |= f.alpha[i] > .02 && f.size[i] > 0;
                    }
                }
                assertTrue(label,visible);
                assertEquals(label,0,plan.sample(l.end()).count());
            }
        }
    }

    @Test public void olderWorkKeepsItsChannelAndOnlyNewShapesRequireVersionThree() {
        for (var id : List.of("blue_burst","star_gate","solar_crown","jade_spring","comet","supernova"))
            assertEquals(id,1,library.open("studio:"+id).document().project().formatVersion());
        for (var id : List.of("morpho","orchid","polaris","tempest"))
            assertEquals(id,2,library.open("studio:"+id).document().project().formatVersion());
        for (var type : List.of(FxTemplate.WEAVE, FxTemplate.SILK)) {
            for (String shape : type.fields().get("shape").choices()) {
                var p = FxProject.single(FxSpec.of(type,"shape="+shape+" quality=half"));
                int version = List.of("heart","starpath","cross","chevron","crescent","fan","jelly","koi")
                        .contains(shape) ? 3 : 2;
                if (List.of("tesseract","arch","spire","mobius","skyline").contains(shape)) version = 4;
                assertEquals(shape,version,p.formatVersion());
                assertEquals(shape,p,FxDocument.read(new FxDocument(p).canonical()).project());
            }
        }
    }

    @Test public void cameraDistinguishesHorizontalSubjectsFromVerticalOnes() {
        FxProject pond = library.open("studio:twin_koi").document().project();
        FxProject falls = library.open("studio:cascade").document().project();
        assertTrue(new FxPreviewBounds(pond.named("local:renamed")).pitch > .7);
        var frame = new FxPreviewBounds(falls);
        assertTrue("waterfall center "+frame.center(), frame.center() > 4);
        assertTrue(new FxPreviewBounds(library.open("studio:hanabi").document().project()).center() > 5);
    }

    @Test public void groundSignalsAndLaunchSitesStayBelowThePlayersEyes() {
        for (String name : List.of("waypoint","mintwell","aegis","redzone","hoarfrost","thunderhead","hanabi","jade_spring")) {
            var project = library.open("studio:"+name).document().project();
            String command = FxViewport.front(project);
            assertEquals(command, FxViewport.front(project.named("local:copy")));
            double height = Double.parseDouble(command.split(" ")[1].substring(1));
            assertTrue(name+" "+command, height > 0 && height < .5);
        }
        var warning = library.open("studio:redzone").document().project();
        double distance = Double.parseDouble(FxViewport.front(warning).split(" ")[2].substring(1));
        assertTrue("The warning and its nine-block strike should both fit", distance >= 11 && distance < 14);
        var circle = FxProject.single(FxSpec.of(FxTemplate.WEAVE,"shape=starpath plane=xz radius=2 depth=0.04"));
        assertTrue(Double.parseDouble(FxViewport.front(circle).split(" ")[1].substring(1)) < .5);
    }

    @Test public void aSmallEmberStaysAtEyeLevelAndAHighStormHasHeadroom() {
        var lamp = library.open("studio:tealight").document().project();
        var storm = library.open("studio:thunderhead").document().project();
        double light = Double.parseDouble(FxViewport.front(lamp).split(" ")[1].substring(1));
        double sky = Double.parseDouble(FxViewport.front(storm).split(" ")[2].substring(1));
        assertTrue(light > 1.2 && light < 1.9);
        assertTrue(sky > 29 && sky < 40);
    }

    @Test public void commandUsesTheSubjectAndKeepsTheTutorialsFraming() {
        var pond = library.open("studio:twin_koi").document().project();
        var fish = FxViewport.front(pond).split(" ");
        double height = Double.parseDouble(fish[1].substring(1));
        double distance = Double.parseDouble(fish[2].substring(1));
        assertTrue(height >= .8 && height < 1.5);
        assertTrue(distance > 6 && distance < 10);
        var fire = library.open("studio:hanabi").document().project();
        double sky = Double.parseDouble(FxViewport.front(fire).split(" ")[2].substring(1));
        assertTrue("The launch and the blooms should share one view", sky > 21 && sky < 35);
        var rose = library.open("studio:blush").document().project();
        assertEquals("^ ^1.6 ^2.0", FxViewport.front(rose));
    }
}
