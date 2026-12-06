package com.commafeed.frontend.model.request;

import com.commafeed.security.password.ValidPassword;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import lombok.Data;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.io.Serializable;

@SuppressWarnings("serial")
@Data
@Schema
public class RegistrationRequest implements Serializable {

    @Schema(description = "username, between 3 and 36 characters", required = true)
    @NotEmpty
    @Size(min = 3, max = 36)
    private String name;

    @Schema(description = "password", required = true)
    @NotBlank
    @ValidPassword
    private String password;

    @Schema(description = "email address for password recovery", required = true)
    @Email
    @NotEmpty
    @Size(max = 255)
    private String email;
}
