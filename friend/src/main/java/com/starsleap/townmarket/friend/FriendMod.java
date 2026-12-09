package com.starsleap.townmarket.friend;

import com.starsleap.townmarket.api.FriendExtension;
import net.neoforged.fml.common.Mod;

@Mod("townmarket910_friend")
public final class FriendMod {
    public FriendMod() {
        FriendExtension.register(1, new FriendExtension.Content(
                () -> FriendMod.class.getResourceAsStream("/townmarket910/special-friend.properties"),
                () -> FriendMod.class.getResourceAsStream("/townmarket910/server-story.json")));
    }
}
