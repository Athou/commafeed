package com.commafeed.frontend.model;

import io.quarkus.runtime.annotations.RegisterForReflection;

import lombok.Data;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.io.Serializable;

@SuppressWarnings("serial")
@Schema(description = "Server infos available to everyone, including anonymous users")
@Data
@RegisterForReflection
public class PublicServerInfo implements Serializable {

    @Schema(required = true)
    private boolean allowRegistrations;

    @Schema(required = true)
    private boolean emailAddressRequired;

    @Schema(required = true)
    private boolean smtpEnabled;

    @Schema(required = true)
    private boolean demoAccountEnabled;

    @Schema(required = true)
    private boolean initialSetupRequired;

    @Schema(required = true)
    private int minimumPasswordLength;

    @Schema(required = true)
    private boolean oidcEnabled;
}
