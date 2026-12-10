package dev.massuus.vaultpartyui.client;

import dev.massuus.vaultpartyui.client.party.InviteService;
import dev.massuus.vaultpartyui.client.party.PartyService;
import dev.massuus.vaultpartyui.client.party.PartySwitchService;
import dev.massuus.vaultpartyui.client.party.PreviousPartyService;
import dev.massuus.vaultpartyui.client.storage.PartyUiStorage;
import dev.massuus.vaultpartyui.client.voice.VoiceService;
import dev.massuus.vaultpartyui.client.players.PlayerDirectory;
import dev.massuus.vaultpartyui.client.difficulty.DifficultyService;
import iskallia.vault.client.data.ClientPartyData;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.loading.FMLPaths;
import org.apache.logging.log4j.LogManager;
import java.util.HashMap;
import java.util.UUID;

/** Owns the client services. UI and input handlers use the same instances. */
public final class PartyUiClient {
    private static final PartyUiStorage STORAGE = new PartyUiStorage(FMLPaths.CONFIGDIR.get(), message -> LogManager.getLogger("vaultpartyui").warn(message));
    private static final PreviousPartyService PREVIOUS = new PreviousPartyService(STORAGE);
    private static final PartyService PARTY = new PartyService();
    private static final PartySwitchService SWITCHES = new PartySwitchService(System::currentTimeMillis, () -> invites().isAccepting());
    private static final InviteService INVITES = new InviteService(SWITCHES);
    private static final VoiceService VOICE = new VoiceService();

    private PartyUiClient() { }
    public static void initialize() { /* Class initialization loads storage before any screen renders. */ }
    public static PartyUiStorage storage() { return STORAGE; }
    public static PreviousPartyService previous() { return PREVIOUS; }
    public static PartyService party() { return PARTY; }
    public static InviteService invites() { return INVITES; }
    public static VoiceService voice() { return VOICE; }
    public static PartySwitchService switches() { return SWITCHES; }

    public static void tick(Minecraft client) {
        var player = client.player;
        var connection = client.getConnection();
        if (player == null || connection == null) {
            resetSession();
            return;
        }
        PlayerDirectory.update(client);
        SWITCHES.tick();
        INVITES.tick(client);
        VOICE.tick();
        var names = new HashMap<UUID, String>();
        connection.getOnlinePlayers().forEach(info -> names.put(info.getProfile().getId(), info.getProfile().getName()));
        var party = ClientPartyData.getParty(player.getUUID());
        PREVIOUS.observe(player.getUUID(), party == null ? null : party.getMembers(), names);
    }

    public static void resetSession() {
        INVITES.resetSession();
        SWITCHES.resetSession();
        VOICE.resetSession();
        PREVIOUS.resetSession();
        PlayerDirectory.resetSession();
        DifficultyService.resetSession();
    }
}
