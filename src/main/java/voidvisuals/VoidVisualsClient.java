package voidvisuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import voidvisuals.command.VisualsCommand;
import voidvisuals.config.VisualsConfig;
import voidvisuals.render.EspRenderer;

/**
 * Void Visuals — клиентский мод с ESP-визуалами для Minecraft (Fabric).
 *
 * Функции:
 *  - подсветка игроков сквозь стены (боксы / заливка / трассеры / ники / HP);
 *  - подсветка мобов и выброшенных предметов;
 *  - ChestESP — подсветка сундуков и контейнеров (открытые — другим цветом);
 *  - OreESP — подсветка руд;
 *  - переключение на горячую клавишу + чат-команды /visuals.
 */
public final class VoidVisualsClient implements ClientModInitializer {

    public static VisualsConfig CONFIG = new VisualsConfig();

    /** Клавиша вкл/выкл всех визуалов (по умолчанию K). */
    private KeyBinding toggleKey;
    private boolean enabled = true;
    private boolean wasPressed = false;

    @Override
    public void onInitializeClient() {
        CONFIG = VisualsConfig.load();

        toggleKey = KeyBindingHelper.register(this);

        // 3D-рендер боксов — после отрисовки сущностей, со снятым тестом глубины.
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (!enabled || context.matrixStack() == null) return;
            EspRenderer.render(context.matrixStack(), context.tickDelta(), CONFIG);
        });

        // 2D-подписи поверх мира.
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
            if (!enabled) return;
            EspRenderer.renderLabels(ctx, CONFIG);
        });

        // Чат-команды.
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess) -> VisualsCommand.register(dispatcher));

        // Горячая клавиша.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean pressed = toggleKey.wasPressed();
            if (pressed && !wasPressed) {
                enabled = !enabled;
                client.player.sendMessage(
                        Text.literal("§b[Void Visuals] §rвизуалы " + (enabled ? "§aвкл" : "§cвыкл")),
                        true);
            }
            wasPressed = pressed;
        });

        Runtime.getRuntime().addShutdownHook(new Thread(CONFIG::save));
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Вспомогательный класс для регистрации кейбинда. */
    private static final class KeyBindingHelper {
        static KeyBinding register(VoidVisualsClient mod) {
            KeyBinding kb = new KeyBinding(
                    "key.void-visuals.toggle",
                    InputUtil.Type.KEYSYM,
                    GLFW.GLFW_KEY_K,
                    "category.void-visuals");
            net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(kb);
            return kb;
        }
    }
}
