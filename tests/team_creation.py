"""Exercise the real invite queue with controlled Minecraft connection/player stubs.

Run invite_compat.py first to extract the actual modern Vault client team classes.
"""
from pathlib import Path
import subprocess

root = Path(__file__).resolve().parents[1]
out = root / 'build/compat/test-new'
sources = {
    'net/minecraft/network/chat/TranslatableComponent.java': '''
package net.minecraft.network.chat;
public class TranslatableComponent implements Component {
  public final String key;
  public TranslatableComponent(String key, Object... args) { this.key=key; }
}''',
    'net/minecraft/client/multiplayer/ClientPacketListener.java': '''
package net.minecraft.client.multiplayer;
public class ClientPacketListener {
  public final java.util.Set<java.util.UUID> online=new java.util.HashSet<>();
  public Object getPlayerInfo(java.util.UUID id) { return online.contains(id) ? id : null; }
}''',
    'net/minecraft/client/player/LocalPlayer.java': '''
package net.minecraft.client.player;
public class LocalPlayer {
  public final java.util.UUID id=java.util.UUID.randomUUID();
  public final java.util.List<String> commands=new java.util.ArrayList<>();
  public final java.util.List<String> messages=new java.util.ArrayList<>();
  public java.util.UUID getUUID() { return id; }
  public void chat(String command) { commands.add(command); }
  public void displayClientMessage(net.minecraft.network.chat.TranslatableComponent message, boolean actionBar) { messages.add(message.key); }
}''',
    'net/minecraft/client/Minecraft.java': '''
package net.minecraft.client;
public class Minecraft {
  private static final Minecraft INSTANCE=new Minecraft();
  public net.minecraft.client.player.LocalPlayer player=new net.minecraft.client.player.LocalPlayer();
  public net.minecraft.client.multiplayer.ClientPacketListener connection=new net.minecraft.client.multiplayer.ClientPacketListener();
  public static Minecraft getInstance() { return INSTANCE; }
  public net.minecraft.client.multiplayer.ClientPacketListener getConnection() { return connection; }
}''',
    'TeamCreationHarness.java': '''
import dev.massuus.vaultpartyui.client.ClientTeamInvites;
import iskallia.vault.client.data.ClientTeamData;
import iskallia.vault.network.message.ClientboundTeamMessage;
import net.minecraft.client.Minecraft;
public class TeamCreationHarness {
  static void check(boolean v) { if(!v) throw new AssertionError(); }
  static void noTeam() { ClientTeamData.clearClientCache(); }
  static void team(int capacity) {
    var client=Minecraft.getInstance();
    ClientTeamData.receiveTeam("Team", java.util.Set.of(),
      java.util.List.of(new ClientboundTeamMessage.Member(client.player.id,"Local",1,true,0)),capacity);
  }
  public static void main(String[] args) {
    var client=Minecraft.getInstance(); var target=java.util.UUID.randomUUID();
    client.connection.online.add(target); noTeam();
    check(ClientTeamInvites.invite(target,"Target"));
    check(client.player.commands.equals(java.util.List.of("/the_vault team create")));
    check(!ClientTeamInvites.invite(target,"Target"));
    for(int i=0;i<3;i++) ClientTeamInvites.tick(client);
    check(client.player.commands.size()==1); // Must not invite before server sync.
    team(4); ClientTeamInvites.tick(client); ClientTeamInvites.tick(client);
    check(client.player.commands.equals(java.util.List.of("/the_vault team create","/the_vault team invite Target")));
    check(!ClientTeamInvites.isCreatingTeam());
    check(ClientTeamInvites.invite(target,"Target")); // Existing team skips creation.
    check(client.player.commands.size()==3);
    noTeam(); check(ClientTeamInvites.invite(target,"Target"));
    int before=client.player.commands.size();
    for(int i=0;i<200;i++) ClientTeamInvites.tick(client);
    check(!ClientTeamInvites.isCreatingTeam() && client.player.commands.size()==before);
    check(client.player.messages.contains("screen.vaultpartyui.team_create_timeout"));
    check(ClientTeamInvites.invite(target,"Target"));
    client.connection.online.clear(); ClientTeamInvites.tick(client);
    check(!ClientTeamInvites.isCreatingTeam());
    client.connection.online.add(target); check(ClientTeamInvites.invite(target,"Target"));
    client.connection=new net.minecraft.client.multiplayer.ClientPacketListener();
    client.connection.online.add(target); team(4); before=client.player.commands.size();
    ClientTeamInvites.tick(client);
    check(!ClientTeamInvites.isCreatingTeam() && client.player.commands.size()==before);
    noTeam(); check(ClientTeamInvites.invite(target,"Target"));
    team(1); before=client.player.commands.size(); ClientTeamInvites.tick(client);
    check(!ClientTeamInvites.isCreatingTeam() && client.player.commands.size()==before);
    check(!ClientTeamInvites.invite(target,"Target"));
    noTeam(); check(ClientTeamInvites.invite(target,"Target"));
    client.player=null; ClientTeamInvites.tick(client); check(!ClientTeamInvites.isCreatingTeam());
    System.out.println("PASS: create/sync/invite ordering, duplicate creation, timeout, offline target, session change, full team and disconnect");
  }
}'''
}
paths = []
for name, source in sources.items():
    path = out / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(source)
    paths.append(str(path))
subprocess.run(['javac', '-cp', str(out), '-d', str(out),
                str(root / 'src/main/java/dev/massuus/vaultpartyui/client/ClientTeamInvites.java'), *paths], check=True)
subprocess.run(['java', '-cp', str(out), 'TeamCreationHarness'], check=True)
