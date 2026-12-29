package unboundtech.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.client.model.BakedMesh;
import unboundtech.common.entities.EntityHarpoon;
import unboundtech.common.entities.EntityThaumonaut;

/** Гарпун и цепь от него к ружью. */
@SideOnly(Side.CLIENT)
public class RenderHarpoon extends Render<EntityHarpoon> {

    private static final float UNIT = 1.0F / 16.0F;
    private static final double LINK = 0.17;
    private static final int LONGEST = 130;

    private BakedMesh mesh;

    public RenderHarpoon(RenderManager manager) {
        super(manager);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityHarpoon harpoon) {
        return this.mesh.texture;
    }

    /** Цепь видна, даже если сам гарпун уже за спиной. */
    @Override
    public boolean shouldRender(EntityHarpoon harpoon, ICamera camera, double x, double y, double z) {
        return true;
    }

    @Override
    public void doRender(EntityHarpoon harpoon, double x, double y, double z, float yaw, float partial) {
        if (this.mesh == null) {
            this.mesh = new BakedMesh("rift/harpoon", "rift/harpoon");
        }
        EntityThaumonaut owner = harpoon.owner();
        if (owner == null) {
            return;
        }
        Vec3d at = new Vec3d(harpoon.lastTickPosX + (harpoon.posX - harpoon.lastTickPosX) * partial,
                harpoon.lastTickPosY + (harpoon.posY - harpoon.lastTickPosY) * partial,
                harpoon.lastTickPosZ + (harpoon.posZ - harpoon.lastTickPosZ) * partial);
        Vec3d chain = owner.hand().subtract(at);
        double length = chain.length();
        float turn = (float) Math.toDegrees(MathHelper.atan2(chain.x, chain.z));
        float tilt = (float) -Math.toDegrees(Math.asin(MathHelper.clamp(chain.y / Math.max(length, 0.01),
                -1.0, 1.0)));
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + 0.1, z);
        GlStateManager.rotate(turn, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(tilt, 1.0F, 0.0F, 0.0F);   // +z теперь смотрит на ружьё
        GlStateManager.enableRescaleNormal();
        GlStateManager.scale(UNIT, UNIT, UNIT);
        this.bindEntityTexture(harpoon);
        this.mesh.bone("dart").draw(BakedMesh.SOLID);
        BakedMesh.Bone link = this.mesh.bone("link");
        for (int i = 3; i * LINK < length && i < LONGEST; i++) {
            GlStateManager.pushMatrix();
            // Провисает посередине, у обоих концов натянута.
            double part = i * LINK / length;
            GlStateManager.translate(0.0, -Math.sin(part * Math.PI) * length * 0.35, i * LINK / UNIT);
            GlStateManager.rotate(i % 2 * 90.0F, 0.0F, 0.0F, 1.0F);
            link.draw(BakedMesh.SOLID);
            GlStateManager.popMatrix();
        }
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
    }
}
