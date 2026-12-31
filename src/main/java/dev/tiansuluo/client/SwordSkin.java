package dev.tiansuluo.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import dev.tiansuluo.Tiansuluo;
import dev.tiansuluo.TiansuluoEntity.Face;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.server.packs.resources.ResourceManager;

/** One filtered texture for the six dolls. Keep the mob and egg atlases pixel sharp. */
final class SwordSkin extends AbstractTexture {
    private static final int SIZE=1024, LEVELS=4;
    private static final Face[] FACES={Face.NORMAL,Face.SAD,Face.SCARED,Face.CRYING,Face.SOBBING};
    private static final int[] SWATCHES={311,430,490}; // ribbon, sparkle, wood
    private final Map<Face,float[]> faces=new EnumMap<>(Face.class);
    final Map<String,float[]> body=new java.util.LinkedHashMap<>();
    final float[] base,orb;
    final RenderType layer;

    SwordSkin(Map<String,float[]> tiny,Map<String,float[]> trim) {
        for (int i=0;i<FACES.length;i++) faces.put(FACES[i],remap(tiny.get("face"),i));
        tiny.forEach((name,mesh)->{
            if (!name.equals("face")) body.put(name,remap(mesh,-1));
        });
        base=remap(trim.get("base"),-1);
        orb=remap(trim.get("orb"),-1);
        var id=Tiansuluo.id("runtime/living_sword");
        Minecraft.getInstance().getTextureManager().register(id,this);
        layer=RenderType.entityCutoutNoCull(id);
    }
    float[] face(Face f) { return faces.get(f); }
    private static int x(int i) { return 16+320*(i%3); }
    private static int y(int i) { return 320+256*(i/3); }

    // Precompute UVs once, independently of which stack is currently being rendered.
    private static float[] remap(float[] mesh,int slot) {
        float[] copy=mesh.clone();
        for (int j=0;j<copy.length;j+=8) {
            float u=copy[j+3]*512, v=copy[j+4]*512;
            if (slot>=0) {
                u+=x(slot);
                v+=y(slot)-256;
            } else if (v>=274 && u>=300) {
                // Original colour chips are narrower than a mip texel at the tip.
                for (int k=0;k<SWATCHES.length;k++) if (Math.abs(SWATCHES[k]-u)<10) {
                    u=32+k*64; v=928;
                    break;
                }
            } else if (u>=110 && u<=154 && v>=71 && v<=108) {
                u=132+(u-132)*.74f;
                v=89+(v-89)*.72f;
            }
            copy[j+3]=u/SIZE;
            copy[j+4]=v/SIZE;
        }
        return copy;
    }

    @Override public void load(ResourceManager resources) throws IOException {
        try (var atlas=new NativeImage(SIZE,SIZE,true)) {
            for (int i=0;i<FACES.length;i++) {
                try (var in=resources.open(TiansuluoRenderer.texture(FACES[i]));
                     var image=NativeImage.read(in)) {
                    if (image.getWidth()!=512 || image.getHeight()!=512)
                        throw new IOException("Expected 512 x 512 Tiansuluo C texture for "+FACES[i]);
                    if (i==0) {
                        image.copyRect(atlas,0,0,0,0,512,256,false,false);
                        for (int k=0;k<SWATCHES.length;k++)
                            atlas.fillRect(64*k,896,64,64,image.getPixelRGBA(SWATCHES[k],282));
                    }
                    image.copyRect(atlas,0,256,x(i),y(i),288,256,false,false);
                }
            }
            NativeImage[] levels=MipmapGenerator.generateMipLevels(new NativeImage[]{atlas},LEVELS);
            try {
                TextureUtil.prepareImage(getId(),LEVELS,SIZE,SIZE);
                for (int i=0;i<levels.length;i++) levels[i].upload(i,0,0,false);
            } finally {
                for (int i=1;i<levels.length;i++) levels[i].close();
            }
        }
    }
    // The entity render layer normally selects nearest sampling on every bind.
    @Override public void setFilter(boolean blur,boolean mipmap) { super.setFilter(true,true); }
}
