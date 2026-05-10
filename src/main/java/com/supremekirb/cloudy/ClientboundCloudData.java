package com.supremekirb.cloudy;

import org.jspecify.annotations.NonNull;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

	public record ClientboundCloudData(SavedCloudData.CloudState state, SavedCloudData.CloudState prevState, boolean skipInterpolation) implements CustomPacketPayload {
		public static final Identifier CLOUD_DATA_PAYLOAD_ID = Identifier.fromNamespaceAndPath(Cloudy.MOD_ID, "cloud_data");
		public static final CustomPacketPayload.Type<ClientboundCloudData> TYPE = new CustomPacketPayload.Type<>(CLOUD_DATA_PAYLOAD_ID);
		public static final StreamCodec<RegistryFriendlyByteBuf, ClientboundCloudData> CODEC = StreamCodec.composite(SavedCloudData.CloudState.STREAM_CODEC, ClientboundCloudData::state, SavedCloudData.CloudState.STREAM_CODEC, ClientboundCloudData::prevState, ByteBufCodecs.BOOL, ClientboundCloudData::skipInterpolation, ClientboundCloudData::new);

		@Override
		public @NonNull Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
}