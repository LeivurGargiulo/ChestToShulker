package dev.leivur.chesttoshulker;

import dev.leivur.chesttoshulker.command.ChestCommands;
import dev.leivur.chesttoshulker.data.ModConfig;
import dev.leivur.chesttoshulker.filter.ItemMatcher;
import dev.leivur.chesttoshulker.group.GroupMode;
import dev.leivur.chesttoshulker.group.Grouper;
import dev.leivur.chesttoshulker.job.OrganizeJob;
import dev.leivur.chesttoshulker.net.CancelPayload;
import dev.leivur.chesttoshulker.net.ProgressPayload;
import dev.leivur.chesttoshulker.net.RequestPayload;
import dev.leivur.chesttoshulker.net.UnloadPayload;
import dev.leivur.chesttoshulker.job.ShulkerUnloader;
import net.minecraft.world.inventory.ChestMenu;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ChestToShulker implements ModInitializer {
    public static final String MOD_ID = "chesttoshulker";
    public static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(MOD_ID);
    private static final Map<UUID, OrganizeJob> JOBS = new HashMap<>();
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();

    @Override
    public void onInitialize() {
        ModConfig.load();
        Grouper.reload(ModConfig.get());
        PayloadTypeRegistry.serverboundPlay().register(RequestPayload.TYPE, RequestPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CancelPayload.TYPE, CancelPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(UnloadPayload.TYPE, UnloadPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ProgressPayload.TYPE, ProgressPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(RequestPayload.TYPE, (payload, context) ->
                context.server().execute(() -> start(context.player(), payload)));
        ServerPlayNetworking.registerGlobalReceiver(CancelPayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    OrganizeJob job = JOBS.remove(context.player().getUUID());
                    if (job != null) job.cancel();
                }));

        ServerPlayNetworking.registerGlobalReceiver(UnloadPayload.TYPE, (payload, context) ->
                context.server().execute(() -> unload(context.player())));

        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, environment) ->
                dispatcher.register(ChestCommands.build()));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (JOBS.isEmpty()) return;
            JOBS.values().removeIf(job -> {
                job.tick();
                return job.isFinished();
            });
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            OrganizeJob job = JOBS.remove(handler.getPlayer().getUUID());
            if (job != null) job.cancel();
            COOLDOWN.remove(handler.getPlayer().getUUID());
        });
    }

    /** Re-reads config.json and rebuilds the category rules (used by /chesttoshulker reload). */
    public static void reloadConfig() {
        ModConfig.load();
        Grouper.reload(ModConfig.get());
    }

    /** Rebuilds the category and filter rules from the in-memory config (after /chesttoshulker set). */
    public static void reloadConfigRules() {
        Grouper.reload(ModConfig.get());
    }

    /** True while the player has a running job (used by tests). */
    public static boolean hasJob(UUID id) {
        return JOBS.containsKey(id);
    }

    /** Starts a job without cooldown or networking; progress goes to {@code reporter}. */
    public static void startJob(ServerPlayer player, OrganizeJob.Options options,
                                java.util.function.Consumer<ProgressPayload> reporter) {
        if (JOBS.containsKey(player.getUUID())) return;
        JOBS.put(player.getUUID(), new OrganizeJob(player, options, reporter));
    }

    static void start(ServerPlayer player, RequestPayload req) {
        UUID id = player.getUUID();
        if (JOBS.containsKey(id) || !player.isAlive() || player.isSpectator()) return;
        ModConfig cfg = ModConfig.get();
        if (!cfg.enabled) {
            player.sendSystemMessage(Component.translatable("chesttoshulker.disabled"), true);
            return;
        }
        if (cfg.disabledDimensions.contains(player.level().dimension().identifier().toString())) {
            player.sendSystemMessage(Component.translatable("chesttoshulker.disabled_here"), true);
            return;
        }
        long now = player.level().getGameTime();
        Long until = COOLDOWN.get(id);
        if (until != null && now < until) {
            player.sendSystemMessage(Component.translatable("chesttoshulker.cooldown"), true);
            return;
        }
        COOLDOWN.put(id, now + ModConfig.get().cooldownTicks);
        var options = new OrganizeJob.Options(GroupMode.byOrdinal(req.mode()), req.radius(), req.mixOverflow(),
                ItemMatcher.parseString(req.include()), ItemMatcher.parseString(req.exclude()));
        startJob(player, options, p -> {
            if (ServerPlayNetworking.canSend(player, ProgressPayload.TYPE)) ServerPlayNetworking.send(player, p);
        });
    }

    static void unload(ServerPlayer player) {
        UUID id = player.getUUID();
        if (JOBS.containsKey(id) || !player.isAlive() || player.isSpectator()) return;
        ModConfig cfg = ModConfig.get();
        if (!cfg.enabled) {
            player.sendSystemMessage(Component.translatable("chesttoshulker.disabled"), true);
            return;
        }
        if (cfg.disabledDimensions.contains(player.level().dimension().identifier().toString())) {
            player.sendSystemMessage(Component.translatable("chesttoshulker.disabled_here"), true);
            return;
        }
        if (!(player.containerMenu instanceof ChestMenu menu) || !menu.stillValid(player)) return;
        long now = player.level().getGameTime();
        Long until = COOLDOWN.get(id);
        if (until != null && now < until) {
            player.sendSystemMessage(Component.translatable("chesttoshulker.cooldown"), true);
            return;
        }
        COOLDOWN.put(id, now + Math.min(cfg.cooldownTicks, 10));
        var black = ItemMatcher.parse(cfg.blacklist);
        var white = ItemMatcher.parse(cfg.whitelist);
        ShulkerUnloader.Result r = ShulkerUnloader.unload(player.getInventory(), menu.getContainer(),
                s -> !black.matches(s) && (white.isEmpty() || white.matches(s)));
        menu.broadcastChanges();
        player.sendSystemMessage(switch (r.status()) {
            case NO_SHULKERS -> Component.translatable("chesttoshulker.unload.no_shulkers");
            case CHEST_FULL -> Component.translatable("chesttoshulker.unload.chest_full");
            case OK -> Component.translatable("chesttoshulker.unload.done", r.moved(), r.shulkers());
        }, true);
    }
}
