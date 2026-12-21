package com.crdtsever.user.api;

public interface UserIdentity {
    String requireUserId(String authorization);

    String requireDocumentActor(String authorization, String documentToken);

    String requireAccountId(String account);
}
