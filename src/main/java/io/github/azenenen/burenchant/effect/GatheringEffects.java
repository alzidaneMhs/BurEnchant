package io.github.azenenen.burenchant.effect;

import static io.github.azenenen.burenchant.engine.ContextKey.BLOCK;
import static io.github.azenenen.burenchant.engine.ContextKey.DROPS;
import static io.github.azenenen.burenchant.engine.ContextKey.HOOK;

import io.github.azenenen.burenchant.condition.Conditions;
import io.github.azenenen.burenchant.definition.Binding;
import io.github.azenenen.burenchant.definition.Parameter;
import io.github.azenenen.burenchant.engine.Activation;
import io.github.azenenen.burenchant.engine.ContextKey;
import io.github.azenenen.burenchant.engine.EffectType;
import io.github.azenenen.burenchant.engine.TriggerContext;
import io.github.azenenen.burenchant.engine.TypeRegistry;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Effects that break blocks, change drops or help with fishing. */
final class GatheringEffects {

    /** Smelting results. Fixed, so that other plugins' recipes cannot create an item loop. */
    private static final Map<Material, Material> SMELTING = Map.ofEntries(
            Map.entry(Material.RAW_IRON, Material.IRON_INGOT),
            Map.entry(Material.RAW_GOLD, Material.GOLD_INGOT),
            Map.entry(Material.RAW_COPPER, Material.COPPER_INGOT),
            Map.entry(Material.IRON_ORE, Material.IRON_INGOT),
            Map.entry(Material.DEEPSLATE_IRON_ORE, Material.IRON_INGOT),
            Map.entry(Material.GOLD_ORE, Material.GOLD_INGOT),
            Map.entry(Material.DEEPSLATE_GOLD_ORE, Material.GOLD_INGOT),
            Map.entry(Material.COPPER_ORE, Material.COPPER_INGOT),
            Map.entry(Material.DEEPSLATE_COPPER_ORE, Material.COPPER_INGOT),
            Map.entry(Material.ANCIENT_DEBRIS, Material.NETHERITE_SCRAP),
            Map.entry(Material.COBBLESTONE, Material.STONE),
            Map.entry(Material.COBBLED_DEEPSLATE, Material.DEEPSLATE),
            Map.entry(Material.SAND, Material.GLASS),
            Map.entry(Material.RED_SAND, Material.GLASS),
            Map.entry(Material.CLAY_BALL, Material.BRICK),
            Map.entry(Material.NETHERRACK, Material.NETHER_BRICK),
            Map.entry(Material.COD, Material.COOKED_COD),
            Map.entry(Material.SALMON, Material.COOKED_SALMON));

    /** Crops that can be replanted, with the item that plants them. */
    private static final Map<Material, Material> SEEDS = Map.of(
            Material.WHEAT, Material.WHEAT_SEEDS,
            Material.CARROTS, Material.CARROT,
            Material.POTATOES, Material.POTATO,
            Material.BEETROOTS, Material.BEETROOT_SEEDS,
            Material.NETHER_WART, Material.NETHER_WART,
            Material.COCOA, Material.COCOA_BEANS);

    private GatheringEffects() {
    }

