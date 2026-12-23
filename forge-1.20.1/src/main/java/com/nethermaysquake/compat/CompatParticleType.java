package com.nethermaysquake.compat;

import com.mojang.brigadier.StringReader;
import com.mojang.serialization.Codec;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.FriendlyByteBuf;

/**
 * 1.20.1 ParticleType is abstract, its deserializer has two methods and ParticleOptions needs
 * writeToString. Our particles are only spawned over the network, so commands are not supported.
 */
public class CompatParticleType<T extends ParticleOptions> extends ParticleType<T> {
    private final ParticleOptions.Deserializer<T> deserializer;

    public CompatParticleType(boolean overrideLimiter, java.util.function.Function<FriendlyByteBuf, T> reader) {
        this(overrideLimiter, new ParticleOptions.Deserializer<T>() {
            @Override
            public T fromCommand(ParticleType<T> type, StringReader commands) {
                throw new UnsupportedOperationException("Use the particle id instead");
            }

            @Override
            public T fromNetwork(ParticleType<T> type, FriendlyByteBuf buf) {
                return reader.apply(buf);
            }
        });
    }

    private CompatParticleType(boolean overrideLimiter, ParticleOptions.Deserializer<T> deserializer) {
        super(overrideLimiter, deserializer);
        this.deserializer = deserializer;
    }

    @Override
    public Codec<T> codec() {
        return Codec.unit(null);
    }

    @Override
    public ParticleOptions.Deserializer<T> getDeserializer() {
        return deserializer;
    }
}
