package com.crdtsever.user.convert;

import com.crdtsever.user.api.dto.UserLogin;
import com.crdtsever.user.api.dto.UserProfile;
import com.crdtsever.user.controller.vo.UserLoginRespVO;
import com.crdtsever.user.controller.vo.UserProfileRespVO;
import com.crdtsever.user.repository.dataobject.UserAccountDO;

public final class UserConvert {
    private UserConvert() {}

    public static UserProfile toProfile(UserAccountDO user) {
        return new UserProfile(
                user.getUserId(),
                user.getAccount(),
                user.getNickname(),
                user.getEmail(),
                user.getPhone());
    }

    public static UserProfileRespVO toResponse(UserProfile profile) {
        return new UserProfileRespVO(
                profile.getUserId(),
                profile.getAccount(),
                profile.getNickname(),
                profile.getEmail(),
                profile.getPhone());
    }

    public static UserLoginRespVO toResponse(UserLogin login) {
        return new UserLoginRespVO(login.getAccessToken(), toResponse(login.getUser()));
    }
}
