package com.minenash.enhanced_attack_indicator;

import net.fabricmc.api.ClientModInitializer;
import com.minenash.enhanced_attack_indicator.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.Items;
import java.util.List;

public class EnhancedAttackIndicator implements ClientModInitializer {

	private static final Minecraft client = Minecraft.getInstance();

	@Override
	public void onInitializeClient() {
		Config.init("enhanced_attack_indicator", Config.class);
	}

	public static float getProgress(float weaponProgress) {

		LocalPlayer player = client.player;
		ItemStack mainHand = player.getMainHandItem();
		ItemStack offHand = player.getOffhandItem();
		boolean weaponShouldShow = weaponProgress < 1 || client.crosshairPickEntity instanceof LivingEntity le && le.isAlive() && player.getCurrentItemAttackStrengthDelay() > 5;

		if (Config.weaponCoolDownImportance == Config.WeaponCoolDownImportance.FIRST && weaponShouldShow)
			return weaponCooldown(mainHand.getItem(), weaponProgress);

		if (Config.showSleep) {
			int sleep = player.getSleepTimer();
			if (sleep > 0 && sleep <= 100)
				return sleep == 100 ? 2.0F : sleep / 100.0F;
		}

		if (Config.showBlockBreaking) {
			float breakingProgress = Minecraft.getInstance().gameMode.getDestroyStage();

			if (breakingProgress > 0)
				return breakingProgress / 10;
		}

		if (Config.showRangeWeaponDraw) {
			ItemStack stack = player.getUseItem();
			Item item = stack.getItem();

			if (item == Items.BOW) {
				float progress = BowItem.getPowerForTime(72000 - player.getUseItemRemainingTicks());
				return progress == 1.0F ? 2.0F : progress;
			}
			if (item == Items.CROSSBOW) {
				float progress = (stack.getUseDuration(player) - player.getUseItemRemainingTicks()) / (float) CrossbowItem.getChargeDuration(stack, player);
				return progress >= 1.0F ? 2.0F : progress;
			}
			if (item == Items.TRIDENT) {
				float progress = (stack.getUseDuration(player) - player.getUseItemRemainingTicks()) / 10.0F;
				return progress >= 1.0F ? 2.0F : progress;
			}
		}

		if (Config.showFoodAndPotions) {
			ItemStack stack = player.getUseItem();
			Item item = stack.getItem();
			if (item.components().has(DataComponents.FOOD) || item == Items.POTION) {
				float itemCooldown = (float) player.getTicksUsingItem() / stack.getUseDuration(player);
				return itemCooldown == 0.0F ? 1.0F : itemCooldown;
			}
		}

		if (Config.showItemContainerFullness) {
			ItemStack stack = player.getMainHandItem();
			var container = stack.get(DataComponents.CONTAINER);
			if (container != null) {
				List<ItemStack> items = container.itemCopies().toList();
				int total = 0;
				int maxTotal = 64 * (27-items.size());
				for (ItemStack item : items) {
					total += item.getCount();
					maxTotal += item.getMaxStackSize();
				}
				float result = (float) total / maxTotal;
				return result == 1.0F ? 2.0F : result;
			}
			if (stack.has(DataComponents.BUNDLE_CONTENTS)) {
				// Vanilla's weight: one unstackable item fills a bundle, 64 stackable items fill it too.
				float fullness = BundleItem.getFullnessDisplay(stack);
				return fullness >= 1.0F ? 2.0F : fullness;
			}
		}

		if (Config.weaponCoolDownImportance == Config.WeaponCoolDownImportance.MIDDLE && weaponShouldShow)
			return weaponCooldown(mainHand.getItem(), weaponProgress);

		if (Config.showItemCooldowns) {
			float cooldown = player.getCooldowns().getCooldownPercent(offHand, 0);
			if (cooldown != 0.0F)
				return cooldown;

			cooldown = player.getCooldowns().getCooldownPercent(mainHand, 0);
			if (cooldown != 0.0F)
				return cooldown;
		}

		if (Config.showRangeWeaponDraw && (mainHand.getItem() == Items.CROSSBOW && CrossbowItem.isCharged(mainHand)
		                                 || offHand.getItem() == Items.CROSSBOW && CrossbowItem.isCharged(mainHand)))
			return 2.0F;

		if (Config.weaponCoolDownImportance == Config.WeaponCoolDownImportance.LAST && weaponShouldShow)
			return weaponCooldown(mainHand.getItem(), weaponProgress);

		return 1.0F;

	}

	private static float weaponCooldown(Item item, float weaponProgress) {
		if (Config.disablePickaxesAndShovels && (item.getDescriptionId().contains("pickaxe") || item.getDescriptionId().contains("shovel")))
			return 1.0F;
		if (Config.disableAxes && item.getDescriptionId().contains("axe") && !item.getDescriptionId().contains("pickaxe"))
			return 1.0F;
		return weaponProgress == 1 ? 2 : weaponProgress;

	}

}
