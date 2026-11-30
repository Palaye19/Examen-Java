package sn.isep.tprest.exception;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Format commun de toutes les erreurs : status (= statut HTTP), message lisible,
 * errors par champ si besoin, date et chemin.
 */
@Schema(name = "ApiError", description = "Format commun des erreurs")
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(
        @Schema(example = "400") int status,
        @Schema(example = "Données invalides") String message,
        @Schema(example = "{\"price\": \"Le prix doit être strictement positif\"}") Map<String, String> errors,
        @Schema(example = "2026-12-01T10:15:30Z") Instant timestamp,
        @Schema(example = "/api/products") String path) {

    public static ApiError of(int status, String message, Map<String, String> errors, String path) {
        return new ApiError(status, message, errors, Instant.now(), path);
    }
}
