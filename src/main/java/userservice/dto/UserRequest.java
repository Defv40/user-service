package userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UserRequest(
        @Schema(example = "Maks")
        @NotBlank @Size(max = 100) String name,
        @Schema(example = "maks@example.com")
        @NotBlank @Size(max = 255) String email,
        @Schema(example = "27")
        @NotNull @Min(18) @Max(100) Integer age
) { }
