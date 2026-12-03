package dev.leivur.chesttoshulker.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.leivur.chesttoshulker.ChestToShulker;
import dev.leivur.chesttoshulker.data.ConfigEditor;
import dev.leivur.chesttoshulker.data.ModConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** /chesttoshulker reload | show | get <option> | set <option> <value>, for operators (permission level 2). */
public final class ChestCommands {
    private ChestCommands() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("chesttoshulker")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("reload").executes(ctx -> {
                    ChestToShulker.reloadConfig();
                    ctx.getSource().sendSuccess(() -> Component.literal("ChestToShulker config reloaded."), true);
                    return 1;
                }))
                .then(Commands.literal("show").executes(ctx -> {
                    ModConfig cfg = ModConfig.get();
                    for (String name : ConfigEditor.options(ModConfig.class)) {
                        String line = name + " = " + ConfigEditor.get(cfg, name);
                        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
                    }
                    return 1;
                }))
                .then(Commands.literal("get")
                        .then(Commands.argument("option", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(ConfigEditor.options(ModConfig.class), b))
                                .executes(ctx -> {
                                    String name = StringArgumentType.getString(ctx, "option");
                                    String value = ConfigEditor.get(ModConfig.get(), name);
                                    if (value == null) {
                                        ctx.getSource().sendFailure(Component.literal("Unknown option '" + name + "'."));
                                        return 0;
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.literal(name + " = " + value), false);
                                    return 1;
                                })))
                .then(Commands.literal("set")
                        .then(Commands.argument("option", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(ConfigEditor.options(ModConfig.class), b))
                                .then(Commands.argument("value", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            ModConfig cfg = ModConfig.get();
                                            ConfigEditor.Result r = ConfigEditor.set(cfg, StringArgumentType.getString(ctx, "option"),
                                                    StringArgumentType.getString(ctx, "value"));
                                            if (!r.ok()) {
                                                ctx.getSource().sendFailure(Component.literal(r.message()));
                                                return 0;
                                            }
                                            cfg.clamp();
                                            ModConfig.save();
                                            ChestToShulker.reloadConfigRules();
                                            ctx.getSource().sendSuccess(() -> Component.literal("Saved: " + r.message()), true);
                                            return 1;
                                        }))));
    }
}
