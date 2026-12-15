package com.minenash.enhanced_attack_indicator.test;

import com.minenash.enhanced_attack_indicator.EnhancedAttackIndicator;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Checks the indicator progress for the item states the mod covers, then checks that the
 * crosshair indicator is actually drawn while an item is on cooldown.
 */
public class EnhancedAttackIndicatorClientTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext sp = context.worldBuilder().adjustSettings(s -> s.setAllowCommands(true)).create()) {
			sp.getConnection().waitForChunksRender();
			sp.getServer().runCommand("gamemode survival @a");
			sp.getServer().runCommand("time set noon");
			sp.getServer().runCommand("gamerule advance_time false");
			sp.getServer().runCommand("weather clear");
			// Stand on a barrier above the clouds and look north at the sky, away from the noon sun, so the indicator is drawn over plain sky.
			sp.getServer().runCommand("setblock 0 299 0 barrier");
			sp.getServer().runCommand("tp @p 0.5 300 0.5 180 -45");
			context.waitTicks(40);

			sp.getServer().runCommand("clear @p");
			context.waitTicks(5);
			check(progress(context) == 1.0F, "an empty hand shows no indicator", progress(context));

			sp.getServer().runCommand("item replace entity @p weapon.mainhand with bundle[bundle_contents=[{id:\"minecraft:dirt\",count:32}]]");
			context.waitTicks(5);
			check(progress(context) == 0.5F, "a bundle holding 32 dirt is half full", progress(context));
			sp.getServer().runCommand("item replace entity @p weapon.mainhand with bundle[bundle_contents=[{id:\"minecraft:ender_pearl\",count:8}]]");
			context.waitTicks(5);
			check(progress(context) == 0.5F, "a bundle holding 8 ender pearls is half full", progress(context));
			sp.getServer().runCommand("item replace entity @p weapon.mainhand with bundle[bundle_contents=[{id:\"minecraft:iron_sword\",count:1}]]");
			context.waitTicks(5);
			check(progress(context) == 2.0F, "a bundle holding one sword shows the full indicator", progress(context));
			sp.getServer().runCommand("item replace entity @p weapon.mainhand with air");
			sp.getServer().runCommand("item replace entity @p weapon.offhand with crossbow[charged_projectiles=[{id:\"minecraft:arrow\"}]]");
			context.waitTicks(5);
			check(progress(context) == 2.0F, "a charged crossbow in the off hand shows the full indicator", progress(context));
			sp.getServer().runCommand("item replace entity @p weapon.offhand with air");

			StringBuilder slots = new StringBuilder();
			for (int i = 0; i < 27; i++)
				slots.append(i == 0 ? "" : ",").append("{slot:").append(i).append(",item:{id:\"minecraft:dirt\",count:64}}");
			sp.getServer().runCommand("item replace entity @p weapon.mainhand with shulker_box[container=[" + slots + "]]");
			context.waitTicks(5);
			check(progress(context) == 2.0F, "a full shulker box shows the full indicator", progress(context));

			// Pickaxes and shovels are excluded from the weapon cooldown by default; swords are not.
			sp.getServer().runCommand("item replace entity @p weapon.mainhand with diamond_pickaxe");
			context.waitTicks(5);
			check(context.computeOnClient(mc -> EnhancedAttackIndicator.getProgress(0.5F)) == 1.0F, "a pickaxe hides the weapon cooldown", -1);
			sp.getServer().runCommand("item replace entity @p weapon.mainhand with diamond_sword");
			context.waitTicks(5);
			check(context.computeOnClient(mc -> EnhancedAttackIndicator.getProgress(0.5F)) == 0.5F, "a sword shows the weapon cooldown", -1);

			sp.getServer().runCommand("item replace entity @p weapon.mainhand with ender_pearl 16");
			context.waitTicks(30);
			clearOverlays(context);
			int idle = indicatorPixels(context.takeScreenshot("eai-ender-pearl-ready"));

			sp.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().get(0);
				player.getCooldowns().addCooldown(player.getMainHandItem(), 200);
			});
			context.waitTicks(20);
			float cooldown = progress(context);
			check(cooldown > 0.0F && cooldown < 1.0F, "an ender pearl on cooldown shows partial progress", cooldown);
			clearOverlays(context);
			int cooling = indicatorPixels(context.takeScreenshot("eai-ender-pearl-cooldown"));
			System.out.println("[eai-test] indicator pixels with the pearl ready: " + idle + ", on cooldown: " + cooling);
			check(cooling > idle + 20, "the crosshair indicator is drawn while the pearl is on cooldown", cooling);

			// A full container swaps the bar for the "full" sprite drawn by the HUD mixin.
			sp.getServer().runCommand("item replace entity @p weapon.mainhand with shulker_box[container=[" + slots + "]]");
			context.waitTicks(5);
			clearOverlays(context);
			int full = indicatorPixels(context.takeScreenshot("eai-full-shulker-box"));
			System.out.println("[eai-test] indicator pixels with a full shulker box: " + full);
			check(full > idle + 20, "the full indicator sprite is drawn for a full shulker box", full);
		}
	}

	/** Removes chat lines and toasts that would otherwise cover the crosshair. */
	private static void clearOverlays(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			mc.gui.hud.getChat().clearMessages(false);
			mc.gui.toastManager().clear();
		});
		context.waitTicks(2);
	}

	private static float progress(ClientGameTestContext context) {
		return context.computeOnClient(mc -> EnhancedAttackIndicator.getProgress(1.0F));
	}

	private static void check(boolean ok, String what, float value) {
		if (!ok)
			throw new AssertionError("Failed: " + what + " (value " + value + ")");
		System.out.println("[eai-test] ok: " + what);
	}

	/**
	 * Counts pixels that are not sky blue in a box just below the crosshair, where the attack indicator sits.
	 * Looking at open sky, those pixels only come from the indicator sprites.
	 */
	private static int indicatorPixels(Path screenshot) {
		try {
			BufferedImage image = ImageIO.read(screenshot.toFile());
			int cx = image.getWidth() / 2, cy = image.getHeight() / 2;
			int matches = 0;
			for (int y = cy + 12; y < Math.min(image.getHeight(), cy + 60); y++)
				for (int x = cx - 40; x < cx + 40; x++) {
					int rgb = image.getRGB(x, y);
					int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
					// The crosshair sprites use inverting blending, so over blue sky they come out brown or grey.
					if (b - r < 60)
						matches++;
				}
			return matches;
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}
}
