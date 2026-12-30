package io.github.azenenen.burenchant.command;

import io.github.azenenen.burenchant.core.ConfigIssue;
import io.github.azenenen.burenchant.core.ConfigurationService.ReloadResult;
import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.ObtainingSettings;
import io.github.azenenen.burenchant.core.Permissions;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import io.github.azenenen.burenchant.definition.Rarity;
import io.github.azenenen.burenchant.engine.RegisteredEnchantment;
import io.github.azenenen.burenchant.gui.Descriptions;
import io.github.azenenen.burenchant.gui.Menus;
import io.github.azenenen.burenchant.item.ApplicationListener;
import io.github.azenenen.burenchant.item.EnchantmentItems.Problem;
import io.github.azenenen.burenchant.item.EnchantmentItems.Result;
import io.github.azenenen.burenchant.item.ItemEnchantments;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Handles {@code /burenchant}. */
public final class BurEnchantCommand implements TabExecutor {

    private static final int LIST_PAGE_SIZE = 10;
    private static final int MAX_ISSUES_IN_CHAT = 10;

    /** Ends a command with a message for the sender. */
    private static final class CommandProblem extends Exception {
        private static final long serialVersionUID = 1L;
        private final transient Component message;

        private CommandProblem(Component message) {
            super(null, null, false, false);
            this.message = message;
        }
    }

    @FunctionalInterface
    private interface Action {
        /** @param args without the subcommand itself */
        void run(CommandSender sender, List<String> args) throws CommandProblem, IOException;
    }

    /** Suggests values for the argument at {@code index}, starting at 0. */
    @FunctionalInterface
    private interface Suggestions {
        Stream<String> get(CommandSender sender, List<String> args, int index);
    }

    private record Subcommand(String permission, String arguments, int required, MessageKey description,
                              Action action, Suggestions suggestions) {
    }

    private final Services services;
    private final Consumer<ReloadResult> reloadListener;
    private final Map<String, Subcommand> subcommands = new LinkedHashMap<>();

    /** @param reloadListener told about every reload, so that its outcome also reaches the server log */
    public BurEnchantCommand(Services services, Consumer<ReloadResult> reloadListener) {
        this.services = services;
        this.reloadListener = reloadListener;
        registerAll();
    }

