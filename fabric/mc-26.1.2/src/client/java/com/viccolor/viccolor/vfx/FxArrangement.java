// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxText.msg;
import static com.viccolor.viccolor.vfx.FxWidgets.*;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Multi-track director. A clip and every repeated occurrence share a single immutable layer. */
final class FxArrangement {
    private final FxStudioScreen ui;
    private final FxDraft draft;
    private final FxThumbnail[] thumbnails = new FxThumbnail[FxTemplate.MAX_LAYERS];
    private final java.util.Set<String> selection = new java.util.LinkedHashSet<>();
    private FxDocument block;
    private int blockStart, blockEnd;
    private int left, right, top, rows, first, axis, pitch, rowHeight;
    private final EditBox[] fields = new EditBox[5];
    private final String[] buffer = new String[5];
    private boolean pending, stagedSeconds;
    private FxLayer grabbed;
    private double originX;
    private int grabbedAxis;
    private boolean stretch;
    private static final String[] NAMES = {"title", "start", "life", "plays", "gap"};

    FxArrangement(FxStudioScreen ui) { this.ui = ui; draft = ui.draft; }
    void reset() { pending = false; cancelDrag(); selection.clear(); }
    void cancelDrag() { grabbed = null; block = null; }
    boolean selected(FxLayer l) { return selection.contains(l.id()); }
    int selectedCount() { return selection.size(); }

    void toggle(FxLayer l) {
        if (draft.document().locked(l.id())) throw new FxError(l.id(),"locked");
        if (!selection.remove(l.id())) selection.add(l.id());
    }
    void selectAll(boolean all) {
        selection.clear();
        if (all) for (FxLayer l : draft.project().layers()) {
            if (!draft.document().locked(l.id())) selection.add(l.id());
        }
    }
    void prepareSelection() {
        if (selection.isEmpty() && !draft.locked()) selection.add(draft.layer().id());
    }
    void batch(FxOrchestration.Action action, int delay) {
        draft.batch(draft.document(),selection,action,ui.tickAt(),delay,ui.keys.channel(),false);
        ui.keys.reset();
        ui.mutated();
    }
    boolean pending() { return pending; }

    void build() {
        int x = ui.split + 8, y = FxStudioScreen.TOP + 28, width = ui.width - x - 8;
        pitch = Math.clamp((ui.footer-y-2)/8, 17, 24);
        boolean locked = draft.locked();
        FxLayer l = draft.layer();
        if (!pending) populate(l);
        int label = Math.clamp(width * 36/100, 47, 72);
        for (int i = 0; i < NAMES.length; i++) {
            int k = i;
            var field = ui.box(x+label, y+i*pitch, width-label, buffer[i], msg("arr."+NAMES[i]));
            field.setMaxLength(i==0 ? 48 : 20);
            field.active = !locked && (i < 3 || draft.template() != FxTemplate.TRAIL);
            field.setEditable(field.active);
            field.setResponder(text -> {
                if (!pending) stagedSeconds = ui.seconds;
                buffer[k] = text;
                pending = true;
            });
            fields[i] = field;
        }
        y += 5*pitch;
        int half = (width-3)/2, third = (width-6)/3, q = (width-9)/4;
        ui.action(x,y,half,16,msg("arr.apply"),this::apply).primary().hint(msg("arr.apply_hint")).active = !locked;
        ui.action(x+half+3,y,half,16,msg("arr.after"),this::after).hint(msg("arr.after_hint")).active = !locked && draft.index()>0;
        y += pitch;
        ui.action(x,y,q,16,"↑",() -> run(() -> draft.move(-1))).hint(msg("ui.earlier")).active = !locked && draft.index()>0;
        ui.action(x+q+3,y,q,16,"↓",() -> run(() -> draft.move(1))).hint(msg("ui.later")).active = !locked && draft.index()+1<draft.project().layers().size();
        ui.action(x+(q+3)*2,y,q,16,msg("arr.dup"),() -> run(draft::duplicate)).hint(msg("arr.dup_hint"));
        ui.action(x+(q+3)*3,y,width-3*(q+3),16,msg("arr.delete"),() -> run(draft::remove)).hint(msg("ui.remove"))
                .active = !locked && draft.project().layers().size()>1;
        y += pitch;
        ui.action(x,y,third,16,msg("arr.solo"),() -> run(draft::solo)).selected(() -> draft.solo(l.id())).hint(msg("arr.solo_hint"));
        ui.action(x+third+3,y,third,16,msg("arr.hide"),() -> run(draft::mute)).selected(() -> draft.hidden(l.id())).hint(msg("arr.hide_hint"));
        ui.action(x+2*(third+3),y,width-2*(third+3),16,msg(locked?"arr.unlock":"arr.lock"),() -> run(draft::lock))
                .selected(draft::locked).hint(msg("arr.lock_hint"));
        y += pitch;
        if (y+18 < ui.footer) {
            ui.action(x,y,half,16,msg("arr.merge"),() -> ui.modal(FxDialogs.Mode.INSERT)).hint(msg("arr.merge_hint"));
            ui.action(x+half+3,y,half,16,msg("ui.add"),() -> ui.modal(FxDialogs.Mode.ADD));
        }

        top = ui.areaBottom() + 16;
        left = Math.clamp(ui.split / 4, 50, 110);
        right = ui.split - 10;
        rowHeight = ui.split >= 300 ? 16 : 14;
        rows = Math.max(1, (ui.footer-21-top-1)/rowHeight);
        follow();
        axis = horizon();
    }

