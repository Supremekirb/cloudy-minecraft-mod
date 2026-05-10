package com.supremekirb.cloudy.client.mixin;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.supremekirb.cloudy.SavedCloudData.CloudState;
import com.supremekirb.cloudy.client.CloudyClient;

import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;

@Mixin(SkyRenderer.class)
public class SkyRenderMixin {
    // For rendering the sun / moon at a different brightness when it's overcast
    // TODO -- How to skip applying if the level doesn't have weather? This is fine for vanilla since the sun and moon aren't in the Nether or End, but may not be compatible with other mods.
    // (THAT SAID, the cloud status will stay at partly cloudy and never tick in this case anyway, so it's fine...?)
    private static final float OVERCAST_BRIGHTNESS_FACTOR = 0.9F; // 1F = sun/moon invisible <-> 0F = sun/moon visibility default

    @Redirect(method = "extractRenderState", at = @At(opcode = Opcodes.PUTFIELD, value = "FIELD", target = "Lnet/minecraft/client/renderer/state/level/SkyRenderState;rainBrightness:F"))
    private void OverrideRainBrightness(SkyRenderState state, float factor) {
        // `factor` is 1.0F - level.getRainLevel(partialTicks)
        // We need to modify it to also take into consideration the cloudiness & interp. value
        if (CloudyClient.cloudState == CloudState.OVERCAST && CloudyClient.prevCloudState != CloudState.OVERCAST) {
            factor = Math.clamp(factor-(1F-(CloudyClient.getCloudInterpolationF()))*OVERCAST_BRIGHTNESS_FACTOR, 0F, 1F);
        }
        else if (CloudyClient.cloudState != CloudState.OVERCAST && CloudyClient.prevCloudState == CloudState.OVERCAST) {
            factor = Math.clamp(factor-CloudyClient.getCloudInterpolationF()*OVERCAST_BRIGHTNESS_FACTOR, 0F, 1F);
        }
        state.rainBrightness = factor;
    }
}
