package com.spilmpns.outcast.client.gui;

import com.spilmpns.outcast.client.PhoneHistory;
import com.spilmpns.outcast.client.OutcastClient;
import com.spilmpns.outcast.client.PhonePhotoCapture;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.Identifier;
import java.util.List;

public final class PhoneScreen extends Screen {
    private static final int ACCENT = 0xFFFFC928, PANEL = 0xFF0D1118, CARD = 0xFF1B222D;
    private static final int CARD_HEIGHT = 124, CARD_GAP = 7;
    private boolean showingNews;
    private boolean showingBob;
    private boolean showingTests;
    private int scrollOffset;
    public PhoneScreen() { super(Text.literal("OUTCAST SOCIAL")); }

    @Override protected void applyBlur(float delta) {}

    private int phoneWidth() { return MathHelper.clamp((int)(width / 6.0), 150, 210); }
    private int phoneHeight() { return MathHelper.clamp((int)(height * 0.62), 250, 390); }
    private int left() { return (width - phoneWidth()) / 2; }
    private int top() { return (height - phoneHeight()) / 2; }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0x9903070C);
        int x=left(), y=top(), w=phoneWidth(), h=phoneHeight();
        rounded(ctx,x-3,y+3,w+6,h+6,21,0x66000000);
        rounded(ctx,x,y,w,h,19,0xFF05070A);
        rounded(ctx,x+3,y+3,w-6,h-6,16,PANEL);
        rounded(ctx,x+w/2-22,y+8,44,6,3,0xFF030508);
        ctx.drawText(textRenderer,"OUTCAST",x+12,y+13,0xFFFFD34D,false);
        ctx.drawText(textRenderer,"●",x+w-23,y+12,0xFF65D68A,false);
        ctx.fill(x+12,y+27,x+w-12,y+28,0xFF303946);
        if (showingBob) renderBob(ctx,x,y,w,h);
        else if (showingTests) renderTests(ctx,x,y,w,h,mouseX,mouseY);
        else if (!showingNews) renderHome(ctx,x,y,w,h,mouseX,mouseY);
        else renderFeed(ctx,x,y,w,h);
        rounded(ctx,width/2-17,y+h-11,34,3,2,0xFF9BA4AF);
        super.render(ctx,mouseX,mouseY,delta);
    }

    private void renderHome(DrawContext c,int x,int y,int w,int h,int mx,int my) {
        c.drawText(textRenderer,"СОЦСЕТЬ МОБОВ",x+12,y+43,0xFF9AA7B7,false);
        c.drawText(textRenderer,"ТЕСТЫ",x+w-48,y+43,ACCENT,false);
        drawWrapped(c,"Изгойская хроника — фото, обсуждения и новости.",x+12,y+61,w-24,11,0xFFFFFFFF,3);
        int tx=x+12, tw=w-24, th=OutcastClient.hasBobInvite()?62:88;
        int ty=OutcastClient.hasBobInvite()?y+80:y+(h-88)/2+8;
        boolean hover=mx>=tx&&mx<=tx+tw&&my>=ty&&my<=ty+th;
        rounded(c,tx,ty,tw,th,11,hover?0xFF303B4A:CARD);
        rounded(c,tx+10,ty+10,30,30,15,ACCENT);
        c.drawCenteredTextWithShadow(textRenderer,Text.literal("O"),tx+25,ty+20,0xFF111820);
        drawWrapped(c,"ИЗГОЙСКАЯ ЛЕНТА",tx+10,ty+(th==62?25:47),tw-20,11,0xFFFFFFFF,2);
        c.drawText(textRenderer,"Открыть →",tx+10,ty+th-16,ACCENT,false);
        c.drawText(textRenderer,"ПОСТОВ: "+PhoneHistory.getPosts().size(),x+12,y+h-30,0xFF687687,false);
        if (OutcastClient.hasBobInvite()) {
            int by = y + 150;
            rounded(c,tx,by,tw,66,10,0xFF392027);
            rounded(c,tx+9,by+9,34,34,17,0xFFB63B36);
            // Bob is rendered as a villager NPC; use the actual vanilla villager head-face UV
            // instead of a placeholder letter so the tile shows a portrait.
            c.drawTexture(Identifier.ofVanilla("textures/entity/villager/villager.png"),
                tx+12,by+10,28,32,8,8,8,10,64,64);
            c.drawText(textRenderer,"Боб",tx+50,by+12,0xFFFFB6A8,false);
            c.drawText(textRenderer,"Новое сообщение",tx+50,by+27,0xFFE6D9D9,false);
            c.drawText(textRenderer,"Открыть",tx+50,by+44,0xFFFFC5A8,false);
        }
    }

    private void renderTests(DrawContext c,int x,int y,int w,int h,int mx,int my) {
        c.drawText(textRenderer,"‹",x+11,y+36,ACCENT,false);
        c.drawText(textRenderer,"ТЕСТ СЦЕН",x+30,y+39,0xFFFFFFFF,false);
        drawWrapped(c,"Запуск игровых событий вручную",x+12,y+61,w-24,11,0xFF9AA7B7,2);
        String[] labels={"ПЛОЩАДЬ ПОЗОРА","УРОК","СЦЕНА НА КРЫШЕ"};
        for(int i=0;i<3;i++){ int by=y+88+i*48; boolean hover=mx>=x+12&&mx<=x+w-12&&my>=by&&my<=by+38;
            rounded(c,x+12,by,w-24,38,8,hover?0xFF344354:CARD);
            c.drawCenteredTextWithShadow(textRenderer,Text.literal(labels[i]),x+w/2,by+14,0xFFFFD34D); }
        c.drawCenteredTextWithShadow(textRenderer,Text.literal("Запуск на сервере"),x+w/2,y+h-30,0xFF7F8C9B);
    }

    private void renderBob(DrawContext c,int x,int y,int w,int h) {
        c.drawText(textRenderer,"‹",x+11,y+36,ACCENT,false);
        c.drawText(textRenderer,"СООБЩЕНИЕ ОТ БОБА",x+30,y+39,0xFFFFFFFF,false);
        int messageHeight = Math.max(72, h - 145);
        rounded(c,x+12,y+60,w-24,messageHeight,9,CARD);
        int messageLines = Math.max(1, (messageHeight - 22) / 12);
        drawWrapped(c,OutcastClient.getBobMessage(),x+22,y+72,w-44,12,0xFFE9EDF2,messageLines);
        if (OutcastClient.isBobChoicePhase()) {
            int bw=(w-34)/2, by=y+h-69;
            rounded(c,x+12,by,bw,40,8,0xFF315C86);
            rounded(c,x+22+bw,by,bw,40,8,0xFF34414E);
            c.drawCenteredTextWithShadow(textRenderer,Text.literal("iPhone 17"),x+12+bw/2,by+15,0xFFFFFFFF);
            c.drawCenteredTextWithShadow(textRenderer,Text.literal("Samsung"),x+22+bw+bw/2,by+15,0xFFFFFFFF);
        } else {
            c.drawText(textRenderer,"Встретимся на крыше школы.",x+14,y+h-52,ACCENT,false);
        }
    }

    private void renderFeed(DrawContext c,int x,int y,int w,int h) {
        c.drawText(textRenderer,"‹",x+11,y+36,ACCENT,false);
        drawWrapped(c,"ИЗГОЙСКАЯ ЛЕНТА",x+29,y+39,w-40,10,0xFFFFFFFF,2);
        c.drawText(textRenderer,"ПОСТЫ И ФОТОГРАФИИ",x+12,y+60,0xFF8C9AAA,false);
        c.fill(x+12,y+72,x+w-12,y+73,0xFF35404D);

        int areaTop=y+80, areaBottom=y+h-24, areaHeight=areaBottom-areaTop;
        int cardW=w-24;
        List<PhoneHistory.Post> posts=PhoneHistory.getPosts();
        int photos=PhonePhotoCapture.getPhotos().size();
        int count=posts.size();
        int visible=Math.max(1,(areaHeight+CARD_GAP)/(CARD_HEIGHT+CARD_GAP));
        int max=Math.max(0,count-visible);
        scrollOffset=MathHelper.clamp(scrollOffset,0,max);
        if(posts.isEmpty()){
            c.drawCenteredTextWithShadow(textRenderer,Text.literal("Лента пока пуста"),width/2,
                areaTop+Math.max(0,(areaHeight-textRenderer.fontHeight)/2),0xFF9AA7B7);
            return;
        }

        int end=count-scrollOffset;
        int shown=Math.min(visible,end);
        int start=end-shown;
        int contentHeight=shown*CARD_HEIGHT+Math.max(0,shown-1)*CARD_GAP;
        int firstY=areaTop+Math.max(0,(areaHeight-contentHeight)/2);

        for(int row=0;row<shown;row++){
            int i=end-1-row;
            PhoneHistory.Post post=posts.get(i);
            int cy=firstY+row*(CARD_HEIGHT+CARD_GAP);
            rounded(c,x+12,cy,cardW,CARD_HEIGHT,8,CARD);
            String author=post.author().isBlank()?"Житель":post.author();
            int avatarColor=0xFF000000 | (author.hashCode() & 0x00FFFFFF);
            rounded(c,x+18,cy+7,20,20,10,avatarColor);
            String initials=author.substring(0,Math.min(1,author.length())).toUpperCase();
            c.drawCenteredTextWithShadow(textRenderer,Text.literal(initials),x+28,cy+13,0xFFFFFFFF);
            c.drawText(textRenderer,author,x+44,cy+8,0xFFFFD34D,false);
            c.drawText(textRenderer,"@"+author.toLowerCase().replace(" ","_"),x+44,cy+19,0xFF7F8C9B,false);
            drawWrapped(c,post.message(),x+18,cy+34,cardW-12,10,0xFFE6EAF0,3);
            if(!post.photoFile().isBlank()) {
                PhonePhotoCapture.Photo photo = PhonePhotoCapture.getPhoto(post.photoFile());
                if (photo != null) {
                    int imageW = cardW - 20;
                    int imageH = Math.min(42, Math.max(26, imageW * photo.height() / Math.max(1, photo.width())));
                    c.drawTexture(photo.texture(), x+18, cy+75, imageW, imageH,
                        0.0F, 0.0F, photo.width(), photo.height(), photo.width(), photo.height());
                } else {
                    c.drawText(textRenderer,"▧ ФОТО НЕ НАЙДЕНО",x+18,cy+82,0xFFE6A56D,false);
                }
            }
        }
        c.drawText(textRenderer,"ЛИСТАЙ КОЛЁСИКОМ • ФОТО: "+photos,x+13,y+h-19,0xFF687687,false);
    }

    private void drawWrapped(DrawContext c,String value,int x,int y,int maxWidth,int lineHeight,int color,int maxLines) {
        var lines=textRenderer.wrapLines(Text.literal(value),Math.max(1,maxWidth));
        for(int i=0;i<Math.min(maxLines,lines.size());i++) c.drawText(textRenderer,lines.get(i),x,y+i*lineHeight,color,false);
    }

    private static void rounded(DrawContext c,int x,int y,int width,int height,int radius,int color) {
        int r=Math.min(radius,Math.min(width,height)/2);
        for(int row=0;row<height;row++){
            int inset=0;
            if(row<r){double dy=r-row-0.5;inset=r-(int)Math.sqrt(Math.max(0.0,r*r-dy*dy));}
            else if(row>=height-r){double dy=row-(height-r)+0.5;inset=r-(int)Math.sqrt(Math.max(0.0,r*r-dy*dy));}
            c.fill(x+inset,y+row,x+width-inset,y+row+1,color);
        }
    }

    @Override
    public boolean mouseClicked(double mx,double my,int button) {
        if(button!=0)return super.mouseClicked(mx,my,button);
        int x=left(),y=top(),w=phoneWidth(),h=phoneHeight();
        if (showingTests) {
            if (mx>=x+7&&mx<=x+27&&my>=y+30&&my<=y+57) { showingTests=false; return true; }
            for(int i=0;i<3;i++){ int by=y+88+i*48; if(mx>=x+12&&mx<=x+w-12&&my>=by&&my<=by+38){ OutcastClient.testScene(i); return true; } }
            return true;
        }
        if (showingBob) {
            if (mx>=x+7&&mx<=x+27&&my>=y+30&&my<=y+57) { showingBob=false; return true; }
            if (OutcastClient.isBobChoicePhase()) {
                int bw=(w-34)/2, by=y+h-69;
                if (my>=by&&my<=by+40&&mx>=x+12&&mx<=x+12+bw) { OutcastClient.chooseBobPhone(true); return true; }
                if (my>=by&&my<=by+40&&mx>=x+22+bw&&mx<=x+22+2*bw) { OutcastClient.chooseBobPhone(false); return true; }
            }
            return true;
        }
        if (OutcastClient.hasBobInvite() && mx>=x+12&&mx<=x+w-12&&my>=y+150&&my<=y+216) { showingBob=true; return true; }
        if(!showingNews){
            if(mx>=x+w-66&&mx<=x+w-10&&my>=y+34&&my<=y+55){showingTests=true;return true;}
            int tx=x+12, tw=w-24, th=OutcastClient.hasBobInvite()?62:88;
            int ty=OutcastClient.hasBobInvite()?y+80:y+(h-88)/2+8;
            if(mx>=tx&&mx<=tx+tw&&my>=ty&&my<=ty+th){showingNews=true;scrollOffset=0;return true;}
        }
        else if(mx>=x+7&&mx<=x+27&&my>=y+30&&my<=y+57){showingNews=false;return true;}
        return super.mouseClicked(mx,my,button);
    }

    @Override
    public boolean mouseScrolled(double mx,double my,double horizontal,double vertical) {
        if(showingNews){
            int visible=Math.max(1,(phoneHeight()-104+CARD_GAP)/(CARD_HEIGHT+CARD_GAP));
            int max=Math.max(0,PhoneHistory.getPosts().size()-visible);
            scrollOffset=MathHelper.clamp(scrollOffset+(vertical<0?1:-1),0,max);
            return true;
        }
        return super.mouseScrolled(mx,my,horizontal,vertical);
    }
    @Override public boolean shouldPause(){return false;}
}
