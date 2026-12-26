package com.preshale.directorcam.replay;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** A replayed copy of a player. Borrows the real player's skin when they are online. */
public class GhostPlayer extends RemotePlayer {
    private final UUID skinOwner;

    public GhostPlayer(ClientLevel level, GameProfile profile, UUID skinOwner) {
        super(level, profile);
        this.skinOwner = skinOwner;
    }

    @Nullable
    @Override
    protected PlayerInfo getPlayerInfo() {
        var connection = Minecraft.getInstance().getConnection();
        return connection == null ? null : connection.getPlayerInfo(skinOwner);
    }

    @Override
    public boolean isSpectator() {
        return false;
    }

    @Override
    public boolean isCreative() {
        return false;
    }
}
