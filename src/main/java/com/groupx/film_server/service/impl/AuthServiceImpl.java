package com.groupx.film_server.service.impl;

import com.groupx.film_server.dto.request.AuthLoginRequest;
import com.groupx.film_server.dto.request.AuthRegisterRequest;
import com.groupx.film_server.dto.request.OAuthLoginRequest;
import com.groupx.film_server.dto.response.AuthResponse;
import com.groupx.film_server.entity.User;
import com.groupx.film_server.enums.OAuthProvider;
import com.groupx.film_server.enums.Role;
import com.groupx.film_server.enums.Sex;
import com.groupx.film_server.enums.Status;
import com.groupx.film_server.exception.AppException;
import com.groupx.film_server.mapper.UserMapper;
import com.groupx.film_server.repository.UserRepository;
import com.groupx.film_server.configuration.JwtTokenProvider;
import com.groupx.film_server.service.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import com.groupx.film_server.entity.SubscriptionPlan;
import com.groupx.film_server.entity.UserSubscription;
import com.groupx.film_server.repository.SubscriptionPlanRepository;
import com.groupx.film_server.repository.UserSubscriptionRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final UserSubscriptionRepository userSubscriptionRepository;
    private final UserMapper userMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    @Autowired
    public AuthServiceImpl(UserRepository userRepository,
                           UserMapper userMapper,
                           BCryptPasswordEncoder passwordEncoder,
                           JwtTokenProvider tokenProvider,
                           SubscriptionPlanRepository subscriptionPlanRepository,
                           UserSubscriptionRepository userSubscriptionRepository) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.subscriptionPlanRepository = subscriptionPlanRepository;
        this.userSubscriptionRepository = userSubscriptionRepository;
    }


    @Override
    public AuthResponse register(AuthRegisterRequest req) {
        if (userRepository.existsByUsername(req.getUsername())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Tên đăng nhập đã tồn tại");
        }

        User u = User.builder()
                .username(req.getUsername())
                .email(req.getEmail())
                .password(passwordEncoder.encode(req.getPassword()))
                .displayName(req.getDisplayName())
                .avatarURL(req.getAvatarURL())
                .bio(req.getBio())
                .address(req.getAddress())
                .provider(OAuthProvider.LOCAL)
                .role(Role.USER)
                .status(Status.ACTIVE)
                .balance(BigDecimal.ZERO)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        if (req.getSex() != null) {
            try {
                u.setSex(Sex.valueOf(req.getSex()));
            } catch (Exception ignored) {}
        }

        // Lưu user
        userRepository.save(u);

        // Gán gói FREE mặc định nếu tồn tại
        subscriptionPlanRepository.findByCodeAndActiveTrue("FREE").ifPresentOrElse(plan -> {
            UserSubscription sub = UserSubscription.builder()
                    .user(u)
                    .plan(plan)
                    .startAt(Instant.now())
                    .expireAt(null) // gói FREE không hết hạn
                    .autoRenew(false)
                    .active(true)
                    .amountPaid(BigDecimal.ZERO)
                    .createdAt(Instant.now())
                    .build();
            userSubscriptionRepository.save(sub);
            u.setCurrentPlan(plan.getCode());
            userRepository.save(u);
        }, () -> {
            // fallback: nếu chưa có gói FREE
            u.setCurrentPlan("FREE");
            userRepository.save(u);
        });

        // Sinh token và response
        String token = tokenProvider.generateToken(u.getId(), u.getUsername(), u.getRole().name());
        AuthResponse res = new AuthResponse();
        res.setAccessToken(token);
        res.setUser(userMapper.toResponse(u));
        return res;
    }


    @Override
    public AuthResponse login(AuthLoginRequest req) {
        User user = userRepository.findByUsername(req.getUsername())
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "Tên đăng nhập hoặc mật khẩu không đúng"));

        // Check tài khoản bị cấm
        if (user.getStatus() == Status.BANNED) {
            throw new AppException(HttpStatus.FORBIDDEN, "Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên để được hỗ trợ.");
        }

        if (!passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "Tên đăng nhập hoặc mật khẩu không đúng");
        }

        user.setLastLogin(Instant.now());
        userRepository.save(user);

        String token = tokenProvider.generateToken(user.getId(), user.getUsername(), user.getRole().name());
        AuthResponse res = new AuthResponse();
        res.setAccessToken(token);
        res.setUser(userMapper.toResponse(user));
        return res;
    }


    @Override
    public AuthResponse oauthLogin(OAuthLoginRequest req) {
        Optional<User> existed = userRepository.findByProviderAndProviderId(req.getProvider(), req.getProviderId());
        if (existed.isPresent()) {
            User u = existed.get();
            u.setLastLogin(Instant.now());
            userRepository.save(u);
            String token = tokenProvider.generateToken(u.getId(), u.getUsername(), u.getRole().name());
            AuthResponse res = new AuthResponse();
            res.setAccessToken(token);
            res.setUser(userMapper.toResponse(u));
            return res;
        }
        String baseUsername = (req.getEmail() != null && req.getEmail().contains("@"))
                ? req.getEmail().split("@")[0]
                : req.getProvider().name().toLowerCase();
        String username = baseUsername;
        while (userRepository.existsByUsername(username)) {
            username = baseUsername + "_" + UUID.randomUUID().toString().substring(0, 6);
        }

        User u = User.builder()
                .username(username)
                .email(req.getEmail() == null ? username + "@no-email.local" : req.getEmail())
                .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                .displayName(req.getDisplayName())
                .avatarURL(req.getAvatarURL())
                .provider(req.getProvider())
                .providerId(req.getProviderId())
                .role(Role.USER)
                .lastLogin(Instant.now())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .status(Status.ACTIVE)
                .balance(BigDecimal.ZERO)
                .build();

        userRepository.save(u);

        // Gán gói FREE mặc định
        subscriptionPlanRepository.findByCodeAndActiveTrue("FREE").ifPresentOrElse(plan -> {
            UserSubscription sub = UserSubscription.builder()
                    .user(u)
                    .plan(plan)
                    .startAt(Instant.now())
                    .expireAt(null)
                    .autoRenew(false)
                    .active(true)
                    .amountPaid(BigDecimal.ZERO)
                    .createdAt(Instant.now())
                    .build();
            userSubscriptionRepository.save(sub);
            u.setCurrentPlan(plan.getCode());
            userRepository.save(u);
        }, () -> {
            u.setCurrentPlan("FREE");
            userRepository.save(u);
        });

        String token = tokenProvider.generateToken(u.getId(), u.getUsername(), u.getRole().name());
        AuthResponse res = new AuthResponse();
        res.setAccessToken(token);
        res.setUser(userMapper.toResponse(u));
        return res;
    }
}