    static void register(TypeRegistry<EffectType> registry) {
        add(registry, "vein_mining", "Break connected blocks of the same type", Set.of(BLOCK), true,
                List.of(Parameter.integer("max-blocks", 16, 1, 128),
                        Parameter.list("materials", null, Conditions::isBlock)), GatheringEffects::mineVein);
        add(registry, "area_mining", "Break the blocks around, as far as the tool can harvest them",
                Set.of(BLOCK), true,
                List.of(Parameter.integer("radius", 1, 1, 3), Parameter.integer("max-blocks", 26, 1, 128),
                        Parameter.list("materials", null, Conditions::isBlock)), GatheringEffects::mineArea);
        add(registry, "harvest_area", "Harvest grown crops around, on the same height", Set.of(BLOCK), true,
                List.of(Parameter.integer("radius", 1, 1, 4)), GatheringEffects::harvestArea);
        add(registry, "replant", "Plant the crop again, using one seed from the drops", Set.of(BLOCK, DROPS), false,
                List.of(), GatheringEffects::replant);
        add(registry, "auto_smelt", "Smelt the listed drops", Set.of(DROPS), false,
                List.of(Parameter.list("items", List.of("RAW_IRON", "RAW_GOLD", "RAW_COPPER"),
                        name -> SMELTING.containsKey(Material.matchMaterial(name)))), GatheringEffects::smelt);
        add(registry, "telekinesis", "Move drops into your inventory; the rest falls down", Set.of(DROPS), false,
                List.of(), GatheringEffects::collect);
        add(registry, "multiply_drops", "Multiply stackable drops",
                Set.of(DROPS), false,
                List.of(Parameter.integer("multiplier", 2, 2, 5)), GatheringEffects::multiply);
        add(registry, "bonus_item", "Add an item to the drops", Set.of(DROPS), false,
                List.of(Parameter.text("item", null, Conditions::isMaterial), Parameter.integer("amount", 1, 1, 64)),
                (activation, settings) -> activation.context().drops().add(new ItemStack(
                        Material.matchMaterial(settings.text("item")),
                        settings.integer("amount", activation.level()))));
        add(registry, "attract_items", "Pull nearby dropped items to you", Set.of(), false,
                List.of(Parameter.number("radius", null, 1, 12)), GatheringEffects::attract);
        add(registry, "faster_bites", "Fish come to the hook sooner", Set.of(HOOK), false,
                List.of(Parameter.number("percent", null, 0, 90)), (activation, settings) -> {
                    FishHook hook = activation.context().hook();
                    double factor = 1 - settings.number("percent", activation.level()) / 100;
                    hook.setWaitTime((int) (hook.getMinWaitTime() * factor), (int) (hook.getMaxWaitTime() * factor));
                });
    }

    private static void add(TypeRegistry<EffectType> registry, String id, String description, Set<ContextKey> needs,
                            boolean breaksBlocks, List<Parameter> parameters, EffectType.Executor executor) {
        registry.register(new EffectType(id, description, needs, parameters, breaksBlocks, executor));
    }

    private static void mineVein(Activation activation, Binding settings) {
        Block origin = activation.context().block();
        Material type = activation.context().blockData().getMaterial();
        if (!Conditions.contains(settings.list("materials"), type)) {
            return;
        }
        int limit = settings.integer("max-blocks", activation.level());
        Set<Block> seen = new HashSet<>(Set.of(origin));
        Deque<Block> open = new ArrayDeque<>(Set.of(origin));
        List<Block> vein = new ArrayList<>();
        while (!open.isEmpty() && vein.size() < limit) {
            Block current = open.poll();
            for (Block neighbor : around(current, 1, 1)) {
                if (vein.size() < limit && isLoaded(neighbor) && neighbor.getType() == type && seen.add(neighbor)) {
                    vein.add(neighbor);
                    open.add(neighbor);
                }
            }
        }
        breakAll(activation, vein);
    }

    private static void mineArea(Activation activation, Binding settings) {
        List<String> materials = settings.list("materials");
        Block origin = activation.context().block();
        if (!Conditions.contains(materials, activation.context().blockData().getMaterial())) {
            return;
        }
        int radius = settings.integer("radius", activation.level());
        List<Block> blocks = around(origin, radius, radius).stream()
                .filter(GatheringEffects::isLoaded)
                .filter(block -> Conditions.contains(materials, block.getType()))
                .filter(block -> block.isPreferredTool(activation.source().item()))
                .limit(settings.integer("max-blocks", activation.level()))
                .toList();
        breakAll(activation, blocks);
    }

    private static void harvestArea(Activation activation, Binding settings) {
        if (!isGrownCrop(activation.context().blockData())) {
            return;
        }
        breakAll(activation, around(activation.context().block(), settings.integer("radius", activation.level()), 0)
                .stream()
                .filter(GatheringEffects::isLoaded)
                .filter(block -> isGrownCrop(block.getBlockData()))
                .toList());
    }

