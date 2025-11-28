package com.groupx.film_server.configuration;

import com.groupx.film_server.entity.SubscriptionPlan;
import com.groupx.film_server.entity.User;
import com.groupx.film_server.entity.UserSubscription;
import com.groupx.film_server.enums.OAuthProvider;
import com.groupx.film_server.enums.Role;
import com.groupx.film_server.enums.Status;
import com.groupx.film_server.repository.SubscriptionPlanRepository;
import com.groupx.film_server.repository.UserRepository;
import com.groupx.film_server.repository.UserSubscriptionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;

@Component
public class StartupRunner implements ApplicationRunner {

    private final UserRepository userRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final UserSubscriptionRepository userSubscriptionRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    @Value("${app.admin.create-default:false}")
    private boolean createAdmin;

    @Value("${app.admin.username:admin}")
    private String adminUsername;

    @Value("${app.admin.password:admin12345}")
    private String adminPassword;

    @Value("${app.admin.email:admin@example.com}")
    private String adminEmail;

    public StartupRunner(UserRepository userRepository,
                         SubscriptionPlanRepository subscriptionPlanRepository,
                         UserSubscriptionRepository userSubscriptionRepository,
                         BCryptPasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.subscriptionPlanRepository = subscriptionPlanRepository;
        this.userSubscriptionRepository = userSubscriptionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Tạo gói FREE mặc định nếu chưa có
        subscriptionPlanRepository.findByCodeAndActiveTrue("FREE").orElseGet(() -> {
            SubscriptionPlan free = SubscriptionPlan.builder()
                    .code("FREE")
                    .name("Gói miễn phí")
                    .description("Gói mặc định cho người dùng mới")
                    .pricePerMonth(BigDecimal.ZERO)
                    .allowVip(false)
                    .maxQualityP(480)
                    .defaultPlan(true)
                    .trial(false)
                    .active(true)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();
            subscriptionPlanRepository.save(free);
            return free;
        });
        // Tạo gói STANDARD mặc định nếu chưa có
        subscriptionPlanRepository.findByCodeAndActiveTrue("STANDARD").orElseGet(() -> {
            SubscriptionPlan standard = SubscriptionPlan.builder()
                    .code("STANDARD")
                    .name("Gói cơ bản")
                    .description("Gói cơ bản với mức giá hấp dẫn")
                    .pricePerMonth(BigDecimal.valueOf(99000))
                    .allowVip(true)
                    .maxQualityP(720)
                    .defaultPlan(false)
                    .trial(false)
                    .active(true)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();
            subscriptionPlanRepository.save(standard);
            return standard;
        });
        // Tạo gói ULTRA mặc định nếu chưa có
        subscriptionPlanRepository.findByCodeAndActiveTrue("ULTRA").orElseGet(() -> {
            SubscriptionPlan ultra = SubscriptionPlan.builder()
                    .code("ULTRA")
                    .name("Gói nâng cao")
                    .description("Gói trải nghiệm không giới hạn")
                    .pricePerMonth(BigDecimal.valueOf(229000))
                    .allowVip(true)
                    .maxQualityP(2160)
                    .defaultPlan(false)
                    .trial(false)
                    .active(true)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();
            subscriptionPlanRepository.save(ultra);
            return ultra;
        });

        if (!createAdmin) return;

        // Tạo tài khoản admin nếu chưa có
        if (userRepository.existsByUsername(adminUsername)) return;

        User admin = User.builder()
                .username(adminUsername)
                .email(adminEmail)
                .password(passwordEncoder.encode(adminPassword))
                .displayName("Administrator")
                .role(Role.ADMIN)
                .status(Status.ACTIVE)
                .provider(OAuthProvider.LOCAL)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .currentPlan("FREE")
                .balance(BigDecimal.ZERO)
                .build();
        userRepository.save(admin);

        // Gán gói FREE cho admin
        subscriptionPlanRepository.findByCodeAndActiveTrue("FREE").ifPresent(plan -> {
            UserSubscription sub = UserSubscription.builder()
                    .user(admin)
                    .plan(plan)
                    .startAt(Instant.now())
                    .expireAt(null)
                    .autoRenew(false)
                    .active(true)
                    .amountPaid(BigDecimal.ZERO)
                    .createdAt(Instant.now())
                    .build();
            userSubscriptionRepository.save(sub);
        });
    }
}
