package com.minenash.enhanced_attack_indicator.mixin;

import com.minenash.enhanced_attack_indicator.EnhancedAttackIndicator;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public class InGameHudMixin {

	@Unique boolean renderFullness = false;

	@Redirect(method = "extractCrosshair", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getAttackStrengthScale(F)F"))
	private float setBarProgress(LocalPlayer player, float baseTime) {

		float progress = EnhancedAttackIndicator.getProgress(player.getAttackStrengthScale(baseTime));

		if (progress == 2.0F)
			renderFullness = true;

		return progress == 2.0F ? 1.0F : progress;

	}

	// The mod draws the full indicator itself, so vanilla's own full indicator is suppressed.
	@Redirect(method = "extractCrosshair", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isAlive()Z"))
	private boolean dontShowPlus(Entity _entity) {
		return false;
	}

	@Unique
	private static final Identifier CROSSHAIR_ATTACK_INDICATOR_FULL_TEXTURE = Identifier.withDefaultNamespace("hud/crosshair_attack_indicator_full");

	@Inject(method = "extractCrosshair", at = @At(value = "TAIL"))
	private void showPlus(GuiGraphicsExtractor graphics, CallbackInfo info) {
		if (renderFullness) {
			int y = graphics.guiHeight() / 2 - 7 + 16;
			int x = graphics.guiWidth() / 2 - 8;
			graphics.blitSprite(GuiPipeline.CROSSHAIR, CROSSHAIR_ATTACK_INDICATOR_FULL_TEXTURE, x, y, 16, 16);
			renderFullness = false;
		}
	}

	@Redirect(method = "extractItemHotbar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getAttackStrengthScale(F)F"))
	private float setHotBarProgress(LocalPlayer player, float baseTime) {
		float progress = EnhancedAttackIndicator.getProgress(player.getAttackStrengthScale(baseTime));
		return progress == 2.0F ? 0.99F : progress;
	}

}
