package com.crdtsever.user.controller;

import com.crdtsever.user.controller.vo.UserLoginReqVO;
import com.crdtsever.user.controller.vo.UserLoginRespVO;
import com.crdtsever.user.controller.vo.UserPasswordUpdateReqVO;
import com.crdtsever.user.controller.vo.UserProfileRespVO;
import com.crdtsever.user.controller.vo.UserRegisterReqVO;
import com.crdtsever.user.controller.vo.UserUpdateReqVO;
import com.crdtsever.user.convert.UserConvert;
import com.crdtsever.user.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
public class UserController {
    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    UserProfileRespVO register(@RequestBody UserRegisterReqVO body) {
        return UserConvert.toResponse(users.register(body.account(), body.password(), body.nickname()));
    }

    @PostMapping("/login")
    UserLoginRespVO login(@RequestBody UserLoginReqVO body) {
        return UserConvert.toResponse(users.login(body.account(), body.password()));
    }

    @PostMapping("/logout")
    void logout(@RequestHeader(value = "Authorization", required = false) String auth) {
        users.logout(auth);
    }

    @GetMapping("/me")
    UserProfileRespVO me(@RequestHeader(value = "Authorization", required = false) String auth) {
        return UserConvert.toResponse(users.me(auth));
    }

    @PatchMapping("/me")
    UserProfileRespVO update(@RequestHeader(value = "Authorization", required = false) String auth,
                             @RequestBody UserUpdateReqVO body) {
        return UserConvert.toResponse(users.update(auth, body.nickname(), body.email(), body.phone()));
    }

    @PutMapping("/me/password")
    void password(@RequestHeader(value = "Authorization", required = false) String auth,
                  @RequestBody UserPasswordUpdateReqVO body) {
        users.changePassword(auth, body.currentPassword(), body.newPassword());
    }
}
