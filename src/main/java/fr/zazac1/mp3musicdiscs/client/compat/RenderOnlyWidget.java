package fr.zazac1.mp3musicdiscs.client.compat;
import com.mojang.blaze3d.matrix.MatrixStack;
/** Non-interactive render entry for native title/pause screens on Minecraft 1.16. */
public final class RenderOnlyWidget extends net.minecraft.client.gui.widget.Widget {
 @FunctionalInterface public interface Renderer {void render(MatrixStack pose,int x,int y,float delta);}
 private final Renderer renderer;
 public RenderOnlyWidget(Renderer renderer){super(0,0,0,0,fr.zazac1.mp3musicdiscs.Texts.empty());this.renderer=renderer;active=false;}
 @Override public void renderButton(MatrixStack pose,int x,int y,float delta){renderer.render(pose,x,y,delta);}
}
