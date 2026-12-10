package dev.alienshift.server;

import dev.alienshift.AlienShift;
import dev.alienshift.Config;
import dev.alienshift.form.ShiftForm;
import dev.alienshift.form.ShiftForms;
import dev.alienshift.network.ShiftSyncPayload;
import dev.alienshift.registry.ModAttachments;
import dev.alienshift.registry.ModItems;
import dev.alienshift.shift.ShiftColors;
import dev.alienshift.shift.ShiftEvent;
import dev.alienshift.shift.ShiftPhase;
import dev.alienshift.shift.ShiftState;
import dev.alienshift.shift.ShiftTimings;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/** Server-side driver: ticks the state machine and turns its events into gameplay and effects. */
@EventBusSubscriber(modid = AlienShift.MOD_ID)
public final class ShiftServer {
    private static final ResourceLocation MOD_SCALE = AlienShift.id("form_scale");
    private static final ResourceLocation MOD_SPEED = AlienShift.id("form_speed");
    private static final ResourceLocation MOD_ATTACK = AlienShift.id("form_attack");
    private static final ResourceLocation MOD_HEALTH = AlienShift.id("form_health");
    private static final ResourceLocation MOD_JUMP = AlienShift.id("form_jump");
    private static final ResourceLocation MOD_STEP = AlienShift.id("form_step");
    private static final ResourceLocation MOD_KNOCKBACK = AlienShift.id("form_knockback");
    private static final ResourceLocation MOD_ULTIMATE = AlienShift.id("form_ultimate_speed");

    public static ShiftState state(Player player) {
        return player.getData(ModAttachments.SHIFT_STATE);
    }

    public static Optional<ShiftForm> form(ShiftState state) {
        return state.hasForm() ? ShiftForms.byId(state.formId()) : Optional.empty();
    }

    public static boolean hasDevice(Player player) {
        return player.getInventory().contains(stack -> stack.is(ModItems.SHIFT_DEVICE.get()));
    }

    // ---- actions ----