    /**
     * Breaks blocks as the player, which fires the normal events for protection plugins and wears
     * the tool. Stops when the tool breaks.
     */
    private static void breakAll(Activation activation, List<Block> blocks) {
        Player player = activation.context().player();
        Material tool = activation.source().item().getType();
        for (Block block : blocks) {
            if (player.getInventory().getItemInMainHand().getType() != tool) {
                return;
            }
            player.breakBlock(block);
        }
    }

    private static List<Block> around(Block center, int radius, int height) {
        List<Block> blocks = new ArrayList<>();
        for (int y = -height; y <= height; y++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        blocks.add(center.getRelative(x, y, z));
                    }
                }
            }
        }
        return blocks;
    }

    private static boolean isLoaded(Block block) {
        return block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4);
    }

    private static boolean isGrownCrop(BlockData data) {
        return SEEDS.containsKey(data.getMaterial()) && data instanceof Ageable crop
                && crop.getAge() == crop.getMaximumAge();
    }

    private static void replant(Activation activation, Binding settings) {
        TriggerContext context = activation.context();
        if (!isGrownCrop(context.blockData()) || !context.block().getType().isAir()) {
            return;
        }
        Ageable young = (Ageable) context.blockData().clone();
        young.setAge(0);
        if (!context.block().canPlace(young)) {
            return;
        }
        Material seed = SEEDS.get(young.getMaterial());
        ListIterator<ItemStack> drops = context.drops().listIterator();
        while (drops.hasNext()) {
            ItemStack drop = drops.next();
            if (drop.getType() == seed) {
                if (drop.getAmount() > 1) {
                    drop.setAmount(drop.getAmount() - 1);
                } else {
                    drops.remove();
                }
                context.block().setBlockData(young);
                return;
            }
        }
    }

    private static void smelt(Activation activation, Binding settings) {
        List<String> allowed = settings.list("items");
        activation.context().drops().replaceAll(drop -> Conditions.contains(allowed, drop.getType())
                ? new ItemStack(SMELTING.get(drop.getType()), drop.getAmount())
                : drop);
    }

    private static void collect(Activation activation, Binding settings) {
        List<ItemStack> drops = activation.context().drops();
        ItemStack[] items = drops.stream().map(ItemStack::clone).toArray(ItemStack[]::new);
        drops.clear();
        drops.addAll(activation.context().player().getInventory().addItem(items).values());
    }

    /**
     * Placeable blocks that drop themselves, unstackable equipment, player inventories, the content of
     * containers and what mobs carry are left out, because multiplying those would duplicate items without limit.
     */
    private static void multiply(Activation activation, Binding settings) {
        TriggerContext context = activation.context();
        if (context.target() instanceof Player) {
            return;
        }
        int multiplier = settings.integer("multiplier", activation.level());
        Material block = context.blockData() == null ? null : context.blockData().getMaterial();
        if (block != null && (SEEDS.containsKey(block) && !isGrownCrop(context.blockData())
                || context.blockData().createBlockState() instanceof TileState)) {
            return;
        }
        List<ItemStack> extra = new ArrayList<>();
        for (ItemStack drop : context.drops()) {
            boolean selfDrop = drop.getType() == block && !SEEDS.containsKey(block);
            boolean carried = context.target() != null && CarriedItems.contains(context.target(), drop);
            if (drop.getMaxStackSize() > 1 && !selfDrop && !carried) {
                for (int i = 1; i < multiplier; i++) {
                    extra.add(drop.clone());
                }
            }
        }
        context.drops().addAll(extra);
    }

    private static void attract(Activation activation, Binding settings) {
        Player player = activation.context().player();
        double radius = settings.number("radius", activation.level());
        for (Entity entity : player.getNearbyEntities(radius, radius, radius)) {
            if (entity instanceof Item item && item.getPickupDelay() <= 0 && item.canPlayerPickup()
                    && (item.getOwner() == null || item.getOwner().equals(player.getUniqueId()))) {
                item.teleport(player.getLocation());
            }
        }
    }
}
