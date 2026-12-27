package ma.smartcampus.auth.config;

import ma.smartcampus.auth.service.AuthService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class BootstrapAdmin implements ApplicationRunner {

    private final AuthService authService;
    private final String email;
    private final String fullName;
    private final String password;

    public BootstrapAdmin(AuthService authService,
                          @Value("${campus.auth.bootstrap-admin.email:}") String email,
                          @Value("${campus.auth.bootstrap-admin.full-name:}") String fullName,
                          @Value("${campus.auth.bootstrap-admin.password:}") String password) {
        this.authService = authService;
        this.email = email.trim();
        this.fullName = fullName.trim();
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean allMissing = email.isEmpty() && fullName.isEmpty() && password.isEmpty();
        if (allMissing) {
            return;
        }
        if (email.isEmpty() || fullName.isEmpty() || password.isBlank()) {
            throw new IllegalStateException(
                    "Les trois variables CAMPUS_BOOTSTRAP_ADMIN_EMAIL, _FULL_NAME et _PASSWORD sont requises");
        }
        authService.bootstrapAdmin(email, fullName, password);
    }
}