    private int horizon() {
        int length = draft.project().duration();
        int step = length > 1000 ? 100 : length > 200 ? 25 : 5;
        return Math.min(FxTemplate.MAX_DURATION, Math.max(20, ((length + length/5 + step-1)/step)*step));
    }

    private void populate(FxLayer l) {
        buffer[0] = draft.document().title(l.id());
        buffer[1] = ui.formatTime(l.start());
        buffer[2] = ui.formatTime(l.spec().life());
        buffer[3] = Integer.toString(l.repeat().plays());
        buffer[4] = ui.formatTime(l.repeat().gap());
    }
    void commitPending() {
        if (!pending) return;
        int start = FxStudioScreen.parseTime(buffer[1], stagedSeconds, 0, FxTemplate.MAX_DURATION);
        int life = FxStudioScreen.parseTime(buffer[2], stagedSeconds, 1, 2400);
        int plays = Integer.parseInt(FxParam.integer("plays",1,1,16,"").normalize(buffer[3].strip()));
        int gap = FxStudioScreen.parseTime(buffer[4], stagedSeconds, 0, FxTemplate.MAX_DURATION);
        draft.arrange(buffer[0].strip(), start, life, plays, gap);
        pending = false;
        ui.mutated();
        axis = horizon();
    }
    void apply() { commitPending(); ui.refresh(); }
    private void run(Runnable f) {
        commitPending();
        f.run();
        ui.changed(false);
        ui.refresh();
    }
    private void after() {
        commitPending();
        int start = draft.project().layers().get(draft.index()-1).end();
        draft.delay(start);
        ui.seek(start);
        ui.mutated();
        ui.refresh();
    }
    void follow() {
        if (draft.index() < first) first = draft.index();
        if (draft.index() >= first+rows) first = draft.index()-rows+1;
        scroll(0);
    }
    void scroll(int delta) {
        first = Math.clamp(first+delta,0,Math.max(0,draft.project().layers().size()-rows));
    }
    private int px(int t) { return left + (int) Math.round((double) Math.clamp(t,0,axis)*(right-left)/axis); }
    private int tick(double x) { return (int) Math.round(Math.clamp((x-left)/(right-left),0,1)*axis); }
    boolean dragging() { return grabbed != null; }

