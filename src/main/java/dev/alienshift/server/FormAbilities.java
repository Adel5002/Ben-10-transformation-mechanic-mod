package dev.alienshift.server;

import dev.alienshift.form.ShiftForm;
import dev.alienshift.form.ShiftForms;
import dev.alienshift.shift.ShiftState;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Active abilities of the forms, on the ability key. */
public final class FormAbilities {
    /**
     * Quickshift phase dash: a burst of speed along the look direction. The body turns to liquid
     * mercury: it rams whatever is in the way, takes no damage and slips through walls up to
     * {@link #PHASE_RANGE} blocks thick.
     */
    public static final int DASH_TICKS = 8;
    public static final int DASH_COOLDOWN = 50;
    private static final double DASH_SPEED = 1.55;
    private static final float DASH_DAMAGE = 5f;
    public static final int PHASE_RANGE = 4;

    /**
     * Quickshift ultimate, Overdrive: for {@link #ULT_TICKS} the form runs twice as fast again, leaving
     * luminous streaks, and takes no fall damage.
     */
    public static final int ULT_TICKS = 200;
    public static final int ULT_COOLDOWN = 600;
    public static final double ULT_SPEED = 1.0;

    private static final Map<UUID, Vec3> DASH_DIR = new HashMap<>();
    private static final Set<UUID> OVERDRIVE = new HashSet<>();
    private static final Map<UUID, Set<Integer>> DASH_HIT = new HashMap<>();

    /** The ability key: starts the current form's ability if it has one and it is ready. */
    public static void use(ServerPlayer player) {
        ShiftState s = ShiftServer.state(player);
        ShiftForm form = ShiftServer.form(s).orElse(null);
        if (form != ShiftForms.QUICKSHIFT) return;
        if (!s.startAbility(DASH_TICKS, DASH_COOLDOWN)) return;
        Vec3 look = player.getLookAngle();
        Vec3 dir = new Vec3(look.x, 0, look.z);
        if (dir.lengthSqr() < 1e-4) dir = Vec3.directionFromRotation(0, player.getYRot());
        DASH_DIR.put(player.getUUID(), dir.normalize());
        DASH_HIT.put(player.getUUID(), new HashSet<>());
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_JUMP,
                SoundSource.PLAYERS, 1.0f, 1.4f);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RIPTIDE_1,
                SoundSource.PLAYERS, 0.8f, 1.6f);
        ShiftServer.sync(player);
    }

    /** The ultimate key: starts the current form's ultimate if it has one and it is ready. */
    public static void useUltimate(ServerPlayer player) {
        ShiftState s = ShiftServer.state(player);
        if (ShiftServer.form(s).orElse(null) != ShiftForms.QUICKSHIFT) return;
        if (!s.startUltimate(ULT_TICKS, ULT_COOLDOWN)) return;
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE,
                SoundSource.PLAYERS, 1.0f, 1.8f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RIPTIDE_3,
                SoundSource.PLAYERS, 0.9f, 1.3f);
        Vec3 c = player.position().add(0, player.getBbHeight() * 0.5, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 40, 0.4, 0.7, 0.4, 0.4);
        ShiftServer.sync(player);
    }

    /** Called every server tick while transformed. */
    static void tick(ServerPlayer player, ShiftState s) {
        tickOverdrive(player, s);
        UUID id = player.getUUID();
        if (!s.abilityActive()) {
            if (DASH_DIR.remove(id) != null) DASH_HIT.remove(id);
            return;
        }
        Vec3 dir = DASH_DIR.get(id);
        if (dir == null) return;
        Vec3 v = dir.scale(DASH_SPEED);
        player.setDeltaMovement(v.x, Math.min(player.getDeltaMovement().y, 0.05), v.z);
        player.hurtMarked = true;
        player.resetFallDistance();

        ServerLevel level = player.serverLevel();
        if (!level.noCollision(player, player.getBoundingBox().move(v))) phaseThrough(player, level, dir);
        Vec3 c = player.position().add(0, player.getBbHeight() * 0.5, 0);
        level.sendParticles(new DustParticleOptions(new Vector3f(0.51f, 0.91f, 1f), 1.0f),
                c.x, c.y, c.z, 6, 0.25, 0.4, 0.25, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 3, 0.2, 0.3, 0.2, 0.05);
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(), 1, 0.1, 0, 0.1, 0.01);

        AABB box = player.getBoundingBox().inflate(0.6).expandTowards(v);
        Set<Integer> hit = DASH_HIT.computeIfAbsent(id, k -> new HashSet<>());
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive())) {
            if (!hit.add(target.getId())) continue;
            target.hurt(player.damageSources().playerAttack(player), DASH_DAMAGE);
            target.knockback(1.2, -dir.x, -dir.z);
            target.hurtMarked = true;
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK,
                    SoundSource.PLAYERS, 1.0f, 1.2f);
        }
    }

    private static void tickOverdrive(ServerPlayer player, ShiftState s) {
        UUID id = player.getUUID();
        boolean on = s.ultimateActive();
        if (on && OVERDRIVE.add(id)) ShiftServer.setUltimateSpeed(player, ULT_SPEED);
        if (!on) {
            if (OVERDRIVE.remove(id)) {
                ShiftServer.setUltimateSpeed(player, 0);
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_DEACTIVATE,
                        SoundSource.PLAYERS, 0.8f, 1.6f);
            }
            return;
        }
        player.resetFallDistance();
        if (player.getDeltaMovement().horizontalDistanceSqr() > 0.01) {
            ServerLevel level = player.serverLevel();
            level.sendParticles(new DustParticleOptions(new Vector3f(0.51f, 0.91f, 1f), 1.2f),
                    player.getX(), player.getY() + 0.15, player.getZ(), 3, 0.2, 0.1, 0.2, 0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 0.9, player.getZ(),
                    1, 0.25, 0.5, 0.25, 0.02);
        }
    }

    /** A wall ahead: look for room on the far side of it and slip through. */
    private static void phaseThrough(ServerPlayer player, ServerLevel level, Vec3 dir) {
        Vec3 from = player.position();
        for (int k = 1; k <= PHASE_RANGE + 1; k++) {
            for (double dy : new double[] {0, 1, -1}) {
                Vec3 to = from.add(dir.scale(k + 0.6)).add(0, dy, 0);
                if (!level.noCollision(player, player.getBoundingBox().move(to.subtract(from)))) continue;
                if (level.getBlockState(net.minecraft.core.BlockPos.containing(to).below()).isAir()
                        && level.getBlockState(net.minecraft.core.BlockPos.containing(to).below(2)).isAir() && dy >= 0) {
                    // keep looking for ground beyond the wall rather than popping out in mid-air above a drop
                    if (k < PHASE_RANGE + 1) continue;
                }
                Vec3 mid = from.add(0, player.getBbHeight() * 0.5, 0);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, mid.x, mid.y, mid.z, 20, 0.3, 0.5, 0.3, 0.05);
                player.teleportTo(to.x, to.y, to.z);
                Vec3 out = to.add(0, player.getBbHeight() * 0.5, 0);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, out.x, out.y, out.z, 20, 0.3, 0.5, 0.3, 0.05);
                level.playSound(null, to.x, to.y, to.z, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.6f);
                return;
            }
        }
    }

    static void clear(ServerPlayer player) {
        OVERDRIVE.remove(player.getUUID());
        DASH_DIR.remove(player.getUUID());
        DASH_HIT.remove(player.getUUID());
    }

    private FormAbilities() {}
}
