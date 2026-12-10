package dev.alienshift.shift;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public final class ShiftStateCodecs {
    public static final Codec<ShiftPhase> PHASE_CODEC = Codec.STRING.xmap(ShiftPhase::valueOf, ShiftPhase::name);

    public static final Codec<ShiftState> CODEC = RecordCodecBuilder.create(i -> i.group(
            PHASE_CODEC.optionalFieldOf("phase", ShiftPhase.IDLE).forGetter(ShiftState::phase),
            Codec.STRING.optionalFieldOf("form", "").forGetter(ShiftState::formId),
            Codec.INT.optionalFieldOf("selected", 0).forGetter(ShiftState::selected),
            Codec.INT.optionalFieldOf("phase_tick", 0).forGetter(ShiftState::phaseTick),
            Codec.INT.optionalFieldOf("form_ticks_left", 0).forGetter(ShiftState::formTicksLeft),
            Codec.INT.optionalFieldOf("recharge_ticks_left", 0).forGetter(ShiftState::rechargeTicksLeft),
            Codec.BOOL.optionalFieldOf("timed_out", false).forGetter(ShiftState::timedOut)
    ).apply(i, ShiftState::new));

    public static final StreamCodec<ByteBuf, ShiftState> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                ByteBufCodecs.VAR_INT.encode(buf, s.phase().ordinal());
                ByteBufCodecs.STRING_UTF8.encode(buf, s.formId());
                ByteBufCodecs.VAR_INT.encode(buf, s.selected());
                ByteBufCodecs.VAR_INT.encode(buf, s.phaseTick());
                ByteBufCodecs.VAR_INT.encode(buf, s.formTicksLeft());
                ByteBufCodecs.VAR_INT.encode(buf, s.rechargeTicksLeft());
                ByteBufCodecs.BOOL.encode(buf, s.timedOut());
                ByteBufCodecs.VAR_INT.encode(buf, s.abilityTicks());
                ByteBufCodecs.VAR_INT.encode(buf, s.abilityCooldown());
                ByteBufCodecs.VAR_INT.encode(buf, s.ultimateTicks());
                ByteBufCodecs.VAR_INT.encode(buf, s.ultimateCooldown());
            },
            buf -> decode(buf));

    private static ShiftState decode(ByteBuf buf) {
        ShiftState s = new ShiftState(
                    ShiftPhase.values()[ByteBufCodecs.VAR_INT.decode(buf)],
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf));
        s.setAbility(ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf));
        s.setUltimate(ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf));
        return s;
    }

    private ShiftStateCodecs() {}
}
