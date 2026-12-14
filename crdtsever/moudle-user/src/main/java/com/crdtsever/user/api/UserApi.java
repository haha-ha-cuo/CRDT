package com.crdtsever.user.api;

import com.crdtsever.user.api.dto.UserLogin;
import com.crdtsever.user.api.dto.UserProfile;

public interface UserApi extends UserIdentity {
    UserProfile register(String account, String password, String nickname);

    UserLogin login(String account, String password);

    void logout(String authorization);

    UserProfile me(String authorization);

    UserProfile update(String authorization, String nickname, String email, String phone);

    void changePassword(String authorization, String current, String replacement);
}
