package dev.alienshift.client.form;

import dev.alienshift.server.ShiftServer;
import dev.alienshift.shift.ShiftPhase;
import dev.alienshift.shift.ShiftState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Animation logic of Quickshift, shared by every player in that form (GeckoLib keeps a separate
 * animation state per entity id). Animations follow what the player is doing; nothing extra is synced.
 */
public final class QuickshiftAnimatable implements GeoReplacedEntity {
    public static final QuickshiftAnimatable INSTANCE = new QuickshiftAnimatable();

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.quickshift.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.quickshift.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animation.quickshift.run");
    private static final RawAnimation DASH = RawAnimation.begin().thenLoop("animation.quickshift.dash");
    private static final RawAnimation POSE = RawAnimation.begin().thenPlay("animation.quickshift.pose").thenLoop("animation.quickshift.idle");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.quickshift.attack");
    /** Ticks after the swap during which the arrival pose plays. */
    private static final int POSE_TICKS = 20;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private QuickshiftAnimatable() {}

    @Override
    public EntityType<?> getReplacingEntityType() {
        return EntityType.PLAYER;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4, this::move));
        controllers.add(new AnimationController<>(this, "attack", 0, this::attack));
    }

    private PlayState move(AnimationState<QuickshiftAnimatable> state) {
        if (!(state.getData(DataTickets.ENTITY) instanceof Player player)) return state.setAndContinue(IDLE);
        String forced = FormDebug.anim();
        if (forced != null) return state.setAndContinue(RawAnimation.begin().thenLoop("animation.quickshift." + forced));
        ShiftState s = ShiftServer.state(player);
        if (s.phase() == ShiftPhase.TRANSFORMING || (s.phase() == ShiftPhase.TRANSFORMED && s.phaseTick() < POSE_TICKS)) {
            return state.setAndContinue(POSE);
        }
        if (s.abilityActive()) return state.setAndContinue(DASH);
        if (state.isMoving()) return state.setAndContinue(player.isSprinting() ? RUN : WALK);
        return state.setAndContinue(IDLE);
    }

    private PlayState attack(AnimationState<QuickshiftAnimatable> state) {
        Entity e = state.getData(DataTickets.ENTITY);
        if (e instanceof Player player && player.swinging) {
            return state.setAndContinue(ATTACK);
        }
        state.getController().forceAnimationReset();
        return PlayState.STOP;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