    private void registerAll() {
        Suggestions none = (sender, args, index) -> Stream.empty();
        Suggestions anyId = ids(entry -> true);
        add("help", Permissions.USE, "", 0, MessageKey.HELP_HELP, (sender, args) -> help(sender), none);
        add("menu", Permissions.USE, "", 0, MessageKey.HELP_MENU,
                (sender, args) -> Menus.main(services, player(sender)), none);
        add("list", Permissions.USE, "[page]", 0, MessageKey.HELP_LIST, this::list, none);
        add("info", Permissions.USE, "<id>", 1, MessageKey.HELP_INFO, this::info, (sender, args, index) ->
                index == 0 ? visible(sender).map(entry -> shortId(entry.definition().id())) : Stream.empty());
        add("rarities", Permissions.USE, "", 0, MessageKey.HELP_RARITIES, (sender, args) -> rarities(sender), none);
        add("give", Permissions.GIVE, "<player> <id> [level]", 2, MessageKey.HELP_GIVE, this::give,
                (sender, args, index) -> switch (index) {
                    case 0 -> services.plugin().getServer().getOnlinePlayers().stream().map(Player::getName);
                    case 1 -> anyId.get(sender, args, 0);
                    case 2 -> levels(args.get(1));
                    default -> Stream.empty();
                });
        add("apply", Permissions.GIVE, "<id> [level]", 1, MessageKey.HELP_APPLY, this::apply,
                (sender, args, index) -> index == 1 ? levels(args.get(0)) : anyId.get(sender, args, index));
        add("remove", Permissions.GIVE, "<id>", 1, MessageKey.HELP_REMOVE, this::remove, (sender, args, index) ->
                index == 0 && sender instanceof Player player
                        ? ItemEnchantments.read(player.getInventory().getItemInMainHand()).levels().keySet().stream()
                                .map(BurEnchantCommand::shortId)
                        : Stream.empty());
        add("create", Permissions.CREATE, "", 0, MessageKey.HELP_CREATE,
                (sender, args) -> Menus.create(services, player(sender)), none);
        add("editor", Permissions.EDIT, "[id]", 0, MessageKey.HELP_EDITOR, this::editor,
                ids(entry -> !entry.builtin()));
        add("enable", Permissions.EDIT, "<id>", 1, MessageKey.HELP_ENABLE,
                (sender, args) -> setEnabled(sender, args, true), ids(entry -> !entry.definition().enabled()));
        add("disable", Permissions.EDIT, "<id>", 1, MessageKey.HELP_DISABLE,
                (sender, args) -> setEnabled(sender, args, false), ids(entry -> entry.definition().enabled()));
        add("delete", Permissions.DELETE, "<id> [confirm]", 1, MessageKey.HELP_DELETE, this::delete,
                ids(entry -> !entry.builtin()));
        add("validate", Permissions.RELOAD, "", 0, MessageKey.HELP_VALIDATE, (sender, args) -> {
            List<ConfigIssue> issues = services.definitions().validate();
            if (issues.isEmpty()) {
                services.send(sender, MessageKey.VALIDATE_OK);
            }
            sendIssues(sender, issues);
        }, none);
        add("reload", Permissions.RELOAD, "", 0, MessageKey.HELP_RELOAD, (sender, args) -> reload(sender), none);
        add("export", Permissions.EXPORT, "<id>", 1, MessageKey.HELP_EXPORT, (sender, args) ->
                services.send(sender, MessageKey.EXPORTED, Placeholder.unparsed("file",
                        services.definitions().export(find(args.get(0)).definition()))), anyId);
        add("import", Permissions.IMPORT, "<file> [replace]", 1, MessageKey.HELP_IMPORT, this::importFile,
                (sender, args, index) ->
                        index == 0 ? services.definitions().importable().stream() : Stream.empty());
        add("debug", Permissions.DEBUG, "", 0, MessageKey.HELP_DEBUG, (sender, args) -> services.send(sender,
                services.debug().toggle(player(sender)) ? MessageKey.DEBUG_ON : MessageKey.DEBUG_OFF), none);
    }

    private void add(String name, String permission, String arguments, int required, MessageKey description,
                     Action action, Suggestions suggestions) {
        subcommands.put(name, new Subcommand(permission, arguments, required, description, action, suggestions));
    }