    void click(double x, double y, boolean control) {
        commitPending();
        ui.unfocus();
        draft.endGesture();
        if (y < top) {
            if (x<left) ui.modal(FxDialogs.Mode.GROUP); else ui.seek(tick(x));
            return;
        }
        int index = first+(int)(y-top)/rowHeight;
        if (index>=draft.project().layers().size() || index>=first+rows) return;
        FxLayer hit = draft.project().layers().get(index);
        if (control) { prepareSelection(); toggle(hit); return; }
        if (x < left || !selected(hit)) selection.clear();
        draft.select(index);
        ui.keys.reset();
        FxLayer l = draft.layer();
        ui.refresh();
        if (x>=left && (x<px(l.start())-1 || x>px(l.end())+2)) { ui.seek(tick(x)); return; }
        if (draft.locked() || x < left) return;
        originX = x;
        grabbed = l;
        grabbedAxis = axis;
        stretch = Math.abs(x-px(l.end()))<=Math.min(5,Math.max(1,(px(l.end())-px(l.start()))/3));
        if (!stretch && selection.size()>1) {
            block = draft.document();
            blockStart = FxOrchestration.first(draft.project(),selection);
            blockEnd = 0;
            for (FxLayer item : draft.project().layers()) if (selected(item)) blockEnd=Math.max(blockEnd,item.end());
        }
    }
    void drag(double x) {
        if (grabbed == null) return;
        int delta = (int)Math.round((x-originX)*grabbedAxis/(right-left));
        if (block!=null) {
            int t = Math.clamp(blockStart+delta,0,FxTemplate.MAX_DURATION-(blockEnd-blockStart));
            draft.batch(block,selection,FxOrchestration.Action.MOVE,t,0,ui.keys.channel(),true);
            ui.seek(draft.layer().start());
            ui.mutated();
            return;
        }
        FxLayer l = grabbed;
        if (stretch) {
            int life = Math.clamp(l.spec().life()+Math.round((float)delta/l.repeat().plays()),1,2400);
            l = l.stretch(life);
        } else {
            l = l.at(Math.clamp(l.start()+delta,0,FxTemplate.MAX_DURATION-l.span()));
        }
        if (!l.equals(draft.layer())) {
            draft.replace(l, stretch ? "clip.life" : "clip.start");
            ui.seek(stretch ? l.end()-1 : l.start());
            ui.mutated();
        }
    }
    void release() {
        cancelDrag();
        draft.endGesture();
        ui.refresh();
    }

