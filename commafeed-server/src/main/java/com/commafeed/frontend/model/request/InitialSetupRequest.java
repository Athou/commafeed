package com.commafeed.frontend.model.request;

import com.commafeed.security.password.ValidPassword;

import jakarta.validation.constraints.NotBlank;

import lombok.Data;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.io.Serializable;

@SuppressWarnings("serial")
@Schema(description = "Initial admin account setup request")
@Data
public class InitialSetupRequest implements Serializable {

    @Schema(description = "admin username", required = true)
    @NotBlank
    private String name;

    @Schema(description = "admin password", required = true)
    @NotBlank
    @ValidPassword
    private String password;

    @Schema(description = "admin email")
    private String email;
}
