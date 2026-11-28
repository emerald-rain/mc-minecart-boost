package minecartboost;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Server-side: while a player rides a minecart on rails and holds W, the cart accelerates every
 * tick up to {@code maxSpeed}. Vanilla only gives a one-off 0.001 nudge near standstill.
 */
public class MinecartBoost implements ModInitializer {

	// Config file format (config/minecartboost.json). Written with defaults on first run.
	public static class Config {
		public boolean enabled = true;
		/** Speed (blocks/tick) added every tick while boosting, 0..1. */
		public double boostAcceleration = 0.05;
		/** Horizontal speed cap while boosting, 0.4..10 (vanilla cap is 0.4). */
		public double maxSpeed = 0.8;
		/** If > 0, the boost stops once horizontal speed reaches this value. 0 = no limit. */
		public double stationaryThreshold = 0.0;
	}

	public static Config config = new Config();

	@Override
	public void onInitialize() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve("minecartboost.json");
		Gson gson = new GsonBuilder().setPrettyPrinting().create();
		try {
			if (Files.exists(path)) {
				config = gson.fromJson(Files.readString(path), Config.class);
			} else {
				Files.writeString(path, gson.toJson(config));
			}
		} catch (Exception e) {
			LoggerFactory.getLogger("minecartboost").error("Invalid config {}, using defaults: {}", path, e.toString());
		}
		if (config == null) config = new Config();
		config.boostAcceleration = Math.clamp(config.boostAcceleration, 0.0, 1.0);
		config.maxSpeed = Math.clamp(config.maxSpeed, 0.4, 10.0);
		config.stationaryThreshold = Math.max(config.stationaryThreshold, 0.0);
	}

	/** The rider holding W if this cart should be boosted right now, otherwise {@code null}. */
	public static ServerPlayer booster(AbstractMinecart cart) {
		if (!config.enabled || !cart.isOnRails() || !(cart.getFirstPassenger() instanceof ServerPlayer player)) {
			return null;
		}
		Input input = player.getLastClientInput();
		if (input == null || !input.forward()) {
			return null;
		}
		double threshold = config.stationaryThreshold;
		if (threshold > 0 && cart.getDeltaMovement().horizontalDistanceSqr() >= threshold * threshold) {
			return null;
		}
		return player;
	}

	/** Adds one tick of acceleration along the rider's move direction, capped at {@code maxSpeed}. */
	public static void boost(AbstractMinecart cart) {
		ServerPlayer player = booster(cart);
		if (player == null) return;
		Vec3 intent = player.getLastClientMoveIntent();
		Vec3 direction = new Vec3(intent.x, 0, intent.z);
		if (direction.lengthSqr() <= 1.0E-9) return;

		Vec3 velocity = cart.getDeltaMovement().add(direction.normalize().scale(config.boostAcceleration));
		double speed = velocity.horizontalDistance();
		if (speed > config.maxSpeed) {
			double factor = config.maxSpeed / speed;
			velocity = velocity.multiply(factor, 1, factor);
		}
		cart.setDeltaMovement(velocity);
	}
}