    /** Without arguments, players get the menu and the console gets the help. */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = args.length > 0 ? args[0].toLowerCase(Locale.ROOT)
                : sender instanceof Player ? "menu" : "help";
        Subcommand subcommand = subcommands.get(name);
        if (subcommand == null) {
            services.send(sender, MessageKey.UNKNOWN_COMMAND, Placeholder.unparsed("input", args[0]),
                    Placeholder.unparsed("label", label));
            return true;
        }
        if (!sender.hasPermission(subcommand.permission())) {
            services.send(sender, MessageKey.NO_PERMISSION);
            return true;
        }
        List<String> rest = args.length == 0 ? List.of() : List.of(args).subList(1, args.length);
        if (rest.size() < subcommand.required()) {
            services.send(sender, MessageKey.USAGE, Placeholder.unparsed("usage", usage(name, subcommand)));
            return true;
        }
        try {
            subcommand.action().run(sender, rest);
        } catch (CommandProblem problem) {
            sender.sendMessage(problem.message);
        } catch (IOException exception) {
            services.send(sender, MessageKey.ACTION_FAILED,
                    Placeholder.unparsed("reason", String.valueOf(exception.getMessage())));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        Stream<String> suggestions;
        if (args.length == 1) {
            suggestions = subcommands.entrySet().stream()
                    .filter(entry -> sender.hasPermission(entry.getValue().permission())).map(Map.Entry::getKey);
        } else {
            Subcommand subcommand = subcommands.get(args[0].toLowerCase(Locale.ROOT));
            if (subcommand == null || !sender.hasPermission(subcommand.permission())) {
                return List.of();
            }
            List<String> rest = List.of(args).subList(1, args.length);
            suggestions = subcommand.suggestions().get(sender, rest, rest.size() - 1);
        }
        return suggestions.filter(text -> text.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }

    private void help(CommandSender sender) {
        services.send(sender, MessageKey.HELP_HEADER);
        subcommands.forEach((name, subcommand) -> {
            if (sender.hasPermission(subcommand.permission())) {
                sender.sendMessage(services.messages().render(MessageKey.HELP_ENTRY,
                        Placeholder.unparsed("usage", usage(name, subcommand)),
                        Placeholder.component("description", services.messages().render(subcommand.description()))));
            }
        });
    }

    private static String usage(String name, Subcommand subcommand) {
        return ("/be " + name + " " + subcommand.arguments()).trim();
    }

    private void list(CommandSender sender, List<String> args) {
        List<RegisteredEnchantment> entries = visible(sender).toList();
        int pages = Math.max(1, (entries.size() + LIST_PAGE_SIZE - 1) / LIST_PAGE_SIZE);
        int page = args.isEmpty() ? 1 : Math.max(1, Math.min(pages, parseNumber(args.get(0), 1)));
        services.send(sender, MessageKey.LIST_HEADER, Placeholder.unparsed("page", "" + page),
                Placeholder.unparsed("pages", "" + pages));
        entries.stream().skip((page - 1L) * LIST_PAGE_SIZE).limit(LIST_PAGE_SIZE).forEach(entry ->
                sender.sendMessage(services.messages().render(MessageKey.LIST_ENTRY,
                        Placeholder.component("name", Descriptions.nameWithBadge(services, entry.definition())),
                        Placeholder.unparsed("id", entry.definition().id().toString()),
                        Placeholder.component("state", entry.definition().enabled() ? Component.empty()
                                : services.messages().render(MessageKey.LIST_DISABLED)))));
    }

    private void rarities(CommandSender sender) {
        ObtainingSettings settings = services.configuration().active().settings().obtaining();
        int total = settings.rarityWeights().values().stream().mapToInt(Integer::intValue).sum();
        for (Rarity rarity : Rarity.values()) {
            double chance = total == 0 ? 0 : 100.0 * settings.rarityWeights().get(rarity) / total;
            sender.sendMessage(services.messages().render(MessageKey.RARITY_ENTRY,
                    Placeholder.component("rarity", Component.text(rarity.name(), rarity.color())),
                    Placeholder.unparsed("chance", Text.number(Math.round(chance * 10) / 10.0)),
                    Placeholder.component("sources", Descriptions.sources(services, rarity.sources()))));
            sender.sendMessage(services.messages().render(MessageKey.RARITY_COUNT, Placeholder.unparsed("count",
                    "" + visible(sender).filter(entry -> entry.definition().rarity() == rarity).count())));
            if (settings.vanillaRules()) {
                sender.sendMessage(services.messages().render(MessageKey.RARITY_VANILLA, Placeholder.unparsed("names",
                        RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)
                                .stream().map(Enchantment::getKey)
                                .filter(key -> settings.vanillaRarity(key) == rarity)
                                .map(key -> key.getNamespace().equals(NamespacedKey.MINECRAFT)
                                        ? Text.words(key.getKey()) : key.toString())
                                .sorted().collect(Collectors.joining(", ")))));
            }
        }
    }

    private void info(CommandSender sender, List<String> args) throws CommandProblem {
        EnchantmentDefinition definition = find(args.get(0)).definition();
        if (!definition.enabled() && !sender.hasPermission(Permissions.ADMIN)) {
            throw unknown(args.get(0));
        }
        if (sender instanceof Player player) {
            Menus.details(services, player, definition.id());
            return;
        }
        sender.sendMessage(Descriptions.nameWithBadge(services, definition));
        Descriptions.details(services, definition).forEach(sender::sendMessage);
    }

