package minecartboost.mixin;

import minecartboost.MinecartBoost;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hooks AbstractMinecart, which drives both old and new (feature-flag) rail physics. */
@Mixin(AbstractMinecart.class)
public abstract class AbstractMinecartMixin {

	@Inject(method = "tick()V", at = @At("TAIL"))
	private void minecartboost$boost(CallbackInfo ci) {
		MinecartBoost.boost((AbstractMinecart) (Object) this);
	}

	/** Raises the vanilla speed cap while boosting, so the extra speed is not clamped away. */
	@Inject(method = "getMaxSpeed(Lnet/minecraft/server/level/ServerLevel;)D", at = @At("RETURN"), cancellable = true)
	private void minecartboost$raiseMaxSpeed(ServerLevel level, CallbackInfoReturnable<Double> cir) {
		double max = MinecartBoost.config.maxSpeed;
		if (cir.getReturnValueD() < max && MinecartBoost.booster((AbstractMinecart) (Object) this) != null) {
			cir.setReturnValue(max);
		}
	}
}
