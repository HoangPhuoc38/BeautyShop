package com.beautyshop.config;

import com.beautyshop.couchdb.CouchDbClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@Component
@ConditionalOnProperty(
        name = "beautyshop.bootstrap-admin.enabled",
        havingValue = "true"
)
public class InitialAdminBootstrap implements ApplicationRunner {

    private static final Logger logger =
            LoggerFactory.getLogger(InitialAdminBootstrap.class);
    private static final String EMPLOYEE_ID = "bootstrap_employee_admin";
    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9._-]{3,64}$");

    private final CouchDbClient couchDb;
    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();
    private final String username;
    private final String password;

    public InitialAdminBootstrap(
            CouchDbClient couchDb,
            @Value("${beautyshop.bootstrap-admin.username:}") String username,
            @Value("${beautyshop.bootstrap-admin.password:}") String password) {
        this.couchDb = couchDb;
        this.username = username == null ? "" : username.trim();
        this.password = password == null ? "" : password;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<Map<String, Object>> accounts =
                couchDb.getDocumentsByType("user");
        if (!accounts.isEmpty()) {
            logger.info("Admin bootstrap skipped: user accounts already exist.");
            return;
        }

        validateCredentials();
        Map<String, Object> employee = ensureBootstrapEmployee();
        String accountId = "bootstrap_admin_"
                + username.toLowerCase(Locale.ROOT);
        Map<String, Object> account = couchDb.getDocument(accountId);
        if (account != null) {
            if (!"user".equals(account.get("type"))) {
                throw new IllegalStateException(
                        "Bootstrap account document ID is already in use."
                );
            }
            logger.info("Admin bootstrap account already exists.");
            return;
        }

        String now = Instant.now().toString();
        Map<String, Object> user = new LinkedHashMap<>();
        user.put("_id", accountId);
        user.put("type", "user");
        user.put("user_id", "USR-BOOTSTRAP-ADMIN");
        user.put("username", username);
        user.put("employee_id", employee.get("employee_id"));
        user.put("role", "admin");
        user.put("branch_id", employee.get("branch_id"));
        user.put("status", "active");
        user.put("password_hash", passwordEncoder.encode(password));
        user.put("must_change_password", true);
        user.put("created_at", now);
        user.put("updated_at", now);
        couchDb.saveDocument(accountId, user);
        logger.info("Initial admin account created; it must change its password.");
    }

    private Map<String, Object> ensureBootstrapEmployee() {
        Map<String, Object> employee = couchDb.getDocument(EMPLOYEE_ID);
        if (employee != null) {
            if (!"employee".equals(employee.get("type"))) {
                throw new IllegalStateException(
                        "Bootstrap employee document ID is already in use."
                );
            }
            return employee;
        }

        Map<String, Object> newEmployee = new LinkedHashMap<>();
        newEmployee.put("_id", EMPLOYEE_ID);
        newEmployee.put("type", "employee");
        newEmployee.put("employee_id", "EMP-BOOTSTRAP-ADMIN");
        newEmployee.put("full_name", "Demo Administrator");
        newEmployee.put("username", username);
        newEmployee.put("role", "admin");
        newEmployee.put("branch_id", "BR-BOOTSTRAP");
        newEmployee.put("status", "active");
        newEmployee.put("created_at", Instant.now().toString());
        return couchDb.saveDocument(EMPLOYEE_ID, newEmployee);
    }

    private void validateCredentials() {
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new IllegalStateException(
                    "Bootstrap admin username must be 3-64 letters, digits, dots, underscores or hyphens."
            );
        }
        if (password.length() < 8
                || password.length() > 72
                || !password.matches(".*[a-z].*")
                || !password.matches(".*[A-Z].*")
                || !password.matches(".*\\d.*")) {
            throw new IllegalStateException(
                    "Bootstrap admin password must be 8-72 characters and contain lowercase, uppercase and digits."
            );
        }
    }
}
