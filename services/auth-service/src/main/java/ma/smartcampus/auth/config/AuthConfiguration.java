package ma.smartcampus.auth.config;

import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWK;
import ma.smartcampus.common.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.text.ParseException;
import java.time.Duration;

@Configuration
public class AuthConfiguration {

    @Bean
    @Profile("!prod")
    RSAKey developmentSigningKey() {
        return JwtService.generateKey("smart-campus-local");
    }

    @Bean
    @Profile("prod")
    RSAKey productionSigningKey(@Value("${campus.auth.rsa-private-jwk}") String privateJwk) {
        try {
            JWK parsed = JWK.parse(privateJwk);
            if (!(parsed instanceof RSAKey rsaKey) || !rsaKey.isPrivate() || rsaKey.getKeyID() == null) {
                throw new IllegalStateException("La clé de production doit être une clé privée RSA 2048+ avec un kid");
            }
            if (rsaKey.toRSAPublicKey().getModulus().bitLength() < 2048) {
                throw new IllegalStateException("La clé RSA de production doit contenir au moins 2048 bits");
            }
            return rsaKey;
        } catch (ParseException e) {
            throw new IllegalStateException("La clé privée RSA de production n'est pas un JWK valide", e);
        } catch (JOSEException e) {
            throw new IllegalStateException("Impossible de lire la clé RSA de production", e);
        }
    }

    @Bean
    JwtService jwtService(RSAKey signingKey,
                          @Value("${campus.security.issuer}") String issuer,
                          @Value("${campus.auth.access-token-ttl}") Duration accessTokenTtl) {
        return new JwtService(signingKey, issuer, accessTokenTtl);
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
