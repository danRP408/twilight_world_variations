package danrp408.twilight_world_variations.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import danrp408.twilight_world_variations.content.SpookyForestContent;
import twilightforest.block.TFBlocks;
import twilightforest.item.TFItems;

/**
 * G2 graveyard chest loot table.
 *
 * <p>Mirrors the three independent chance pools of the high-version
 * {@code twilightforest:graveyard} loot table. All chest contents are created
 * here (never hard-coded into the world generator), so the graveyard feature
 * only asks this table to fill the trapped chest.</p>
 */
public final class GraveyardLootTable {
    private static final class Entry {
        final Item item;
        final int metadata;
        final int min;
        final int max;
        final int weight;

        Entry(Item item, int metadata, int min, int max, int weight) {
            this.item = item;
            this.metadata = metadata;
            this.min = min;
            this.max = max;
            this.weight = weight;
        }
    }

    private static final class Pool {
        final int rolls;
        final Entry[] entries;

        Pool(int rolls, Entry... entries) {
            this.rolls = rolls;
            this.entries = entries;
        }
    }

    private static final List<Pool> POOLS = buildPools();

    private GraveyardLootTable() {
    }

    private static List<Pool> buildPools() {
        List<Pool> pools = new ArrayList<Pool>();
        // Pool 1: 4 rolls, uniform among pumpkin seeds / pumpkin pie / torchberries.
        pools.add(new Pool(4,
                new Entry(Items.pumpkin_seeds, 0, 1, 32, 1),
                new Entry(Items.pumpkin_pie, 0, 1, 6, 1),
                new Entry(TFItems.torchberries, 0, 1, 16, 1)));
        // Pool 2: 2 rolls, diamond or the new Moon Dial.
        pools.add(new Pool(2,
                new Entry(Items.diamond, 0, 1, 6, 1),
                new Entry(SpookyForestContent.moonDial, 0, 1, 1, 1)));
        // Pool 3: 1 roll, transformation powder / uncrafting table / golden apple.
        pools.add(new Pool(1,
                new Entry(TFItems.transformPowder, 0, 1, 12, 1),
                new Entry(Item.getItemFromBlock(TFBlocks.uncraftingTable), 0, 1, 1, 1),
                new Entry(Items.golden_apple, 0, 1, 1, 1)));
        return pools;
    }

    public static void fill(IInventory inventory, Random random) {
        for (Pool pool : POOLS) {
            for (int roll = 0; roll < pool.rolls; roll++) {
                Entry chosen = choose(pool.entries, random);
                int count = chosen.min + random.nextInt(chosen.max - chosen.min + 1);
                ItemStack stack = new ItemStack(chosen.item, count, chosen.metadata);
                addStack(inventory, stack, random);
            }
        }
    }

    private static Entry choose(Entry[] entries, Random random) {
        int total = 0;
        for (Entry entry : entries) {
            total += entry.weight;
        }
        int pick = random.nextInt(total);
        for (Entry entry : entries) {
            pick -= entry.weight;
            if (pick < 0) {
                return entry;
            }
        }
        return entries[entries.length - 1];
    }

    private static void addStack(IInventory inventory, ItemStack stack, Random random) {
        int size = inventory.getSizeInventory();
        if (size <= 0) {
            return;
        }
        // First try merging into a matching stack.
        for (int i = 0; i < size; i++) {
            ItemStack existing = inventory.getStackInSlot(i);
            if (existing != null && existing.getItem() == stack.getItem()
                    && existing.getItemDamage() == stack.getItemDamage()) {
                int room = Math.min(inventory.getInventoryStackLimit(), existing.getMaxStackSize()) - existing.stackSize;
                if (room > 0) {
                    int move = Math.min(room, stack.stackSize);
                    existing.stackSize += move;
                    stack.stackSize -= move;
                    inventory.setInventorySlotContents(i, existing);
                    if (stack.stackSize <= 0) {
                        return;
                    }
                }
            }
        }
        // Then a random empty slot.
        int start = random.nextInt(size);
        for (int offset = 0; offset < size; offset++) {
            int slot = (start + offset) % size;
            ItemStack existing = inventory.getStackInSlot(slot);
            if (existing == null) {
                inventory.setInventorySlotContents(slot, stack);
                return;
            }
        }
        // Chest is full: leave the remaining stack undelivered (same as a
        // loot table roll that cannot fit in a full container).
    }
}
