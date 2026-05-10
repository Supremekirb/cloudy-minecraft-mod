package com.supremekirb.cloudy.client;

import com.supremekirb.cloudy.ClientboundCloudData;
import com.supremekirb.cloudy.Cloudy;
import com.supremekirb.cloudy.SavedCloudData.CloudState;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class CloudyClient implements ClientModInitializer {
	public static int cloudInterpolationTime;
	public static CloudState cloudState;
	public static CloudState prevCloudState;
	public static final int CLOUD_INTERPOLATION_TIME_MAX = 500;

	public static float getCloudInterpolationF() {
		return (float)cloudInterpolationTime / (float)CLOUD_INTERPOLATION_TIME_MAX;
	}

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(ClientboundCloudData.TYPE, (packet, ctx) -> {
			Cloudy.LOGGER.debug(String.format("[Client] Recieved cloud data packet with cloudState %s, prevCloudState %s, skipInterpolation %b", packet.state().getSerializedName(), packet.prevState().getSerializedName(), packet.skipInterpolation()));
			cloudState = packet.state();
			prevCloudState = packet.prevState();
			// On the packet that's sent when joining a level, dying, changing dimensions etc
			// don't interpolate, as this would mean interpolating from the
			// last level's clouds (or default if no level has been joined yet)
			// This is a small downside to using statics for everything!
			cloudInterpolationTime = packet.skipInterpolation() ? 0 : CLOUD_INTERPOLATION_TIME_MAX;
		});

		ClientTickEvents.END_LEVEL_TICK.register((level) -> {
			if (cloudInterpolationTime > 0) {
				--cloudInterpolationTime;
			}
		});
	}
}