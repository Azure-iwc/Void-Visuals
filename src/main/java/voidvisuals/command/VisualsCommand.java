package voidvisuals.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.text.Text;
import voidvisuals.VoidVisuals;
import voidvisuals.config.VisualsConfig;

/**
 * Чат-команды визуалов (клиентские):
 *   /visuals <player|mob|item|boxes|filled|tracers|names|health|chest> [true|false]
 *   /visuals distance <1..256>
 *   /visuals color player FFFF5555
 *   /visuals reload | save | list
 */
public final class VisualsCommand {

    private static VisualsConfig cfg() {
        return voidvisuals.VoidVisualsClient.CONFIG;
    }

    public static void register(CommandDispatcher<FabricClientCommandSource> d) {
        d.register(ClientCommandManager.literal("visuals")
                .then(ClientCommandManager.literal("player")
                        .executes(ctx -> toggle(ctx, "playerEsp"))
                        .then(ClientCommandManager.argument("on", BoolArgumentType.bool())
                                .executes(ctx -> setBool(ctx, "playerEsp"))))
                .then(ClientCommandManager.literal("mob")
                        .executes(ctx -> toggle(ctx, "mobEsp"))
                        .then(ClientCommandManager.argument("on", BoolArgumentType.bool())
                                .executes(ctx -> setBool(ctx, "mobEsp"))))
                .then(ClientCommandManager.literal("item")
                        .executes(ctx -> toggle(ctx, "itemEsp"))
                        .then(ClientCommandManager.argument("on", BoolArgumentType.bool())
                                .executes(ctx -> setBool(ctx, "itemEsp"))))
                .then(ClientCommandManager.literal("boxes")
                        .executes(ctx -> toggle(ctx, "espBoxes"))
                        .then(ClientCommandManager.argument("on", BoolArgumentType.bool())
                                .executes(ctx -> setBool(ctx, "espBoxes"))))
                .then(ClientCommandManager.literal("filled")
                        .executes(ctx -> toggle(ctx, "espFilled"))
                        .then(ClientCommandManager.argument("on", BoolArgumentType.bool())
                                .executes(ctx -> setBool(ctx, "espFilled"))))
                .then(ClientCommandManager.literal("tracers")
                        .executes(ctx -> toggle(ctx, "espTracers"))
                        .then(ClientCommandManager.argument("on", BoolArgumentType.bool())
                                .executes(ctx -> setBool(ctx, "espTracers"))))
                .then(ClientCommandManager.literal("names")
                        .executes(ctx -> toggle(ctx, "espNames"))
                        .then(ClientCommandManager.argument("on", BoolArgumentType.bool())
                                .executes(ctx -> setBool(ctx, "espNames"))))
                .then(ClientCommandManager.literal("health")
                        .executes(ctx -> toggle(ctx, "espHealth"))
                        .then(ClientCommandManager.argument("on", BoolArgumentType.bool())
                                .executes(ctx -> setBool(ctx, "espHealth"))))
                .then(ClientCommandManager.literal("chest")
                        .executes(ctx -> toggle(ctx, "chestEsp"))
                        .then(ClientCommandManager.argument("on", BoolArgumentType.bool())
                                .executes(ctx -> setBool(ctx, "chestEsp"))))
                .then(ClientCommandManager.literal("ore")
                        .executes(ctx -> toggle(ctx, "oreEsp"))
                        .then(ClientCommandManager.argument("on", BoolArgumentType.bool())
                                .executes(ctx -> setBool(ctx, "oreEsp"))))
                .then(ClientCommandManager.literal("distance")
                        .then(ClientCommandManager.argument("m", DoubleArgumentType.doubleArg(1, 512))
                                .executes(ctx -> {
                                    double v = DoubleArgumentType.getDouble(ctx, "m");
                                    if (ctx.getInput().contains("chest")) { /* noop */ }
                                    cfg().maxEntityDistance = v;
                                    cfg().save();
                                    return ok(ctx, "Дистанция ESP: " + v + " м");
                                })))
                .then(ClientCommandManager.literal("color")
                        .then(ClientCommandManager.argument("target",
                                        com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((ctx, sb) -> {
                                    sb.suggest("player"); sb.suggest("mob"); sb.suggest("chest"); sb.suggest("item");
                                    return sb.buildFuture();
                                })
                                .then(ClientCommandManager.argument("hex", IntegerArgumentType.integer(0, 0xFFFFFF))
                                        .executes(VisualsCommand::setColor))))
                .then(ClientCommandManager.literal("list").executes(VisualsCommand::list))
                .then(ClientCommandManager.literal("save").executes(ctx -> {
                    cfg().save();
                    return ok(ctx, "Конфиг сохранён.");
                }))
                .then(ClientCommandManager.literal("reload").executes(ctx -> {
                    voidvisuals.VoidVisualsClient.CONFIG = VisualsConfig.load();
                    return ok(ctx, "Конфиг перезагружен.");
                })));
    }

    private static int toggle(CommandContext<FabricClientCommandSource> ctx, String field) {
        boolean v = applyField(field, null);
        notify(field + " = " + v);
        return ok(ctx, field + " -> " + onOff(v));
    }

    private static int setBool(CommandContext<FabricClientCommandSource> ctx, String field) {
        boolean v = BoolArgumentType.getBool(ctx, "on");
        applyField(field, v);
        cfg().save();
        return ok(ctx, field + " -> " + onOff(v));
    }

    /** Возвращает новое значение. value == null — инвертировать. */
    private static boolean applyField(String field, Boolean value) {
        VisualsConfig c = cfg();
        boolean cur = switch (field) {
            case "playerEsp" -> c.playerEsp;
            case "mobEsp" -> c.mobEsp;
            case "itemEsp" -> c.itemEsp;
            case "espBoxes" -> c.espBoxes;
            case "espFilled" -> c.espFilled;
            case "espTracers" -> c.espTracers;
            case "espNames" -> c.espNames;
            case "espHealth" -> c.espHealth;
            case "chestEsp" -> c.chestEsp;
            case "oreEsp" -> c.oreEsp;
            default -> false;
        };
        boolean nv = value != null ? value : !cur;
        switch (field) {
            case "playerEsp" -> c.playerEsp = nv;
            case "mobEsp" -> c.mobEsp = nv;
            case "itemEsp" -> c.itemEsp = nv;
            case "espBoxes" -> c.espBoxes = nv;
            case "espFilled" -> c.espFilled = nv;
            case "espTracers" -> c.espTracers = nv;
            case "espNames" -> c.espNames = nv;
            case "espHealth" -> c.espHealth = nv;
            case "chestEsp" -> c.chestEsp = nv;
            case "oreEsp" -> c.oreEsp = nv;
        }
        c.save();
        return nv;
    }

    private static int setColor(CommandContext<FabricClientCommandSource> ctx) {
        String target = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "target");
        int rgb = IntegerArgumentType.getInteger(ctx, "hex");
        VisualsConfig c = cfg();
        switch (target) {
            case "player" -> c.playerColor = rgb;
            case "mob" -> c.mobColor = rgb;
            case "chest" -> c.chestColor = rgb;
            case "item" -> c.itemColor = rgb;
            default -> {
                return err(ctx, "Неизвестная цель цвета: " + target);
            }
        }
        c.save();
        return ok(ctx, "Цвет " + target + " = #%06X".formatted(rgb));
    }

