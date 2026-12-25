package me.rw.shulker;

import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.block.ShulkerBox;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.UUID;

public final class RwShulkerPro extends JavaPlugin implements Listener {

    // Метка есть только у тех, кто выключил автосбор (по умолчанию включено)
    private NamespacedKey disabledKey;

    @Override
    public void onEnable() {
        disabledKey = new NamespacedKey(this, "disabled");
        getServer().getPluginManager().registerEvents(this, this);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(PlayerAttemptPickupItemEvent event) {
        Player player = event.getPlayer();
        if (player.getPersistentDataContainer().has(disabledKey)) return;
        if (!player.getCanPickupItems()) return;

        Item item = event.getItem();
        if (!item.canPlayerPickup()) return;
        UUID owner = item.getOwner();
        if (owner != null && !owner.equals(player.getUniqueId())) return;

        ItemStack stack = item.getItemStack();
        // Шалкер в шалкер положить нельзя
        if (Tag.SHULKER_BOXES.isTagged(stack.getType())) return;

        int before = stack.getAmount();
        ItemStack left = store(player.getInventory(), stack.clone());
        int remaining = left == null ? 0 : left.getAmount();
        if (remaining == before) return; // шалкеров нет или все полные

        event.setCancelled(true);
        event.setFlyAtPlayer(false);
        player.playPickupItemAnimation(item, before - remaining);

        if (left == null) {
            item.remove();
        } else {
            item.setItemStack(left); // остаток подберётся обычным способом
        }
    }

    /** Раскладывает предмет по шалкерам по порядку слотов. Возвращает остаток или null. */
    private ItemStack store(PlayerInventory inv, ItemStack stack) {
        for (int slot = 0; slot < inv.getSize(); slot++) {
            ItemStack box = inv.getItem(slot);
            if (box == null || box.getAmount() != 1) continue;
            if (!Tag.SHULKER_BOXES.isTagged(box.getType())) continue;
            if (!(box.getItemMeta() instanceof BlockStateMeta meta)) continue;
            if (!(meta.getBlockState() instanceof ShulkerBox shulker)) continue;

            int amount = stack.getAmount();
            ItemStack left = shulker.getInventory().addItem(stack.clone()).get(0);
            if (left != null && left.getAmount() == amount) continue; // этот полный

            meta.setBlockState(shulker);
            box.setItemMeta(meta);
            inv.setItem(slot, box);

            if (left == null) return null;
            stack = left;
        }
        return stack;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Команда только для игроков.");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("on")) {
            player.getPersistentDataContainer().remove(disabledKey);
            player.sendMessage(Component.text("Автосбор в шалкер включён.", NamedTextColor.GREEN));
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("off")) {
            player.getPersistentDataContainer().set(disabledKey, PersistentDataType.BOOLEAN, true);
            player.sendMessage(Component.text("Автосбор в шалкер выключен.", NamedTextColor.RED));
            return true;
        }
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) return List.of();
        return List.of("on", "off").stream()
                .filter(s -> s.startsWith(args[0].toLowerCase()))
                .toList();
    }
}
