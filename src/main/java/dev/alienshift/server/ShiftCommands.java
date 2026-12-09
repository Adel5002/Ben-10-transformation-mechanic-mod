package dev.alienshift.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.alienshift.AlienShift;
import dev.alienshift.form.ShiftForm;
import dev.alienshift.form.ShiftForms;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /alienshift ... — operator commands for testing the mechanic. */
@EventBusSubscriber(modid = AlienShift.MOD_ID)
public final class ShiftCommands {
    private static final SimpleCommandExceptionType UNKNOWN_FORM =
            new SimpleCommandExceptionType(Component.translatable("command.alienshift.unknown_form"));
    private static final SimpleCommandExceptionType BUSY =
            new SimpleCommandExceptionType(Component.translatable("command.alienshift.busy"));

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal(AlienShift.MOD_ID)
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("transform")
                        .then(Commands.argument("form", ResourceLocationArgument.id())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggestResource(
                                        ShiftForms.all().stream().map(ShiftForm::id), b))
                                .executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    ShiftForm form = ShiftForms.byId(ResourceLocationArgument.getId(ctx, "form").toString())
                                            .orElseThrow(UNKNOWN_FORM::create);
                                    if (!ShiftServer.forceTransform(p, form)) throw BUSY.create();
                                    return 1;
                                })))
                .then(Commands.literal("revert").executes(ctx -> {
                    if (!ShiftServer.forceRevert(ctx.getSource().getPlayerOrException())) throw BUSY.create();
                    return 1;
                }))
                .then(Commands.literal("timeleft")
                        .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 3600)).executes(ctx -> {
                            ShiftServer.setTimeLeft(ctx.getSource().getPlayerOrException(),
                                    IntegerArgumentType.getInteger(ctx, "seconds") * 20);
                            return 1;
                        })))
                .then(Commands.literal("recharge").executes(ctx -> {
                    ShiftServer.clearRecharge(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("status").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    ctx.getSource().sendSuccess(() -> Component.literal(ShiftServer.state(p).toString()), false);
                    return 1;
                })));
    }

    private ShiftCommands() {}
}
