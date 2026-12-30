package io.github.azenenen.burenchant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.api.BurEnchantApi;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Item;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.ZombieMock;

/** Enchantments that multiply drops must never copy items that players put somewhere. */
class DuplicationTest extends PluginTestBase {

    private ZombieMock zombie;

    @BeforeEach
    void setUp() throws IOException {
        for (String[] kind : new String[][] {{"kill", "entity_kill"}, {"mine", "block_drops"}}) {
            Files.writeString(file("enchantments/custom/" + kind[0] + ".yml"), """
                    schema-version: 1
                    id: burenchant:%s
                    display: {name: Double}
                    settings: {max-level: 1}
                    targets: {groups: [SWORDS]}
                    activation: {trigger: %s}
                    effects: [{type: multiply_drops, multiplier: 2}]
                    """.formatted(kind[0], kind[1]));
        }
        player.setOp(true);
        assertTrue(run("be reload").contains("Reloaded"));
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        for (String name : List.of("kill", "mine")) {
            sword = server.getServicesManager().load(BurEnchantApi.class)
                    .apply(sword, new NamespacedKey("burenchant", name), 1).orElseThrow();
        }
        player.getInventory().setItemInMainHand(sword);
        zombie = new ZombieMock(server, UUID.randomUUID()) {
            @Override
            public boolean canUseEquipmentSlot(EquipmentSlot slot) {
                return slot != EquipmentSlot.BODY;
            }
        };
        zombie.setLocation(player.getLocation());
        zombie.setKiller(player);
    }

    /** The stacks of diamonds times ten, plus those of rotten flesh. */
    private int stacksAfterKill() {
        List<ItemStack> drops = new ArrayList<>(
                List.of(new ItemStack(Material.DIAMOND, 64), new ItemStack(Material.ROTTEN_FLESH)));
        new EntityDeathEvent(zombie, DamageSource.builder(DamageType.PLAYER_ATTACK).build(), drops).callEvent();
        long flesh = drops.stream().filter(drop -> drop.getType() == Material.ROTTEN_FLESH).count();
        long diamonds = drops.stream().filter(drop -> drop.getType() == Material.DIAMOND).count();
        return (int) (diamonds * 10 + flesh);
    }

    @Test
    void lootIsDoubled() {
        assertEquals(22, stacksAfterKill());
    }

    @Test
    void whatAMobHoldsIsNotDoubled() {
        zombie.getEquipment().setItemInMainHand(new ItemStack(Material.DIAMOND, 64));
        assertEquals(12, stacksAfterKill(), "one stack of diamonds, but twice the flesh");
    }

    @Test
    void nothingIsDoubledAfterAMobPickedSomethingUp() {
        Item item = player.getWorld().dropItem(player.getLocation(), new ItemStack(Material.DIAMOND, 64));
        new EntityPickupItemEvent(zombie, item, 0).callEvent();
        assertEquals(11, stacksAfterKill());
    }

    @Test
    void theContentOfContainersIsNotDoubled() {
        assertEquals(1, dropsOf(Material.CHEST));
        assertEquals(2, dropsOf(Material.DIAMOND_ORE));
    }

    private int dropsOf(Material type) {
        Block block = player.getWorld().getBlockAt(0, 20, 0);
        block.setType(type);
        BlockState before = block.getState();
        block.setType(Material.AIR);
        List<Item> items = new ArrayList<>(List.of(
                player.getWorld().dropItem(block.getLocation(), new ItemStack(Material.DIAMOND))));
        long present = player.getWorld().getEntitiesByClass(Item.class).size();
        new BlockDropItemEvent(block, before, player, items).callEvent();
        return (int) (player.getWorld().getEntitiesByClass(Item.class).size() - present) + items.size();
    }
}
