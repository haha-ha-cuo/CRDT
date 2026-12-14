package com.crdtsever.user.convert;

import com.crdtsever.user.api.dto.UserLogin;
import com.crdtsever.user.api.dto.UserProfile;
import com.crdtsever.user.controller.vo.UserLoginRespVO;
import com.crdtsever.user.controller.vo.UserProfileRespVO;
import com.crdtsever.user.repository.dataobject.UserAccountDO;

public final class UserConvert {
    private UserConvert() {}

    public static UserProfile toProfile(UserAccountDO user) {
        return new UserProfile(user.userId(), user.account(), user.nickname(), user.email(), user.phone());
    }

    public static UserProfileRespVO toResponse(UserProfile profile) {
        return new UserProfileRespVO(profile.userId(), profile.account(), profile.nickname(),
                profile.email(), profile.phone());
    }

    public static UserLoginRespVO toResponse(UserLogin login) {
        return new UserLoginRespVO(login.accessToken(), toResponse(login.user()));
    }
}
