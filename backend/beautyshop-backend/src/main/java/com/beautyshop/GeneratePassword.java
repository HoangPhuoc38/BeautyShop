
package com.beautyshop;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class GeneratePassword {

    public static void main(String[] args) {

        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        if (args.length == 0) {
            throw new IllegalArgumentException(
                    "Usage: GeneratePassword <temporary-password>"
            );
        }

        String password = args[0];
        if (password.length() < 8
                || !password.matches(".*[a-z].*")
                || !password.matches(".*[A-Z].*")
                || !password.matches(".*\\d.*")) {
            throw new IllegalArgumentException(
                    "Password must be 8+ characters and contain lowercase, uppercase and digits."
            );
        }
        String hash = encoder.encode(password);

        System.out.println("Mat khau: " + password);
        System.out.println("BCrypt hash: " + hash);

        System.out.println(
            "Kiem tra: " + encoder.matches(password, hash)
        );
    }
}