    void draw(GuiGraphicsExtractor g, int mx, int my) {
        var font=ui.typeface();
        int x=ui.split+8,y=FxStudioScreen.TOP+28;
        for (int i=0;i<fields.length;i++) {
            g.text(font,fit(font,msg("arr."+NAMES[i]).getString(),fields[i].getX()-x-6),x,y+i*pitch+4,
                    !fields[i].active?DIM:pending?ORANGE:MUTED,false);
            fieldBackground(g,fields[i],false);
        }
        int labelY=y+pitch*9+4;
        if (labelY+10<ui.footer) {
            int width=ui.width-x-8;
            g.text(font,fit(font,msg("arr.span",ui.formatTime(draft.layer().span()),ui.formatTime(draft.layer().end())).getString(),width),
                    x,labelY,AQUA,false);
            if (labelY+24<ui.footer) {
                g.text(font,fit(font,msg("arr.hint").getString(),width),x,labelY+14,MUTED,false);
                if (inside(mx,my,x,labelY+12,width,14)) g.setTooltipForNextFrame(msg("arr.hint"),mx,my);
            }
        }
        int y0=ui.areaBottom();
        g.fill(0,y0,ui.split,ui.footer-21,0xff0b1522);
        g.fill(0,y0,ui.split,y0+1,EDGE);
        String group=(first+1)+"–"+Math.min(first+rows,draft.project().layers().size())+"/"+draft.project().layers().size();
        String badge = msg("group.button").getString() + (selection.isEmpty()?"":" "+selection.size());
        if (font.width(badge)+font.width(group)+24<left) badge+="   "+group;
        g.fill(3,y0+2,left-9,top-1,inside(mx,my,0,y0,left,16)?HOVER:0xff153e41);
        g.text(font,fit(font,badge,left-15),6,y0+4,AQUA,false);
        boolean over=inside(mx,my,0,y0,ui.split,ui.footer-21-y0);
        if(over && my<top && mx<left) g.setTooltipForNextFrame(msg("group.hint"),mx,my);
        int cuts=right-left>=260 ? 5 : right-left>=155 ? 3 : 2;
        for(int i=0;i<=cuts;i++) {
            int tick=Math.round((float)axis*i/cuts);
            String label=ui.formatTime(tick);
            int xx=px(tick);
            g.fill(xx,top-2,xx+1,ui.footer-23,EDGE);
            center(g,font,label,Math.min(xx,ui.split-font.width(label)/2-2),y0+4,DIM);
        }
        boolean canSample = !dragging();
        for(int i=first;i<first+rows && i<draft.project().layers().size();i++) {
            FxLayer l=draft.project().layers().get(i);
            int yy=top+(i-first)*rowHeight;
            boolean selected=draft.index()==i, hover=over && my>=yy && my<yy+rowHeight;
            int color=FxParam.argb(l.spec().get("color")) | 0xff000000;
            boolean visible=draft.scene().shown(i), locked=draft.document().locked(l.id());
            if (!visible) color=DIM;
            if (selected || hover) g.fill(0,yy,ui.split,yy+rowHeight,selected?0xff17344a:HOVER);
            if (selected || selected(l)) g.fill(0,yy,2,yy+rowHeight,selected ? AQUA : ORANGE);
            if (selected(l)) g.fill(left-5,yy+5,left-1,yy+9,ORANGE);
            if (canSample && (thumbnails[i]==null || !thumbnails[i].matches(l))) {
                thumbnails[i] = new FxThumbnail(l);
                canSample = false;
            }
            if (thumbnails[i]!=null && (dragging() || thumbnails[i].matches(l)))
                thumbnails[i].draw(g, 5, yy+(rowHeight-FxThumbnail.N)/2, color);
            else g.fill(6,yy+3,9,yy+rowHeight-3,color);
            if (locked) g.fill(4,yy+1,8,yy+5,ORANGE);
            String label=draft.document().title(l.id());
            g.text(font,fit(font,label,left-23),20,yy+(rowHeight-8)/2,visible?TEXT:DIM,false);
            for(int j=0;j<l.repeat().plays();j++) {
                int tick=l.start()+j*l.interval();
                int a=px(tick),b=Math.max(a+1,px(tick+l.spec().duration()));
                g.fill(a,yy+2,b,yy+rowHeight-2,(selected?0x66000000:0x39000000)|(color&0xffffff));
                g.fill(a,yy+2,b,yy+3,color);
                g.fill(a,yy+2,a+1,yy+rowHeight-2,color);
                if (j==0 && b-a>47) {
                    String text=msg("type."+l.spec().template().id()).getString();
                    String span=ui.formatTime(l.spec().duration());
                    if (font.width(text)+font.width(span)+20 <= b-a) text += "  " + span;
                    g.text(font,fit(font,text,b-a-10),a+4,yy+(rowHeight-8)/2,visible?TEXT:MUTED,false);
                }
                if (selected && j==l.repeat().plays()-1)
                    g.fill(Math.max(a,b-2),yy+3,b,yy+rowHeight-3,locked?ORANGE:TEXT);
            }
            if(hover&&!dragging()) {
                String info=label+"   "+ui.formatTime(l.start())+" → "+ui.formatTime(l.end())+"   ×"+l.repeat().plays();
                String quality = "half".equals(l.spec().get("quality")) ? "half" : "full";
                g.setTooltipForNextFrame(Component.literal(info+"\n")
                        .append(msg("arr.budget",l.peak(),draft.project().peak(),FxTemplate.MAX_POINTS,msg("value."+quality)))
                        .append("\n").append(msg(locked?"error.locked":"arr.hint")),mx,my);
            }
        }
        int playhead=px(ui.tickAt());
        g.fill(playhead,top-2,playhead+1,ui.footer-22,ORANGE);
        g.fill(playhead-2,top-2,playhead+3,top,ORANGE);
        if(dragging()) g.text(font,ui.formatTime(stretch?draft.layer().end():draft.layer().start()),8,ui.areaBottom()-13,ORANGE,false);
    }
}
