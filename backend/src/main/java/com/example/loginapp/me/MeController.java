package com.example.loginapp.me;

import com.example.loginapp.user.UserResponse;
import com.example.loginapp.user.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The private "my profile" API. SecurityConfig lets only logged-in users reach /api/**, and Spring
 * passes us who they are (Principal). We never trust a user id sent by the browser.
 */
@RestController
@RequestMapping("/api/me")
public class MeController {

    private final UserService users;

    public MeController(UserService users) {
        this.users = users;
    }

    @GetMapping
    public UserResponse me(Principal principal) {
        return UserResponse.from(users.byEmail(principal.getName()));
    }

    public record UpdateProfile(
            @NotBlank(message = "Enter the name we should show.")
            @Size(max = 50, message = "Use at most 50 characters.") String displayName) { }

    @PutMapping
    public UserResponse update(Principal principal, @Valid @RequestBody UpdateProfile body) {
        return UserResponse.from(users.changeDisplayName(principal.getName(), body.displayName()));
    }
}
