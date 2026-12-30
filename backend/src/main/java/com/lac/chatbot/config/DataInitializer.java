package com.lac.chatbot.config;

import com.lac.chatbot.entity.ChatbotSetting;
import com.lac.chatbot.entity.Role;
import com.lac.chatbot.entity.SupportedLanguage;
import com.lac.chatbot.entity.User;
import com.lac.chatbot.repository.ChatbotSettingRepository;
import com.lac.chatbot.repository.RoleRepository;
import com.lac.chatbot.repository.SupportedLanguageRepository;
import com.lac.chatbot.repository.UserRepository;
import com.lac.chatbot.service.StarterKnowledgeBaseService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final SupportedLanguageRepository languageRepository;
    private final ChatbotSettingRepository settingRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;
    private final StarterKnowledgeBaseService starterKnowledgeBaseService;
    private final Environment environment;

    public DataInitializer(
            RoleRepository roleRepository,
            UserRepository userRepository,
            SupportedLanguageRepository languageRepository,
            ChatbotSettingRepository settingRepository,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties,
            StarterKnowledgeBaseService starterKnowledgeBaseService,
            Environment environment
    ) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.languageRepository = languageRepository;
        this.settingRepository = settingRepository;
        this.passwordEncoder = passwordEncoder;
        this.appProperties = appProperties;
        this.starterKnowledgeBaseService = starterKnowledgeBaseService;
        this.environment = environment;
    }

    @Override
    public void run(String... args) throws Exception {
        Files.createDirectories(Path.of(appProperties.getUpload().getDir()));

        Role userRole = roleRepository.findByName("ROLE_USER")
                .orElseGet(() -> roleRepository.save(new Role("ROLE_USER", "Standard user role")));
        Role adminRole = roleRepository.findByName("ROLE_ADMIN")
                .orElseGet(() -> roleRepository.save(new Role("ROLE_ADMIN", "Administrator role")));

        seedLanguages();
        seedSettings();
        seedDefaultAdmin(userRole, adminRole);

        boolean isTestProfile = java.util.Arrays.asList(environment.getActiveProfiles()).contains("test");
        if (!isTestProfile) {
            starterKnowledgeBaseService.importStarterIfEmpty();
        }
    }

    private void seedLanguages() {
        List<SupportedLanguage> defaults = List.of(
                createLang("en", "English", "English", "en-IN", "en"),
                createLang("ta", "Tamil", "தமிழ்", "ta-IN", "ta"),
                createLang("hi", "Hindi", "हिन्दी", "hi-IN", "hi"),
                createLang("te", "Telugu", "తెలుగు", "te-IN", "te"),
                createLang("ml", "Malayalam", "മലയാളം", "ml-IN", "ml")
        );
        for (SupportedLanguage lang : defaults) {
            languageRepository.findByCodeIgnoreCase(lang.getCode()).ifPresentOrElse(
                    existing -> {
                        if (existing.getNativeName() == null
                                || existing.getNativeName().isBlank()
                                || existing.getNativeName().contains("?")) {
                            existing.setNativeName(lang.getNativeName());
                            existing.setName(lang.getName());
                            languageRepository.save(existing);
                        }
                    },
                    () -> languageRepository.save(lang)
            );
        }
    }

    private SupportedLanguage createLang(String code, String name, String nativeName, String bcp47, String bhashini) {
        SupportedLanguage l = new SupportedLanguage();
        l.setCode(code);
        l.setName(name);
        l.setNativeName(nativeName);
        l.setBcp47Tag(bcp47);
        l.setBhashiniCode(bhashini);
        l.setSpeechSupported(true);
        l.setTtsSupported(true);
        l.setActive(true);
        return l;
    }

    private void seedSettings() {
        saveSettingIfMissing("min_confidence_threshold", "0.22", "Minimum semantic retrieval confidence score (0.0 - 1.0) required before presenting a verified answer");
        saveSettingIfMissing("max_context_messages", "6", "Number of recent conversation messages used for context-aware follow-up resolution");
        saveSettingIfMissing("enable_contradiction_check", "true", "Scan retrieved chunks across documents for potentially conflicting dates or numeric claims");
        saveSettingIfMissing("default_simplify_mode", "false", "Automatically include plain-language simplified explanations alongside answers");
        saveSettingIfMissing("strict_grounding_only", "true", "Block unverified generative answers when no matching verified document chunk or FAQ is found");
        saveSettingIfMissing("enable_external_public_sources", "true", "Allow trusted public reference lookup (Wikipedia summary API) when local KB has no match");
        saveSettingIfMissing("initial_admin_bootstrapped", "false", "Tracks whether one-time initial administrator setup has completed");
    }

    private void saveSettingIfMissing(String key, String value, String description) {
        if (settingRepository.findBySettingKey(key).isEmpty()) {
            settingRepository.save(new ChatbotSetting(key, value, description));
        }
    }

    private void seedDefaultAdmin(Role userRole, Role adminRole) {
        boolean alreadyBootstrapped = settingRepository.findBySettingKey("initial_admin_bootstrapped")
                .map(s -> "true".equalsIgnoreCase(s.getSettingValue()))
                .orElse(false);

        if (alreadyBootstrapped || userRepository.existsByRoles_Name("ROLE_ADMIN")) {
            // One-time setup is permanently disabled once an initial administrator exists
            return;
        }

        String adminEmail = appProperties.getAdmin().getEmail();
        String adminPassword = appProperties.getAdmin().getPassword();
        String adminName = appProperties.getAdmin().getName();

        if (adminEmail == null || adminEmail.isBlank() || adminPassword == null || adminPassword.isBlank()) {
            log.info("Initial administrator bootstrap skipped (APP_ADMIN_EMAIL / APP_ADMIN_PASSWORD not set).");
            return;
        }

        String normalizedEmail = adminEmail.trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            log.warn("Cannot bootstrap initial admin: account {} already exists without admin role.", normalizedEmail);
            return;
        }

        User admin = new User();
        admin.setFullName(adminName != null && !adminName.isBlank() ? adminName : "System Administrator");
        admin.setEmail(normalizedEmail);
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setPreferredLanguageCode("en");
        admin.setEnabled(true);
        admin.setRoles(Set.of(userRole, adminRole));
        userRepository.save(admin);

        ChatbotSetting flag = settingRepository.findBySettingKey("initial_admin_bootstrapped")
                .orElseGet(() -> new ChatbotSetting("initial_admin_bootstrapped", "true", "Tracks whether one-time initial administrator setup has completed"));
        flag.setSettingValue("true");
        settingRepository.save(flag);

        log.info("One-time initial administrator account created for {}. Bootstrap setup is now disabled.", admin.getEmail());
    }
}
