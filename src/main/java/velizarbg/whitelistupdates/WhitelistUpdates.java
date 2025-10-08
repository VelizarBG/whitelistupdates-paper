package velizarbg.whitelistupdates;

import io.papermc.paper.event.server.WhitelistStateUpdateEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Executor;

public final class WhitelistUpdates extends JavaPlugin implements Listener {
	public static final Logger LOGGER = LoggerFactory.getLogger("whitelistupdates");

	private static HttpClient httpClient = null;

	@Override
	public void onEnable() {
		// Plugin startup logic
		saveDefaultConfig();
		getServer().getPluginManager().registerEvents(this, this);
	}

	@Override
	public void onDisable() {
		// Plugin shutdown logic
	}

	@EventHandler
	public void onWhitelistStateUpdate(WhitelistStateUpdateEvent event) {
		if (event.isCancelled()) {
			return;
		}

		var player = event.getPlayerProfile();
		var name = player.getName();
		var uuid = player.getId();
		if (event.getStatus() == WhitelistStateUpdateEvent.WhitelistStatus.ADDED) {
			sendAddMessage(name, uuid);
		} else {
			sendRemoveMessage(name, uuid);
		}
	}

	private void sendAddMessage(String playerName, UUID playerUuid) {
		sendMessage("[%s] Someone added [%s](<https://namemc.com/profile/%s>) to the whitelist.", playerName, playerUuid);
	}

	private void sendRemoveMessage(String playerName, UUID playerUuid) {
		sendMessage("[%s] Someone removed [%s](<https://namemc.com/profile/%s>) from the whitelist.", playerName, playerUuid);
	}

	private void sendMessage(String message, String playerName, UUID playerUuid) {
		Executor mainThreadExecutor = getServer().getScheduler().getMainThreadExecutor(this);
		if (httpClient == null) {
			httpClient = HttpClient.newBuilder().executor(mainThreadExecutor)/*.priority(256)*/.build();
		}

		var formattedMsg = message.formatted(serverName(), playerName, playerUuid);
		HttpRequest request = HttpRequest.newBuilder()
			.uri(URI.create("https://discord.com/api/webhooks/%s/%s".formatted(webhookId(), webhookToken())))
			.header("Content-Type", "application/json")
			.POST(BodyPublishers.ofString("""
				{ "content": "%s" }
				""".formatted(formattedMsg)))
			.timeout(Duration.ofMinutes(1))
			.build();
		httpClient.sendAsync(request, BodyHandlers.ofString())
			.handleAsync((response, throwable) -> {
				if (throwable != null) {
					LOGGER.warn("Exception while sending a webhook request", throwable);
					LOGGER.info("Request content: {}", formattedMsg);
				}
				return response;
			}, mainThreadExecutor)
			/*.thenApply(HttpResponse::body)
			.thenAccept(LOGGER::info)*/;
	}

	private String webhookId() {
		return getConfig().getString("webhookId");
	}

	private String webhookToken() {
		return getConfig().getString("webhookToken");
	}

	private String serverName() {
		return getConfig().getString("serverName");
	}
}
