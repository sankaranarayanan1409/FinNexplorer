package org.finnexplorer.saasreview.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.finnexplorer.saasreview.security.JwtUtil;
import org.finnexplorer.saasreview.security.UserPrincipal;
import org.finnexplorer.saasreview.user.User;
import org.finnexplorer.saasreview.user.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    // BCrypt reads at most 72 bytes of a password.
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    record RegisterRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Pattern(regexp = "\\+?[0-9]{10,15}") String phone,
            @NotBlank @Size(min = 8) String password) {}

    record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    record TokenResponse(String token) {}

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    TokenResponse register(@Valid @RequestBody RegisterRequest request) {
        String email = normalise(request.email());
        if (isTooLong(request.password())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (users.existsByEmailOrPhone(email, request.phone())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }

        User user = new User();
        user.setEmail(email);
        user.setPhone(request.phone());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setCreatedAt(LocalDateTime.now());
        try {
            users.save(user);
        } catch (DataIntegrityViolationException e) {
            // Another request took the email or phone after the check above.
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        return tokenFor(user);
    }

    // An unknown email and a wrong password give the same answer.
    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest request) {
        User user =
                users.findByEmail(normalise(request.email()))
                        .filter(found -> passwordMatches(request.password(), found))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return tokenFor(user);
    }

    private boolean passwordMatches(String password, User user) {
        return !isTooLong(password) && passwordEncoder.matches(password, user.getPasswordHash());
    }

    private boolean isTooLong(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
    }

    private String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private TokenResponse tokenFor(User user) {
        return new TokenResponse(jwtUtil.generateToken(UserPrincipal.from(user)));
    }
}
