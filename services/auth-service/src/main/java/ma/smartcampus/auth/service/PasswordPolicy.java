package ma.smartcampus.auth.service;

import ma.smartcampus.common.error.ApiException;

import java.nio.charset.StandardCharsets;

final class PasswordPolicy {

    private PasswordPolicy() {
    }

    static void validate(String password) {
        int length = password.codePointCount(0, password.length());
        if (length < 12 || length > 72
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.badRequest("WEAK_PASSWORD", "Le mot de passe doit contenir 12 à 72 caractères");
        }

        boolean upper = false;
        boolean lower = false;
        boolean digit = false;
        boolean symbol = false;
        for (int offset = 0; offset < password.length();) {
            int codePoint = password.codePointAt(offset);
            upper |= Character.isUpperCase(codePoint);
            lower |= Character.isLowerCase(codePoint);
            digit |= Character.isDigit(codePoint);
            symbol |= !Character.isLetterOrDigit(codePoint) && !Character.isWhitespace(codePoint);
            offset += Character.charCount(codePoint);
        }
        if (!upper || !lower || !digit || !symbol) {
            throw ApiException.badRequest("WEAK_PASSWORD",
                    "Le mot de passe doit contenir une majuscule, une minuscule, un chiffre et un symbole");
        }
    }
}
