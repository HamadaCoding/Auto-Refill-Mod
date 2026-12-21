package hamadamp4.autorefill;

import net.fabricmc.api.ModInitializer;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.Identifier;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AutoRefill implements ModInitializer {
	public static final String MOD_ID = "auto-refill";
	private static final Map<UUID, HandMemory> PLAYER_MEMORY = new HashMap<>();
	private static final int INVENTORY_SLOTS = 36;

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ServerTickEvents.END_SERVER_TICK.register(this::onServerTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			PLAYER_MEMORY.remove(handler.player.getUUID());
		});
	}

	private void onServerTick(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isSpectator() || player.isCreative()) {
				PLAYER_MEMORY.remove(player.getUUID());
				continue;
			}

			Inventory inventory = player.getInventory();
			int currentSlot = inventory.getSelectedSlot();
			HandMemory memory = PLAYER_MEMORY.computeIfAbsent(
				player.getUUID(),
				id -> new HandMemory(currentSlot)
			);

			if (currentSlot == memory.selectedSlot) {
				refill(player, InteractionHand.MAIN_HAND, memory.mainHandItem, currentSlot);
			}

			refill(player, InteractionHand.OFF_HAND, memory.offHandItem, -1);

			memory.selectedSlot = currentSlot;
			memory.mainHandItem = getItemOrNull(player.getItemInHand(InteractionHand.MAIN_HAND));
			memory.offHandItem = getItemOrNull(player.getItemInHand(InteractionHand.OFF_HAND));
		}
	}

	private void refill(ServerPlayer player, InteractionHand hand, Item previousItem, int excludedSlot) {
		if (previousItem == null) {
			return;
		}

		if (!player.getItemInHand(hand).isEmpty()) {
			return;
		}

		Inventory inventory = player.getInventory();
		for (int i = 0; i < INVENTORY_SLOTS; i++) {
			if (i == excludedSlot) {
				continue;
			}

			ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty() && stack.is(previousItem)) {
				player.setItemInHand(hand, stack.copy());
				inventory.setItem(i, ItemStack.EMPTY);
				player.inventoryMenu.broadcastChanges();
				return;
			}
		}
	}

	private Item getItemOrNull(ItemStack stack) {
		return stack.isEmpty() ? null : stack.getItem();
	}

	private static class HandMemory {
		int selectedSlot;
		Item mainHandItem;
		Item offHandItem;

		HandMemory(int selectedSlot) {
			this.selectedSlot = selectedSlot;
		}
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
