package dev.alienshift.client.form;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.alienshift.AlienShift;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Client-only tools for looking at form models: {@code /asdebug yaw <degrees>} turns the drawn model
 * (the camera stays), {@code /asdebug anim <name>|off} forces an animation, e.g. {@code walk}, {@code /asdebug spin <deg/s>}
 * turns it continuously and {@code /asdebug zoom <factor>} narrows the field of view.
 */
@EventBusSubscriber(modid = AlienShift.MOD_ID, value = Dist.CLIENT)
public final class FormDebug {
    static float yaw;
    static String anim;
    /** FOV multiplier, below 1 zooms in. */
    public static float zoom = 1f;
    /** Turntable speed in degrees per second, 0 to stop. */
    static float spin;

    private static final String[] CYCLE = {"idle", "walk", "run", "dash", "attack"};

    /** The forced animation right now: {@code cycle} steps through all of them, two seconds each. */
    static String anim() {
        if (!"cycle".equals(anim)) return anim;
        return CYCLE[(int) (System.currentTimeMillis() / 2000L % CYCLE.length)];
    }

    /** Extra model yaw right now. */
    static float yaw() {
        return yaw + (spin == 0 ? 0 : (System.currentTimeMillis() % 3_600_000L) / 1000f * spin);
    }

    @SubscribeEvent
    static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("asdebug")
                .then(Commands.literal("yaw").then(Commands.argument("degrees", FloatArgumentType.floatArg())
                        .executes(c -> {
                            yaw = FloatArgumentType.getFloat(c, "degrees");
                            c.getSource().sendSystemMessage(Component.literal("model yaw " + yaw));
                            return 1;
                        })))
                .then(Commands.literal("spin").then(Commands.argument("speed", FloatArgumentType.floatArg())
                        .executes(c -> {
                            spin = FloatArgumentType.getFloat(c, "speed");
                            return 1;
                        })))
                .then(Commands.literal("zoom").then(Commands.argument("factor", FloatArgumentType.floatArg(0.05f, 2f))
                        .executes(c -> {
                            zoom = FloatArgumentType.getFloat(c, "factor");
                            return 1;
                        })))
                .then(Commands.literal("anim").then(Commands.argument("name", StringArgumentType.word())
                        .executes(c -> {
                            String name = StringArgumentType.getString(c, "name");
                            anim = name.equals("off") ? null : name;
                            c.getSource().sendSystemMessage(Component.literal("forced animation " + anim));
                            return 1;
                        }))));
    }

    private FormDebug() {}
}