    /** Device button: transform into the selected form, or revert if already transformed. */
    public static void toggle(ServerPlayer player) {
        ShiftState s = state(player);
        List<ShiftEvent> events = new ArrayList<>();
        if (s.canRevert()) {
            s.requestRevert(events);
        } else if (s.canTransform()) {
            s.startTransform(ShiftForms.byIndex(s.selected()).id().toString(), events);
        } else if (s.phase() == ShiftPhase.IDLE) {
            int seconds = (s.rechargeTicksLeft() + 19) / 20;
            player.displayClientMessage(Component.translatable("message.alienshift.recharging", seconds), true);
            player.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.6f, 0.5f);
            return;
        }
        handle(player, s, events);
    }

    public static void cycle(ServerPlayer player, int direction) {
        ShiftState s = state(player);
        if (s.phase() != ShiftPhase.IDLE) return;
        s.cycle(direction, ShiftForms.count());
        ShiftForm form = ShiftForms.byIndex(s.selected());
        player.displayClientMessage(form.displayName().copy().withColor(form.color()), true);
        player.playNotifySound(SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.4f, 1.6f + 0.1f * s.selected());
        sync(player);
    }

    /** Admin/testing: transform straight into {@code form}, ignoring recharge and the device. */
    public static boolean forceTransform(ServerPlayer player, ShiftForm form) {
        ShiftState s = state(player);
        if (s.phase() != ShiftPhase.IDLE) return false;
        List<ShiftEvent> events = new ArrayList<>();
        s.clearRecharge(events);
        s.select(ShiftForms.all().indexOf(form), ShiftForms.count());
        s.startTransform(form.id().toString(), events);
        handle(player, s, events);
        return true;
    }

    public static boolean forceRevert(ServerPlayer player) {
        ShiftState s = state(player);
        List<ShiftEvent> events = new ArrayList<>();
        if (!s.requestRevert(events)) return false;
        handle(player, s, events);
        return true;
    }

    public static void setTimeLeft(ServerPlayer player, int ticks) {
        state(player).setFormTicksLeft(ticks);
        sync(player);
    }

    public static void clearRecharge(ServerPlayer player) {
        ShiftState s = state(player);
        List<ShiftEvent> events = new ArrayList<>();
        s.clearRecharge(events);
        handle(player, s, events);
        sync(player);
    }

    // ---- ticking ----

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ShiftState s = state(player);
        if (s.phase() == ShiftPhase.IDLE && s.rechargeTicksLeft() <= 0) return;

        ShiftTimings t = Config.timings();
        List<ShiftEvent> events = s.tick(t);
        FormAbilities.tick(player, s);
        ShiftTimings.Burst burst = s.burst(t);
        if (burst != null) {
            int tick = s.phaseTick();
            if (s.phase() == ShiftPhase.REVERTING && tick < burst.chargeStart() && tick % 4 == 0) {
                // the device blinks and beeps fast before the revert burst
                sound(player, SoundEvents.NOTE_BLOCK_PLING.value(), 0.6f, 2.0f);
            }
            if (tick >= burst.chargeStart() && tick < burst.burst()) {
                accretion(player, s, (tick - burst.chargeStart()) / (float) (burst.burst() - burst.chargeStart()));
            }
        }
        handle(player, s, events);
    }

    private static void handle(ServerPlayer player, ShiftState s, List<ShiftEvent> events) {
        if (events.isEmpty()) return;
        boolean needsSync = false;
        for (ShiftEvent e : events) {
            effects(player, s, e);
            if (e != ShiftEvent.WARNING_BEEP) needsSync = true;
        }
        if (needsSync) sync(player);
    }

    private static void effects(ServerPlayer player, ShiftState s, ShiftEvent event) {
        ServerLevel level = player.serverLevel();
        Optional<ShiftForm> form = form(s);
        int formColor = form.map(ShiftForm::color).orElse(ShiftColors.ENERGY);
        Vec3 wrist = wrist(player);
        Vec3 chest = player.position().add(0, player.getBbHeight() * 0.6, 0);
        int color = ShiftColors.burst(s);
        switch (event) {
            case TRANSFORM_STARTED -> {
                sound(player, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.6f);
                particles(level, dust(ShiftColors.ENERGY, 0.8f), wrist, 8, 0.05, 0.02);
            }
            case CHARGE_STARTED -> sound(player, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.9f, s.phase() == ShiftPhase.REVERTING ? 0.7f : 1.1f);
            case BURST -> {
                sound(player, SoundEvents.WARDEN_SONIC_BOOM, 0.9f, s.phase() == ShiftPhase.REVERTING ? 0.8f : 1.3f);
                sound(player, SoundEvents.GENERIC_EXPLODE, 0.5f, 1.7f);
                burstParticles(level, chest, color);
            }
            case FORM_APPLIED -> form.ifPresent(f -> applyForm(player, f));
            case TRANSFORM_COMPLETED -> {
                sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.2f);
                ring(level, player, dust(formColor, 1.2f), 1.0);
            }
            case WARNING_BEEP -> {
                sound(player, SoundEvents.NOTE_BLOCK_PLING.value(), 0.7f, 2.0f);
                particles(level, dust(ShiftColors.ALARM, 0.6f), wrist, 3, 0.05, 0.0);
            }
            case REVERT_STARTED -> sound(player, SoundEvents.BEACON_DEACTIVATE, 1.0f, s.timedOut() ? 1.0f : 1.4f);
            case FORM_REMOVED -> removeForm(player);
            case REVERT_COMPLETED -> {
                if (s.timedOut()) {
                    int stun = Config.stunTicks();
                    if (stun > 0) {
                        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, stun, 3, false, false, true));
                        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, stun, 2, false, false, true));
                        player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, stun, 2, false, false, true));
                    }
                    player.displayClientMessage(Component.translatable("message.alienshift.timed_out"), true);
                }
            }
            case RECHARGED -> {
                player.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8f, 1.5f);
                player.displayClientMessage(Component.translatable("message.alienshift.ready"), true);
            }
        }
    }

    // ---- attributes ----

    static void applyForm(ServerPlayer player, ShiftForm form) {
        setModifier(player, Attributes.SCALE, MOD_SCALE, form.scale(), AttributeModifier.Operation.ADD_VALUE);
        setModifier(player, Attributes.MOVEMENT_SPEED, MOD_SPEED, form.speed(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        setModifier(player, Attributes.ATTACK_DAMAGE, MOD_ATTACK, form.attack(), AttributeModifier.Operation.ADD_VALUE);
        setModifier(player, Attributes.JUMP_STRENGTH, MOD_JUMP, form.jump(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        // Quickshift runs straight up single blocks
        setModifier(player, Attributes.STEP_HEIGHT, MOD_STEP, form == ShiftForms.QUICKSHIFT ? 0.6 : 0, AttributeModifier.Operation.ADD_VALUE);
        // mercury adaptation: the plates shift to soak up hits
        setModifier(player, Attributes.KNOCKBACK_RESISTANCE, MOD_KNOCKBACK, form == ShiftForms.QUICKSHIFT ? 0.4 : 0, AttributeModifier.Operation.ADD_VALUE);
        float before = player.getMaxHealth();
        setModifier(player, Attributes.MAX_HEALTH, MOD_HEALTH, form.health(), AttributeModifier.Operation.ADD_VALUE);
        float gained = player.getMaxHealth() - before;
        if (gained > 0) player.heal(gained);
        clampHealth(player);
    }

    static void removeForm(ServerPlayer player) {
        FormAbilities.clear(player);
        for (var pair : List.of(
                java.util.Map.entry(Attributes.SCALE, MOD_SCALE),
                java.util.Map.entry(Attributes.MOVEMENT_SPEED, MOD_SPEED),
                java.util.Map.entry(Attributes.ATTACK_DAMAGE, MOD_ATTACK),
                java.util.Map.entry(Attributes.JUMP_STRENGTH, MOD_JUMP),
                java.util.Map.entry(Attributes.STEP_HEIGHT, MOD_STEP),
                java.util.Map.entry(Attributes.KNOCKBACK_RESISTANCE, MOD_KNOCKBACK),
                java.util.Map.entry(Attributes.MOVEMENT_SPEED, MOD_ULTIMATE),
                java.util.Map.entry(Attributes.MAX_HEALTH, MOD_HEALTH))) {
            AttributeInstance instance = player.getAttribute(pair.getKey());
            if (instance != null) instance.removeModifier(pair.getValue());
        }
        clampHealth(player);
    }

    /** The ultimate's extra speed, on top of the form's own; zero removes it. */
    static void setUltimateSpeed(ServerPlayer player, double amount) {
        setModifier(player, Attributes.MOVEMENT_SPEED, MOD_ULTIMATE, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    private static void setModifier(Player player, Holder<Attribute> attribute, ResourceLocation id, double amount,
                                    AttributeModifier.Operation op) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        if (amount == 0) {
            instance.removeModifier(id);
        } else {
            instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
        }
    }

    private static void clampHealth(Player player) {
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    // ---- lifecycle ----

    public static void sync(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new ShiftSyncPayload(player.getId(), state(player).copy()));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ShiftState s = state(player);
        // Attribute modifiers are transient: restore them for a saved form.
        if (s.phase() == ShiftPhase.TRANSFORMED || s.phase() == ShiftPhase.REVERTING) {
            form(s).ifPresent(f -> applyForm(player, f));
        }
        sync(player);
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    @SubscribeEvent
    static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    @SubscribeEvent
    static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer tracker) {
            PacketDistributor.sendToPlayer(tracker, new ShiftSyncPayload(target.getId(), state(target).copy()));
        }
    }

    /**
     * The player cannot be hurt while the transformation sequence plays, nor while Quickshift phases
     * through a dash. At a sprint, Quickshift's mercury plates soak up a quarter of every hit.
     */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        ShiftState s = state(player);
        boolean quickshift = s.phase() == ShiftPhase.TRANSFORMED && form(s).orElse(null) == ShiftForms.QUICKSHIFT;
        if (s.phase() == ShiftPhase.TRANSFORMING || (quickshift && s.abilityActive())) {
            event.setCanceled(true);
        } else if (quickshift && player.isSprinting()) {
            event.setAmount(event.getAmount() * 0.75f);
        }
    }

    // ---- effect helpers ----

    private static Vec3 wrist(Player player) {
        Vec3 look = player.getLookAngle();
        Vec3 side = new Vec3(-look.z, 0, look.x).normalize().scale(0.35 * player.getScale());
        return player.position().add(side).add(look.scale(0.3)).add(0, player.getBbHeight() * 0.55, 0);
    }

    /** Sparks drawn in toward the centre of the body while the energy gathers. */
    private static void accretion(ServerPlayer player, ShiftState s, float charge) {
        ServerLevel level = player.serverLevel();
        Vec3 c = player.position().add(0, player.getBbHeight() * 0.55, 0);
        int color = ShiftColors.burst(s);
        int count = 2 + Math.round(charge * 4);
        for (int i = 0; i < count; i++) {
            double yaw = player.getRandom().nextDouble() * Math.PI * 2;
            double pitch = (player.getRandom().nextDouble() - 0.5) * Math.PI;
            double r = 1.6 + player.getRandom().nextDouble() * 1.4;
            Vec3 dir = new Vec3(Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch), Math.sin(yaw) * Math.cos(pitch));
            Vec3 from = c.add(dir.scale(r));
            // count 0: the offset is the velocity
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, from.x, from.y, from.z, 0, -dir.x, -dir.y, -dir.z, r * 0.25);
            if (player.getRandom().nextInt(3) == 0) level.sendParticles(dust(color, 0.6f), from.x, from.y, from.z, 1, 0, 0, 0, 0);
        }
    }

    private static void burstParticles(ServerLevel level, Vec3 c, int color) {
        level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 25, 0.2, 0.2, 0.2, 0.5);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 60, 0.3, 0.3, 0.3, 1.2);
        level.sendParticles(dust(color, 0.8f), c.x, c.y, c.z, 30, 1.0, 0.8, 1.0, 0.1);
    }

    private static void ring(ServerLevel level, Player player, ParticleOptions particle, double radius) {
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI * 2 / 32;
            level.sendParticles(particle, player.getX() + Math.cos(a) * radius, player.getY() + 0.1,
                    player.getZ() + Math.sin(a) * radius, 1, 0, 0.02, 0, 0);
        }
    }

    private static DustParticleOptions dust(int rgb, float size) {
        return new DustParticleOptions(new Vector3f(ShiftColors.r(rgb), ShiftColors.g(rgb), ShiftColors.b(rgb)), size);
    }

    private static void particles(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double spread, double speed) {
        level.sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    private static void sound(Player player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static void sound(Player player, Holder<SoundEvent> sound, float volume, float pitch) {
        sound(player, sound.value(), volume, pitch);
    }

    private ShiftServer() {}
}
