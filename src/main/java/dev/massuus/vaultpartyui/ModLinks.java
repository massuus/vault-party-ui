package dev.massuus.vaultpartyui;

import net.minecraftforge.fml.ModList;

public final class ModLinks {
    public static final String MOD_PAGE = "https://www.curseforge.com/minecraft/mc-mods/vault-party-ui";
    public static final String CREATOR_PAGE = "https://www.curseforge.com/members/massuus/projects";
    public static final String RELEASES_API = "https://api.github.com/repos/massuus/vault-party-ui/releases/latest";
    private ModLinks() { }
    public static String version() {
        return ModList.get().getModContainerById(VaultPartyUiMod.MODID).orElseThrow().getModInfo().getVersion().toString();
    }
}
