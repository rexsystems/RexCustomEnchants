package me.rexsystems.rexCustomEnchants.listener;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.core.Trigger;
import me.rexsystems.rexCustomEnchants.core.Wildcard;
import me.rexsystems.rexCustomEnchants.effect.EffectContext;
import me.rexsystems.rexCustomEnchants.effect.Guard;
import me.rexsystems.rexCustomEnchants.effect.Shared;
import me.rexsystems.rexCustomEnchants.effect.Sources;
import me.rexsystems.rexCustomEnchants.effect.TriggerEngine;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Mining triggers, drop changes (telepathy, smelting, double drops, replant) and area mining. */
public final class MiningListener implements Listener {

    /** What happens to the drops of a block that was just broken. */
    private record DropPlan(Shared shared, boolean placed, Player player, long time) {
    }

    private static final Map<Material, Material> SEEDS = Map.of(
            Material.WHEAT, Material.WHEAT_SEEDS,
            Material.CARROTS, Material.CARROT,
            Material.POTATOES, Material.POTATO,
            Material.BEETROOTS, Material.BEETROOT_SEEDS,
            Material.NETHER_WART, Material.NETHER_WART);

    private final RexCustomEnchants plugin;
    private final Map<String, DropPlan> plans = new ConcurrentHashMap<>();
    private final ThreadLocal<Shared> inherited = new ThreadLocal<>();
    private final ThreadLocal<List<Block>> pendingExtras = new ThreadLocal<>();
    private final Map<Material, ItemStack> smelting = new EnumMap<>(Material.class);

    public MiningListener(RexCustomEnchants plugin) {
        this.plugin = plugin;
    }

    /** Reads every furnace recipe once so auto smelt works with datapack recipes too. */
    public void loadSmelting() {
        smelting.clear();
        Iterator<Recipe> iterator = Bukkit.recipeIterator();
        while (iterator.hasNext()) {
            Recipe recipe = iterator.next();
            if (!(recipe instanceof FurnaceRecipe furnace)) {
                continue;
            }
            RecipeChoice choice = ((CookingRecipe<?>) furnace).getInputChoice();
            if (choice instanceof RecipeChoice.MaterialChoice materials) {
                for (Material material : materials.getChoices()) {
                    smelting.putIfAbsent(material, furnace.getResult());
                }
            }
        }
    }

    public ItemStack smelt(ItemStack input) {
        ItemStack result = smelting.get(input.getType());
        if (result == null) {
            return input;
        }
        ItemStack out = result.clone();
        out.setAmount(Math.min(out.getMaxStackSize(), input.getAmount() * Math.max(1, result.getAmount())));
        return out;
    }

