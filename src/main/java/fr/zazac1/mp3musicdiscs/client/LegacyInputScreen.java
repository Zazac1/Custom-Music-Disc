package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.client.input.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.text.ITextComponent;

/** Routes the 1.19.2 input callbacks to the shared editor's event handlers. */
abstract class LegacyInputScreen extends fr.zazac1.mp3musicdiscs.client.compat.LegacyScreen {
    protected LegacyInputScreen(ITextComponent title) { super(title); }
    private long lastClickTime=-1000L;
    private int lastClickButton=-1;
    private double lastClickX,lastClickY;
    @Override public boolean mouseClicked(double x,double y,int button) {
        long now=net.minecraft.util.Util.getMillis();
        boolean twice=button==lastClickButton && now-lastClickTime<250L
                && Math.abs(x-lastClickX)<4 && Math.abs(y-lastClickY)<4;
        lastClickTime=now;lastClickButton=button;lastClickX=x;lastClickY=y;
        return mouseClicked(new MouseButtonEvent(x,y,button),twice);
    }
    @Override public boolean mouseReleased(double x, double y, int button) { return mouseReleased(new MouseButtonEvent(x,y,button)); }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return mouseDragged(new MouseButtonEvent(x,y,button),dx,dy); }
    @Override public boolean keyPressed(int key, int scanCode, int modifiers) { return keyPressed(new KeyEvent(key,scanCode,modifiers)); }
    @Override public boolean keyReleased(int key, int scanCode, int modifiers) { return keyReleased(new KeyEvent(key,scanCode,modifiers)); }
    @Override public boolean charTyped(char character, int modifiers) { return charTyped(new CharacterEvent(character,modifiers)); }
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) { return super.mouseClicked(e.x(),e.y(),e.button()); }
    public boolean mouseReleased(MouseButtonEvent e) { return super.mouseReleased(e.x(),e.y(),e.button()); }
    public boolean mouseDragged(MouseButtonEvent e,double dx,double dy) { return super.mouseDragged(e.x(),e.y(),e.button(),dx,dy); }
    public boolean keyPressed(KeyEvent e) { return super.keyPressed(e.key(),e.scanCode(),e.modifiers()); }
    public boolean keyReleased(KeyEvent e) { return super.keyReleased(e.key(),e.scanCode(),e.modifiers()); }
    public boolean charTyped(CharacterEvent e) { return super.charTyped((char)e.codepoint(),e.modifiers()); }
    @Override public boolean mouseScrolled(double x,double y,double vertical) {return mouseScrolled(x,y,0,vertical);}
    public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {return super.mouseScrolled(x,y,vertical);}
    public void renderBackground(fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics graphics,int x,int y,float delta) {super.renderBackground(graphics);}
}
