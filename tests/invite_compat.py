from pathlib import Path
import zipfile, subprocess, sys
root=Path(__file__).resolve().parents[1]
if len(sys.argv) != 3:
    raise SystemExit('Usage: python tests/invite_compat.py <legacy-vault.jar> <modern-vault.jar>')
for modern in (False,True):
    out=root/'build/compat'/('test-new' if modern else 'test-old')
    out.mkdir(parents=True,exist_ok=True)
    jar=Path(sys.argv[2] if modern else sys.argv[1])
    state='ClientInviteState' if modern else 'ClientPartyInviteState'
    response='ServerboundInviteResponseMessage' if modern else 'ServerboundPartyInviteResponseMessage'
    with zipfile.ZipFile(jar) as z:
        names=[f'iskallia/vault/client/data/{state}.class']
        if modern:
            names += ['iskallia/vault/world/data/PlayerInviteTracker$InviteKind.class',
                      'iskallia/vault/world/data/PlayerInviteTracker.class',
                      'iskallia/vault/client/data/ClientTeamData.class',
                      'iskallia/vault/client/data/ClientTeamData$TeammateXpLine.class',
                      'iskallia/vault/world/data/TeamSharing.class',
                      'iskallia/vault/network/message/ClientboundTeamMessage.class',
                      'iskallia/vault/network/message/ClientboundTeamMessage$Member.class']
        for name in names:
            p=out/name; p.parent.mkdir(parents=True,exist_ok=True); p.write_bytes(z.read(name))
    sources={
      'net/minecraft/network/chat/Component.java':'package net.minecraft.network.chat; public interface Component {}',
      f'iskallia/vault/network/message/{response}.java':f'package iskallia.vault.network.message; public class {response} {{ public static int sent; public static boolean accepted; public static void send(java.util.UUID id, boolean a) {{sent++; accepted=a;}} }}',
    }
    setup=f'{state}.setInvite(InviteKind.PARTY,"Tester", id, java.util.List.of());' if modern else f'{state}.setInvite("Tester", id);'
    team='''ClientInviteState.setInvite(InviteKind.TEAM,"TeamOwner",id,java.util.List.of());
check(!PartyInviteCompat.hasPendingInvite()); check(PartyInviteCompat.getInviteId()==null);
PartyInviteCompat.send(id,true); PartyInviteCompat.clearInvite();
check(ClientInviteState.hasPendingInvite()); check(ServerboundInviteResponseMessage.sent==2);''' if modern else ''
    sources['Harness.java']=f'''import dev.massuus.vaultpartyui.client.PartyInviteCompat;
import iskallia.vault.client.data.{state};
import iskallia.vault.network.message.{response};
{ 'import iskallia.vault.world.data.PlayerInviteTracker.InviteKind;' if modern else ''}
public class Harness {{
static void check(boolean value) {{if(!value) throw new AssertionError();}}
public static void main(String[] args) {{
java.util.UUID id=java.util.UUID.randomUUID();
check(!PartyInviteCompat.hasPendingInvite()); {setup}
check(PartyInviteCompat.usesUnifiedInvites() == {str(modern).lower()});
check(PartyInviteCompat.hasPendingInvite()); check("Tester".equals(PartyInviteCompat.getInviterName()));
check(id.equals(PartyInviteCompat.getInviteId()));
PartyInviteCompat.send(java.util.UUID.randomUUID(),true); check({response}.sent==0);
PartyInviteCompat.send(id,true); check({response}.sent==1 && {response}.accepted);
PartyInviteCompat.clearInvite(); check(!{state}.hasPendingInvite());
{setup} PartyInviteCompat.send(id,false); check({response}.sent==2 && !{response}.accepted);
PartyInviteCompat.clearInvite(); {team}
System.out.println("PASS: {'modern party/team isolation' if modern else 'legacy party invites'}");
}} }}'''
    paths=[]
    for name,source in sources.items():
        p=out/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(source);paths.append(str(p))
    subprocess.run(['javac','-cp',str(out),'-d',str(out),str(root/'src/main/java/dev/massuus/vaultpartyui/client/PartyInviteCompat.java'),*paths],check=True)
    subprocess.run(['java','-cp',str(out),'Harness'],check=True)

    # Run the real synced team state with the compatibility reader and policy logic.
    modern_setup = '''
ClientTeamData.receiveTeam("Test team", java.util.Set.of(TeamSharing.RESEARCH),
    java.util.List.of(new ClientboundTeamMessage.Member(local, "Local", 1, true, 0L),
                     new ClientboundTeamMessage.Member(mate, "Mate", 1, false, 0L)), 4);
var synced = PartyTeamCompat.currentTeam();
check(synced.name().equals("Test team") && synced.contains(mate));
check(synced.sharing().equals(java.util.Set.of("RESEARCH")));
check(PartyTeamCompat.maxTeamSize() == 4 && PartyTeamCompat.canInvite());
ClientTeamData.receiveTeam("Test team", java.util.Set.of(TeamSharing.RESEARCH), ClientTeamData.getMembers().stream().toList(), 2);
check(!PartyTeamCompat.canInvite());
ClientTeamData.clearClientCache(); check(PartyTeamCompat.currentTeam().members().isEmpty());
check(!PartyTeamCompat.canInvite());
check(PartyTeamCompat.canCreateOrInvite());
''' if modern else 'check(PartyTeamCompat.currentTeam().members().isEmpty()); check(!PartyTeamCompat.canInvite()); check(!PartyTeamCompat.canCreateOrInvite());'
    imports = '''import iskallia.vault.client.data.ClientTeamData;
import iskallia.vault.world.data.TeamSharing;
import iskallia.vault.network.message.ClientboundTeamMessage;
''' if modern else ''
    rules_source = f'''package dev.massuus.vaultpartyui.client.screen;
import dev.massuus.vaultpartyui.client.PartyTeamCompat;
{imports}
public class RulesHarness {{
static void check(boolean value) {{ if(!value) throw new AssertionError(); }}
public static void main(String[] args) {{
var local=java.util.UUID.randomUUID(); var mate=java.util.UUID.randomUUID(); var outsider=java.util.UUID.randomUUID();
{modern_setup}
var team=new PartyTeamCompat.Team("Test", java.util.List.of(new PartyTeamCompat.Member(local,"Local"),
    new PartyTeamCompat.Member(mate,"Mate")), java.util.Set.of());
var party=java.util.List.of(local,mate,outsider);
check(PartyRules.leaveLocked(true,local,party,team));
check(!PartyRules.leaveLocked(false,local,party,team));
check(!PartyRules.leaveLocked(true,outsider,party,team));
check(!PartyRules.leaveLocked(true,local,java.util.List.of(local,outsider),team));
check(!PartyRules.leaveLocked(true,local,null,team));
check(PartyRules.disbandLocked(true,party,team));
check(!PartyRules.disbandLocked(false,party,team));
check(PartyRules.removeLocked(true,mate,party,team));
check(!PartyRules.removeLocked(true,outsider,party,team));
check(!PartyRules.removeLocked(false,mate,party,team));
System.out.println("PASS: team API {'present' if modern else 'absent'}, team restrictions and legacy fallback");
}} }}'''
    harness=out/'RulesHarness.java'; harness.write_text(rules_source)
    subprocess.run(['javac','-cp',str(out),'-d',str(out),
                    str(root/'src/main/java/dev/massuus/vaultpartyui/client/PartyTeamCompat.java'),
                    str(root/'src/main/java/dev/massuus/vaultpartyui/client/screen/PartyRules.java'),
                    str(harness)],check=True)
    subprocess.run(['java','-cp',str(out),'dev.massuus.vaultpartyui.client.screen.RulesHarness'],check=True)
