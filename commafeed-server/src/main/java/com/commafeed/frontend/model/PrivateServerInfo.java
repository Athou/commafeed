package com.commafeed.frontend.model;

import io.quarkus.runtime.annotations.RegisterForReflection;

import lombok.Data;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.io.Serializable;

@SuppressWarnings("serial")
@Schema(description = "Server infos only available to logged in users")
@Data
@RegisterForReflection
public class PrivateServerInfo implements Serializable {

    @Schema private String announcement;

    @Schema(required = true)
    private String version;

    @Schema(required = true)
    private String gitCommit;

    @Schema(required = true)
    private boolean websocketEnabled;

    @Schema(required = true)
    private long websocketPingInterval;

    @Schema(required = true)
    private long treeReloadInterval;

    @Schema(required = true)
    private long forceRefreshCooldownDuration;

    @Schema(required = true)
    private boolean pushNotificationsEnabled;
}
