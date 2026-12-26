package dev.luckyfly;

import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.util.TriState;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class LuckyFly implements DedicatedServerModInitializer {
    private static final String SELF = "luckyfly.flyme";
    private static final String OTHERS = "luckyfly.flyme.others";
    private static final String FLY = "luckyfly.fly";
    private static final String DENIED = "你还没有飞行权限，请联系腐竹购买";
    // 仅记录开启的 UUID，全部读写均在服务端线程执行。
    private final Set<UUID> enabled = new HashSet<>();
    private FlyConfig config;
    private boolean luckPerms;

    @Override
    public void onInitializeServer() {
        config = FlyConfig.load();
        luckPerms = FabricLoader.getInstance().isModLoaded("luckperms");
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
            dispatcher.register(Commands.literal("flyme")
                .executes(ctx -> toggle(ctx.getSource(), ctx.getSource().getPlayerOrException(), false))
                .then(Commands.argument("player", EntityArgument.player())
                    .executes(ctx -> toggle(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), true)))));

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damage) -> {
            if (config.disableOnDeath && entity instanceof ServerPlayer player) forget(player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((old, player, alive) -> {
            if (!alive && config.disableOnDeath) enabled.remove(player.getUUID());
            refresh(player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (config.disableOnQuit) forget(handler.player);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> refresh(handler.player));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // 在线期间复查限时权限；切回生存时也由这里恢复开关。
            if (enabled.isEmpty() || server.getTickCount() % 20 != 0) return;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (enabled.contains(player.getUUID()) && player.isAlive()) refresh(player);
            }
        });
    }

    private boolean allowed(CommandSourceStack source, String node) {
        var result = Permissions.getPermissionValue(source, node);
        if (result != TriState.DEFAULT) return result == TriState.TRUE;
        // 已加载 LP 时，未设置节点或未接入后端均不回退到 OP。
        return !luckPerms && config.allowOpFallback && source.hasPermission(config.fallbackOpLevel);
    }

    private boolean eligible(ServerPlayer player) {
        var source = player.createCommandSourceStack();
        return allowed(source, SELF) && (!config.requireFlyNode || allowed(source, FLY));
    }

    private int toggle(CommandSourceStack source, ServerPlayer player, boolean named) {
        boolean self = source.getEntity() == player;
        if (named && !allowed(source, OTHERS)) return fail(source, "你没有指定玩家的权限");
        if (self && !eligible(player)) {
            forget(player);
            return fail(source, DENIED);
        }
        if (!supported(player)) return fail(source, "仅生存或冒险模式可使用飞行开关");
        if (!player.isAlive()) return fail(source, "请等待玩家重生");
        boolean enable = !enabled.contains(player.getUUID());
        if (enable && !self && !eligible(player)) return fail(source, "目标玩家还没有飞行权限");
        if (enable) enabled.add(player.getUUID());
        else enabled.remove(player.getUUID());
        apply(player, enable);
        String status = enable ? "已开启飞行，双击跳跃键起飞" : "已关闭飞行";
        player.sendSystemMessage(Component.literal(status));
        if (!self) source.sendSuccess(() -> Component.literal(player.getScoreboardName() + "：" + status), true);
        return 1;
    }

    private static int fail(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message));
        return 0;
    }

    private void refresh(ServerPlayer player) {
        if (!enabled.contains(player.getUUID())) return;
        if (!eligible(player)) {
            forget(player);
            if (supported(player)) player.sendSystemMessage(Component.literal("飞行权限已失效，飞行已关闭"));
        } else if (player.isAlive()) apply(player, true);
    }

    private void forget(ServerPlayer player) {
        if (enabled.remove(player.getUUID())) apply(player, false);
    }

    private static boolean supported(ServerPlayer player) {
        var mode = player.gameMode.getGameModeForPlayer();
        return mode == GameType.SURVIVAL || mode == GameType.ADVENTURE;
    }

    private static void apply(ServerPlayer player, boolean enable) {
        if (!supported(player)) return;
        var abilities = player.getAbilities();
        if (abilities.mayfly == enable && (enable || !abilities.flying)) return;
        abilities.mayfly = enable;
        if (!enable) abilities.flying = false;
        player.onUpdateAbilities();
    }
}
