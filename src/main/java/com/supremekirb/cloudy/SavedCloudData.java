package com.supremekirb.cloudy;

import java.util.List;
import java.util.function.IntFunction;

import org.jspecify.annotations.NonNull;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

// No, not like "the" cloud... I just mean clouds in the sky
public class SavedCloudData extends SavedData {
    private int cloudTimer = Cloudy.CLOUDINESS_DURATION.sample(Cloudy.RANDOM);
    private CloudState cloudState = CloudState.PARTLY;
    private CloudState prevCloudState = CloudState.CLEAR;

    public enum CloudState implements StringRepresentable {
        CLEAR("clear", 0),       // No clouds in the sky
        PARTLY("partly", 1),     // Regular Minecraft cloudiness
        OVERCAST("overcast", 2); // Rainy sky, without the rain
        
        public static final List<CloudState> VALUES = List.of(values());
        private static final IntFunction<CloudState> BY_ID = ByIdMap.continuous(
		CloudState::getId, (CloudState[])VALUES.toArray(CloudState[]::new), ByIdMap.OutOfBoundsStrategy.ZERO
	    );
        public static final StringRepresentable.EnumCodec<CloudState> CODEC = StringRepresentable.fromEnum(CloudState::values);
        public static final StreamCodec<ByteBuf, CloudState> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, CloudState::getId);
        private final String name;
        private final int id;
        private CloudState(final String name, final int id) {
            this.name = name;
            this.id = id;
        }
        public int getId() {
            return id;
        }
        @Override
        public @NonNull String getSerializedName() {
            return name;
        }
    }

    private static final Codec<SavedCloudData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.INT.fieldOf("cloudTimer").forGetter(SavedCloudData::getCloudTimer),
            CloudState.CODEC.fieldOf("cloudState").forGetter(SavedCloudData::getCloudState),
            CloudState.CODEC.fieldOf("prevCloudState").forGetter(SavedCloudData::getPrevCloudState)
        ).apply(instance, SavedCloudData::new)
    );

    @SuppressWarnings("null")
    private static final SavedDataType<SavedCloudData> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(Cloudy.MOD_ID, "saved_cloud_data"),
        SavedCloudData::new,
        CODEC,
        null
    );

    public static SavedCloudData getSavedCloudData(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public SavedCloudData() {
        Cloudy.LOGGER.debug("[Server] Init saved cloud data (Empty constructor)");
    }

    public SavedCloudData(int ticks, CloudState state, CloudState prevState) {
        cloudTimer = ticks;
        cloudState = state;
        prevCloudState = prevState;
        Cloudy.LOGGER.debug(String.format("[Server] Init saved cloud data (Filled constructor with ticks %d, cloudState %s, prevCloudState %s)", ticks, state.getSerializedName(), prevState.getSerializedName()));
    }

    public int getCloudTimer() {
        return cloudTimer;
    }

    public CloudState getCloudState() {
        return cloudState;
    }

    public CloudState getPrevCloudState() {
        return prevCloudState;
    }

    public void setCloudTimer(int ticks) {
        cloudTimer = ticks;
        setDirty();
    }

    public void setCloudState(CloudState state) {
        prevCloudState = cloudState;
        cloudState = state;
        setDirty();
    }
}