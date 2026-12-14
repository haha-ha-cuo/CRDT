package com.crdtsever.user.api;

public interface UserIdentity {
    String requireUserId(String authorization);

    String requireAccountId(String account);
}
