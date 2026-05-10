package com.supremekirb.cloudy.client.mixin;

import java.util.Set;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.supremekirb.cloudy.SavedCloudData.CloudState;
import com.supremekirb.cloudy.client.CloudyClient;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.ARGB;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.attribute.modifier.ColorModifier;
import net.minecraft.world.attribute.modifier.FloatModifier;
import net.minecraft.world.attribute.modifier.FloatWithAlpha;
import net.minecraft.world.timeline.Timelines;

@Mixin(ClientLevel.class)
public class LevelEnvironmentAttributeMixin {
    // For rendering the sky darker when it's overcast

    // Same as rain, except for bees in hives (we're clientside so it might not do much anyway?)
    private static final EnvironmentAttributeMap OVERCAST = EnvironmentAttributeMap.builder()
        .modify(EnvironmentAttributes.SKY_COLOR, ColorModifier.BLEND_TO_GRAY, new ColorModifier.BlendToGray(0.6F, 0.75F))
        .modify(EnvironmentAttributes.FOG_COLOR, ColorModifier.MULTIPLY_RGB, ARGB.colorFromFloat(1.0F, 0.5F, 0.5F, 0.6F))
        .modify(EnvironmentAttributes.CLOUD_COLOR, ColorModifier.BLEND_TO_GRAY, new ColorModifier.BlendToGray(0.24F, 0.5F))
        .modify(EnvironmentAttributes.SKY_LIGHT_LEVEL, FloatModifier.ALPHA_BLEND, new FloatWithAlpha(4.0F, 0.3125F))
        .modify(EnvironmentAttributes.SKY_LIGHT_COLOR, ColorModifier.ALPHA_BLEND, ARGB.color(0.3125F, Timelines.NIGHT_SKY_LIGHT_COLOR))
        .modify(EnvironmentAttributes.SKY_LIGHT_FACTOR, FloatModifier.ALPHA_BLEND, new FloatWithAlpha(0.24F, 0.3125F))
        .set(EnvironmentAttributes.STAR_BRIGHTNESS, 0.0F)
        .modify(EnvironmentAttributes.SUNRISE_SUNSET_COLOR, ColorModifier.MULTIPLY_ARGB, ARGB.colorFromFloat(1.0F, 0.5F, 0.5F, 0.6F))
        .build();

    private static final Set<EnvironmentAttribute<?>> WEATHER_ATTRIBUTES = OVERCAST.keySet();

    private static void addCloudyLayers(final ClientLevel level, final EnvironmentAttributeSystem.Builder builder) {
        for (EnvironmentAttribute<?> attribute : WEATHER_ATTRIBUTES) {
            addLayer(level, builder, attribute);
        }
    }

    private static <Value> void addLayer(
        final ClientLevel level,
        final EnvironmentAttributeSystem.Builder builder, final EnvironmentAttribute<Value> attribute
    ) {
        // Skip this if the level doesn't do weather
        if (level.canHaveWeather()) {
            builder.addTimeBasedLayer(attribute, (result, cacheTickId) -> {
                EnvironmentAttributeMap.Entry<Value, ?> overcastEntry = OVERCAST.get(attribute);
                float factor = 0F;
                if (overcastEntry != null) {
                    if (CloudyClient.cloudState == CloudState.OVERCAST && CloudyClient.prevCloudState != CloudState.OVERCAST) {
                        // Going to overcast
                        factor = Math.clamp(1F - CloudyClient.getCloudInterpolationF() - level.getRainLevel(1F), 0F, 1F);
                    }
                    else if (CloudyClient.cloudState != CloudState.OVERCAST && CloudyClient.prevCloudState == CloudState.OVERCAST) {
                        // Coming from overcast
                        factor = Math.clamp(CloudyClient.getCloudInterpolationF() - level.getRainLevel(1F), 0F, 1F);
                    }
                    Value overcastValue = overcastEntry.applyModifier(result);
                    result = attribute.type().stateChangeLerp().apply(factor, result, overcastValue);
                }
                return result;
            });
        }
    }
    
    @Inject(method = "addEnvironmentAttributeLayers", at = @At(value = "INVOKE", shift = At.Shift.AFTER, target = "Lnet/minecraft/world/attribute/EnvironmentAttributeSystem$Builder;addDefaultLayers(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/attribute/EnvironmentAttributeSystem$Builder;"))
    private void injectAddOvercastEnvironmentAttribute(
        EnvironmentAttributeSystem.Builder builder,
        CallbackInfoReturnable<?> info
    ) {
        addCloudyLayers(((ClientLevel)(Object)this), builder);
    }
}
