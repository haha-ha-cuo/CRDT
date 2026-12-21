package com.crdtsever.user.service.impl;

import static org.springframework.http.HttpStatus.*;

import com.crdtsever.user.api.dto.UserLogin;
import com.crdtsever.user.api.dto.UserProfile;
import com.crdtsever.user.config.UserProperties;
import com.crdtsever.user.convert.UserConvert;
import com.crdtsever.user.repository.UserRepository;
import com.crdtsever.user.repository.dataobject.UserSessionDO;
import com.crdtsever.user.service.UserService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserServiceImpl implements UserService {
    private final UserRepository users;
    private final SecureRandom random = new SecureRandom();
    private final PasswordEncoder passwords;
    private final UserProperties properties;

    public UserServiceImpl(
            UserRepository users, PasswordEncoder passwords, UserProperties properties) {
        this.users = users;
        this.passwords = passwords;
        this.properties = properties;
    }

    @Override
    @Transactional
    public UserProfile register(String account, String password, String nickname) {
        String name = normalize(account);
        checkPassword(password);
        String display = nickname == null || nickname.isBlank() ? name : nickname.strip();
        check(display.length() <= 64);
        String id = UUID.randomUUID().toString();
        try {
            users.create(id, name, display, passwords.encode(password));
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(CONFLICT, "账号已注册");
        }
        return UserConvert.toProfile(users.profile(id));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UserLogin login(String account, String password) {
        checkPassword(password);
        var credentials = users.lockAccount(normalize(account));
        if (credentials == null || !passwords.matches(password, credentials.getPasswordHash())) {
            throw new ResponseStatusException(UNAUTHORIZED, "账号或密码错误");
        }
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = HexFormat.of().formatHex(bytes);
        Instant now = Instant.now();
        UserSessionDO session =
                new UserSessionDO(
                        credentials.getUserId(),
                        digest(token),
                        now.plus(properties.getTokenTtl()).toEpochMilli());
        users.startSession(session, now.toEpochMilli());
        return new UserLogin(token, UserConvert.toProfile(users.profile(credentials.getUserId())));
    }

    @Override
    public String requireUserId(String authorization) {
        String id = users.sessionOwner(tokenDigest(authorization), System.currentTimeMillis());
        if (id == null) {
            throw new ResponseStatusException(UNAUTHORIZED, "登录凭证失效");
        }
        return id;
    }

    @Override
    public String requireDocumentActor(String authorization, String documentToken) {
        if ("Bearer guest".equals(authorization)
                && documentToken != null
                && documentToken.matches("[0-9a-f]{64}")) {
            return "guest-" + digest(documentToken).substring(0, 30);
        }
        return requireUserId(authorization);
    }

    @Override
    public String requireAccountId(String account) {
        return users.accountId(normalize(account))
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "账号不存在"));
    }

    @Override
    public void logout(String authorization) {
        requireUserId(authorization);
        users.logout(tokenDigest(authorization));
    }

    @Override
    public UserProfile me(String authorization) {
        return UserConvert.toProfile(users.profile(requireUserId(authorization)));
    }

    @Override
    @Transactional
    public UserProfile update(String authorization, String nickname, String email, String phone) {
        String id = requireUserId(authorization);
        check(nickname != null || email != null || phone != null);
        check(nickname == null || (!nickname.isBlank() && nickname.length() <= 64));
        check(
                email == null
                        || email.isEmpty()
                        || (email.length() <= 254 && email.matches("[^@\\s]+@[^@\\s]+")));
        check(phone == null || phone.isEmpty() || phone.matches("[+]?[0-9][0-9 -]{0,30}"));
        users.update(id, nickname == null ? null : nickname.strip(), email, phone);
        return UserConvert.toProfile(users.profile(id));
    }

    @Override
    @Transactional
    public void changePassword(String authorization, String current, String replacement) {
        UserProfile user = me(authorization);
        checkPassword(current);
        checkPassword(replacement);
        var credentials = users.lockAccount(user.getAccount());
        if (!passwords.matches(current, credentials.getPasswordHash())) {
            throw new ResponseStatusException(BAD_REQUEST, "当前密码错误");
        }
        users.changePassword(user.getUserId(), passwords.encode(replacement));
    }

    private static String normalize(String account) {
        check(account != null);
        String name = account.strip().toLowerCase(Locale.ROOT);
        check(name.matches("[\\p{L}\\p{N}_.@-]{2,64}"));
        return name;
    }

    private static void checkPassword(String password) {
        check(password != null && password.length() >= 8 && password.length() <= 256);
    }

    private static void check(boolean valid) {
        if (!valid) {
            throw new ResponseStatusException(BAD_REQUEST, "请求参数不合法");
        }
    }

    private static String tokenDigest(String header) {
        if (header == null || !header.matches("(?i:Bearer) [0-9a-f]{64}")) {
            throw new ResponseStatusException(UNAUTHORIZED, "请先登录");
        }
        return digest(header.substring(7));
    }

    private static String digest(String token) {
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