    private void give(CommandSender sender, List<String> args) throws CommandProblem {
        Player receiver = services.plugin().getServer().getPlayerExact(args.get(0));
        if (receiver == null) {
            throw problem(MessageKey.PLAYER_NOT_FOUND, Placeholder.unparsed("input", args.get(0)));
        }
        EnchantmentDefinition definition = find(args.get(1)).definition();
        ItemStack book = services.items().createBook(definition, level(definition, args, 2));
        receiver.getInventory().addItem(book).values()
                .forEach(rest -> receiver.getWorld().dropItem(receiver.getLocation(), rest));
        services.send(sender, MessageKey.GIVE_SUCCESS, Placeholder.unparsed("player", receiver.getName()),
                Placeholder.component("name", Descriptions.name(definition)));
    }

    private void apply(CommandSender sender, List<String> args) throws CommandProblem {
        Player player = player(sender);
        ItemStack held = heldItem(player);
        EnchantmentDefinition definition = find(args.get(0)).definition();
        Result result = services.items().apply(held, definition, level(definition, args, 1));
        if (result.problem() != Problem.NONE) {
            throw new CommandProblem(ApplicationListener.describe(services.messages(), result));
        }
        player.getInventory().setItemInMainHand(result.item());
        services.send(sender, MessageKey.APPLY_SUCCESS,
                Placeholder.component("name", Descriptions.name(definition)));
    }

    /** Also works for enchantments whose definition no longer exists. */
    private void remove(CommandSender sender, List<String> args) throws CommandProblem {
        Player player = player(sender);
        EnchantmentId id = parseId(args.get(0));
        ItemStack changed = services.items().remove(heldItem(player), id).orElse(null);
        if (changed == null) {
            throw problem(MessageKey.REMOVE_MISSING);
        }
        player.getInventory().setItemInMainHand(changed);
        services.send(sender, MessageKey.REMOVE_SUCCESS, Placeholder.component("name",
                services.registry().snapshot().definition(id).map(Descriptions::name)
                        .orElseGet(() -> Component.text(id.toString()))));
    }

    private void editor(CommandSender sender, List<String> args) throws CommandProblem {
        Player player = player(sender);
        if (args.isEmpty()) {
            Menus.resume(services, player);
        } else {
            Menus.edit(services, player, find(args.get(0)).definition().id());
        }
    }

    private void setEnabled(CommandSender sender, List<String> args, boolean enabled)
            throws CommandProblem, IOException {
        RegisteredEnchantment entry = find(args.get(0));
        services.definitions().setEnabled(entry, enabled);
        services.send(sender, enabled ? MessageKey.ENABLED : MessageKey.DISABLED, id(entry.definition()));
    }

    private void delete(CommandSender sender, List<String> args) throws CommandProblem, IOException {
        RegisteredEnchantment entry = find(args.get(0));
        if (entry.builtin()) {
            throw problem(MessageKey.BUILTIN_LOCKED, id(entry.definition()));
        }
        if (args.size() < 2 || !args.get(1).equalsIgnoreCase("confirm")) {
            throw problem(MessageKey.DELETE_CONFIRM, id(entry.definition()));
        }
        services.definitions().delete(entry);
        services.send(sender, MessageKey.DELETED, id(entry.definition()));
    }

    private void importFile(CommandSender sender, List<String> args) throws CommandProblem, IOException {
        List<ConfigIssue> issues = new ArrayList<>();
        EnchantmentDefinition definition = services.definitions().readImport(args.get(0), issues);
        sendIssues(sender, issues);
        if (definition == null) {
            return;
        }
        RegisteredEnchantment existing = services.registry().snapshot().find(definition.id()).orElse(null);
        if (existing != null && existing.builtin()) {
            throw problem(MessageKey.BUILTIN_LOCKED, id(definition));
        }
        if (existing != null && (args.size() < 2 || !args.get(1).equalsIgnoreCase("replace"))) {
            throw problem(MessageKey.IMPORT_REPLACE, id(definition));
        }
        services.definitions().save(definition);
        services.send(sender, MessageKey.IMPORTED, id(definition));
    }

