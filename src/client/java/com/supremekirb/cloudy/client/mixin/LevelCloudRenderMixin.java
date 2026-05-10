package com.supremekirb.cloudy.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.supremekirb.cloudy.SavedCloudData.CloudState;
import com.supremekirb.cloudy.client.CloudyClient;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.phys.Vec3;

@Mixin(LevelRenderer.class)
public class LevelCloudRenderMixin {
    // For changing the cloud rendering when it's clear

    @Shadow private ClientLevel level;
    @Shadow private void addCloudsPass(
        final FrameGraphBuilder frame,
        final CloudStatus cloudStatus,
        final Vec3 cameraPosition,
        final long gameTime,
        final float partialTicks,
        final int cloudColor,
        final float cloudHeight,
        final int cloudRange
    ) {};
    
    @Redirect(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;addCloudsPass(Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;Lnet/minecraft/client/CloudStatus;Lnet/minecraft/world/phys/Vec3;JFIFI)V"))
    private void overrideCloudRender(
        LevelRenderer levelRenderer,
        FrameGraphBuilder frame,
        CloudStatus cloudStatus,
        Vec3 cameraPosition,
        long gameTime,
        float partialTicks,
        int cloudColor,
        float cloudHeight,
        int cloudRange
        ) {
            // cloudColour is ARGB32.
            // The base alpha
            int baseAlpha = (cloudColor >> 24) & 0xFF;
            // Strip the existing alpha
            cloudColor = cloudColor & 0xFFFFFF;

            // Calculate a new alpha
            // This is based on the greatest out of:
            // - The rain level (rain interpolation)
            // - Cloud interpolation (if partly->sunny or sunny->partly)
            
            // Rain level - the vanilla rain interpolation for fading in weather effects & sky colour
            float rainLevelInfluence = level.getRainLevel(1.0F);

            // Cloud interpolation - our own system
            float cloudInterpolationInfluence = 1.0F;
            
            // Make no changes if we don't have weather in this level
            if (level.canHaveWeather()) {
                if (CloudyClient.prevCloudState == CloudState.CLEAR && CloudyClient.cloudState != CloudState.CLEAR) {
                    // Going from clear to not-clear, interpolate 0 to 1
                    cloudInterpolationInfluence = 1F - CloudyClient.getCloudInterpolationF();
                }
                else if (CloudyClient.prevCloudState != CloudState.CLEAR && CloudyClient.cloudState == CloudState.CLEAR) {
                    // Going from not-clear to clear, interpolate 1 to 0
                    cloudInterpolationInfluence = CloudyClient.getCloudInterpolationF();
                }
                // Changes between partly cloudy <-> overcast don't make any difference for cloud rendering, the alpha is always maxed in this case
            }
            
            // Choose the greater of the two
            float finalAlphaFactor = Math.max(cloudInterpolationInfluence, rainLevelInfluence);

            // Calculate a new alpha based on the rain level.
            int newAlpha = (int)(finalAlphaFactor*(float)baseAlpha) & 0xFF;

            // OR back on and draw, if necessary (alpha > 0)
            cloudColor |= newAlpha << 24;
            if (newAlpha > 0) {
                addCloudsPass(frame, cloudStatus, cameraPosition, gameTime, partialTicks, cloudColor, cloudHeight, cloudRange);
            }
        }
}