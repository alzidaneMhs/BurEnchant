package io.github.azenenen.burenchant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.api.BurEnchantApi;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Item;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

/** Mining and farming. */
class GatheringTest extends PluginTestBase {

    private BurEnchantApi api() {
        return server.getServicesManager().load(BurEnchantApi.class);
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey("burenchant", name);
    }

    private void hold(Material material, String... enchantments) {
        ItemStack item = new ItemStack(material);
        for (String enchantment : enchantments) {
            item = api().apply(item, key(enchantment), 1).orElseThrow();
        }
        player.getInventory().setItemInMainHand(item);
    }

    private Block block(int x, Material material) {
        Block block = player.getWorld().getBlockAt(x, 10, 0);
        block.setType(material);
        return block;
    }

    /** Fires the drop event as the server does after breaking, and returns what would be dropped. */
    private List<ItemStack> drops(Block block, ItemStack... drops) {
        BlockState state = block.getState();
        block.setType(Material.AIR);
        List<Item> entities = new ArrayList<>(Arrays.stream(drops)
                .map(drop -> block.getWorld().dropItem(block.getLocation(), drop)).toList());
        new BlockDropItemEvent(block, state, player, entities).callEvent();
        return entities.stream().map(Item::getItemStack).toList();
    }

    @Test
    void veinMinerStopsAtItsLimitAndIgnoresOtherBlocks() {
        hold(Material.DIAMOND_PICKAXE, "vein_miner");
        for (int x = 0; x < 14; x++) {
            block(x, Material.IRON_ORE);
        }
        Block stone = block(14, Material.STONE);
        player.getWorld().loadChunk(0, 0);
        new BlockBreakEvent(player.getWorld().getBlockAt(0, 10, 0), player).callEvent();
        long broken = 0;
        for (int x = 1; x < 14; x++) {
            broken += player.getWorld().getBlockAt(x, 10, 0).getType() == Material.AIR ? 1 : 0;
        }
        assertEquals(8, broken);
        assertEquals(Material.STONE, stone.getType());

        new BlockBreakEvent(stone, player).callEvent();
        assertEquals(Material.STONE, stone.getType());
    }

    @Test
    void smeltedDropsGoIntoTheInventoryOnce() {
        hold(Material.DIAMOND_PICKAXE, "auto_smelt", "telekinesis");
        assertEquals(List.of(), drops(block(0, Material.IRON_ORE), new ItemStack(Material.RAW_IRON, 3)));
        assertTrue(player.getInventory().contains(Material.IRON_INGOT, 3));
        assertTrue(!player.getInventory().contains(Material.RAW_IRON));
    }

    @Test
    void fullInventoryLeavesDropsOnTheGround() {
        hold(Material.DIAMOND_PICKAXE, "telekinesis");
        // MockBukkit also puts items into armor slots, therefore fill those too.
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            if (slot != player.getInventory().getHeldItemSlot()) {
                player.getInventory().setItem(slot, new ItemStack(Material.DIRT, 64));
            }
        }
        List<ItemStack> left = drops(block(0, Material.STONE), new ItemStack(Material.COBBLESTONE, 2));
        assertEquals(List.of(new ItemStack(Material.COBBLESTONE, 2)), left);
    }

    /** MockBukkit has no crop growth, so replanting grown crops must be checked on a server. */
    @Test
    void replantIgnoresBlocksThatAreNotGrownCrops() {
        hold(Material.DIAMOND_HOE, "replant");
        Block crop = block(0, Material.WHEAT);
        assertEquals(List.of(new ItemStack(Material.WHEAT_SEEDS)), drops(crop, new ItemStack(Material.WHEAT_SEEDS)));
        assertEquals(Material.AIR, crop.getType());
    }
}