    private void reload(CommandSender sender) {
        ReloadResult result = services.reloads().reload();
        reloadListener.accept(result);
        services.send(sender, result.applied() ? MessageKey.RELOAD_SUCCESS : MessageKey.RELOAD_FAILED,
                Placeholder.unparsed("count", "" + services.registry().snapshot().all().stream()
                        .filter(entry -> entry.definition().enabled()).count()));
        sendIssues(sender, result.issues());
    }

    private void sendIssues(CommandSender sender, List<ConfigIssue> issues) {
        issues.stream().limit(MAX_ISSUES_IN_CHAT).forEach(issue ->
                sender.sendMessage(services.messages().render(MessageKey.RELOAD_ISSUE,
                        Placeholder.unparsed("severity", issue.severity().name()),
                        Placeholder.unparsed("location", issue.location()),
                        Placeholder.unparsed("reason", issue.reason()))));
        if (issues.size() > MAX_ISSUES_IN_CHAT) {
            sender.sendMessage(services.messages().render(MessageKey.RELOAD_MORE,
                    Placeholder.unparsed("count", "" + (issues.size() - MAX_ISSUES_IN_CHAT))));
        }
    }

    private Stream<RegisteredEnchantment> visible(CommandSender sender) {
        boolean admin = sender.hasPermission(Permissions.ADMIN);
        return services.registry().snapshot().all().stream().filter(entry -> admin || entry.definition().enabled());
    }

    private Suggestions ids(Predicate<RegisteredEnchantment> filter) {
        return (sender, args, index) -> index != 0 ? Stream.empty() : services.registry().snapshot().all().stream()
                .filter(filter).map(entry -> shortId(entry.definition().id()));
    }

    private Stream<String> levels(String id) {
        try {
            return IntStream.rangeClosed(1, find(id).definition().maxLevel()).mapToObj(Integer::toString);
        } catch (CommandProblem unknown) {
            return Stream.empty();
        }
    }

    /** Leaves out the default namespace, which is optional when typing. */
    private static String shortId(EnchantmentId id) {
        return id.namespace().equals(EnchantmentId.DEFAULT_NAMESPACE) ? id.key() : id.toString();
    }

    private static TagResolver id(EnchantmentDefinition definition) {
        return Placeholder.unparsed("id", definition.id().toString());
    }

    private EnchantmentId parseId(String text) throws CommandProblem {
        try {
            return EnchantmentId.parseWithDefault(text);
        } catch (IllegalArgumentException invalid) {
            throw unknown(text);
        }
    }

    private RegisteredEnchantment find(String text) throws CommandProblem {
        RegisteredEnchantment entry = services.registry().snapshot().find(parseId(text)).orElse(null);
        if (entry == null) {
            throw unknown(text);
        }
        return entry;
    }

    private int level(EnchantmentDefinition definition, List<String> args, int index) throws CommandProblem {
        int level = args.size() > index ? parseNumber(args.get(index), 0) : 1;
        if (level < 1 || level > definition.maxLevel()) {
            throw problem(MessageKey.INVALID_LEVEL, Placeholder.unparsed("max", "" + definition.maxLevel()));
        }
        return level;
    }

    private static int parseNumber(String text, int fallback) {
        return text.matches("\\d{1,9}") ? Integer.parseInt(text) : fallback;
    }

    private Player player(CommandSender sender) throws CommandProblem {
        if (sender instanceof Player player) {
            return player;
        }
        throw problem(MessageKey.PLAYERS_ONLY);
    }

    private ItemStack heldItem(Player player) throws CommandProblem {
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held.isEmpty()) {
            throw problem(MessageKey.EMPTY_HAND);
        }
        return held;
    }

    private CommandProblem unknown(String text) {
        return problem(MessageKey.UNKNOWN_ENCHANTMENT, Placeholder.unparsed("input", text));
    }

    private CommandProblem problem(MessageKey key, TagResolver... placeholders) {
        return new CommandProblem(services.messages().renderPrefixed(key, placeholders));
    }
}
