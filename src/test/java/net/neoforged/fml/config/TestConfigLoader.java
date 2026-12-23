package net.neoforged.fml.config;

import com.electronwill.nightconfig.core.CommentedConfig;

/** Use FML's sealed implementation with an already-correct in-memory config, without a mod container. */
public final class TestConfigLoader {
    private TestConfigLoader() {}

    public static IConfigSpec.ILoadedConfig loaded(CommentedConfig config) {
        return new LoadedConfig(config, null, null);
    }
}