    /** True when area or vein mining may also break this block with this tool. */
    public boolean canBreakExtra(Block block, ItemStack tool) {
        Material type = block.getType();
        if (type.isAir() || block.isLiquid() || type.getHardness() < 0) {
            return false;
        }
        if (plugin.settings().unbreakableBlocks.contains(type.name())) {
            return false;
        }
        if (block.getState() instanceof TileState) {
            return false;
        }
        return tool == null || block.isPreferredTool(tool);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (isTracked(event.getBlockPlaced().getType())) {
            setPlaced(event.getBlockPlaced(), true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        boolean placed = isTracked(block.getType()) && isPlaced(block);

        Shared parent = inherited.get();
        if (parent != null) {
            // An extra block from area or vein mining: same drop rules, no new triggers.
            if (parent.expMultiplier != 1.0) {
                event.setExpToDrop((int) Math.round(event.getExpToDrop() * parent.expMultiplier));
            }
            if (parent.hasDropChanges()) {
                plans.put(key(block), new DropPlan(parent, placed, player, System.currentTimeMillis()));
            }
            return;
        }
        if (Guard.active() || player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        List<TriggerEngine.Source> sources = Sources.mainHand(plugin.items(), player);
        if (sources.isEmpty()) {
            return;
        }
        Shared shared = new Shared();
        EffectContext ctx = new EffectContext(plugin, Trigger.MINING, player, shared);
        ctx.block = block;
        ctx.event = event;
        plugin.engine().fire(ctx, sources);
        if (shared.cancel) {
            event.setCancelled(true);
            return;
        }
        if (shared.expMultiplier != 1.0) {
            event.setExpToDrop((int) Math.round(event.getExpToDrop() * shared.expMultiplier));
        }
        if (shared.hasDropChanges()) {
            cleanupPlans();
            plans.put(key(block), new DropPlan(shared, placed, player, System.currentTimeMillis()));
        }
        if (!shared.extraBlocks.isEmpty()) {
            List<Block> extras = new ArrayList<>(shared.extraBlocks);
            extras.remove(block);
            pendingExtras.set(extras);
            inherited.set(null);
            pendingShared.set(shared);
        }
    }

    private final ThreadLocal<Shared> pendingShared = new ThreadLocal<>();

    /** Breaks the extra blocks only once nothing else cancelled the first break. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void afterBreak(BlockBreakEvent event) {
        List<Block> extras = pendingExtras.get();
        Shared shared = pendingShared.get();
        pendingExtras.remove();
        pendingShared.remove();
        if (extras == null || extras.isEmpty() || event.isCancelled() || inherited.get() != null) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();
        Material toolType = tool.getType();
        inherited.set(shared);
        try {
            for (Block extra : extras) {
                if (player.getInventory().getItemInMainHand().getType() != toolType || toolType.isAir()) {
                    break;
                }
                if (canBreakExtra(extra, player.getInventory().getItemInMainHand())) {
                    player.breakBlock(extra);
                }
            }
        } finally {
            inherited.remove();
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrops(BlockDropItemEvent event) {
        BlockState state = event.getBlockState();
        if (isTracked(state.getType())) {
            setPlaced(event.getBlock(), false);
        }
        DropPlan plan = plans.remove(key(event.getBlock()));
        if (plan == null) {
            return;
        }
        Shared shared = plan.shared();
        Player player = event.getPlayer();
        List<Item> items = event.getItems();

        if (shared.smelt) {
            for (Item item : items) {
                item.setItemStack(smelt(item.getItemStack()));
            }
        }
        if (shared.dropMultiplier > 1 && !plan.placed()) {
            for (Item item : items) {
                ItemStack stack = item.getItemStack();
                // Never multiply the block itself, or it could be placed and mined again forever.
                if (stack.getType() == state.getType() || stack.getType() == state.getBlockData().getPlacementMaterial()) {
                    continue;
                }
                stack.setAmount(Math.min(stack.getMaxStackSize(), stack.getAmount() * shared.dropMultiplier));
                item.setItemStack(stack);
            }
        }
        if (shared.replant) {
            replant(event, state);
        }
        if (shared.telepathy && player.isOnline()) {
            Iterator<Item> iterator = items.iterator();
            while (iterator.hasNext()) {
                Item item = iterator.next();
                Map<Integer, ItemStack> rest = player.getInventory().addItem(item.getItemStack());
                if (rest.isEmpty()) {
                    iterator.remove();
                } else {
                    item.setItemStack(rest.values().iterator().next());
                }
            }
        }
    }

    private void replant(BlockDropItemEvent event, BlockState state) {
        Material crop = state.getType();
        Material seed = SEEDS.get(crop);
        if (seed == null) {
            return;
        }
        for (Item item : event.getItems()) {
            ItemStack stack = item.getItemStack();
            if (stack.getType() != seed) {
                continue;
            }
            Block block = event.getBlock();
            if (!block.getType().isAir()) {
                return;
            }
            if (stack.getAmount() <= 1) {
                event.getItems().remove(item);
            } else {
                stack.setAmount(stack.getAmount() - 1);
                item.setItemStack(stack);
            }
            org.bukkit.block.data.BlockData data = Bukkit.createBlockData(crop);
            if (data instanceof Ageable ageable) {
                ageable.setAge(0);
            }
            block.setBlockData(data);
            return;
        }
    }

    // ------------------------------------------------------------------ placed blocks

    private boolean isTracked(Material type) {
        if (!plugin.settings().placedTracking) {
            return false;
        }
        String name = type.name();
        for (String pattern : plugin.settings().placedPatterns) {
            if (Wildcard.matches(pattern, name)) {
                return true;
            }
        }
        return false;
    }

    private static int pack(Block block) {
        return ((block.getY() + 2048) << 8) | ((block.getX() & 15) << 4) | (block.getZ() & 15);
    }

    private boolean isPlaced(Block block) {
        int[] positions = block.getChunk().getPersistentDataContainer().get(plugin.keys().placedBlocks,
                PersistentDataType.INTEGER_ARRAY);
        if (positions == null) {
            return false;
        }
        int packed = pack(block);
        for (int position : positions) {
            if (position == packed) {
                return true;
            }
        }
        return false;
    }

    private void setPlaced(Block block, boolean placed) {
        PersistentDataContainer pdc = block.getChunk().getPersistentDataContainer();
        int[] positions = pdc.get(plugin.keys().placedBlocks, PersistentDataType.INTEGER_ARRAY);
        int packed = pack(block);
        List<Integer> list = new ArrayList<>();
        if (positions != null) {
            for (int position : positions) {
                if (position != packed) {
                    list.add(position);
                }
            }
        }
        if (placed) {
            list.add(packed);
        }
        if (list.isEmpty()) {
            pdc.remove(plugin.keys().placedBlocks);
            return;
        }
        // Keep the newest 4096 per chunk so a builder can't bloat chunk data.
        int from = Math.max(0, list.size() - 4096);
        int[] out = new int[list.size() - from];
        for (int i = from; i < list.size(); i++) {
            out[i - from] = list.get(i);
        }
        pdc.set(plugin.keys().placedBlocks, PersistentDataType.INTEGER_ARRAY, out);
    }

    // ------------------------------------------------------------------ helpers

    private static String key(Block block) {
        return block.getWorld().getUID() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ();
    }

    private void cleanupPlans() {
        if (plans.size() < 256) {
            return;
        }
        long now = System.currentTimeMillis();
        plans.values().removeIf(plan -> now - plan.time() > 5000);
    }

    public void cleanup() {
        long now = System.currentTimeMillis();
        plans.values().removeIf(plan -> now - plan.time() > 5000);
    }
}
