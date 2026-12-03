package com.daubauto.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class DaubAutoClient implements ClientModInitializer {
    public static final String MOD_ID = "excrain";

    /** Shared session: survives closing the GUI so painting keeps going. */
    public static final DaubAutomation AUTOMATION = new DaubAutomation();
    public static final DaubCommandAdapter ADAPTER = new DaubCommandAdapter();

    @Override
    public void onInitializeClient() {
        AUTOMATION.setAdapter(ADAPTER);
        ClientTickEvents.END_CLIENT_TICK.register(client -> AUTOMATION.tick());

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            // Single entry point: /excrain opens the menu (upload PNG, start/pause/stop).
            dispatcher.register(ClientCommands.literal("excrain")
                .executes(ctx -> openMenu())
                .then(ClientCommands.literal("status").executes(ctx -> {
                    ctx.getSource().sendFeedback(Component.literal(AUTOMATION.statusLine()));
                    return 1;
                }))
                .then(ClientCommands.literal("start").executes(ctx -> {
                    AUTOMATION.start();
                    ctx.getSource().sendFeedback(Component.literal(AUTOMATION.message()));
                    return 1;
                }))
                .then(ClientCommands.literal("pause").executes(ctx -> {
                    AUTOMATION.togglePause();
                    ctx.getSource().sendFeedback(Component.literal(AUTOMATION.message()));
                    return 1;
                }))
                .then(ClientCommands.literal("stop").executes(ctx -> {
                    AUTOMATION.stop();
                    ctx.getSource().sendFeedback(Component.literal(AUTOMATION.message()));
                    return 1;
                }))
                .then(ClientCommands.literal("calib")
                    .then(ClientCommands.literal("tl").executes(ctx -> calib(ctx.getSource(), true)))
                    .then(ClientCommands.literal("br").executes(ctx -> calib(ctx.getSource(), false)))));
        });
    }

    private static int calib(FabricClientCommandSource source, boolean topLeft) {
        String corner = topLeft ? "левый верхний (tl)" : "правый нижний (br)";
        String text = ADAPTER.calibrate(topLeft)
            ? "Угол " + corner + " сохранён. " + (ADAPTER.isCalibrated() ? "Калибровка готова." : "Теперь второй угол.")
            : "Нет игрока в мире";
        source.sendFeedback(Component.literal(text));
        return 1;
    }

    private static int openMenu() {
    Minecraft client = Minecraft.getInstance();
    client.execute(() -> client.gui.setScreen(new DaubScreen()));
    return 1;
}
    }

