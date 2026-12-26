package dev.luckyfly;

import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;

final class FlyConfig {
    boolean allowOpFallback = true;
    int fallbackOpLevel = 2;
    boolean disableOnQuit = true;
    boolean disableOnDeath = true;
    boolean requireFlyNode = false;

    static FlyConfig load() {
        var file = FabricLoader.getInstance().getConfigDir().resolve("luckyfly.json");
        var gson = new GsonBuilder().setPrettyPrinting().create();
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                var defaults = new FlyConfig();
                Files.writeString(file, gson.toJson(defaults), StandardOpenOption.CREATE_NEW);
                return defaults;
            }
            var config = gson.fromJson(Files.readString(file), FlyConfig.class);
            // 等级 0 会给所有玩家放行，配置异常时保留原文件并停止加载。
            if (config == null || config.fallbackOpLevel < 1 || config.fallbackOpLevel > 4)
                throw new IllegalArgumentException("配置为空或 fallbackOpLevel 不在 1 至 4 之间");
            return config;
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("请检查飞行配置：" + file, e);
        }
    }
}
