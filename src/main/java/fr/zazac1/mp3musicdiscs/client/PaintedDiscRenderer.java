package fr.zazac1.mp3musicdiscs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zazac1.mp3musicdiscs.DiscPixels;
import fr.zazac1.mp3musicdiscs.DiscStacks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.world.item.ItemStack;

/** The same 256 painted voxels as the modern model, including genuinely empty pixels. */
public final class PaintedDiscRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation PIXEL = new ResourceLocation("mp3musicdiscs", "textures/item/paint_pixel.png");
    public PaintedDiscRenderer() { super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()); }
    public static void install(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
            private PaintedDiscRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {if(renderer==null) renderer=new PaintedDiscRenderer();return renderer;}
        });
    }
    @Override public void renderByItem(ItemStack stack, ItemTransforms.TransformType context, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        int[] pixels = DiscStacks.pixels(stack);
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(PIXEL));
        var pose = poses.last();
        for (int row=0;row<16;row++) for (int col=0;col<16;col++) {
            int color = pixels[row*16+col];
            if (color >>> 24 == 0) continue;
            float x=col/16f, y=(15-row)/16f, z=7.5f/16f, s=1/16f;
            face(out,pose,color,light,overlay,0,0,-1, x,y+s,z, x+s,y+s,z, x+s,y,z, x,y,z);
            face(out,pose,color,light,overlay,0,0,1, x,y,z+s, x+s,y,z+s, x+s,y+s,z+s, x,y+s,z+s);
            if (col==0 || pixels[row*16+col-1]>>>24==0) face(out,pose,color,light,overlay,-1,0,0,x,y,z,x,y,z+s,x,y+s,z+s,x,y+s,z);
            if (col==15 || pixels[row*16+col+1]>>>24==0) face(out,pose,color,light,overlay,1,0,0,x+s,y,z+s,x+s,y,z,x+s,y+s,z,x+s,y+s,z+s);
            if (row==15 || pixels[(row+1)*16+col]>>>24==0) face(out,pose,color,light,overlay,0,-1,0,x,y,z,x+s,y,z,x+s,y,z+s,x,y,z+s);
            if (row==0 || pixels[(row-1)*16+col]>>>24==0) face(out,pose,color,light,overlay,0,1,0,x,y+s,z+s,x+s,y+s,z+s,x+s,y+s,z,x,y+s,z);
        }
    }
    private static void face(VertexConsumer out, PoseStack.Pose pose, int color, int light, int overlay, float nx,float ny,float nz,float... vertices) {
        for(int i=0;i<4;i++) out.vertex(pose.pose(),vertices[i*3],vertices[i*3+1],vertices[i*3+2]).color((color>>16)&255,(color>>8)&255,color&255,(color>>>24)&255).uv(i==1||i==2?1/16f:0,i>=2?1/16f:0).overlayCoords(overlay).uv2(light).normal(pose.normal(),nx,ny,nz).endVertex();
    }
}
