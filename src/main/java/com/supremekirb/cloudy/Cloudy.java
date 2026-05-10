package com.supremekirb.cloudy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.supremekirb.cloudy.SavedCloudData.CloudState;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.WeatherData;

public class Cloudy implements ModInitializer {
	public static final String MOD_ID = "cloudy";

	
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	public static final IntProvider CLOUDINESS_DURATION = UniformInt.of(12000, 48000);
	public static final RandomSource RANDOM = RandomSource.create();

	@Override
	public void onInitialize() {
		LOGGER.info("Initialising Cloudy");

		// Debug commands! Uncomment me when working on the mod
		/*
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			dispatcher.register(Commands.literal("clouds_next")
			.requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_MODERATOR))
			.executes(context -> {
				SavedCloudData cloudData = SavedCloudData.getSavedCloudData(context.getSource().getLevel());
				cloudData.setCloudTimer(0);
				context.getSource().sendSuccess(() -> Component.literal("Cycled cloudiness"), true);
				return 1;
			}));

			dispatcher.register(Commands.literal("clouds_status")
			.requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_MODERATOR))
			.executes(context -> {
				SavedCloudData cloudData = SavedCloudData.getSavedCloudData(context.getSource().getLevel());
				context.getSource().sendSuccess(() -> Component.literal(String.format("State: %s, Prev: %s, Next: %d", 
					cloudData.getCloudState().getSerializedName(),
					cloudData.getPrevCloudState().getSerializedName(),
					cloudData.getCloudTimer())),
					true);
				return 1;
			}));
		});
		*/

		PayloadTypeRegistry.clientboundPlay().register(ClientboundCloudData.TYPE, ClientboundCloudData.CODEC);

		// Things to sync the weather status to the client immediately, ie. when the level has changed
		ServerPlayerEvents.JOIN.register((player) -> {
			SavedCloudData cloudData = SavedCloudData.getSavedCloudData(player.level());
			ClientboundCloudData packet = new ClientboundCloudData(cloudData.getCloudState(), cloudData.getPrevCloudState(), true);
			ServerPlayNetworking.send(player, packet);
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
			SavedCloudData cloudData = SavedCloudData.getSavedCloudData(destination);
			ClientboundCloudData packet = new ClientboundCloudData(cloudData.getCloudState(), cloudData.getPrevCloudState(), true);
			ServerPlayNetworking.send(player, packet);
		});

		// The actual main callback
		ServerTickEvents.END_LEVEL_TICK.register((level) -> {
			SavedCloudData cloudData = SavedCloudData.getSavedCloudData(level);
			WeatherData weatherData = level.getWeatherData();

			int cloudTimer = cloudData.getCloudTimer();
			CloudState cloudState = cloudData.getCloudState();
			
			if (level.canHaveWeather() && level.getGameRules().get(GameRules.ADVANCE_WEATHER) && --cloudTimer <= 0) {
				cloudTimer = CLOUDINESS_DURATION.sample(RANDOM);
				if (weatherData.getClearWeatherTime() == 0 && !weatherData.isRaining() && weatherData.getRainTime() < 40000) {
					// If rain is near, then always tend towards cloudiness
					switch (cloudState) {
						case CloudState.CLEAR:
							cloudState = CloudState.PARTLY;
							break;
						case CloudState.PARTLY:
							cloudState = CloudState.OVERCAST;
							break;
						default:
					}
				}
				else {
					// Normal behaviour when rain isn't near
					switch (cloudState) {
						case CloudState.CLEAR:
							cloudState = CloudState.PARTLY;
							break;
						case CloudState.PARTLY:
							// 75% chance to go to clear,
							// 25% chance to go to overcast
							// This might seem like overcast weather doesn't show up so much,
							// but remember that overcast weather has a solid chance of happening
							// right before rain too, which is nice
							if (RANDOM.nextInt(100) > 75) {
								cloudState = CloudState.OVERCAST;
							}
							else {
								cloudState = CloudState.CLEAR;
							}
							break;
						case CloudState.OVERCAST:
							cloudState = CloudState.PARTLY;
							break;
						default:
					}
				}

				cloudData.setCloudState(cloudState);

				ClientboundCloudData packet = new ClientboundCloudData(cloudData.getCloudState(), cloudData.getPrevCloudState(), false);
				for (ServerPlayer player : PlayerLookup.level(level)) {
					ServerPlayNetworking.send(player, packet);
				}
			}

			cloudData.setCloudTimer(cloudTimer);
		});
	}
}