package net.kalob.Questing;

import io.papermc.paper.event.player.PlayerTradeEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Watches what players do and moves their quests along. */
final class QuestListener implements Listener {

    private final QuestingPlugin plugin;
    /**
     * Blocks recently placed by players. Breaking one of these doesn't count (so you can't
     * place and break the same log over and over), and placing in the same spot twice doesn't
     * count either. Kept in memory only, for the most recent 50,000 placements.
     */
    private final Map<BlockKey, Boolean> placed = new LinkedHashMap<>(1024, 0.75f, false) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<BlockKey, Boolean> eldest) {
            return size() > 50_000;
        }
    };

    record BlockKey(UUID world, int x, int y, int z) {
        static BlockKey of(Block b) {
            return new BlockKey(b.getWorld().getUID(), b.getX(), b.getY(), b.getZ());
        }
    }

    QuestListener(QuestingPlugin plugin) {
        this.plugin = plugin;
    }

    // ---- joining and leaving -----------------------------------------------------------------

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        PlayerQuests quests = plugin.questsOf(player);
        if (quests.hud()) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) plugin.hud().show(player, quests);
            });
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.hud().forget(event.getPlayer().getUniqueId());
    }

    // ---- blocks ------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        String type = block.getType().name();
        BlockKey key = BlockKey.of(block);
        if (block.getBlockData() instanceof Ageable age && age.getAge() >= age.getMaximumAge()) {
            // A fully grown crop: that's a harvest, and replanting in this spot counts again.
            plugin.progress(event.getPlayer(), Trigger.HARVEST, type, 1);
            placed.remove(key);
            return;
        }
        if (!placed.containsKey(key)) plugin.progress(event.getPlayer(), Trigger.BREAK, type, 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        BlockKey key = BlockKey.of(block);
        boolean seen = placed.containsKey(key);
        placed.put(key, Boolean.TRUE);
        if (!seen) plugin.progress(event.getPlayer(), Trigger.PLACE, block.getType().name(), 1);
    }

    /** Right-click picking sweet berries and glow berries. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHarvest(PlayerHarvestBlockEvent event) {
        plugin.progress(event.getPlayer(), Trigger.HARVEST, event.getHarvestedBlock().getType().name(), 1);
    }

    // ---- fishing, food, crafting -------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        String key = event.getCaught() instanceof Item item ? item.getItemStack().getType().name() : "";
        plugin.progress(event.getPlayer(), Trigger.FISH, key, 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent event) {
        plugin.progress(event.getPlayer(), Trigger.EAT, event.getItem().getType().name(), 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        ItemStack result = event.getRecipe().getResult();
        if (result.getType().isAir()) return;
        int times = 1;
        if (event.isShiftClick()) {
            int fewest = Integer.MAX_VALUE;
            for (ItemStack ingredient : event.getInventory().getMatrix()) {
                if (ingredient != null && !ingredient.getType().isAir()) fewest = Math.min(fewest, ingredient.getAmount());
            }
            if (fewest != Integer.MAX_VALUE) times = fewest;
        }
        plugin.progress(player, Trigger.CRAFT, result.getType().name(), result.getAmount() * times);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onFurnaceTake(FurnaceExtractEvent event) {
        plugin.progress(event.getPlayer(), Trigger.COOK, event.getItemType().name(), event.getItemAmount());
    }

    // ---- animals and monsters ----------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        Player killer = entity.getKiller();
        if (killer == null) return;
        String type = entity.getType().name();
        plugin.progress(killer, Trigger.KILL, type, 1);
        if (entity instanceof Enemy) plugin.progress(killer, Trigger.KILL_MONSTER, type, 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreed(EntityBreedEvent event) {
        if (event.getBreeder() instanceof Player player) {
            plugin.progress(player, Trigger.BREED, event.getEntity().getType().name(), 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShear(PlayerShearEntityEvent event) {
        plugin.progress(event.getPlayer(), Trigger.SHEAR, event.getEntity().getType().name(), 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTame(EntityTameEvent event) {
        if (event.getOwner() instanceof Player player) {
            plugin.progress(player, Trigger.TAME, event.getEntity().getType().name(), 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrade(PlayerTradeEvent event) {
        plugin.progress(event.getPlayer(), Trigger.TRADE, event.getVillager().getType().name(), 1);
    }

    // ---- strolling and napping ---------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()) return;
        if (from.getWorld() != to.getWorld()) return;
        Player player = event.getPlayer();
        if (player.isInsideVehicle() || player.isFlying() || player.isGliding()) return;
        if (Math.abs(to.getX() - from.getX()) > 4 || Math.abs(to.getZ() - from.getZ()) > 4) return; // teleports
        plugin.progress(player, Trigger.WALK, "", 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBed(PlayerBedEnterEvent event) {
        if (event.getBedEnterResult() == PlayerBedEnterEvent.BedEnterResult.OK) {
            plugin.progress(event.getPlayer(), Trigger.SLEEP, "", 1);
        }
    }
}