    private static int list(CommandContext<FabricClientCommandSource> ctx) {
        VisualsConfig c = cfg();
        StringBuilder sb = new StringBuilder();
        sb.append("§bVoid Visuals §7— настройки:\n");
        sb.append(" PlayerESP: ").append(onOff(c.playerEsp))
          .append(" | MobESP: ").append(onOff(c.mobEsp))
          .append(" | ItemESP: ").append(onOff(c.itemEsp)).append("\n");
        sb.append(" Boxes: ").append(onOff(c.espBoxes))
          .append(" | Filled: ").append(onOff(c.espFilled))
          .append(" | Tracers: ").append(onOff(c.espTracers))
          .append(" | Names: ").append(onOff(c.espNames))
          .append(" | Health: ").append(onOff(c.espHealth)).append("\n");
        sb.append(" ChestESP: ").append(onOff(c.chestEsp))
          .append(" (радиус ").append((int) c.chestDistance).append(" м)")
          .append(" | OreESP: ").append(onOff(c.oreEsp))
          .append(" (радиус ").append(c.oreDistance).append(" м)").append("\n");
        sb.append(" Дистанция сущностей: ").append((int) c.maxEntityDistance).append(" м");
        ctx.getSource().sendFeedback(Text.literal(sb.toString()));
        return 1;
    }

    private static void notify(String msg) {
        System.out.println("[" + VoidVisuals.MOD_NAME + "] " + msg);
    }

    private static String onOff(boolean b) {
        return b ? "§aвкл" : "§cвыкл";
    }

    private static int ok(CommandContext<FabricClientCommandSource> ctx, String msg) {
        ctx.getSource().sendFeedback(Text.literal("§a[Visuals] §r" + msg));
        notify(msg);
        return 1;
    }

    private static int err(CommandContext<FabricClientCommandSource> ctx, String msg) {
        ctx.getSource().sendError(Text.literal("§c[Visuals] " + msg));
        return 0;
    }
}
