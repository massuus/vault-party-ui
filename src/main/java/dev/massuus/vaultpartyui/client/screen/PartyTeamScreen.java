package dev.massuus.vaultpartyui.client.screen;

import java.util.ArrayList;
import java.util.List;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.massuus.vaultpartyui.client.PartyTeamCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** Team information is separate from party invites and party auto-accept. */
final class PartyTeamScreen extends Screen {
    private final Screen parent;
    private int scroll;
    private Button leave;
    private Button invite;

    PartyTeamScreen(Screen parent) {
        super(new TranslatableComponent("screen.vaultpartyui.team_info"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        invite = addRenderableWidget(new Button(width / 2 - 154, height - 34, 100, 20,
                new TranslatableComponent("screen.vaultpartyui.invite_to_team"),
                button -> Minecraft.getInstance().setScreen(new PartyTeamInviteScreen(this))));
        leave = addRenderableWidget(new Button(width / 2 - 50, height - 34, 100, 20,
                new TranslatableComponent("screen.vaultpartyui.leave_team"), button -> confirmLeave()));
        addRenderableWidget(new Button(width / 2 + 54, height - 34, 100, 20,
                new TranslatableComponent("gui.done"), button -> onClose()));
    }

    private void confirmLeave() {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed && mc.player != null && !PartyTeamCompat.currentTeam().members().isEmpty()) {
                mc.player.chat("/the_vault team leave");
            }
            mc.setScreen(this);
        }, new TranslatableComponent("screen.vaultpartyui.leave_team"),
                new TranslatableComponent("screen.vaultpartyui.leave_team_confirm")));
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        renderBackground(pose);
        drawCenteredString(pose, font, title, width / 2, 16, 0xFFFFFF);
        var team = PartyTeamCompat.currentTeam();
        leave.active = !team.members().isEmpty();
        invite.active = PartyTeamCompat.canCreateOrInvite();
        List<Component> paragraphs = new ArrayList<>();
        paragraphs.add(new TranslatableComponent("screen.vaultpartyui.team_explanation"));
        if (team.members().isEmpty()) {
            paragraphs.add(new TranslatableComponent("screen.vaultpartyui.no_team"));
        } else {
            paragraphs.add(new TranslatableComponent("screen.vaultpartyui.team_name", team.name()));
            List<String> sharing = team.sharing().stream().sorted().map(value ->
                    new TranslatableComponent("screen.vaultpartyui.sharing_" + value.toLowerCase(java.util.Locale.ROOT)).getString()).toList();
            paragraphs.add(new TranslatableComponent("screen.vaultpartyui.team_sharing", sharing.isEmpty()
                    ? new TranslatableComponent("screen.vaultpartyui.sharing_none").getString() : String.join(", ", sharing)));
            for (var member : team.members()) paragraphs.add(new TextComponent("- " + member.name()));
        }
        paragraphs.add(new TranslatableComponent("screen.vaultpartyui.team_management_help"));
        paragraphs.add(new TranslatableComponent("screen.vaultpartyui.team_server_validation"));
        int textWidth = Math.min(360, width - 40);
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component paragraph : paragraphs) {
            lines.addAll(font.split(paragraph, textWidth));
            lines.add(FormattedCharSequence.EMPTY);
        }
        int visible = Math.max(1, (height - 84) / 12);
        scroll = Mth.clamp(scroll, 0, Math.max(0, lines.size() - visible));
        for (int i = scroll; i < Math.min(lines.size(), scroll + visible); i++) {
            font.draw(pose, lines.get(i), (width - textWidth) / 2, 38 + (i - scroll) * 12, 0xE3C38C);
        }
        super.render(pose, mouseX, mouseY, partialTick);
        if (!invite.active && invite.isHoveredOrFocused()) {
            renderTooltip(pose, new TranslatableComponent("screen.vaultpartyui.team_invite_unavailable"), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        scroll = Math.max(0, scroll + (delta > 0 ? -2 : 2));
        return true;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
