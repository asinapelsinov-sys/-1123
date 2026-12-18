package com.example.simine.client;

import com.example.simine.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Молот: в инвентаре / на земле / в рамке - 2D-спрайт, в руке - 3D-модель.
 * Выбор делаем здесь, потому что в версии 1.21.1 модель предмета не зависит от режима отображения.
 */
public class HammerItemRenderer implements BuiltinItemRendererRegistry.DynamicItemRenderer {

    @Override
    public void render(ItemStack stack, ItemDisplayContext mode, PoseStack poseStack,
                       MultiBufferSource buffer, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        boolean flat = mode == ItemDisplayContext.GUI
                || mode == ItemDisplayContext.GROUND
                || mode == ItemDisplayContext.FIXED;

        ItemStack modelStack = new ItemStack(flat ? ModItems.HAMMER_ICON : ModItems.HAMMER_MODEL);

        poseStack.pushPose();
        // ItemRenderer сдвигает позу на -0.5 перед вызовом спец-рендера - возвращаем обратно
        poseStack.translate(0.5F, 0.5F, 0.5F);
        mc.getItemRenderer().renderStatic(modelStack, mode, light, overlay, poseStack, buffer, mc.level, 0);
        poseStack.popPose();
    }
}
