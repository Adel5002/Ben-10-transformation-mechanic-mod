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
    /** Sprinter dash: a burst of speed along the look direction that rams whatever is in the way. */
    public static final int DASH_TICKS = 8;
    public static final int DASH_COOLDOWN = 50;
    private static final double DASH_SPEED = 1.55;
    private static final float DASH_DAMAGE = 5f;

    private static final Map<UUID, Vec3> DASH_DIR = new HashMap<>();
    private static final Map<UUID, Set<Integer>> DASH_HIT = new HashMap<>();

    /** The ability key: starts the current form's ability if it has one and it is ready. */
    public static void use(ServerPlayer player) {
        ShiftState s = ShiftServer.state(player);
        ShiftForm form = ShiftServer.form(s).orElse(null);
        if (form != ShiftForms.SPRINTER) return;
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

    /** Called every server tick while transformed. */
    static void tick(ServerPlayer player, ShiftState s) {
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
        Vec3 c = player.position().add(0, player.getBbHeight() * 0.5, 0);
        level.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.63f, 0.16f), 1.0f),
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

    static void clear(ServerPlayer player) {
        DASH_DIR.remove(player.getUUID());
        DASH_HIT.remove(player.getUUID());
    }

    private FormAbilities() {}
}
