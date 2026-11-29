package royaume.dto.request;

import jakarta.validation.constraints.NotBlank;

public record AuthRequest(
    @NotBlank String pseudo,     // pseudo ou email
    @NotBlank String password
) {}