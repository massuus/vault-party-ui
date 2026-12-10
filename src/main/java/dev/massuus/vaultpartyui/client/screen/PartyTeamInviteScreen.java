package dev.massuus.vaultpartyui.client.screen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.massuus.vaultpartyui.client.PartyTeamCompat;
import dev.massuus.vaultpartyui.client.ClientTeamInvites;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.util.Mth;

/** Sends ordinary server team invites; accepting remains an explicit recipient action. */
final class PartyTeamInviteScreen extends Screen {
    private final Screen parent;
    private final List<Button> rows = new ArrayList<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private List<OnlinePlayer> candidates = List.of();
    private EditBox search;
    private int scroll;
    private Component status;

    PartyTeamInviteScreen(Screen parent) {
        super(new TranslatableComponent("screen.vaultpartyui.team_invite_title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        String previousSearch = search == null ? "" : search.getValue();
        int rowWidth = Math.min(280, width - 40);
        search = new EditBox(font, (width - rowWidth) / 2, 36, rowWidth, 20,
                new TranslatableComponent("screen.vaultpartyui.target"));
        search.setMaxLength(16);
        search.setValue(previousSearch);
        search.setResponder(value -> { scroll = 0; refresh(); });
        addRenderableWidget(search);
        rows.clear();
        int count = Math.max(1, (height - 124) / 24);
        for (int i = 0; i < count; i++) {
            final int slot = i;
            rows.add(addRenderableWidget(new Button((width - rowWidth) / 2, 64 + i * 24, rowWidth, 20,
                    Component.nullToEmpty(""), button -> invite(slot))));
        }
        addRenderableWidget(new Button(width / 2 - 60, height - 28, 120, 20,
                new TranslatableComponent("gui.done"), button -> onClose()));
        refresh();
    }

    private void refresh() {
        var client = Minecraft.getInstance();
        var team = PartyTeamCompat.currentTeam();
        String filter = search.getValue().trim().toLowerCase(Locale.ROOT);
        candidates = PartyPlayerLookup.gatherOnlinePlayers(client.getConnection()).stream()
                .filter(player -> !player.id.equals(PartyPlayerLookup.getLocalPlayerId())
                        && !team.contains(player.id) && player.name.toLowerCase(Locale.ROOT).contains(filter)).toList();
        scroll = Mth.clamp(scroll, 0, Math.max(0, candidates.size() - rows.size()));
        for (int i = 0; i < rows.size(); i++) {
            Button button = rows.get(i);
            int index = scroll + i;
            button.visible = index < candidates.size();
            if (!button.visible) continue;
            OnlinePlayer player = candidates.get(index);
            boolean sent = cooldowns.getOrDefault(player.id, 0L) > System.currentTimeMillis();
            button.setMessage(new TranslatableComponent(sent ? "screen.vaultpartyui.team_invited_row"
                    : team.members().isEmpty() ? "screen.vaultpartyui.team_create_invite_row"
                    : "screen.vaultpartyui.team_invite_row", player.name));
            button.active = PartyTeamCompat.canCreateOrInvite() && !ClientTeamInvites.isCreatingTeam() && !sent;
        }
    }

    private void invite(int slot) {
        int index = scroll + slot;
        if (!PartyTeamCompat.canCreateOrInvite() || index >= candidates.size()) return;
        OnlinePlayer target = candidates.get(index);
        var client = Minecraft.getInstance();
        if (client.player == null || client.getConnection() == null
                || client.getConnection().getPlayerInfo(target.id) == null) return;
        boolean creating = PartyTeamCompat.currentTeam().members().isEmpty();
        if (!ClientTeamInvites.invite(target.id, target.name)) return;
        cooldowns.put(target.id, System.currentTimeMillis() + 8000L);
        status = creating ? null : new TranslatableComponent("screen.vaultpartyui.team_invite_requested", target.name);
        refresh();
    }

    @Override
    public void tick() {
        search.tick();
        refresh();
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        renderBackground(pose);
        drawCenteredString(pose, font, title, width / 2, 16, 0xFFFFFF);
        Component message = ClientTeamInvites.isCreatingTeam()
                ? new TranslatableComponent("screen.vaultpartyui.team_creating_short")
                : !PartyTeamCompat.canCreateOrInvite()
                ? new TranslatableComponent("screen.vaultpartyui.team_invite_unavailable")
                : status != null ? status : new TranslatableComponent(candidates.isEmpty()
                        ? "screen.vaultpartyui.no_matching" : PartyTeamCompat.currentTeam().members().isEmpty()
                                ? "screen.vaultpartyui.team_create_invite_help" : "screen.vaultpartyui.team_invite_help");
        drawCenteredString(pose, font, message, width / 2, height - 46, 0xE3C38C);
        super.render(pose, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        scroll += delta > 0 ? -1 : 1;
        refresh();
        return true;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
