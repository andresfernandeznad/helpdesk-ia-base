package dev.miacademia.spares.warehouse;

import jakarta.validation.constraints.NotNull;
import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("warehouse")
record WarehouseSettings(@NotNull URI url) {}
