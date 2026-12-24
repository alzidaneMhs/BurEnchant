package io.github.azenenen.burenchant.core;

import io.github.azenenen.burenchant.core.ConfigurationService.ReloadResult;
import io.github.azenenen.burenchant.custom.DefinitionManager;
import java.util.ArrayList;
import java.util.List;

/** Reloads settings, messages and enchantments together: either everything changes or nothing. */
public final class ReloadService {

    private final ConfigurationService configuration;
    private final DefinitionManager definitions;

    public ReloadService(ConfigurationService configuration, DefinitionManager definitions) {
        this.configuration = configuration;
        this.definitions = definitions;
    }

    public ReloadResult reload() {
        PluginConfiguration previous = configuration.active();
        ReloadResult configurationResult = configuration.reload();
        List<ConfigIssue> issues = new ArrayList<>(configurationResult.issues());
        if (!configurationResult.applied()) {
            // Definitions are still checked, so that all problems are reported at once.
            issues.addAll(definitions.validate());
            return new ReloadResult(false, issues);
        }
        ReloadResult definitionResult = definitions.reload();
        issues.addAll(definitionResult.issues());
        if (!definitionResult.applied()) {
            configuration.restore(previous);
        }
        return new ReloadResult(definitionResult.applied(), issues);
    }
}
